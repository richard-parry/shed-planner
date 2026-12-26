package com.shedplanner.planner.service;

import com.shedplanner.planner.domain.ShedProject;
import com.shedplanner.planner.dto.PreviewCostCategoryDto;
import com.shedplanner.planner.dto.PreviewPlanningStatusDto;
import com.shedplanner.planner.dto.ProjectPreviewDto;
import com.shedplanner.planner.dto.ProjectPreviewRequest;
import com.shedplanner.planner.dto.UkPlanningAssessmentDto;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.List;
import java.util.Locale;

/** Builds a lightweight stateless preview DTO from computed engineering results. */
final class ProjectPreviewBuilder {

  private static final String LEVEL_DISABLED = "DISABLED";
  private static final String LEVEL_PASS = "PASS";
  private static final String LEVEL_ADVISORY = "ADVISORY";
  private static final String LEVEL_FAIL = "FAIL";

  private ProjectPreviewBuilder() {}

  static ProjectPreviewDto buildPreview(
      BasePlanGenerator basePlanGenerator, ProjectPreviewRequest request) {
    ShedProject transientProject =
        new ShedProject("preview", "Preview", "Preview", Instant.EPOCH, Instant.EPOCH);
    ProjectUpdateSupport.applyParameters(transientProject, request.parameters());
    List<PreviewCostCategoryDto> breakdown =
        basePlanGenerator.populateStarterPlanWithBreakdown(transientProject);
    ShedParameters params = ShedParameters.fromProject(transientProject);
    ShedCalculationResult calc = ShedPlanCalculator.calculate(params);
    UkPlanningInputs planningInputs = UkPlanningInputs.fromProject(transientProject);
    return build(params, calc, planningInputs, breakdown);
  }

  static ProjectPreviewDto build(
      ShedParameters params,
      ShedCalculationResult calc,
      UkPlanningInputs planningInputs,
      List<PreviewCostCategoryDto> costBreakdown) {
    String frontViewSvg = ShedElevationSvgBuilder.buildFrontViewSvg(params, calc);
    String sideViewSvg = ShedElevationSvgBuilder.buildSideViewSvg(params, calc);
    String floorFramingSvg = ShedDiagramBuilder.buildFloorFramingSvg(params, calc);

    double widthM = round(params.widthMeters(), 2);
    double lengthM = round(params.lengthMeters(), 2);
    double footprintAreaM2 = round(calc.floorAreaM2(), 2);
    double eavesHeightM = round(params.heightMeters(), 2);
    double ridgeHeightM = round(params.heightMeters() + calc.roofRiseM(), 2);
    double pitchDeg = round(calc.roofPitchDegrees(), 1);
    String roofPitchSummary = formatRoofPitchSummary(params, calc, pitchDeg);

    BigDecimal totalCost = sumCosts(costBreakdown);
    UkPlanningAssessmentDto assessment =
        UkPlanningPermissionEvaluator.evaluate(params, calc, planningInputs);
    PreviewPlanningStatusDto planningStatus = toPlanningStatus(assessment);
    var geometry3d = Shed3dGeometryBuilder.build(params, calc);
    var validationIssues =
        params.openingsConfig().manualMode()
            ? OpeningLayoutEngine.validate(params.openingsConfig().manualOpenings(), params, calc)
            : List.<com.shedplanner.planner.dto.OpeningValidationIssueDto>of();

    return new ProjectPreviewDto(
        frontViewSvg,
        sideViewSvg,
        floorFramingSvg,
        widthM,
        lengthM,
        footprintAreaM2,
        eavesHeightM,
        ridgeHeightM,
        pitchDeg,
        roofPitchSummary,
        totalCost,
        costBreakdown,
        planningStatus,
        geometry3d,
        validationIssues);
  }

  private static String formatRoofPitchSummary(
      ShedParameters params, ShedCalculationResult calc, double pitchDeg) {
    if (params.isFlatRoof()) {
      String axis = params.isFlatRoofAlongLength() ? "length" : "width";
      long dropMm = Math.round(calc.roofRiseM() * 1000.0);
      return String.format(
          Locale.ROOT, "Flat Roof · %.1f° fall across %s (~%dmm drop)", pitchDeg, axis, dropMm);
    }
    if (calc.wallHeightSpec().monoPitch()) {
      return String.format(Locale.ROOT, "%s · %.1f° single pitch", params.roofType(), pitchDeg);
    }
    return String.format(Locale.ROOT, "%s · %.1f° dual pitch", params.roofType(), pitchDeg);
  }

  private static BigDecimal sumCosts(List<PreviewCostCategoryDto> breakdown) {
    BigDecimal total = BigDecimal.ZERO;
    if (breakdown != null) {
      for (PreviewCostCategoryDto item : breakdown) {
        if (item != null && item.estimatedCost() != null) {
          total = total.add(item.estimatedCost());
        }
      }
    }
    return total.setScale(2, RoundingMode.HALF_UP);
  }

  private static PreviewPlanningStatusDto toPlanningStatus(UkPlanningAssessmentDto assessment) {
    if (assessment == null || !assessment.enabled()) {
      return new PreviewPlanningStatusDto(
          false,
          LEVEL_DISABLED,
          assessment == null
              ? UkPlanningPermissionEvaluator.STATUS_NOT_CHECKED
              : assessment.status(),
          assessment == null ? "UK Planning Permission Check Not Enabled" : assessment.headline());
    }
    String level =
        switch (assessment.status()) {
          case UkPlanningPermissionEvaluator.STATUS_REQUIRED -> LEVEL_FAIL;
          case UkPlanningPermissionEvaluator.STATUS_PERMITTED_WITH_CHECKS -> LEVEL_ADVISORY;
          default -> LEVEL_PASS;
        };
    return new PreviewPlanningStatusDto(true, level, assessment.status(), assessment.headline());
  }

  private static double round(double value, int scale) {
    return BigDecimal.valueOf(value).setScale(scale, RoundingMode.HALF_UP).doubleValue();
  }
}
