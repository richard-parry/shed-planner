package com.shedplanner.planner.service;

import com.shedplanner.planner.config.LocalAiProperties;
import com.shedplanner.planner.domain.UserGeminiSetting;
import com.shedplanner.planner.dto.GeminiKeyStatusDto;
import com.shedplanner.planner.repository.UserGeminiSettingRepository;
import com.shedplanner.planner.service.AiProviderType.ResolvedAiProvider;
import java.time.Instant;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@SuppressWarnings("PMD.TooManyMethods")
public class GeminiSettingsService {

  private final UserGeminiSettingRepository settingRepository;
  private final ApiKeyCryptoService cryptoService;
  private final LocalAiProperties localAiProperties;

  /**
   * Retrieves the current AI configuration status for the given user.
   *
   * <p>Queries {@code settingRepository} by {@code ownerId} and converts any stored {@link
   * UserGeminiSetting} into a {@link GeminiKeyStatusDto}. If no record exists yet, returns a
   * default status indicating no stored key, an empty masked key, {@code null} update timestamp,
   * server {@code localAiProperties} state, and {@link AiProviderType#PREF_AUTO}.
   *
   * @param ownerId identifier of the user whose AI key and provider status is requested
   * @return status DTO containing masked key presence, LocalAI availability, and provider
   *     preference
   */
  @Transactional(readOnly = true)
  public GeminiKeyStatusDto getKeyStatus(String ownerId) {
    return settingRepository
        .findById(ownerId)
        .map(this::toStatusDto)
        .orElseGet(
            () ->
                new GeminiKeyStatusDto(
                    false,
                    "",
                    null,
                    localAiProperties.enabled(),
                    localAiProperties.model(),
                    localAiProperties.textModel(),
                    AiProviderType.PREF_AUTO));
  }

  /**
   * Encrypts and persists a user's personal Gemini API key while preserving their provider
   * preference.
   *
   * <p>Validates that {@code rawApiKey} is non-null and non-blank, trims whitespace, encrypts and
   * masks the key via {@code cryptoService}, looks up any existing normalized provider preference
   * (defaulting to {@link AiProviderType#PREF_AUTO}), and saves a new {@link UserGeminiSetting}
   * stamped with {@link Instant#now()}.
   *
   * @param ownerId identifier of the user saving the API key
   * @param rawApiKey plaintext Gemini API key submitted by the user
   * @return updated status DTO reflecting the newly saved masked key and preferences
   * @throws IllegalArgumentException if {@code rawApiKey} is {@code null} or blank
   */
  @Transactional
  public GeminiKeyStatusDto saveApiKey(String ownerId, String rawApiKey) {
    if (rawApiKey == null || rawApiKey.isBlank()) {
      throw new IllegalArgumentException("Gemini API key is required");
    }
    String trimmed = rawApiKey.trim();
    String encrypted = cryptoService.encrypt(trimmed);
    String masked = cryptoService.maskKey(trimmed);
    Instant now = Instant.now();
    String existingPref =
        settingRepository
            .findById(ownerId)
            .map(s -> AiProviderType.normalizePreference(s.getAiProviderPreference()))
            .orElse(AiProviderType.PREF_AUTO);
    UserGeminiSetting setting =
        new UserGeminiSetting(ownerId, encrypted, masked, existingPref, now);
    return toStatusDto(settingRepository.save(setting));
  }

  /**
   * Updates the user's preferred AI provider routing mode.
   *
   * <p>Validates and normalizes {@code rawPreference} via {@link
   * AiProviderType#validatePreference(String)}. If a {@link UserGeminiSetting} already exists for
   * {@code ownerId}, updates its preference and {@code updatedAt} timestamp; otherwise creates a
   * new setting entity with empty key fields and the validated preference before persisting.
   *
   * @param ownerId identifier of the user updating their provider preference
   * @param rawPreference raw provider preference string (e.g., auto, gemini, or localai)
   * @return updated status DTO reflecting the normalized provider preference
   */
  @Transactional
  public GeminiKeyStatusDto saveProviderPreference(String ownerId, String rawPreference) {
    String normalized = AiProviderType.validatePreference(rawPreference);
    Instant now = Instant.now();
    UserGeminiSetting setting =
        settingRepository
            .findById(ownerId)
            .map(
                existing -> {
                  existing.setAiProviderPreference(normalized);
                  existing.setUpdatedAt(now);
                  return existing;
                })
            .orElseGet(() -> new UserGeminiSetting(ownerId, "", "", normalized, now));
    return toStatusDto(settingRepository.save(setting));
  }

