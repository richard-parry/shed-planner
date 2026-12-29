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

  /**
   * Parses and normalizes raw project parameters into a validated {@link ShedParameters} instance.
   *
   * <p>Used at the entry point of engineering calculations, blueprint rendering, and prompt
   * generation to convert user-supplied key/value pairs into typed, clamped configuration values.
   *
   * <p>Internally collects parameters into a map with ASCII-lowercased keys and trimmed values,
   * resolves door/window/insulation/finish/envelope specifications via their respective parsers,
   * determines window inclusion from manual openings, explicit window count, or legacy flags, and
   * clamps dimensions and stud spacing to valid bounds with defaults for missing entries.
   *
   * @param project the persisted shed project containing raw parameter key/value entries
   * @return a normalized {@link ShedParameters} record ready for downstream calculations
   */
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

  /**
   * Determines whether the configured foundation is a continuous solid base rather than isolated
   * supports.
   *
   * <p>Used by floor framing, structural screening, and instruction builders to omit bearer rows
   * and ground supports when continuous bearing is provided.
   *
   * <p>Checks whether the lowercased {@code baseMaterial} text contains {@code "concrete"}, {@code
   * "paving"}, {@code "slab"}, {@code "grid"}, or {@code "gravel"}.
   *
   * @return {@code true} if the base material provides continuous solid support, {@code false}
   *     otherwise
   */
  public boolean isSolidBase() {
    String lower = baseMaterial.toLowerCase(Locale.ROOT);
    return lower.contains("concrete")
        || lower.contains("paving")
        || lower.contains("slab")
        || lower.contains("grid")
        || lower.contains("gravel");
  }

  /**
   * Checks whether the foundation uses driven ground screws instead of concrete piers or a solid
   * base.
   *
   * <p>Used when formatting foundation instructions and support descriptions.
   *
   * <p>Returns {@code true} only when {@link #isSolidBase()} is {@code false} and the lowercased
   * {@code baseMaterial} contains {@code "screw"}.
   *
   * @return {@code true} if ground screws are selected on a non-solid base
   */
  public boolean usesGroundScrews() {
    return !isSolidBase() && baseMaterial.toLowerCase(Locale.ROOT).contains("screw");
  }

  /**
   * Checks whether the foundation uses the adjustable QuickJack Pro support system.
   *
   * <p>Used by the calculator, BOM builder, and foundation instruction generator to compute jack
   * grids and omit 100x100mm timber bearer rows.
   *
   * <p>Returns {@code false} for solid bases; otherwise checks if the lowercased {@code
   * baseMaterial} contains {@code "quickjack"} or {@code "quick jack"}.
   *
   * @return {@code true} if QuickJack supports are active on a non-solid base
   */
  public boolean usesQuickJack() {
    if (isSolidBase()) {
      return false;
    }
    String lower = baseMaterial.toLowerCase(Locale.ROOT);
    return lower.contains("quickjack") || lower.contains("quick jack");
  }

  /**
   * Checks whether 22mm tongue-and-groove flooring boards are selected over 18mm OSB3 sheets.
   *
   * <p>Used when building the floor decking plan and stage instructions.
   *
   * <p>Inspects the lowercased {@code floorDecking} string for {@code "22"} or {@code "board"}.
   *
   * @return {@code true} if 22mm flooring boards are configured
   */
  public boolean usesFlooringBoards22mm() {
    String lower = floorDecking.toLowerCase(Locale.ROOT);
    return lower.contains("22") || lower.contains("board");
  }

  /**
   * Checks whether the user prefers adding more ground supports instead of deeper floor joists.
   *
   * <p>Used by floor option selection to choose between additional bearer rows with shallower
   * joists or fewer rows with deeper C24 joists.
   *
   * <p>Inspects the lowercased {@code floorSupportStrategy} for {@code "support"}, {@code "screw"},
   * or {@code "pillar"}.
   *
   * @return {@code true} if the more-supports strategy should be selected on non-solid bases
   */
  public boolean prefersMoreGroundSupports() {
    String lower = floorSupportStrategy.toLowerCase(Locale.ROOT);
    return lower.contains("support") || lower.contains("screw") || lower.contains("pillar");
  }

  /**
   * Checks whether the shed is configured with a flat (pent) roof.
   *
   * <p>Used by roof geometry, fall-direction checks, and structural check labeling.
   *
   * <p>Performs a null-safe case-insensitive substring match for {@code "flat"} on {@code
   * roofType}.
   *
   * @return {@code true} if the roof type represents a flat roof
   */
  public boolean isFlatRoof() {
    return roofType != null && roofType.toLowerCase(Locale.ROOT).contains("flat");
  }

  /**
   * Checks whether the shed is configured with a lean-to roof abutting an existing wall.
   *
   * <p>Used to identify the blocked supporting wall and adapt roof pitch and visual prompt rules.
   *
   * <p>Performs a null-safe ASCII-lowercased substring check for {@code "lean"} on {@code
   * roofType}.
   *
   * @return {@code true} if the roof type is a lean-to configuration
   */
  public boolean isLeanToRoof() {
    return roofType != null && UkPlanningInputs.normalizeAsciiLower(roofType).contains("lean");
  }

  /**
   * Returns the wall face that abuts the host structure for a lean-to roof and cannot have
   * openings.
   *
   * <p>Used when placing doors and windows and validating manual opening placements.
   *
   * <p>Returns {@code null} when {@link #isLeanToRoof()} is {@code false}; otherwise returns {@link
   * WallFace#BACK} if the front elevation is on the length wall, or {@link WallFace#LEFT_SIDE} when
   * the front elevation is on the width wall.
   *
   * @return the blocked {@link WallFace}, or {@code null} if the roof is not lean-to
   */
  public WallFace leanToBlockedWall() {
    if (!isLeanToRoof()) {
      return null;
    }
    return isFrontOnLengthWall() ? WallFace.BACK : WallFace.LEFT_SIDE;
  }

  /**
   * Checks whether a given wall face is blocked from containing doors or windows.
   *
   * <p>Used during opening layout and validation to prevent openings on a lean-to host wall.
   *
   * <p>Compares the non-null {@code face} by identity against {@link #leanToBlockedWall()}.
   *
   * @param face the wall face to inspect
   * @return {@code true} if {@code face} is non-null and matches the lean-to blocked wall
   */
  public boolean isWallBlockedForOpenings(WallFace face) {
    return face != null && face == leanToBlockedWall();
  }

  /**
   * Checks whether a flat roof slopes along the shed's length axis rather than its width axis.
   *
   * <p>Used by roof span, pitch, and prompt-generation calculations.
   *
   * <p>Requires {@link #isFlatRoof()} to be {@code true} and {@code flatRoofFallDirection} to be
   * non-null and contain {@code "length"} (case-insensitive).
   *
   * @return {@code true} if flat roof drainage falls along the length dimension
   */
  public boolean isFlatRoofAlongLength() {
    return isFlatRoof()
        && flatRoofFallDirection != null
        && flatRoofFallDirection.toLowerCase(Locale.ROOT).contains("length");
  }

  /**
   * Checks whether the shed's front elevation is oriented along the length wall rather than the
   * width wall.
   *
   * <p>Used to map front/back/side dimensions, door wall lengths, and lean-to wall orientation.
   *
   * <p>Checks if {@code frontWall} is non-null and contains {@code "length"} (case-insensitive).
   *
   * @return {@code true} if the front wall runs along {@code lengthMeters}
   */
  public boolean isFrontOnLengthWall() {
    return frontWall != null && frontWall.toLowerCase(Locale.ROOT).contains("length");
  }

  /**
   * Returns the physical length of the front (and back) wall in meters.
   *
   * <p>Used for elevation layout and door fit calculations.
   *
   * <p>Returns {@code lengthMeters} when {@link #isFrontOnLengthWall()} is {@code true}, or {@code
   * widthMeters} otherwise.
   *
   * @return the front wall length in meters
   */
  public double frontWallLengthMeters() {
    return isFrontOnLengthWall() ? lengthMeters : widthMeters;
  }

  /**
   * Returns the physical length of each side wall in meters.
   *
   * <p>Used for elevation layout and side-wall door fit calculations.
   *
   * <p>Returns {@code widthMeters} when {@link #isFrontOnLengthWall()} is {@code true}, or {@code
   * lengthMeters} otherwise.
   *
   * @return the side wall length in meters
   */
  public double sideWallLengthMeters() {
    return isFrontOnLengthWall() ? widthMeters : lengthMeters;
  }

  /**
   * Checks whether the door is placed on the left side wall.
   *
   * <p>Used by elevation framing and door-wall classification helpers.
   *
   * <p>Checks whether {@link #normalizedDoorPlacement()} contains {@code "left side"}.
   *
   * @return {@code true} if the door placement targets the left side wall
   */
  public boolean isDoorOnLeftSide() {
    return normalizedDoorPlacement().contains("left side");
  }

  /**
   * Checks whether the door is placed on the right side wall.
   *
   * <p>Used by elevation framing and door-wall classification helpers.
   *
   * <p>Checks whether {@link #normalizedDoorPlacement()} contains {@code "right side"}.
   *
   * @return {@code true} if the door placement targets the right side wall
   */
  public boolean isDoorOnRightSide() {
    return normalizedDoorPlacement().contains("right side");
  }

  /**
   * Checks whether the door is placed on either side wall (left or right).
   *
   * <p>Used to determine which wall dimension applies to the doorway and to differentiate front,
   * back, and side placements.
   *
   * <p>Combines {@link #isDoorOnLeftSide()} and {@link #isDoorOnRightSide()} with logical OR.
   *
   * @return {@code true} if the door is on the left or right side wall
   */
  public boolean isDoorOnSide() {
    return isDoorOnLeftSide() || isDoorOnRightSide();
  }

  /**
   * Checks whether the door is placed on the back wall.
   *
   * <p>Used by elevation framing and front-wall fallback logic.
   *
   * <p>Checks whether {@link #normalizedDoorPlacement()} contains {@code "back"}.
   *
   * @return {@code true} if the door placement targets the back wall
   */
  public boolean isDoorOnBack() {
    return normalizedDoorPlacement().contains("back");
  }

  /**
   * Checks whether the door is placed on the front wall.
   *
   * <p>Used as the default placement predicate when the door is not explicitly assigned to a side
   * or back wall.
   *
   * <p>Returns {@code true} when both {@link #isDoorOnSide()} and {@link #isDoorOnBack()} are
   * {@code false}.
   *
   * @return {@code true} if the door is on the front wall
   */
  public boolean isDoorOnFront() {
    return !isDoorOnSide() && !isDoorOnBack();
  }

  /**
   * Checks whether the door is placed toward the left of the front wall.
   *
   * <p>Used for horizontal door positioning within front wall framing.
   *
   * <p>Requires {@link #isDoorOnFront()} and checks whether {@link #normalizedDoorPlacement()}
   * contains {@code "left"}.
   *
   * @return {@code true} if the door is on the front-left position
   */
  public boolean isDoorFrontLeft() {
    return isDoorOnFront() && normalizedDoorPlacement().contains("left");
  }

  /**
   * Checks whether the door is placed toward the right of the front wall.
   *
   * <p>Used for horizontal door positioning within front wall framing.
   *
   * <p>Requires {@link #isDoorOnFront()} and checks whether {@link #normalizedDoorPlacement()}
   * contains {@code "right"}.
   *
   * @return {@code true} if the door is on the front-right position
   */
  public boolean isDoorFrontRight() {
    return isDoorOnFront() && normalizedDoorPlacement().contains("right");
  }

  /**
   * Returns the total length in meters of the wall containing the primary door.
   *
   * <p>Used to check whether wide or double door types physically fit on the chosen wall.
   *
   * <p>Delegates to {@link #sideWallLengthMeters()} when {@link #isDoorOnSide()} is {@code true},
   * and {@link #frontWallLengthMeters()} otherwise.
   *
   * @return the length in meters of the wall housing the door
   */
  public double doorWallLengthMeters() {
    return isDoorOnSide() ? sideWallLengthMeters() : frontWallLengthMeters();
  }

  /**
   * Checks whether the door wall is wide enough to accommodate a standard double door.
   *
   * <p>Used as a quick gate for double-door eligibility in layout and validation logic.
   *
   * <p>Compares {@link #doorWallLengthMeters()} against {@link #MIN_DOUBLE_DOOR_WALL_M} (2.1m).
   *
   * @return {@code true} if the door wall meets or exceeds the minimum double-door width
   */
  public boolean isDoubleDoorAllowed() {
    return doorWallLengthMeters() >= MIN_DOUBLE_DOOR_WALL_M;
  }

  /**
   * Checks whether the effective resolved door is a double-leaf or French door.
   *
   * <p>Used by structural screening and wall framing to adjust header and doorway descriptions.
   *
   * <p>Inspects {@link #parsedDoorType()} for {@link ShedDoorType#DOUBLE} or {@link
   * ShedDoorType#isFrenchDoor()}.
   *
   * @return {@code true} if the resolved door is a timber double or French door
   */
  public boolean isDoubleDoor() {
    ShedDoorType dt = parsedDoorType();
    return dt == ShedDoorType.DOUBLE || dt.isFrenchDoor();
  }

  /**
   * Checks whether the effective resolved door requires a wide opening (e.g., double, French, or
   * bi-fold).
   *
   * <p>Used when sizing door headers and framing clearances.
   *
   * <p>Delegates to {@link ShedDoorType#isWideOpening()} on {@link #parsedDoorType()}.
   *
   * @return {@code true} if the resolved door type is a wide opening
   */
  public boolean isWideDoor() {
    return parsedDoorType().isWideOpening();
  }

  /**
   * Checks whether the configured door type is a split timber stable door.
   *
   * <p>Used for BOM hardware selection and stable-door visual rendering.
   *
   * <p>Parses the raw {@code doorType} directly via {@link ShedDoorType#parse(String)} and checks
   * equality with {@link ShedDoorType#STABLE}.
   *
   * @return {@code true} if the configured door type is a stable door
   */
  public boolean isStableDoor() {
    return ShedDoorType.parse(doorType) == ShedDoorType.STABLE;
  }

  /**
   * Resolves the effective {@link ShedDoorType} constrained to fit the target door wall.
   *
   * <p>Used throughout framing, BOM, structural checks, and prompt generation so oversized doors
   * automatically fall back to a narrower compatible option.
   *
   * <p>Parses {@code doorType} via {@link ShedDoorType#parse(String)}, checks {@link
   * ShedDoorType#fitsWallMeters(double)} against {@link #doorWallLengthMeters()}, and returns the
   * parsed type if it fits or delegates to {@link #degradeDoorType(ShedDoorType, double)}
   * otherwise.
   *
   * @return the effective {@link ShedDoorType} that fits the selected door wall
   */
  public ShedDoorType parsedDoorType() {
    ShedDoorType parsed = ShedDoorType.parse(doorType);
    double wallM = doorWallLengthMeters();
    if (parsed.fitsWallMeters(wallM)) {
      return parsed;
    }
    return degradeDoorType(parsed, wallM);
  }

  /**
   * Checks whether the shed includes any uPVC door or uPVC window openings.
   *
   * <p>Used to determine whether uPVC sealants and trim notes are needed in BOM and instructions.
   *
   * <p>Returns {@code true} if {@link #parsedDoorType()} is uPVC or if windows are enabled with a
   * uPVC {@link ShedWindowType}.
   *
   * @return {@code true} if at least one uPVC door or window is configured
   */
  public boolean hasUpvcOpenings() {
    return parsedDoorType().isUpvc() || (includeWindows && openingsConfig.windowType().isUpvc());
  }

  /**
   * Checks whether the selected exterior cladding supports choosing horizontal or vertical
   * installation.
   *
   * <p>Used to gate vertical counter-battening rules and orientation notes.
   *
   * <p>Normalizes {@code cladding} with {@link UkPlanningInputs#normalizeAsciiLower(String)} and
   * checks if it contains {@code "tongue"} or {@code "shiplap"}.
   *
   * @return {@code true} if the cladding material supports orientation selection
   */
  public boolean supportsCladdingOrientation() {
    String lower = UkPlanningInputs.normalizeAsciiLower(cladding);
    return lower.contains("tongue") || lower.contains("shiplap");
  }

  /**
   * Checks whether cladding should be installed vertically.
   *
   * <p>Used by cladding instructions, batten calculations, and prompt descriptions.
   *
   * <p>Requires both {@link #supportsCladdingOrientation()} and {@link
   * ShedEnvelopeSpec#isVertical()} to be {@code true}.
   *
   * @return {@code true} if vertical cladding installation applies
   */
  public boolean isVerticalCladding() {
    return supportsCladdingOrientation() && envelopeSpec.isVertical();
  }

  /**
   * Checks whether fascia/bargeboard roof trim should be included in the plan and visuals.
   *
   * <p>Used by roof finish calculations and visual prompt building.
   *
   * <p>Delegates directly to {@link ShedEnvelopeSpec#includeRoofTrim()}.
   *
   * @return {@code true} if roof trim is enabled
   */
  public boolean includeRoofTrim() {
    return envelopeSpec.includeRoofTrim();
  }

  /**
   * Checks whether eaves guttering and downpipes should be included in the plan and visuals.
   *
   * <p>Used by roof finish calculations and visual prompt building.
   *
   * <p>Delegates directly to {@link ShedEnvelopeSpec#includeGuttering()}.
   *
   * @return {@code true} if guttering is enabled
   */
  public boolean includeGuttering() {
    return envelopeSpec.includeGuttering();
  }

  /**
   * Downgrades an oversized door type to the widest compatible door that fits the wall.
   *
   * <p>Called by {@link #parsedDoorType()} when the requested door exceeds the target wall's
   * capacity.
   *
   * <p>For uPVC door requests, iterates {@link #UPVC_FALLBACK_ORDER} (bi-fold 2400, French uPVC,
   * single uPVC) and selects the first option with a lower ordinal that fits {@code wallM};
   * otherwise falls back to {@link ShedDoorType#SINGLE}.
   *
   * @param requested the originally requested door type
   * @param wallM the available door wall length in meters
   * @return the downgraded {@link ShedDoorType} that fits within {@code wallM}
   */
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

  /**
   * Returns a null-safe lowercased representation of {@code doorPlacement}.
   *
   * <p>Used internally by door-wall location predicates to simplify case-insensitive matching.
   *
   * <p>Returns an empty string when {@code doorPlacement} is {@code null}, or {@code
   * doorPlacement.toLowerCase(Locale.ROOT)} otherwise.
   *
   * @return the lowercased door placement string, never {@code null}
   */
  private String normalizedDoorPlacement() {
    return doorPlacement == null ? "" : doorPlacement.toLowerCase(Locale.ROOT);
  }

  /**
   * Resolves whether windows are enabled from manual openings, explicit window count, or legacy
   * boolean flag.
   *
   * <p>Called during {@link #fromProject(ShedProject)} so manual/count inputs take precedence over
   * the legacy {@code include_windows} flag.
   *
   * <p>Returns {@code true} if any manual opening is a window when {@code manualOpenings} is
   * non-empty; otherwise checks {@code explicitWindowCount > 0} when non-null; otherwise falls back
   * to {@link #parseIncludeWindows(String)}.
   *
   * @param values normalized project parameter map
   * @param explicitWindowCount parsed optional window count, or {@code null} if unset
   * @param manualOpenings parsed manual openings list (empty when manual mode is off)
   * @return {@code true} if the shed design includes at least one window
   */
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

  /**
   * Parses an optional integer window count clamped to allowed bounds.
   *
   * <p>Called by {@link #fromProject(ShedProject)} when reading {@link
   * ShedOpeningsConfig#KEY_WINDOW_COUNT}.
   *
   * <p>Returns {@code null} for null, blank, or non-numeric strings; otherwise parses an integer
   * and clamps it to {@code [0, ShedOpeningsConfig.MAX_WINDOWS]}.
   *
   * @param raw the raw parameter string
   * @return the clamped window count, or {@code null} if absent or invalid
   */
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

  /**
   * Parses explicit manual door and window opening entries from project parameters.
   *
   * <p>Called by {@link #fromProject(ShedProject)} when openings mode is {@code "manual"}.
   *
   * <p>Reads {@code opening_d1} followed by {@code opening_w1} through {@code opening_wN} (up to
   * {@link ShedOpeningsConfig#MAX_WINDOWS}), delegating each to {@link
   * ShedOpening#parseParameter(String, String, ShedDoorType, ShedWindowType)} and returning an
   * immutable list of successfully parsed openings.
   *
   * @param values normalized project parameter map
   * @param doorType parsed door type used when interpreting the door entry
   * @param windowType parsed window type used when interpreting window entries
   * @return immutable list of parsed manual {@link ShedOpening} definitions
   */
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

  /**
   * Parses the legacy {@code include_windows} parameter value.
   *
   * <p>Used as a fallback by {@link #resolveIncludeWindows(Map, Integer, List)} when neither manual
   * openings nor an explicit window count is specified.
   *
   * <p>Returns {@link #DEFAULT_INCLUDE_WINDOWS} if null/blank, or {@code true} if the normalized
   * ASCII lowercase text equals {@code "yes"}, {@code "true"}, or {@code "1"}.
   *
   * @param raw the raw parameter string
   * @return {@code true} if windows should be included
   */
  private static boolean parseIncludeWindows(String raw) {
    if (raw == null || raw.isBlank()) {
      return DEFAULT_INCLUDE_WINDOWS;
    }
    String lower = UkPlanningInputs.normalizeAsciiLower(raw);
    return "yes".equals(lower) || "true".equals(lower) || "1".equals(lower);
  }

  /**
   * Parses and clamps a numeric shed dimension in meters.
   *
   * <p>Used by {@link #fromProject(ShedProject)} for {@code width}, {@code length}, and {@code
   * height}.
   *
   * <p>Returns {@code defaultValue} if {@code raw} is null, blank, unparseable, non-finite, or
   * non-positive; otherwise clamps the parsed double to {@code [min, max]}.
   *
   * @param raw the raw dimension text
   * @param defaultValue fallback value in meters when input is missing or invalid
   * @param min minimum allowed dimension in meters
   * @param max maximum allowed dimension in meters
   * @return the validated and clamped dimension in meters
   */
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

  /**
   * Parses stud/joist center-to-center spacing into either 400mm or 600mm standard UK spacing.
   *
   * <p>Used by {@link #fromProject(ShedProject)} to normalize user inputs given in either meters or
   * millimeters.
   *
   * <p>Returns {@link #DEFAULT_STUD_SPACING_MM} if null, blank, invalid, or non-positive. Values
   * &lt;= {@link #METER_THRESHOLD} (1.0) are treated as meters and multiplied by 1000; results
   * &gt;= {@link #SPACING_CUTOFF_MM} (500mm) resolve to {@link #WIDE_STUD_SPACING_MM} (600mm), and
   * smaller values resolve to {@link #DEFAULT_STUD_SPACING_MM} (400mm).
   *
   * @param raw the raw spacing value in millimeters or meters
   * @return normalized stud spacing in millimeters ({@code 400} or {@code 600})
   */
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

  /**
   * Returns the provided text if non-blank, or the supplied default otherwise.
   *
   * <p>Used by {@link #fromProject(ShedProject)} when extracting string parameters.
   *
   * <p>Checks {@code raw == null || raw.isBlank()} and returns {@code defaultValue} when true, or
   * {@code raw} otherwise.
   *
   * @param raw the candidate parameter string
   * @param defaultValue fallback string to use if {@code raw} is null or blank
   * @return {@code raw} when non-blank, otherwise {@code defaultValue}
   */
  private static String textOrDefault(String raw, String defaultValue) {
    return raw == null || raw.isBlank() ? defaultValue : raw;
  }
}
