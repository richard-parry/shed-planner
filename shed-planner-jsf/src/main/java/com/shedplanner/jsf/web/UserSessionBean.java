package com.shedplanner.jsf.web;

import com.shedplanner.jsf.dto.AuthResponse;
import java.io.Serial;
import java.io.Serializable;
import lombok.Getter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.context.annotation.SessionScope;

@Component("userSession")
@SessionScope
public class UserSessionBean implements Serializable {

  @Serial private static final long serialVersionUID = 1L;

  private final String adminUsername;

  @Getter private String token;
  @Getter private String userId;
  @Getter private String username;

  public UserSessionBean(@Value("${shed.admin.username:admin}") String adminUsername) {
    this.adminUsername = adminUsername;
  }

  /**
   * Populates this session bean with authenticated user credentials after login or SSO exchange.
   *
   * <p>Copies the bearer {@code token}, {@code userId}, and {@code username} from {@code
   * authResponse} into the session-scoped fields.
   *
   * @param authResponse authentication payload returned by the auth service
   */
  public void login(AuthResponse authResponse) {
    this.token = authResponse.token();
    this.userId = authResponse.userId();
    this.username = authResponse.username();
  }

  /**
   * Clears the authenticated user's state from this session bean on sign-out.
   *
   * <p>Resets {@code token}, {@code userId}, and {@code username} to empty strings.
   */
  public void logout() {
    this.token = "";
    this.userId = "";
    this.username = "";
  }

  /**
   * Checks whether the current HTTP session has an active authenticated user.
   *
   * <p>Returns {@code true} when {@code token} is non-null and not blank.
   *
   * @return {@code true} if a session token is present
   */
  public boolean isLoggedIn() {
    return token != null && !token.isBlank();
  }

  /**
   * Checks whether the currently signed-in user has administrator privileges.
   *
   * <p>Verifies {@link #isLoggedIn()} is {@code true} and checks that {@code username} equals the
   * configured {@code adminUsername}.
   *
   * @return {@code true} if the current user is logged in as the configured administrator
   */
  public boolean isAdmin() {
    return isLoggedIn() && adminUsername.equals(username);
  }
}
