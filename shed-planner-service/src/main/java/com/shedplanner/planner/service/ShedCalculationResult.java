package com.shedplanner.planner.service;

import com.shedplanner.planner.service.UkSpanTables.TimberSection;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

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
    int structuralScrewBoxes,
    double roofLengthM,
    double rafterCutLengthM,
    double secondaryRafterLengthM,
    WallHeightSpec wallHeightSpec,
    BirdsmouthSpec birdsmouthSpec,
    TimberFramePlan bearerTimberPlan,
    TimberFramePlan floorTimberPlan,
    TimberFramePlan wallTimberPlan,
    TimberFramePlan roofTimberPlan,
    SheetMaterialPlan floorDeckPlan,
    SheetMaterialPlan wallSheathingPlan,
    SheetMaterialPlan roofSheathingPlan,
    int windowCount,
    QuickJackSpec quickJackSpec,
    InsulationCalc insulationCalc,
    int finishCoatingTins,
    RoofFinishPlanSupport.RoofFinishCalc roofFinishCalc) {

  public ShedCalculationResult {
    insulationCalc = insulationCalc == null ? InsulationCalc.NONE : insulationCalc;
    roofFinishCalc =
        roofFinishCalc == null ? RoofFinishPlanSupport.RoofFinishCalc.NONE : roofFinishCalc;
  }

  @SuppressWarnings("PMD.ExcessiveParameterList")
  public ShedCalculationResult(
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
      int structuralScrewBoxes,
      double roofLengthM,
      double rafterCutLengthM,
      double secondaryRafterLengthM,
      WallHeightSpec wallHeightSpec,
      BirdsmouthSpec birdsmouthSpec,
      TimberFramePlan bearerTimberPlan,
      TimberFramePlan floorTimberPlan,
      TimberFramePlan wallTimberPlan,
      TimberFramePlan roofTimberPlan,
      SheetMaterialPlan floorDeckPlan,
      SheetMaterialPlan wallSheathingPlan,
      SheetMaterialPlan roofSheathingPlan,
      int windowCount,
      QuickJackSpec quickJackSpec,
      InsulationCalc insulationCalc,
      int finishCoatingTins) {
    this(
        floorAreaM2,
        supportsPerBearer,
        deeperTimberOption,
        moreSupportsOption,
        selectedFloorOption,
        activeGroundSupports,
        activeBearerRows,
        bearerLinearMeters,
        floorJoistCount,
        floorJoistLinearMeters,
        joistHangerCount,
        osb18FloorSheets,
        flooring22Boards,
        wallStudSection,
        wallStudCount,
        wallTimberLinearMeters,
        netWallAreaM2,
        osb9WallSheets,
        claddingAreaM2,
        breatherMembraneRolls,
        claddingNailPacks,
        roofPitchDegrees,
        roofRiseM,
        roofClearSpanM,
        roofAreaM2,
        rafterSection,
        rafterMemberCount,
        roofTimberLinearMeters,
        requiresIntermediatePurlin,
        osb18RoofSheets,
        roofCoveringKey,
        roofCoveringQuantity,
        structuralScrewBoxes,
        roofLengthM,
        rafterCutLengthM,
        secondaryRafterLengthM,
        wallHeightSpec,
        birdsmouthSpec,
        bearerTimberPlan,
        floorTimberPlan,
        wallTimberPlan,
        roofTimberPlan,
        floorDeckPlan,
        wallSheathingPlan,
        roofSheathingPlan,
        windowCount,
        quickJackSpec,
        insulationCalc,
        finishCoatingTins,
        RoofFinishPlanSupport.RoofFinishCalc.NONE);
  }

  @SuppressWarnings("PMD.ExcessiveParameterList")
  public ShedCalculationResult(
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
      int structuralScrewBoxes,
      double roofLengthM,
      double rafterCutLengthM,
      double secondaryRafterLengthM,
      WallHeightSpec wallHeightSpec,
      BirdsmouthSpec birdsmouthSpec,
      TimberFramePlan bearerTimberPlan,
      TimberFramePlan floorTimberPlan,
      TimberFramePlan wallTimberPlan,
      TimberFramePlan roofTimberPlan,
      SheetMaterialPlan floorDeckPlan,
      SheetMaterialPlan wallSheathingPlan,
      SheetMaterialPlan roofSheathingPlan,
      int windowCount,
      QuickJackSpec quickJackSpec) {
    this(
        floorAreaM2,
        supportsPerBearer,
        deeperTimberOption,
        moreSupportsOption,
        selectedFloorOption,
        activeGroundSupports,
        activeBearerRows,
        bearerLinearMeters,
        floorJoistCount,
        floorJoistLinearMeters,
        joistHangerCount,
        osb18FloorSheets,
        flooring22Boards,
        wallStudSection,
        wallStudCount,
        wallTimberLinearMeters,
        netWallAreaM2,
        osb9WallSheets,
        claddingAreaM2,
        breatherMembraneRolls,
        claddingNailPacks,
        roofPitchDegrees,
        roofRiseM,
        roofClearSpanM,
        roofAreaM2,
        rafterSection,
        rafterMemberCount,
        roofTimberLinearMeters,
        requiresIntermediatePurlin,
        osb18RoofSheets,
        roofCoveringKey,
        roofCoveringQuantity,
        structuralScrewBoxes,
        roofLengthM,
        rafterCutLengthM,
        secondaryRafterLengthM,
        wallHeightSpec,
        birdsmouthSpec,
        bearerTimberPlan,
        floorTimberPlan,
        wallTimberPlan,
        roofTimberPlan,
        floorDeckPlan,
        wallSheathingPlan,
        roofSheathingPlan,
        windowCount,
        quickJackSpec,
        InsulationCalc.NONE,
        0);
  }

  public record InsulationCalc(
      double insulatedAreaM2,
      int pirBoards,
      int vclRolls,
      int foilTapeRolls,
      double liningAreaM2,
      int liningSheets) {
    public static final InsulationCalc NONE = new InsulationCalc(0.0, 0, 0, 0, 0.0, 0);
  }

  public record FloorSupportOption(
      String label, int bearerRows, int totalSupports, double clearSpanM, TimberSection section) {}

  public record QuickJackSpec(
      int totalJacks,
      int rows,
      int cols,
      int cornerBrackets,
      int tBrackets,
      int crossBrackets,
      double estimatedTotalLoadKg,
      double loadPerJackKg,
      String basePlateKey,
      String basePlateLabel,
      int basePlateSizeInches,
      int basePlateSizeMm,
      int maxLoadPerJackKg,
      boolean exceedsPlateCapacity) {}

  public record WallHeightSpec(
      boolean monoPitch,
      int lowWallHeightMm,
      int highWallHeightMm,
      int lowStudCutMm,
      int highStudCutMm,
      int taperedStepPerBayMm,
      boolean slopeAlongLength) {

    public WallHeightSpec(
        boolean monoPitch,
        int lowWallHeightMm,
        int highWallHeightMm,
        int lowStudCutMm,
        int highStudCutMm,
        int taperedStepPerBayMm) {
      this(
          monoPitch,
          lowWallHeightMm,
          highWallHeightMm,
          lowStudCutMm,
          highStudCutMm,
          taperedStepPerBayMm,
          false);
    }
  }

  public record BirdsmouthSpec(
      int distanceFromEndMm,
      double seatCutAngleDeg,
      double plumbCutAngleDeg,
      int seatCutLengthMm,
      int plumbCutDepthMm,
      int perpendicularDepthMm,
      int maxAllowedDepthMm,
      int cutsPerRafter) {}

  public record StockLengthAllocation(int stockLengthMm, int count) {}

  public record StockBarPattern(
      int stockLengthMm,
      int barCount,
      List<Integer> primaryCutsMm,
      int nogginCount,
      int nogginLengthMm,
      int wasteMm,
      double wastePercent) {

    public StockBarPattern {
      primaryCutsMm = primaryCutsMm == null ? List.of() : List.copyOf(primaryCutsMm);
    }
  }

  public record TimberFramePlan(
      String timberLabel,
      List<StockLengthAllocation> stockAllocations,
      int totalPurchasedLinearMeters,
      double totalPurchasedExactM,
      double totalCutLengthM,
      int totalNogginsRequired,
      int nogginsFromOffcuts,
      int nogginsFromNewStock,
      int nogginLengthMm,
      double reusableOffcutM,
      double wasteMeters,
      double wastePercent,
      List<StockBarPattern> barPatterns) {

    public TimberFramePlan {
      stockAllocations = stockAllocations == null ? List.of() : List.copyOf(stockAllocations);
      barPatterns = barPatterns == null ? List.of() : List.copyOf(barPatterns);
    }

    /**
     * Formats the allocated stock timber lengths into a human-readable purchase summary for BOM
     * tables and reports.
     *
     * <p>Returns {@code "None required"} when {@code stockAllocations} is empty; otherwise joins
     * each allocation formatted as {@code "<count> x <meters>m"} (converting millimetres to metres
     * to one decimal place) with {@code ", "} and appends the exact total purchased metres in
     * parentheses using {@link Locale#ROOT}.
     *
     * @return formatted stock breakdown string, or {@code "None required"} when no stock is needed
     */
    public String formatStockSummary() {
      if (stockAllocations.isEmpty()) {
        return "None required";
      }
      String breakdown =
          stockAllocations.stream()
              .map(
                  alloc ->
                      String.format(
                          Locale.ROOT, "%d x %.1fm", alloc.count(), alloc.stockLengthMm() / 1000.0))
              .collect(Collectors.joining(", "));
      return String.format(Locale.ROOT, "%s (%.1fm total)", breakdown, totalPurchasedExactM);
    }
  }

  public record SheetMaterialPlan(
      String materialLabel,
      int sheetLengthMm,
      int sheetWidthMm,
      int sheetsRequired,
      double purchasedAreaM2,
      double netCoveredAreaM2,
      double wasteAreaM2,
      double wastePercent,
      String layoutSummary,
      String offcutReuseNote) {}
}
