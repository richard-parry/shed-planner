package com.shedplanner.planner.service;

/** Identifies each of the four exterior walls of a shed for framing diagrams and openings. */
public enum WallFace {
  FRONT("Front", "Front Wall Frame"),
  BACK("Back", "Back Wall Frame"),
  LEFT_SIDE("Left Side", "Left Side Wall Frame"),
  RIGHT_SIDE("Right Side", "Right Side Wall Frame");

  private final String shortLabel;
  private final String diagramTitle;

  WallFace(String shortLabel, String diagramTitle) {
    this.shortLabel = shortLabel;
    this.diagramTitle = diagramTitle;
  }

  /**
   * Returns the concise human-readable wall name (e.g., {@code "Front"} or {@code "Left Side"}).
   *
   * <p>Used in window placement summaries, error messages, and inline wall references by returning
   * the enum's preconfigured {@code shortLabel}.
   *
   * @return short display label for this wall face
   */
  public String shortLabel() {
    return shortLabel;
  }

  /**
   * Returns the SVG elevation diagram heading for this wall face (e.g., {@code "Front Wall
   * Frame"}).
   *
   * <p>Used as the title text on rendered wall-framing blueprints by returning the enum's
   * preconfigured {@code diagramTitle}.
   *
   * @return full diagram title for this wall face
   */
  public String diagramTitle() {
    return diagramTitle;
  }
}
