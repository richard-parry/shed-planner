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

  public String shortLabel() {
    return shortLabel;
  }

  public String diagramTitle() {
    return diagramTitle;
  }
}
