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

    /**
     * Returns the human-readable swatch name stored in {@link ShedFinishSpec#finishColour()}.
     *
     * <p>Directly returns the immutable {@code label} field for UI selectors and parameter
     * matching.
     *
     * @return swatch display label
     */
    public String label() {
      return label;
    }

    /**
     * Returns the opaque shed-paint SVG/3D hex colour for this swatch.
     *
     * <p>Directly returns the {@code paintHex} field configured on the swatch.
     *
     * @return hex colour string (e.g. {@code "#2f4f3e"})
     */
    public String paintHex() {
      return paintHex;
    }

    /**
     * Returns the semi-transparent wood-stain SVG/3D hex colour for this swatch.
     *
     * <p>Directly returns the {@code stainHex} field configured on the swatch.
     *
     * @return hex colour string for wood stain finishes
     */
    public String stainHex() {
      return stainHex;
    }

    /**
     * Returns the accent trim hex colour paired with this swatch for 3D fascia and corner boards.
     *
     * <p>Directly returns the {@code trimHex} field configured on the swatch.
     *
     * @return hex colour string for exterior trim
     */
    public String trimHex() {
      return trimHex;
    }

    /**
     * Returns the descriptive colour phrase used in AI visualization prompts.
     *
     * <p>Directly returns the {@code promptColour} field for natural-language finish descriptions.
     *
     * @return descriptive colour phrase
     */
    public String promptColour() {
      return promptColour;
    }

    /**
     * Selects the paint or stain hex colour for this swatch based on finish type.
     *
     * <p>Returns {@code paintHex} when {@code paint} is {@code true}, otherwise {@code stainHex}.
     *
     * @param paint {@code true} for opaque paint, {@code false} for wood stain
     * @return matching hex colour string
     */
    public String hexFor(boolean paint) {
      return paint ? paintHex : stainHex;
    }
  }

  /**
   * Returns all supported exterior finish colour swatches in display order.
   *
   * <p>Wraps {@link FinishSwatch#values()} in an immutable {@link List} via {@link
   * List#of(Object[])}.
   *
   * @return immutable list of available {@link FinishSwatch} entries
   */
  public static List<FinishSwatch> swatches() {
    return List.of(FinishSwatch.values());
  }

  /**
   * Resolves a raw colour string to a matching {@link FinishSwatch}, falling back to {@link
   * FinishSwatch#NATURAL}.
   *
   * <p>Returns {@link FinishSwatch#NATURAL} when {@code raw} is {@code null} or blank; otherwise
   * normalizes {@code raw} and each swatch's {@link FinishSwatch#label()} via {@code
   * UkPlanningInputs.normalizeAsciiLower} to find the first exact case-insensitive match.
   *
   * @param raw raw colour name from parameters
   * @return resolved {@link FinishSwatch}, or {@link FinishSwatch#NATURAL} if unrecognized
   */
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

  /**
   * Indicates whether the shed retains its untreated/clear-preservative timber appearance.
   *
   * <p>Returns {@code true} when {@code finishType} equals {@link #FINISH_CLEAR} or {@code
   * finishColour} equals {@link #COLOUR_NATURAL}.
   *
   * @return {@code true} if no coloured paint or stain override applies
   */
  public boolean isDefaultAppearance() {
    return FINISH_CLEAR.equals(finishType) || COLOUR_NATURAL.equals(finishColour);
  }

  /**
   * Checks whether the exterior finish is opaque shed paint.
   *
   * <p>Compares {@code finishType} against {@link #FINISH_PAINT}.
   *
   * @return {@code true} when {@code finishType} is {@link #FINISH_PAINT}
   */
  public boolean isPaint() {
    return FINISH_PAINT.equals(finishType);
  }

  /**
   * Checks whether the exterior finish is wood stain.
   *
   * <p>Compares {@code finishType} against {@link #FINISH_STAIN}.
   *
   * @return {@code true} when {@code finishType} is {@link #FINISH_STAIN}
   */
  public boolean isStain() {
    return FINISH_STAIN.equals(finishType);
  }

  /**
   * Indicates whether this finish requires purchasing paint or wood-stain tins in the BOM.
   *
   * <p>Returns {@code true} when either {@link #isPaint()} or {@link #isStain()} holds.
   *
   * @return {@code true} if exterior coating tins must be estimated
   */
  public boolean requiresCoatingTins() {
    return isPaint() || isStain();
  }

  /**
   * Returns the material catalog key for the selected coating product, if any.
   *
   * <p>Returns {@code "exterior_shed_paint"} when {@link #isPaint()} is {@code true}, {@code
   * "exterior_wood_stain"} when {@link #isStain()} is {@code true}, and {@code null} for clear
   * preservative.
   *
   * @return coating material key, or {@code null} if no coating tin item applies
   */
  public String coatingMaterialKey() {
    if (isPaint()) {
      return "exterior_shed_paint";
    }
    return isStain() ? "exterior_wood_stain" : null;
  }

  /**
   * Estimates the number of 2.5L coating tins required to apply two coats over the net wall area.
   *
   * <p>Returns {@code 0} when {@link #requiresCoatingTins()} is {@code false}; otherwise clamps
   * {@code netWallAreaM2} to at least {@code 0.0}, divides by {@code M2_PER_TIN_TWO_COATS} m² per
   * tin, takes the ceiling, and ensures a minimum of {@code 1} tin.
   *
   * @param netWallAreaM2 net exterior cladding area in square metres
   * @return required coating tin count (0 when clear preservative is used)
   */
  public int coatingTinCount(double netWallAreaM2) {
    if (!requiresCoatingTins()) {
      return 0;
    }
    return Math.max(1, (int) Math.ceil(Math.max(0.0, netWallAreaM2) / M2_PER_TIN_TWO_COATS));
  }

  /**
   * Resolves the SVG and 3D cladding fill hex colour taking both finish and cladding material into
   * account.
   *
   * <p>Delegates to {@code ElevationSlope.claddingFill} when {@link #isDefaultAppearance()} is
   * {@code true}; otherwise resolves {@code finishColour} via {@link #resolveSwatch(String)} and
   * calls {@link FinishSwatch#hexFor(boolean)} with {@link #isPaint()}.
   *
   * @param cladding cladding material description (may be {@code null})
   * @return resolved SVG/3D hex colour string
   */
  public String resolveCladdingHex(String cladding) {
    if (isDefaultAppearance()) {
      return ElevationSlope.claddingFill(cladding == null ? "" : cladding);
    }
    FinishSwatch swatch = resolveSwatch(finishColour);
    return swatch.hexFor(isPaint());
  }

  /**
   * Resolves the SVG and 3D roof fill hex colour from the roofing material description.
   *
   * <p>Delegates to {@code ElevationSlope.roofFill}, substituting {@code ""} when {@code
   * roofingMaterial} is {@code null}.
   *
   * @param roofingMaterial roofing material name (may be {@code null})
   * @return resolved SVG/3D roof hex colour string
   */
  public String resolveRoofHex(String roofingMaterial) {
    return ElevationSlope.roofFill(roofingMaterial == null ? "" : roofingMaterial);
  }

  /**
   * Resolves the SVG and 3D trim hex colour for fascia and corner trim elements.
   *
   * <p>Returns {@code DEFAULT_TRIM_HEX} when {@link #isDefaultAppearance()} is {@code true};
   * otherwise returns {@link FinishSwatch#trimHex()} for the resolved {@code finishColour}.
   *
   * @return trim hex colour string
   */
  public String resolveTrimHex() {
    if (isDefaultAppearance()) {
      return DEFAULT_TRIM_HEX;
    }
    return resolveSwatch(finishColour).trimHex();
  }

  /**
   * Formats a natural-language exterior finish clause for AI image-generation prompts.
   *
   * <p>Resolves {@code finishColour} via {@link #resolveSwatch(String)} and formats either an
   * exterior shed paint description, an exterior wood stain description, or a fallback natural
   * clear preservative description mentioning {@code cladding}.
   *
   * @param cladding cladding material name included in the clear-preservative fallback phrase
   * @return formatted exterior finish description phrase
   */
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

  /**
   * Normalizes a raw exterior finish type string to one of the canonical finish constants.
   *
   * <p>Returns {@link #FINISH_CLEAR} when {@code raw} is {@code null} or blank; otherwise
   * lower-cases via {@code UkPlanningInputs.normalizeAsciiLower} and matches {@code "paint"} to
   * {@link #FINISH_PAINT}, {@code "stain"} to {@link #FINISH_STAIN}, and anything else to {@link
   * #FINISH_CLEAR}.
   *
   * @param raw raw exterior finish type parameter
   * @return canonical finish type constant
   */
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
