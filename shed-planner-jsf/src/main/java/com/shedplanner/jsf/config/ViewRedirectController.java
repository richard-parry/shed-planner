package com.shedplanner.jsf.config;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class ViewRedirectController {

  /**
   * Redirects root application requests ({@code /}) to the JSF login page.
   *
   * <p>Returns a Spring MVC redirect view name targeting {@code /login.xhtml} so users landing on
   * the context root are routed directly into the authentication flow.
   *
   * @return Spring MVC redirect instruction {@code "redirect:/login.xhtml"}
   */
  @GetMapping("/")
  public String redirectToLogin() {
    return "redirect:/login.xhtml";
  }
}
