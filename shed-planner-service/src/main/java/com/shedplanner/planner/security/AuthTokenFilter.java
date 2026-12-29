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

  /**
   * Extracts and validates an authentication token per HTTP request before continuing the chain.
   *
   * <p>Used by Spring Security once per request to populate the {@link SecurityContextHolder}.
   * Calls {@code extractToken(HttpServletRequest)}, delegates non-blank tokens to {@link
   * AuthClient#validateBearerToken(String)}, invokes {@code setAuthentication(AuthenticatedUser)}
   * when valid, and always forwards the request to {@code filterChain}.
   *
   * @param request incoming HTTP servlet request
   * @param response outgoing HTTP servlet response
   * @param filterChain remaining servlet filter chain
   * @throws ServletException if downstream filter processing throws a servlet error
   * @throws IOException if downstream filter processing encounters an I/O error
   */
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

  /**
   * Extracts a bearer token from the request header or, for H2 console paths, from a cookie.
   *
   * <p>Used by {@link #doFilterInternal(HttpServletRequest, HttpServletResponse, FilterChain)} to
   * locate credentials on each request. Checks the {@code Authorization} header for the {@code
   * Bearer } prefix first and returns the trimmed token; otherwise, if {@code
   * isH2ConsolePath(HttpServletRequest)} returns true, falls back to {@code
   * extractH2Cookie(HttpServletRequest)}.
   *
   * @param request incoming HTTP servlet request
   * @return the extracted token string, or {@code null} if no token is present
   */
  private String extractToken(HttpServletRequest request) {
    String header = request.getHeader(HttpHeaders.AUTHORIZATION);
    if (header != null && header.startsWith(BEARER_PREFIX)) {
      return header.substring(BEARER_PREFIX.length()).trim();
    }
    return isH2ConsolePath(request) ? extractH2Cookie(request) : null;
  }

  /**
   * Reads the {@link #H2_TOKEN_COOKIE} value from the request's cookies if present.
   *
   * <p>Used to support authenticated access to the H2 web console when a bearer header cannot be
   * attached directly by the browser. Iterates over {@code request.getCookies()} and returns the
   * value of the first cookie named {@link #H2_TOKEN_COOKIE}, or {@code null} when absent.
   *
   * @param request incoming HTTP servlet request
   * @return the H2 token cookie value, or {@code null} if cookies are missing or none matches
   */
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

  /**
   * Determines whether the request targets the H2 database console path.
   *
   * <p>Used by {@code extractToken(HttpServletRequest)} to restrict cookie-based token extraction
   * to H2 console routes only. Returns {@code true} if the request URI equals {@code /h2-console}
   * or starts with {@code /h2-console/}.
   *
   * @param request incoming HTTP servlet request
   * @return {@code true} if the request URI is within the H2 console path, {@code false} otherwise
   */
  private boolean isH2ConsolePath(HttpServletRequest request) {
    String uri = request.getRequestURI();
    return H2_CONSOLE_PATH.equals(uri) || (uri != null && uri.startsWith(H2_CONSOLE_PATH + "/"));
  }

  /**
   * Populates the Spring Security context with an authenticated token and granted authorities.
   *
   * <p>Used after {@link AuthClient#validateBearerToken(String)} succeeds. Grants {@code ROLE_USER}
   * to all authenticated users and additionally grants {@code ROLE_ADMIN} when {@code
   * user.username()} matches the configured {@code adminUsername}, then stores a {@link
   * UsernamePasswordAuthenticationToken} in {@link SecurityContextHolder}.
   *
   * @param user validated user identity resolved from the bearer token
   */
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
