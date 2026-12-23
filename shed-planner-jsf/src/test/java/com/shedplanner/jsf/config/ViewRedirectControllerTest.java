package com.shedplanner.jsf.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class ViewRedirectControllerTest {

  @Test
  void redirectsRootToLoginPage() {
    ViewRedirectController controller = new ViewRedirectController();
    assertThat(controller.redirectToLogin()).isEqualTo("redirect:/login.xhtml");
  }
}
