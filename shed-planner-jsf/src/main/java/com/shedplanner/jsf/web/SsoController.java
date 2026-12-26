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
