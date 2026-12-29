package com.shedplanner.planner.service;

import com.shedplanner.planner.domain.ShedProject;
import java.util.List;
import java.util.Locale;

@SuppressWarnings("PMD.TooManyMethods")
public final class ShedVisualPromptBuilder {

  public static final String CATEGORY_EXTERIOR = "EXTERIOR";
  public static final String CATEGORY_INTERIOR = "INTERIOR";

  static final String VIEW_EXTERIOR_FRONT = "exterior_front_angle";
  static final String VIEW_EXTERIOR_REAR = "exterior_rear_side";
  static final String VIEW_INTERIOR_FROM_DOOR = "interior_from_door";
  static final String VIEW_INTERIOR_TOWARD_DOOR = "interior_toward_door";

  private static final String DEFAULT_SETTING =
      "a neat British back garden with green lawn, subtle flower beds, and soft natural daylight";
  private static final java.util.Map<ShedDoorType, String> DOOR_DESCRIPTIONS =
      java.util.Map.of(
          ShedDoorType.DOUBLE,
          "double timber ledged-and-braced shed doors positioned on the ",
          ShedDoorType.STABLE,
          "a split horizontal timber stable (Dutch) shed door with upper and lower opening leaves"
              + " positioned on the ",
          ShedDoorType.UPVC_SINGLE,
          "a white uPVC double-glazed single entrance door positioned on the ",
          ShedDoorType.FRENCH_TIMBER,
          "glazed timber double French garden doors opening outward positioned on the ",
          ShedDoorType.FRENCH_UPVC,
          "white uPVC double-glazed French garden doors positioned on the ",
          ShedDoorType.BIFOLD_2400,
          "3-panel 2.4m white uPVC bi-fold fully opening glass doors positioned on the ",
          ShedDoorType.BIFOLD_3000,
          "4-panel 3.0m wide white uPVC bi-fold fully opening glass doors positioned on the ",
          ShedDoorType.SINGLE,
          "entrance door positioned on the ");
  private static final String QUOTE_OPEN_PAREN = "\" (";

  private static final List<VisualView> GEMINI_VIEWS =
      List.of(
          new VisualView(
              VIEW_EXTERIOR_FRONT, "Front Three-Quarter Exterior", CATEGORY_EXTERIOR, false),
          new VisualView(
              VIEW_EXTERIOR_REAR, "Rear & Opposite Side Exterior", CATEGORY_EXTERIOR, true),
          new VisualView(
              VIEW_INTERIOR_FROM_DOOR, "Interior View (From Entrance)", CATEGORY_INTERIOR, true),
          new VisualView(
              VIEW_INTERIOR_TOWARD_DOOR,
              "Interior View (Looking Toward Door)",
              CATEGORY_INTERIOR,
              true));

  private ShedVisualPromptBuilder() {}

  /**
   * Returns the ordered list of Gemini visual views generated for a shed project.
   *
   * <p>Used by visual generation workflows to iterate across exterior and interior camera angles.
   *
   * <p>Returns the immutable {@link #GEMINI_VIEWS} list containing front exterior, rear exterior,
   * interior-from-door, and interior-toward-door view descriptors.
   *
   * @return immutable list of {@link VisualView} presets
   */
  public static List<VisualView> geminiViews() {
    return GEMINI_VIEWS;
  }

  /**
   * Builds the default primary front three-quarter exterior image prompt for the shed project.
   *
   * <p>Used when a single hero visualization prompt is requested without specifying a view angle.
   *
   * <p>Delegates to {@link #buildViewPrompt(ShedProject, ShedParameters, String, VisualView)} using
   * the first entry in {@link #GEMINI_VIEWS}.
   *
   * @param project the shed project entity supplying name and optional description
   * @param params normalized shed parameters describing geometry, materials, and openings
   * @param settingNote optional custom garden/backdrop description, or null/blank for default
   * @return formatted prompt string ready for image generation
   */
  public static String buildPrompt(ShedProject project, ShedParameters params, String settingNote) {
    return buildViewPrompt(project, params, settingNote, GEMINI_VIEWS.get(0));
  }

  /**
   * Builds an image-generation prompt for a specific {@link VisualView} using its default
   * reference-image flag.
   *
   * <p>Used when generating each view in the multi-angle visualization sequence.
   *
   * <p>Delegates to {@link #buildViewPrompt(ShedProject, ShedParameters, String, VisualView,
   * boolean)} with {@code view.usesReferenceImage()}.
   *
   * @param project the shed project entity supplying name and optional description
   * @param params normalized shed parameters
   * @param settingNote optional custom backdrop setting, or null/blank for the default British
   *     garden
   * @param view target camera view preset
   * @return formatted prompt string for the requested view
   */
  public static String buildViewPrompt(
      ShedProject project, ShedParameters params, String settingNote, VisualView view) {
    return buildViewPrompt(project, params, settingNote, view, view.usesReferenceImage());
  }

