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

  /**
   * Authenticates the user with the submitted username and password.
   *
   * <p>Bound to the login form submit action. Sends a {@link LoginRequest} to {@code
   * authServiceClient.login}, stores the returned {@link AuthResponse} token and user identity in
   * {@code userSession}, and redirects to {@code /projects.xhtml}; on {@link
   * RemoteServiceException}, adds a Faces error message via {@code notifier} and returns {@code
   * null} to stay on the login view.
   *
   * @return redirect outcome to the projects page on success, or {@code null} on authentication
   *     failure
   */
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

  /**
   * Registers a new user account and signs the user into the session immediately.
   *
   * <p>Bound to the registration form submit action. Submits a {@link RegisterRequest} containing
   * {@code username}, {@code email}, and {@code password} to {@code authServiceClient.register},
   * populates {@code userSession} from the resulting {@link AuthResponse}, and redirects to {@code
   * /projects.xhtml}; catches {@link RemoteServiceException} to display the error via {@code
   * notifier} and keep the user on the form.
   *
   * @return redirect outcome to the projects page on success, or {@code null} if registration fails
   */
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

  /**
   * Clears the authenticated user session and H2 console cookie, then navigates to the login page.
   *
   * <p>Bound to the global navigation logout action. Resets token and user fields via {@code
   * userSession.logout()}, clears the {@code SHED_H2_TOKEN} cookie scoped to {@code /h2-console}
   * via {@code notifier.clearCookie}, and returns a redirect outcome to {@code /login.xhtml}.
   *
   * @return Faces redirect outcome pointing to {@code /login.xhtml}
   */
  public String logout() {
    userSession.logout();
    notifier.clearCookie("SHED_H2_TOKEN", "/h2-console");
    return "/login.xhtml?faces-redirect=true";
  }
}
