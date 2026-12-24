package com.shedplanner.service.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.shedplanner.service.config.SecurityConfig;
import com.shedplanner.service.dto.GenerateVisualRequest;
import com.shedplanner.service.dto.ProjectVisualDto;
import com.shedplanner.service.security.AuthClient;
import com.shedplanner.service.security.AuthTokenFilter;
import com.shedplanner.service.security.AuthenticatedUser;
import com.shedplanner.service.service.GeminiIntegrationException;
import com.shedplanner.service.service.GeminiInvalidKeyException;
import com.shedplanner.service.service.GeminiKeyNotConfiguredException;
import com.shedplanner.service.service.GeminiRateLimitException;
import com.shedplanner.service.service.LocalAiIntegrationException;
import com.shedplanner.service.service.ProjectVisualService;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(controllers = {ProjectVisualController.class, GlobalExceptionHandler.class})
@Import({SecurityConfig.class, AuthTokenFilter.class})
class ProjectVisualControllerTest {

  private static final UUID PROJECT_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");

  @Autowired private MockMvc mockMvc;

  @MockitoBean private AuthClient authClient;
  @MockitoBean private ProjectVisualService projectVisualService;

  @Test
  void handlesVisualLifecycleAndGeminiErrors() throws Exception {
    String url = "/api/projects/" + PROJECT_ID + "/visual";
    mockMvc.perform(get(url)).andExpect(status().isUnauthorized());

    when(authClient.validateBearerToken("tok"))
        .thenReturn(Optional.of(new AuthenticatedUser("u1", "alice")));

    when(projectVisualService.getVisualForUser(PROJECT_ID, "u1")).thenReturn(Optional.empty());
    mockMvc
        .perform(get(url).header(HttpHeaders.AUTHORIZATION, "Bearer tok"))
        .andExpect(status().isNoContent());

    ProjectVisualDto dto =
        new ProjectVisualDto(
            PROJECT_ID,
            "image/png",
            "iVBORw0KGgo=",
            "Garden",
            "16:9",
            "gemini-nano-banana-2.1",
            Instant.parse("2026-01-15T10:00:00Z"));
    when(projectVisualService.getVisualForUser(PROJECT_ID, "u1")).thenReturn(Optional.of(dto));
    mockMvc
        .perform(get(url).header(HttpHeaders.AUTHORIZATION, "Bearer tok"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.modelName").value("gemini-nano-banana-2.1"));

    when(projectVisualService.generateVisualForUser(
            eq(PROJECT_ID), eq("u1"), any(GenerateVisualRequest.class)))
        .thenReturn(dto);
    mockMvc
        .perform(post(url).header(HttpHeaders.AUTHORIZATION, "Bearer tok"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.imageBase64").value("iVBORw0KGgo="));

    mockMvc
        .perform(
            post(url)
                .header(HttpHeaders.AUTHORIZATION, "Bearer tok")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"aspectRatio\":\"99:1\"}"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error").value("VALIDATION_ERROR"));

    when(projectVisualService.generateVisualForUser(
            eq(PROJECT_ID), eq("u1"), any(GenerateVisualRequest.class)))
        .thenThrow(new GeminiKeyNotConfiguredException("Missing key"));
    mockMvc
        .perform(post(url).header(HttpHeaders.AUTHORIZATION, "Bearer tok"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error").value("GEMINI_KEY_NOT_CONFIGURED"));

    when(projectVisualService.generateVisualForUser(
            eq(PROJECT_ID), eq("u1"), any(GenerateVisualRequest.class)))
        .thenThrow(new GeminiInvalidKeyException("Invalid key"));
    mockMvc
        .perform(post(url).header(HttpHeaders.AUTHORIZATION, "Bearer tok"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error").value("GEMINI_KEY_INVALID"));

    when(projectVisualService.generateVisualForUser(
            eq(PROJECT_ID), eq("u1"), any(GenerateVisualRequest.class)))
        .thenThrow(new GeminiRateLimitException("Rate limited"));
    mockMvc
        .perform(post(url).header(HttpHeaders.AUTHORIZATION, "Bearer tok"))
        .andExpect(status().isTooManyRequests())
        .andExpect(jsonPath("$.error").value("GEMINI_RATE_LIMITED"));

    when(projectVisualService.generateVisualForUser(
            eq(PROJECT_ID), eq("u1"), any(GenerateVisualRequest.class)))
        .thenThrow(new GeminiIntegrationException("Upstream failed"));
    mockMvc
        .perform(post(url).header(HttpHeaders.AUTHORIZATION, "Bearer tok"))
        .andExpect(status().isBadGateway())
        .andExpect(jsonPath("$.error").value("GEMINI_API_ERROR"));

    when(projectVisualService.generateVisualForUser(
            eq(PROJECT_ID), eq("u1"), any(GenerateVisualRequest.class)))
        .thenThrow(new LocalAiIntegrationException("LocalAI unreachable"));
    mockMvc
        .perform(post(url).header(HttpHeaders.AUTHORIZATION, "Bearer tok"))
        .andExpect(status().isBadGateway())
        .andExpect(jsonPath("$.error").value("LOCALAI_API_ERROR"));

    mockMvc
        .perform(delete(url).header(HttpHeaders.AUTHORIZATION, "Bearer tok"))
        .andExpect(status().isNoContent());
    verify(projectVisualService).deleteVisualForUser(PROJECT_ID, "u1");
  }
}
