package com.shedplanner.service.service;

import com.shedplanner.service.dto.PlanningRuleCheckDto;
import com.shedplanner.service.dto.UkPlanningAssessmentDto;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Evaluates a shed project against England GPDO 2015 Schedule 2, Part 1, Class E rules. */
final class UkPlanningPermissionEvaluator {

  static final String STATUS_NOT_CHECKED = "NOT_CHECKED";
  static final String STATUS_PERMITTED = "LIKELY_PERMITTED_DEVELOPMENT";
  static final String STATUS_PERMITTED_WITH_CHECKS = "LIKELY_PERMITTED_WITH_CHECKS";
  static final String STATUS_REQUIRED = "PLANNING_PERMISSION_LIKELY_REQUIRED";

  static final String CHECK_PASS = "PASS";
  static final String CHECK_ADVISORY = "ADVISORY";
  static final String CHECK_FAIL = "FAIL";
  private static final String RULE_DESIGNATED_LAND = "Designated Land & Listed Buildings";

  private static final double MAX_HEIGHT_BOUNDARY_M = 2.50;
  private static final double MAX_HEIGHT_DUAL_PITCH_M = 4.00;
  private static final double MAX_HEIGHT_OTHER_ROOF_M = 3.00;
  private static final double MAX_EAVES_HEIGHT_M = 2.50;
  private static final double MAX_CURTILAGE_PERCENT = 50.0;
  private static final double DESIGNATED_FAR_MAX_AREA_M2 = 10.0;
  private static final double BUILDING_REGS_EXEMPT_AREA_M2 = 15.0;
  private static final double BUILDING_REGS_BOUNDARY_AREA_M2 = 30.0;

  private static final List<String> ADVISORY_NOTES =
      List.of(
          "Rules reflect England's GPDO 2015 (Schedule 2, Part 1, Class E). Scotland, Wales, and"
              + " Northern Ireland apply separate Permitted Development limits—confirm locally if"
              + " outside England.",
          "Permitted Development rights apply to dwellinghouses (not flats/maisonettes), only for"
              + " incidental domestic use (no self-contained sleeping), and may be removed by an"
              + " Article 4 Direction or property covenants.",
          "Heights are measured from the highest ground level immediately adjacent to the shed."
              + " For sloping plots, measure carefully before finalizing wall height.");

  private UkPlanningPermissionEvaluator() {}

  static UkPlanningAssessmentDto evaluate(
      ShedParameters params, ShedCalculationResult calc, UkPlanningInputs inputs) {
    double eavesHeightM = round2(params.heightMeters());
    double overallHeightM = round2(params.heightMeters() + calc.roofRiseM());
    double floorAreaM2 = round2(calc.floorAreaM2());

    if (!inputs.enabled()) {
      return new UkPlanningAssessmentDto(
          false,
          STATUS_NOT_CHECKED,
          "UK Planning Permission Check Not Enabled",
          "Enable the UK Permitted Development check when creating a project to evaluate Class E"
              + " rules.",
          overallHeightM,
          eavesHeightM,
          floorAreaM2,
          List.of(),
          List.of());
    }

    boolean dualPitched = !calc.wallHeightSpec().monoPitch();
    List<PlanningRuleCheckDto> checks = new ArrayList<>();
    checks.add(checkOverallHeight(overallHeightM, dualPitched, inputs.within2mOfBoundary()));
    checks.add(checkEavesHeight(eavesHeightM));
    checks.add(checkPrincipalElevation(inputs.frontOfHouse()));
    checks.add(checkCurtilageCoverage(floorAreaM2, inputs.gardenAreaM2()));
    checks.add(checkDesignatedLand(inputs, floorAreaM2));
    checks.add(checkRaisedPlatform(inputs.raisedPlatform()));
    checks.add(checkBuildingRegulations(floorAreaM2));

    long failCount = checks.stream().filter(c -> CHECK_FAIL.equals(c.status())).count();
    long advisoryCount = checks.stream().filter(c -> CHECK_ADVISORY.equals(c.status())).count();

    String status;
    String headline;
    String summary;
    if (failCount > 0) {
      status = STATUS_REQUIRED;
      headline = "Planning Permission Likely Required";
      summary =
          String.format(
              Locale.ROOT,
              "%d Class E check(s) did not meet UK Permitted Development limits. Adjust your design"
                  + " or apply to your local planning authority before building.",
              failCount);
    } else if (advisoryCount > 0) {
      status = STATUS_PERMITTED_WITH_CHECKS;
      headline = "Likely Permitted Development (Verify Advisory Checks)";
      summary =
          String.format(
              Locale.ROOT,
              "No hard Class E failures detected, but %d advisory item(s) should be confirmed for"
                  + " your specific plot before starting work.",
              advisoryCount);
    } else {
      status = STATUS_PERMITTED;
      headline = "Likely Permitted Development (No Planning Permission Needed)";
      summary =
          "This shed design meets all assessed UK Class E Permitted Development limits based on"
              + " the details provided.";
    }

    return new UkPlanningAssessmentDto(
        true,
        status,
        headline,
        summary,
        overallHeightM,
        eavesHeightM,
        floorAreaM2,
        checks,
        ADVISORY_NOTES);
  }

