package com.shedplanner.planner.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.shedplanner.planner.config.LookupProperties;
import com.shedplanner.planner.config.YamlLookupLoader;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.DefaultResourceLoader;

class LookupStartupLoaderTest {

  private static final DefaultResourceLoader LOADER = new DefaultResourceLoader();

  @AfterEach
  void restoreDefaults() {
    new LookupStartupLoader(LOADER, new LookupProperties(null, null, null, null));
  }

  @Test
  void loadsDefaultClasspathLookupsAndAppliesPropertiesDefaults() {
    LookupProperties props = new LookupProperties(" ", "", null, "  ");
    assertThat(props.resolveUkSpanTables()).isEqualTo(LookupProperties.DEFAULT_UK_SPAN_TABLES);
    assertThat(props.resolveQuickjackConfig()).isEqualTo(LookupProperties.DEFAULT_QUICKJACK_CONFIG);
    assertThat(props.resolveCatalogDefaults()).isEqualTo(LookupProperties.DEFAULT_CATALOG_DEFAULTS);
    assertThat(props.resolveUkPlanningRules())
        .isEqualTo(LookupProperties.DEFAULT_UK_PLANNING_RULES);

    new LookupStartupLoader(LOADER, props);

    assertThat(UkSpanTables.current().floorJoists()).hasSize(6);
    assertThat(UkSpanTables.current().flatRoofJoists()).hasSize(6);
    assertThat(UkSpanTables.current().pitchedRafters()).hasSize(6);
    assertThat(UkSpanTables.current().stockLengthsMm())
        .containsExactly(2400, 3000, 3600, 4200, 4800);
    assertThat(QuickJackPlanCalculator.DATA.get().basePlates()).hasSize(4);
    assertThat(CatalogDataSeeder.defaults().suppliers()).hasSize(11);
    assertThat(CatalogDataSeeder.defaults().materials()).hasSize(76);
    assertThat(UkPlanningPermissionEvaluator.RULES.get().advisoryNotes()).hasSize(3);
  }

