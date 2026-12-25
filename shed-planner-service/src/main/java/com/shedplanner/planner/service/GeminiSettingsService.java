package com.shedplanner.planner.service;

import com.shedplanner.planner.config.LocalAiProperties;
import com.shedplanner.planner.domain.UserGeminiSetting;
import com.shedplanner.planner.dto.GeminiKeyStatusDto;
import com.shedplanner.planner.repository.UserGeminiSettingRepository;
import java.time.Instant;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class GeminiSettingsService {

  private final UserGeminiSettingRepository settingRepository;
  private final ApiKeyCryptoService cryptoService;
  private final LocalAiProperties localAiProperties;

  @Transactional(readOnly = true)
  public GeminiKeyStatusDto getKeyStatus(String ownerId) {
    return settingRepository
        .findById(ownerId)
        .map(
            s ->
                new GeminiKeyStatusDto(
                    true,
                    s.getMaskedApiKey(),
                    s.getUpdatedAt(),
                    localAiProperties.enabled(),
                    localAiProperties.model()))
        .orElseGet(
            () ->
                new GeminiKeyStatusDto(
                    false, "", null, localAiProperties.enabled(), localAiProperties.model()));
  }

  @Transactional
  public GeminiKeyStatusDto saveApiKey(String ownerId, String rawApiKey) {
    if (rawApiKey == null || rawApiKey.isBlank()) {
      throw new IllegalArgumentException("Gemini API key is required");
    }
    String trimmed = rawApiKey.trim();
    String encrypted = cryptoService.encrypt(trimmed);
    String masked = cryptoService.maskKey(trimmed);
    Instant now = Instant.now();
    UserGeminiSetting setting = new UserGeminiSetting(ownerId, encrypted, masked, now);
    UserGeminiSetting saved = settingRepository.save(setting);
    return new GeminiKeyStatusDto(
        true,
        saved.getMaskedApiKey(),
        saved.getUpdatedAt(),
        localAiProperties.enabled(),
        localAiProperties.model());
  }

  @Transactional
  public void deleteApiKey(String ownerId) {
    settingRepository.findById(ownerId).ifPresent(settingRepository::delete);
  }

  @Transactional(readOnly = true)
  public Optional<String> findDecryptedApiKey(String ownerId) {
    return settingRepository
        .findById(ownerId)
        .map(setting -> cryptoService.decrypt(setting.getEncryptedApiKey()));
  }

  @Transactional(readOnly = true)
  public String requireDecryptedApiKey(String ownerId) {
    return findDecryptedApiKey(ownerId)
        .orElseThrow(
            () ->
                new GeminiKeyNotConfiguredException(
                    "No Gemini API key configured for your account. Add your key in Gemini API"
                        + " Key settings."));
  }
}
