package com.shedplanner.planner.security;

import java.util.Map;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Component
public class AuthClient {

  private static final Logger LOGGER = LoggerFactory.getLogger(AuthClient.class);

  private final RestClient authRestClient;
  private final RestClient commonAuthRestClient;
  private final boolean commonEnabled;
  private final boolean fallbackEnabled;

  public AuthClient(RestClient authRestClient) {
    this(authRestClient, null, false, true);
  }

  @Autowired
  public AuthClient(
      @Qualifier("authRestClient") RestClient authRestClient,
      @Qualifier("commonAuthRestClient") RestClient commonAuthRestClient,
      @Value("${shed.auth.common-enabled:true}") boolean commonEnabled,
      @Value("${shed.auth.fallback-enabled:true}") boolean fallbackEnabled) {
    this.authRestClient = authRestClient;
    this.commonAuthRestClient = commonAuthRestClient;
    this.commonEnabled = commonEnabled;
    this.fallbackEnabled = fallbackEnabled;
  }

  public Optional<AuthenticatedUser> validateBearerToken(String token) {
    if (token == null || token.isBlank()) {
      return Optional.empty();
    }
    if (commonEnabled && commonAuthRestClient != null) {
      Optional<AuthenticatedUser> commonUser = validateViaCommonAuth(token);
      if (commonUser.isPresent()) {
        return commonUser;
      }
    }
    return fallbackEnabled ? validateViaLegacyAuth(token) : Optional.empty();
  }

  private Optional<AuthenticatedUser> validateViaLegacyAuth(String token) {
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

  private Optional<AuthenticatedUser> validateViaCommonAuth(String token) {
    try {
      CommonIntrospectPayload payload =
          commonAuthRestClient
              .post()
              .uri("/api/v1/auth/introspect")
              .contentType(MediaType.APPLICATION_JSON)
              .body(Map.of("token", token))
              .retrieve()
              .body(CommonIntrospectPayload.class);
      if (payload != null && payload.isUsable()) {
        return Optional.of(new AuthenticatedUser(payload.sub(), payload.username()));
      }
      return Optional.empty();
    } catch (RestClientException ex) {
      LOGGER.debug(
          "Common auth introspection unavailable ({}); falling back if enabled",
          ex.getClass().getSimpleName());
      return Optional.empty();
    }
  }

  record ValidationPayload(boolean valid, String userId, String username) {}

  record CommonIntrospectPayload(boolean active, String sub, String username) {
    boolean isUsable() {
      return active && sub != null && !sub.isBlank() && username != null && !username.isBlank();
    }
  }
}