  /**
   * Builds a detailed photorealistic architectural prompt for a specific camera view, optionally
   * anchoring consistency to a reference image.
   *
   * <p>Used by image-generation services to produce consistent exterior and interior renders that
   * reflect all configured shed dimensions, roof style, cladding orientation, trim, openings, and
   * finishes.
   *
   * <p>Normalizes setting and description strings, formats dimensions, delegates roof, trim/gutter,
   * door, and window clauses to helper builders, assembles the composition lead, structure summary,
   * optional design summary, setting, and view-specific tail, and appends photorealism and
   * no-text/no-watermark constraints.
   *
   * @param project the shed project entity supplying name and optional description
   * @param params normalized shed parameters
   * @param settingNote optional custom backdrop setting, or null/blank for default
   * @param view target camera view preset
   * @param withReferenceImage whether the image generator is conditioned on an earlier reference
   *     image
   * @return complete prompt string for the requested view
   */
  public static String buildViewPrompt(
      ShedProject project,
      ShedParameters params,
      String settingNote,
      VisualView view,
      boolean withReferenceImage) {
    String setting =
        settingNote == null || settingNote.isBlank() ? DEFAULT_SETTING : settingNote.trim();
    String description = project.getDescription() == null ? "" : project.getDescription().trim();
    String dimensions =
        String.format(
            Locale.ROOT,
            "%.1fm wide by %.1fm deep by %.1fm high",
            params.widthMeters(),
            params.lengthMeters(),
            params.heightMeters());
    String roofDescription = describeRoof(params);
    String windowDescription = buildWindowDescription(params);
    String doorDescription = buildDoorDescription(params);
    String finishClause =
        params.finishSpec().isDefaultAppearance()
            ? ""
            : ", " + params.finishSpec().promptDescription(params.cladding());
    String frontOrientation =
        params.isFrontOnLengthWall()
            ? String.format(
                Locale.ROOT,
                "front entrance elevation along the %.1fm length side, ",
                params.lengthMeters())
            : "";

    StringBuilder prompt = new StringBuilder(720);
    String claddingOrientationPhrase =
        params.supportsCladdingOrientation()
            ? (params.isVerticalCladding() ? "vertically installed " : "horizontally installed ")
            : "";
    String trimAndGutterClause = buildTrimAndGutterClause(params);
    prompt
        .append(buildCompositionLead(view, project.getName(), dimensions, withReferenceImage))
        .append("Structure: ")
        .append(roofDescription)
        .append(", ")
        .append(claddingOrientationPhrase)
        .append(params.cladding())
        .append(" wall cladding")
        .append(finishClause)
        .append(", ")
        .append(params.roofingMaterial())
        .append(" roof covering")
        .append(trimAndGutterClause)
        .append(", resting on a ")
        .append(params.baseMaterial())
        .append(" base, ")
        .append(frontOrientation)
        .append(doorDescription)
        .append(params.doorPlacement())
        .append(", with ")
        .append(windowDescription)
        .append(". ");
    if (!description.isEmpty()) {
      prompt.append("Design summary: ").append(description).append(". ");
    }
    prompt
        .append("Setting: ")
        .append(setting)
        .append(". ")
        .append(buildCompositionTail(view, params, withReferenceImage))
        .append(
            " Realistic timber and material textures, natural lighting, high resolution, no text,"
                + " no labels, no dimension lines, and no watermarks.");
    return prompt.toString();
  }

  /**
   * Formats the roof clause used inside the structural prompt summary.
   *
   * <p>Called by {@link #buildViewPrompt(ShedProject, ShedParameters, String, VisualView,
   * boolean)}.
   *
   * <p>Returns specialized lean-to wording when {@link ShedParameters#isLeanToRoof()} is {@code
   * true}, returns {@code params.roofType()} directly for pitched roofs, or computes the flat roof
   * drainage pitch via {@link RoofPlanCalculator#calculateFlatRoofPitchDegrees(double)} across the
   * configured axis and formats the slope description.
   *
   * @param params normalized shed parameters
   * @return descriptive roof phrase for the visual prompt
   */
  private static String describeRoof(ShedParameters params) {
    if (params.isLeanToRoof()) {
      return params.roofType()
          + ", pitched cleanly away from the tall supporting wall with no roof overhang and no doors"
          + " or windows on the tall supporting wall";
    }
    if (!params.isFlatRoof()) {
      return params.roofType();
    }
    double span = params.isFlatRoofAlongLength() ? params.lengthMeters() : params.widthMeters();
    String axis = params.isFlatRoofAlongLength() ? "length" : "width";
    double pitch = RoofPlanCalculator.calculateFlatRoofPitchDegrees(span);
    return String.format(
        Locale.ROOT,
        "%s with subtle %.1f-degree drainage slope across the %s",
        params.roofType(),
        pitch,
        axis);
  }

