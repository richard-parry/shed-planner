package com.shedplanner.planner.service;

import com.shedplanner.planner.service.ShedCalculationResult.BirdsmouthSpec;
import com.shedplanner.planner.service.UkSpanTables.TimberSection;
import java.util.Locale;

/** Roof framing, sheathing, covering, and birdsmouth calculator using UK C24 span tables. */
final class RoofPlanCalculator {

  static final double ROOF_OVERHANG_M = 0.30;
  static final int ROOF_OVERHANG_MM = 300;
  static final double FLAT_PITCH_DEG = 10.0;
  static final double FLAT_ROOF_TARGET_DROP_M = 0.15;
  static final double FLAT_ROOF_MIN_PITCH_DEG = 1.5;
  static final double FLAT_ROOF_MAX_PITCH_DEG = 9.5;
  static final double APEX_PITCH_DEG = 22.5;
  static final double GAMBREL_LOWER_PITCH_DEG = 60.0;
  static final double GAMBREL_UPPER_PITCH_DEG = 20.0;

  private static final String KEY_FIBRE_CEMENT = "roofing_fibre_cement_sheets";
  private static final java.util.List<java.util.Map.Entry<String, String>> ROOF_COVERING_KEYS =
      java.util.List.of(
          java.util.Map.entry("bitumen", "roofing_bitumen_sheets"),
          java.util.Map.entry("polycarbonate", "roofing_polycarbonate_sheets"),
          java.util.Map.entry("fibre", KEY_FIBRE_CEMENT),
          java.util.Map.entry("fiber", KEY_FIBRE_CEMENT),
          java.util.Map.entry("cement", KEY_FIBRE_CEMENT),
          java.util.Map.entry("epdm", "roofing_epdm"),
          java.util.Map.entry("metal", "roofing_metal"),
          java.util.Map.entry("shingle", "roofing_felt_shingles"),
          java.util.Map.entry("liquid", "roofing_liquid"));
  private static final double STANDARD_WASTE_FACTOR = 1.10;
  private static final double OSB_SHEET_AREA_M2 = 2.44 * 1.22;
  private static final double FELT_ROLL_COVERAGE_M2 = 8.5;
  private static final double EPDM_WASTE_FACTOR = 1.15;
  private static final double METAL_ROOF_WASTE_FACTOR = 1.12;
  private static final double SHINGLE_PACK_COVERAGE_M2 = 3.0;
  private static final double LIQUID_TIN_COVERAGE_M2 = 5.0;
  private static final double BITUMEN_SHEET_COVERAGE_M2 = 1.56;
  private static final double POLYCARBONATE_SHEET_COVERAGE_M2 = 1.90;
  private static final double FIBRE_CEMENT_SHEET_COVERAGE_M2 = 2.20;
  private static final double GAMBREL_LOWER_RUN_RATIO = 0.25;
  private static final double GAMBREL_UPPER_RUN_RATIO = 0.75;
  private static final double RIGHT_ANGLE_DEG = 90.0;
  private static final int MIN_MAX_NOTCH_MM = 10;

  private RoofPlanCalculator() {}

