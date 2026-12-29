package com.shedplanner.jsf.client;

import com.shedplanner.jsf.config.ServiceClientProperties;
import com.shedplanner.jsf.dto.AuthResponse;
import com.shedplanner.jsf.dto.LoginRequest;
import com.shedplanner.jsf.dto.RegisterRequest;
import java.util.Map;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

@Component
public class AuthServiceClient {

  private static final Logger LOGGER = LoggerFactory.getLogger(AuthServiceClient.class);

  private final RestClient authRestClient;
  private final RestClient commonAuthRestClient;
  private final boolean commonAuthEnabled;
  private final boolean authFallbackEnabled;

  public AuthServiceClient(RestClient authRestClient) {
    this.authRestClient = authRestClient;
    this.commonAuthRestClient = null;
    this.commonAuthEnabled = false;
    this.authFallbackEnabled = true;
  }

  @Autowired
  public AuthServiceClient(
      @Qualifier("authRestClient") RestClient authRestClient,
      @Qualifier("commonAuthRestClient") RestClient commonAuthRestClient,
      ServiceClientProperties properties) {
    this.authRestClient = authRestClient;
    this.commonAuthRestClient = commonAuthRestClient;
    this.commonAuthEnabled = properties.commonAuthEnabled();
    this.authFallbackEnabled = properties.authFallbackEnabled();
  }

  /**
   * Authenticates an existing user with username and password credentials.
   *
   * <p>Delegates to {@code authenticate} using the common auth path {@code /api/v1/auth/login} and
   * legacy fallback path {@code /api/auth/login}, supplying a generic invalid-credentials message
   * for 4xx/5xx client error translation.
   *
   * @param request login credentials payload
   * @return {@link AuthResponse} containing the access token and authenticated user identity
   * @throws RemoteServiceException if authentication fails or all configured auth services are
   *     unavailable
   */
  public AuthResponse login(LoginRequest request) {
    return authenticate(
        "/api/v1/auth/login", "/api/auth/login", request, "Invalid username or password");
  }

  /**
   * Registers a new user account and returns its initial authentication session.
   *
   * <p>Delegates to {@code authenticate} targeting {@code /api/v1/auth/register} on common auth and
   * {@code /api/auth/register} on legacy auth, using a registration-specific fallback error
   * message.
   *
   * @param request account registration details
   * @return {@link AuthResponse} containing the access token and newly registered user identity
   * @throws RemoteServiceException if registration is rejected or the auth service is unavailable
   */
  public AuthResponse register(RegisterRequest request) {
    return authenticate(
        "/api/v1/auth/register",
        "/api/auth/register",
        request,
        "Unable to create account with provided details");
  }

  /**
   * Exchanges a single sign-on (SSO) authorization code for a session token.
   *
   * <p>Requires common authentication to be enabled and configured; otherwise immediately throws an
   * HTTP 503 {@link RemoteServiceException}. Posts {@code {"code": code}} to {@code
   * /api/v1/auth/sso-exchange} on {@code commonAuthRestClient} and maps the payload with {@code
   * toAuthResponse}, throwing HTTP 401 if the token payload is incomplete or rejected, or HTTP 503
   * on transport errors.
   *
   * @param code one-time SSO exchange code received from the identity callback
   * @return {@link AuthResponse} for the authenticated user
   * @throws RemoteServiceException if common auth is disabled (503), the code is invalid or expired
   *     (401 or remote status), or the service is unreachable (503)
   */
  public AuthResponse exchangeSsoCode(String code) {
    if (!commonAuthEnabled || commonAuthRestClient == null) {
      throw new RemoteServiceException(503, "Common authentication is not enabled for SSO", null);
    }
    try {
      CommonTokenPayload payload =
          commonAuthRestClient
              .post()
              .uri("/api/v1/auth/sso-exchange")
              .contentType(MediaType.APPLICATION_JSON)
              .body(Map.of("code", code))
              .retrieve()
              .body(CommonTokenPayload.class);
      return toAuthResponse(payload)
          .orElseThrow(() -> new RemoteServiceException(401, "Invalid or expired SSO code", null));
    } catch (RestClientResponseException ex) {
      throw new RemoteServiceException(
          ex.getStatusCode().value(), "Invalid or expired SSO code", ex);
    } catch (RestClientException ex) {
      throw new RemoteServiceException(503, "Authentication service unavailable", ex);
    }
  }

  /**
   * Executes an authentication request against common auth first and falls back to legacy auth.
   *
   * <p>When {@code commonAuthEnabled} is {@code true} and {@code commonAuthRestClient} is non-null,
   * attempts {@code tryCommonAuth}. If common auth yields a non-empty {@link AuthResponse}, it is
   * returned immediately; otherwise falls through to {@code callLegacyAuth} on {@code legacyPath}.
   *
   * @param commonPath endpoint path on the common authentication service
   * @param legacyPath endpoint path on the legacy authentication service
   * @param body request payload serialized as JSON
   * @param clientErrorMessage error message surfaced when the server rejects the credentials or
   *     request
   * @return authenticated {@link AuthResponse} from common or legacy auth
   * @throws RemoteServiceException if authentication is rejected or the auth services fail
   */
  private AuthResponse authenticate(
      String commonPath, String legacyPath, Object body, String clientErrorMessage) {
    if (commonAuthEnabled && commonAuthRestClient != null) {
      Optional<AuthResponse> commonResponse = tryCommonAuth(commonPath, body, clientErrorMessage);
      if (commonResponse.isPresent()) {
        return commonResponse.get();
      }
    }
    return callLegacyAuth(legacyPath, body, clientErrorMessage);
  }

