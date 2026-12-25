package com.shedplanner.jsf.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.shedplanner.jsf.client.PlannerServiceClient;
import com.shedplanner.jsf.client.RemoteServiceException;
import com.shedplanner.jsf.dto.AuthResponse;
import com.shedplanner.jsf.dto.BuildStageDto;
import com.shedplanner.jsf.dto.ChecklistItemDto;
import com.shedplanner.jsf.dto.DiyChecklistDto;
import com.shedplanner.jsf.dto.MaterialItemDto;
import com.shedplanner.jsf.dto.PlanningRuleCheckDto;
import com.shedplanner.jsf.dto.ProjectDetailDto;
import com.shedplanner.jsf.dto.ProjectParameterDto;
import com.shedplanner.jsf.dto.StageDiagramDto;
import com.shedplanner.jsf.dto.StageMaterialDto;
import com.shedplanner.jsf.dto.UkPlanningAssessmentDto;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ProjectPlanBeanTest {

  private static final UUID PROJECT_ID = UUID.randomUUID();

  private PlannerServiceClient client;
  private UserSessionBean session;
  private FacesNotifier notifier;
  private ProjectPlanBean bean;

  @BeforeEach
  void setUp() {
    client = mock(PlannerServiceClient.class);
    session = new UserSessionBean("admin");
    notifier = mock(FacesNotifier.class);
    bean = new ProjectPlanBean(client, session, notifier);
  }

  @Test
  void initRedirectsWhenLoggedOutOrProjectIdInvalid() {
    assertThat(bean.init()).isEqualTo("/login.xhtml?faces-redirect=true");
    assertThat(bean.getTotalEstimatedCost()).isEqualByComparingTo(BigDecimal.ZERO);

    session.login(new AuthResponse("tok", "u1", "alice"));
    assertThat(bean.init()).isEqualTo("/projects.xhtml?faces-redirect=true");
    verify(notifier).addError("No project selected");

    bean.setProjectId("not-a-uuid");
    assertThat(bean.init()).isEqualTo("/projects.xhtml?faces-redirect=true");
    verify(notifier).addError("Invalid project identifier");
  }

  @Test
  void initLoadsProjectAndComputesTotalEstimatedCost() {
    session.login(new AuthResponse("tok", "u1", "alice"));
    bean.setProjectId(" " + PROJECT_ID + " ");

    ProjectDetailDto detail =
        new ProjectDetailDto(
            PROJECT_ID,
            "u1",
            "Garden Shed",
            "Desc",
            Instant.now(),
            "<svg id='f'/>",
            "<svg id='s'/>",
            List.of(),
            List.of(
                new MaterialItemDto(
                    "Blocks",
                    new BigDecimal("12"),
                    "blocks",
                    new BigDecimal("72.00"),
                    "Merchant",
                    "Base & Floor"),
                new MaterialItemDto(
                    "Timber",
                    new BigDecimal("24"),
                    "lengths",
                    new BigDecimal("192.50"),
                    "Timber",
                    "Wall Framing"),
                new MaterialItemDto(
                    "Misc", BigDecimal.ONE, "kit", null, "Hardware", "Fixings & Hardware")),
            List.of(
                new BuildStageDto(
                    1,
                    "Foundation",
                    "Lay blocks",
                    List.of(new StageMaterialDto("Blocks", new BigDecimal("12"), "blocks")),
                    List.of())),
            List.of(),
            null,
            null,
            List.of(),
            List.of());
    when(client.getProject("tok", PROJECT_ID)).thenReturn(detail);

    assertThat(bean.init()).isNull();
    assertThat(bean.getProject()).isEqualTo(detail);
    assertThat(bean.getTotalEstimatedCost()).isEqualByComparingTo(new BigDecimal("264.50"));
  }

  @Test
  void initRedirectsAndNotifiesOnServiceError() {
    session.login(new AuthResponse("tok", "u1", "alice"));
    bean.setProjectId(PROJECT_ID.toString());
    when(client.getProject("tok", PROJECT_ID))
        .thenThrow(new RemoteServiceException(404, "Project not found", null));

    assertThat(bean.init()).isEqualTo("/projects.xhtml?faces-redirect=true");
    assertThat(bean.getProject()).isNull();
    verify(notifier).addError("Project not found");
  }

  @Test
  void convertsSvgDiagramsToSafeBase64DataUris() {
    StageDiagramDto svg = new StageDiagramDto("Plan", "SVG", "<svg viewBox='0 0 10 10'/>");
    StageDiagramDto txt = new StageDiagramDto("Notes", "TEXT", "plain text");
    StageDiagramDto bad = new StageDiagramDto("Bad", "SVG", "<script/>");

    assertThat(bean.isSvgDiagram(svg)).isTrue();
    assertThat(bean.toSvgDataUri(svg)).startsWith("data:image/svg+xml;base64,");
    assertThat(bean.isSvgDiagram(txt)).isFalse();
    assertThat(bean.isSvgDiagram(bad)).isFalse();
    assertThat(bean.toSvgDataUri(bad)).isEmpty();
    assertThat(bean.hasSvg("<svg/>")).isTrue();
    assertThat(bean.toSvgDataUri("<svg/>")).startsWith("data:image/svg+xml;base64,");
  }

  @Test
  void parsesStructuredAndLegacyInstructions() {
    assertThat(bean.parseInstructions(null)).isEmpty();
    assertThat(bean.parseInstructions("   ")).isEmpty();

    String formatted =
        """
        Overview:
        Build the foundation carefully.

        Step-by-Step Guide:
        1. Clear and level the site.
        12. Double-check diagonals.

        Design & Material Notes:
        - Use 150mm DPC strips.
        """;

    assertThat(bean.parseInstructions(formatted))
        .containsExactly(
            new ProjectPlanBean.InstructionLine("HEADING", "Overview:"),
            new ProjectPlanBean.InstructionLine("PARAGRAPH", "Build the foundation carefully."),
            new ProjectPlanBean.InstructionLine("HEADING", "Step-by-Step Guide:"),
            new ProjectPlanBean.InstructionLine("STEP", "1. Clear and level the site."),
            new ProjectPlanBean.InstructionLine("STEP", "12. Double-check diagonals."),
            new ProjectPlanBean.InstructionLine("HEADING", "Design & Material Notes:"),
            new ProjectPlanBean.InstructionLine("BULLET", "Use 150mm DPC strips."));
  }

  @Test
  void evaluatesUkPlanningStatusCssAndDiyChecklistAvailability() {
    assertThat(bean.isUkPlanningAssessmentEnabled()).isFalse();
    assertThat(bean.getUkPlanningStatusCssClass()).isEqualTo("planning-banner-neutral");
    assertThat(bean.isDiyChecklistAvailable()).isFalse();

    session.login(new AuthResponse("tok", "u1", "alice"));
    bean.setProjectId(PROJECT_ID.toString());

    assertStatusClass("LIKELY_PERMITTED_DEVELOPMENT", true, "planning-banner-pass");
    assertStatusClass("LIKELY_PERMITTED_WITH_CHECKS", true, "planning-banner-advisory");
    assertStatusClass("PLANNING_PERMISSION_LIKELY_REQUIRED", true, "planning-banner-fail");
    assertStatusClass("NOT_CHECKED", false, "planning-banner-neutral");

    DiyChecklistDto emptyChecklist =
        new DiyChecklistDto(List.of(), List.of(), List.of(), List.of());
    when(client.getProject("tok", PROJECT_ID)).thenReturn(detailWith(null, emptyChecklist));
    bean.init();
    assertThat(bean.isDiyChecklistAvailable()).isFalse();

    DiyChecklistDto populatedChecklist =
        new DiyChecklistDto(
            List.of(
                new ChecklistItemDto("ppe_eyes_ears", "PPE", "Glasses", "Wear them", true, false)),
            List.of(),
            List.of(),
            List.of());
    when(client.getProject("tok", PROJECT_ID)).thenReturn(detailWith(null, populatedChecklist));
    bean.init();
    assertThat(bean.isDiyChecklistAvailable()).isTrue();
  }

  @Test
  void formatsSummaryHeaderSpecsAndPlanningTabIndicator() {
    assertThat(bean.getDimensionsSummary()).isEmpty();
    assertThat(bean.getRoofTypeSummary()).isEmpty();
    assertThat(bean.getFormattedEstimatedCost()).isEqualTo("£0.00");
    assertThat(bean.getUkPlanningStatusPillLabel()).isEmpty();
    assertThat(bean.getUkPlanningStatusPillCssClass()).isEqualTo("status-badge");
    assertThat(bean.getPlanningTabIndicatorState()).isEqualTo("disabled");

    session.login(new AuthResponse("tok", "u1", "alice"));
    bean.setProjectId(PROJECT_ID.toString());

    ProjectDetailDto withSpecsAndPass =
        new ProjectDetailDto(
            PROJECT_ID,
            "u1",
            "Workshop",
            "Desc",
            Instant.now(),
            "<svg/>",
            "<svg/>",
            List.of(
                new ProjectParameterDto("width", "2.4", "m"),
                new ProjectParameterDto("length", "3.6", "m"),
                new ProjectParameterDto("height", "2.2", "m"),
                new ProjectParameterDto("roof_type", "Pent Roof", "")),
            List.of(
                new MaterialItemDto(
                    "Timber",
                    BigDecimal.TEN,
                    "lengths",
                    new BigDecimal("125.5"),
                    "Merchant",
                    "Wall Framing")),
            List.of(),
            List.of(),
            new UkPlanningAssessmentDto(
                true,
                "LIKELY_PERMITTED_DEVELOPMENT",
                "Headline",
                "Summary",
                2.4,
                2.2,
                8.64,
                List.of(new PlanningRuleCheckDto("Rule", "PASS", "Req", "Ok")),
                List.of()),
            null,
            List.of(),
            List.of());
    when(client.getProject("tok", PROJECT_ID)).thenReturn(withSpecsAndPass);
    bean.init();
    assertThat(bean.getDimensionsSummary()).isEqualTo("2.4m × 3.6m × 2.2m");
    assertThat(bean.getRoofTypeSummary()).isEqualTo("Pent Roof");
    assertThat(bean.getFormattedEstimatedCost()).isEqualTo("£125.50");
    assertThat(bean.getUkPlanningStatusPillLabel()).isEqualTo("UK PD: Likely Permitted");
    assertThat(bean.getUkPlanningStatusPillCssClass()).isEqualTo("status-badge status-pass");
    assertThat(bean.getPlanningTabIndicatorState()).isEqualTo("pass");

    ProjectDetailDto widthLengthOnlyWithAdvisoryCheck =
        new ProjectDetailDto(
            PROJECT_ID,
            "u1",
            "Workshop",
            "Desc",
            Instant.now(),
            "<svg/>",
            "<svg/>",
            List.of(
                new ProjectParameterDto("WIDTH", "2.0", "m"),
                new ProjectParameterDto("LENGTH", "3.0", "m")),
            List.of(),
            List.of(),
            List.of(),
            new UkPlanningAssessmentDto(
                true,
                "LIKELY_PERMITTED_WITH_CHECKS",
                "Headline",
                "Summary",
                2.4,
                2.2,
                6.0,
                List.of(new PlanningRuleCheckDto("Rule", "ADVISORY", "Req", "Verify")),
                List.of()),
            null,
            List.of(),
            List.of());
    when(client.getProject("tok", PROJECT_ID)).thenReturn(widthLengthOnlyWithAdvisoryCheck);
    bean.init();
    assertThat(bean.getDimensionsSummary()).isEqualTo("2.0m × 3.0m");
    assertThat(bean.getUkPlanningStatusPillLabel()).isEqualTo("UK PD: Advisory Checks");
    assertThat(bean.getUkPlanningStatusPillCssClass()).isEqualTo("status-badge status-advisory");
    assertThat(bean.getPlanningTabIndicatorState()).isEqualTo("advisory");

    ProjectDetailDto failAssessment =
        detailWith(
            new UkPlanningAssessmentDto(
                true,
                "PLANNING_PERMISSION_LIKELY_REQUIRED",
                "Headline",
                "Summary",
                2.9,
                2.2,
                6.0,
                List.of(new PlanningRuleCheckDto("Height", "FAIL", "Max 2.5m", "Too tall")),
                List.of()),
            null);
    when(client.getProject("tok", PROJECT_ID)).thenReturn(failAssessment);
    bean.init();
    assertThat(bean.getUkPlanningStatusPillLabel()).isEqualTo("UK PD: Permission Needed");
    assertThat(bean.getUkPlanningStatusPillCssClass()).isEqualTo("status-badge status-fail");
    assertThat(bean.getPlanningTabIndicatorState()).isEqualTo("fail");
  }

  private void assertStatusClass(String status, boolean enabled, String expectedCss) {
    UkPlanningAssessmentDto assessment =
        new UkPlanningAssessmentDto(
            enabled, status, "Headline", "Summary", 2.5, 2.2, 6.0, List.of(), List.of());
    when(client.getProject("tok", PROJECT_ID)).thenReturn(detailWith(assessment, null));
    bean.init();
    assertThat(bean.isUkPlanningAssessmentEnabled()).isEqualTo(enabled);
    assertThat(bean.getUkPlanningStatusCssClass()).isEqualTo(expectedCss);
  }

  private ProjectDetailDto detailWith(
      UkPlanningAssessmentDto assessment, DiyChecklistDto checklist) {
    return new ProjectDetailDto(
        PROJECT_ID,
        "u1",
        "Garden Shed",
        "Desc",
        Instant.now(),
        "<svg/>",
        "<svg/>",
        List.of(),
        List.of(),
        List.of(),
        List.of(),
        assessment,
        checklist,
        List.of(),
        List.of());
  }
}
