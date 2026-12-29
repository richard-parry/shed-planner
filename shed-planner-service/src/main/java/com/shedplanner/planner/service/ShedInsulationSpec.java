package com.shedplanner.planner.service;

import java.util.Locale;

/** Specification for shed PIR rigid insulation, vapour control layer, and internal lining. */
public record ShedInsulationSpec(String scope, int thicknessMm, String internalLining) {

  public static final String SCOPE_NONE = "None";
  public static final String SCOPE_WALLS = "Walls";
  public static final String SCOPE_WALLS_ROOF = "Walls & Roof";
  public static final String SCOPE_ALL = "Walls, Roof & Floor";

  public static final int DEFAULT_THICKNESS_MM = 50;

  public static final String LINING_NONE = "None";
  public static final String LINING_OSB_11 = "11mm OSB";
  public static final String LINING_PLY_12 = "12mm Plywood";
  public static final String LINING_TG_OSB_18 = "18mm T&G OSB";

  public static final String KEY_INSULATION_SCOPE = "insulation_scope";
  public static final String KEY_INSULATION_THICKNESS = "insulation_thickness_mm";
  public static final String KEY_INTERNAL_LINING = "internal_lining";

  public static final ShedInsulationSpec NONE =
      new ShedInsulationSpec(SCOPE_NONE, DEFAULT_THICKNESS_MM, LINING_NONE);

  private static final double WASTE_FACTOR = 1.10;
  private static final double PIR_BOARD_AREA_M2 = 2.40 * 1.20;
  private static final double VCL_ROLL_AREA_M2 = 37.5;
  private static final double BOARDS_PER_TAPE_ROLL = 6.0;
  private static final double SHEET_2440_1220_AREA_M2 = 2.44 * 1.22;
  private static final double TG_OSB_BOARD_AREA_M2 = 2.40 * 0.60;

  public ShedInsulationSpec {
    scope = normalizeScope(scope);
    thicknessMm = normalizeThickness(thicknessMm);
    internalLining = normalizeLining(internalLining);
  }

  /**
   * Constructs a normalized {@link ShedInsulationSpec} from raw string parameter values.
   *
   * <p>Parses {@code rawThickness} using {@link #parseThicknessMm(String)} and passes all three
   * values to the canonical record constructor for scope and lining normalization.
   *
   * @param rawScope raw insulation scope string
   * @param rawThickness raw insulation thickness string (for example {@code "50mm"})
   * @param rawLining raw internal lining string
   * @return normalized {@link ShedInsulationSpec} instance
   */
  public static ShedInsulationSpec fromValues(
      String rawScope, String rawThickness, String rawLining) {
    return new ShedInsulationSpec(rawScope, parseThicknessMm(rawThickness), rawLining);
  }

  /**
   * Indicates whether PIR rigid insulation is included in any part of the shed envelope.
   *
   * <p>Returns {@code true} when {@code scope} does not equal {@link #SCOPE_NONE}.
   *
   * @return {@code true} if walls (and optionally roof/floor) are insulated
   */
  public boolean isInsulated() {
    return !SCOPE_NONE.equals(scope);
  }

  /**
   * Indicates whether internal wall/ceiling lining boards are configured.
   *
   * <p>Returns {@code true} when {@code internalLining} does not equal {@link #LINING_NONE}.
   *
   * @return {@code true} if an internal lining material is selected
   */
  public boolean hasLining() {
    return !LINING_NONE.equals(internalLining);
  }

  /**
   * Indicates whether either PIR insulation or internal lining is enabled for the build.
   *
   * <p>Combines {@link #isInsulated()} and {@link #hasLining()} with logical OR.
   *
   * @return {@code true} if insulation or lining quantities/prompts apply
   */
  public boolean hasInsulationOrLining() {
    return isInsulated() || hasLining();
  }

  /**
   * Indicates whether the insulation scope includes the roof structure.
   *
   * <p>Returns {@code true} when {@code scope} is {@link #SCOPE_WALLS_ROOF} or {@link #SCOPE_ALL}.
   *
   * @return {@code true} if roof insulation is included
   */
  public boolean insulatesRoof() {
    return SCOPE_WALLS_ROOF.equals(scope) || SCOPE_ALL.equals(scope);
  }

