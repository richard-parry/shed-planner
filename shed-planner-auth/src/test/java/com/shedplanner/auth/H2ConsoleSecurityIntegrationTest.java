package com.shedplanner.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class H2ConsoleSecurityIntegrationTest {

  @Autowired private MockMvc mockMvc;
  @Autowired private ObjectMapper objectMapper;

  @Test
  void restrictsH2ConsoleToAuthenticatedAdminUser() throws Exception {
    // Unauthenticated access denied
    mockMvc.perform(get("/h2-console/")).andExpect(status().isUnauthorized());

    // Register regular user and verify 403
    String aliceToken = registerAndGetToken("h2alice", "h2alice@example.com", "strongPassword1");
    mockMvc
        .perform(
            post("/h2-console-auth")
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .param("token", aliceToken))
        .andExpect(status().isForbidden());
    mockMvc
        .perform(get("/h2-console/").cookie(new Cookie("SHED_H2_TOKEN", aliceToken)))
        .andExpect(status().isForbidden());

    // Register admin user and verify cookie handoff grants access
    String adminToken = registerAndGetToken("admin", "admin@example.com", "strongPassword1");
    MvcResult authResult =
        mockMvc
            .perform(
                post("/h2-console-auth")
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .param("token", adminToken))
            .andExpect(status().isSeeOther())
            .andReturn();

    Cookie h2Cookie = authResult.getResponse().getCookie("SHED_H2_TOKEN");
    assertThat(h2Cookie).isNotNull();

    MvcResult consoleResult = mockMvc.perform(get("/h2-console/").cookie(h2Cookie)).andReturn();
    assertThat(consoleResult.getResponse().getStatus()).isNotIn(401, 403);
  }

  private String registerAndGetToken(String username, String email, String password)
      throws Exception {
    MvcResult result =
        mockMvc
            .perform(
                post("/api/auth/register")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        """
                        {"username":"%s","email":"%s","password":"%s"}
                        """
                            .formatted(username, email, password)))
            .andExpect(status().isCreated())
            .andReturn();
    return objectMapper.readTree(result.getResponse().getContentAsString()).get("token").asText();
  }
}