  /**
   * Computes complete roof geometry, C24 rafter sizing, OSB3 sheathing count, and covering quantity
   * for a shed.
   *
   * <p>Dispatches based on {@code params.isFlatRoof()} and {@code params.roofType()} to {@link
   * #computeFlatRoof}, {@link #computeMonoPitchRoof}, {@link #computeGambrelRoof}, or {@link
   * #computeApexRoof}, then resolves the catalog covering key via {@link
   * #resolveRoofCoveringKey(String)}, computes covering units via {@link
   * #computeRoofCoveringQuantity(String, double)}, and calculates 18mm OSB3 sheet count with 10%
   * waste.
   *
   * @param params parsed shed parameters specifying roof type, slope direction, and covering
   * @param width shed width in metres
   * @param length shed length in metres
   * @param spacingMm rafter/stud centre spacing in millimetres
   * @param spacingM rafter/stud centre spacing in metres
   * @return populated {@link RoofCalc} record containing geometry, sizing, and material counts
   */
  static RoofCalc computeRoof(
      ShedParameters params, double width, double length, int spacingMm, double spacingM) {
    String lowerRoof = params.roofType().toLowerCase(Locale.ROOT);
    double roofLength = length + 2.0 * ROOF_OVERHANG_M;
    int rafterBays = (int) Math.ceil(roofLength / spacingM) + 1;

    RoofCalc geometry;
    if (params.isFlatRoof()) {
      geometry =
          computeFlatRoof(width, length, spacingMm, spacingM, params.isFlatRoofAlongLength());
    } else if (lowerRoof.contains("pent") || lowerRoof.contains("lean")) {
      geometry =
          computeMonoPitchRoof(
              width, length, roofLength, spacingMm, rafterBays, params.isLeanToRoof());
    } else if (lowerRoof.contains("barn") || lowerRoof.contains("gambrel")) {
      geometry = computeGambrelRoof(width, roofLength, spacingMm, rafterBays);
    } else {
      geometry = computeApexRoof(width, roofLength, spacingMm, rafterBays);
    }

    String coveringKey = resolveRoofCoveringKey(params.roofingMaterial());
    int coveringQty = computeRoofCoveringQuantity(coveringKey, geometry.roofAreaM2());
    int osb18RoofSheets =
        Math.max(
            1, (int) Math.ceil(geometry.roofAreaM2() * STANDARD_WASTE_FACTOR / OSB_SHEET_AREA_M2));

    return new RoofCalc(
        geometry.pitchDegrees(),
        geometry.riseM(),
        geometry.clearSpanM(),
        geometry.roofAreaM2(),
        geometry.gableExtraAreaM2(),
        geometry.rafterSection(),
        geometry.rafterMemberCount(),
        geometry.rafterCutLengthM(),
        geometry.secondaryRafterLengthM(),
        geometry.roofLengthM(),
        geometry.overhangAlongSlopeMm(),
        geometry.isMonoPitch(),
        geometry.isFlatRoof(),
        geometry.slopeAlongLength(),
        geometry.requiresPurlin(),
        osb18RoofSheets,
        coveringKey,
        coveringQty);
  }

  /**
   * Calculates the drainage pitch in degrees for a flat roof given its span.
   *
   * <p>Computes {@code atan(FLAT_ROOF_TARGET_DROP_M / max(1.0, spanMeters))} in degrees, clamps the
   * result between {@link #FLAT_ROOF_MIN_PITCH_DEG} and {@link #FLAT_ROOF_MAX_PITCH_DEG}, and
   * rounds to one decimal place.
   *
   * @param spanMeters roof drainage span in metres
   * @return flat roof pitch in degrees rounded to 0.1 degree
   */
  static double calculateFlatRoofPitchDegrees(double spanMeters) {
    double safeSpan = Math.max(1.0, spanMeters);
    double rawDeg = Math.toDegrees(Math.atan(FLAT_ROOF_TARGET_DROP_M / safeSpan));
    double clamped = Math.max(FLAT_ROOF_MIN_PITCH_DEG, Math.min(FLAT_ROOF_MAX_PITCH_DEG, rawDeg));
    return Math.round(clamped * 10.0) / 10.0;
  }

  /**
   * Computes birdsmouth notch geometry while respecting the structural 1/3 rafter-depth limit.
   *
   * <p>Caps perpendicular notch depth at {@code max(10, rafterDepthMm / 3)}, shrinks the seat cut
   * length if {@code wallPlateWidthMm * sin(pitch)} would exceed that limit, calculates plumb cut
   * depth ({@code seatMm * tan(pitch)}) and plumb angle ({@code 90 - pitchDeg}), and sets cuts per
   * rafter to 2 for mono-pitch roofs or 1 for dual-slope trusses.
   *
   * @param pitchDeg roof pitch angle in degrees
   * @param rafterDepthMm vertical profile depth of the rafter timber in millimetres
   * @param wallPlateWidthMm width of the supporting top wall plate in millimetres
   * @param overhangAlongSlopeMm eaves overhang measured along the rafter slope in millimetres
   * @param monoPitch {@code true} for single-slope roofs requiring notches at both high and low
   *     plates
   * @return computed {@link BirdsmouthSpec}
   */
  static BirdsmouthSpec computeBirdsmouth(
      double pitchDeg,
      int rafterDepthMm,
      int wallPlateWidthMm,
      int overhangAlongSlopeMm,
      boolean monoPitch) {
    int maxDepthMm = Math.max(MIN_MAX_NOTCH_MM, rafterDepthMm / 3);
    double rad = Math.toRadians(pitchDeg);
    double sinP = Math.sin(rad);
    double seatMm = (wallPlateWidthMm * sinP > maxDepthMm) ? (maxDepthMm / sinP) : wallPlateWidthMm;
    int seatCutLengthMm = (int) Math.round(seatMm);
    int perpendicularDepthMm = (int) Math.round(seatMm * sinP);
    int plumbCutDepthMm = (int) Math.round(seatMm * Math.tan(rad));
    int cutsPerRafter = monoPitch ? 2 : 1;
    return new BirdsmouthSpec(
        overhangAlongSlopeMm,
        pitchDeg,
        RIGHT_ANGLE_DEG - pitchDeg,
        seatCutLengthMm,
        plumbCutDepthMm,
        perpendicularDepthMm,
        maxDepthMm,
        cutsPerRafter);
  }

