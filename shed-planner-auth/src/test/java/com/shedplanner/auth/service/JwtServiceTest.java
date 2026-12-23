package com.shedplanner.auth.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.shedplanner.auth.domain.UserAccount;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class JwtServiceTest {

  private static final String SECRET =
      "dGVzdC1qd3Qtc2VjcmV0LWtleS1mb3ItYXV0aC1zZXJ2aWNlLXRlc3RzLW9ubHktMjAyNg==";

  @Test
  void generateAndParseValidToken() {
    JwtService jwtService = new JwtService(new JwtProperties(SECRET, 60_000L));
    UUID userId = UUID.randomUUID();
    UserAccount user =
        UserAccount.builder()
            .id(userId)
            .username("alice")
            .email("alice@example.com")
            .passwordHash("hashed")
            .createdAt(Instant.now())
            .build();

    String token = jwtService.generateToken(user);
    Optional<JwtService.TokenClaims> parsed = jwtService.parseToken(token);

    assertThat(parsed).isPresent();
    assertThat(parsed.get().userId()).isEqualTo(userId.toString());
    assertThat(parsed.get().username()).isEqualTo("alice");
  }

  @Test
  void parseReturnsEmptyForExpiredToken() {
    JwtService jwtService = new JwtService(new JwtProperties(SECRET, -1_000L));
    UserAccount user =
        UserAccount.builder()
            .id(UUID.randomUUID())
            .username("alice")
            .email("alice@example.com")
            .passwordHash("hashed")
            .createdAt(Instant.now())
            .build();

    String expiredToken = jwtService.generateToken(user);

    assertThat(jwtService.parseToken(expiredToken)).isEmpty();
  }

  @Test
  void parseReturnsEmptyForNullBlankOrMalformedToken() {
    JwtService jwtService = new JwtService(new JwtProperties(SECRET, 60_000L));

    assertThat(jwtService.parseToken(null)).isEmpty();
    assertThat(jwtService.parseToken("   ")).isEmpty();
    assertThat(jwtService.parseToken("not-a-jwt")).isEmpty();
  }
}
