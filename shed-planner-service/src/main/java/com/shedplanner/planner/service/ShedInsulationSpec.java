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

  public static ShedInsulationSpec fromValues(
      String rawScope, String rawThickness, String rawLining) {
    return new ShedInsulationSpec(rawScope, parseThicknessMm(rawThickness), rawLining);
  }

  public boolean isInsulated() {
    return !SCOPE_NONE.equals(scope);
  }

  public boolean hasLining() {
    return !LINING_NONE.equals(internalLining);
  }

  public boolean hasInsulationOrLining() {
    return isInsulated() || hasLining();
  }

  public boolean insulatesRoof() {
    return SCOPE_WALLS_ROOF.equals(scope) || SCOPE_ALL.equals(scope);
  }

  public boolean insulatesFloor() {
    return SCOPE_ALL.equals(scope);
  }

  public String pirMaterialKey() {
    return "pir_insulation_" + thicknessMm + "mm";
  }

  public String liningMaterialKey() {
    return switch (internalLining) {
      case LINING_OSB_11 -> "lining_osb_11mm";
      case LINING_PLY_12 -> "lining_plywood_12mm";
      case LINING_TG_OSB_18 -> "lining_tg_osb_18mm";
      default -> null;
    };
  }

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

  public int pirBoardCount(double areaM2) {
    if (hasNoArea(areaM2)) {
      return 0;
    }
    return Math.max(1, (int) Math.ceil(areaM2 * WASTE_FACTOR / PIR_BOARD_AREA_M2));
  }

  public int vclRollCount(double areaM2) {
    if (hasNoArea(areaM2)) {
      return 0;
    }
    return Math.max(1, (int) Math.ceil(areaM2 * WASTE_FACTOR / VCL_ROLL_AREA_M2));
  }

  public int foilTapeRolls(int pirBoards) {
    if (pirBoards <= 0) {
      return 0;
    }
    return Math.max(1, (int) Math.ceil(pirBoards / BOARDS_PER_TAPE_ROLL));
  }

  public int liningSheetCount(double areaM2) {
    if (hasNoArea(areaM2) || !hasLining()) {
      return 0;
    }
    double sheetArea =
        LINING_TG_OSB_18.equals(internalLining) ? TG_OSB_BOARD_AREA_M2 : SHEET_2440_1220_AREA_M2;
    return Math.max(1, (int) Math.ceil(areaM2 * WASTE_FACTOR / sheetArea));
  }

  private static boolean hasNoArea(double areaM2) {
    return areaM2 <= 0.0;
  }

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

  private static int normalizeThickness(int mm) {
    if (mm == 25 || mm == 50 || mm == 75 || mm == 100) {
      return mm;
    }
    return DEFAULT_THICKNESS_MM;
  }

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
