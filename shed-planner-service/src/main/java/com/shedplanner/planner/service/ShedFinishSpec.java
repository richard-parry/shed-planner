package com.shedplanner.planner.service;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/** Single source of truth for exterior finish, colour swatches, SVG/3D hexes, and prompts. */
public record ShedFinishSpec(String finishType, String finishColour) {

  public static final String FINISH_CLEAR = "Clear Preservative";
  public static final String FINISH_STAIN = "Wood Stain";
  public static final String FINISH_PAINT = "Shed Paint";
  public static final String COLOUR_NATURAL = "Natural";

  public static final String KEY_EXTERIOR_FINISH = "exterior_finish";
  public static final String KEY_FINISH_COLOUR = "finish_colour";

  public static final ShedFinishSpec DEFAULT = new ShedFinishSpec(FINISH_CLEAR, COLOUR_NATURAL);

  private static final double M2_PER_TIN_TWO_COATS = 12.5;
  private static final String DEFAULT_TRIM_HEX = "#8d5b34";

  public ShedFinishSpec {
    finishType = normalizeFinishType(finishType);
    finishColour = resolveSwatch(finishColour).label();
  }

  @SuppressWarnings("PMD.DataClass")
  public enum FinishSwatch {
    NATURAL("Natural", "#d6ab7c", "#c89666", "#8d5b34", "natural preservative-treated timber"),
    FOREST_GREEN("Forest Green", "#2f4f3e", "#3f5a47", "#243b2f", "deep heritage forest green"),
    SAGE("Sage", "#7d947b", "#8a9a80", "#5c6f5a", "soft muted sage green"),
    DUCK_EGG("Duck Egg", "#8fb3b8", "#97aeb0", "#628287", "pale coastal duck egg blue"),
    CREAM("Cream", "#ece3ce", "#dfd1b4", "#c2b398", "warm heritage cream"),
    SLATE_GREY("Slate Grey", "#5e6d7a", "#6d7780", "#3f4a56", "cool architectural slate grey"),
    CHARCOAL("Charcoal", "#363b42", "#494c50", "#23272c", "matte anthracite charcoal"),
    RUSTIC_BROWN("Rustic Brown", "#6e4730", "#7f5236", "#4a2e1e", "warm rustic dark brown");

    private final String label;
    private final String paintHex;
    private final String stainHex;
    private final String trimHex;
    private final String promptColour;

    FinishSwatch(
        String label, String paintHex, String stainHex, String trimHex, String promptColour) {
      this.label = label;
      this.paintHex = paintHex;
      this.stainHex = stainHex;
      this.trimHex = trimHex;
      this.promptColour = promptColour;
    }

    public String label() {
      return label;
    }

    public String paintHex() {
      return paintHex;
    }

    public String stainHex() {
      return stainHex;
    }

    public String trimHex() {
      return trimHex;
    }

    public String promptColour() {
      return promptColour;
    }

    public String hexFor(boolean paint) {
      return paint ? paintHex : stainHex;
    }
  }

  public static List<FinishSwatch> swatches() {
    return List.of(FinishSwatch.values());
  }

  public static FinishSwatch resolveSwatch(String raw) {
    if (raw == null || raw.isBlank()) {
      return FinishSwatch.NATURAL;
    }
    String lower = UkPlanningInputs.normalizeAsciiLower(raw);
    return Arrays.stream(FinishSwatch.values())
        .filter(s -> UkPlanningInputs.normalizeAsciiLower(s.label()).equals(lower))
        .findFirst()
        .orElse(FinishSwatch.NATURAL);
  }

  public boolean isDefaultAppearance() {
    return FINISH_CLEAR.equals(finishType) || COLOUR_NATURAL.equals(finishColour);
  }

  public boolean isPaint() {
    return FINISH_PAINT.equals(finishType);
  }

  public boolean isStain() {
    return FINISH_STAIN.equals(finishType);
  }

  public boolean requiresCoatingTins() {
    return isPaint() || isStain();
  }

  public String coatingMaterialKey() {
    if (isPaint()) {
      return "exterior_shed_paint";
    }
    return isStain() ? "exterior_wood_stain" : null;
  }

  public int coatingTinCount(double netWallAreaM2) {
    if (!requiresCoatingTins()) {
      return 0;
    }
    return Math.max(1, (int) Math.ceil(Math.max(0.0, netWallAreaM2) / M2_PER_TIN_TWO_COATS));
  }

  public String resolveCladdingHex(String cladding) {
    if (isDefaultAppearance()) {
      return ElevationSlope.claddingFill(cladding == null ? "" : cladding);
    }
    FinishSwatch swatch = resolveSwatch(finishColour);
    return swatch.hexFor(isPaint());
  }

  public String resolveRoofHex(String roofingMaterial) {
    return ElevationSlope.roofFill(roofingMaterial == null ? "" : roofingMaterial);
  }

  public String resolveTrimHex() {
    if (isDefaultAppearance()) {
      return DEFAULT_TRIM_HEX;
    }
    return resolveSwatch(finishColour).trimHex();
  }

  public String promptDescription(String cladding) {
    FinishSwatch swatch = resolveSwatch(finishColour);
    if (isPaint()) {
      return String.format(
          Locale.ROOT,
          "finished in %s exterior shed paint (%s)",
          swatch.promptColour(),
          swatch.label());
    }
    if (isStain()) {
      return String.format(
          Locale.ROOT,
          "finished in %s exterior wood stain (%s)",
          swatch.promptColour(),
          swatch.label());
    }
    return "finished in natural clear preservative over " + cladding;
  }

  private static String normalizeFinishType(String raw) {
    if (raw == null || raw.isBlank()) {
      return FINISH_CLEAR;
    }
    String lower = UkPlanningInputs.normalizeAsciiLower(raw);
    if (lower.contains("paint")) {
      return FINISH_PAINT;
    }
    if (lower.contains("stain")) {
      return FINISH_STAIN;
    }
    return FINISH_CLEAR;
  }
}