  private static PlanningRuleCheckDto checkOverallHeight(
      double overallHeightM, boolean dualPitched, boolean within2mOfBoundary) {
    double cap;
    String requirement;
    if (within2mOfBoundary) {
      cap = MAX_HEIGHT_BOUNDARY_M;
      requirement = String.format(Locale.ROOT, "Max %.2fm when within 2m of a boundary.", cap);
    } else if (dualPitched) {
      cap = MAX_HEIGHT_DUAL_PITCH_M;
      requirement =
          String.format(Locale.ROOT, "Max %.2fm for a dual-pitched roof (>2m from boundary).", cap);
    } else {
      cap = MAX_HEIGHT_OTHER_ROOF_M;
      requirement =
          String.format(
              Locale.ROOT, "Max %.2fm for a single-pitch/other roof (>2m from boundary).", cap);
    }

    if (overallHeightM <= cap) {
      return new PlanningRuleCheckDto(
          "Overall Height Limit",
          CHECK_PASS,
          requirement,
          String.format(
              Locale.ROOT,
              "Overall height is %.2fm, within the %.2fm limit.",
              overallHeightM,
              cap));
    }

    String mitigation =
        within2mOfBoundary
            ? "Lower the wall height, switch to a lower-rise Pent roof, or site the shed more"
                + " than 2m from every boundary."
            : "Lower the wall height or change the roof style to stay within the cap.";
    return new PlanningRuleCheckDto(
        "Overall Height Limit",
        CHECK_FAIL,
        requirement,
        String.format(
            Locale.ROOT,
            "Overall height is %.2fm, exceeding the %.2fm limit by %.2fm. %s",
            overallHeightM,
            cap,
            overallHeightM - cap,
            mitigation));
  }

  private static PlanningRuleCheckDto checkEavesHeight(double eavesHeightM) {
    String requirement = "Max 2.50m eaves height.";
    if (eavesHeightM <= MAX_EAVES_HEIGHT_M) {
      return new PlanningRuleCheckDto(
          "Eaves Height Limit",
          CHECK_PASS,
          requirement,
          String.format(
              Locale.ROOT, "Eaves height is %.2fm, within the 2.50m limit.", eavesHeightM));
    }
    return new PlanningRuleCheckDto(
        "Eaves Height Limit",
        CHECK_FAIL,
        requirement,
        String.format(
            Locale.ROOT,
            "Eaves height is %.2fm, exceeding the 2.50m limit by %.2fm.",
            eavesHeightM,
            eavesHeightM - MAX_EAVES_HEIGHT_M));
  }

  private static PlanningRuleCheckDto checkPrincipalElevation(boolean frontOfHouse) {
    String requirement =
        "Must not sit forward of the principal elevation (front wall) of the house.";
    if (frontOfHouse) {
      return new PlanningRuleCheckDto(
          "Principal Elevation (Front of House)",
          CHECK_FAIL,
          requirement,
          "Marked as forward of the principal elevation; planning permission is required for"
              + " outbuildings in front of the house.");
    }
    return new PlanningRuleCheckDto(
        "Principal Elevation (Front of House)",
        CHECK_PASS,
        requirement,
        "Positioned behind or to the side of the principal elevation.");
  }

  private static PlanningRuleCheckDto checkCurtilageCoverage(
      double floorAreaM2, Double gardenAreaM2) {
    String requirement =
        "Total outbuildings and extensions must cover no more than 50% of the land around the"
            + " original house.";
    if (gardenAreaM2 == null) {
      return new PlanningRuleCheckDto(
          "Curtilage Coverage (50% Rule)",
          CHECK_ADVISORY,
          requirement,
          String.format(
              Locale.ROOT,
              "Shed footprint is %.2f m2. Enter your garden/curtilage area to verify total"
                  + " coverage including existing extensions and outbuildings stays at or under"
                  + " 50%%.",
              floorAreaM2));
    }

    double pct = floorAreaM2 / gardenAreaM2 * 100.0;
    if (pct <= MAX_CURTILAGE_PERCENT) {
      return new PlanningRuleCheckDto(
          "Curtilage Coverage (50% Rule)",
          CHECK_PASS,
          requirement,
          String.format(
              Locale.ROOT,
              "Shed footprint (%.2f m2) uses %.1f%% of the %.2f m2 plot area. Confirm existing"
                  + " extensions/outbuildings do not push the combined total above 50%%.",
              floorAreaM2,
              pct,
              gardenAreaM2));
    }
    return new PlanningRuleCheckDto(
        "Curtilage Coverage (50% Rule)",
        CHECK_FAIL,
        requirement,
        String.format(
            Locale.ROOT,
            "Shed footprint (%.2f m2) alone uses %.1f%% of the %.2f m2 plot area, exceeding the"
                + " 50%% limit.",
            floorAreaM2,
            pct,
            gardenAreaM2));
  }

