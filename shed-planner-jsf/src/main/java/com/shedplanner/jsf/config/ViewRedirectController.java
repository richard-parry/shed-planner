package com.shedplanner.jsf.config;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class ViewRedirectController {

  @GetMapping("/")
  public String redirectToLogin() {
    return "redirect:/login.xhtml";
  }
}
