package com.shedplanner.planner;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.shedplanner.planner.security.AuthClient;
import com.shedplanner.planner.security.AuthenticatedUser;
import jakarta.servlet.http.Cookie;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class H2ConsoleSecurityIntegrationTest {

  @Autowired private MockMvc mockMvc;

  @MockitoBean private AuthClient authClient;

  @Test
  void restrictsH2ConsoleToAuthenticatedAdminUser() throws Exception {
    when(authClient.validateBearerToken("alice-token"))
        .thenReturn(Optional.of(new AuthenticatedUser("alice-id", "alice")));
    when(authClient.validateBearerToken("admin-token"))
        .thenReturn(Optional.of(new AuthenticatedUser("admin-id", "admin")));

    mockMvc.perform(get("/h2-console/")).andExpect(status().isUnauthorized());

    mockMvc
        .perform(
            post("/h2-console-auth")
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .param("token", "alice-token"))
        .andExpect(status().isForbidden());
    mockMvc
        .perform(get("/h2-console/").cookie(new Cookie("SHED_H2_TOKEN", "alice-token")))
        .andExpect(status().isForbidden());

    MvcResult authResult =
        mockMvc
            .perform(
                post("/h2-console-auth")
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .param("token", "admin-token"))
            .andExpect(status().isSeeOther())
            .andReturn();

    Cookie h2Cookie = authResult.getResponse().getCookie("SHED_H2_TOKEN");
    assertThat(h2Cookie).isNotNull();

    MvcResult consoleResult = mockMvc.perform(get("/h2-console/").cookie(h2Cookie)).andReturn();
    assertThat(consoleResult.getResponse().getStatus()).isNotIn(401, 403);
  }
}