  /**
   * Attempts an authentication call against the common authentication service.
   *
   * <p>Posts {@code body} to {@code commonPath} and converts the {@code CommonTokenPayload} via
   * {@code toAuthResponse}. HTTP error responses are passed to {@code
   * handleCommonAuthResponseError}, which returns normally only when 5xx fallback is allowed;
   * transport failures ({@link RestClientException}) either rethrow HTTP 503 when fallback is
   * disabled or log a warning and return {@link Optional#empty()} to trigger legacy fallback.
   *
   * @param commonPath endpoint path on {@code commonAuthRestClient}
   * @param body JSON request body
   * @param clientErrorMessage user-facing error message for non-fallback HTTP errors
   * @return {@link Optional} containing the {@link AuthResponse}, or empty when legacy fallback
   *     should be attempted
   * @throws RemoteServiceException if common auth rejects the request without fallback or fails
   *     while fallback is disabled
   */
  private Optional<AuthResponse> tryCommonAuth(
      String commonPath, Object body, String clientErrorMessage) {
    try {
      CommonTokenPayload payload =
          commonAuthRestClient
              .post()
              .uri(commonPath)
              .contentType(MediaType.APPLICATION_JSON)
              .body(body)
              .retrieve()
              .body(CommonTokenPayload.class);
      return toAuthResponse(payload);
    } catch (RestClientResponseException ex) {
      handleCommonAuthResponseError(ex, clientErrorMessage);
      return Optional.empty();
    } catch (RestClientException ex) {
      if (!authFallbackEnabled) {
        throw new RemoteServiceException(503, "Authentication service unavailable", ex);
      }
      LOGGER.warn(
          "Common auth unavailable ({}); falling back to legacy auth",
          ex.getClass().getSimpleName());
      return Optional.empty();
    }
  }

  /**
   * Decides whether an HTTP error from common auth should fail immediately or fall back to legacy.
   *
   * <p>Throws {@link RemoteServiceException} with the remote status code and {@code
   * clientErrorMessage} for non-5xx responses (such as 400/401/409) or whenever {@code
   * authFallbackEnabled} is {@code false}. Only 5xx errors with fallback enabled are suppressed
   * after logging a warning so the caller can invoke legacy auth.
   *
   * @param ex HTTP error response received from common auth
   * @param clientErrorMessage message propagated when rethrowing as {@link RemoteServiceException}
   * @throws RemoteServiceException when fallback does not apply for the given response
   */
  private void handleCommonAuthResponseError(
      RestClientResponseException ex, String clientErrorMessage) {
    if (!ex.getStatusCode().is5xxServerError() || !authFallbackEnabled) {
      throw new RemoteServiceException(ex.getStatusCode().value(), clientErrorMessage, ex);
    }
    LOGGER.warn(
        "Common auth returned HTTP {}; falling back to legacy auth", ex.getStatusCode().value());
  }

  /**
   * Converts a common auth token response payload into an {@link AuthResponse}.
   *
   * <p>Validates that {@code payload}, {@code payload.accessToken()}, and {@code payload.user()}
   * are all non-null, returning {@link Optional#empty()} if any required field is missing.
   *
   * @param payload deserialized response payload from the common auth service
   * @return {@link Optional} wrapping the mapped {@link AuthResponse}, or empty if incomplete
   */
  private static Optional<AuthResponse> toAuthResponse(CommonTokenPayload payload) {
    if (payload == null || payload.accessToken() == null || payload.user() == null) {
      return Optional.empty();
    }
    return Optional.of(
        new AuthResponse(payload.accessToken(), payload.user().id(), payload.user().username()));
  }

  /**
   * Sends an authentication request directly to the legacy authentication service.
   *
   * <p>Posts {@code body} as JSON to {@code legacyPath} on {@code authRestClient} and maps any
   * {@link RestClientResponseException} to a {@link RemoteServiceException} with {@code
   * clientErrorMessage}, or any {@link RestClientException} to HTTP 503.
   *
   * @param legacyPath endpoint path on the legacy auth service
   * @param body JSON request payload
   * @param clientErrorMessage message used when the legacy service returns an HTTP error status
   * @return {@link AuthResponse} returned by the legacy auth service
   * @throws RemoteServiceException if the legacy service returns an error status or is unreachable
   */
  private AuthResponse callLegacyAuth(String legacyPath, Object body, String clientErrorMessage) {
    try {
      return authRestClient
          .post()
          .uri(legacyPath)
          .contentType(MediaType.APPLICATION_JSON)
          .body(body)
          .retrieve()
          .body(AuthResponse.class);
    } catch (RestClientResponseException ex) {
      throw new RemoteServiceException(ex.getStatusCode().value(), clientErrorMessage, ex);
    } catch (RestClientException ex) {
      throw new RemoteServiceException(503, "Authentication service unavailable", ex);
    }
  }

  record CommonTokenPayload(String accessToken, CommonUserPayload user) {}

  record CommonUserPayload(String id, String username) {}
}
