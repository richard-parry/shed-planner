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
import com.shedplanner.planner.dto.DesignAuditReportDto;
import com.shedplanner.planner.dto.MaterialSubstitutionReportDto;
import com.shedplanner.planner.dto.PlanningExplainerReportDto;
import com.shedplanner.planner.dto.WeekendScheduleReportDto;
import com.shedplanner.planner.security.AuthClient;
import com.shedplanner.planner.security.AuthTokenFilter;
import com.shedplanner.planner.security.AuthenticatedUser;
import com.shedplanner.planner.service.ProjectAiAdvisorService;
import java.math.BigDecimal;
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

@WebMvcTest(controllers = {ProjectAiAdvisorController.class, GlobalExceptionHandler.class})
@Import({SecurityConfig.class, AuthTokenFilter.class})
class ProjectAiAdvisorControllerTest {

  private static final UUID PROJECT_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");
  private static final Instant NOW = Instant.parse("2026-01-15T10:00:00Z");

  @Autowired private MockMvc mockMvc;

  @MockitoBean private AuthClient authClient;
  @MockitoBean private ProjectAiAdvisorService advisorService;

  @Test
  void servesAllAdvisorEndpoints() throws Exception {
    when(authClient.validateBearerToken("tok"))
        .thenReturn(Optional.of(new AuthenticatedUser("u1", "alice")));

    DesignAuditReportDto audit =
        new DesignAuditReportDto(
            PROJECT_ID,
            "LocalAI",
            "gemma-3-4b-it",
            NOW,
            "SOLID",
            "Good",
            BigDecimal.ZERO,
            List.of());
    when(advisorService.getDesignAudit(PROJECT_ID, "u1")).thenReturn(Optional.empty());
    when(advisorService.runDesignAudit(PROJECT_ID, "u1")).thenReturn(audit);

    mockMvc
        .perform(
            get("/api/projects/" + PROJECT_ID + "/ai/design-audit")
                .header(HttpHeaders.AUTHORIZATION, "Bearer tok"))
        .andExpect(status().isNoContent());
    mockMvc
        .perform(
            post("/api/projects/" + PROJECT_ID + "/ai/design-audit")
                .header(HttpHeaders.AUTHORIZATION, "Bearer tok"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.overallVerdict").value("SOLID"));
    mockMvc
        .perform(
            delete("/api/projects/" + PROJECT_ID + "/ai/design-audit")
                .header(HttpHeaders.AUTHORIZATION, "Bearer tok"))
        .andExpect(status().isNoContent());
    verify(advisorService).deleteDesignAudit(PROJECT_ID, "u1");

    MaterialSubstitutionReportDto subs =
        new MaterialSubstitutionReportDto(
            PROJECT_ID,
            "BALANCED",
            "LocalAI",
            "gemma-3-4b-it",
            NOW,
            "Ok",
            BigDecimal.TEN,
            BigDecimal.ZERO,
            List.of());
    when(advisorService.runMaterialSubstitutions(eq(PROJECT_ID), eq("u1"), any())).thenReturn(subs);
    mockMvc
        .perform(
            post("/api/projects/" + PROJECT_ID + "/ai/substitutions")
                .header(HttpHeaders.AUTHORIZATION, "Bearer tok")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"goal\":\"BALANCED\"}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.goal").value("BALANCED"));

    WeekendScheduleReportDto schedule =
        new WeekendScheduleReportDto(
            PROJECT_ID,
            "INTERMEDIATE",
            1,
            6,
            "STANDARD_DIY_POWER_TOOLS",
            "Gemini",
            "gemini-helium",
            NOW,
            2,
            12,
            "Ok",
            List.of(),
            List.of());
    when(advisorService.generateWeekendSchedule(eq(PROJECT_ID), eq("u1"), any()))
        .thenReturn(schedule);
    mockMvc
        .perform(
            post("/api/projects/" + PROJECT_ID + "/ai/schedule")
                .header(HttpHeaders.AUTHORIZATION, "Bearer tok"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.estimatedWeekends").value(2));

    PlanningExplainerReportDto explainer =
        new PlanningExplainerReportDto(
            PROJECT_ID, "LocalAI", "gemma-3-4b-it", NOW, "P", "S", List.of(), "Hi", "Note");
    when(advisorService.generatePlanningExplainer(eq(PROJECT_ID), eq("u1"), any()))
        .thenReturn(explainer);
    mockMvc
        .perform(
            post("/api/projects/" + PROJECT_ID + "/ai/planning-explainer")
                .header(HttpHeaders.AUTHORIZATION, "Bearer tok"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.planningPlainEnglish").value("P"));

    when(advisorService.runDesignAudit(PROJECT_ID, "u1", "LOCALAI")).thenReturn(audit);
    mockMvc
        .perform(
            post("/api/projects/" + PROJECT_ID + "/ai/design-audit")
                .header(HttpHeaders.AUTHORIZATION, "Bearer tok")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"providerOverride\":\"localai\"}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.providerName").value("LocalAI"));
    verify(advisorService).runDesignAudit(PROJECT_ID, "u1", "LOCALAI");

    mockMvc
        .perform(
            post("/api/projects/" + PROJECT_ID + "/ai/design-audit")
                .header(HttpHeaders.AUTHORIZATION, "Bearer tok")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"providerOverride\":\"INVALID\"}"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error").value("VALIDATION_ERROR"));
  }
}