  /**
   * Builds the opening sentence establishing camera angle, project name, dimensions, and reference
   * continuity.
   *
   * <p>Called at the start of prompt assembly in {@link #buildViewPrompt(ShedProject,
   * ShedParameters, String, VisualView, boolean)}.
   *
   * <p>Adjusts phrasing with {@code "exact same newly built"} and {@code "shown in the reference
   * image"} when {@code withReferenceImage} is {@code true}, and switches on {@code view.viewKey()}
   * for rear exterior, interior-from-door, interior-toward-door, or default front exterior angles.
   *
   * @param view target camera view preset
   * @param name project display name
   * @param dimensions formatted dimension summary string
   * @param withReferenceImage whether the prompt references an existing generated view
   * @return opening camera-composition sentence ending with whitespace
   */
  private static String buildCompositionLead(
      VisualView view, String name, String dimensions, boolean withReferenceImage) {
    String refClause = withReferenceImage ? "exact same newly built" : "newly built";
    String refSuffix = withReferenceImage ? " shown in the reference image," : "";
    return switch (view.viewKey()) {
      case VIEW_EXTERIOR_REAR ->
          "A photorealistic architectural photograph of the "
              + refClause
              + " garden shed"
              + refSuffix
              + " named \""
              + name
              + QUOTE_OPEN_PAREN
              + dimensions
              + "), captured from the opposite rear three-quarter exterior angle. ";
      case VIEW_INTERIOR_FROM_DOOR ->
          "A photorealistic interior architectural photograph looking into the "
              + refClause
              + " empty timber garden shed"
              + refSuffix
              + " named \""
              + name
              + QUOTE_OPEN_PAREN
              + dimensions
              + "), taken from just inside the open entrance doorway. ";
      case VIEW_INTERIOR_TOWARD_DOOR ->
          "A photorealistic interior architectural photograph inside the "
              + refClause
              + " empty timber garden shed"
              + refSuffix
              + " named \""
              + name
              + QUOTE_OPEN_PAREN
              + dimensions
              + "), taken from the far corner looking back toward the open entrance doorway. ";
      default ->
          "A photorealistic architectural photograph of a newly built garden shed named \""
              + name
              + QUOTE_OPEN_PAREN
              + dimensions
              + "). ";
    };
  }

  /**
   * Builds the optional roof fascia trim and eaves guttering clause.
   *
   * <p>Called by {@link #buildViewPrompt(ShedProject, ShedParameters, String, VisualView,
   * boolean)}.
   *
   * <p>Checks {@link ShedParameters#includeRoofTrim()} and {@link
   * ShedParameters#includeGuttering()} and returns combined trim+gutter text, trim-only text,
   * gutter-only text, or an empty string when neither is enabled.
   *
   * @param params normalized shed parameters
   * @return trim and guttering clause, or an empty string
   */
  private static String buildTrimAndGutterClause(ShedParameters params) {
    if (params.includeRoofTrim() && params.includeGuttering()) {
      return " with finished fascia boards, verge drip trims, and half-round uPVC guttering with"
          + " downpipe";
    }
    if (params.includeRoofTrim()) {
      return " with finished fascia boards, bargeboards, and drip edge trims";
    }
    if (params.includeGuttering()) {
      return " with half-round uPVC eaves guttering and downpipe";
    }
    return "";
  }

  /**
   * Returns the natural-language phrase describing the configured door style.
   *
   * <p>Used in both the structural overview and front-elevation composition tail.
   *
   * <p>Looks up {@link ShedParameters#parsedDoorType()} in {@link #DOOR_DESCRIPTIONS} with a
   * fallback to a generic entrance door phrase.
   *
   * @param params normalized shed parameters
   * @return door description prefix ending with {@code "positioned on the "}
   */
  private static String buildDoorDescription(ShedParameters params) {
    return DOOR_DESCRIPTIONS.getOrDefault(
        params.parsedDoorType(), "entrance door positioned on the ");
  }

