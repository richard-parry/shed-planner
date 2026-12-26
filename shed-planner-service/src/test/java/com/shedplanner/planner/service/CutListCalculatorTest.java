package com.shedplanner.planner.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import com.shedplanner.planner.dto.CutListItemDto;
import com.shedplanner.planner.dto.StockCuttingBarDto;
import com.shedplanner.planner.service.ShedCalculationResult.BirdsmouthSpec;
import com.shedplanner.planner.service.ShedCalculationResult.SheetMaterialPlan;
import com.shedplanner.planner.service.ShedCalculationResult.TimberFramePlan;
import java.util.List;
import org.junit.jupiter.api.Test;

class CutListCalculatorTest {

  @Test
  void splitsRunsToUkStockLengthsCleanly() {
    assertThat(StockRunSplitter.splitRunToStock(0)).isEmpty();
    assertThat(StockRunSplitter.splitRunToStock(3000)).containsExactly(3000);
    assertThat(StockRunSplitter.splitRunToStock(4800)).containsExactly(4800);
    assertThat(StockRunSplitter.splitRunToStock(6000)).containsExactly(3000, 3000);
    assertThat(StockRunSplitter.splitRunToStock(5100)).containsExactly(2400, 2700);
    assertThat(StockRunSplitter.splitRunToStock(10200)).containsExactly(4800, 2400, 3000);
  }

  @Test
  void optimizesTimberWithOffcutHarvestingExtraNogginsAndSpecialLengths() {
    TimberFramePlan empty = TimberStockOptimizer.optimizeTimber("47x100mm", List.of(), 0, 353);
    assertThat(empty.totalPurchasedLinearMeters()).isZero();
    assertThat(empty.formatStockSummary()).isEqualTo("None required");
    assertThat(empty.stockAllocations()).isEmpty();
    assertThat(empty.barPatterns()).isEmpty();

    // Cut 1 picks 3600mm (fits 4 noggins), cut 2 picks 2400mm, 1 remaining noggin needs new 2400mm
    // bar
    TimberFramePlan partial =
        TimberStockOptimizer.optimizeTimber("47x100mm", List.of(2100, 2100), 5, 353);
    assertThat(partial.barPatterns()).hasSize(3);
    assertThat(partial.barPatterns())
        .allSatisfy(
            p -> {
              assertThat(p.barCount()).isPositive();
              assertThat(p.wasteMm()).isGreaterThanOrEqualTo(0);
              assertThat(p.wastePercent()).isBetween(0.0, 100.0);
            });
    assertThat(partial.nogginsFromOffcuts()).isEqualTo(4);
    assertThat(partial.nogginsFromNewStock()).isEqualTo(1);
    assertThat(partial.reusableOffcutM()).isCloseTo(4 * 0.353, within(1e-4));
    assertThat(partial.totalPurchasedExactM()).isCloseTo(8.4, within(1e-4));
    assertThat(partial.totalPurchasedLinearMeters()).isEqualTo(9);
    assertThat(partial.wasteMeters()).isCloseTo(8.4 - (4.2 + 5 * 0.353), within(1e-4));
    assertThat(partial.wastePercent()).isGreaterThan(0.0);
    assertThat(partial.formatStockSummary()).contains("2 x 2.4m", "1 x 3.6m");

    // 2 cuts of 2000mm on 4800mm leaves ~797mm -> 2 noggins of 353mm fit completely from offcut
    TimberFramePlan allOffcut =
        TimberStockOptimizer.optimizeTimber("47x100mm", List.of(2000, 2000), 2, 353);
    assertThat(allOffcut.nogginsFromOffcuts()).isEqualTo(2);
    assertThat(allOffcut.nogginsFromNewStock()).isZero();
    assertThat(allOffcut.totalPurchasedExactM()).isCloseTo(4.8, within(1e-4));

    // Oversized single span > 4800mm rounds up to 600mm multiple (5400mm)
    TimberFramePlan special = TimberStockOptimizer.optimizeTimber("47x225mm", List.of(5200), 0, 0);
    assertThat(special.stockAllocations()).hasSize(1);
    assertThat(special.stockAllocations().get(0).stockLengthMm()).isEqualTo(5400);
    assertThat(special.totalPurchasedLinearMeters()).isEqualTo(6);
  }