  /**
   * Indicates whether the insulation scope includes the floor deck/joist bays.
   *
   * <p>Returns {@code true} when {@code scope} equals {@link #SCOPE_ALL}.
   *
   * @return {@code true} if floor insulation is included
   */
  public boolean insulatesFloor() {
    return SCOPE_ALL.equals(scope);
  }

  /**
   * Returns the material catalog key for the selected PIR insulation board thickness.
   *
   * <p>Formats {@code "pir_insulation_" + thicknessMm + "mm"}.
   *
   * @return PIR insulation material key
   */
  public String pirMaterialKey() {
    return "pir_insulation_" + thicknessMm + "mm";
  }

  /**
   * Returns the material catalog key for the configured internal lining board, if any.
   *
   * <p>Maps {@link #LINING_OSB_11}, {@link #LINING_PLY_12}, and {@link #LINING_TG_OSB_18} to their
   * catalog keys, returning {@code null} when {@code internalLining} is {@link #LINING_NONE}.
   *
   * @return lining material key, or {@code null} when no lining is configured
   */
  public String liningMaterialKey() {
    return switch (internalLining) {
      case LINING_OSB_11 -> "lining_osb_11mm";
      case LINING_PLY_12 -> "lining_plywood_12mm";
      case LINING_TG_OSB_18 -> "lining_tg_osb_18mm";
      default -> null;
    };
  }

  /**
   * Computes total surface area in square metres requiring PIR insulation and vapour control layer.
   *
   * <p>Returns {@code 0.0} when {@link #isInsulated()} is {@code false}; otherwise starts with
   * non-negative {@code netWallAreaM2} and adds non-negative {@code roofAreaM2} when {@link
   * #insulatesRoof()} is {@code true} and non-negative {@code floorAreaM2} when {@link
   * #insulatesFloor()} is {@code true}.
   *
   * @param netWallAreaM2 net wall area after openings in square metres
   * @param roofAreaM2 roof surface area in square metres
   * @param floorAreaM2 floor footprint area in square metres
   * @return total insulated surface area in square metres
   */
  public double insulatedAreaM2(double netWallAreaM2, double roofAreaM2, double floorAreaM2) {
    if (!isInsulated()) {
      return 0.0;
    }
    double area = Math.max(0.0, netWallAreaM2);
    if (insulatesRoof()) {
      area += Math.max(0.0, roofAreaM2);
    }
    if (insulatesFloor()) {
      area += Math.max(0.0, floorAreaM2);
    }
    return area;
  }

  /**
   * Computes total surface area in square metres requiring internal lining sheets.
   *
   * <p>Returns {@code 0.0} when {@link #hasLining()} is {@code false}; otherwise sums non-negative
   * {@code netWallAreaM2} and adds non-negative {@code roofAreaM2} when {@link #insulatesRoof()} is
   * {@code true} (floor is excluded from lining sheets).
   *
   * @param netWallAreaM2 net wall area after openings in square metres
   * @param roofAreaM2 roof surface area in square metres
   * @return total lined surface area in square metres
   */
  public double liningAreaM2(double netWallAreaM2, double roofAreaM2) {
    if (!hasLining()) {
      return 0.0;
    }
    double area = Math.max(0.0, netWallAreaM2);
    if (insulatesRoof()) {
      area += Math.max(0.0, roofAreaM2);
    }
    return area;
  }

  /**
   * Calculates the number of 2.4m x 1.2m PIR rigid insulation boards required for an area.
   *
   * <p>Returns {@code 0} when {@code hasNoArea(double)} is {@code true}; otherwise multiplies
   * {@code areaM2} by the {@code WASTE_FACTOR} waste factor, divides by {@code PIR_BOARD_AREA_M2}
   * m², rounds up, and clamps to at least {@code 1}.
   *
   * @param areaM2 insulated surface area in square metres
   * @return required PIR board count
   */
  public int pirBoardCount(double areaM2) {
    if (hasNoArea(areaM2)) {
      return 0;
    }
    return Math.max(1, (int) Math.ceil(areaM2 * WASTE_FACTOR / PIR_BOARD_AREA_M2));
  }

