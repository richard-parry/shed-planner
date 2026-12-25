package com.shedplanner.planner.service;

import java.util.List;

/** Immutable representation of {@code lookups/uk-planning-rules.yml}. */
record UkPlanningRulesData(
    double maxHeightBoundaryM,
    double maxHeightDualPitchM,
    double maxHeightOtherRoofM,
    double maxEavesHeightM,
    double maxCurtilagePercent,
    double designatedFarMaxAreaM2,
    double buildingRegsExemptAreaM2,
    double buildingRegsBoundaryAreaM2,
    List<String> advisoryNotes) {

  UkPlanningRulesData {
    advisoryNotes = advisoryNotes == null ? List.of() : List.copyOf(advisoryNotes);
  }
}
