package com.shedplanner.service;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.shedplanner.service.security.AuthClient;
import com.shedplanner.service.security.AuthenticatedUser;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ProjectControllerIntegrationTest {

  @Autowired private MockMvc mockMvc;
  @Autowired private ObjectMapper objectMapper;

  @MockitoBean private AuthClient authClient;

  @Test
  void enforcesAuthenticationAndOwnerIsolation() throws Exception {
    when(authClient.validateBearerToken("alice-token"))
        .thenReturn(Optional.of(new AuthenticatedUser("alice-id", "alice")));
    when(authClient.validateBearerToken("bob-token"))
        .thenReturn(Optional.of(new AuthenticatedUser("bob-id", "bob")));

    // Unauthenticated request rejected
    mockMvc.perform(get("/api/projects")).andExpect(status().isUnauthorized());

    // Alice creates a project
    MvcResult createResult =
        mockMvc
            .perform(
                post("/api/projects")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer alice-token")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        """
                        {
                          "name": "Alice Garden Shed",
                          "description": "3m by 2m storage shed",
                          "parameters": [
                            {"key": "width", "value": "2.0", "unit": "m"},
                            {"key": "length", "value": "3.0", "unit": "m"}
                          ]
                        }
                        """))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.frontViewSvg").isNotEmpty())
            .andExpect(jsonPath("$.sideViewSvg").isNotEmpty())
            .andExpect(jsonPath("$.materials").isNotEmpty())
            .andExpect(jsonPath("$.stages").isNotEmpty())
            .andExpect(jsonPath("$.stages[0].materials").isNotEmpty())
            .andExpect(jsonPath("$.stages[0].diagrams").isNotEmpty())
            .andExpect(jsonPath("$.cutList").isNotEmpty())
            .andReturn();

    JsonNode created = objectMapper.readTree(createResult.getResponse().getContentAsString());
    String projectId = created.get("id").asText();

    // Alice can list and fetch her own project
    mockMvc
        .perform(get("/api/projects").header(HttpHeaders.AUTHORIZATION, "Bearer alice-token"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].id").value(projectId))
        .andExpect(jsonPath("$[0].frontViewSvg").isNotEmpty())
        .andExpect(jsonPath("$[0].sideViewSvg").isNotEmpty());

    mockMvc
        .perform(
            get("/api/projects/" + projectId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer alice-token"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.name").value("Alice Garden Shed"));

    // Bob cannot access Alice's project
    mockMvc
        .perform(
            get("/api/projects/" + projectId).header(HttpHeaders.AUTHORIZATION, "Bearer bob-token"))
        .andExpect(status().isNotFound());
  }
}
