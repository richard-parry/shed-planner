package com.shedplanner.planner.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.shedplanner.planner.dto.ErrorResponse;
import com.shedplanner.planner.security.AuthTokenFilter;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.annotation.web.configurers.HeadersConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

  /**
   * Configures the Spring Security HTTP filter chain for stateless token-based API and H2 console
   * access.
   *
   * <p>Disables CSRF, allows same-origin framing for the H2 console, enforces {@code
   * SessionCreationPolicy.STATELESS}, and serializes JSON {@code ErrorResponse} payloads for 401
   * Unauthorized and 403 Forbidden responses. Permits {@code /actuator/health} and {@code
   * /h2-console-auth}, restricts {@code /h2-console/**} and {@code /api/admin/**} to {@code
   * ROLE_ADMIN}, requires authentication for {@code /api/**} and all other requests, and registers
   * {@code authTokenFilter} before {@code UsernamePasswordAuthenticationFilter}.
   *
   * @param http Spring {@code HttpSecurity} builder
   * @param authTokenFilter bearer/cookie token authentication filter to run before
   *     username/password authentication
   * @param objectMapper Jackson mapper used to write JSON error bodies on auth failures
   * @return the built {@code SecurityFilterChain}
   * @throws Exception if Spring Security encounters an error while configuring the filter chain
   */
  @Bean
  SecurityFilterChain securityFilterChain(
      HttpSecurity http, AuthTokenFilter authTokenFilter, ObjectMapper objectMapper)
      throws Exception {
    AuthenticationEntryPoint entryPoint =
        (request, response, authException) -> {
          response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
          response.setContentType(MediaType.APPLICATION_JSON_VALUE);
          objectMapper.writeValue(
              response.getOutputStream(),
              new ErrorResponse("UNAUTHORIZED", "Authentication required"));
        };

    AccessDeniedHandler accessDeniedHandler =
        (request, response, accessDeniedException) -> {
          response.setStatus(HttpServletResponse.SC_FORBIDDEN);
          response.setContentType(MediaType.APPLICATION_JSON_VALUE);
          objectMapper.writeValue(
              response.getOutputStream(),
              new ErrorResponse("FORBIDDEN", "Administrator access required"));
        };

    return http.csrf(AbstractHttpConfigurer::disable)
        .headers(headers -> headers.frameOptions(HeadersConfigurer.FrameOptionsConfig::sameOrigin))
        .sessionManagement(
            session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
        .exceptionHandling(
            ex -> ex.authenticationEntryPoint(entryPoint).accessDeniedHandler(accessDeniedHandler))
        .authorizeHttpRequests(
            auth ->
                auth.requestMatchers("/actuator/health", "/h2-console-auth")
                    .permitAll()
                    .requestMatchers("/h2-console", "/h2-console/**")
                    .hasRole("ADMIN")
                    .requestMatchers("/api/admin/**")
                    .hasRole("ADMIN")
                    .requestMatchers("/api/**")
                    .authenticated()
                    .anyRequest()
                    .authenticated())
        .addFilterBefore(authTokenFilter, UsernamePasswordAuthenticationFilter.class)
        .build();
  }
}
