package com.shedplanner.planner.service;

import com.shedplanner.planner.domain.ShedProject;
import java.util.List;
import java.util.Locale;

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

  public static List<VisualView> geminiViews() {
    return GEMINI_VIEWS;
  }

  public static String buildPrompt(ShedProject project, ShedParameters params, String settingNote) {
    return buildViewPrompt(project, params, settingNote, GEMINI_VIEWS.get(0));
  }

  public static String buildViewPrompt(
      ShedProject project, ShedParameters params, String settingNote, VisualView view) {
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
        .append(buildCompositionLead(view, project.getName(), dimensions))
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
        .append(buildCompositionTail(view, params))
        .append(
            " Realistic timber and material textures, natural lighting, high resolution, no text,"
                + " no labels, no dimension lines, and no watermarks.");
    return prompt.toString();
  }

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

  private static String buildCompositionLead(VisualView view, String name, String dimensions) {
    return switch (view.viewKey()) {
      case VIEW_EXTERIOR_REAR ->
          "A photorealistic architectural photograph of the exact same newly built garden shed"
              + " shown in the reference image, named \""
              + name
              + QUOTE_OPEN_PAREN
              + dimensions
              + "), captured from the opposite rear three-quarter exterior angle. ";
      case VIEW_INTERIOR_FROM_DOOR ->
          "A photorealistic interior architectural photograph looking into the exact same newly"
              + " built empty timber garden shed shown in the reference image, named \""
              + name
              + QUOTE_OPEN_PAREN
              + dimensions
              + "), taken from just inside the open entrance doorway. ";
      case VIEW_INTERIOR_TOWARD_DOOR ->
          "A photorealistic interior architectural photograph inside the exact same newly built"
              + " empty timber garden shed shown in the reference image, named \""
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

  private static String buildDoorDescription(ShedParameters params) {
    return DOOR_DESCRIPTIONS.getOrDefault(
        params.parsedDoorType(), "entrance door positioned on the ");
  }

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

  private static String buildCompositionTail(VisualView view, ShedParameters params) {
    String interiorWalls =
        params.insulationSpec().hasInsulationOrLining()
            ? params.insulationSpec().interiorPromptDescription()
            : "exposed timber wall studs lined with 9mm OSB3 sheathing";
    String exteriorColourNote =
        params.finishSpec().isDefaultAppearance()
            ? "Keep identical cladding color, timber finish, roof material, slope, base, and garden"
            : "Keep identical "
                + params.finishSpec().finishColour()
                + " "
                + UkPlanningInputs.normalizeAsciiLower(params.finishSpec().finishType())
                + " finish, cladding, roof material, slope, base, and garden";
    return switch (view.viewKey()) {
      case VIEW_EXTERIOR_REAR ->
          exteriorColourNote
              + " surroundings as the reference image, clearly showing the back and opposite side"
              + " elevations.";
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