  @Test
  void computesBirdsmouthSpecsWithAndWithoutThirdDepthCap() {
    // Pent 10 deg on 150mm rafter over 75mm plate: 75*sin(10)=13mm <= 50mm (uncapped)
    BirdsmouthSpec pent = RoofPlanCalculator.computeBirdsmouth(10.0, 150, 75, 305, true);
    assertThat(pent.distanceFromEndMm()).isEqualTo(305);
    assertThat(pent.seatCutAngleDeg()).isCloseTo(10.0, within(1e-4));
    assertThat(pent.plumbCutAngleDeg()).isCloseTo(80.0, within(1e-4));
    assertThat(pent.seatCutLengthMm()).isEqualTo(75);
    assertThat(pent.perpendicularDepthMm()).isEqualTo(13);
    assertThat(pent.plumbCutDepthMm()).isEqualTo(13);
    assertThat(pent.maxAllowedDepthMm()).isEqualTo(50);
    assertThat(pent.cutsPerRafter()).isEqualTo(2);

    // Gambrel 60 deg on 75mm rafter over 100mm plate: maxDepth=25mm, capped seat=25/sin(60)=29mm
    BirdsmouthSpec gambrel = RoofPlanCalculator.computeBirdsmouth(60.0, 75, 100, 300, false);
    assertThat(gambrel.maxAllowedDepthMm()).isEqualTo(25);
    assertThat(gambrel.perpendicularDepthMm()).isEqualTo(25);
    assertThat(gambrel.seatCutLengthMm()).isEqualTo(29);
    assertThat(gambrel.plumbCutDepthMm()).isEqualTo(50);
    assertThat(gambrel.cutsPerRafter()).isEqualTo(1);
  }

