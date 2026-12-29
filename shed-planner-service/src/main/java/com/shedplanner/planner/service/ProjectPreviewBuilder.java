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

  /**
   * Builds a stateless {@code ProjectPreviewDto} from a preview request without persisting any
   * project data.
   *
   * <p>Constructs a transient {@code ShedProject}, applies {@code request.parameters()} via {@code
   * ProjectUpdateSupport.applyParameters}, generates the starter plan and category cost breakdown
   * via {@code basePlanGenerator.populateStarterPlanWithBreakdown}, computes {@code
   * ShedParameters}, {@code ShedCalculationResult}, and {@code UkPlanningInputs}, and delegates DTO
   * assembly to {@code build}.
   *
   * @param basePlanGenerator generator used to compute the starter bill of materials and cost
   *     breakdown
   * @param request preview request containing user-selected shed parameters
   * @return assembled {@code ProjectPreviewDto}
   */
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

  /**
   * Assembles a {@code ProjectPreviewDto} from precomputed shed parameters, engineering results,
   * planning inputs, and cost categories.
   *
   * <p>Renders front, side, and floor-framing SVGs; rounds dimensional metrics and roof pitch;
   * formats the pitch summary via {@code formatRoofPitchSummary}; totals cost categories via {@code
   * sumCosts}; maps UK planning permission assessment via {@code toPlanningStatus}; generates 3D
   * geometry via {@code Shed3dGeometryBuilder.build}; and validates manual openings via {@code
   * OpeningLayoutEngine.validate} when manual opening mode is enabled.
   *
   * @param params normalized shed parameters
   * @param calc computed engineering and framing calculations
   * @param planningInputs UK planning permission inputs derived from project parameters
   * @param costBreakdown itemized cost categories returned by the plan generator
   * @return assembled {@code ProjectPreviewDto}
   */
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

  /**
   * Formats a concise summary label describing the shed roof type, pitch angle, and configuration.
   *
   * <p>For flat roofs, reports the fall angle, fall axis ({@code length} or {@code width}), and
   * drop in millimeters ({@code Math.round(calc.roofRiseM() * 1000.0)}); for pitched roofs, formats
   * the roof type name with {@code single pitch} or {@code dual pitch} based on {@code
   * calc.wallHeightSpec().monoPitch()}.
   *
   * @param params normalized shed parameters
   * @param calc computed engineering calculations containing roof rise and wall height specs
   * @param pitchDeg rounded roof pitch angle in degrees
   * @return human-readable roof pitch summary string
   */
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

  /**
   * Sums estimated costs across a list of preview cost categories.
   *
   * <p>Ignores {@code null} entries or entries with a {@code null} {@code estimatedCost()}, sums
   * from {@code BigDecimal.ZERO}, and scales the result to 2 decimal places using {@code
   * RoundingMode.HALF_UP}.
   *
   * @param breakdown list of cost breakdown categories; may be {@code null}
   * @return total estimated cost scaled to 2 decimal places
   */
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

  /**
   * Converts a detailed {@code UkPlanningAssessmentDto} into a compact {@code
   * PreviewPlanningStatusDto} indicator.
   *
   * <p>Returns a {@code DISABLED} status when {@code assessment} is null or disabled; otherwise
   * maps {@code STATUS_REQUIRED} to {@code FAIL}, {@code STATUS_PERMITTED_WITH_CHECKS} to {@code
   * ADVISORY}, and all other statuses to {@code PASS}.
   *
   * @param assessment evaluated UK planning permission assessment; may be {@code null}
   * @return compact planning status DTO for preview display
   */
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

  /**
   * Rounds a floating-point value to the given number of decimal places using {@code
   * RoundingMode.HALF_UP}.
   *
   * @param value numeric value to round
   * @param scale number of decimal places to retain
   * @return rounded {@code double} value
   */
  private static double round(double value, int scale) {
    return BigDecimal.valueOf(value).setScale(scale, RoundingMode.HALF_UP).doubleValue();
  }
}
