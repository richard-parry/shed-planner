package com.shedplanner.planner.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.shedplanner.planner.dto.PreviewCostCategoryDto;
import com.shedplanner.planner.dto.ProjectPreviewDto;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;

class ProjectPreviewBuilderTest {

  private static ShedParameters baseParams(String roofType, String fallDir) {
    return new ShedParameters(
        2.4,
        3.0,
        2.2,
        "Paving Slabs",
        roofType,
        "Tongue and Groove",
        "Felt",
        400,
        "18mm OSB",
        "Deeper Timber Joists",
        fallDir,
        "Front Center",
        false,
        "Width",
        "");
  }

  private static List<PreviewCostCategoryDto> sampleBreakdown() {
    return List.of(
        new PreviewCostCategoryDto("Foundation & Base", new BigDecimal("100.25")),
        new PreviewCostCategoryDto("Walls & Openings", new BigDecimal("250.50")));
  }

  @Test
  void buildsDualPitchApexPreviewWithDisabledPlanning() {
    ShedParameters params = baseParams("Apex Roof", "Width");
    ShedCalculationResult calc = ShedPlanCalculator.calculate(params);
    UkPlanningInputs planning =
        new UkPlanningInputs(false, false, "none", null, false, false, false);

    ProjectPreviewDto preview =
        ProjectPreviewBuilder.build(params, calc, planning, sampleBreakdown());

    assertThat(preview.frontViewSvg()).startsWith("<svg");
    assertThat(preview.sideViewSvg()).startsWith("<svg");
    assertThat(preview.floorFramingSvg()).startsWith("<svg");
    assertThat(preview.widthMeters()).isEqualTo(2.4);
    assertThat(preview.lengthMeters()).isEqualTo(3.0);
    assertThat(preview.footprintAreaM2()).isEqualTo(7.2);
    assertThat(preview.eavesHeightMeters()).isEqualTo(2.2);
    assertThat(preview.ridgeHeightMeters()).isGreaterThan(2.2);
    assertThat(preview.roofPitchSummary()).contains("Apex Roof").contains("dual pitch");
    assertThat(preview.estimatedTotalCost()).isEqualByComparingTo("350.75");
    assertThat(preview.planningStatus().enabled()).isFalse();
    assertThat(preview.planningStatus().level()).isEqualTo("DISABLED");
    assertThat(preview.planningStatus().status()).isEqualTo("NOT_CHECKED");
  }

  @Test
  void buildsMonoPitchAndFlatRoofSummaries() {
    ShedParameters pent = baseParams("Pent Roof", "Width");
    ProjectPreviewDto pentPreview =
        ProjectPreviewBuilder.build(
            pent,
            ShedPlanCalculator.calculate(pent),
            new UkPlanningInputs(false, false, "none", null, false, false, false),
            List.of());
    assertThat(pentPreview.roofPitchSummary()).contains("Pent Roof").contains("single pitch");
    assertThat(pentPreview.estimatedTotalCost()).isEqualByComparingTo("0.00");

    ShedParameters flatWidth = baseParams("Flat Roof", "Width");
    ProjectPreviewDto flatWidthPreview =
        ProjectPreviewBuilder.build(
            flatWidth,
            ShedPlanCalculator.calculate(flatWidth),
            new UkPlanningInputs(false, false, "none", null, false, false, false),
            null);
    assertThat(flatWidthPreview.roofPitchSummary())
        .contains("Flat Roof")
        .contains("across width")
        .contains("drop)");

    ShedParameters flatLength = baseParams("Flat Roof", "Length");
    ProjectPreviewDto flatLengthPreview =
        ProjectPreviewBuilder.build(
            flatLength,
            ShedPlanCalculator.calculate(flatLength),
            new UkPlanningInputs(false, false, "none", null, false, false, false),
            List.of());
    assertThat(flatLengthPreview.roofPitchSummary())
        .contains("Flat Roof")
        .contains("across length");
  }

  @Test
  void mapsAllPlanningStatusLevels() {
    ShedParameters params = baseParams("Apex Roof", "Width");
    ShedCalculationResult calc = ShedPlanCalculator.calculate(params);

    ProjectPreviewDto pass =
        ProjectPreviewBuilder.build(
            params,
            calc,
            new UkPlanningInputs(true, false, "none", 100.0, false, false, false),
            sampleBreakdown());
    assertThat(pass.planningStatus().enabled()).isTrue();
    assertThat(pass.planningStatus().level()).isEqualTo("PASS");

    ProjectPreviewDto advisory =
        ProjectPreviewBuilder.build(
            params,
            calc,
            new UkPlanningInputs(true, false, "none", null, false, false, false),
            sampleBreakdown());
    assertThat(advisory.planningStatus().level()).isEqualTo("ADVISORY");

    ProjectPreviewDto fail =
        ProjectPreviewBuilder.build(
            params,
            calc,
            new UkPlanningInputs(true, true, "none", 100.0, false, false, false),
            sampleBreakdown());
    assertThat(fail.planningStatus().level()).isEqualTo("FAIL");
  }
}
