package com.shedplanner.planner.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.shedplanner.planner.domain.MaterialItem;
import com.shedplanner.planner.domain.ProjectAiReport;
import com.shedplanner.planner.domain.ShedProject;
import com.shedplanner.planner.dto.CatalogMaterialDto;
import com.shedplanner.planner.dto.DesignAuditReportDto;
import com.shedplanner.planner.dto.MaterialSubstitutionReportDto;
import com.shedplanner.planner.dto.MaterialSubstitutionRequest;
import com.shedplanner.planner.dto.PlanningExplainerReportDto;
import com.shedplanner.planner.dto.PlanningExplainerRequest;
import com.shedplanner.planner.dto.WeekendScheduleReportDto;
import com.shedplanner.planner.dto.WeekendScheduleRequest;
import com.shedplanner.planner.repository.ProjectAiReportRepository;
import com.shedplanner.planner.repository.ShedProjectRepository;
import com.shedplanner.planner.service.AiTextRouterService.AiJsonResult;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ProjectAiAdvisorServiceTest {

  private static final UUID PROJECT_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");

  @Mock private ShedProjectRepository projectRepository;
  @Mock private ProjectAiReportRepository reportRepository;
  @Mock private CatalogService catalogService;
  @Mock private AiTextRouterService routerService;

  private ObjectMapper objectMapper;
  private ProjectAiAdvisorService service;
  private ShedProject project;

  @BeforeEach
  void setUp() {
    objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());
    service =
        new ProjectAiAdvisorService(
            projectRepository, reportRepository, catalogService, routerService, objectMapper);
    Instant now = Instant.parse("2026-01-15T10:00:00Z");
    project = new ShedProject("u1", "Workshop", "3x2 workshop", now, now);
    project.setId(PROJECT_ID);
    project.addMaterial(
        new MaterialItem(
            "OSB3 18mm", new BigDecimal("6"), "sheets", new BigDecimal("180.00"), "TP"));
  }

  @Test
  void runsStoresReadsAndDeletesAllFourAdvisorReports() throws Exception {
    when(projectRepository.findByIdAndOwnerId(PROJECT_ID, "u1")).thenReturn(Optional.of(project));
    when(reportRepository.findByProjectIdAndOwnerIdAndReportType(
            eq(PROJECT_ID), eq("u1"), anyString()))
        .thenReturn(Optional.empty());
    when(reportRepository.save(any(ProjectAiReport.class)))
        .thenAnswer(invocation -> invocation.getArgument(0));

    // Design Audit
    when(routerService.generateJson(
            eq("u1"), anyString(), anyString(), any(), eq(DesignAuditPromptSupport.OPERATION_NAME)))
        .thenReturn(
            new AiJsonResult(
                objectMapper.readTree(
                    """
                    {"overallVerdict":"SOLID","executiveSummary":"Looks good.","estimatedPotentialSavingsGbp":25.50,
                     "findings":[{"category":"COST","severity":"LOW","title":"Bundle timber","rationale":"Save delivery.","suggestedChange":"Order together.","expectedImpact":"-£25.50"}]}
                    """),
                "LocalAI",
                "gemma-3-4b-it"));
    DesignAuditReportDto audit = service.runDesignAudit(PROJECT_ID, "u1");
    assertThat(audit.overallVerdict()).isEqualTo("SOLID");
    assertThat(audit.estimatedPotentialSavingsGbp()).isEqualByComparingTo("25.50");
    assertThat(audit.findings()).hasSize(1);
    service.deleteDesignAudit(PROJECT_ID, "u1");
    verify(reportRepository)
        .deleteByProjectIdAndOwnerIdAndReportType(
            PROJECT_ID, "u1", ProjectAiAdvisorService.REPORT_DESIGN_AUDIT);

    // Substitutions
    when(catalogService.listMaterials())
        .thenReturn(
            List.of(
                new CatalogMaterialDto(
                    UUID.randomUUID(),
                    "osb3_11mm",
                    "11mm OSB3",
                    "BUILDING_MATERIAL",
                    "sheets",
                    new BigDecimal("20.00"),
                    UUID.randomUUID(),
                    "Travis Perkins")));
    when(routerService.generateJson(
            eq("u1"),
            anyString(),
            anyString(),
            any(),
            eq(MaterialSubstitutionPromptSupport.OPERATION_NAME)))
        .thenReturn(
            new AiJsonResult(
                objectMapper.readTree(
                    """
                    {"summary":"Good swaps.","options":[{"currentMaterial":"OSB3 18mm","suggestedCatalogMaterial":"11mm OSB3","suggestedSupplier":"Travis Perkins","focusTag":"CHEAPER","estimatedCostDeltaGbp":-60.00,"pros":"Cheaper","cons":"Thinner","suitabilityNote":"Wall lining only"}]}
                    """),
                "LocalAI",
                "gemma-3-4b-it"));
    MaterialSubstitutionReportDto subs =
        service.runMaterialSubstitutions(
            PROJECT_ID, "u1", new MaterialSubstitutionRequest("lowest_cost"));
    assertThat(subs.goal()).isEqualTo("LOWEST_COST");
    assertThat(subs.currentEstimatedTotalGbp()).isEqualByComparingTo("180.00");
    assertThat(subs.estimatedNetDeltaGbp()).isEqualByComparingTo("-60.00");

    // Weekend Schedule
    when(routerService.generateJson(
            eq("u1"),
            anyString(),
            anyString(),
            any(),
            eq(WeekendSchedulePromptSupport.OPERATION_NAME)))
        .thenReturn(
            new AiJsonResult(
                objectMapper.readTree(
                    """
                    {"summary":"Two weekends.","preparationChecklist":["Clear site"],
                     "sessions":[{"weekendNumber":1,"dayLabel":"Weekend 1 Sat","focusTitle":"Base","estimatedHours":6,"tasks":["Level slabs"],"weatherSensitive":true,"weatherNote":"Stay dry","twoPersonLiftRequired":false,"safetyAndSkillNote":"Use level"}]}
                    """),
                "Gemini",
                "gemini-helium"));
    WeekendScheduleReportDto schedule =
        service.generateWeekendSchedule(
            PROJECT_ID, "u1", new WeekendScheduleRequest("beginner", 2, 12, "hand_tools_only"));
    assertThat(schedule.hoursPerWeekendDay()).isEqualTo(10);
    assertThat(schedule.estimatedWeekends()).isEqualTo(1);
    assertThat(schedule.totalEstimatedHours()).isEqualTo(6);

    // Planning Explainer
    when(routerService.generateJson(
            eq("u1"),
            anyString(),
            anyString(),
            any(),
            eq(PlanningExplainerPromptSupport.OPERATION_NAME)))
        .thenReturn(
            new AiJsonResult(
                objectMapper.readTree(
                    """
                    {"planningPlainEnglish":"Likely OK.","structuralPlainEnglish":"Joists pass.","keyActionPoints":["Check height"],"neighbourCourtesyNote":"Hi Sam, shed build soon."}
                    """),
                "LocalAI",
                "gemma-3-4b-it"));
    PlanningExplainerReportDto explainer =
        service.generatePlanningExplainer(
            PROJECT_ID, "u1", new PlanningExplainerRequest("Sam", "May"));
    assertThat(explainer.neighbourCourtesyNote()).contains("Sam");
    assertThat(explainer.disclaimer()).contains("Informal guidance");

    // Missing project check
    when(projectRepository.findByIdAndOwnerId(PROJECT_ID, "stranger")).thenReturn(Optional.empty());
    assertThatThrownBy(() -> service.getDesignAudit(PROJECT_ID, "stranger"))
        .isInstanceOf(ProjectNotFoundException.class);
  }

  @Test
  void forwardsProviderOverridesForAllFourAdvisorReports() throws Exception {
    when(projectRepository.findByIdAndOwnerId(PROJECT_ID, "u1")).thenReturn(Optional.of(project));
    when(reportRepository.findByProjectIdAndOwnerIdAndReportType(
            eq(PROJECT_ID), eq("u1"), anyString()))
        .thenReturn(Optional.empty());
    when(reportRepository.save(any(ProjectAiReport.class))).thenAnswer(inv -> inv.getArgument(0));

    when(routerService.generateJson(
            eq("u1"),
            anyString(),
            anyString(),
            any(),
            eq(DesignAuditPromptSupport.OPERATION_NAME),
            eq("LOCALAI")))
        .thenReturn(
            new AiJsonResult(
                objectMapper.readTree(
                    "{\"overallVerdict\":\"SOLID\",\"executiveSummary\":\"OK\","
                        + "\"estimatedPotentialSavingsGbp\":0,\"findings\":[]}"),
                "LocalAI",
                "gemma-3-4b-it"));
    assertThat(service.runDesignAudit(PROJECT_ID, "u1", "LOCALAI").providerName())
        .isEqualTo("LocalAI");

    when(catalogService.listMaterials()).thenReturn(List.of());
    when(routerService.generateJson(
            eq("u1"),
            anyString(),
            anyString(),
            any(),
            eq(MaterialSubstitutionPromptSupport.OPERATION_NAME),
            eq("GEMINI")))
        .thenReturn(
            new AiJsonResult(
                objectMapper.readTree("{\"summary\":\"S\",\"options\":[]}"),
                "Gemini",
                "gemini-helium"));
    assertThat(
            service
                .runMaterialSubstitutions(
                    PROJECT_ID, "u1", new MaterialSubstitutionRequest("BALANCED", "GEMINI"))
                .providerName())
        .isEqualTo("Gemini");

    when(routerService.generateJson(
            eq("u1"),
            anyString(),
            anyString(),
            any(),
            eq(WeekendSchedulePromptSupport.OPERATION_NAME),
            eq("LOCALAI")))
        .thenReturn(
            new AiJsonResult(
                objectMapper.readTree(
                    "{\"summary\":\"S\",\"preparationChecklist\":[],\"sessions\":[]}"),
                "LocalAI",
                "gemma-3-4b-it"));
    assertThat(
            service
                .generateWeekendSchedule(
                    PROJECT_ID,
                    "u1",
                    new WeekendScheduleRequest(
                        "INTERMEDIATE", 1, 6, "STANDARD_DIY_POWER_TOOLS", "LOCALAI"))
                .providerName())
        .isEqualTo("LocalAI");

    when(routerService.generateJson(
            eq("u1"),
            anyString(),
            anyString(),
            any(),
            eq(PlanningExplainerPromptSupport.OPERATION_NAME),
            eq("GEMINI")))
        .thenReturn(
            new AiJsonResult(
                objectMapper.readTree(
                    "{\"planningPlainEnglish\":\"P\",\"structuralPlainEnglish\":\"S\","
                        + "\"keyActionPoints\":[],\"neighbourCourtesyNote\":\"Hi\"}"),
                "Gemini",
                "gemini-helium"));
    assertThat(
            service
                .generatePlanningExplainer(
                    PROJECT_ID, "u1", new PlanningExplainerRequest("Sam", "May", "GEMINI"))
                .providerName())
        .isEqualTo("Gemini");
  }
}