  /**
   * Removes the user's stored Gemini API key while preserving non-default provider preferences.
   *
   * <p>Looks up the user's {@link UserGeminiSetting} by {@code ownerId}. If its normalized provider
   * preference is {@link AiProviderType#PREF_AUTO}, deletes the entire entity row; otherwise clears
   * {@code encryptedApiKey} and {@code maskedApiKey}, updates the timestamp, and saves the entity
   * so an explicit provider preference (such as LocalAI-only or Gemini-only) is retained.
   *
   * @param ownerId identifier of the user whose stored API key should be deleted
   */
  @Transactional
  public void deleteApiKey(String ownerId) {
    settingRepository
        .findById(ownerId)
        .ifPresent(
            existing -> {
              String pref = AiProviderType.normalizePreference(existing.getAiProviderPreference());
              if (AiProviderType.PREF_AUTO.equals(pref)) {
                settingRepository.delete(existing);
              } else {
                existing.setEncryptedApiKey("");
                existing.setMaskedApiKey("");
                existing.setUpdatedAt(Instant.now());
                settingRepository.save(existing);
              }
            });
  }

  /**
   * Retrieves and decrypts the user's stored Gemini API key if present.
   *
   * <p>Queries {@code settingRepository} by {@code ownerId}, filters for rows where {@link
   * UserGeminiSetting#hasApiKey()} is {@code true}, and decrypts {@code encryptedApiKey} using
   * {@code cryptoService}.
   *
   * @param ownerId identifier of the user whose decrypted API key is requested
   * @return an {@link Optional} containing the decrypted Gemini API key, or empty if none is stored
   */
  @Transactional(readOnly = true)
  public Optional<String> findDecryptedApiKey(String ownerId) {
    return settingRepository
        .findById(ownerId)
        .filter(UserGeminiSetting::hasApiKey)
        .map(setting -> cryptoService.decrypt(setting.getEncryptedApiKey()));
  }

  /**
   * Retrieves and decrypts the user's Gemini API key, failing if none is configured.
   *
   * <p>Delegates to {@link #findDecryptedApiKey(String)} and throws {@link
   * GeminiKeyNotConfiguredException} when no key is present for {@code ownerId}.
   *
   * @param ownerId identifier of the user whose API key is required
   * @return the decrypted Gemini API key
   * @throws GeminiKeyNotConfiguredException if the user has no configured Gemini API key
   */
  @Transactional(readOnly = true)
  public String requireDecryptedApiKey(String ownerId) {
    return findDecryptedApiKey(ownerId)
        .orElseThrow(
            () ->
                new GeminiKeyNotConfiguredException(
                    "No Gemini API key configured for your account. Add your key in Gemini API"
                        + " Key settings."));
  }

  /**
   * Resolves which AI provider and credentials should execute a feature for the given user.
   *
   * <p>Loads the user's {@link UserGeminiSetting} (if any), normalizes the provider preference
   * (defaulting to {@link AiProviderType#PREF_AUTO}), decrypts any configured API key, and
   * dispatches to {@link #resolveLocalAiOnly(String)}, {@link #resolveGeminiOnly(Optional)}, or
   * {@link #resolveAuto(Optional)} based on the preference.
   *
   * @param ownerId identifier of the user invoking the AI feature
   * @param featureName human-readable feature name used in error messages if a provider is
   *     unavailable
   * @return resolved AI provider descriptor containing the selected {@link AiProviderType} and
   *     optional decrypted API key
   * @throws LocalAiIntegrationException if LocalAI-only mode is selected while LocalAI is disabled
   * @throws GeminiKeyNotConfiguredException if Gemini is required or auto-fallback has no available
   *     provider
   */
  @Transactional(readOnly = true)
  public ResolvedAiProvider resolveProvider(String ownerId, String featureName) {
    return resolveProvider(ownerId, featureName, null);
  }

  /**
   * Resolves which AI provider and credentials should execute a feature for the given user,
   * optionally applying a per-request provider override.
   *
   * @param ownerId identifier of the user invoking the AI feature
   * @param featureName human-readable feature name used in error messages if a provider is
   *     unavailable
   * @param providerOverride optional per-request override ({@code GEMINI}, {@code LOCALAI}, or
   *     {@code AUTO}); when {@code null} or blank, falls back to the user's saved preference
   * @return resolved AI provider descriptor containing the selected {@link AiProviderType} and
   *     optional decrypted API key
   * @throws IllegalArgumentException if {@code providerOverride} is non-blank and unsupported
   * @throws LocalAiIntegrationException if LocalAI is required while LocalAI is disabled
   * @throws GeminiKeyNotConfiguredException if Gemini is required or auto-fallback has no available
   *     provider
   */
  @Transactional(readOnly = true)
  public ResolvedAiProvider resolveProvider(
      String ownerId, String featureName, String providerOverride) {
    Optional<UserGeminiSetting> maybeSetting = settingRepository.findById(ownerId);
    String preference =
        providerOverride != null && !providerOverride.isBlank()
            ? AiProviderType.validatePreference(providerOverride)
            : maybeSetting
                .map(s -> AiProviderType.normalizePreference(s.getAiProviderPreference()))
                .orElse(AiProviderType.PREF_AUTO);
    Optional<String> apiKey =
        maybeSetting
            .filter(UserGeminiSetting::hasApiKey)
            .map(setting -> cryptoService.decrypt(setting.getEncryptedApiKey()));

    return switch (preference) {
      case AiProviderType.PREF_LOCALAI -> resolveLocalAiOnly(featureName);
      case AiProviderType.PREF_GEMINI -> resolveGeminiOnly(apiKey);
      default -> resolveAuto(apiKey);
    };
  }