  @Test
  void computesSheetMaterialPlansAndCutListsAcrossConfigurations() {
    ShedParameters pentTall =
        new ShedParameters(
            4.0,
            6.0,
            2.4,
            "Ground Screws",
            "Pent Roof",
            "Log",
            "Liquid Roof",
            400,
            "18mm OSB",
            "Deeper Timber Joists");
    ShedCalculationResult pentCalc = ShedPlanCalculator.calculate(pentTall);
    assertThat(pentCalc.wallHeightSpec().monoPitch()).isTrue();
    assertThat(pentCalc.wallHeightSpec().highWallHeightMm()).isEqualTo(3105);
    assertThat(pentCalc.wallHeightSpec().lowWallHeightMm()).isEqualTo(2400);
    assertThat(pentCalc.wallHeightSpec().lowStudCutMm()).isEqualTo(2259);
    assertThat(pentCalc.wallHeightSpec().highStudCutMm()).isEqualTo(2964);
    assertThat(pentCalc.floorDeckPlan().sheetsRequired()).isEqualTo(9);
    assertThat(pentCalc.floorDeckPlan().purchasedAreaM2()).isCloseTo(26.7912, within(1e-3));
    assertThat(pentCalc.floorDeckPlan().netCoveredAreaM2()).isCloseTo(24.0, within(1e-3));
    assertThat(pentCalc.floorDeckPlan().wasteAreaM2()).isCloseTo(2.7912, within(1e-3));
    assertThat(pentCalc.floorDeckPlan().wastePercent()).isCloseTo(10.418, within(1e-2));
    assertThat(pentCalc.floorDeckPlan().layoutSummary())
        .contains("4 courses across 4.0m width (340mm final rip strip)");
    assertThat(pentCalc.wallSheathingPlan().layoutSummary())
        .contains("horizontal top strip", "665mm");
    assertThat(pentCalc.wallSheathingPlan().wasteAreaM2())
        .isCloseTo(
            pentCalc.wallSheathingPlan().purchasedAreaM2()
                - pentCalc.wallSheathingPlan().netCoveredAreaM2(),
            within(1e-4));
    assertThat(pentCalc.roofSheathingPlan().layoutSummary()).contains("300mm overhangs");
    assertThat(pentCalc.roofSheathingPlan().wasteAreaM2()).isGreaterThan(0.0);

    List<CutListItemDto> pentCutList = CutListCalculator.buildCutList(pentTall, pentCalc);
    assertThat(pentCutList)
        .extracting(CutListItemDto::component)
        .contains(
            "Bearer Beams",
            "Rim Joists",
            "Internal Floor Joists",
            "Floor Noggins",
            "Floor Decking",
            "High Wall Studs (Tall Side)",
            "Low Eaves Wall Studs",
            "Tapered End Wall Studs",
            "End Wall Raked Top Plates",
            "Mono-Pitch Rafters",
            "Eaves / Plate Blocking Noggins",
            "Roof Decking");
    CutListItemDto highWallStuds = findItem(pentCutList, "High Wall Studs (Tall Side)");
    assertThat(highWallStuds.quantity()).isEqualTo(16);
    assertThat(highWallStuds.cutDimensions()).isEqualTo("2964mm");
    CutListItemDto lowWallStuds = findItem(pentCutList, "Low Eaves Wall Studs");
    assertThat(lowWallStuds.quantity()).isEqualTo(16);
    assertThat(lowWallStuds.cutDimensions()).isEqualTo("2259mm");
    CutListItemDto taperedStuds = findItem(pentCutList, "Tapered End Wall Studs");
    assertThat(taperedStuds.quantity()).isEqualTo(22);
    assertThat(taperedStuds.cutDimensions()).isEqualTo("2259–2964mm");
    CutListItemDto jackStuds = findItem(pentCutList, "Door Jack Studs");
    assertThat(jackStuds.quantity()).isEqualTo(2);
    assertThat(jackStuds.cutDimensions()).isEqualTo("1900mm");
    CutListItemDto doorHeader = findItem(pentCutList, "Door Header / Lintel");
    assertThat(doorHeader.cutDimensions()).isEqualTo("944mm");
    CutListItemDto rafterItem = findItem(pentCutList, "Mono-Pitch Rafters");
    assertThat(rafterItem.notes()).contains("2 birdsmouth(s)/rafter", "deg seat", "deg plumb");

    ShedParameters pentShort =
        new ShedParameters(
            2.0,
            3.0,
            1.9,
            "Paving Slabs",
            "Pent Roof",
            "Metal",
            "Felt",
            600,
            "22mm Flooring Boards",
            "Deeper Timber Joists");
    ShedCalculationResult shortCalc = ShedPlanCalculator.calculate(pentShort);
    assertThat(shortCalc.wallHeightSpec().highWallHeightMm()).isLessThanOrEqualTo(2440);
    assertThat(shortCalc.wallSheathingPlan().layoutSummary())
        .contains("raked end walls")
        .doesNotContain("horizontal top strip");
    assertThat(shortCalc.floorDeckPlan().materialLabel()).isEqualTo("22mm P5 T&G Flooring Board");
    assertThat(shortCalc.floorDeckPlan().sheetsRequired()).isEqualTo(5);
    assertThat(shortCalc.floorDeckPlan().purchasedAreaM2()).isCloseTo(7.2, within(1e-3));
    assertThat(shortCalc.floorDeckPlan().wasteAreaM2()).isCloseTo(1.2, within(1e-3));
    assertThat(shortCalc.floorDeckPlan().wastePercent()).isCloseTo(16.667, within(1e-2));
    assertThat(shortCalc.floorDeckPlan().layoutSummary())
        .contains("4 staggered rows along 3.0m length (200mm final rip strip)");

    ShedParameters apex =
        new ShedParameters(
            3.0,
            4.0,
            2.2,
            "Poured Concrete",
            "Apex Roof",
            "Tongue and Groove",
            "EPDM",
            400,
            "18mm OSB",
            "Deeper Timber Joists");
    ShedCalculationResult apexCalc = ShedPlanCalculator.calculate(apex);
    List<CutListItemDto> apexCutList = CutListCalculator.buildCutList(apex, apexCalc);
    assertThat(apexCutList)
        .extracting(CutListItemDto::component)
        .doesNotContain("Bearer Beams", "High Wall Studs (Tall Side)")
        .contains(
            "Wall Studs",
            "Apex Rafters",
            "Ridge Board",
            "Ceiling / Eaves Ties",
            "Truss Gusset Plates");
    assertThat(findItem(apexCutList, "Truss Gusset Plates").cutDimensions())
        .isEqualTo("350x180mm (12–18mm OSB/Ply)");
    SheetMaterialPlan roofPlan = apexCalc.roofSheathingPlan();
    assertThat(roofPlan.purchasedAreaM2()).isGreaterThan(roofPlan.netCoveredAreaM2());

    ShedParameters barn =
        new ShedParameters(
            3.6,
            4.8,
            2.4,
            "Paving Slabs",
            "Barn (Gambrel)",
            "Log",
            "Felt Shingles",
            600,
            "18mm OSB",
            "Deeper Timber Joists");
    ShedCalculationResult barnCalc = ShedPlanCalculator.calculate(barn);
    List<CutListItemDto> barnCutList = CutListCalculator.buildCutList(barn, barnCalc);
    assertThat(barnCutList)
        .extracting(CutListItemDto::component)
        .contains(
            "Lower Gambrel Rafters",
            "Upper Gambrel Rafters",
            "Ridge Board",
            "Collar Ties",
            "Truss Gusset Plates");
    assertThat(findItem(barnCutList, "Truss Gusset Plates").cutDimensions())
        .isEqualTo("350x200mm (12–18mm OSB/Ply)");
    assertThat(findItem(barnCutList, "Truss Gusset Plates").notes()).contains("6 per truss");

    ShedParameters flatLengthWin =
        new ShedParameters(
            2.4,
            3.6,
            2.2,
            "Paving Slabs",
            "Flat Roof",
            "Tongue and Groove",
            "EPDM",
            400,
            "18mm OSB",
            "Deeper Timber Joists",
            "Length",
            "Right Side",
            true,
            "Width",
            "");
    ShedCalculationResult flatCalc = ShedPlanCalculator.calculate(flatLengthWin);
    List<CutListItemDto> flatCutList = CutListCalculator.buildCutList(flatLengthWin, flatCalc);
    assertThat(flatCutList)
        .extracting(CutListItemDto::component)
        .contains(
            "End Wall Plates (Sole + Double Top)",
            "Long Wall Sole Plates",
            "Long Wall Raked Top Plates",
            "High End Wall Studs (Tall Side)",
            "Low End Wall Studs",
            "Tapered Side Wall Studs",
            "Window Headers & Sills",
            "Window Trimmer Studs",
            "Flat Roof Joists");
    assertThat(findItem(flatCutList, "Door Jack Studs").notes()).contains("Right Side");
    assertThat(findItem(flatCutList, "Flat Roof Joists").notes())
        .contains("2.4 deg drainage fall across 3.6m length");

    ShedParameters quickJack =
        new ShedParameters(
            3.0,
            4.5,
            2.3,
            "QuickJack Pro (Soft Surfaces)",
            "Apex Roof",
            "Tongue and Groove",
            "EPDM",
            400,
            "18mm OSB",
            "More Ground Supports");
    List<CutListItemDto> qjCutList =
        CutListCalculator.buildCutList(quickJack, ShedPlanCalculator.calculate(quickJack));
    assertThat(qjCutList)
        .extracting(CutListItemDto::component)
        .contains("QuickJack Pro Screw Piles & Base Plates", "QuickJack Pro Steel Frame Brackets")
        .doesNotContain("Bearer Beams");
    assertThat(findItem(qjCutList, "QuickJack Pro Steel Frame Brackets").cutDimensions())
        .isEqualTo("4 Corner / 6 T / 2 Cross");

    ShedParameters doubleDoor =
        new ShedParameters(
            2.4,
            3.0,
            2.2,
            "Paving Slabs",
            "Apex Roof",
            "Tongue and Groove",
            "Felt",
            400,
            "18mm OSB",
            "Deeper Timber Joists",
            "Width",
            "Front Center",
            true,
            "Width",
            "Front",
            "Double");
    List<CutListItemDto> ddCutList =
        CutListCalculator.buildCutList(doubleDoor, ShedPlanCalculator.calculate(doubleDoor));
    CutListItemDto ddHeader = findItem(ddCutList, "Door Header / Lintel");
    assertThat(ddHeader.quantity()).isEqualTo(2);
    assertThat(ddHeader.cutDimensions()).isEqualTo("1594mm");
    assertThat(findItem(ddCutList, "Door Ledges & Z-Braces").quantity()).isEqualTo(10);
    assertThat(findItem(ddCutList, "Window Timber Frame & Drip Sill").quantity()).isEqualTo(1);

    List<StockCuttingBarDto> stockBars = StockCuttingBarBuilder.build(apexCalc);
    assertThat(stockBars).isNotEmpty();
    assertThat(stockBars)
        .extracting(StockCuttingBarDto::stage)
        .contains("Stage 2: Floor", "Stage 3: Walls", "Stage 4: Roof");
    assertThat(stockBars)
        .allSatisfy(
            bar -> {
              assertThat(bar.stockLengthMm()).isPositive();
              assertThat(bar.barCount()).isPositive();
              assertThat(bar.cuts()).isNotEmpty();
              assertThat(bar.wasteMm()).isGreaterThanOrEqualTo(0);
            });
  }

  private static CutListItemDto findItem(List<CutListItemDto> items, String component) {
    return items.stream()
        .filter(i -> i.component().equals(component))
        .findFirst()
        .orElseThrow(() -> new AssertionError("Missing cut list item: " + component));
  }
}
