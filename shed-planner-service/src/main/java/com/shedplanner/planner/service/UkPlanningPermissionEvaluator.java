package com.shedplanner.planner.service;

import com.shedplanner.planner.config.YamlLookupLoader;
import com.shedplanner.planner.dto.PlanningRuleCheckDto;
import com.shedplanner.planner.dto.UkPlanningAssessmentDto;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicReference;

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

  static final AtomicReference<UkPlanningRulesData> RULES =
      new AtomicReference<>(
          YamlLookupLoader.loadClasspath(
              "lookups/uk-planning-rules.yml", UkPlanningRulesData.class));

  private UkPlanningPermissionEvaluator() {}

  /**
   * Evaluates a shed design and site context against UK Class E Permitted Development rules and
   * Building Regulations thresholds.
   *
   * <p>Called during project calculation and planning assessment DTO assembly. Rounds eaves height,
   * overall ridge height ({@code heightMeters + roofRiseM}), and floor area to two decimal places;
   * if the planning check is disabled in {@code inputs}, returns a {@link #STATUS_NOT_CHECKED}
   * response immediately. Otherwise executes all seven individual rule checks using the loaded YAML
   * {@code UkPlanningRulesData} thresholds and derives overall status ({@link #STATUS_REQUIRED},
   * {@link #STATUS_PERMITTED_WITH_CHECKS}, or {@link #STATUS_PERMITTED}) from fail and advisory
   * counts.
   *
   * @param params validated shed parameters providing wall height
   * @param calc calculated structural dimensions including roof rise, floor area, and pitch type
   * @param inputs normalized user-supplied site and planning inputs
   * @return {@code UkPlanningAssessmentDto} summarizing status, metrics, individual rule checks,
   *     and advisory notes
   */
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

    UkPlanningRulesData rules = RULES.get();
    boolean dualPitched = !calc.wallHeightSpec().monoPitch();
    List<PlanningRuleCheckDto> checks = new ArrayList<>();
    checks.add(checkOverallHeight(rules, overallHeightM, dualPitched, inputs.within2mOfBoundary()));
    checks.add(checkEavesHeight(rules, eavesHeightM));
    checks.add(checkPrincipalElevation(inputs.frontOfHouse()));
    checks.add(checkCurtilageCoverage(rules, floorAreaM2, inputs.gardenAreaM2()));
    checks.add(checkDesignatedLand(rules, inputs, floorAreaM2));
    checks.add(checkRaisedPlatform(inputs.raisedPlatform()));
    checks.add(checkBuildingRegulations(rules, floorAreaM2));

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
        rules.advisoryNotes());
  }

  /**
   * Checks overall building height against the applicable Class E Permitted Development height cap.
   *
   * <p>Selects the boundary cap ({@code maxHeightBoundaryM}) when within 2m of a boundary, the
   * dual-pitched cap ({@code maxHeightDualPitchM}) for gable/apex roofs further away, or the
   * single-pitch cap ({@code maxHeightOtherRoofM}) otherwise. Returns {@link #CHECK_PASS} when
   * {@code overallHeightM <= cap}, or {@link #CHECK_FAIL} with tailored mitigation advice.
   *
   * @param rules loaded UK planning rule thresholds
   * @param overallHeightM calculated overall shed height in metres rounded to 2 decimal places
   * @param dualPitched {@code true} for dual-pitched roofs, {@code false} for mono-pitch/flat roofs
   * @param within2mOfBoundary {@code true} if any part of the shed sits within 2m of a boundary
   * @return {@code PlanningRuleCheckDto} for the overall height limit rule
   */
  private static PlanningRuleCheckDto checkOverallHeight(
      UkPlanningRulesData rules,
      double overallHeightM,
      boolean dualPitched,
      boolean within2mOfBoundary) {
    double cap;
    String requirement;
    if (within2mOfBoundary) {
      cap = rules.maxHeightBoundaryM();
      requirement = String.format(Locale.ROOT, "Max %.2fm when within 2m of a boundary.", cap);
    } else if (dualPitched) {
      cap = rules.maxHeightDualPitchM();
      requirement =
          String.format(Locale.ROOT, "Max %.2fm for a dual-pitched roof (>2m from boundary).", cap);
    } else {
      cap = rules.maxHeightOtherRoofM();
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

  /**
   * Checks shed eaves height against the Class E maximum eaves height limit.
   *
   * <p>Compares {@code eavesHeightM} against {@code rules.maxEavesHeightM()}, returning {@link
   * #CHECK_PASS} when within the limit or {@link #CHECK_FAIL} with the excess height in metres.
   *
   * @param rules loaded UK planning rule thresholds
   * @param eavesHeightM shed eaves height in metres rounded to 2 decimal places
   * @return {@code PlanningRuleCheckDto} for the eaves height limit rule
   */
  private static PlanningRuleCheckDto checkEavesHeight(
      UkPlanningRulesData rules, double eavesHeightM) {
    double maxEaves = rules.maxEavesHeightM();
    String requirement = String.format(Locale.ROOT, "Max %.2fm eaves height.", maxEaves);
    if (eavesHeightM <= maxEaves) {
      return new PlanningRuleCheckDto(
          "Eaves Height Limit",
          CHECK_PASS,
          requirement,
          String.format(
              Locale.ROOT,
              "Eaves height is %.2fm, within the %.2fm limit.",
              eavesHeightM,
              maxEaves));
    }
    return new PlanningRuleCheckDto(
        "Eaves Height Limit",
        CHECK_FAIL,
        requirement,
        String.format(
            Locale.ROOT,
            "Eaves height is %.2fm, exceeding the %.2fm limit by %.2fm.",
            eavesHeightM,
            maxEaves,
            eavesHeightM - maxEaves));
  }

  /**
   * Checks whether the outbuilding sits forward of the house's principal elevation.
   *
   * <p>Class E Permitted Development prohibits outbuildings in front of the principal elevation;
   * returns {@link #CHECK_FAIL} if {@code frontOfHouse} is {@code true}, or {@link #CHECK_PASS}
   * otherwise.
   *
   * @param frontOfHouse {@code true} if the shed is sited forward of the house's front elevation
   * @return {@code PlanningRuleCheckDto} for the principal elevation rule
   */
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

  /**
   * Evaluates shed footprint coverage against the Class E 50% curtilage rule.
   *
   * <p>When {@code gardenAreaM2} is omitted ({@code null}), returns {@link #CHECK_ADVISORY}
   * prompting the user to enter their plot area. Otherwise computes {@code floorAreaM2 /
   * gardenAreaM2 * 100.0} and compares against {@code rules.maxCurtilagePercent()}, returning
   * {@link #CHECK_PASS} (noting existing extensions must also fit) or {@link #CHECK_FAIL} if the
   * shed alone exceeds the cap.
   *
   * @param rules loaded UK planning rule thresholds
   * @param floorAreaM2 shed footprint area in square metres
   * @param gardenAreaM2 user-supplied garden/curtilage area in square metres, or {@code null}
   * @return {@code PlanningRuleCheckDto} for the 50% curtilage coverage rule
   */
  private static PlanningRuleCheckDto checkCurtilageCoverage(
      UkPlanningRulesData rules, double floorAreaM2, Double gardenAreaM2) {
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
    if (pct <= rules.maxCurtilagePercent()) {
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

  /**
   * Evaluates additional Class E restrictions for Listed Buildings and designated land (National
   * Parks, Broads, AONBs, Conservation Areas, World Heritage Sites).
   *
   * <p>Returns {@link #CHECK_FAIL} for Listed Building curtilages, {@link #CHECK_FAIL} on
   * designated land when {@code over20mFromHouse} is {@code true} and {@code floorAreaM2 >
   * rules.designatedFarMaxAreaM2()}, {@link #CHECK_ADVISORY} on designated land otherwise (to
   * verify side-elevation restrictions), and {@link #CHECK_PASS} on standard residential plots.
   *
   * @param rules loaded UK planning rule thresholds
   * @param inputs normalized planning inputs carrying land designation and distance flags
   * @param floorAreaM2 shed footprint area in square metres
   * @return {@code PlanningRuleCheckDto} for designated land and listed building constraints
   */
  private static PlanningRuleCheckDto checkDesignatedLand(
      UkPlanningRulesData rules, UkPlanningInputs inputs, double floorAreaM2) {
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
      if (inputs.over20mFromHouse() && floorAreaM2 > rules.designatedFarMaxAreaM2()) {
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

  /**
   * Checks whether the design includes a raised platform, veranda, or balcony exceeding 0.30m.
   *
   * <p>Class E excludes outbuildings with verandas, balconies, or raised platforms over 0.30m;
   * returns {@link #CHECK_FAIL} when {@code raisedPlatform} is {@code true}, or {@link #CHECK_PASS}
   * otherwise.
   *
   * @param raisedPlatform {@code true} if the project includes a raised platform (&gt;0.30m),
   *     balcony, or veranda
   * @return {@code PlanningRuleCheckDto} for the raised platform restriction
   */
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

  /**
   * Assesses whether the shed footprint triggers UK Building Regulations thresholds separately from
   * planning permission.
   *
   * <p>Compares {@code floorAreaM2} against {@code rules.buildingRegsExemptAreaM2()} (returning
   * {@link #CHECK_PASS} below 15 m2 assuming no sleeping use) and {@code
   * rules.buildingRegsBoundaryAreaM2()} (returning {@link #CHECK_ADVISORY} for 15–30 m2 noting the
   * 1m boundary / non-combustible exemption, or {@link #CHECK_ADVISORY} above 30 m2 where approval
   * is normally required).
   *
   * @param rules loaded UK planning rule thresholds
   * @param floorAreaM2 shed floor area in square metres
   * @return {@code PlanningRuleCheckDto} describing the separate Building Regulations position
   */
  private static PlanningRuleCheckDto checkBuildingRegulations(
      UkPlanningRulesData rules, double floorAreaM2) {
    String requirement =
        "Separate from planning permission: <15 m2 exempt (no sleeping); 15–30 m2 exempt only if"
            + " >=1m from boundary or substantially non-combustible; >30 m2 usually requires"
            + " approval.";
    if (floorAreaM2 < rules.buildingRegsExemptAreaM2()) {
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
    if (floorAreaM2 <= rules.buildingRegsBoundaryAreaM2()) {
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

  /**
   * Rounds a double value to two decimal places using {@code RoundingMode.HALF_UP}.
   *
   * <p>Used to normalize height and area measurements prior to rule threshold comparisons and DTO
   * display. Converts {@code value} via {@code BigDecimal.valueOf(value)} and rescales to scale 2.
   *
   * @param value measurement value to round
   * @return value rounded to two decimal places
   */
  private static double round2(double value) {
    return BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP).doubleValue();
  }
}
