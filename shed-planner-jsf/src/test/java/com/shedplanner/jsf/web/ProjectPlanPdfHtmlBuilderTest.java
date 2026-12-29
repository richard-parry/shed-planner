package com.shedplanner.jsf.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.shedplanner.jsf.dto.BuildScheduleSessionDto;
import com.shedplanner.jsf.dto.BuildStageDto;
import com.shedplanner.jsf.dto.ChecklistItemDto;
import com.shedplanner.jsf.dto.CoachMessageDto;
import com.shedplanner.jsf.dto.CutListItemDto;
import com.shedplanner.jsf.dto.DesignAuditFindingDto;
import com.shedplanner.jsf.dto.DesignAuditReportDto;
import com.shedplanner.jsf.dto.DiyChecklistDto;
import com.shedplanner.jsf.dto.MaterialItemDto;
import com.shedplanner.jsf.dto.MaterialPriceComparisonDto;
import com.shedplanner.jsf.dto.MaterialSubstitutionOptionDto;
import com.shedplanner.jsf.dto.MaterialSubstitutionReportDto;
import com.shedplanner.jsf.dto.PlanningExplainerReportDto;
import com.shedplanner.jsf.dto.PlanningRuleCheckDto;
import com.shedplanner.jsf.dto.ProjectCoachConversationDto;
import com.shedplanner.jsf.dto.ProjectDetailDto;
import com.shedplanner.jsf.dto.ProjectParameterDto;
import com.shedplanner.jsf.dto.ProjectPriceCheckDto;
import com.shedplanner.jsf.dto.ProjectVisualDto;
import com.shedplanner.jsf.dto.ProjectVisualViewDto;
import com.shedplanner.jsf.dto.StageDiagramDto;
import com.shedplanner.jsf.dto.StageMaterialDto;
import com.shedplanner.jsf.dto.StockCutSegmentDto;
import com.shedplanner.jsf.dto.StockCuttingBarDto;
import com.shedplanner.jsf.dto.UkPlanningAssessmentDto;
import com.shedplanner.jsf.dto.WeekendScheduleReportDto;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ProjectPlanPdfHtmlBuilderTest {

  private static final UUID PROJECT_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
  private static final String PNG_1X1 =
      "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNk+A8AAQUBAScY42YAAAAASUVORK5CYII=";

  private final ProjectPlanPdfHtmlBuilder builder = new ProjectPlanPdfHtmlBuilder();

  @Test
  void buildsCompleteXhtmlWithAllSectionsAndEscapesDynamicContent() {
    ProjectDetailDto project = createFullProject("LIKELY_PERMITTED_DEVELOPMENT");
    ProjectVisualDto visual =
        new ProjectVisualDto(
            PROJECT_ID,
            "image/png",
            PNG_1X1,
            "Sunny <garden> & lawn",
            "16:9",
            "gemini-nano-banana-2.1",
            Instant.parse("2026-01-15T10:00:00Z"));

    String xhtml = builder.buildXhtml(project, visual);

    assertThat(xhtml)
        .startsWith("<?xml version=\"1.0\" encoding=\"UTF-8\"?>")
        .contains("Shed Planner &#8212; Build Plan")
        .contains("Garden &amp; Bike Shed")
        .contains("15 Jan 2026")
        .contains("Finished Shed Elevations")
        .contains("Front View")
        .contains("Side View")
        .contains("data:image/svg+xml;base64,")
        .contains("Concept Visualization")
        .contains("data:image/png;base64," + PNG_1X1)
        .contains("Sunny &lt;garden&gt; &amp; lawn")
        .contains("UK Planning Permission Assessment (Class E)")
        .contains("Structural Span Screening (BS 5268-7 / TRADA C24)")
        .contains("Floor Joists")
        .contains("planning-banner-pass")
        .contains("status-pass")
        .contains("status-advisory")
        .contains("status-fail")
        .contains("Advisory note &amp; disclaimer")
        .doesNotContain("Project Parameters")
        .contains("Materials Required")
        .contains("Total Estimated Cost")
        .contains("264.50")
        .contains("Stock-Length Cutting &amp; Nesting Plan")
        .contains("stock-bar-track")
        .contains("stock-bar-seg-primary")
        .contains("stock-bar-seg-noggin")
        .contains("stock-bar-waste")
        .contains("1906mm")
        .contains("Cut List")
        .contains("Front Wall Plate")
        .contains("DIY Build Checklist")
        .contains("1 / 2 completed")
        .contains("[DONE]")
        .contains("[OPEN]")
        .contains("badge-essential")
        .contains("badge-optional")
        .contains("Build Stages")
        .contains("Stage 1: Foundation")
        .contains("instruction-heading")
        .contains("instruction-step")
        .contains("instruction-bullet")
        .contains("instruction-paragraph")
        .contains("Materials Required for This Stage")
        .contains("stage-diagram-grid")
        .contains("Foundation Layout (SVG)")
        .contains("Notes (TEXT)")
        .contains("&lt;script&gt;alert(&#39;x&#39;)&lt;/script&gt;")
        .contains("<div class=\"pdf-tab-page\">")
        .doesNotContain("<script>");

    assertThat(xhtml.split("<div class=\"pdf-tab-page\">", -1)).hasSize(5);

    ProjectDetailDto singleDiagramProject =
        new ProjectDetailDto(
            PROJECT_ID,
            "u1",
            "Single Diagram Shed",
            "Single",
            Instant.parse("2026-01-15T10:00:00Z"),
            null,
            null,
            List.of(),
            List.of(),
            List.of(
                new BuildStageDto(
                    1,
                    "Base",
                    "Overview:\nBuild.",
                    List.of(),
                    List.of(
                        new StageDiagramDto(
                            "Base Layout",
                            "SVG",
                            "<svg viewBox='0 0 260 120'><rect x='5' y='5' width='50' height='40'/></svg>")))),
            List.of(),
            new UkPlanningAssessmentDto(
                false, "NOT_CHECKED", "N/A", "N/A", 2.0, 2.0, 4.0, List.of(), List.of()),
            null,
            List.of(),
            List.of());
    assertThat(builder.buildXhtml(singleDiagramProject, (ProjectVisualDto) null))
        .contains("class=\"diagram-box\"")
        .doesNotContain("class=\"stage-diagram-grid\"");

    ProjectDetailDto fourWallProject =
        new ProjectDetailDto(
            PROJECT_ID,
            "u1",
            "Four Wall Shed",
            "Walls",
            Instant.parse("2026-01-15T10:00:00Z"),
            null,
            null,
            List.of(),
            List.of(),
            List.of(
                new BuildStageDto(
                    3,
                    "Walls",
                    "Overview:\nBuild 4 walls.",
                    List.of(),
                    List.of(
                        new StageDiagramDto(
                            "Front Wall Frame",
                            "SVG",
                            "<svg viewBox='0 0 260 132'><rect x='5' y='5' width='50' height='40'/></svg>"),
                        new StageDiagramDto(
                            "Back Wall Frame",
                            "SVG",
                            "<svg viewBox='0 0 260 132'><rect x='5' y='5' width='50' height='40'/></svg>"),
                        new StageDiagramDto(
                            "Left Side Wall Frame",
                            "SVG",
                            "<svg viewBox='0 0 260 132'><rect x='5' y='5' width='50' height='40'/></svg>"),
                        new StageDiagramDto(
                            "Right Side Wall Frame",
                            "SVG",
                            "<svg viewBox='0 0 260 132'><rect x='5' y='5' width='50' height='40'/></svg>")))),
            List.of(),
            new UkPlanningAssessmentDto(
                false, "NOT_CHECKED", "N/A", "N/A", 2.0, 2.0, 4.0, List.of(), List.of()),
            null,
            List.of(),
            List.of());
    assertThat(builder.buildXhtml(fourWallProject, (ProjectVisualDto) null))
        .contains("stage-diagram-grid")
        .contains("Front Wall Frame (SVG)")
        .contains("Back Wall Frame (SVG)")
        .contains("Left Side Wall Frame (SVG)")
        .contains("Right Side Wall Frame (SVG)");
  }

  @Test
  void handlesMinimalProjectWithoutOptionalSections() {
    ProjectDetailDto minimal =
        new ProjectDetailDto(
            PROJECT_ID,
            "u1",
            "Simple Shed",
            "",
            null,
            null,
            "not-an-svg",
            List.of(),
            List.of(),
            List.of(),
            List.of(),
            new UkPlanningAssessmentDto(
                false, "NOT_CHECKED", "N/A", "N/A", 2.0, 2.0, 4.0, List.of(), List.of()),
            null,
            List.of(),
            List.of());

    String xhtml = builder.buildXhtml(minimal, (ProjectVisualDto) null);

    assertThat(xhtml)
        .contains("Simple Shed")
        .contains("No materials listed for this project yet.")
        .contains("No build stages listed for this project yet.")
        .doesNotContain("Finished Shed Elevations")
        .doesNotContain("Concept Visualization")
        .doesNotContain("UK Planning Permission Assessment")
        .doesNotContain("Project Parameters")
        .doesNotContain("Cut List")
        .doesNotContain("DIY Build Checklist");
  }

  @Test
  void handlesPlanningBannerVariantsAndVisualEdgeCases() {
    assertThat(
            builder.buildXhtml(
                createFullProject("LIKELY_PERMITTED_WITH_CHECKS"), (ProjectVisualDto) null))
        .contains("planning-banner-advisory");
    assertThat(
            builder.buildXhtml(
                createFullProject("PLANNING_PERMISSION_LIKELY_REQUIRED"), (ProjectVisualDto) null))
        .contains("planning-banner-fail");
    assertThat(builder.buildXhtml(createFullProject("UNKNOWN_STATUS"), (ProjectVisualDto) null))
        .contains("planning-banner-neutral");

    ProjectVisualDto webpVisual =
        new ProjectVisualDto(PROJECT_ID, "image/webp", PNG_1X1, "", "16:9", "model", Instant.now());
    assertThat(builder.buildXhtml(createFullProject("LIKELY_PERMITTED_DEVELOPMENT"), webpVisual))
        .contains("WebP format");

    ProjectVisualDto upperJpegVisual =
        new ProjectVisualDto(PROJECT_ID, "IMAGE/JPEG", PNG_1X1, "", "16:9", "model", Instant.now());
    assertThat(
            builder.buildXhtml(createFullProject("LIKELY_PERMITTED_DEVELOPMENT"), upperJpegVisual))
        .contains("data:image/jpeg;base64," + PNG_1X1);

    ProjectVisualDto invalidBase64 =
        new ProjectVisualDto(
            PROJECT_ID, "image/png", "!!!not-base64!!!", "", "16:9", "model", Instant.now());
    assertThat(builder.buildXhtml(createFullProject("LIKELY_PERMITTED_DEVELOPMENT"), invalidBase64))
        .doesNotContain("Concept Visualization");

    ProjectVisualDto unsupportedMime =
        new ProjectVisualDto(PROJECT_ID, "image/gif", PNG_1X1, "", "16:9", "model", Instant.now());
    assertThat(
            builder.buildXhtml(createFullProject("LIKELY_PERMITTED_DEVELOPMENT"), unsupportedMime))
        .doesNotContain("Concept Visualization");

    ProjectVisualDto multiView =
        new ProjectVisualDto(
            PROJECT_ID,
            "image/png",
            PNG_1X1,
            "Garden",
            "16:9",
            "gemini-nano-banana-2.1",
            Instant.now(),
            List.of(
                new ProjectVisualViewDto(
                    "exterior_front_angle",
                    "Front Three-Quarter Exterior",
                    "EXTERIOR",
                    "image/png",
                    PNG_1X1),
                new ProjectVisualViewDto(
                    "exterior_rear_side",
                    "Rear & Opposite Side Exterior",
                    "EXTERIOR",
                    "image/jpeg",
                    PNG_1X1),
                new ProjectVisualViewDto(
                    "interior_from_door",
                    "Interior View (From Entrance)",
                    "INTERIOR",
                    "image/png",
                    PNG_1X1)));
    String multiXhtml =
        builder.buildXhtml(createFullProject("LIKELY_PERMITTED_DEVELOPMENT"), multiView);
    assertThat(multiXhtml)
        .contains("concept-visual-grid")
        .contains("Front Three-Quarter Exterior")
        .contains("Rear &amp; Opposite Side Exterior")
        .contains("Interior View (From Entrance)");
  }

  @Test
  void normalizesSvgRootAndEscapesXmlCharacters() {
    assertThat(PdfHtmlSupport.toPdfSvgDataUri("plain text")).isEmpty();

    String minimalUri = PdfHtmlSupport.toPdfSvgDataUri("<svg/>");
    String minimalSvg =
        new String(
            Base64.getDecoder().decode(minimalUri.substring("data:image/svg+xml;base64,".length())),
            StandardCharsets.UTF_8);
    assertThat(minimalSvg)
        .contains("xmlns='http://www.w3.org/2000/svg'")
        .contains("width='260'")
        .contains("height='120'")
        .endsWith("/>");

    String viewBoxSvg =
        PdfHtmlSupport.normalizeSvgRoot(
            "<svg viewBox='0 0 260 150'><rect stroke-width='2'/></svg>");
    assertThat(viewBoxSvg)
        .contains("xmlns='http://www.w3.org/2000/svg'")
        .contains("width='260'")
        .contains("height='150'");

    String alreadyComplete =
        "<svg xmlns='http://www.w3.org/2000/svg' width='100' height='50'></svg>";
    assertThat(PdfHtmlSupport.normalizeSvgRoot(alreadyComplete)).isEqualTo(alreadyComplete);

    assertThat(PdfHtmlSupport.escapeXml(null)).isEmpty();
    assertThat(PdfHtmlSupport.escapeXml("a & b < c > d \"e\" 'f'"))
        .isEqualTo("a &amp; b &lt; c &gt; d &quot;e&quot; &#39;f&#39;");
  }

  @Test
  void rendersAllTriggeredAiSectionsAndEscapesContent() {
    Instant now = Instant.parse("2026-01-15T10:00:00Z");
    ProjectPlanAiSections ai =
        new ProjectPlanAiSections(
            new ProjectVisualDto(
                PROJECT_ID, "image/png", PNG_1X1, "Lawn", "16:9", "flux.1-dev-ggml", now),
            new DesignAuditReportDto(
                PROJECT_ID,
                "LocalAI",
                "gemma-3-4b-it",
                now,
                "OPTIMIZATION_OPPORTUNITIES",
                "Trim length <3.0m>.",
                new BigDecimal("45.00"),
                List.of(
                    new DesignAuditFindingDto(
                        "WASTE",
                        "HIGH",
                        "Use 3.0m stock",
                        "Less waste",
                        "Trim 100mm",
                        "Saves £45"))),
            new ProjectPriceCheckDto(
                PROJECT_ID,
                "UK",
                "gemini-helium",
                "Market matches.",
                new BigDecimal("200.00"),
                new BigDecimal("215.00"),
                new BigDecimal("15.00"),
                now,
                List.of(
                    new MaterialPriceComparisonDto(
                        "Timber Frame",
                        new BigDecimal("10"),
                        "lengths",
                        new BigDecimal("200.00"),
                        "Static Co",
                        new BigDecimal("21.50"),
                        new BigDecimal("215.00"),
                        new BigDecimal("15.00"),
                        "Wickes",
                        "https://www.wickes.co.uk",
                        "Inc VAT")),
                List.of(),
                List.of()),
            new MaterialSubstitutionReportDto(
                PROJECT_ID,
                "LOWEST_COST",
                "LocalAI",
                "gemma-3-4b-it",
                now,
                "Cheaper sheet option.",
                new BigDecimal("300.00"),
                new BigDecimal("-25.00"),
                List.of(
                    new MaterialSubstitutionOptionDto(
                        "22mm Boards",
                        "18mm OSB3",
                        "Travis Perkins",
                        "CHEAPER",
                        new BigDecimal("-25.00"),
                        "Lower price",
                        "Less stiff",
                        "Fine at 400mm"))),
            new PlanningExplainerReportDto(
                PROJECT_ID,
                "Gemini",
                "gemini-helium",
                now,
                "Likely within Class E.",
                "Floor joists pass C24.",
                List.of("Verify boundary height"),
                "Hi Alex & Sam, building a shed.",
                "Informal note only."),
            new WeekendScheduleReportDto(
                PROJECT_ID,
                "INTERMEDIATE",
                2,
                6,
                "STANDARD_DIY_POWER_TOOLS",
                "LocalAI",
                "gemma-3-4b-it",
                now,
                2,
                24,
                "Two dry weekends.",
                List.of("Stack timber dry"),
                List.of(
                    new BuildScheduleSessionDto(
                        1,
                        "Weekend 1 - Saturday",
                        "Base & Frame",
                        6,
                        List.of("Level base"),
                        true,
                        "Avoid rain",
                        true,
                        "Need helper"))),
            new ProjectCoachConversationDto(
                PROJECT_ID,
                "gemini-helium",
                "int_1",
                now,
                List.of(
                    new CoachMessageDto("USER", "Best roof <felt>?", now),
                    new CoachMessageDto("ASSISTANT", "Heavy-duty mineral felt.", now))));

    String xhtml = builder.buildXhtml(createFullProject("LIKELY_PERMITTED_DEVELOPMENT"), ai);
    assertThat(xhtml)
        .contains("Concept Visualization")
        .contains("AI Design &amp; Cost-Optimization Audit")
        .contains("Trim length &lt;3.0m&gt;.")
        .contains("Use 3.0m stock")
        .contains("Live UK Material Price Check")
        .contains("Wickes")
        .contains("Catalog Material Substitution Advisor")
        .contains("18mm OSB3")
        .contains("Plain-English Planning &amp; Structural Explainer")
        .contains("Hi Alex &amp; Sam, building a shed.")
        .contains("Personalized Weekend Build Schedule")
        .contains("Weekend 1 - Saturday")
        .contains("2-PERSON LIFT")
        .contains("AI Shed Build Coach")
        .contains("Best roof &lt;felt&gt;?")
        .contains("Heavy-duty mineral felt.");

    int materialsIdx = xhtml.indexOf("Materials Required");
    int priceCheckIdx = xhtml.indexOf("Live UK Material Price Check");
    int subsIdx = xhtml.indexOf("Catalog Material Substitution Advisor");
    int auditIdx = xhtml.indexOf("AI Design &amp; Cost-Optimization Audit");
    int nestingIdx = xhtml.indexOf("Stock-Length Cutting &amp; Nesting Plan");
    int cutListIdx = xhtml.indexOf("Cut List");
    int planningIdx = xhtml.indexOf("UK Planning Permission Assessment");
    int explainerIdx = xhtml.indexOf("Plain-English Planning &amp; Structural Explainer");
    int stagesIdx = xhtml.indexOf("Build Stages");
    int scheduleIdx = xhtml.indexOf("Personalized Weekend Build Schedule");
    int coachIdx = xhtml.indexOf("AI Shed Build Coach");
    assertThat(materialsIdx).isGreaterThan(0).isLessThan(priceCheckIdx);
    assertThat(priceCheckIdx).isLessThan(subsIdx);
    assertThat(subsIdx).isLessThan(auditIdx);
    assertThat(auditIdx).isLessThan(nestingIdx);
    assertThat(nestingIdx).isLessThan(cutListIdx);
    assertThat(cutListIdx).isLessThan(planningIdx);
    assertThat(planningIdx).isLessThan(explainerIdx);
    assertThat(explainerIdx).isLessThan(stagesIdx);
    assertThat(stagesIdx).isLessThan(scheduleIdx);
    assertThat(scheduleIdx).isLessThan(coachIdx);

    // Without substitutions or price check, Design Audit comes right after Materials Required
    ProjectPlanAiSections auditOnly =
        new ProjectPlanAiSections(null, ai.designAudit(), null, null, null, null, null);
    String auditOnlyXhtml =
        builder.buildXhtml(createFullProject("LIKELY_PERMITTED_DEVELOPMENT"), auditOnly);
    assertThat(auditOnlyXhtml.indexOf("Materials Required"))
        .isGreaterThan(0)
        .isLessThan(auditOnlyXhtml.indexOf("AI Design &amp; Cost-Optimization Audit"));
    assertThat(auditOnlyXhtml.indexOf("AI Design &amp; Cost-Optimization Audit"))
        .isLessThan(auditOnlyXhtml.indexOf("Stock-Length Cutting &amp; Nesting Plan"));

    // Untriggered / empty coach conversation should omit all AI sections
    ProjectPlanAiSections emptyCoach =
        new ProjectPlanAiSections(
            null,
            null,
            null,
            null,
            null,
            null,
            new ProjectCoachConversationDto(PROJECT_ID, "gemini-helium", null, now, List.of()));
    String minimalXhtml =
        builder.buildXhtml(createFullProject("LIKELY_PERMITTED_DEVELOPMENT"), emptyCoach);
    assertThat(minimalXhtml)
        .doesNotContain("AI Design &amp; Cost-Optimization Audit")
        .doesNotContain("Live UK Material Price Check")
        .doesNotContain("Catalog Material Substitution Advisor")
        .doesNotContain("Plain-English Planning &amp; Structural Explainer")
        .doesNotContain("Personalized Weekend Build Schedule")
        .doesNotContain("AI Shed Build Coach");
  }

  private ProjectDetailDto createFullProject(String planningStatus) {
    return new ProjectDetailDto(
        PROJECT_ID,
        "u1",
        "Garden & Bike Shed",
        "Compact 3m x 2m timber shed",
        Instant.parse("2026-01-15T10:00:00Z"),
        "<svg viewBox='0 0 260 150'><rect x='10' y='10' width='80' height='60'/></svg>",
        "<svg viewBox='0 0 260 150'><rect x='10' y='10' width='80' height='60'/></svg>",
        List.of(new ProjectParameterDto("Width", "3.0", "m")),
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
                "Timber Co",
                "Wall Framing")),
        List.of(
            new BuildStageDto(
                1,
                "Foundation",
                "Overview:\nBuild level.\n1. Excavate.\n- Check levels.",
                List.of(new StageMaterialDto("Blocks", new BigDecimal("12"), "blocks")),
                List.of(
                    new StageDiagramDto(
                        "Foundation Layout",
                        "SVG",
                        "<svg viewBox='0 0 260 120'><rect x='5' y='5' width='50' height='40'/></svg>"),
                    new StageDiagramDto("Notes", "TEXT", "<script>alert('x')</script>")))),
        List.of(
            new CutListItemDto(
                "Walls",
                "Front Wall Plate",
                "C24 47x95",
                2,
                "3000 mm",
                "3.0m stock",
                "Cut square")),
        new UkPlanningAssessmentDto(
            true,
            planningStatus,
            "Assessment Headline",
            "Assessment summary",
            2.6,
            2.2,
            6.0,
            List.of(
                new PlanningRuleCheckDto("Rule 1", "PASS", "Max 2.5m", "OK"),
                new PlanningRuleCheckDto("Rule 2", "ADVISORY", "Check", "Verify"),
                new PlanningRuleCheckDto("Rule 3", "FAIL", "Max 4m", "Exceeded")),
            List.of("Advisory note & disclaimer")),
        new DiyChecklistDto(
            List.of(
                new ChecklistItemDto("ppe", "PPE", "Safety glasses", "Wear always", true, true)),
            List.of(
                new ChecklistItemDto("base", "Base", "Diagonals", "Check square", false, false)),
            List.of(),
            List.of()),
        List.of(
            new com.shedplanner.jsf.dto.StructuralCheckDto(
                "Floor Joists", "47x100mm (2x4) C24", 400, 0.0, 2.04, 0, "PASS", "Solid base"),
            new com.shedplanner.jsf.dto.StructuralCheckDto(
                "Door Header / Lintel",
                "2x 47x75mm (2x3) C24",
                600,
                1.5,
                1.35,
                111,
                "ADVISORY",
                "Upgrade header")),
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
                37.3)));
  }
}
