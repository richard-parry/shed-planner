package com.shedplanner.planner.service;

import com.shedplanner.planner.domain.BuildStage;
import com.shedplanner.planner.domain.StageMaterial;
import java.util.Comparator;
import java.util.List;

/** Deterministically maps material line items to practical DIY build categories. */
final class MaterialCategoryClassifier {

  static final String CATEGORY_BASE_FLOOR = "Base & Floor";
  static final String CATEGORY_WALL_FRAMING = "Wall Framing";
  static final String CATEGORY_ROOF_STRUCTURE = "Roof Structure";
  static final String CATEGORY_CLADDING = "Cladding";
  static final String CATEGORY_ROOFING = "Roofing";
  static final String CATEGORY_OPENINGS = "Openings";
  static final String CATEGORY_INSULATION_LINING = "Insulation & Lining";
  static final String CATEGORY_FIXINGS = "Fixings & Hardware";

  private static final List<String> INSULATION_KEYWORDS =
      List.of(
          "pir ",
          "insulation",
          "vapour control",
          "vapour barrier",
          "foil ",
          "internal lining",
          "plywood");

  private static final List<String> FIXINGS_KEYWORDS =
      List.of(
          "wood screw",
          "structural screw",
          "cladding nail",
          "joist hanger",
          "clout nail",
          "sealant",
          "adhesive",
          "fixing",
          "hardware",
          "consumable");

  private static final List<String> ROOFING_KEYWORDS =
      List.of(
          "roofing",
          "roof membrane",
          "roof sheet",
          "roof shingle",
          "roof coating",
          "epdm",
          "bitumen",
          "shingle",
          "polycarbonate",
          "fibre cement",
          "fascia",
          "bargeboard",
          "gutter",
          "downpipe",
          "drip",
          "verge");

  private static final List<String> CLADDING_KEYWORDS =
      List.of("cladding", "shiplap", "loglap", "feather edge", "breathable", "breather");

  private static final List<String> BASE_FLOOR_KEYWORDS =
      List.of(
          "concrete",
          "paving",
          "slab",
          "grid",
          "sub-base",
          "subbase",
          "sharp sand",
          "gravel",
          "ground screw",
          "pier",
          "pillar",
          "quickjack",
          "bearer",
          "damp proof",
          "dpc",
          "flooring");

  private static final List<String> WALL_FRAMING_KEYWORDS = List.of("wall sheathing", "9mm osb");

  private static final List<String> ROOF_STRUCTURE_KEYWORDS =
      List.of("rafter", "truss", "purlin", "ridge");

  private MaterialCategoryClassifier() {}

  /**
   * Classifies a material item into one of the eight canonical DIY shed build categories.
   *
   * <p>Defaults null or blank names to {@link #CATEGORY_BASE_FLOOR}. Otherwise normalizes the name
   * to ASCII lowercase via {@link UkPlanningInputs#normalizeAsciiLower(String)} and evaluates three
   * tiers in priority order: explicit keyword matching ({@link #classifyByKeyword(String)}), stage
   * membership lookup ({@link #classifyByStage(String, List)}), and generic fallback rules ({@link
   * #classifyByFallback(String)}).
   *
   * @param materialName material line item name to categorize
   * @param stages project build stages used as secondary classification context
   * @return matched build category constant (never {@code null})
   */
  static String classify(String materialName, List<BuildStage> stages) {
    if (materialName == null || materialName.isBlank()) {
      return CATEGORY_BASE_FLOOR;
    }
    String lower = UkPlanningInputs.normalizeAsciiLower(materialName);
    String explicit = classifyByKeyword(lower);
    if (explicit != null) {
      return explicit;
    }
    String byStage = classifyByStage(materialName.trim(), stages);
    if (byStage != null) {
      return byStage;
    }
    return classifyByFallback(lower);
  }

  /**
   * Attempts classification by matching normalized material names against domain keyword lists.
   *
   * <p>Checks keyword lists in precedence order: insulation/lining, fixings/hardware, openings (via
   * {@link #isOpeningMaterial(String)}), roofing, cladding, base/floor, and wall framing.
   *
   * @param lower ASCII-lowercased material name
   * @return matching category constant, or {@code null} if no explicit keyword matches
   */
  private static String classifyByKeyword(String lower) {
    if (containsAny(lower, INSULATION_KEYWORDS)) {
      return CATEGORY_INSULATION_LINING;
    }
    if (containsAny(lower, FIXINGS_KEYWORDS)) {
      return CATEGORY_FIXINGS;
    }
    if (isOpeningMaterial(lower)) {
      return CATEGORY_OPENINGS;
    }
    if (containsAny(lower, ROOFING_KEYWORDS)) {
      return CATEGORY_ROOFING;
    }
    if (containsAny(lower, CLADDING_KEYWORDS)) {
      return CATEGORY_CLADDING;
    }
    if (containsAny(lower, BASE_FLOOR_KEYWORDS)) {
      return CATEGORY_BASE_FLOOR;
    }
    if (containsAny(lower, WALL_FRAMING_KEYWORDS)) {
      return CATEGORY_WALL_FRAMING;
    }
    return null;
  }

