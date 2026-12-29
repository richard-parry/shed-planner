package com.shedplanner.planner.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.shedplanner.planner.config.SecurityConfig;
import com.shedplanner.planner.dto.GenerateVisualRequest;
import com.shedplanner.planner.dto.GenerateVisualViewRequest;
import com.shedplanner.planner.dto.ProjectVisualDto;
import com.shedplanner.planner.security.AuthClient;
import com.shedplanner.planner.security.AuthTokenFilter;
import com.shedplanner.planner.security.AuthenticatedUser;
import com.shedplanner.planner.service.GeminiIntegrationException;
import com.shedplanner.planner.service.GeminiInvalidKeyException;
import com.shedplanner.planner.service.GeminiKeyNotConfiguredException;
import com.shedplanner.planner.service.GeminiRateLimitException;
import com.shedplanner.planner.service.LocalAiIntegrationException;
import com.shedplanner.planner.service.ProjectVisualService;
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

  @Test
  void handlesSingleVisualViewLifecycleAndValidation() throws Exception {
    String viewUrl = "/api/projects/" + PROJECT_ID + "/visual/views/exterior_front_angle";
    when(authClient.validateBearerToken("tok"))
        .thenReturn(Optional.of(new AuthenticatedUser("u1", "alice")));

    ProjectVisualDto dto =
        new ProjectVisualDto(
            PROJECT_ID,
            "image/png",
            "iVBORw0KGgo=",
            "Garden",
            "16:9",
            "flux.1-dev-ggml",
            Instant.parse("2026-01-15T10:00:00Z"));
    when(projectVisualService.generateVisualViewForUser(
            eq(PROJECT_ID),
            eq("u1"),
            eq("exterior_front_angle"),
            any(GenerateVisualViewRequest.class)))
        .thenReturn(dto);

    mockMvc
        .perform(
            post(viewUrl)
                .header(HttpHeaders.AUTHORIZATION, "Bearer tok")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    "{\"settingNote\":\"Garden\",\"aspectRatio\":\"16:9\",\"seed\":572662306,"
                        + "\"resetExisting\":true}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.modelName").value("flux.1-dev-ggml"));

    mockMvc
        .perform(post(viewUrl).header(HttpHeaders.AUTHORIZATION, "Bearer tok"))
        .andExpect(status().isOk());

    mockMvc
        .perform(
            post(viewUrl)
                .header(HttpHeaders.AUTHORIZATION, "Bearer tok")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"aspectRatio\":\"99:1\"}"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error").value("VALIDATION_ERROR"));

    mockMvc
        .perform(
            post(viewUrl)
                .header(HttpHeaders.AUTHORIZATION, "Bearer tok")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"seed\":0}"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error").value("VALIDATION_ERROR"));

    when(projectVisualService.generateVisualViewForUser(
            eq(PROJECT_ID), eq("u1"), eq("bad_view"), any(GenerateVisualViewRequest.class)))
        .thenThrow(new IllegalArgumentException("Unknown visual view: bad_view"));
    mockMvc
        .perform(
            post("/api/projects/" + PROJECT_ID + "/visual/views/bad_view")
                .header(HttpHeaders.AUTHORIZATION, "Bearer tok"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error").value("BAD_REQUEST"));

    when(projectVisualService.generateVisualViewForUser(
            eq(PROJECT_ID),
            eq("u1"),
            eq("exterior_front_angle"),
            any(GenerateVisualViewRequest.class)))
        .thenThrow(new LocalAiIntegrationException("LocalAI timed out"));
    mockMvc
        .perform(post(viewUrl).header(HttpHeaders.AUTHORIZATION, "Bearer tok"))
        .andExpect(status().isBadGateway())
        .andExpect(jsonPath("$.error").value("LOCALAI_API_ERROR"));
  }
}
