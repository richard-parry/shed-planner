package com.shedplanner.jsf.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.shedplanner.jsf.client.AuthServiceClient;
import com.shedplanner.jsf.client.RemoteServiceException;
import com.shedplanner.jsf.dto.AuthResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class AuthBeanTest {

  private AuthServiceClient client;
  private UserSessionBean session;
  private FacesNotifier notifier;
  private AuthBean authBean;

  @BeforeEach
  void setUp() {
    client = mock(AuthServiceClient.class);
    session = new UserSessionBean("admin");
    notifier = mock(FacesNotifier.class);
    authBean = new AuthBean(client, session, notifier);
    authBean.setUsername("alice");
    authBean.setEmail("alice@example.com");
    authBean.setPassword("password123");
  }

  @Test
  void loginAndRegisterRedirectOnSuccess() {
    when(client.login(any())).thenReturn(new AuthResponse("t1", "u1", "alice"));
    when(client.register(any())).thenReturn(new AuthResponse("t2", "u1", "alice"));

    assertThat(authBean.login()).isEqualTo("/projects.xhtml?faces-redirect=true");
    assertThat(session.getToken()).isEqualTo("t1");

    assertThat(authBean.register()).isEqualTo("/projects.xhtml?faces-redirect=true");
    assertThat(session.getToken()).isEqualTo("t2");

    assertThat(authBean.logout()).isEqualTo("/login.xhtml?faces-redirect=true");
    assertThat(session.isLoggedIn()).isFalse();
    verify(notifier).clearCookie("SHED_H2_TOKEN", "/h2-console");
  }

  @Test
  void loginAndRegisterReportErrorsOnFailure() {
    when(client.login(any())).thenThrow(new RemoteServiceException(401, "Bad credentials", null));
    when(client.register(any())).thenThrow(new RemoteServiceException(409, "Already exists", null));

    assertThat(authBean.login()).isNull();
    verify(notifier).addError("Bad credentials");

    assertThat(authBean.register()).isNull();
    verify(notifier).addError("Already exists");
  }
}
