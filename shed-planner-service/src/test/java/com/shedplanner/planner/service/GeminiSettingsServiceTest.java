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
            new LocalAiProperties(true, "http://localhost:8085", "flux.1-dev-ggml", "", 5, 10));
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
    assertThat(saved.localAiFallbackEnabled()).isTrue();
    assertThat(saved.localAiModel()).isEqualTo("flux.1-dev-ggml");

    assertThatThrownBy(() -> service.saveApiKey("alice", "   "))
        .isInstanceOf(IllegalArgumentException.class);

    UserGeminiSetting existing =
        new UserGeminiSetting("alice", "encrypted-value", "AIza...1234", Instant.now());
    when(repository.findById("alice")).thenReturn(Optional.of(existing));
    service.deleteApiKey("alice");
    verify(repository).delete(existing);

    when(repository.findById("nobody")).thenReturn(Optional.empty());
    service.deleteApiKey("nobody");
    verify(repository, never()).delete(null);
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
