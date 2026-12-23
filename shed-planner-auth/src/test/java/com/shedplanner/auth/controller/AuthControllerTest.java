package com.shedplanner.auth.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.shedplanner.auth.config.SecurityConfig;
import com.shedplanner.auth.dto.AuthResponse;
import com.shedplanner.auth.dto.TokenValidationResponse;
import com.shedplanner.auth.security.AdminH2ConsoleFilter;
import com.shedplanner.auth.service.AuthService;
import com.shedplanner.auth.service.DuplicateUserException;
import com.shedplanner.auth.service.InvalidCredentialsException;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(controllers = {AuthController.class, GlobalExceptionHandler.class})
@Import({SecurityConfig.class, AdminH2ConsoleFilter.class})
class AuthControllerTest {

  @Autowired private MockMvc mockMvc;

  @MockitoBean private AuthService authService;

  @Test
  void registerReturnsCreated() throws Exception {
    when(authService.register(any())).thenReturn(new AuthResponse("tok", "u1", "alice"));

    mockMvc
        .perform(
            post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {"username":"alice","email":"alice@example.com","password":"password123"}
                    """))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.token").value("tok"))
        .andExpect(jsonPath("$.username").value("alice"));
  }

  @Test
  void registerReturnsConflictOnDuplicate() throws Exception {
    when(authService.register(any()))
        .thenThrow(new DuplicateUserException("Username is already registered"));

    mockMvc
        .perform(
            post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {"username":"alice","email":"alice@example.com","password":"password123"}
                    """))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.error").value("CONFLICT"));
  }

  @Test
  void registerReturnsBadRequestOnValidationFailure() throws Exception {
    mockMvc
        .perform(
            post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {"username":"a","email":"bad","password":"short"}
                    """))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error").value("VALIDATION_ERROR"));
  }

  @Test
  void loginReturnsOkAndUnauthorizedOnFailure() throws Exception {
    when(authService.login(any())).thenReturn(new AuthResponse("tok", "u1", "alice"));

    mockMvc
        .perform(
            post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {"username":"alice","password":"password123"}
                    """))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.token").value("tok"));

    when(authService.login(any())).thenThrow(new InvalidCredentialsException("Invalid"));

    mockMvc
        .perform(
            post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {"username":"alice","password":"wrong"}
                    """))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.error").value("UNAUTHORIZED"));
  }

  @Test
  void validateReturnsOkAndUnauthorized() throws Exception {
    when(authService.validateToken("Bearer good"))
        .thenReturn(Optional.of(new TokenValidationResponse(true, "u1", "alice")));
    when(authService.validateToken("Bearer bad")).thenReturn(Optional.empty());

    mockMvc
        .perform(get("/api/auth/validate").header(HttpHeaders.AUTHORIZATION, "Bearer good"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.valid").value(true))
        .andExpect(jsonPath("$.username").value("alice"));

    mockMvc
        .perform(get("/api/auth/validate").header(HttpHeaders.AUTHORIZATION, "Bearer bad"))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.error").value("UNAUTHORIZED"));
  }
}