  /**
   * Computes geometry and C24 joist selection for a flat roof sloping along either length or width.
   *
   * <p>Determines drainage span and perpendicular run from {@code slopeAlongLength}, computes pitch
   * via {@link #calculateFlatRoofPitchDegrees(double)}, adds 300mm overhangs on all four sides,
   * selects the C24 joist section and purlin flag from {@link UkSpanTables}, and calculates extra
   * tapered wall/gable area.
   *
   * @param width shed width in metres
   * @param length shed length in metres
   * @param spacingMm joist spacing in millimetres
   * @param spacingM joist spacing in metres
   * @param slopeAlongLength {@code true} if the roof drains along {@code length}; {@code false} if
   *     along {@code width}
   * @return {@link RoofCalc} with geometry and timber sizing (covering fields populated by caller)
   */
  private static RoofCalc computeFlatRoof(
      double width, double length, int spacingMm, double spacingM, boolean slopeAlongLength) {
    double slopeSpan = slopeAlongLength ? length : width;
    double runLength = slopeAlongLength ? width : length;
    double roofLength = runLength + 2.0 * ROOF_OVERHANG_M;
    int rafterCount = (int) Math.ceil(roofLength / spacingM) + 1;
    double pitchDeg = calculateFlatRoofPitchDegrees(slopeSpan);
    double pitchRad = Math.toRadians(pitchDeg);
    double rise = slopeSpan * Math.tan(pitchRad);
    double overhangAlongSlope = ROOF_OVERHANG_M / Math.cos(pitchRad);
    double slopeLength = Math.hypot(slopeSpan, rise) + 2.0 * overhangAlongSlope;
    double roofArea = slopeLength * roofLength;
    TimberSection section = UkSpanTables.selectFlatRoofJoist(slopeSpan, spacingMm);
    boolean purlin = UkSpanTables.exceedsFlatRoofSingleSpan(slopeSpan, spacingMm);
    double gableArea = (width + length) * rise;
    int overhangAlongSlopeMm = (int) Math.round(overhangAlongSlope * 1000.0);
    return new RoofCalc(
        pitchDeg,
        rise,
        slopeSpan,
        roofArea,
        gableArea,
        section,
        rafterCount,
        slopeLength,
        0.0,
        roofLength,
        overhangAlongSlopeMm,
        true,
        true,
        slopeAlongLength,
        purlin,
        0,
        "",
        0);
  }

  /**
   * Computes geometry and C24 joist selection for a Pent or Lean-To mono-pitch roof at 10 degrees.
   *
   * <p>Uses {@link #FLAT_PITCH_DEG} across {@code width}, omits the high-side eaves overhang when
   * {@code leanTo} is {@code true} (2 overhangs otherwise), computes total roof area and tapered
   * wall/gable cladding area, and looks up flat-roof C24 joist sizing in {@link UkSpanTables}.
   *
   * @param width shed width in metres
   * @param length shed length in metres
   * @param roofLength overall roof length including gable overhangs in metres
   * @param spacingMm joist spacing in millimetres
   * @param rafterCount number of rafter/joist members along {@code roofLength}
   * @param leanTo {@code true} for a lean-to roof flush against an adjacent wall on the high side
   * @return {@link RoofCalc} with mono-pitch geometry and timber sizing
   */
  private static RoofCalc computeMonoPitchRoof(
      double width,
      double length,
      double roofLength,
      int spacingMm,
      int rafterCount,
      boolean leanTo) {
    double pitchRad = Math.toRadians(FLAT_PITCH_DEG);
    double rise = width * Math.tan(pitchRad);
    double overhangAlongSlope = ROOF_OVERHANG_M / Math.cos(pitchRad);
    double slopeLength = Math.hypot(width, rise) + (leanTo ? 1.0 : 2.0) * overhangAlongSlope;
    double roofArea = slopeLength * roofLength;
    TimberSection section = UkSpanTables.selectFlatRoofJoist(width, spacingMm);
    boolean purlin = UkSpanTables.exceedsFlatRoofSingleSpan(width, spacingMm);
    // High wall extra area (length * rise) plus two tapered end-wall triangles (width * rise)
    double gableArea = (width + length) * rise;
    int overhangAlongSlopeMm = (int) Math.round(overhangAlongSlope * 1000.0);
    return new RoofCalc(
        FLAT_PITCH_DEG,
        rise,
        width,
        roofArea,
        gableArea,
        section,
        rafterCount,
        slopeLength,
        0.0,
        roofLength,
        overhangAlongSlopeMm,
        true,
        false,
        false,
        purlin,
        0,
        "",
        0);
  }

