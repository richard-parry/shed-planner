package com.shedplanner.jsf.client;

import com.shedplanner.jsf.dto.AuthResponse;
import com.shedplanner.jsf.dto.LoginRequest;
import com.shedplanner.jsf.dto.RegisterRequest;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

@Component
public class AuthServiceClient {

  private final RestClient authRestClient;

  public AuthServiceClient(@Qualifier("authRestClient") RestClient authRestClient) {
    this.authRestClient = authRestClient;
  }

  public AuthResponse login(LoginRequest request) {
    try {
      return authRestClient
          .post()
          .uri("/api/auth/login")
          .contentType(MediaType.APPLICATION_JSON)
          .body(request)
          .retrieve()
          .body(AuthResponse.class);
    } catch (RestClientResponseException ex) {
      throw new RemoteServiceException(
          ex.getStatusCode().value(), "Invalid username or password", ex);
    } catch (RestClientException ex) {
      throw new RemoteServiceException(503, "Authentication service unavailable", ex);
    }
  }

  public AuthResponse register(RegisterRequest request) {
    try {
      return authRestClient
          .post()
          .uri("/api/auth/register")
          .contentType(MediaType.APPLICATION_JSON)
          .body(request)
          .retrieve()
          .body(AuthResponse.class);
    } catch (RestClientResponseException ex) {
      throw new RemoteServiceException(
          ex.getStatusCode().value(), "Unable to create account with provided details", ex);
    } catch (RestClientException ex) {
      throw new RemoteServiceException(503, "Authentication service unavailable", ex);
    }
  }
}
