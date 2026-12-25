package com.shedplanner.planner.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
public class AuthTokenFilter extends OncePerRequestFilter {

  public static final String H2_TOKEN_COOKIE = "SHED_H2_TOKEN";
  private static final String H2_CONSOLE_PATH = "/h2-console";
  private static final String BEARER_PREFIX = "Bearer ";

  private final AuthClient authClient;
  private final String adminUsername;

  public AuthTokenFilter(
      AuthClient authClient, @Value("${shed.admin.username:admin}") String adminUsername) {
    super();
    this.authClient = authClient;
    this.adminUsername = adminUsername;
  }

  @Override
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
      throws ServletException, IOException {
    String token = extractToken(request);
    if (token != null && !token.isBlank()) {
      authClient.validateBearerToken(token).ifPresent(this::setAuthentication);
    }
    filterChain.doFilter(request, response);
  }

  private String extractToken(HttpServletRequest request) {
    String header = request.getHeader(HttpHeaders.AUTHORIZATION);
    if (header != null && header.startsWith(BEARER_PREFIX)) {
      return header.substring(BEARER_PREFIX.length()).trim();
    }
    return isH2ConsolePath(request) ? extractH2Cookie(request) : null;
  }

  private String extractH2Cookie(HttpServletRequest request) {
    Cookie[] cookies = request.getCookies();
    if (cookies == null) {
      return null;
    }
    for (Cookie cookie : cookies) {
      if (H2_TOKEN_COOKIE.equals(cookie.getName())) {
        return cookie.getValue();
      }
    }
    return null;
  }

  private boolean isH2ConsolePath(HttpServletRequest request) {
    String uri = request.getRequestURI();
    return H2_CONSOLE_PATH.equals(uri) || (uri != null && uri.startsWith(H2_CONSOLE_PATH + "/"));
  }

  private void setAuthentication(AuthenticatedUser user) {
    List<SimpleGrantedAuthority> authorities =
        adminUsername.equals(user.username())
            ? List.of(
                new SimpleGrantedAuthority("ROLE_USER"), new SimpleGrantedAuthority("ROLE_ADMIN"))
            : List.of(new SimpleGrantedAuthority("ROLE_USER"));
    UsernamePasswordAuthenticationToken authentication =
        new UsernamePasswordAuthenticationToken(user, null, authorities);
    SecurityContextHolder.getContext().setAuthentication(authentication);
  }
}