  /**
   * Computes geometry and C24 rafter selection for a symmetrical Apex gable roof at 22.5 degrees.
   *
   * <p>Derives rise and clear rafter span over {@code width / 2.0} at {@link #APEX_PITCH_DEG}, adds
   * the eaves overhang along the slope, doubles the slope area for both sides, selects C24 pitched
   * rafters and purlin flag via {@link UkSpanTables}, and doubles {@code rafterPairs} for total
   * rafter members.
   *
   * @param width shed width in metres
   * @param roofLength overall roof length including gable overhangs in metres
   * @param spacingMm truss spacing in millimetres
   * @param rafterPairs number of truss pairs along {@code roofLength}
   * @return {@link RoofCalc} with Apex geometry and rafter sizing
   */
  private static RoofCalc computeApexRoof(
      double width, double roofLength, int spacingMm, int rafterPairs) {
    double pitchRad = Math.toRadians(APEX_PITCH_DEG);
    double halfWidth = width / 2.0;
    double rise = halfWidth * Math.tan(pitchRad);
    double clearSpan = Math.hypot(halfWidth, rise);
    double overhangAlongSlope = ROOF_OVERHANG_M / Math.cos(pitchRad);
    double eachSlope = clearSpan + overhangAlongSlope;
    double roofArea = 2.0 * eachSlope * roofLength;
    TimberSection section = UkSpanTables.selectPitchedRoofRafter(clearSpan, spacingMm);
    boolean purlin = UkSpanTables.exceedsPitchedRoofSingleSpan(clearSpan, spacingMm);
    int overhangAlongSlopeMm = (int) Math.round(overhangAlongSlope * 1000.0);
    return new RoofCalc(
        APEX_PITCH_DEG,
        rise,
        clearSpan,
        roofArea,
        width * rise,
        section,
        rafterPairs * 2,
        eachSlope,
        0.0,
        roofLength,
        overhangAlongSlopeMm,
        false,
        false,
        false,
        purlin,
        0,
        "",
        0);
  }

  /**
   * Computes geometry and C24 rafter selection for a Barn (Gambrel) dual-pitch roof.
   *
   * <p>Splits each half-width into 25% lower run at {@link #GAMBREL_LOWER_PITCH_DEG} (60 deg) and
   * 75% upper run at {@link #GAMBREL_UPPER_PITCH_DEG} (20 deg), derives lower and upper rafter
   * lengths, uses the longer segment as the clear span for {@link UkSpanTables} sizing, and
   * computes the composite pentagonal gable area.
   *
   * @param width shed width in metres
   * @param roofLength overall roof length including gable overhangs in metres
   * @param spacingMm truss spacing in millimetres
   * @param rafterPairs number of gambrel truss pairs along {@code roofLength}
   * @return {@link RoofCalc} with Gambrel geometry and rafter sizing
   */
  private static RoofCalc computeGambrelRoof(
      double width, double roofLength, int spacingMm, int rafterPairs) {
    double halfWidth = width / 2.0;
    double lowerRun = halfWidth * GAMBREL_LOWER_RUN_RATIO;
    double upperRun = halfWidth * GAMBREL_UPPER_RUN_RATIO;
    double lowerRise = lowerRun * Math.tan(Math.toRadians(GAMBREL_LOWER_PITCH_DEG));
    double upperRise = upperRun * Math.tan(Math.toRadians(GAMBREL_UPPER_PITCH_DEG));
    double lowerSlope = Math.hypot(lowerRun, lowerRise);
    double upperSlope = Math.hypot(upperRun, upperRise);
    double clearSpan = Math.max(lowerSlope, upperSlope);
    double sideSlope = lowerSlope + upperSlope + ROOF_OVERHANG_M;
    double roofArea = 2.0 * sideSlope * roofLength;
    TimberSection section = UkSpanTables.selectPitchedRoofRafter(clearSpan, spacingMm);
    boolean purlin = UkSpanTables.exceedsPitchedRoofSingleSpan(clearSpan, spacingMm);
    double gableArea = 2.0 * (lowerRun * lowerRise + upperRun * (2.0 * lowerRise + upperRise));
    return new RoofCalc(
        GAMBREL_LOWER_PITCH_DEG,
        lowerRise + upperRise,
        clearSpan,
        roofArea,
        gableArea,
        section,
        rafterPairs * 2,
        lowerSlope + ROOF_OVERHANG_M,
        upperSlope,
        roofLength,
        ROOF_OVERHANG_MM,
        false,
        false,
        false,
        purlin,
        0,
        "",
        0);
  }

