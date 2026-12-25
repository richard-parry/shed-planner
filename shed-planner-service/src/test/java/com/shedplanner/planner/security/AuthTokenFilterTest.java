package com.shedplanner.planner.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import jakarta.servlet.FilterChain;
import jakarta.servlet.http.Cookie;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

class AuthTokenFilterTest {

  @AfterEach
  void tearDown() {
    SecurityContextHolder.clearContext();
  }

  @Test
  void populatesSecurityContextForValidBearerToken() throws Exception {
    AuthClient authClient = mock(AuthClient.class);
    when(authClient.validateBearerToken("tok"))
        .thenReturn(Optional.of(new AuthenticatedUser("u1", "alice")));
    AuthTokenFilter filter = new AuthTokenFilter(authClient, "admin");

    MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/projects");
    request.addHeader(HttpHeaders.AUTHORIZATION, "Bearer tok");
    MockHttpServletResponse response = new MockHttpServletResponse();
    FilterChain chain = mock(FilterChain.class);

    filter.doFilterInternal(request, response, chain);

    assertThat(SecurityContextHolder.getContext().getAuthentication()).isNotNull();
    assertThat(SecurityContextHolder.getContext().getAuthentication().getPrincipal())
        .isEqualTo(new AuthenticatedUser("u1", "alice"));
    assertThat(
            SecurityContextHolder.getContext().getAuthentication().getAuthorities().stream()
                .map(GrantedAuthority::getAuthority))
        .containsExactly("ROLE_USER");
    verify(chain).doFilter(request, response);
  }

  @Test
  void grantsAdminRoleFromH2CookieOnH2ConsolePath() throws Exception {
    AuthClient authClient = mock(AuthClient.class);
    when(authClient.validateBearerToken("admin-tok"))
        .thenReturn(Optional.of(new AuthenticatedUser("a1", "admin")));
    AuthTokenFilter filter = new AuthTokenFilter(authClient, "admin");

    MockHttpServletRequest request = new MockHttpServletRequest("GET", "/h2-console/login.do");
    request.setCookies(new Cookie(AuthTokenFilter.H2_TOKEN_COOKIE, "admin-tok"));
    MockHttpServletResponse response = new MockHttpServletResponse();
    FilterChain chain = mock(FilterChain.class);

    filter.doFilterInternal(request, response, chain);

    assertThat(SecurityContextHolder.getContext().getAuthentication()).isNotNull();
    assertThat(
            SecurityContextHolder.getContext().getAuthentication().getAuthorities().stream()
                .map(GrantedAuthority::getAuthority))
        .containsExactlyInAnyOrder("ROLE_USER", "ROLE_ADMIN");
    verify(chain).doFilter(request, response);
  }

  @Test
  void leavesSecurityContextEmptyWithoutBearerHeaderOrH2Cookie() throws Exception {
    AuthClient authClient = mock(AuthClient.class);
    AuthTokenFilter filter = new AuthTokenFilter(authClient, "admin");

    MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/projects");
    request.addHeader(HttpHeaders.AUTHORIZATION, "Basic xyz");
    request.setCookies(new Cookie(AuthTokenFilter.H2_TOKEN_COOKIE, "admin-tok"));
    MockHttpServletResponse response = new MockHttpServletResponse();
    FilterChain chain = mock(FilterChain.class);

    filter.doFilterInternal(request, response, chain);

    assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    verify(chain).doFilter(request, response);
  }
}
