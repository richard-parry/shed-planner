package com.shedplanner.planner;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.shedplanner.planner.security.AuthClient;
import com.shedplanner.planner.security.AuthenticatedUser;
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
    mockMvc
        .perform(
            post("/api/projects/preview")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {"parameters": []}
                    """))
        .andExpect(status().isUnauthorized());

    // Authenticated preview returns computed SVGs, dimensions, cost breakdown, and planning status
    // without persisting any project
    mockMvc
        .perform(
            post("/api/projects/preview")
                .header(HttpHeaders.AUTHORIZATION, "Bearer alice-token")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {
                      "parameters": [
                        {"key": "width", "value": "2.4", "unit": "m"},
                        {"key": "length", "value": "3.0", "unit": "m"},
                        {"key": "height", "value": "2.2", "unit": "m"},
                        {"key": "roof_type", "value": "Apex Roof", "unit": ""},
                        {"key": "uk_planning_check", "value": "true", "unit": ""},
                        {"key": "uk_planning_boundary", "value": "over_2m", "unit": ""}
                      ]
                    }
                    """))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.frontViewSvg").isNotEmpty())
        .andExpect(jsonPath("$.sideViewSvg").isNotEmpty())
        .andExpect(jsonPath("$.floorFramingSvg").isNotEmpty())
        .andExpect(jsonPath("$.footprintAreaM2").value(7.2))
        .andExpect(jsonPath("$.eavesHeightMeters").value(2.2))
        .andExpect(jsonPath("$.ridgeHeightMeters").isNumber())
        .andExpect(jsonPath("$.roofPitchSummary").isNotEmpty())
        .andExpect(jsonPath("$.estimatedTotalCost").isNumber())
        .andExpect(jsonPath("$.costBreakdown.length()").value(5))
        .andExpect(jsonPath("$.planningStatus.enabled").value(true));

    mockMvc
        .perform(get("/api/projects").header(HttpHeaders.AUTHORIZATION, "Bearer alice-token"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.length()").value(0));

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
            .andExpect(jsonPath("$.ukPlanningAssessment.enabled").value(false))
            .andExpect(jsonPath("$.ukPlanningAssessment.status").value("NOT_CHECKED"))
            .andExpect(jsonPath("$.diyChecklist.toolsAndPpe").isNotEmpty())
            .andExpect(jsonPath("$.diyChecklist.baseGotchas").isNotEmpty())
            .andExpect(jsonPath("$.diyChecklist.roofGotchas").isNotEmpty())
            .andExpect(jsonPath("$.diyChecklist.costTips").isNotEmpty())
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

    // Alice persists a DIY checklist tick and sees it on subsequent GET
    mockMvc
        .perform(
            put("/api/projects/" + projectId + "/checklist")
                .header(HttpHeaders.AUTHORIZATION, "Bearer alice-token")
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
            get("/api/projects/" + projectId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer alice-token"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.diyChecklist.toolsAndPpe[0].completed").value(true));

    // Bob cannot mutate Alice's checklist
    mockMvc
        .perform(
            put("/api/projects/" + projectId + "/checklist")
                .header(HttpHeaders.AUTHORIZATION, "Bearer bob-token")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {"itemKey":"ppe_eyes_ears","completed":false}
                    """))
        .andExpect(status().isNotFound());

    // Alice unchecks the item and it clears on subsequent GET
    mockMvc
        .perform(
            put("/api/projects/" + projectId + "/checklist")
                .header(HttpHeaders.AUTHORIZATION, "Bearer alice-token")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {"itemKey":"ppe_eyes_ears","completed":false}
                    """))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.toolsAndPpe[0].completed").value(false));

    mockMvc
        .perform(
            get("/api/projects/" + projectId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer alice-token"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.diyChecklist.toolsAndPpe[0].completed").value(false));

    // Tick one compatible item and one base-specific item before editing the project
    mockMvc
        .perform(
            put("/api/projects/" + projectId + "/checklist")
                .header(HttpHeaders.AUTHORIZATION, "Bearer alice-token")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {"itemKey":"ppe_eyes_ears","completed":true}
                    """))
        .andExpect(status().isOk());
    mockMvc
        .perform(
            put("/api/projects/" + projectId + "/checklist")
                .header(HttpHeaders.AUTHORIZATION, "Bearer alice-token")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {"itemKey":"base_slabs_full_bed","completed":true}
                    """))
        .andExpect(status().isOk());

    // Bob cannot update Alice's project
    mockMvc
        .perform(
            put("/api/projects/" + projectId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer bob-token")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {
                      "name": "Hijacked",
                      "description": "Should fail",
                      "parameters": []
                    }
                    """))
        .andExpect(status().isNotFound());

    // Alice edits her project in place, changing dimensions, base, and enabling UK planning
    mockMvc
        .perform(
            put("/api/projects/" + projectId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer alice-token")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {
                      "name": "Alice Expanded Workshop",
                      "description": "3m by 4m concrete-base workshop",
                      "parameters": [
                        {"key": "width", "value": "3.0", "unit": "m"},
                        {"key": "length", "value": "4.0", "unit": "m"},
                        {"key": "height", "value": "2.2", "unit": "m"},
                        {"key": "base_material", "value": "Poured Concrete", "unit": ""},
                        {"key": "uk_planning_check", "value": "true", "unit": ""},
                        {"key": "uk_planning_boundary", "value": "within_2m", "unit": ""}
                      ]
                    }
                    """))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.id").value(projectId))
        .andExpect(jsonPath("$.name").value("Alice Expanded Workshop"))
        .andExpect(jsonPath("$.description").value("3m by 4m concrete-base workshop"))
        .andExpect(jsonPath("$.frontViewSvg").isNotEmpty())
        .andExpect(jsonPath("$.sideViewSvg").isNotEmpty())
        .andExpect(jsonPath("$.materials").isNotEmpty())
        .andExpect(jsonPath("$.stages").isNotEmpty())
        .andExpect(jsonPath("$.cutList").isNotEmpty())
        .andExpect(jsonPath("$.ukPlanningAssessment.enabled").value(true))
        .andExpect(jsonPath("$.ukPlanningAssessment.floorAreaM2").value(12.0))
        .andExpect(jsonPath("$.diyChecklist.toolsAndPpe[0].completed").value(true));

    // Switching back to Paving Slabs verifies the obsolete slab tick was pruned during the update
    mockMvc
        .perform(
            put("/api/projects/" + projectId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer alice-token")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {
                      "name": "Alice Expanded Workshop",
                      "description": "Back to slabs",
                      "parameters": [
                        {"key": "width", "value": "3.0", "unit": "m"},
                        {"key": "length", "value": "4.0", "unit": "m"},
                        {"key": "base_material", "value": "Paving Slabs", "unit": ""}
                      ]
                    }
                    """))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.diyChecklist.toolsAndPpe[0].completed").value(true))
        .andExpect(
            jsonPath("$.diyChecklist.baseGotchas[?(@.itemKey=='base_slabs_full_bed')].completed")
                .value(org.hamcrest.Matchers.contains(false)));

    // Creating a project with UK planning check enabled returns a populated Class E assessment
    mockMvc
        .perform(
            post("/api/projects")
                .header(HttpHeaders.AUTHORIZATION, "Bearer alice-token")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {
                      "name": "Boundary Shed",
                      "description": "Apex shed near boundary",
                      "parameters": [
                        {"key": "width", "value": "2.4", "unit": "m"},
                        {"key": "length", "value": "3.0", "unit": "m"},
                        {"key": "height", "value": "2.2", "unit": "m"},
                        {"key": "uk_planning_check", "value": "true", "unit": ""},
                        {"key": "uk_planning_boundary", "value": "within_2m", "unit": ""}
                      ]
                    }
                    """))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.ukPlanningAssessment.enabled").value(true))
        .andExpect(
            jsonPath("$.ukPlanningAssessment.status").value("PLANNING_PERMISSION_LIKELY_REQUIRED"))
        .andExpect(jsonPath("$.ukPlanningAssessment.checks.length()").value(7));
  }
}