  /**
   * Determines whether a normalized material name represents a door or window opening component.
   *
   * <p>Requires {@code "window"} or {@code "door"} while excluding items mentioning {@code
   * "cladding"} or {@code "timber framing"} so framing or cladding around openings is not
   * misclassified.
   *
   * @param lower ASCII-lowercased material name
   * @return {@code true} if the name refers to a window/door unit or opening hardware
   */
  private static boolean isOpeningMaterial(String lower) {
    return (lower.contains("window") || lower.contains("door"))
        && !lower.contains("cladding")
        && !lower.contains("timber framing");
  }

  /**
   * Classifies a material by finding the earliest {@link BuildStage} that contains it.
   *
   * <p>Returns {@code null} when {@code stages} is null or empty. Otherwise sorts stages by {@code
   * stageOrder}, filters for the first stage whose materials contain {@code materialName} via
   * {@link #containsStageMaterial(BuildStage, String)}, and maps its order using {@link
   * #mapStageOrder(int)}.
   *
   * @param materialName trimmed material name to locate in build stages
   * @param stages build stages belonging to the shed project
   * @return category mapped from the matching stage order, or {@code null} if not found
   */
  private static String classifyByStage(String materialName, List<BuildStage> stages) {
    if (stages == null || stages.isEmpty()) {
      return null;
    }
    return stages.stream()
        .sorted(Comparator.comparingInt(BuildStage::getStageOrder))
        .filter(stage -> containsStageMaterial(stage, materialName))
        .map(stage -> mapStageOrder(stage.getStageOrder()))
        .findFirst()
        .orElse(null);
  }

  /**
   * Checks whether a {@link BuildStage} contains a material matching {@code materialName}
   * case-insensitively.
   *
   * <p>Normalizes both {@code materialName} and each non-null {@link StageMaterial} name via {@link
   * UkPlanningInputs#normalizeAsciiLower(String)} for exact equality comparison.
   *
   * @param stage build stage whose material list is inspected
   * @param materialName material name to search for
   * @return {@code true} if any material in {@code stage} matches the normalized name
   */
  private static boolean containsStageMaterial(BuildStage stage, String materialName) {
    String targetLower = UkPlanningInputs.normalizeAsciiLower(materialName);
    for (StageMaterial sm : stage.getMaterials()) {
      if (sm != null
          && sm.getName() != null
          && UkPlanningInputs.normalizeAsciiLower(sm.getName()).equals(targetLower)) {
        return true;
      }
    }
    return false;
  }

  /**
   * Maps a numeric {@link BuildStage} order (1–6) to its corresponding material category.
   *
   * <p>Maps stages 1–2 to {@link #CATEGORY_BASE_FLOOR}, 3 to {@link #CATEGORY_WALL_FRAMING}, 4 to
   * {@link #CATEGORY_ROOF_STRUCTURE}, 5 to {@link #CATEGORY_CLADDING}, 6 to {@link
   * #CATEGORY_INSULATION_LINING}, and any other stage order to {@link #CATEGORY_BASE_FLOOR}.
   *
   * @param order 1-based stage order number
   * @return category constant associated with that build stage
   */
  private static String mapStageOrder(int order) {
    return switch (order) {
      case 1, 2 -> CATEGORY_BASE_FLOOR;
      case 3 -> CATEGORY_WALL_FRAMING;
      case 4 -> CATEGORY_ROOF_STRUCTURE;
      case 5 -> CATEGORY_CLADDING;
      case 6 -> CATEGORY_INSULATION_LINING;
      default -> CATEGORY_BASE_FLOOR;
    };
  }

  /**
   * Applies broad heuristic keyword rules when explicit keywords and stage matching both miss.
   *
   * <p>Assigns roof-structure terms to {@link #CATEGORY_ROOF_STRUCTURE}, generic timber/stud/OSB/
   * frame terms to {@link #CATEGORY_WALL_FRAMING}, {@code "kit"}/{@code "pack"}/{@code "box"} items
   * to {@link #CATEGORY_FIXINGS}, and all remaining items to {@link #CATEGORY_BASE_FLOOR}.
   *
   * @param lower ASCII-lowercased material name
   * @return fallback build category constant
   */
  private static String classifyByFallback(String lower) {
    if (containsAny(lower, ROOF_STRUCTURE_KEYWORDS)) {
      return CATEGORY_ROOF_STRUCTURE;
    }
    if (lower.contains("timber")
        || lower.contains("stud")
        || lower.contains("osb")
        || lower.contains("frame")) {
      return CATEGORY_WALL_FRAMING;
    }
    if (lower.contains("kit") || lower.contains("pack") || lower.contains("box")) {
      return CATEGORY_FIXINGS;
    }
    return CATEGORY_BASE_FLOOR;
  }

  /**
   * Tests whether {@code value} contains at least one substring from {@code keywords}.
   *
   * @param value normalized string to search within
   * @param keywords list of substring tokens to test against {@code value}
   * @return {@code true} if any keyword appears in {@code value}, otherwise {@code false}
   */
  private static boolean containsAny(String value, List<String> keywords) {
    for (String keyword : keywords) {
      if (value.contains(keyword)) {
        return true;
      }
    }
    return false;
  }
}
