package com.shedplanner.jsf.web;

import com.shedplanner.jsf.client.AuthServiceClient;
import com.shedplanner.jsf.client.RemoteServiceException;
import com.shedplanner.jsf.dto.AuthResponse;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
public class SsoController {

  private final AuthServiceClient authServiceClient;
  private final UserSessionBean userSession;

  public SsoController(AuthServiceClient authServiceClient, UserSessionBean userSession) {
    this.authServiceClient = authServiceClient;
    this.userSession = userSession;
  }

  /**
   * Handles {@code GET /sso} callbacks by exchanging a single-sign-on code for a user session.
   *
   * <p>Redirects immediately to {@code /login.xhtml} if {@code code} is {@code null} or blank.
   * Otherwise trims the code, exchanges it via {@link AuthServiceClient#exchangeSsoCode(String)},
   * stores the returned credentials in {@link UserSessionBean#login(AuthResponse)}, and redirects
   * to {@code /projects.xhtml}; if the remote exchange raises {@link RemoteServiceException},
   * redirects back to {@code /login.xhtml}.
   *
   * @param code optional one-time SSO authorization code from the query string
   * @return Spring MVC redirect view name targeting {@code /projects.xhtml} or {@code /login.xhtml}
   */
  @GetMapping("/sso")
  public String ssoLogin(@RequestParam(name = "code", required = false) String code) {
    if (code == null || code.isBlank()) {
      return "redirect:/login.xhtml";
    }
    try {
      AuthResponse authResponse = authServiceClient.exchangeSsoCode(code.trim());
      userSession.login(authResponse);
      return "redirect:/projects.xhtml";
    } catch (RemoteServiceException ex) {
      return "redirect:/login.xhtml";
    }
  }
}
