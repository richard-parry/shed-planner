package com.shedplanner.planner.service;

import com.shedplanner.planner.domain.ProjectParameter;
import com.shedplanner.planner.domain.ShedProject;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Normalized shed project parameters used by the engineering calculator and diagram builder. */
@SuppressWarnings("PMD.CyclomaticComplexity")
public record ShedParameters(
    double widthMeters,
    double lengthMeters,
    double heightMeters,
    String baseMaterial,
    String roofType,
    String cladding,
    String roofingMaterial,
    int studSpacingMm,
    String floorDecking,
    String floorSupportStrategy,
    String flatRoofFallDirection,
    String doorPlacement,
    boolean includeWindows,
    String frontWall,
    String windowPlacement,
    String doorType,
    ShedOpeningsConfig openingsConfig,
    ShedInsulationSpec insulationSpec,
    ShedFinishSpec finishSpec,
    ShedEnvelopeSpec envelopeSpec) {

  public static final double DEFAULT_WIDTH_M = 2.4;
  public static final double DEFAULT_LENGTH_M = 3.0;
  public static final double DEFAULT_HEIGHT_M = 2.2;
  public static final String DEFAULT_BASE_MATERIAL = "Paving Slabs";
  public static final String DEFAULT_ROOF_TYPE = "Apex Roof";
  public static final String DEFAULT_CLADDING = "Tongue and Groove";
  public static final String DEFAULT_ROOFING_MATERIAL = "Felt";
  public static final int DEFAULT_STUD_SPACING_MM = 400;
  public static final int WIDE_STUD_SPACING_MM = 600;
  public static final String DEFAULT_FLOOR_DECKING = "18mm OSB";
  public static final String DEFAULT_FLOOR_SUPPORT_STRATEGY = "Deeper Timber Joists";
  public static final String DEFAULT_FLAT_ROOF_FALL_DIRECTION = "Width";
  public static final String DEFAULT_DOOR_PLACEMENT = "Front Center";
  public static final boolean DEFAULT_INCLUDE_WINDOWS = false;
  public static final String DEFAULT_FRONT_WALL = "Width";
  public static final String DEFAULT_WINDOW_PLACEMENT = "";
  public static final String DEFAULT_DOOR_TYPE = "Single";
  public static final String DOUBLE_DOOR_TYPE = "Double";
  public static final String STABLE_DOOR_TYPE = "Stable Door";
  public static final double MIN_DOUBLE_DOOR_WALL_M = 2.1;

  private static final double MIN_DIMENSION_M = 1.0;
  private static final double MAX_WIDTH_M = 12.0;
  private static final double MAX_LENGTH_M = 20.0;
  private static final double MIN_HEIGHT_M = 1.8;
  private static final double MAX_HEIGHT_M = 4.0;
  private static final double METER_THRESHOLD = 1.0;
  private static final List<ShedDoorType> UPVC_FALLBACK_ORDER =
      List.of(ShedDoorType.BIFOLD_2400, ShedDoorType.FRENCH_UPVC, ShedDoorType.UPVC_SINGLE);
  private static final int SPACING_CUTOFF_MM = 500;

  public ShedParameters {
    openingsConfig = openingsConfig == null ? ShedOpeningsConfig.DEFAULT : openingsConfig;
    insulationSpec = insulationSpec == null ? ShedInsulationSpec.NONE : insulationSpec;
    finishSpec = finishSpec == null ? ShedFinishSpec.DEFAULT : finishSpec;
    envelopeSpec = envelopeSpec == null ? ShedEnvelopeSpec.DEFAULT : envelopeSpec;
  }

  @SuppressWarnings("PMD.ExcessiveParameterList")
  public ShedParameters(
      double widthMeters,
      double lengthMeters,
      double heightMeters,
      String baseMaterial,
      String roofType,
      String cladding,
      String roofingMaterial,
      int studSpacingMm,
      String floorDecking,
      String floorSupportStrategy,
      String flatRoofFallDirection,
      String doorPlacement,
      boolean includeWindows,
      String frontWall,
      String windowPlacement,
      String doorType,
      ShedOpeningsConfig openingsConfig,
      ShedInsulationSpec insulationSpec,
      ShedFinishSpec finishSpec) {
    this(
        widthMeters,
        lengthMeters,
        heightMeters,
        baseMaterial,
        roofType,
        cladding,
        roofingMaterial,
        studSpacingMm,
        floorDecking,
        floorSupportStrategy,
        flatRoofFallDirection,
        doorPlacement,
        includeWindows,
        frontWall,
        windowPlacement,
        doorType,
        openingsConfig,
        insulationSpec,
        finishSpec,
        ShedEnvelopeSpec.DEFAULT);
  }

  public ShedParameters(
      double widthMeters,
      double lengthMeters,
      double heightMeters,
      String baseMaterial,
      String roofType,
      String cladding,
      String roofingMaterial,
      int studSpacingMm,
      String floorDecking,
      String floorSupportStrategy) {
    this(
        widthMeters,
        lengthMeters,
        heightMeters,
        baseMaterial,
        roofType,
        cladding,
        roofingMaterial,
        studSpacingMm,
        floorDecking,
        floorSupportStrategy,
        DEFAULT_FLAT_ROOF_FALL_DIRECTION,
        DEFAULT_DOOR_PLACEMENT,
        DEFAULT_INCLUDE_WINDOWS,
        DEFAULT_FRONT_WALL,
        DEFAULT_WINDOW_PLACEMENT,
        DEFAULT_DOOR_TYPE,
        ShedOpeningsConfig.DEFAULT,
        ShedInsulationSpec.NONE,
        ShedFinishSpec.DEFAULT);
  }

  @SuppressWarnings("PMD.ExcessiveParameterList")
  public ShedParameters(
      double widthMeters,
      double lengthMeters,
      double heightMeters,
      String baseMaterial,
      String roofType,
      String cladding,
      String roofingMaterial,
      int studSpacingMm,
      String floorDecking,
      String floorSupportStrategy,
      String flatRoofFallDirection,
      String doorPlacement,
      boolean includeWindows,
      String frontWall,
      String windowPlacement) {
    this(
        widthMeters,
        lengthMeters,
        heightMeters,
        baseMaterial,
        roofType,
        cladding,
        roofingMaterial,
        studSpacingMm,
        floorDecking,
        floorSupportStrategy,
        flatRoofFallDirection,
        doorPlacement,
        includeWindows,
        frontWall,
        windowPlacement,
        DEFAULT_DOOR_TYPE,
        ShedOpeningsConfig.DEFAULT,
        ShedInsulationSpec.NONE,
        ShedFinishSpec.DEFAULT);
  }

  @SuppressWarnings("PMD.ExcessiveParameterList")
  public ShedParameters(
      double widthMeters,
      double lengthMeters,
      double heightMeters,
      String baseMaterial,
      String roofType,
      String cladding,
      String roofingMaterial,
      int studSpacingMm,
      String floorDecking,
      String floorSupportStrategy,
      String flatRoofFallDirection,
      String doorPlacement,
      boolean includeWindows,
      String frontWall,
      String windowPlacement,
      String doorType) {
    this(
        widthMeters,
        lengthMeters,
        heightMeters,
        baseMaterial,
        roofType,
        cladding,
        roofingMaterial,
        studSpacingMm,
        floorDecking,
        floorSupportStrategy,
        flatRoofFallDirection,
        doorPlacement,
        includeWindows,
        frontWall,
        windowPlacement,
        doorType,
        ShedOpeningsConfig.DEFAULT,
        ShedInsulationSpec.NONE,
        ShedFinishSpec.DEFAULT);
  }

  public static ShedParameters fromProject(ShedProject project) {
    Map<String, String> values = new HashMap<>();
    for (ProjectParameter parameter : project.getParameters()) {
      String key = UkPlanningInputs.normalizeAsciiLower(parameter.getParamKey());
      String value = parameter.getParamValue() == null ? "" : parameter.getParamValue().trim();
      values.put(key, value);
    }

    String doorTypeRaw = textOrDefault(values.get("door_type"), DEFAULT_DOOR_TYPE);
    ShedDoorType parsedDoorType = ShedDoorType.parse(doorTypeRaw);
    ShedWindowType windowType =
        ShedWindowType.parse(values.get(ShedOpeningsConfig.KEY_WINDOW_TYPE));
    Integer explicitWindowCount =
        parseOptionalWindowCount(values.get(ShedOpeningsConfig.KEY_WINDOW_COUNT));
    boolean manualMode =
        "manual"
            .equals(
                UkPlanningInputs.normalizeAsciiLower(
                    values.getOrDefault(ShedOpeningsConfig.KEY_OPENINGS_MODE, "")));
    List<ShedOpening> manualOpenings =
        manualMode ? parseManualOpenings(values, parsedDoorType, windowType) : List.of();
    ShedOpeningsConfig openingsConfig =
        new ShedOpeningsConfig(explicitWindowCount, windowType, manualMode, manualOpenings);

    boolean includeWindows = resolveIncludeWindows(values, explicitWindowCount, manualOpenings);
    String thicknessRaw =
        values.getOrDefault(
            ShedInsulationSpec.KEY_INSULATION_THICKNESS,
            values.getOrDefault("insulation_thickness", ""));
    ShedInsulationSpec insulationSpec =
        ShedInsulationSpec.fromValues(
            values.get(ShedInsulationSpec.KEY_INSULATION_SCOPE),
            thicknessRaw,
            values.get(ShedInsulationSpec.KEY_INTERNAL_LINING));
    ShedFinishSpec finishSpec =
        new ShedFinishSpec(
            values.get(ShedFinishSpec.KEY_EXTERIOR_FINISH),
            values.get(ShedFinishSpec.KEY_FINISH_COLOUR));
    ShedEnvelopeSpec envelopeSpec =
        ShedEnvelopeSpec.fromValues(
            values.get(ShedEnvelopeSpec.KEY_CLADDING_ORIENTATION),
            values.get(ShedEnvelopeSpec.KEY_INCLUDE_ROOF_TRIM),
            values.get(ShedEnvelopeSpec.KEY_INCLUDE_GUTTERING));

    return new ShedParameters(
        parseDimension(values.get("width"), DEFAULT_WIDTH_M, MIN_DIMENSION_M, MAX_WIDTH_M),
        parseDimension(values.get("length"), DEFAULT_LENGTH_M, MIN_DIMENSION_M, MAX_LENGTH_M),
        parseDimension(values.get("height"), DEFAULT_HEIGHT_M, MIN_HEIGHT_M, MAX_HEIGHT_M),
        textOrDefault(values.get("base_material"), DEFAULT_BASE_MATERIAL),
        textOrDefault(values.get("roof_type"), DEFAULT_ROOF_TYPE),
        textOrDefault(values.get("cladding"), DEFAULT_CLADDING),
        textOrDefault(values.get("roofing_material"), DEFAULT_ROOFING_MATERIAL),
        parseSpacingMm(values.get("stud_spacing")),
        textOrDefault(values.get("floor_decking"), DEFAULT_FLOOR_DECKING),
        textOrDefault(values.get("floor_support_strategy"), DEFAULT_FLOOR_SUPPORT_STRATEGY),
        textOrDefault(values.get("flat_roof_fall_direction"), DEFAULT_FLAT_ROOF_FALL_DIRECTION),
        textOrDefault(values.get("door_placement"), DEFAULT_DOOR_PLACEMENT),
        includeWindows,
        textOrDefault(values.get("front_wall"), DEFAULT_FRONT_WALL),
        textOrDefault(values.get("window_placement"), DEFAULT_WINDOW_PLACEMENT),
        doorTypeRaw,
        openingsConfig,
        insulationSpec,
        finishSpec,
        envelopeSpec);
  }

  public boolean isSolidBase() {
    String lower = baseMaterial.toLowerCase(Locale.ROOT);
    return lower.contains("concrete")
        || lower.contains("paving")
        || lower.contains("slab")
        || lower.contains("grid")
        || lower.contains("gravel");
  }

  public boolean usesGroundScrews() {
    return !isSolidBase() && baseMaterial.toLowerCase(Locale.ROOT).contains("screw");
  }

  public boolean usesQuickJack() {
    if (isSolidBase()) {
      return false;
    }
    String lower = baseMaterial.toLowerCase(Locale.ROOT);
    return lower.contains("quickjack") || lower.contains("quick jack");
  }

  public boolean usesFlooringBoards22mm() {
    String lower = floorDecking.toLowerCase(Locale.ROOT);
    return lower.contains("22") || lower.contains("board");
  }

  public boolean prefersMoreGroundSupports() {
    String lower = floorSupportStrategy.toLowerCase(Locale.ROOT);
    return lower.contains("support") || lower.contains("screw") || lower.contains("pillar");
  }

  public boolean isFlatRoof() {
    return roofType != null && roofType.toLowerCase(Locale.ROOT).contains("flat");
  }

  public boolean isLeanToRoof() {
    return roofType != null && UkPlanningInputs.normalizeAsciiLower(roofType).contains("lean");
  }

  public WallFace leanToBlockedWall() {
    if (!isLeanToRoof()) {
      return null;
    }
    return isFrontOnLengthWall() ? WallFace.BACK : WallFace.LEFT_SIDE;
  }

  public boolean isWallBlockedForOpenings(WallFace face) {
    return face != null && face == leanToBlockedWall();
  }

  public boolean isFlatRoofAlongLength() {
    return isFlatRoof()
        && flatRoofFallDirection != null
        && flatRoofFallDirection.toLowerCase(Locale.ROOT).contains("length");
  }

  public boolean isFrontOnLengthWall() {
    return frontWall != null && frontWall.toLowerCase(Locale.ROOT).contains("length");
  }

  public double frontWallLengthMeters() {
    return isFrontOnLengthWall() ? lengthMeters : widthMeters;
  }

  public double sideWallLengthMeters() {
    return isFrontOnLengthWall() ? widthMeters : lengthMeters;
  }

  public boolean isDoorOnLeftSide() {
    return normalizedDoorPlacement().contains("left side");
  }

  public boolean isDoorOnRightSide() {
    return normalizedDoorPlacement().contains("right side");
  }

  public boolean isDoorOnSide() {
    return isDoorOnLeftSide() || isDoorOnRightSide();
  }

  public boolean isDoorOnBack() {
    return normalizedDoorPlacement().contains("back");
  }

  public boolean isDoorOnFront() {
    return !isDoorOnSide() && !isDoorOnBack();
  }

  public boolean isDoorFrontLeft() {
    return isDoorOnFront() && normalizedDoorPlacement().contains("left");
  }

  public boolean isDoorFrontRight() {
    return isDoorOnFront() && normalizedDoorPlacement().contains("right");
  }

  public double doorWallLengthMeters() {
    return isDoorOnSide() ? sideWallLengthMeters() : frontWallLengthMeters();
  }

  public boolean isDoubleDoorAllowed() {
    return doorWallLengthMeters() >= MIN_DOUBLE_DOOR_WALL_M;
  }

  public boolean isDoubleDoor() {
    ShedDoorType dt = parsedDoorType();
    return dt == ShedDoorType.DOUBLE || dt.isFrenchDoor();
  }

  public boolean isWideDoor() {
    return parsedDoorType().isWideOpening();
  }

  public boolean isStableDoor() {
    return ShedDoorType.parse(doorType) == ShedDoorType.STABLE;
  }

  public ShedDoorType parsedDoorType() {
    ShedDoorType parsed = ShedDoorType.parse(doorType);
    double wallM = doorWallLengthMeters();
    if (parsed.fitsWallMeters(wallM)) {
      return parsed;
    }
    return degradeDoorType(parsed, wallM);
  }

  public boolean hasUpvcOpenings() {
    return parsedDoorType().isUpvc() || (includeWindows && openingsConfig.windowType().isUpvc());
  }

  public boolean supportsCladdingOrientation() {
    String lower = UkPlanningInputs.normalizeAsciiLower(cladding);
    return lower.contains("tongue") || lower.contains("shiplap");
  }

  public boolean isVerticalCladding() {
    return supportsCladdingOrientation() && envelopeSpec.isVertical();
  }

  public boolean includeRoofTrim() {
    return envelopeSpec.includeRoofTrim();
  }

  public boolean includeGuttering() {
    return envelopeSpec.includeGuttering();
  }

  private static ShedDoorType degradeDoorType(ShedDoorType requested, double wallM) {
    if (requested.isUpvc()) {
      for (ShedDoorType candidate : UPVC_FALLBACK_ORDER) {
        if (candidate.ordinal() < requested.ordinal() && candidate.fitsWallMeters(wallM)) {
          return candidate;
        }
      }
    }
    return ShedDoorType.SINGLE;
  }

  private String normalizedDoorPlacement() {
    return doorPlacement == null ? "" : doorPlacement.toLowerCase(Locale.ROOT);
  }

  private static boolean resolveIncludeWindows(
      Map<String, String> values, Integer explicitWindowCount, List<ShedOpening> manualOpenings) {
    if (!manualOpenings.isEmpty()) {
      return manualOpenings.stream().anyMatch(ShedOpening::isWindow);
    }
    if (explicitWindowCount != null) {
      return explicitWindowCount > 0;
    }
    return parseIncludeWindows(values.get("include_windows"));
  }

  private static Integer parseOptionalWindowCount(String raw) {
    if (raw == null || raw.isBlank()) {
      return null;
    }
    try {
      int parsed = Integer.parseInt(raw.trim());
      return Math.max(0, Math.min(ShedOpeningsConfig.MAX_WINDOWS, parsed));
    } catch (NumberFormatException ex) {
      return null;
    }
  }

  private static List<ShedOpening> parseManualOpenings(
      Map<String, String> values, ShedDoorType doorType, ShedWindowType windowType) {
    List<ShedOpening> result = new ArrayList<>();
    ShedOpening.parseParameter("opening_d1", values.get("opening_d1"), doorType, windowType)
        .ifPresent(result::add);
    for (int i = 1; i <= ShedOpeningsConfig.MAX_WINDOWS; i++) {
      String key = "opening_w" + i;
      ShedOpening.parseParameter(key, values.get(key), doorType, windowType).ifPresent(result::add);
    }
    return List.copyOf(result);
  }

  private static boolean parseIncludeWindows(String raw) {
    if (raw == null || raw.isBlank()) {
      return DEFAULT_INCLUDE_WINDOWS;
    }
    String lower = UkPlanningInputs.normalizeAsciiLower(raw);
    return "yes".equals(lower) || "true".equals(lower) || "1".equals(lower);
  }

  private static double parseDimension(String raw, double defaultValue, double min, double max) {
    if (raw == null || raw.isBlank()) {
      return defaultValue;
    }
    try {
      double parsed = Double.parseDouble(raw);
      if (!Double.isFinite(parsed) || parsed <= 0) {
        return defaultValue;
      }
      return Math.max(min, Math.min(max, parsed));
    } catch (NumberFormatException ex) {
      return defaultValue;
    }
  }

  private static int parseSpacingMm(String raw) {
    if (raw == null || raw.isBlank()) {
      return DEFAULT_STUD_SPACING_MM;
    }
    try {
      double parsed = Double.parseDouble(raw);
      if (!Double.isFinite(parsed) || parsed <= 0) {
        return DEFAULT_STUD_SPACING_MM;
      }
      double mm = parsed <= METER_THRESHOLD ? parsed * 1000.0 : parsed;
      return mm >= SPACING_CUTOFF_MM ? WIDE_STUD_SPACING_MM : DEFAULT_STUD_SPACING_MM;
    } catch (NumberFormatException ex) {
      return DEFAULT_STUD_SPACING_MM;
    }
  }

  private static String textOrDefault(String raw, String defaultValue) {
    return raw == null || raw.isBlank() ? defaultValue : raw;
  }
}