  /**
   * Calculates the number of vapour control layer (VCL) membrane rolls required for an area.
   *
   * <p>Returns {@code 0} when {@code hasNoArea(double)} is {@code true}; otherwise multiplies
   * {@code areaM2} by {@code WASTE_FACTOR}, divides by {@code VCL_ROLL_AREA_M2} m² per roll, rounds
   * up, and clamps to at least {@code 1}.
   *
   * @param areaM2 insulated surface area in square metres
   * @return required VCL roll count
   */
  public int vclRollCount(double areaM2) {
    if (hasNoArea(areaM2)) {
      return 0;
    }
    return Math.max(1, (int) Math.ceil(areaM2 * WASTE_FACTOR / VCL_ROLL_AREA_M2));
  }

  /**
   * Estimates the number of aluminium foil jointing tape rolls required for a PIR board count.
   *
   * <p>Returns {@code 0} when {@code pirBoards <= 0}; otherwise divides {@code pirBoards} by {@code
   * BOARDS_PER_TAPE_ROLL} boards per roll, rounds up, and returns at least {@code 1}.
   *
   * @param pirBoards number of PIR insulation boards to tape
   * @return required foil tape roll count
   */
  public int foilTapeRolls(int pirBoards) {
    if (pirBoards <= 0) {
      return 0;
    }
    return Math.max(1, (int) Math.ceil(pirBoards / BOARDS_PER_TAPE_ROLL));
  }

  /**
   * Calculates the number of internal lining boards/sheets required for a lined surface area.
   *
   * <p>Returns {@code 0} when {@code hasNoArea(double)} or {@code !hasLining()}; otherwise selects
   * {@code TG_OSB_BOARD_AREA_M2} m² for {@link #LINING_TG_OSB_18} or {@code
   * SHEET_2440_1220_AREA_M2} m² for 2440x1220mm sheet products, applies {@code WASTE_FACTOR},
   * rounds up, and clamps to at least {@code 1}.
   *
   * @param areaM2 lined surface area in square metres
   * @return required lining sheet or board count
   */
  public int liningSheetCount(double areaM2) {
    if (hasNoArea(areaM2) || !hasLining()) {
      return 0;
    }
    double sheetArea =
        LINING_TG_OSB_18.equals(internalLining) ? TG_OSB_BOARD_AREA_M2 : SHEET_2440_1220_AREA_M2;
    return Math.max(1, (int) Math.ceil(areaM2 * WASTE_FACTOR / sheetArea));
  }

  /**
   * Checks whether a surface area is zero or negative so material counts should be zero.
   *
   * <p>Evaluates {@code areaM2 <= 0.0}.
   *
   * @param areaM2 surface area in square metres
   * @return {@code true} if {@code areaM2 <= 0.0}
   */
  private static boolean hasNoArea(double areaM2) {
    return areaM2 <= 0.0;
  }

  /**
   * Formats a descriptive interior finish clause for AI image-generation prompts.
   *
   * <p>Handles four combinations: both lining and insulation (mentioning lining material, PIR
   * thickness, and scope), lining only, insulation only (exposed foil-faced PIR between studs), or
   * an empty string when neither is configured.
   *
   * @return interior prompt description, or {@code ""} when unlined and uninsulated
   */
  public String interiorPromptDescription() {
    if (hasLining() && isInsulated()) {
      return String.format(
          Locale.ROOT,
          "smooth %s lined interior walls backed by %dmm PIR insulation (%s)",
          internalLining,
          thicknessMm,
          scope);
    }
    if (hasLining()) {
      return String.format(Locale.ROOT, "smooth %s lined interior walls", internalLining);
    }
    if (isInsulated()) {
      return String.format(
          Locale.ROOT,
          "timber wall studs fitted with foil-faced %dmm PIR rigid insulation boards (%s)",
          thicknessMm,
          scope);
    }
    return "";
  }

