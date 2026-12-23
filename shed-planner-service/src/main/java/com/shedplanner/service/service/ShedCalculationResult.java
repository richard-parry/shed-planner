package com.shedplanner.service.service;

import com.shedplanner.service.service.UkSpanTables.TimberSection;

/** Calculated engineering outputs for a shed project plan. */
public record ShedCalculationResult(
    double floorAreaM2,
    int supportsPerBearer,
    FloorSupportOption deeperTimberOption,
    FloorSupportOption moreSupportsOption,
    FloorSupportOption selectedFloorOption,
    int activeGroundSupports,
    int activeBearerRows,
    int bearerLinearMeters,
    int floorJoistCount,
    int floorJoistLinearMeters,
    int joistHangerCount,
    int osb18FloorSheets,
    int flooring22Boards,
    TimberSection wallStudSection,
    int wallStudCount,
    int wallTimberLinearMeters,
    double netWallAreaM2,
    int osb9WallSheets,
    int claddingAreaM2,
    int breatherMembraneRolls,
    int claddingNailPacks,
    double roofPitchDegrees,
    double roofRiseM,
    double roofClearSpanM,
    double roofAreaM2,
    TimberSection rafterSection,
    int rafterMemberCount,
    int roofTimberLinearMeters,
    boolean requiresIntermediatePurlin,
    int osb18RoofSheets,
    String roofCoveringKey,
    int roofCoveringQuantity,
    int structuralScrewBoxes) {

  public record FloorSupportOption(
      String label, int bearerRows, int totalSupports, double clearSpanM, TimberSection section) {}
}
