package com.shedplanner.planner.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.shedplanner.planner.config.GeminiProperties;
import java.util.Base64;
import org.junit.jupiter.api.Test;

class ApiKeyCryptoServiceTest {

  private final ApiKeyCryptoService cryptoService =
      new ApiKeyCryptoService(
          new GeminiProperties(
              "https://generativelanguage.googleapis.com/v1beta",
              "gemini-nano-banana-2.1",
              "gemini-helium",
              "2026-05-20",
              "super-secret-encryption-key-for-tests",
              5,
              10));

  @Test
  void encryptsAndDecryptsRoundTripWithUniqueIv() {
    String rawKey = "AIzaSyExampleKeyValue987654";

    String firstEncrypted = cryptoService.encrypt(rawKey);
    String secondEncrypted = cryptoService.encrypt(rawKey);

    assertThat(firstEncrypted).isNotEqualTo(rawKey).isNotEqualTo(secondEncrypted);
    assertThat(cryptoService.decrypt(firstEncrypted)).isEqualTo(rawKey);
    assertThat(cryptoService.decrypt(secondEncrypted)).isEqualTo(rawKey);
  }

  @Test
  void rejectsInvalidOrTamperedPayloadsAndBlankSecret() {
    assertThatThrownBy(
            () ->
                new ApiKeyCryptoService(
                    new GeminiProperties(
                        "https://example.com",
                        "model",
                        "gemini-helium",
                        "2026-05-20",
                        "   ",
                        5,
                        10)))
        .isInstanceOf(IllegalStateException.class);

    assertThatThrownBy(() -> cryptoService.encrypt("  "))
        .isInstanceOf(IllegalArgumentException.class);

    assertThatThrownBy(() -> cryptoService.decrypt(""))
        .isInstanceOf(GeminiIntegrationException.class);

    String tooShort = Base64.getEncoder().encodeToString(new byte[8]);
    assertThatThrownBy(() -> cryptoService.decrypt(tooShort))
        .isInstanceOf(GeminiIntegrationException.class);

    String encrypted = cryptoService.encrypt("AIzaSyValidKey123456");
    byte[] bytes = Base64.getDecoder().decode(encrypted);
    bytes[bytes.length - 1] ^= 0x01;
    String tampered = Base64.getEncoder().encodeToString(bytes);
    assertThatThrownBy(() -> cryptoService.decrypt(tampered))
        .isInstanceOf(GeminiIntegrationException.class);
  }

  @Test
  void masksKeysSafely() {
    assertThat(cryptoService.maskKey(null)).isEqualTo("****");
    assertThat(cryptoService.maskKey("12345678")).isEqualTo("****");
    assertThat(cryptoService.maskKey("  AIzaSyTestValue1234  ")).isEqualTo("AIza...1234");
  }
}
