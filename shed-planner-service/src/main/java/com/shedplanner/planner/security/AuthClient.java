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

  /**
   * Validates a bearer token against the configured authentication service(s).
   *
   * <p>Used by request authentication filters to resolve an incoming bearer token into an {@link
   * AuthenticatedUser}. Returns empty immediately for {@code null} or blank tokens; otherwise, if
   * {@code commonEnabled} is true and {@code commonAuthRestClient} is configured, it attempts
   * common-auth introspection first via {@code validateViaCommonAuth(String)}. If that yields no
   * user and {@code fallbackEnabled} is true, it falls back to {@code
   * validateViaLegacyAuth(String)}.
   *
   * @param token raw bearer token string (without the {@code Bearer } prefix)
   * @return an {@link Optional} containing the authenticated user if valid, or empty otherwise
   */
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

  /**
   * Validates a bearer token against the legacy auth service endpoint.
   *
   * <p>Used as the primary validator when common auth is disabled or as a fallback when common auth
   * does not return a user. Issues a GET request to {@code /api/auth/validate} with an {@code
   * Authorization: Bearer <token>} header and returns an {@link AuthenticatedUser} when the {@code
   * ValidationPayload} has {@code valid == true} and a non-null {@code userId}; catches {@link
   * RestClientException}, logs at debug level, and returns {@link Optional#empty()}.
   *
   * @param token raw bearer token to validate
   * @return an {@link Optional} containing the resolved user, or empty on invalid token or error
   */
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

  /**
   * Validates a bearer token using the common auth introspection endpoint.
   *
   * <p>Used as the preferred token validation path when {@code commonEnabled} is active. Sends a
   * JSON POST request to {@code /api/v1/auth/introspect} with {@code {"token": token}} and maps the
   * {@code CommonIntrospectPayload} subject ({@code sub}) and {@code username} into an {@link
   * AuthenticatedUser} when {@code isUsable()} holds; catches {@link RestClientException}, logs at
   * debug level, and returns {@link Optional#empty()}.
   *
   * @param token raw bearer token to introspect
   * @return an {@link Optional} containing the resolved user, or empty if inactive or unreachable
   */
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
    /**
     * Checks whether the introspection payload represents a usable authenticated identity.
     *
     * <p>Used by {@code validateViaCommonAuth(String)} before constructing an {@link
     * AuthenticatedUser}. Returns {@code true} only when {@code active} is true and both {@code
     * sub} and {@code username} are non-null and non-blank.
     *
     * @return {@code true} if the token is active and carries non-blank subject and username claims
     */
    boolean isUsable() {
      return active && sub != null && !sub.isBlank() && username != null && !username.isBlank();
    }
  }
}
