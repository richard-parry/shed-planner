package com.shedplanner.planner.service;

import com.shedplanner.planner.dto.Shed3dGeometryDto;
import com.shedplanner.planner.dto.Shed3dGeometryDto.Appearance3d;
import com.shedplanner.planner.dto.Shed3dGeometryDto.Base3d;
import com.shedplanner.planner.dto.Shed3dGeometryDto.Dimensions3d;
import com.shedplanner.planner.dto.Shed3dGeometryDto.Framing3d;
import com.shedplanner.planner.dto.Shed3dGeometryDto.Roof3d;
import com.shedplanner.planner.dto.ShedOpeningDto;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Locale;

/** Emits the structured 3D geometry JSON DTO from the same backend source of truth as SVGs. */
final class Shed3dGeometryBuilder {

  private Shed3dGeometryBuilder() {}

  /**
   * Builds the structured 3D geometry DTO consumed by the frontend 3D renderer.
   *
   * <p>Assembles {@link Dimensions3d}, {@link Roof3d}, {@link Base3d}, {@link Framing3d}, {@link
   * Appearance3d}, and resolved {@link ShedOpeningDto} entries from the shed parameters and
   * engineering calculation results. Ridge height is computed as eaves height plus roof rise,
   * gambrel detection checks whether the lower-cased roof type contains {@code "barn"} or {@code
   * "gambrel"}, dimensions and pitches are rounded to 1–3 decimal places, finish colours are
   * resolved via {@link ShedFinishSpec}, and openings are mapped from {@code
   * OpeningLayoutEngine.resolveOpenings(ShedParameters, ShedCalculationResult)}.
   *
   * @param params validated shed input parameters
   * @param calc calculated engineering outputs for the shed
   * @return populated {@link Shed3dGeometryDto} matching the SVG schematic and elevation views
   */
  static Shed3dGeometryDto build(ShedParameters params, ShedCalculationResult calc) {
    double ridgeHeight = params.heightMeters() + calc.roofRiseM();
    String lowerRoof = params.roofType().toLowerCase(Locale.ROOT);
    boolean gambrel = lowerRoof.contains("barn") || lowerRoof.contains("gambrel");
    ShedFinishSpec finish = params.finishSpec();

    Dimensions3d dimensions =
        new Dimensions3d(
            round2(params.widthMeters()),
            round2(params.lengthMeters()),
            round2(params.heightMeters()),
            round2(ridgeHeight),
            params.isFrontOnLengthWall());
    Roof3d roof =
        new Roof3d(
            params.roofType(),
            round1(calc.roofPitchDegrees()),
            round3(calc.roofRiseM()),
            round2(RoofPlanCalculator.ROOF_OVERHANG_M),
            calc.wallHeightSpec().monoPitch(),
            params.isFlatRoof(),
            params.isFlatRoofAlongLength(),
            gambrel,
            params.includeRoofTrim(),
            params.includeGuttering());
    Base3d base =
        new Base3d(
            params.baseMaterial(),
            params.isSolidBase(),
            params.usesGroundScrews(),
            params.usesQuickJack(),
            calc.activeBearerRows(),
            calc.supportsPerBearer());
    Framing3d framing =
        new Framing3d(
            params.studSpacingMm(),
            calc.wallStudSection().thicknessMm(),
            calc.wallStudSection().depthMm(),
            calc.selectedFloorOption().section().depthMm(),
            calc.rafterSection().depthMm(),
            params.insulationSpec().isInsulated(),
            params.insulationSpec().internalLining());
    Appearance3d appearance =
        new Appearance3d(
            params.cladding(),
            params.roofingMaterial(),
            finish.finishType(),
            finish.finishColour(),
            finish.resolveCladdingHex(params.cladding()),
            finish.resolveRoofHex(params.roofingMaterial()),
            finish.resolveTrimHex(),
            params.isVerticalCladding() ? "Vertical" : "Horizontal");
    List<ShedOpeningDto> openings =
        OpeningLayoutEngine.resolveOpenings(params, calc).stream()
            .map(
                op ->
                    new ShedOpeningDto(
                        op.id(),
                        op.kind().name(),
                        op.wall().name(),
                        op.offsetFromLeftMm(),
                        op.widthMm(),
                        op.heightMm(),
                        op.sillHeightMm(),
                        op.style()))
            .toList();
    return new Shed3dGeometryDto(dimensions, roof, base, framing, appearance, openings);
  }

  /**
   * Rounds a floating-point value to one decimal place for roof pitch serialization.
   *
   * <p>Uses {@link BigDecimal#valueOf(double)} with {@link RoundingMode#HALF_UP} scaling to 1
   * decimal place before converting back to {@code double}.
   *
   * @param val value to round
   * @return {@code val} rounded to 1 decimal place
   */
  private static double round1(double val) {
    return BigDecimal.valueOf(val).setScale(1, RoundingMode.HALF_UP).doubleValue();
  }

  /**
   * Rounds a floating-point value to two decimal places for meter-based dimension fields.
   *
   * <p>Uses {@link BigDecimal#valueOf(double)} with {@link RoundingMode#HALF_UP} scaling to 2
   * decimal places before converting back to {@code double}.
   *
   * @param val value to round
   * @return {@code val} rounded to 2 decimal places
   */
  private static double round2(double val) {
    return BigDecimal.valueOf(val).setScale(2, RoundingMode.HALF_UP).doubleValue();
  }

  /**
   * Rounds a floating-point value to three decimal places for millimeter-precision rise values.
   *
   * <p>Uses {@link BigDecimal#valueOf(double)} with {@link RoundingMode#HALF_UP} scaling to 3
   * decimal places before converting back to {@code double}.
   *
   * @param val value to round
   * @return {@code val} rounded to 3 decimal places
   */
  private static double round3(double val) {
    return BigDecimal.valueOf(val).setScale(3, RoundingMode.HALF_UP).doubleValue();
  }
}
