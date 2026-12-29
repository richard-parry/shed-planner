package com.shedplanner.planner.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.shedplanner.planner.config.LocalAiProperties;
import com.shedplanner.planner.domain.UserGeminiSetting;
import com.shedplanner.planner.dto.GeminiKeyStatusDto;
import com.shedplanner.planner.repository.UserGeminiSettingRepository;
import com.shedplanner.planner.service.AiProviderType.ResolvedAiProvider;
import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class GeminiSettingsServiceTest {

  private UserGeminiSettingRepository repository;
  private ApiKeyCryptoService cryptoService;
  private GeminiSettingsService service;

  @BeforeEach
  void setUp() {
    repository = mock(UserGeminiSettingRepository.class);
    cryptoService = mock(ApiKeyCryptoService.class);
    service =
        new GeminiSettingsService(
            repository,
            cryptoService,
            new LocalAiProperties(
                true, "http://localhost:8085", "flux.1-dev-ggml", "gemma-3-4b-it", "", 5, 10));
  }

  @Test
  void returnsUnconfiguredOrConfiguredKeyStatus() {
    when(repository.findById("alice")).thenReturn(Optional.empty());
    GeminiKeyStatusDto missing = service.getKeyStatus("alice");
    assertThat(missing.configured()).isFalse();
    assertThat(missing.maskedKey()).isEmpty();
    assertThat(missing.updatedAt()).isNull();
    assertThat(missing.localAiFallbackEnabled()).isTrue();
    assertThat(missing.localAiModel()).isEqualTo("flux.1-dev-ggml");
    assertThat(missing.localAiTextModel()).isEqualTo("gemma-3-4b-it");
    assertThat(missing.aiProviderPreference()).isEqualTo("AUTO");

    Instant updatedAt = Instant.parse("2026-01-15T10:00:00Z");
    when(repository.findById("bob"))
        .thenReturn(Optional.of(new UserGeminiSetting("bob", "enc", "AIza...9999", updatedAt)));
    GeminiKeyStatusDto configured = service.getKeyStatus("bob");
    assertThat(configured.configured()).isTrue();
    assertThat(configured.maskedKey()).isEqualTo("AIza...9999");
    assertThat(configured.updatedAt()).isEqualTo(updatedAt);
    assertThat(configured.localAiFallbackEnabled()).isTrue();
    assertThat(configured.localAiModel()).isEqualTo("flux.1-dev-ggml");
  }

  @Test
  void savesEncryptsMasksAndDeletesApiKey() {
    when(cryptoService.encrypt("AIzaSyRawKey1234")).thenReturn("encrypted-value");
    when(cryptoService.maskKey("AIzaSyRawKey1234")).thenReturn("AIza...1234");
    when(repository.save(any(UserGeminiSetting.class)))
        .thenAnswer(invocation -> invocation.getArgument(0));

    GeminiKeyStatusDto saved = service.saveApiKey("alice", "  AIzaSyRawKey1234  ");
    assertThat(saved.configured()).isTrue();
    assertThat(saved.maskedKey()).isEqualTo("AIza...1234");
    assertThat(saved.updatedAt()).isNotNull();
    assertThat(saved.aiProviderPreference()).isEqualTo("AUTO");

    assertThatThrownBy(() -> service.saveApiKey("alice", "   "))
        .isInstanceOf(IllegalArgumentException.class);

    UserGeminiSetting existing =
        new UserGeminiSetting("alice", "encrypted-value", "AIza...1234", Instant.now());
    when(repository.findById("alice")).thenReturn(Optional.of(existing));
    service.deleteApiKey("alice");
    verify(repository).delete(existing);

    UserGeminiSetting prefOnly =
        new UserGeminiSetting("carol", "enc-val", "AIza...2222", "LOCALAI", Instant.now());
    when(repository.findById("carol")).thenReturn(Optional.of(prefOnly));
    service.deleteApiKey("carol");
    assertThat(prefOnly.hasApiKey()).isFalse();
    assertThat(prefOnly.getAiProviderPreference()).isEqualTo("LOCALAI");
    verify(repository).save(prefOnly);

    when(repository.findById("nobody")).thenReturn(Optional.empty());
    service.deleteApiKey("nobody");
    verify(repository, never()).delete(null);
  }

  @Test
  void savesProviderPreferenceAndResolvesProviderModes() {
    when(repository.findById("alice")).thenReturn(Optional.empty());
    when(repository.save(any(UserGeminiSetting.class)))
        .thenAnswer(invocation -> invocation.getArgument(0));

    assertThatThrownBy(() -> service.saveProviderPreference("alice", "INVALID"))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> service.saveProviderPreference("alice", " "))
        .isInstanceOf(IllegalArgumentException.class);

    GeminiKeyStatusDto savedPref = service.saveProviderPreference("alice", "localai");
    assertThat(savedPref.aiProviderPreference()).isEqualTo("LOCALAI");
    assertThat(savedPref.configured()).isFalse();

    when(repository.findById("auto-none")).thenReturn(Optional.empty());
    assertThat(service.resolveProvider("auto-none", "Coach").provider())
        .isEqualTo(AiProviderType.LOCALAI);

    UserGeminiSetting withKeyLocal =
        new UserGeminiSetting("prefer-local", "enc-k", "AIza...1", "LOCALAI", Instant.now());
    when(repository.findById("prefer-local")).thenReturn(Optional.of(withKeyLocal));
    when(cryptoService.decrypt("enc-k")).thenReturn("plain-k");
    assertThat(service.resolveProvider("prefer-local", "Coach").provider())
        .isEqualTo(AiProviderType.LOCALAI);

    UserGeminiSetting withKeyAuto =
        new UserGeminiSetting("prefer-auto", "enc-k", "AIza...1", "AUTO", Instant.now());
    when(repository.findById("prefer-auto")).thenReturn(Optional.of(withKeyAuto));
    ResolvedAiProvider autoResolved = service.resolveProvider("prefer-auto", "Coach");
    assertThat(autoResolved.isGemini()).isTrue();
    assertThat(autoResolved.geminiApiKey()).isEqualTo("plain-k");

    UserGeminiSetting geminiOnlyNoKey =
        new UserGeminiSetting("gemini-nokey", "", "", "GEMINI", Instant.now());
    when(repository.findById("gemini-nokey")).thenReturn(Optional.of(geminiOnlyNoKey));
    assertThatThrownBy(() -> service.resolveProvider("gemini-nokey", "Coach"))
        .isInstanceOf(GeminiKeyNotConfiguredException.class);

    GeminiSettingsService noLocal =
        new GeminiSettingsService(
            repository,
            cryptoService,
            new LocalAiProperties(
                false, "http://localhost:8085", "flux.1-dev-ggml", "gemma-3-4b-it", "", 5, 10));
    when(repository.findById("local-disabled")).thenReturn(Optional.of(withKeyLocal));
    assertThatThrownBy(() -> noLocal.resolveProvider("local-disabled", "Coach"))
        .isInstanceOf(LocalAiIntegrationException.class);
    assertThatThrownBy(() -> noLocal.resolveProvider("auto-none", "Coach"))
        .isInstanceOf(GeminiKeyNotConfiguredException.class);
  }

  @Test
  void appliesPerRequestProviderOverrides() {
    UserGeminiSetting withKeyLocal =
        new UserGeminiSetting("override-user", "enc-k", "AIza...1", "LOCALAI", Instant.now());
    when(repository.findById("override-user")).thenReturn(Optional.of(withKeyLocal));
    when(cryptoService.decrypt("enc-k")).thenReturn("plain-k");

    ResolvedAiProvider forcedGemini = service.resolveProvider("override-user", "Coach", "gemini");
    assertThat(forcedGemini.isGemini()).isTrue();
    assertThat(forcedGemini.geminiApiKey()).isEqualTo("plain-k");

    UserGeminiSetting withKeyAuto =
        new UserGeminiSetting("auto-user", "enc-k", "AIza...1", "AUTO", Instant.now());
    when(repository.findById("auto-user")).thenReturn(Optional.of(withKeyAuto));
    assertThat(service.resolveProvider("auto-user", "Coach", "LOCALAI").provider())
        .isEqualTo(AiProviderType.LOCALAI);

    when(repository.findById("no-key-user")).thenReturn(Optional.empty());
    assertThatThrownBy(() -> service.resolveProvider("no-key-user", "Coach", "GEMINI"))
        .isInstanceOf(GeminiKeyNotConfiguredException.class);

    assertThatThrownBy(() -> service.resolveProvider("auto-user", "Coach", "BOGUS"))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void requiresConfiguredKeyAndDecryptsIt() {
    when(repository.findById("missing")).thenReturn(Optional.empty());
    assertThat(service.findDecryptedApiKey("missing")).isEmpty();
    assertThatThrownBy(() -> service.requireDecryptedApiKey("missing"))
        .isInstanceOf(GeminiKeyNotConfiguredException.class);

    when(repository.findById("alice"))
        .thenReturn(
            Optional.of(new UserGeminiSetting("alice", "enc-abc", "AIza...1234", Instant.now())));
    when(cryptoService.decrypt("enc-abc")).thenReturn("AIzaSyPlain1234");
    assertThat(service.findDecryptedApiKey("alice")).contains("AIzaSyPlain1234");
    assertThat(service.requireDecryptedApiKey("alice")).isEqualTo("AIzaSyPlain1234");
  }
}
