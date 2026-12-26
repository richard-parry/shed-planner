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

  public AuthResponse login(LoginRequest request) {
    return authenticate(
        "/api/v1/auth/login", "/api/auth/login", request, "Invalid username or password");
  }

  public AuthResponse register(RegisterRequest request) {
    return authenticate(
        "/api/v1/auth/register",
        "/api/auth/register",
        request,
        "Unable to create account with provided details");
  }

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

  private void handleCommonAuthResponseError(
      RestClientResponseException ex, String clientErrorMessage) {
    if (!ex.getStatusCode().is5xxServerError() || !authFallbackEnabled) {
      throw new RemoteServiceException(ex.getStatusCode().value(), clientErrorMessage, ex);
    }
    LOGGER.warn(
        "Common auth returned HTTP {}; falling back to legacy auth", ex.getStatusCode().value());
  }

  private static Optional<AuthResponse> toAuthResponse(CommonTokenPayload payload) {
    if (payload == null || payload.accessToken() == null || payload.user() == null) {
      return Optional.empty();
    }
    return Optional.of(
        new AuthResponse(payload.accessToken(), payload.user().id(), payload.user().username()));
  }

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
