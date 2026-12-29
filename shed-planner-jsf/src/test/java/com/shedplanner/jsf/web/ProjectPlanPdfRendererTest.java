package com.shedplanner.jsf.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.shedplanner.jsf.dto.BuildStageDto;
import com.shedplanner.jsf.dto.ChecklistItemDto;
import com.shedplanner.jsf.dto.CutListItemDto;
import com.shedplanner.jsf.dto.DiyChecklistDto;
import com.shedplanner.jsf.dto.MaterialItemDto;
import com.shedplanner.jsf.dto.PlanningRuleCheckDto;
import com.shedplanner.jsf.dto.ProjectDetailDto;
import com.shedplanner.jsf.dto.ProjectParameterDto;
import com.shedplanner.jsf.dto.ProjectVisualDto;
import com.shedplanner.jsf.dto.StageDiagramDto;
import com.shedplanner.jsf.dto.StageMaterialDto;
import com.shedplanner.jsf.dto.UkPlanningAssessmentDto;
import java.io.IOException;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;

class ProjectPlanPdfRendererTest {

  private static final UUID PROJECT_ID = UUID.fromString("33333333-3333-3333-3333-333333333333");
  private static final String PNG_1X1 =
      "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNk+A8AAQUBAScY42YAAAAASUVORK5CYII=";

  private final ProjectPlanPdfRenderer renderer =
      new ProjectPlanPdfRenderer(new ProjectPlanPdfHtmlBuilder());

  @Test
  void rendersFullProjectWithSvgsAndPngIntoValidPdf() throws IOException {
    ProjectDetailDto project =
        new ProjectDetailDto(
            PROJECT_ID,
            "u1",
            "Garden Workshop",
            "3m x 2m apex timber workshop",
            Instant.parse("2026-02-01T12:00:00Z"),
            "<svg viewBox='0 0 260 150' xmlns='http://www.w3.org/2000/svg'><rect x='55' y='58' width='150' height='54' fill='#d6ab7c' stroke='#4a2511'/></svg>",
            "<svg viewBox='0 0 260 150'><rect x='55' y='58' width='150' height='54' fill='#d6ab7c' stroke='#4a2511'/></svg>",
            List.of(new ProjectParameterDto("Width", "3.0", "m")),
            List.of(
                new MaterialItemDto(
                    "C24 Timber",
                    new BigDecimal("20"),
                    "lengths",
                    new BigDecimal("180.00"),
                    "Timber Merchant",
                    "Wall Framing")),
            List.of(
                new BuildStageDto(
                    1,
                    "Foundation",
                    "Overview:\nBuild a level base.\n1. Mark corners and level blocks.",
                    List.of(new StageMaterialDto("Blocks", new BigDecimal("12"), "blocks")),
                    List.of(
                        new StageDiagramDto(
                            "Base Grid",
                            "SVG",
                            "<svg viewBox='0 0 260 120'><rect x='30' y='18' width='200' height='74' fill='#edf2f7' stroke='#4a5568'/></svg>")))),
            List.of(
                new CutListItemDto(
                    "Floor", "Rim Joist", "C24 47x145", 2, "3000 mm", "3.0m stock", "Square cut")),
            new UkPlanningAssessmentDto(
                true,
                "LIKELY_PERMITTED_DEVELOPMENT",
                "Likely Permitted Development",
                "All checks passed.",
                2.5,
                2.2,
                6.0,
                List.of(new PlanningRuleCheckDto("Eaves Height", "PASS", "Max 2.5m", "2.2m OK")),
                List.of("GPDO note")),
            new DiyChecklistDto(
                List.of(
                    new ChecklistItemDto(
                        "ppe_glasses", "PPE", "Safety glasses", "Wear always", true, true)),
                List.of(),
                List.of(),
                List.of()),
            List.of(),
            List.of());
    ProjectVisualDto visual =
        new ProjectVisualDto(
            PROJECT_ID,
            "image/png",
            PNG_1X1,
            "Sunny garden",
            "16:9",
            "gemini-nano-banana-2.1",
            Instant.parse("2026-02-01T12:00:00Z"));

    byte[] pdfBytes = renderer.render(project, visual);
    assertThat(pdfBytes).isNotEmpty();

    try (PDDocument document = Loader.loadPDF(pdfBytes)) {
      assertThat(document.getNumberOfPages()).isGreaterThanOrEqualTo(1);
      String text = new PDFTextStripper().getText(document);
      assertThat(text)
          .contains("Garden Workshop")
          .contains("C24 Timber")
          .contains("Rim Joist")
          .contains("Likely Permitted Development")
          .contains("Safety glasses")
          .contains("Stage 1: Foundation")
          .contains("1. Mark corners and level blocks.");
    }
  }

  @Test
  void rendersMinimalProjectWithBareSvgFixture() throws IOException {
    ProjectDetailDto minimal =
        new ProjectDetailDto(
            PROJECT_ID,
            "u1",
            "Minimal Shed",
            "Basic fixture",
            Instant.parse("2026-02-01T12:00:00Z"),
            "<svg/>",
            "<svg/>",
            List.of(),
            List.of(),
            List.of(),
            List.of(),
            null,
            null,
            List.of(),
            List.of());

    byte[] pdfBytes = renderer.render(minimal, (ProjectVisualDto) null);
    try (PDDocument document = Loader.loadPDF(pdfBytes)) {
      assertThat(document.getNumberOfPages()).isGreaterThanOrEqualTo(1);
      assertThat(new PDFTextStripper().getText(document)).contains("Minimal Shed");
    }
  }

  @Test
  void resolvesOnlyDataUris() {
    String dataUri = "data:image/png;base64," + PNG_1X1;
    assertThat(ProjectPlanPdfRenderer.resolveDataUriOnly(null, dataUri)).isEqualTo(dataUri);
    assertThat(ProjectPlanPdfRenderer.resolveDataUriOnly(null, "DATA:image/svg+xml;base64,abc"))
        .isEqualTo("DATA:image/svg+xml;base64,abc");
    assertThat(ProjectPlanPdfRenderer.resolveDataUriOnly(null, "http://example.com/a.png"))
        .isNull();
    assertThat(ProjectPlanPdfRenderer.resolveDataUriOnly(null, "https://example.com/a.png"))
        .isNull();
    assertThat(ProjectPlanPdfRenderer.resolveDataUriOnly(null, "file:///etc/passwd")).isNull();
    assertThat(ProjectPlanPdfRenderer.resolveDataUriOnly(null, "/relative/path.png")).isNull();
    assertThat(ProjectPlanPdfRenderer.resolveDataUriOnly(null, null)).isNull();
  }
}
