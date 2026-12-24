package com.shedplanner.service.service;

import com.shedplanner.service.config.GeminiProperties;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.stereotype.Service;

@Service
public final class ApiKeyCryptoService {

  private static final String CIPHER_ALGORITHM = "AES/GCM/NoPadding";
  private static final String KEY_ALGORITHM = "AES";
  private static final String DIGEST_ALGORITHM = "SHA-256";
  private static final int IV_LENGTH_BYTES = 12;
  private static final int TAG_LENGTH_BITS = 128;
  private static final int MIN_MASKABLE_LENGTH = 8;
  private static final SecureRandom SECURE_RANDOM = new SecureRandom();

  private final SecretKey secretKey;

  public ApiKeyCryptoService(GeminiProperties properties) {
    String secret = properties.encryptionSecret();
    if (secret == null || secret.isBlank()) {
      throw new IllegalStateException("shed.gemini.encryption-secret must be configured");
    }
    try {
      MessageDigest digest = MessageDigest.getInstance(DIGEST_ALGORITHM);
      byte[] keyBytes = digest.digest(secret.getBytes(StandardCharsets.UTF_8));
      this.secretKey = new SecretKeySpec(keyBytes, KEY_ALGORITHM);
    } catch (GeneralSecurityException ex) {
      throw new IllegalStateException("Unable to initialize AES-256 key derivation", ex);
    }
  }

  public String encrypt(String plaintext) {
    if (plaintext == null || plaintext.isBlank()) {
      throw new IllegalArgumentException("API key cannot be blank");
    }
    byte[] iv = new byte[IV_LENGTH_BYTES];
    SECURE_RANDOM.nextBytes(iv);
    try {
      Cipher cipher = Cipher.getInstance(CIPHER_ALGORITHM);
      cipher.init(Cipher.ENCRYPT_MODE, secretKey, new GCMParameterSpec(TAG_LENGTH_BITS, iv));
      byte[] ciphertext = cipher.doFinal(plaintext.getBytes(StandardCharsets.UTF_8));
      ByteBuffer buffer = ByteBuffer.allocate(iv.length + ciphertext.length);
      buffer.put(iv);
      buffer.put(ciphertext);
      return Base64.getEncoder().encodeToString(buffer.array());
    } catch (GeneralSecurityException ex) {
      throw new GeminiIntegrationException("Unable to encrypt Gemini API key", ex);
    }
  }

  public String decrypt(String encoded) {
    if (encoded == null || encoded.isBlank()) {
      throw new GeminiIntegrationException("Stored Gemini API key payload is empty");
    }
    try {
      byte[] combined = Base64.getDecoder().decode(encoded);
      if (combined.length <= IV_LENGTH_BYTES) {
        throw new GeminiIntegrationException("Stored Gemini API key payload is invalid");
      }
      byte[] iv = new byte[IV_LENGTH_BYTES];
      byte[] ciphertext = new byte[combined.length - IV_LENGTH_BYTES];
      ByteBuffer buffer = ByteBuffer.wrap(combined);
      buffer.get(iv);
      buffer.get(ciphertext);
      Cipher cipher = Cipher.getInstance(CIPHER_ALGORITHM);
      cipher.init(Cipher.DECRYPT_MODE, secretKey, new GCMParameterSpec(TAG_LENGTH_BITS, iv));
      byte[] plaintext = cipher.doFinal(ciphertext);
      return new String(plaintext, StandardCharsets.UTF_8);
    } catch (GeneralSecurityException | IllegalArgumentException ex) {
      throw new GeminiIntegrationException("Unable to decrypt stored Gemini API key", ex);
    }
  }

  public String maskKey(String rawKey) {
    if (rawKey == null) {
      return "****";
    }
    String trimmed = rawKey.trim();
    if (trimmed.length() <= MIN_MASKABLE_LENGTH) {
      return "****";
    }
    return trimmed.substring(0, 4) + "..." + trimmed.substring(trimmed.length() - 4);
  }
}
