package com.shedplanner.planner.contract;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

import com.shedplanner.planner.config.SecurityConfig;
import com.shedplanner.planner.controller.AdminCatalogController;
import com.shedplanner.planner.controller.GeminiSettingsController;
import com.shedplanner.planner.controller.GlobalExceptionHandler;
import com.shedplanner.planner.controller.ProjectAiAdvisorController;
import com.shedplanner.planner.controller.ProjectCoachController;
import com.shedplanner.planner.controller.ProjectController;
import com.shedplanner.planner.controller.ProjectPriceCheckController;
import com.shedplanner.planner.controller.ProjectVisualController;
import com.shedplanner.planner.dto.BuildScheduleSessionDto;
import com.shedplanner.planner.dto.BuildStageDto;
import com.shedplanner.planner.dto.CatalogMaterialDto;
import com.shedplanner.planner.dto.CheckPricesRequest;
import com.shedplanner.planner.dto.ChecklistItemDto;
import com.shedplanner.planner.dto.CoachMessageDto;
import com.shedplanner.planner.dto.CoachQuestionRequest;
import com.shedplanner.planner.dto.CreateProjectRequest;
import com.shedplanner.planner.dto.CutListItemDto;
import com.shedplanner.planner.dto.DesignAuditFindingDto;
import com.shedplanner.planner.dto.DesignAuditReportDto;
import com.shedplanner.planner.dto.DiyChecklistDto;
import com.shedplanner.planner.dto.GeminiKeyStatusDto;
import com.shedplanner.planner.dto.GenerateVisualRequest;
import com.shedplanner.planner.dto.GenerateVisualViewRequest;
import com.shedplanner.planner.dto.MaterialItemDto;
import com.shedplanner.planner.dto.MaterialPriceComparisonDto;
import com.shedplanner.planner.dto.MaterialSubstitutionOptionDto;
import com.shedplanner.planner.dto.MaterialSubstitutionReportDto;
import com.shedplanner.planner.dto.MaterialSubstitutionRequest;
import com.shedplanner.planner.dto.PlanningExplainerReportDto;
import com.shedplanner.planner.dto.PlanningExplainerRequest;
import com.shedplanner.planner.dto.PreviewCostCategoryDto;
import com.shedplanner.planner.dto.PreviewPlanningStatusDto;
import com.shedplanner.planner.dto.PriceCitationDto;
import com.shedplanner.planner.dto.ProjectCoachConversationDto;
import com.shedplanner.planner.dto.ProjectDetailDto;
import com.shedplanner.planner.dto.ProjectParameterDto;
import com.shedplanner.planner.dto.ProjectPreviewDto;
import com.shedplanner.planner.dto.ProjectPreviewRequest;
import com.shedplanner.planner.dto.ProjectPriceCheckDto;
import com.shedplanner.planner.dto.ProjectSummaryDto;
import com.shedplanner.planner.dto.ProjectVisualDto;
import com.shedplanner.planner.dto.ProjectVisualViewDto;
import com.shedplanner.planner.dto.Shed3dGeometryDto;
import com.shedplanner.planner.dto.ShedOpeningDto;
import com.shedplanner.planner.dto.StageDiagramDto;
import com.shedplanner.planner.dto.StageMaterialDto;
import com.shedplanner.planner.dto.StockCutSegmentDto;
import com.shedplanner.planner.dto.StockCuttingBarDto;
import com.shedplanner.planner.dto.StructuralCheckDto;
import com.shedplanner.planner.dto.SupplierDto;
import com.shedplanner.planner.dto.UkPlanningAssessmentDto;
import com.shedplanner.planner.dto.UpdateChecklistItemRequest;
import com.shedplanner.planner.dto.WeekendScheduleReportDto;
import com.shedplanner.planner.dto.WeekendScheduleRequest;
import com.shedplanner.planner.security.AuthClient;
import com.shedplanner.planner.security.AuthTokenFilter;
import com.shedplanner.planner.security.AuthenticatedUser;
import com.shedplanner.planner.service.CatalogService;
import com.shedplanner.planner.service.GeminiSettingsService;
import com.shedplanner.planner.service.ProjectAiAdvisorService;
import com.shedplanner.planner.service.ProjectCoachService;
import com.shedplanner.planner.service.ProjectPriceCheckService;
import com.shedplanner.planner.service.ProjectService;
import com.shedplanner.planner.service.ProjectVisualService;
import io.restassured.module.mockmvc.RestAssuredMockMvc;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(
    controllers = {
      ProjectController.class,
      AdminCatalogController.class,
      GeminiSettingsController.class,
      ProjectVisualController.class,
      ProjectPriceCheckController.class,
      ProjectCoachController.class,
      ProjectAiAdvisorController.class,
      GlobalExceptionHandler.class
    })
