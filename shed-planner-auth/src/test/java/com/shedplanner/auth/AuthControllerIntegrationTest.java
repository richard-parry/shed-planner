package com.shedplanner.auth;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AuthControllerIntegrationTest {

  @Autowired private MockMvc mockMvc;
  @Autowired private ObjectMapper objectMapper;

  @Test
  void fullRegisterLoginValidateFlow() throws Exception {
    String registerPayload =
        """
        {"username":"builder1","email":"builder1@example.com","password":"strongPassword1"}
        """;

    MvcResult registerResult =
        mockMvc
            .perform(
                post("/api/auth/register")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(registerPayload))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.username").value("builder1"))
            .andReturn();

    JsonNode registerJson =
        objectMapper.readTree(registerResult.getResponse().getContentAsString());
    String token = registerJson.get("token").asText();

    // Duplicate registration should fail with 409
    mockMvc
        .perform(
            post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(registerPayload))
        .andExpect(status().isConflict());

    // Valid token validates cleanly
    mockMvc
        .perform(get("/api/auth/validate").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.valid").value(true))
        .andExpect(jsonPath("$.username").value("builder1"));

    // Login succeeds with correct password and fails with wrong password
    mockMvc
        .perform(
            post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {"username":"builder1","password":"strongPassword1"}
                    """))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.token").isNotEmpty());

    mockMvc
        .perform(
            post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {"username":"builder1","password":"wrongPassword"}
                    """))
        .andExpect(status().isUnauthorized());
  }
}
