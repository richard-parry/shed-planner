package com.shedplanner.jsf.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.shedplanner.jsf.client.AuthServiceClient;
import com.shedplanner.jsf.client.RemoteServiceException;
import com.shedplanner.jsf.dto.AuthResponse;
import org.junit.jupiter.api.Test;

class SsoControllerTest {

  @Test
  void redirectsToProjectsWhenSsoCodeIsValid() {
    AuthServiceClient client = mock(AuthServiceClient.class);
    UserSessionBean session = new UserSessionBean("admin");
    AuthResponse auth = new AuthResponse("tok-1", "u1", "alice");
    when(client.exchangeSsoCode("good-code")).thenReturn(auth);

    SsoController controller = new SsoController(client, session);
    String view = controller.ssoLogin(" good-code ");

    assertThat(view).isEqualTo("redirect:/projects.xhtml");
    assertThat(session.isLoggedIn()).isTrue();
    assertThat(session.getUsername()).isEqualTo("alice");
    verify(client).exchangeSsoCode("good-code");
  }

  @Test
  void redirectsToLoginWhenCodeIsBlankOrInvalid() {
    AuthServiceClient client = mock(AuthServiceClient.class);
    UserSessionBean session = new UserSessionBean("admin");
    when(client.exchangeSsoCode("expired-code"))
        .thenThrow(new RemoteServiceException(401, "Invalid or expired SSO code", null));

    SsoController controller = new SsoController(client, session);
    assertThat(controller.ssoLogin(null)).isEqualTo("redirect:/login.xhtml");
    assertThat(controller.ssoLogin("   ")).isEqualTo("redirect:/login.xhtml");
    verifyNoInteractions(client);

    assertThat(controller.ssoLogin("expired-code")).isEqualTo("redirect:/login.xhtml");
    assertThat(session.isLoggedIn()).isFalse();
  }
}