@Import({SecurityConfig.class, AuthTokenFilter.class})
public abstract class BaseContractTest {

  private static final String USER_ID = "11111111-1111-1111-1111-111111111111";
  private static final String ADMIN_ID = "aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa";
  private static final UUID PROJECT_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");
  private static final UUID SUPPLIER_ID = UUID.fromString("33333333-3333-3333-3333-333333333333");
  private static final UUID MATERIAL_ID = UUID.fromString("44444444-4444-4444-4444-444444444444");
  private static final Instant CREATED_AT = Instant.parse("2026-01-15T10:00:00Z");

  @Autowired private MockMvc mockMvc;

  @MockitoBean private AuthClient authClient;
  @MockitoBean private ProjectService projectService;
  @MockitoBean private CatalogService catalogService;
  @MockitoBean private GeminiSettingsService geminiSettingsService;
  @MockitoBean private ProjectVisualService projectVisualService;
  @MockitoBean private ProjectPriceCheckService projectPriceCheckService;
  @MockitoBean private ProjectCoachService projectCoachService;
  @MockitoBean private ProjectAiAdvisorService projectAiAdvisorService;

  @BeforeEach
  void setUp() {
    when(authClient.validateBearerToken("valid-token"))
        .thenReturn(Optional.of(new AuthenticatedUser(USER_ID, "alice")));
    when(authClient.validateBearerToken("admin-token"))
        .thenReturn(Optional.of(new AuthenticatedUser(ADMIN_ID, "admin")));

    ProjectDetailDto detail =
        new ProjectDetailDto(
            PROJECT_ID,
            USER_ID,
            "Garden Tool Shed",
            "Compact 2m by 3m timber shed",
            CREATED_AT,
            "<svg/>",
            "<svg/>",
            List.of(
                new ProjectParameterDto("width", "2.0", "m"),
                new ProjectParameterDto("length", "3.0", "m")),
            List.of(
                new MaterialItemDto(
                    "Pressure-Treated Timber Frame",
                    new BigDecimal("24"),
                    "lengths",
                    new BigDecimal("192.00"),
                    "TimberCraft Supplies",
                    "Wall Framing")),
            List.of(
                new BuildStageDto(
                    1,
                    "Foundation & Base",
                    "Clear and level the site, lay compacted gravel, and position concrete blocks.",
                    List.of(
                        new StageMaterialDto(
                            "Concrete Foundation Blocks", new BigDecimal("12"), "blocks")),
                    List.of(new StageDiagramDto("Foundation Layout", "SVG", "<svg/>")))),
            List.of(
                new CutListItemDto(
                    "Stage 2: Floor",
                    "Internal Floor Joists",
                    "47x100mm (2x4) C24",
                    9,
                    "1906mm",
                    "Standard stock lengths",
                    "Fix flush on joist hangers.")),
            new UkPlanningAssessmentDto(
                false,
                "NOT_CHECKED",
                "UK Planning Permission Check Not Enabled",
                "Enable the UK Permitted Development check when creating a project to evaluate Class"
                    + " E rules.",
                2.61,
                2.2,
                6.0,
                List.of(),
                List.of()),
            new DiyChecklistDto(
                List.of(
                    new ChecklistItemDto(
                        "ppe_eyes_ears",
                        "PPE",
                        "Safety glasses & ear defenders",
                        "Wear continuously when cutting timber.",
                        true,
                        false)),
                List.of(
                    new ChecklistItemDto(
                        "base_diagonals",
                        "Base",
                        "Diagonal squareness check (<=5mm tolerance)",
                        "Measure corner-to-corner diagonals.",
                        true,
                        false)),
                List.of(
                    new ChecklistItemDto(
                        "roof_eaves_ventilation",
                        "Roof",
                        "Cold-roof eaves ventilation",
                        "Maintain airflow at eaves.",
                        true,
                        false)),
                List.of(
                    new ChecklistItemDto(
                        "cost_timber_merchant",
                        "Cost",
                        "Quote a local independent timber merchant",
                        "Independent merchants undercut retail DIY superstores.",
                        false,
                        false))),
            List.of(
                new StructuralCheckDto(
                    "Floor Joists",
                    "47x100mm (2x4) C24",
                    400,
                    1.5,
                    2.04,
                    74,
                    "PASS",
                    "Clear span satisfies BS 5268-7 / TRADA C24 limit.")),
            List.of(
                new StockCuttingBarDto(
                    "Stage 2: Floor",
                    "47x100mm (2x4) C24",
                    3600,
                    2,
                    List.of(
                        new StockCutSegmentDto("1906mm", 1906, false),
                        new StockCutSegmentDto("Noggin 353mm", 353, true)),
                    1341,
                    37.3)),
            sampleGeometry(2.0, 3.0, 2.61, 0.414, 575));

    DiyChecklistDto updatedChecklist =
        new DiyChecklistDto(
            List.of(
                new ChecklistItemDto(
                    "ppe_eyes_ears",
                    "PPE",
                    "Safety glasses & ear defenders",
                    "Wear continuously when cutting timber.",
                    true,
                    true)),
            List.of(
                new ChecklistItemDto(
                    "base_diagonals",
                    "Base",
                    "Diagonal squareness check (<=5mm tolerance)",
                    "Measure corner-to-corner diagonals.",
                    true,
                    false)),
            List.of(
                new ChecklistItemDto(
                    "roof_eaves_ventilation",
                    "Roof",
                    "Cold-roof eaves ventilation",
                    "Maintain airflow at eaves.",
                    true,
                    false)),
            List.of(
                new ChecklistItemDto(
                    "cost_timber_merchant",
                    "Cost",
                    "Quote a local independent timber merchant",
                    "Independent merchants undercut retail DIY superstores.",
                    false,
                    false)));

    when(projectService.listProjectsForUser(USER_ID))
        .thenReturn(
            List.of(
                new ProjectSummaryDto(
                    PROJECT_ID,
                    "Garden Tool Shed",
                    "Compact 2m by 3m timber shed",
                    CREATED_AT,
                    "<svg/>",
                    "<svg/>")));
    when(projectService.createProject(eq(USER_ID), any(CreateProjectRequest.class)))
        .thenReturn(detail);
    ProjectPreviewDto previewDto =
        new ProjectPreviewDto(
            "<svg/>",
            "<svg/>",
            "<svg/>",
            2.4,
            3.0,
            7.2,
            2.2,
            2.69,
            22.0,
            "Apex Roof · 22.0° dual pitch",
            new BigDecimal("1120.50"),
            List.of(
                new PreviewCostCategoryDto("Foundation & Base", new BigDecimal("220.00")),
                new PreviewCostCategoryDto("Floor & Decking", new BigDecimal("185.00")),
                new PreviewCostCategoryDto("Walls & Openings", new BigDecimal("295.00")),
                new PreviewCostCategoryDto("Roof & Weatherproofing", new BigDecimal("260.50")),
                new PreviewCostCategoryDto("Cladding & Fixings", new BigDecimal("160.00"))),
            new PreviewPlanningStatusDto(
                true,
                "PASS",
                "LIKELY_PERMITTED_DEVELOPMENT",
                "Likely Permitted Development (No Planning Permission Needed)"),
            sampleGeometry(2.4, 3.0, 2.69, 0.497, 775),
            List.of());
    when(projectService.previewProject(any(ProjectPreviewRequest.class))).thenReturn(previewDto);
    ProjectDetailDto updatedDetail =
        new ProjectDetailDto(
            PROJECT_ID,
            USER_ID,
            "Updated Garden Tool Shed",
            "Expanded 3m by 4m timber shed",
            CREATED_AT,
            "<svg/>",
            "<svg/>",
            List.of(
                new ProjectParameterDto("width", "3.0", "m"),
                new ProjectParameterDto("length", "4.0", "m")),
            List.of(
                new MaterialItemDto(
                    "Pressure-Treated Timber Frame",
                    new BigDecimal("32"),
                    "lengths",
                    new BigDecimal("256.00"),
                    "TimberCraft Supplies",
                    "Wall Framing")),
            List.of(
                new BuildStageDto(
                    1,
                    "Foundation & Base",
                    "Clear and level the site, lay compacted gravel, and position concrete blocks.",
                    List.of(
                        new StageMaterialDto(
                            "Concrete Foundation Blocks", new BigDecimal("16"), "blocks")),
                    List.of(new StageDiagramDto("Foundation Layout", "SVG", "<svg/>")))),
            List.of(
                new CutListItemDto(
                    "Stage 2: Floor",
                    "Internal Floor Joists",
                    "47x100mm (2x4) C24",
                    11,
                    "2906mm",
                    "Standard stock lengths",
                    "Fix flush on joist hangers.")),
            new UkPlanningAssessmentDto(
                false,
                "NOT_CHECKED",
                "UK Planning Permission Check Not Enabled",
                "Enable the UK Permitted Development check when creating a project to evaluate Class"
                    + " E rules.",
                2.75,
                2.2,
                12.0,
                List.of(),
                List.of()),
            updatedChecklist,
            List.of(
                new StructuralCheckDto(
                    "Floor Joists",
                    "47x100mm (2x4) C24",
                    400,
                    1.5,
                    2.04,
                    74,
                    "PASS",
                    "Clear span satisfies BS 5268-7 / TRADA C24 limit.")),
            List.of(
                new StockCuttingBarDto(
                    "Stage 2: Floor",
                    "47x100mm (2x4) C24",
                    3600,
                    2,
                    List.of(
                        new StockCutSegmentDto("1906mm", 1906, false),
                        new StockCutSegmentDto("Noggin 353mm", 353, true)),
                    1341,
                    37.3)),
            sampleGeometry(3.0, 4.0, 2.82, 0.621, 1075));
    when(projectService.updateProject(eq(PROJECT_ID), eq(USER_ID), any(CreateProjectRequest.class)))
        .thenReturn(updatedDetail);
    when(projectService.getProjectForUser(PROJECT_ID, USER_ID)).thenReturn(detail);
    when(projectService.updateChecklistItem(
            eq(PROJECT_ID), eq(USER_ID), eq(new UpdateChecklistItemRequest("ppe_eyes_ears", true))))
        .thenReturn(updatedChecklist);

    when(catalogService.listSuppliers())
        .thenReturn(
            List.of(
                new SupplierDto(
                    SUPPLIER_ID,
                    "Travis Perkins",
                    "BUILDING_MATERIAL",
                    "https://www.travisperkins.co.uk",
                    "UK structural timber and OSB3 sheets")));
    when(catalogService.listMaterials())
        .thenReturn(
            List.of(
                new CatalogMaterialDto(
                    MATERIAL_ID,
                    "osb3_18mm",
                    "18mm OSB3 Structural Sheet (2440x1220mm)",
                    "BUILDING_MATERIAL",
                    "sheets",
                    new BigDecimal("28.50"),
                    SUPPLIER_ID,
                    "Travis Perkins")));

    GeminiKeyStatusDto keyStatus =
        new GeminiKeyStatusDto(
            true, "AIza...1234", CREATED_AT, true, "flux.1-dev-ggml", "gemma-3-4b-it", "AUTO");
    GeminiKeyStatusDto localAiKeyStatus =
        new GeminiKeyStatusDto(
            true, "AIza...1234", CREATED_AT, true, "flux.1-dev-ggml", "gemma-3-4b-it", "LOCALAI");
    when(geminiSettingsService.getKeyStatus(USER_ID)).thenReturn(keyStatus);
    when(geminiSettingsService.saveApiKey(USER_ID, "AIzaSyTestKeyValue1234")).thenReturn(keyStatus);
    when(geminiSettingsService.saveProviderPreference(USER_ID, "LOCALAI"))
        .thenReturn(localAiKeyStatus);

    ProjectVisualDto visual =
        new ProjectVisualDto(
            PROJECT_ID,
            "image/png",
            "iVBORw0KGgo=",
            "Sunny cottage garden",
            "16:9",
            "gemini-nano-banana-2.1",
            CREATED_AT,
            List.of(
                new ProjectVisualViewDto(
                    "exterior_front_angle",
                    "Front Three-Quarter Exterior",
                    "EXTERIOR",
                    "image/png",
                    "iVBORw0KGgo="),
                new ProjectVisualViewDto(
                    "exterior_rear_side",
                    "Rear & Opposite Side Exterior",
                    "EXTERIOR",
                    "image/png",
                    "iVBORw0KGgo="),
                new ProjectVisualViewDto(
                    "interior_from_door",
                    "Interior View (From Entrance)",
                    "INTERIOR",
                    "image/png",
                    "iVBORw0KGgo="),
                new ProjectVisualViewDto(
                    "interior_toward_door",
                    "Interior View (Looking Toward Door)",
                    "INTERIOR",
                    "image/png",
                    "iVBORw0KGgo=")));
    when(projectVisualService.getVisualForUser(PROJECT_ID, USER_ID))
        .thenReturn(Optional.of(visual));
    when(projectVisualService.generateVisualForUser(
            eq(PROJECT_ID), eq(USER_ID), any(GenerateVisualRequest.class)))
        .thenReturn(visual);
    ProjectVisualDto singleViewVisual =
        new ProjectVisualDto(
            PROJECT_ID,
            "image/png",
            "iVBORw0KGgo=",
            "Sunny cottage garden",
            "16:9",
            "flux.1-dev-ggml",
            CREATED_AT,
            List.of(
                new ProjectVisualViewDto(
                    "exterior_front_angle",
                    "Front Three-Quarter Exterior",
                    "EXTERIOR",
                    "image/png",
                    "iVBORw0KGgo=")));
    when(projectVisualService.generateVisualViewForUser(
            eq(PROJECT_ID),
            eq(USER_ID),
            eq("exterior_front_angle"),
            any(GenerateVisualViewRequest.class)))
        .thenReturn(singleViewVisual);

    ProjectPriceCheckDto priceCheck =
        new ProjectPriceCheckDto(
            PROJECT_ID,
            "South East UK",
            "gemini-helium",
            "Live UK retail pricing is slightly above the static baseline estimate.",
            new BigDecimal("192.00"),
            new BigDecimal("204.00"),
            new BigDecimal("12.00"),
            CREATED_AT,
            List.of(
                new MaterialPriceComparisonDto(
                    "Pressure-Treated Timber Frame",
                    new BigDecimal("24"),
                    "lengths",
                    new BigDecimal("192.00"),
                    "TimberCraft Supplies",
                    new BigDecimal("8.50"),
                    new BigDecimal("204.00"),
                    new BigDecimal("12.00"),
                    "Wickes",
                    "https://www.wickes.co.uk/timber",
                    "2.4m treated C24 timber inc. VAT")),
            List.of(new PriceCitationDto("Wickes", "https://www.wickes.co.uk/timber")),
            List.of("Wickes treated C24 timber price UK"));
    when(projectPriceCheckService.getPriceCheckForUser(PROJECT_ID, USER_ID))
        .thenReturn(Optional.of(priceCheck));
    when(projectPriceCheckService.runPriceCheckForUser(
            eq(PROJECT_ID), eq(USER_ID), any(CheckPricesRequest.class)))
        .thenReturn(priceCheck);

    ProjectCoachConversationDto coachConversation =
        new ProjectCoachConversationDto(
            PROJECT_ID,
            "gemini-helium",
            "int_coach_001",
            CREATED_AT,
            List.of(
                new CoachMessageDto("USER", "Can I use 18mm OSB for the floor?", CREATED_AT),
                new CoachMessageDto(
                    "ASSISTANT",
                    "Yes, 18mm OSB3 works well on 400mm joist centres with treated timber bearers.",
                    CREATED_AT)));
    when(projectCoachService.getConversationForUser(PROJECT_ID, USER_ID))
        .thenReturn(Optional.of(coachConversation));
    when(projectCoachService.askQuestionForUser(
            eq(PROJECT_ID), eq(USER_ID), any(CoachQuestionRequest.class)))
        .thenReturn(coachConversation);

    DesignAuditReportDto designAudit =
        new DesignAuditReportDto(
            PROJECT_ID,
            "Gemini",
            "gemini-helium",
            CREATED_AT,
            "OPTIMIZATION_OPPORTUNITIES",
            "Small sizing tweaks can lower timber waste.",
            new BigDecimal("45.00"),
            List.of(
                new DesignAuditFindingDto(
                    "WASTE",
                    "MEDIUM",
                    "Tighten length to 3.0m",
                    "Avoids a short leftover offcut.",
                    "Reduce length from 3.1m to 3.0m.",
                    "Saves around £45 in timber and boards.")));
    when(projectAiAdvisorService.getDesignAudit(PROJECT_ID, USER_ID))
        .thenReturn(Optional.of(designAudit));
    when(projectAiAdvisorService.runDesignAudit(PROJECT_ID, USER_ID)).thenReturn(designAudit);

    MaterialSubstitutionReportDto substitutions =
        new MaterialSubstitutionReportDto(
            PROJECT_ID,
            "LOWEST_COST",
            "LocalAI",
            "gemma-3-4b-it",
            CREATED_AT,
            "Switching sheathing saves money with minor durability trade-off.",
            new BigDecimal("500.00"),
            new BigDecimal("-30.00"),
            List.of(
                new MaterialSubstitutionOptionDto(
                    "22mm Flooring Boards",
                    "18mm OSB3 Structural Sheet (2440x1220mm)",
                    "Travis Perkins",
                    "CHEAPER",
                    new BigDecimal("-30.00"),
                    "Lower sheet cost and easy cutting.",
                    "Less moisture tolerant before roofing.",
                    "Good on 400mm joist centres.")));
    when(projectAiAdvisorService.getMaterialSubstitutions(PROJECT_ID, USER_ID))
        .thenReturn(Optional.of(substitutions));
    when(projectAiAdvisorService.runMaterialSubstitutions(
            eq(PROJECT_ID), eq(USER_ID), any(MaterialSubstitutionRequest.class)))
        .thenReturn(substitutions);

    WeekendScheduleReportDto schedule =
        new WeekendScheduleReportDto(
            PROJECT_ID,
            "INTERMEDIATE",
            2,
            6,
            "STANDARD_DIY_POWER_TOOLS",
            "Gemini",
            "gemini-helium",
            CREATED_AT,
            2,
            24,
            "Two dry weekends with a helper for wall lifting.",
            List.of("Check timber delivery against cut list"),
            List.of(
                new BuildScheduleSessionDto(
                    1,
                    "Weekend 1 - Saturday",
                    "Base and Floor",
                    6,
                    List.of("Level paving slabs"),
                    true,
                    "Avoid heavy rain during bed levelling.",
                    false,
                    "Wear eye and ear protection.")));
    when(projectAiAdvisorService.getWeekendSchedule(PROJECT_ID, USER_ID))
        .thenReturn(Optional.of(schedule));
    when(projectAiAdvisorService.generateWeekendSchedule(
            eq(PROJECT_ID), eq(USER_ID), any(WeekendScheduleRequest.class)))
        .thenReturn(schedule);

    PlanningExplainerReportDto explainer =
        new PlanningExplainerReportDto(
            PROJECT_ID,
            "LocalAI",
            "gemma-3-4b-it",
            CREATED_AT,
            "Height and area appear within typical Class E limits.",
            "Floor joists are comfortably within C24 span limits.",
            List.of("Confirm boundary height rule with your council."),
            "Hi Alex, we are planning a compact garden shed next month.",
            "Informal guidance only. Confirm with your LPA before building.");
    when(projectAiAdvisorService.getPlanningExplainer(PROJECT_ID, USER_ID))
        .thenReturn(Optional.of(explainer));
    when(projectAiAdvisorService.generatePlanningExplainer(
            eq(PROJECT_ID), eq(USER_ID), any(PlanningExplainerRequest.class)))
        .thenReturn(explainer);

    RestAssuredMockMvc.mockMvc(mockMvc);
  }

  private static Shed3dGeometryDto sampleGeometry(
      double widthM, double lengthM, double ridgeM, double riseM, int doorOffsetMm) {
    return new Shed3dGeometryDto(
        new Shed3dGeometryDto.Dimensions3d(widthM, lengthM, 2.2, ridgeM, false),
        new Shed3dGeometryDto.Roof3d("Apex Roof", 22.5, riseM, 0.3, false, false, false, false),
        new Shed3dGeometryDto.Base3d("Paving Slabs", true, false, false, 0, 0),
        new Shed3dGeometryDto.Framing3d(400, 47, 75, 100, 75, false, "None"),
        new Shed3dGeometryDto.Appearance3d(
            "Tongue and Groove",
            "Felt",
            "Clear Preservative",
            "Natural",
            "#d6ab7c",
            "#3f4a56",
            "#8d5b34"),
        List.of(
            new ShedOpeningDto("D1", "DOOR", "FRONT", doorOffsetMm, 850, 1900, 0, "Single Door")));
  }
}
