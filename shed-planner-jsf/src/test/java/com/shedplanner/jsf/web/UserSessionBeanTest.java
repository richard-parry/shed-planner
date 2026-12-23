package com.shedplanner.jsf.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.shedplanner.jsf.dto.AuthResponse;
import org.junit.jupiter.api.Test;

class UserSessionBeanTest {

  @Test
  void loginLogoutAndAdminCheckUpdateSessionState() {
    UserSessionBean session = new UserSessionBean("admin");
    assertThat(session.isLoggedIn()).isFalse();
    assertThat(session.isAdmin()).isFalse();

    session.login(new AuthResponse("tok", "u1", "alice"));
    assertThat(session.isLoggedIn()).isTrue();
    assertThat(session.isAdmin()).isFalse();
    assertThat(session.getToken()).isEqualTo("tok");
    assertThat(session.getUserId()).isEqualTo("u1");
    assertThat(session.getUsername()).isEqualTo("alice");

    session.login(new AuthResponse("admin-tok", "a1", "ADMIN"));
    assertThat(session.isAdmin()).isFalse();

    session.login(new AuthResponse("admin-tok", "a1", "admin"));
    assertThat(session.isAdmin()).isTrue();

    session.logout();
    assertThat(session.isLoggedIn()).isFalse();
    assertThat(session.isAdmin()).isFalse();
    assertThat(session.getToken()).isEmpty();
    assertThat(session.getUserId()).isEmpty();
    assertThat(session.getUsername()).isEmpty();
  }
}
