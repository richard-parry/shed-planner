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
import com.shedplanner.planner.dto.CoachMessageDto;
import com.shedplanner.planner.dto.CoachQuestionRequest;
import com.shedplanner.planner.dto.ProjectCoachConversationDto;
import com.shedplanner.planner.security.AuthClient;
import com.shedplanner.planner.security.AuthTokenFilter;
import com.shedplanner.planner.security.AuthenticatedUser;
import com.shedplanner.planner.service.ProjectCoachService;
import java.time.Instant;
import java.util.List;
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

@WebMvcTest(controllers = {ProjectCoachController.class, GlobalExceptionHandler.class})
@Import({SecurityConfig.class, AuthTokenFilter.class})
class ProjectCoachControllerTest {

  private static final UUID PROJECT_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");

  @Autowired private MockMvc mockMvc;

  @MockitoBean private AuthClient authClient;
  @MockitoBean private ProjectCoachService projectCoachService;

  @Test
  void handlesCoachLifecycleAndValidation() throws Exception {
    String url = "/api/projects/" + PROJECT_ID + "/coach";
    mockMvc.perform(get(url)).andExpect(status().isUnauthorized());

    when(authClient.validateBearerToken("tok"))
        .thenReturn(Optional.of(new AuthenticatedUser("u1", "alice")));

    when(projectCoachService.getConversationForUser(PROJECT_ID, "u1")).thenReturn(Optional.empty());
    mockMvc
        .perform(get(url).header(HttpHeaders.AUTHORIZATION, "Bearer tok"))
        .andExpect(status().isNoContent());

    ProjectCoachConversationDto dto =
        new ProjectCoachConversationDto(
            PROJECT_ID,
            "gemini-helium",
            "int_1",
            Instant.parse("2026-01-15T10:00:00Z"),
            List.of(
                new CoachMessageDto("USER", "Hello?", Instant.parse("2026-01-15T10:00:00Z")),
                new CoachMessageDto(
                    "ASSISTANT", "Hi there!", Instant.parse("2026-01-15T10:00:00Z"))));
    when(projectCoachService.getConversationForUser(PROJECT_ID, "u1")).thenReturn(Optional.of(dto));
    mockMvc
        .perform(get(url).header(HttpHeaders.AUTHORIZATION, "Bearer tok"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.lastInteractionId").value("int_1"));

    when(projectCoachService.askQuestionForUser(
            eq(PROJECT_ID), eq("u1"), any(CoachQuestionRequest.class)))
        .thenReturn(dto);
    mockMvc
        .perform(
            post(url)
                .header(HttpHeaders.AUTHORIZATION, "Bearer tok")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"question\":\"Hello?\"}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.modelName").value("gemini-helium"));

    mockMvc
        .perform(
            post(url)
                .header(HttpHeaders.AUTHORIZATION, "Bearer tok")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"question\":\"   \"}"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error").value("VALIDATION_ERROR"));

    String tooLong = "a".repeat(1001);
    mockMvc
        .perform(
            post(url)
                .header(HttpHeaders.AUTHORIZATION, "Bearer tok")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"question\":\"" + tooLong + "\"}"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error").value("VALIDATION_ERROR"));

    mockMvc
        .perform(delete(url).header(HttpHeaders.AUTHORIZATION, "Bearer tok"))
        .andExpect(status().isNoContent());
    verify(projectCoachService).clearConversationForUser(PROJECT_ID, "u1");
  }
}
