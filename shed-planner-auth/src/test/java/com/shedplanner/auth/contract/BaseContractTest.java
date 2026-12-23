package com.shedplanner.auth.contract;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import com.shedplanner.auth.config.SecurityConfig;
import com.shedplanner.auth.controller.AuthController;
import com.shedplanner.auth.controller.GlobalExceptionHandler;
import com.shedplanner.auth.dto.AuthResponse;
import com.shedplanner.auth.dto.LoginRequest;
import com.shedplanner.auth.dto.RegisterRequest;
import com.shedplanner.auth.dto.TokenValidationResponse;
import com.shedplanner.auth.security.AdminH2ConsoleFilter;
import com.shedplanner.auth.service.AuthService;
import io.restassured.module.mockmvc.RestAssuredMockMvc;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(controllers = {AuthController.class, GlobalExceptionHandler.class})
@Import({SecurityConfig.class, AdminH2ConsoleFilter.class})
public abstract class BaseContractTest {

  private static final String USER_ID = "11111111-1111-1111-1111-111111111111";

  @Autowired private MockMvc mockMvc;

  @MockitoBean private AuthService authService;

  @BeforeEach
  void setUp() {
    when(authService.register(any(RegisterRequest.class)))
        .thenReturn(new AuthResponse("valid-token", USER_ID, "alice"));
    when(authService.login(any(LoginRequest.class)))
        .thenReturn(new AuthResponse("valid-token", USER_ID, "alice"));
    when(authService.validateToken("Bearer valid-token"))
        .thenReturn(Optional.of(new TokenValidationResponse(true, USER_ID, "alice")));
    when(authService.validateToken("Bearer invalid-token")).thenReturn(Optional.empty());
    RestAssuredMockMvc.mockMvc(mockMvc);
  }
}