  /**
   * Resolves a {@link ResolvedAiProvider} when LocalAI-only mode is explicitly selected.
   *
   * <p>Checks {@code localAiProperties.enabled()} and returns {@link AiProviderType#LOCALAI} with a
   * {@code null} API key when enabled, or throws {@link LocalAiIntegrationException} referencing
   * {@code featureName} when disabled.
   *
   * @param featureName human-readable feature name included in the disabled-provider error message
   * @return a {@link ResolvedAiProvider} configured for {@link AiProviderType#LOCALAI}
   * @throws LocalAiIntegrationException if LocalAI is disabled on the server
   */
  private ResolvedAiProvider resolveLocalAiOnly(String featureName) {
    if (localAiProperties.enabled()) {
      return new ResolvedAiProvider(AiProviderType.LOCALAI, null);
    }
    throw new LocalAiIntegrationException(
        featureName + " requires LocalAI, but LocalAI is disabled on the server.");
  }

  /**
   * Resolves a {@link ResolvedAiProvider} when Gemini-only mode is explicitly selected.
   *
   * <p>Returns {@link AiProviderType#GEMINI} with the decrypted key when {@code apiKey} is present,
   * or throws {@link GeminiKeyNotConfiguredException} when no key is configured.
   *
   * @param apiKey optional decrypted Gemini API key for the user
   * @return a {@link ResolvedAiProvider} configured for {@link AiProviderType#GEMINI}
   * @throws GeminiKeyNotConfiguredException if {@code apiKey} is empty
   */
  private ResolvedAiProvider resolveGeminiOnly(Optional<String> apiKey) {
    if (apiKey.isPresent()) {
      return new ResolvedAiProvider(AiProviderType.GEMINI, apiKey.get());
    }
    throw new GeminiKeyNotConfiguredException(
        "Gemini-only mode is selected in AI Settings, but no Gemini API key is configured.");
  }

  /**
   * Resolves a {@link ResolvedAiProvider} in automatic fallback mode.
   *
   * <p>Prefers {@link AiProviderType#GEMINI} if {@code apiKey} is present, falls back to {@link
   * AiProviderType#LOCALAI} if {@code localAiProperties.enabled()} is {@code true}, and otherwise
   * throws {@link GeminiKeyNotConfiguredException}.
   *
   * @param apiKey optional decrypted Gemini API key for the user
   * @return the resolved {@link ResolvedAiProvider} for either Gemini or LocalAI
   * @throws GeminiKeyNotConfiguredException if neither a Gemini key nor LocalAI is available
   */
  private ResolvedAiProvider resolveAuto(Optional<String> apiKey) {
    if (apiKey.isPresent()) {
      return new ResolvedAiProvider(AiProviderType.GEMINI, apiKey.get());
    }
    if (localAiProperties.enabled()) {
      return new ResolvedAiProvider(AiProviderType.LOCALAI, null);
    }
    throw new GeminiKeyNotConfiguredException(
        "No Gemini API key configured for your account. Add your key in AI Settings or enable"
            + " LocalAI.");
  }

  /**
   * Converts a persisted {@link UserGeminiSetting} entity into an API-safe {@link
   * GeminiKeyStatusDto}.
   *
   * <p>Evaluates {@link UserGeminiSetting#hasApiKey()}, exposes only the masked key (or empty
   * string when absent), attaches the server's LocalAI configuration flags and model names, and
   * normalizes the stored AI provider preference.
   *
   * @param setting persisted user setting entity to convert
   * @return status DTO suitable for client responses without exposing encrypted or plaintext keys
   */
  private GeminiKeyStatusDto toStatusDto(UserGeminiSetting setting) {
    boolean hasKey = setting.hasApiKey();
    return new GeminiKeyStatusDto(
        hasKey,
        hasKey ? setting.getMaskedApiKey() : "",
        setting.getUpdatedAt(),
        localAiProperties.enabled(),
        localAiProperties.model(),
        localAiProperties.textModel(),
        AiProviderType.normalizePreference(setting.getAiProviderPreference()));
  }
}