  /**
   * Parses a raw thickness string into a supported PIR insulation thickness in millimetres.
   *
   * <p>Strips non-digit characters, parses the remaining digits as an integer, and normalizes via
   * {@link #normalizeThickness(int)}. Falls back to {@value #DEFAULT_THICKNESS_MM} when {@code raw}
   * is {@code null}, blank, contains no digits, or overflows {@link Integer#parseInt(String)}.
   *
   * @param raw raw thickness string (for example {@code "75mm"})
   * @return normalized thickness in millimetres ({@code 25}, {@code 50}, {@code 75}, or {@code
   *     100})
   */
  public static int parseThicknessMm(String raw) {
    if (raw == null || raw.isBlank()) {
      return DEFAULT_THICKNESS_MM;
    }
    String digits = raw.replaceAll("[^0-9]", "");
    if (digits.isEmpty()) {
      return DEFAULT_THICKNESS_MM;
    }
    try {
      return normalizeThickness(Integer.parseInt(digits));
    } catch (NumberFormatException ex) {
      return DEFAULT_THICKNESS_MM;
    }
  }

  /**
   * Normalizes a raw insulation scope string to one of the canonical scope constants.
   *
   * <p>Returns {@link #SCOPE_NONE} when {@code raw} is {@code null} or blank; otherwise normalizes
   * via {@code UkPlanningInputs.normalizeAsciiLower} and checks in order for {@code "floor"}
   * ({@link #SCOPE_ALL}), {@code "roof"} ({@link #SCOPE_WALLS_ROOF}), and {@code "wall"} ({@link
   * #SCOPE_WALLS}), defaulting to {@link #SCOPE_NONE}.
   *
   * @param raw raw insulation scope string
   * @return canonical insulation scope constant
   */
  private static String normalizeScope(String raw) {
    if (raw == null || raw.isBlank()) {
      return SCOPE_NONE;
    }
    String lower = UkPlanningInputs.normalizeAsciiLower(raw);
    if (lower.contains("floor")) {
      return SCOPE_ALL;
    }
    if (lower.contains("roof")) {
      return SCOPE_WALLS_ROOF;
    }
    if (lower.contains("wall")) {
      return SCOPE_WALLS;
    }
    return SCOPE_NONE;
  }

  /**
   * Snaps an integer thickness in millimetres to a supported PIR board size.
   *
   * <p>Accepts {@code 25}, {@code 50}, {@code 75}, or {@code 100}; any other value defaults to
   * {@value #DEFAULT_THICKNESS_MM}.
   *
   * @param mm candidate thickness in millimetres
   * @return validated thickness in millimetres
   */
  private static int normalizeThickness(int mm) {
    if (mm == 25 || mm == 50 || mm == 75 || mm == 100) {
      return mm;
    }
    return DEFAULT_THICKNESS_MM;
  }

  /**
   * Normalizes a raw internal lining string to one of the canonical lining constants.
   *
   * <p>Returns {@link #LINING_NONE} when {@code raw} is {@code null} or blank; otherwise normalizes
   * via {@code UkPlanningInputs.normalizeAsciiLower} and maps {@code "ply"} to {@link
   * #LINING_PLY_12}, {@code "18"} / {@code "t&g"} / {@code "t&amp;g"} to {@link #LINING_TG_OSB_18},
   * {@code "11"} / {@code "osb"} to {@link #LINING_OSB_11}, and unrecognized values to {@link
   * #LINING_NONE}.
   *
   * @param raw raw internal lining string
   * @return canonical internal lining constant
   */
  private static String normalizeLining(String raw) {
    if (raw == null || raw.isBlank()) {
      return LINING_NONE;
    }
    String lower = UkPlanningInputs.normalizeAsciiLower(raw);
    if (lower.contains("ply")) {
      return LINING_PLY_12;
    }
    if (lower.contains("18") || lower.contains("t&g") || lower.contains("t&amp;g")) {
      return LINING_TG_OSB_18;
    }
    if (lower.contains("11") || lower.contains("osb")) {
      return LINING_OSB_11;
    }
    return LINING_NONE;
  }
}