  /**
   * Builds the window count, glazing type, and placement phrase for the visual prompt.
   *
   * <p>Called by {@link #buildViewPrompt(ShedProject, ShedParameters, String, VisualView,
   * boolean)}.
   *
   * <p>Queries {@link WallFrameSpec#totalWindowCount(ShedParameters)}; returns a windowless phrase
   * if &lt;= 0, otherwise prepends an explicit count when configured or in manual mode and combines
   * {@link ShedWindowType#promptPhrase()} with {@link
   * WallFrameSpec#describeWindowPlacement(ShedParameters)}.
   *
   * @param params normalized shed parameters
   * @return window description clause
   */
  private static String buildWindowDescription(ShedParameters params) {
    int count = WallFrameSpec.totalWindowCount(params);
    if (count <= 0) {
      return "windowless solid walls with no windows";
    }
    ShedWindowType winType = params.openingsConfig().windowType();
    String countPrefix =
        params.openingsConfig().explicitWindowCount() != null
                || params.openingsConfig().hasActiveManualOpenings()
            ? count + " "
            : "";
    return countPrefix
        + winType.promptPhrase()
        + " on the "
        + WallFrameSpec.describeWindowPlacement(params)
        + " letting natural daylight inside";
  }

  /**
   * Describes exterior finish colour and material continuity for rear-view prompts.
   *
   * <p>Called by {@link #buildCompositionTail(VisualView, ShedParameters, boolean)} for the rear
   * exterior angle.
   *
   * <p>Branches on {@link ShedFinishSpec#isDefaultAppearance()} and {@code withReferenceImage} to
   * either instruct keeping identical appearance from the reference image or specify natural timber
   * vs. the configured finish colour and type.
   *
   * @param params normalized shed parameters
   * @param withReferenceImage whether consistency with a reference image is requested
   * @return exterior colour and material consistency clause
   */
  private static String describeExteriorColourNote(
      ShedParameters params, boolean withReferenceImage) {
    if (params.finishSpec().isDefaultAppearance()) {
      return withReferenceImage
          ? "Keep identical cladding color, timber finish, roof material, slope, base, and garden"
              + " surroundings as the reference image"
          : "Show natural timber cladding color, roof material, slope, base, and garden"
              + " surroundings";
    }
    String lead = withReferenceImage ? "Keep identical " : "Show ";
    String tail = withReferenceImage ? " surroundings as the reference image" : " surroundings";
    return lead
        + params.finishSpec().finishColour()
        + " "
        + UkPlanningInputs.normalizeAsciiLower(params.finishSpec().finishType())
        + " finish, cladding, roof material, slope, base, and garden"
        + tail;
  }

  /**
   * Builds the view-specific closing composition details covering interior finishes or exterior
   * elevation focus.
   *
   * <p>Called near the end of {@link #buildViewPrompt(ShedProject, ShedParameters, String,
   * VisualView, boolean)}.
   *
   * <p>Resolves interior wall lining text from {@link ShedParameters#insulationSpec()} (falling
   * back to exposed studs and 9mm OSB3), then switches on {@code view.viewKey()} to describe rear
   * elevations, interior floor/rafter/light details, or the default front three-quarter
   * composition.
   *
   * @param view target camera view preset
   * @param params normalized shed parameters
   * @param withReferenceImage whether a reference image is supplied
   * @return closing composition sentence for the selected view
   */
  private static String buildCompositionTail(
      VisualView view, ShedParameters params, boolean withReferenceImage) {
    String interiorWalls =
        params.insulationSpec().hasInsulationOrLining()
            ? params.insulationSpec().interiorPromptDescription()
            : "exposed timber wall studs lined with 9mm OSB3 sheathing";
    String exteriorColourNote = describeExteriorColourNote(params, withReferenceImage);
    return switch (view.viewKey()) {
      case VIEW_EXTERIOR_REAR ->
          exteriorColourNote + ", clearly showing the back and opposite side elevations.";
      case VIEW_INTERIOR_FROM_DOOR ->
          "Show the clean "
              + params.floorDecking()
              + " floor deck, "
              + interiorWalls
              + ", underside of"
              + " the "
              + params.roofType()
              + " rafters and roof decking, and natural light entering through "
              + (params.includeWindows() ? "the glazed windows and doorway." : "the open doorway.");
      case VIEW_INTERIOR_TOWARD_DOOR ->
          "Show the "
              + params.floorDecking()
              + " floor space, "
              + interiorWalls
              + ", ceiling slope"
              + " headroom, and the garden setting glimpsed outside through the "
              + params.doorPlacement()
              + (params.includeWindows() ? " doorway and glazed windows." : " doorway.");
      default ->
          "Composition: three-quarter exterior view clearly showing the front elevation, "
              + buildDoorDescription(params)
              + params.doorPlacement()
              + ", and side elevation.";
    };
  }

  public record VisualView(
      String viewKey, String label, String category, boolean usesReferenceImage) {}
}