  /**
   * Resolves a user-facing roofing material name to its catalog material key.
   *
   * <p>Scans {@link #ROOF_COVERING_KEYS} in priority order using case-insensitive substring
   * matching against {@code roofingMaterial}, defaulting to {@code "roofing_felt"} if no keyword
   * matches.
   *
   * @param roofingMaterial user-selected roofing material label
   * @return catalog key corresponding to the roofing covering
   */
  private static String resolveRoofCoveringKey(String roofingMaterial) {
    String lower = roofingMaterial.toLowerCase(Locale.ROOT);
    for (var entry : ROOF_COVERING_KEYS) {
      if (lower.contains(entry.getKey())) {
        return entry.getValue();
      }
    }
    return "roofing_felt";
  }

  /**
   * Computes the purchase quantity of roof covering units for a given catalog key and roof area.
   *
   * <p>Applies material-specific waste multipliers and unit coverage factors (sheet coverage for
   * bitumen, polycarbonate, and fibre cement; square-metre area with waste for EPDM and metal;
   * pack/tin/roll coverage for shingles, liquid membrane, and felt), rounding up to whole units.
   *
   * @param coveringKey catalog material key returned by {@link #resolveRoofCoveringKey(String)}
   * @param roofAreaM2 total roof surface area in square metres
   * @return integer number of sheets, packs, rolls, tins, or square metres required
   */
  private static int computeRoofCoveringQuantity(String coveringKey, double roofAreaM2) {
    return switch (coveringKey) {
      case "roofing_bitumen_sheets" ->
          Math.max(
              1, (int) Math.ceil(roofAreaM2 * METAL_ROOF_WASTE_FACTOR / BITUMEN_SHEET_COVERAGE_M2));
      case "roofing_polycarbonate_sheets" ->
          Math.max(
              1,
              (int)
                  Math.ceil(
                      roofAreaM2 * METAL_ROOF_WASTE_FACTOR / POLYCARBONATE_SHEET_COVERAGE_M2));
      case KEY_FIBRE_CEMENT ->
          Math.max(
              1,
              (int) Math.ceil(roofAreaM2 * STANDARD_WASTE_FACTOR / FIBRE_CEMENT_SHEET_COVERAGE_M2));
      case "roofing_epdm" -> (int) Math.ceil(roofAreaM2 * EPDM_WASTE_FACTOR);
      case "roofing_metal" -> (int) Math.ceil(roofAreaM2 * METAL_ROOF_WASTE_FACTOR);
      case "roofing_felt_shingles" ->
          Math.max(
              1, (int) Math.ceil(roofAreaM2 * STANDARD_WASTE_FACTOR / SHINGLE_PACK_COVERAGE_M2));
      case "roofing_liquid" ->
          Math.max(1, (int) Math.ceil(roofAreaM2 * STANDARD_WASTE_FACTOR / LIQUID_TIN_COVERAGE_M2));
      default -> Math.max(1, (int) Math.ceil(roofAreaM2 / FELT_ROLL_COVERAGE_M2));
    };
  }

  record RoofCalc(
      double pitchDegrees,
      double riseM,
      double clearSpanM,
      double roofAreaM2,
      double gableExtraAreaM2,
      TimberSection rafterSection,
      int rafterMemberCount,
      double rafterCutLengthM,
      double secondaryRafterLengthM,
      double roofLengthM,
      int overhangAlongSlopeMm,
      boolean isMonoPitch,
      boolean isFlatRoof,
      boolean slopeAlongLength,
      boolean requiresPurlin,
      int osb18Sheets,
      String coveringKey,
      int coveringQuantity) {}
}