  private static PlanningRuleCheckDto checkDesignatedLand(
      UkPlanningInputs inputs, double floorAreaM2) {
    String designation = inputs.landDesignation();
    if (UkPlanningInputs.LAND_LISTED_BUILDING.equals(designation)) {
      return new PlanningRuleCheckDto(
          RULE_DESIGNATED_LAND,
          CHECK_FAIL,
          "Outbuildings within the curtilage of a Listed Building require planning permission.",
          "Marked as Listed Building curtilage; full planning permission (and potentially Listed"
              + " Building Consent) is required.");
    }
    if (UkPlanningInputs.LAND_DESIGNATED.equals(designation)) {
      if (inputs.over20mFromHouse() && floorAreaM2 > DESIGNATED_FAR_MAX_AREA_M2) {
        return new PlanningRuleCheckDto(
            RULE_DESIGNATED_LAND,
            CHECK_FAIL,
            "On designated land (National Parks, Broads, AONBs, World Heritage Sites), buildings"
                + " more than 20m from the house are capped at 10 m2.",
            String.format(
                Locale.ROOT,
                "Footprint is %.2f m2 and sited >20m from the house on designated land, exceeding"
                    + " the 10.00 m2 maximum.",
                floorAreaM2));
      }
      return new PlanningRuleCheckDto(
          RULE_DESIGNATED_LAND,
          CHECK_ADVISORY,
          "On designated land or Conservation Areas, no outbuildings are permitted between a side"
              + " elevation and the boundary, and a 10 m2 cap applies >20m from the house.",
          String.format(
              Locale.ROOT,
              "Confirm the %.2f m2 shed is not positioned at the side of the house and check local"
                  + " Conservation Area/designated land restrictions.",
              floorAreaM2));
    }
    return new PlanningRuleCheckDto(
        RULE_DESIGNATED_LAND,
        CHECK_PASS,
        "Standard residential plot rules apply outside listed/designated land.",
        "Marked as a standard residential property without listed or designated land constraints.");
  }

  private static PlanningRuleCheckDto checkRaisedPlatform(boolean raisedPlatform) {
    String requirement = "No verandas, balconies, or raised platforms exceeding 0.30m in height.";
    if (raisedPlatform) {
      return new PlanningRuleCheckDto(
          "Raised Platform, Veranda, or Balcony",
          CHECK_FAIL,
          requirement,
          "Marked as including a raised platform (>0.30m), balcony, or veranda; planning"
              + " permission is required.");
    }
    return new PlanningRuleCheckDto(
        "Raised Platform, Veranda, or Balcony",
        CHECK_PASS,
        requirement,
        "No raised platform (>0.30m), balcony, or veranda indicated.");
  }

  private static PlanningRuleCheckDto checkBuildingRegulations(double floorAreaM2) {
    String requirement =
        "Separate from planning permission: <15 m2 exempt (no sleeping); 15–30 m2 exempt only if"
            + " >=1m from boundary or substantially non-combustible; >30 m2 usually requires"
            + " approval.";
    if (floorAreaM2 < BUILDING_REGS_EXEMPT_AREA_M2) {
      return new PlanningRuleCheckDto(
          "Building Regulations (Separate Check)",
          CHECK_PASS,
          requirement,
          String.format(
              Locale.ROOT,
              "Internal/footprint area is %.2f m2 (<15 m2), normally exempt from Building"
                  + " Regulations if no sleeping accommodation is included.",
              floorAreaM2));
    }
    if (floorAreaM2 <= BUILDING_REGS_BOUNDARY_AREA_M2) {
      return new PlanningRuleCheckDto(
          "Building Regulations (Separate Check)",
          CHECK_ADVISORY,
          requirement,
          String.format(
              Locale.ROOT,
              "Area is %.2f m2 (15–30 m2). Exempt only if placed >=1m from every boundary or built"
                  + " substantially from non-combustible materials.",
              floorAreaM2));
    }
    return new PlanningRuleCheckDto(
        "Building Regulations (Separate Check)",
        CHECK_ADVISORY,
        requirement,
        String.format(
            Locale.ROOT,
            "Area is %.2f m2 (>30 m2). Building Regulations approval is normally required.",
            floorAreaM2));
  }

  private static double round2(double value) {
    return BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP).doubleValue();
  }
}
