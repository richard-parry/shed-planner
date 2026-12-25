package com.shedplanner.planner.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.shedplanner.planner.dto.ChecklistItemDto;
import com.shedplanner.planner.dto.DiyChecklistDto;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

class DiyChecklistBuilderTest {

  private static DiyChecklistDto buildFor(
      double width,
      double length,
      String base,
      String roof,
      String cladding,
      String roofing,
      int spacingMm) {
    return buildFor(width, length, base, roof, cladding, roofing, spacingMm, Set.of());
  }

  private static DiyChecklistDto buildFor(
      double width,
      double length,
      String base,
      String roof,
      String cladding,
      String roofing,
      int spacingMm,
      Set<String> completedKeys) {
    ShedParameters params =
        new ShedParameters(
            width,
            length,
            2.2,
            base,
            roof,
            cladding,
            roofing,
            spacingMm,
            "18mm OSB",
            "Deeper Timber Joists");
    return DiyChecklistBuilder.build(params, ShedPlanCalculator.calculate(params), completedKeys);
  }

  @Test
  void tailorsChecklistForConcreteApexEpdmAndMetalCladding() {
    DiyChecklistDto dto = buildFor(2.4, 3.0, "Poured Concrete", "Apex Roof", "Metal", "EPDM", 400);

    assertThat(dto.toolsAndPpe())
        .extracting(ChecklistItemDto::title)
        .anyMatch(t -> t.contains("Safety glasses"))
        .anyMatch(t -> t.contains("shuttering"))
        .anyMatch(t -> t.contains("Adhesive rollers"))
        .anyMatch(t -> t.contains("nibbler"));
    assertThat(dto.baseGotchas())
        .extracting(ChecklistItemDto::title)
        .anyMatch(t -> t.contains("Diagonal"))
        .anyMatch(t -> t.contains("exact footprint"))
        .anyMatch(t -> t.contains("48–72 hours"));
    assertThat(dto.roofGotchas())
        .extracting(ChecklistItemDto::title)
        .anyMatch(t -> t.contains("Birdsmouth"))
        .anyMatch(t -> t.contains("ceiling/eaves ties"))
        .anyMatch(t -> t.contains("EPDM"));
    assertThat(dto.costTips())
        .extracting(ChecklistItemDto::title)
        .anyMatch(t -> t.contains("600mm centres"))
        .noneMatch(t -> t.contains("tool hire"))
        .noneMatch(t -> t.contains("Feather-edge"));
  }

  @Test
  void tailorsChecklistForPavingSlabsPentFeltAndTongueAndGroove() {
    DiyChecklistDto dto =
        buildFor(2.4, 3.0, "Paving Slabs", "Pent Roof", "Tongue and Groove", "Felt", 400);

    assertThat(dto.toolsAndPpe())
        .extracting(ChecklistItemDto::title)
        .anyMatch(t -> t.contains("rubber mallet"))
        .anyMatch(t -> t.contains("clout hammer"))
        .anyMatch(t -> t.contains("Nail gun"));
    assertThat(dto.baseGotchas())
        .extracting(ChecklistItemDto::title)
        .anyMatch(t -> t.contains("dot-and-dab"));
    assertThat(dto.roofGotchas())
        .extracting(ChecklistItemDto::title)
        .anyMatch(t -> t.contains("minimum fall"))
        .anyMatch(t -> t.contains("Felt overlaps"));
    assertThat(dto.costTips())
        .extracting(ChecklistItemDto::title)
        .anyMatch(t -> t.contains("EPDM lifecycle"))
        .anyMatch(t -> t.contains("Feather-edge"));
  }