  @Test
  void loadsExternalFileOverridesOnStartup(@TempDir Path tempDir) throws IOException {
    Path spanFile = tempDir.resolve("custom-span.yml");
    Files.writeString(
        spanFile,
        """
        wallStuds:
          stud2x2: { materialKey: timber_c24_47x47, thicknessMm: 47, depthMm: 47, imperialLabel: 2x2, maxSpan400m: 0.0, maxSpan600m: 0.0 }
          stud2x3: { materialKey: timber_c24_47x75, thicknessMm: 47, depthMm: 75, imperialLabel: 2x3, maxSpan400m: 0.0, maxSpan600m: 0.0 }
          stud2x4: { materialKey: timber_c24_47x100, thicknessMm: 47, depthMm: 100, imperialLabel: 2x4, maxSpan400m: 0.0, maxSpan600m: 0.0 }
        floorJoists:
          - { materialKey: timber_c24_47x100, thicknessMm: 47, depthMm: 100, imperialLabel: 2x4, maxSpan400m: 3.5, maxSpan600m: 3.0 }
        flatRoofJoists:
          - { materialKey: timber_c24_47x100, thicknessMm: 47, depthMm: 100, imperialLabel: 2x4, maxSpan400m: 3.5, maxSpan600m: 3.0 }
        pitchedRafters:
          - { materialKey: timber_c24_47x75, thicknessMm: 47, depthMm: 75, imperialLabel: 2x3, maxSpan400m: 3.5, maxSpan600m: 3.0 }
        studLimits:
          smallStandard: { maxSide: 2.5, maxArea: 5.0, maxHeight: 2.2 }
          mediumStandard: { maxSide: 4.0, maxArea: 12.0, maxHeight: 2.5 }
          mediumWide: { maxSide: 3.0, maxArea: 8.0, maxHeight: 2.3 }
        stockLengthsM: [2.4, 3.6]
        """);
    Path quickJackFile = tempDir.resolve("custom-quickjack.yml");
    Files.writeString(
        quickJackFile,
        """
        loads:
          floorDead18mmKgM2: 30.0
          floorDead22mmKgM2: 35.0
          wallDeadLogKgM2: 40.0
          wallDeadMetalKgM2: 20.0
          wallDeadTimberKgM2: 28.0
          roofDeadShingleKgM2: 40.0
          roofDeadDefaultKgM2: 30.0
          liveFloorLoadKgM2: 70.0
          roofSnowLoadKgM2: 35.0
        basePlates:
          - { key: quickjack_plate_12in, label: 'Custom 12in Plate', inches: 12, mm: 300, maxKg: 999 }
        """);
    Path catalogFile = tempDir.resolve("custom-catalog.yml");
    Files.writeString(
        catalogFile,
        """
        suppliers:
          - { name: Custom Supplier, category: BUILDING_MATERIAL, website: https://example.com, notes: Test }
        materials:
          - { materialKey: custom_item, displayName: Custom Item, category: BUILDING_MATERIAL, unit: units, unitCost: "12.34", supplierName: Custom Supplier }
        """);
    Path planningFile = tempDir.resolve("custom-planning.yml");
    Files.writeString(
        planningFile,
        """
        maxHeightBoundaryM: 2.60
        maxHeightDualPitchM: 4.20
        maxHeightOtherRoofM: 3.10
        maxEavesHeightM: 2.60
        maxCurtilagePercent: 50.0
        designatedFarMaxAreaM2: 10.0
        buildingRegsExemptAreaM2: 15.0
        buildingRegsBoundaryAreaM2: 30.0
        advisoryNotes:
          - Custom advisory note
        """);

    LookupProperties custom =
        new LookupProperties(
            spanFile.toUri().toString(),
            quickJackFile.toUri().toString(),
            catalogFile.toUri().toString(),
            planningFile.toUri().toString());
    new LookupStartupLoader(LOADER, custom);

    assertThat(UkSpanTables.selectFloorJoist(3.0, 400).imperialLabel()).isEqualTo("2x4");
    assertThat(UkSpanTables.current().maxStockLengthMm()).isEqualTo(3600);
    assertThat(QuickJackPlanCalculator.DATA.get().basePlates().get(0).label())
        .isEqualTo("Custom 12in Plate");
    assertThat(CatalogDataSeeder.defaults().findMaterial("custom_item").displayName())
        .isEqualTo("Custom Item");
    assertThat(UkPlanningPermissionEvaluator.RULES.get().advisoryNotes())
        .containsExactly("Custom advisory note");
  }

  @Test
  void rejectsMissingEmptyAndInvalidLookupDefinitions() {
    assertThatThrownBy(
            () ->
                YamlLookupLoader.load(
                    LOADER.getResource("classpath:lookups/does-not-exist.yml"),
                    UkSpanTableData.class))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("does not exist");
    assertThatThrownBy(() -> YamlLookupLoader.load(null, UkSpanTableData.class))
        .isInstanceOf(IllegalStateException.class);
    assertThatThrownBy(
            () ->
                YamlLookupLoader.load(
                    new ByteArrayResource(new byte[0]) {
                      @Override
                      public boolean exists() {
                        return true;
                      }
                    },
                    UkSpanTableData.class))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("empty");

    UkSpanTables.TimberSection s = UkSpanTables.STUD_2X4;
    UkSpanTableData.WallStuds studs = new UkSpanTableData.WallStuds(s, s, s);
    UkSpanTableData.StudLimit lim = new UkSpanTableData.StudLimit(1.0, 1.0, 1.0);
    UkSpanTableData.StudLimits limits = new UkSpanTableData.StudLimits(lim, lim, lim);
    assertThatThrownBy(
            () ->
                new UkSpanTableData(studs, List.of(), List.of(s), List.of(s), limits, List.of(2.4)))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("floorJoists");
    assertThatThrownBy(
            () ->
                new QuickJackLookupData(
                    new QuickJackLookupData.LoadAssumptions(0, 0, 0, 0, 0, 0, 0, 0, 0), List.of()))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("basePlates");
    CatalogDefaultsData emptyCatalog = new CatalogDefaultsData(null, null);
    assertThat(emptyCatalog.suppliers()).isEmpty();
    assertThat(emptyCatalog.materials()).isEmpty();
    assertThat(new UkPlanningRulesData(0, 0, 0, 0, 0, 0, 0, 0, null).advisoryNotes()).isEmpty();
  }
}
