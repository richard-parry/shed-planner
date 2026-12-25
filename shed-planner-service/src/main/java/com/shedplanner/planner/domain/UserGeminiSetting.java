package com.shedplanner.planner.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "user_gemini_settings")
@Getter
@Setter
@NoArgsConstructor
public class UserGeminiSetting {

  @Id
  @Column(name = "owner_id", nullable = false, length = 64)
  private String ownerId;

  @Column(name = "encrypted_api_key", nullable = false, length = 1024)
  private String encryptedApiKey;

  @Column(name = "masked_api_key", nullable = false, length = 32)
  private String maskedApiKey;

  @Column(name = "updated_at", nullable = false)
  private Instant updatedAt;

  public UserGeminiSetting(
      String ownerId, String encryptedApiKey, String maskedApiKey, Instant updatedAt) {
    this.ownerId = ownerId;
    this.encryptedApiKey = encryptedApiKey;
    this.maskedApiKey = maskedApiKey;
    this.updatedAt = updatedAt;
  }
}