  @Test
  void tailorsChecklistForGridsGravelGroundScrewsAndElevatedTimber() {
    DiyChecklistDto grids =
        buildFor(2.4, 3.0, "Plastic Grids", "Lean-To", "Feather Board", "Felt Shingles", 600);
    assertThat(grids.toolsAndPpe())
        .extracting(ChecklistItemDto::title)
        .anyMatch(t -> t.contains("landscape rake"));
    assertThat(grids.baseGotchas())
        .extracting(ChecklistItemDto::title)
        .anyMatch(t -> t.contains("geotextile"));
    assertThat(grids.roofGotchas())
        .extracting(ChecklistItemDto::title)
        .anyMatch(t -> t.contains("wall flashing"))
        .anyMatch(t -> t.contains("Low-pitch felt shingle warning"));
    assertThat(grids.costTips())
        .extracting(ChecklistItemDto::title)
        .noneMatch(t -> t.contains("600mm centres"));

    DiyChecklistDto gravel =
        buildFor(2.4, 3.0, "Gravel Base", "Apex Roof", "Log", "Felt Shingles", 600);
    assertThat(gravel.baseGotchas())
        .extracting(ChecklistItemDto::title)
        .anyMatch(t -> t.contains("sleepers or kerbs"));
    assertThat(gravel.roofGotchas())
        .extracting(ChecklistItemDto::title)
        .anyMatch(t -> t.contains("Shingle pitch"));
    assertThat(gravel.costTips())
        .extracting(ChecklistItemDto::title)
        .anyMatch(t -> t.contains("Feather-edge"));

    DiyChecklistDto screws =
        buildFor(3.0, 4.0, "Ground Screws", "Barn (Gambrel)", "Feather Board", "Metal", 600);
    assertThat(screws.toolsAndPpe())
        .extracting(ChecklistItemDto::title)
        .anyMatch(t -> t.contains("Ground screw driver"))
        .anyMatch(t -> t.contains("Tin snips"));
    assertThat(screws.baseGotchas())
        .extracting(ChecklistItemDto::title)
        .anyMatch(t -> t.contains("underground services"))
        .anyMatch(t -> t.contains("bearer rows"));
    assertThat(screws.roofGotchas())
        .extracting(ChecklistItemDto::title)
        .anyMatch(t -> t.contains("gambrel knuckle"))
        .anyMatch(t -> t.contains("Condensation fleece"));
    assertThat(screws.costTips())
        .extracting(ChecklistItemDto::title)
        .anyMatch(t -> t.contains("joist depth vs ground support"))
        .anyMatch(t -> t.contains("tool hire"));

    DiyChecklistDto elevated =
        buildFor(
            9.0, 4.0, "Elevated Timber Frame", "Apex Roof", "Feather Board", "Liquid Roof", 600);
    assertThat(elevated.toolsAndPpe())
        .extracting(ChecklistItemDto::title)
        .anyMatch(t -> t.contains("Post-hole digger"))
        .anyMatch(t -> t.contains("scrim scissors"));
    assertThat(elevated.baseGotchas())
        .extracting(ChecklistItemDto::title)
        .anyMatch(t -> t.contains("firm subsoil"));
    assertThat(elevated.roofGotchas())
        .extracting(ChecklistItemDto::title)
        .anyMatch(t -> t.contains("Intermediate purlin"))
        .anyMatch(t -> t.contains("scrim-tape"));
  }

  @Test
  void assignsUniqueSnakeCaseKeysAndMarksCompletedItems() {
    DiyChecklistDto dto =
        buildFor(
            2.4,
            3.0,
            "Paving Slabs",
            "Apex Roof",
            "Tongue and Groove",
            "Felt",
            400,
            Set.of("ppe_eyes_ears", "base_diagonals"));

    List<ChecklistItemDto> allItems =
        Stream.of(dto.toolsAndPpe(), dto.baseGotchas(), dto.roofGotchas(), dto.costTips())
            .flatMap(List::stream)
            .toList();

    assertThat(allItems)
        .extracting(ChecklistItemDto::itemKey)
        .doesNotHaveDuplicates()
        .allMatch(key -> key != null && key.matches("^[a-z0-9_]+$"));

    assertThat(allItems)
        .filteredOn(ChecklistItemDto::completed)
        .extracting(ChecklistItemDto::itemKey)
        .containsExactlyInAnyOrder("ppe_eyes_ears", "base_diagonals");

    ShedParameters params =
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
            "Deeper Timber Joists");
    DiyChecklistDto nullSetDto =
        DiyChecklistBuilder.build(params, ShedPlanCalculator.calculate(params), null);
    assertThat(nullSetDto.toolsAndPpe()).noneMatch(ChecklistItemDto::completed);

    ShedParameters flatShinglesWin =
        new ShedParameters(
            2.4,
            3.0,
            2.2,
            "Paving Slabs",
            "Flat Roof",
            "Tongue and Groove",
            "Felt Shingles",
            400,
            "18mm OSB",
            "Deeper Timber Joists",
            "Width",
            "Front Center",
            true,
            "Width",
            "");
    DiyChecklistDto flatDto =
        DiyChecklistBuilder.build(
            flatShinglesWin, ShedPlanCalculator.calculate(flatShinglesWin), Set.of());
    assertThat(flatDto.toolsAndPpe())
        .extracting(ChecklistItemDto::itemKey)
        .contains("tools_window_sealing");
    assertThat(flatDto.roofGotchas())
        .extracting(ChecklistItemDto::itemKey)
        .contains("roof_flat_fall", "roof_shingles_low_pitch");

    DiyChecklistDto qjDto =
        buildFor(
            3.0,
            4.5,
            "QuickJack Pro (Soft Surfaces)",
            "Apex Roof",
            "Tongue and Groove",
            "EPDM",
            400);
    assertThat(qjDto.toolsAndPpe())
        .extracting(ChecklistItemDto::itemKey)
        .contains("tools_base_quickjack");
    assertThat(qjDto.baseGotchas())
        .extracting(ChecklistItemDto::itemKey)
        .contains("base_quickjack_utilities", "base_quickjack_plates", "base_quickjack_frame");
  }
}
