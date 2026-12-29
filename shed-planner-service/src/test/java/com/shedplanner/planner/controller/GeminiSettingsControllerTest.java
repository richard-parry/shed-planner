package com.shedplanner.planner.controller;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.shedplanner.planner.config.SecurityConfig;
import com.shedplanner.planner.dto.GeminiKeyStatusDto;
import com.shedplanner.planner.security.AuthClient;
import com.shedplanner.planner.security.AuthTokenFilter;
import com.shedplanner.planner.security.AuthenticatedUser;
import com.shedplanner.planner.service.GeminiSettingsService;
import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(controllers = {GeminiSettingsController.class, GlobalExceptionHandler.class})
@Import({SecurityConfig.class, AuthTokenFilter.class})
class GeminiSettingsControllerTest {

  @Autowired private MockMvc mockMvc;

  @MockitoBean private AuthClient authClient;
  @MockitoBean private GeminiSettingsService geminiSettingsService;

  @Test
  void managesAuthenticatedUsersGeminiApiKey() throws Exception {
    mockMvc.perform(get("/api/gemini-settings")).andExpect(status().isUnauthorized());

    when(authClient.validateBearerToken("tok"))
        .thenReturn(Optional.of(new AuthenticatedUser("u1", "alice")));
    Instant now = Instant.parse("2026-01-15T10:00:00Z");
    GeminiKeyStatusDto configured =
        new GeminiKeyStatusDto(
            true, "AIza...1234", now, true, "flux.1-dev-ggml", "gemma-3-4b-it", "AUTO");
    GeminiKeyStatusDto localPref =
        new GeminiKeyStatusDto(
            true, "AIza...1234", now, true, "flux.1-dev-ggml", "gemma-3-4b-it", "LOCALAI");
    when(geminiSettingsService.getKeyStatus("u1")).thenReturn(configured);
    when(geminiSettingsService.saveApiKey("u1", "AIzaSyValidKeyValue1234")).thenReturn(configured);
    when(geminiSettingsService.saveProviderPreference("u1", "LOCALAI")).thenReturn(localPref);

    mockMvc
        .perform(get("/api/gemini-settings").header(HttpHeaders.AUTHORIZATION, "Bearer tok"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.configured").value(true))
        .andExpect(jsonPath("$.maskedKey").value("AIza...1234"))
        .andExpect(jsonPath("$.aiProviderPreference").value("AUTO"));

    mockMvc
        .perform(
            put("/api/gemini-settings")
                .header(HttpHeaders.AUTHORIZATION, "Bearer tok")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"apiKey\":\"AIzaSyValidKeyValue1234\"}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.configured").value(true));

    mockMvc
        .perform(
            put("/api/gemini-settings/provider")
                .header(HttpHeaders.AUTHORIZATION, "Bearer tok")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"aiProviderPreference\":\"LOCALAI\"}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.aiProviderPreference").value("LOCALAI"));

    mockMvc
        .perform(
            put("/api/gemini-settings")
                .header(HttpHeaders.AUTHORIZATION, "Bearer tok")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"apiKey\":\"short\"}"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error").value("VALIDATION_ERROR"));

    mockMvc
        .perform(delete("/api/gemini-settings").header(HttpHeaders.AUTHORIZATION, "Bearer tok"))
        .andExpect(status().isNoContent());
    verify(geminiSettingsService).deleteApiKey("u1");
  }
}
