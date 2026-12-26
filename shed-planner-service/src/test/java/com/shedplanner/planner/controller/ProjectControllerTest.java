package com.shedplanner.planner.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.shedplanner.planner.config.SecurityConfig;
import com.shedplanner.planner.dto.ChecklistItemDto;
import com.shedplanner.planner.dto.DiyChecklistDto;
import com.shedplanner.planner.dto.ProjectDetailDto;
import com.shedplanner.planner.dto.ProjectSummaryDto;
import com.shedplanner.planner.dto.UpdateChecklistItemRequest;
import com.shedplanner.planner.security.AuthClient;
import com.shedplanner.planner.security.AuthTokenFilter;
import com.shedplanner.planner.security.AuthenticatedUser;
import com.shedplanner.planner.service.ProjectNotFoundException;
import com.shedplanner.planner.service.ProjectService;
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

@WebMvcTest(controllers = {ProjectController.class, GlobalExceptionHandler.class})
@Import({SecurityConfig.class, AuthTokenFilter.class})
class ProjectControllerTest {

  private static final UUID PROJECT_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");

  @Autowired private MockMvc mockMvc;

  @MockitoBean private AuthClient authClient;
  @MockitoBean private ProjectService projectService;

  @Test
  void rejectsUnauthenticatedRequestWith401() throws Exception {
    mockMvc
        .perform(get("/api/projects"))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.error").value("UNAUTHORIZED"));
  }

  @Test
  void listsCreatesGetsAndHandlesErrors() throws Exception {
    when(authClient.validateBearerToken("tok"))
        .thenReturn(Optional.of(new AuthenticatedUser("u1", "alice")));
    Instant now = Instant.parse("2026-01-15T10:00:00Z");
    when(projectService.listProjectsForUser("u1"))
        .thenReturn(
            List.of(new ProjectSummaryDto(PROJECT_ID, "Shed", "Desc", now, "<svg/>", "<svg/>")));
    when(projectService.createProject(eq("u1"), any()))
        .thenReturn(
            new ProjectDetailDto(
                PROJECT_ID,
                "u1",
                "Shed",
                "Desc",
                now,
                "<svg/>",
                "<svg/>",
                List.of(),
                List.of(),
                List.of(),
                List.of(),
                null,
                null,
                List.of(),
                List.of()));
    when(projectService.getProjectForUser(PROJECT_ID, "u1"))
        .thenThrow(new ProjectNotFoundException("Not found"));

    mockMvc
        .perform(get("/api/projects").header(HttpHeaders.AUTHORIZATION, "Bearer tok"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].name").value("Shed"));

    mockMvc
        .perform(
            post("/api/projects")
                .header(HttpHeaders.AUTHORIZATION, "Bearer tok")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {"name":"Shed","description":"Desc","parameters":[]}
                    """))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.ownerId").value("u1"));

    mockMvc
        .perform(
            post("/api/projects")
                .header(HttpHeaders.AUTHORIZATION, "Bearer tok")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {"name":"","description":"","parameters":[]}
                    """))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error").value("VALIDATION_ERROR"));

    mockMvc
        .perform(get("/api/projects/" + PROJECT_ID).header(HttpHeaders.AUTHORIZATION, "Bearer tok"))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.error").value("NOT_FOUND"));

    when(projectService.updateChecklistItem(
            eq(PROJECT_ID), eq("u1"), eq(new UpdateChecklistItemRequest("ppe_eyes_ears", true))))
        .thenReturn(
            new DiyChecklistDto(
                List.of(
                    new ChecklistItemDto(
                        "ppe_eyes_ears", "PPE", "Safety glasses", "Wear always", true, true)),
                List.of(),
                List.of(),
                List.of()));

    mockMvc
        .perform(
            put("/api/projects/" + PROJECT_ID + "/checklist")
                .header(HttpHeaders.AUTHORIZATION, "Bearer tok")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {"itemKey":"ppe_eyes_ears","completed":true}
                    """))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.toolsAndPpe[0].itemKey").value("ppe_eyes_ears"))
        .andExpect(jsonPath("$.toolsAndPpe[0].completed").value(true));

    mockMvc
        .perform(
            put("/api/projects/" + PROJECT_ID + "/checklist")
                .header(HttpHeaders.AUTHORIZATION, "Bearer tok")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {"itemKey":"BAD KEY!","completed":true}
                    """))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error").value("VALIDATION_ERROR"));

    when(projectService.updateProject(eq(PROJECT_ID), eq("u1"), any()))
        .thenReturn(
            new ProjectDetailDto(
                PROJECT_ID,
                "u1",
                "Updated Shed",
                "Updated Desc",
                now,
                "<svg/>",
                "<svg/>",
                List.of(),
                List.of(),
                List.of(),
                List.of(),
                null,
                null,
                List.of(),
                List.of()));

    mockMvc
        .perform(
            put("/api/projects/" + PROJECT_ID)
                .header(HttpHeaders.AUTHORIZATION, "Bearer tok")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {"name":"Updated Shed","description":"Updated Desc","parameters":[]}
                    """))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.id").value(PROJECT_ID.toString()))
        .andExpect(jsonPath("$.name").value("Updated Shed"));

    mockMvc
        .perform(
            put("/api/projects/" + PROJECT_ID)
                .header(HttpHeaders.AUTHORIZATION, "Bearer tok")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {"name":"","description":"","parameters":[]}
                    """))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error").value("VALIDATION_ERROR"));

    mockMvc
        .perform(
            put("/api/projects/" + PROJECT_ID)
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {"name":"Updated Shed","description":"Updated Desc","parameters":[]}
                    """))
        .andExpect(status().isUnauthorized());

    when(projectService.updateProject(eq(PROJECT_ID), eq("u1"), any()))
        .thenThrow(new ProjectNotFoundException("Not found"));
    mockMvc
        .perform(
            put("/api/projects/" + PROJECT_ID)
                .header(HttpHeaders.AUTHORIZATION, "Bearer tok")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {"name":"Updated Shed","description":"Updated Desc","parameters":[]}
                    """))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.error").value("NOT_FOUND"));
  }
}
