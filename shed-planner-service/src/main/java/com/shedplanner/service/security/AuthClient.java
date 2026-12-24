package com.shedplanner.service.security;

import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Component
public class AuthClient {

  private static final Logger LOGGER = LoggerFactory.getLogger(AuthClient.class);

  private final RestClient authRestClient;

  public AuthClient(@Qualifier("authRestClient") RestClient authRestClient) {
    this.authRestClient = authRestClient;
  }

  public Optional<AuthenticatedUser> validateBearerToken(String token) {
    if (token == null || token.isBlank()) {
      return Optional.empty();
    }
    try {
      ValidationPayload payload =
          authRestClient
              .get()
              .uri("/api/auth/validate")
              .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
              .retrieve()
              .body(ValidationPayload.class);
      if (payload != null && payload.valid() && payload.userId() != null) {
        return Optional.of(new AuthenticatedUser(payload.userId(), payload.username()));
      }
      return Optional.empty();
    } catch (RestClientException ex) {
      LOGGER.debug(
          "Token validation failed against auth service: {}", ex.getClass().getSimpleName());
      return Optional.empty();
    }
  }

  record ValidationPayload(boolean valid, String userId, String username) {}
}
