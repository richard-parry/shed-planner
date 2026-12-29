package com.shedplanner.planner.service;

import com.shedplanner.planner.config.GeminiProperties;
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

  /**
   * Initializes the AES-256-GCM key used to encrypt and decrypt stored Gemini API keys.
   *
   * <p>Validates that {@code properties.encryptionSecret()} is non-null and non-blank, then hashes
   * its UTF-8 bytes with SHA-256 to derive a fixed 256-bit {@link SecretKeySpec} for AES.
   *
   * @param properties configuration properties supplying the master encryption secret
   * @throws IllegalStateException if the encryption secret is missing/blank or SHA-256 is
   *     unavailable
   */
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

  /**
   * Encrypts a plaintext Gemini API key for persistent storage.
   *
   * <p>Used when saving user-provided API keys so secrets are never stored in cleartext. Generates
   * a fresh 12-byte random IV via {@link SecureRandom}, encrypts the UTF-8 plaintext using
   * AES/GCM/NoPadding with a 128-bit authentication tag, prepends the IV to the ciphertext, and
   * Base64-encodes the combined byte payload.
   *
   * @param plaintext the raw API key to encrypt; must not be {@code null} or blank
   * @return the Base64-encoded IV-prefixed AES-GCM ciphertext
   * @throws IllegalArgumentException if {@code plaintext} is {@code null} or blank
   * @throws GeminiIntegrationException if cipher initialization or encryption fails
   */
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

  /**
   * Decrypts a previously encrypted Base64-encoded Gemini API key payload.
   *
   * <p>Used when resolving a user's stored API key for outbound Gemini requests. Base64-decodes
   * {@code encoded}, verifies the payload exceeds the 12-byte IV length, splits the leading IV from
   * the ciphertext, decrypts using AES/GCM/NoPadding with a 128-bit authentication tag, and decodes
   * the result as UTF-8.
   *
   * @param encoded the Base64-encoded IV-prefixed ciphertext produced by {@link #encrypt(String)}
   * @return the decrypted UTF-8 plaintext API key
   * @throws GeminiIntegrationException if {@code encoded} is blank, malformed, too short, or fails
   *     AES-GCM authentication/decryption
   */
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

  /**
   * Produces a redacted display string for an API key suitable for UI status responses.
   *
   * <p>Used so users can verify which key is configured without exposing the full secret. Trims
   * {@code rawKey} and returns {@code "****"} when it is {@code null} or has length {@code <= 8};
   * otherwise preserves only the first 4 and last 4 characters separated by {@code "..."}.
   *
   * @param rawKey the raw API key string to mask, which may be {@code null}
   * @return the masked representation (for example, {@code "AIza...9xYz"} or {@code "****"})
   */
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
