package com.shedplanner.planner.controller;

import com.shedplanner.planner.dto.ErrorResponse;
import com.shedplanner.planner.security.AuthClient;
import com.shedplanner.planner.security.AuthTokenFilter;
import com.shedplanner.planner.security.AuthenticatedUser;
import java.net.URI;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class H2ConsoleAuthController {

  private final AuthClient authClient;
  private final String adminUsername;
  private final boolean cookieSecure;

  public H2ConsoleAuthController(
      AuthClient authClient,
      @Value("${shed.admin.username:admin}") String adminUsername,
      @Value("${shed.h2.cookie-secure:false}") boolean cookieSecure) {
    this.authClient = authClient;
    this.adminUsername = adminUsername;
    this.cookieSecure = cookieSecure;
  }

  /**
   * Exchanges a valid administrator bearer token submitted via form POST for an HTTP-only H2
   * console cookie and redirects to {@code /h2-console}.
   *
   * <p>Rejects null or blank tokens with HTTP 401 Unauthorized, validates the trimmed token via
   * {@code authClient.validateBearerToken} (returning 401 if empty), verifies that the
   * authenticated username matches {@code adminUsername} (returning 403 Forbidden otherwise), sets
   * an HTTP-only {@code ResponseCookie} named {@code AuthTokenFilter.H2_TOKEN_COOKIE} scoped to
   * {@code /h2-console} with {@code SameSite=Lax} and configurable {@code Secure} flag, and returns
   * HTTP 303 See Other pointing to {@code /h2-console}.
   *
   * @param token optional form-encoded bearer token submitted by the admin user
   * @return HTTP 303 redirect with {@code Set-Cookie} on success, or HTTP 401/403 {@code
   *     ErrorResponse} on authentication or authorization failure
   */
  @PostMapping(path = "/h2-console-auth", consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE)
  public ResponseEntity<?> authenticateH2Console(
      @RequestParam(name = "token", required = false) String token) {
    if (token == null || token.isBlank()) {
      return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
          .body(new ErrorResponse("UNAUTHORIZED", "Authentication required"));
    }
    String trimmedToken = token.trim();
    Optional<AuthenticatedUser> validated = authClient.validateBearerToken(trimmedToken);
    if (validated.isEmpty()) {
      return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
          .body(new ErrorResponse("UNAUTHORIZED", "Invalid or expired token"));
    }
    AuthenticatedUser user = validated.get();
    if (!adminUsername.equals(user.username())) {
      return ResponseEntity.status(HttpStatus.FORBIDDEN)
          .body(new ErrorResponse("FORBIDDEN", "Administrator access required"));
    }
    ResponseCookie cookie =
        ResponseCookie.from(AuthTokenFilter.H2_TOKEN_COOKIE, trimmedToken)
            .httpOnly(true)
            .secure(cookieSecure)
            .sameSite("Lax")
            .path("/h2-console")
            .build();
    return ResponseEntity.status(HttpStatus.SEE_OTHER)
        .header(HttpHeaders.SET_COOKIE, cookie.toString())
        .location(URI.create("/h2-console"))
        .build();
  }
}
