package com.shedplanner.auth.service;

import com.shedplanner.auth.domain.UserAccount;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import java.time.Instant;
import java.util.Date;
import java.util.Optional;
import javax.crypto.SecretKey;
import org.springframework.stereotype.Service;

@Service
public final class JwtService {

  private static final String USER_ID_CLAIM = "uid";

  private final SecretKey signingKey;
  private final long expirationMs;

  public JwtService(JwtProperties properties) {
    byte[] keyBytes = Decoders.BASE64.decode(properties.secret());
    this.signingKey = Keys.hmacShaKeyFor(keyBytes);
    this.expirationMs = properties.expirationMs();
  }

  public String generateToken(UserAccount user) {
    Instant now = Instant.now();
    Instant expiry = now.plusMillis(expirationMs);
    return Jwts.builder()
        .subject(user.getUsername())
        .claim(USER_ID_CLAIM, user.getId().toString())
        .issuedAt(Date.from(now))
        .expiration(Date.from(expiry))
        .signWith(signingKey)
        .compact();
  }

  public Optional<TokenClaims> parseToken(String token) {
    if (token == null || token.isBlank()) {
      return Optional.empty();
    }
    try {
      Claims claims =
          Jwts.parser().verifyWith(signingKey).build().parseSignedClaims(token).getPayload();
      String username = claims.getSubject();
      String userId = claims.get(USER_ID_CLAIM, String.class);
      if (username == null || username.isBlank() || userId == null || userId.isBlank()) {
        return Optional.empty();
      }
      return Optional.of(new TokenClaims(userId, username));
    } catch (JwtException | IllegalArgumentException ex) {
      return Optional.empty();
    }
  }

  public record TokenClaims(String userId, String username) {}
}
