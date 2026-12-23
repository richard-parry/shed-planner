package com.shedplanner.jsf.web;

import com.shedplanner.jsf.client.AuthServiceClient;
import com.shedplanner.jsf.client.RemoteServiceException;
import com.shedplanner.jsf.dto.AuthResponse;
import com.shedplanner.jsf.dto.LoginRequest;
import com.shedplanner.jsf.dto.RegisterRequest;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.Setter;
import org.springframework.stereotype.Component;
import org.springframework.web.context.annotation.RequestScope;

@Component("authBean")
@RequestScope
@RequiredArgsConstructor
public class AuthBean {

  private final AuthServiceClient authServiceClient;
  private final UserSessionBean userSession;
  private final FacesNotifier notifier;

  @Getter @Setter private String username;
  @Getter @Setter private String email;
  @Getter @Setter private String password;

  public String login() {
    try {
      AuthResponse response = authServiceClient.login(new LoginRequest(username, password));
      userSession.login(response);
      return "/projects.xhtml?faces-redirect=true";
    } catch (RemoteServiceException ex) {
      notifier.addError(ex.getMessage());
      return null;
    }
  }

  public String register() {
    try {
      AuthResponse response =
          authServiceClient.register(new RegisterRequest(username, email, password));
      userSession.login(response);
      return "/projects.xhtml?faces-redirect=true";
    } catch (RemoteServiceException ex) {
      notifier.addError(ex.getMessage());
      return null;
    }
  }

  public String logout() {
    userSession.logout();
    notifier.clearCookie("SHED_H2_TOKEN", "/h2-console");
    return "/login.xhtml?faces-redirect=true";
  }
}
