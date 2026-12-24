package com.shedplanner.service.service;

import com.shedplanner.service.domain.UserGeminiSetting;
import com.shedplanner.service.dto.GeminiKeyStatusDto;
import com.shedplanner.service.repository.UserGeminiSettingRepository;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class GeminiSettingsService {

  private final UserGeminiSettingRepository settingRepository;
  private final ApiKeyCryptoService cryptoService;

  @Transactional(readOnly = true)
  public GeminiKeyStatusDto getKeyStatus(String ownerId) {
    return settingRepository
        .findById(ownerId)
        .map(s -> new GeminiKeyStatusDto(true, s.getMaskedApiKey(), s.getUpdatedAt()))
        .orElseGet(() -> new GeminiKeyStatusDto(false, "", null));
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
    return new GeminiKeyStatusDto(true, saved.getMaskedApiKey(), saved.getUpdatedAt());
  }

  @Transactional
  public void deleteApiKey(String ownerId) {
    settingRepository.findById(ownerId).ifPresent(settingRepository::delete);
  }

  @Transactional(readOnly = true)
  public String requireDecryptedApiKey(String ownerId) {
    UserGeminiSetting setting =
        settingRepository
            .findById(ownerId)
            .orElseThrow(
                () ->
                    new GeminiKeyNotConfiguredException(
                        "No Gemini API key configured for your account. Add your key in Gemini API"
                            + " Key settings."));
    return cryptoService.decrypt(setting.getEncryptedApiKey());
  }
}
