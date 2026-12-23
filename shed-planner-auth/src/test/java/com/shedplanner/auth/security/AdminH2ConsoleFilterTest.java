package com.shedplanner.auth.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.shedplanner.auth.dto.TokenValidationResponse;
import com.shedplanner.auth.service.AuthService;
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

class AdminH2ConsoleFilterTest {

  @AfterEach
  void tearDown() {
    SecurityContextHolder.clearContext();
  }

  @Test
  void grantsAdminRoleForValidAdminCookieOnH2Path() throws Exception {
    AuthService authService = mock(AuthService.class);
    when(authService.validateToken("Bearer admin-tok"))
        .thenReturn(Optional.of(new TokenValidationResponse(true, "id-1", "admin")));
    AdminH2ConsoleFilter filter = new AdminH2ConsoleFilter(authService, "admin");

    MockHttpServletRequest request = new MockHttpServletRequest("GET", "/h2-console/login.do");
    request.setCookies(new Cookie(AdminH2ConsoleFilter.H2_TOKEN_COOKIE, "admin-tok"));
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
  void grantsUserRoleOnlyForNonAdminBearerTokenOnH2Path() throws Exception {
    AuthService authService = mock(AuthService.class);
    when(authService.validateToken("Bearer user-tok"))
        .thenReturn(Optional.of(new TokenValidationResponse(true, "id-2", "alice")));
    AdminH2ConsoleFilter filter = new AdminH2ConsoleFilter(authService, "admin");

    MockHttpServletRequest request = new MockHttpServletRequest("GET", "/h2-console");
    request.addHeader(HttpHeaders.AUTHORIZATION, "Bearer user-tok");
    MockHttpServletResponse response = new MockHttpServletResponse();
    FilterChain chain = mock(FilterChain.class);

    filter.doFilterInternal(request, response, chain);

    assertThat(SecurityContextHolder.getContext().getAuthentication()).isNotNull();
    assertThat(
            SecurityContextHolder.getContext().getAuthentication().getAuthorities().stream()
                .map(GrantedAuthority::getAuthority))
        .containsExactly("ROLE_USER");
    verify(chain).doFilter(request, response);
  }

  @Test
  void ignoresNonH2PathsAndMissingOrUnrelatedCookies() throws Exception {
    AuthService authService = mock(AuthService.class);
    AdminH2ConsoleFilter filter = new AdminH2ConsoleFilter(authService, "admin");

    MockHttpServletRequest apiRequest = new MockHttpServletRequest("GET", "/api/auth/validate");
    apiRequest.setCookies(new Cookie(AdminH2ConsoleFilter.H2_TOKEN_COOKIE, "admin-tok"));
    filter.doFilterInternal(apiRequest, new MockHttpServletResponse(), mock(FilterChain.class));
    assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();

    MockHttpServletRequest h2Request = new MockHttpServletRequest("GET", "/h2-console/");
    h2Request.setCookies(new Cookie("OTHER", "value"));
    filter.doFilterInternal(h2Request, new MockHttpServletResponse(), mock(FilterChain.class));
    assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
  }
}
