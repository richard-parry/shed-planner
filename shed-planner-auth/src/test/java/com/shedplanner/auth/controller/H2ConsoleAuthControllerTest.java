package com.shedplanner.auth.controller;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.shedplanner.auth.config.SecurityConfig;
import com.shedplanner.auth.dto.TokenValidationResponse;
import com.shedplanner.auth.security.AdminH2ConsoleFilter;
import com.shedplanner.auth.service.AuthService;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(controllers = {H2ConsoleAuthController.class, GlobalExceptionHandler.class})
@Import({SecurityConfig.class, AdminH2ConsoleFilter.class})
class H2ConsoleAuthControllerTest {

  @Autowired private MockMvc mockMvc;

  @MockitoBean private AuthService authService;

  @Test
  void rejectsMissingOrInvalidTokenWith401() throws Exception {
    when(authService.validateToken("Bearer bad")).thenReturn(Optional.empty());

    mockMvc
        .perform(post("/h2-console-auth").contentType(MediaType.APPLICATION_FORM_URLENCODED))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.error").value("UNAUTHORIZED"));

    mockMvc
        .perform(
            post("/h2-console-auth")
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .param("token", "bad"))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.error").value("UNAUTHORIZED"));
  }

  @Test
  void rejectsNonAdminUserWith403() throws Exception {
    when(authService.validateToken("Bearer alice-tok"))
        .thenReturn(Optional.of(new TokenValidationResponse(true, "id-2", "alice")));

    mockMvc
        .perform(
            post("/h2-console-auth")
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .param("token", "alice-tok"))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.error").value("FORBIDDEN"));
  }

  @Test
  void setsHttpOnlyCookieAndRedirectsAdminToH2Console() throws Exception {
    when(authService.validateToken("Bearer admin-tok"))
        .thenReturn(Optional.of(new TokenValidationResponse(true, "id-1", "admin")));

    mockMvc
        .perform(
            post("/h2-console-auth")
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .param("token", "admin-tok"))
        .andExpect(status().isSeeOther())
        .andExpect(header().string(HttpHeaders.LOCATION, "/h2-console"))
        .andExpect(
            header()
                .string(
                    HttpHeaders.SET_COOKIE,
                    containsString("SHED_H2_TOKEN=admin-tok; Path=/h2-console; HttpOnly")));
  }
}
