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

  private static double round1(double val) {
    return BigDecimal.valueOf(val).setScale(1, RoundingMode.HALF_UP).doubleValue();
  }

  private static double round2(double val) {
    return BigDecimal.valueOf(val).setScale(2, RoundingMode.HALF_UP).doubleValue();
  }

  private static double round3(double val) {
    return BigDecimal.valueOf(val).setScale(3, RoundingMode.HALF_UP).doubleValue();
  }
}
