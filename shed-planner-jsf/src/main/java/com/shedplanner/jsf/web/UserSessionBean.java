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

  public void login(AuthResponse authResponse) {
    this.token = authResponse.token();
    this.userId = authResponse.userId();
    this.username = authResponse.username();
  }

  public void logout() {
    this.token = "";
    this.userId = "";
    this.username = "";
  }

  public boolean isLoggedIn() {
    return token != null && !token.isBlank();
  }

  public boolean isAdmin() {
    return isLoggedIn() && adminUsername.equals(username);
  }
}
