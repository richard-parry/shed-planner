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

  private static boolean isOpeningMaterial(String lower) {
    return (lower.contains("window") || lower.contains("door"))
        && !lower.contains("cladding")
        && !lower.contains("timber framing");
  }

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

  private static boolean containsAny(String value, List<String> keywords) {
    for (String keyword : keywords) {
      if (value.contains(keyword)) {
        return true;
      }
    }
    return false;
  }
}
