package com.shedplanner.auth.security;

import com.shedplanner.auth.dto.TokenValidationResponse;
import com.shedplanner.auth.service.AuthService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
public class AdminH2ConsoleFilter extends OncePerRequestFilter {

  public static final String H2_TOKEN_COOKIE = "SHED_H2_TOKEN";
  private static final String H2_CONSOLE_PATH = "/h2-console";
  private static final String BEARER_PREFIX = "Bearer ";

  private final AuthService authService;
  private final String adminUsername;

  public AdminH2ConsoleFilter(
      AuthService authService, @Value("${shed.admin.username:admin}") String adminUsername) {
    super();
    this.authService = authService;
    this.adminUsername = adminUsername;
  }

  @Override
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
      throws ServletException, IOException {
    if (isH2ConsolePath(request)) {
      String token = extractToken(request);
      if (token != null && !token.isBlank()) {
        Optional<TokenValidationResponse> validated = authService.validateToken("Bearer " + token);
        validated.ifPresent(this::setAuthentication);
      }
    }
    filterChain.doFilter(request, response);
  }

  private boolean isH2ConsolePath(HttpServletRequest request) {
    String uri = request.getRequestURI();
    return H2_CONSOLE_PATH.equals(uri) || (uri != null && uri.startsWith(H2_CONSOLE_PATH + "/"));
  }

  private String extractToken(HttpServletRequest request) {
    String header = request.getHeader(HttpHeaders.AUTHORIZATION);
    if (header != null && header.startsWith(BEARER_PREFIX)) {
      return header.substring(BEARER_PREFIX.length()).trim();
    }
    Cookie[] cookies = request.getCookies();
    if (cookies != null) {
      for (Cookie cookie : cookies) {
        if (H2_TOKEN_COOKIE.equals(cookie.getName())) {
          return cookie.getValue();
        }
      }
    }
    return null;
  }

  private void setAuthentication(TokenValidationResponse user) {
    List<SimpleGrantedAuthority> authorities =
        adminUsername.equals(user.username())
            ? List.of(
                new SimpleGrantedAuthority("ROLE_USER"), new SimpleGrantedAuthority("ROLE_ADMIN"))
            : List.of(new SimpleGrantedAuthority("ROLE_USER"));
    UsernamePasswordAuthenticationToken auth =
        new UsernamePasswordAuthenticationToken(user.username(), null, authorities);
    SecurityContextHolder.getContext().setAuthentication(auth);
  }
}
