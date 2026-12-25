package com.shedplanner.jsf.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.shedplanner.jsf.dto.CutListItemDto;
import com.shedplanner.jsf.dto.MaterialItemDto;
import com.shedplanner.jsf.dto.ProjectDetailDto;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ProjectPlanCsvExporterTest {

  @Test
  void escapesRfc4180CharactersAndNeutralizesFormulaInjection() {
    assertThat(ProjectPlanCsvExporter.escapeCsvCell(null)).isEmpty();
    assertThat(ProjectPlanCsvExporter.escapeCsvCell("")).isEmpty();
    assertThat(ProjectPlanCsvExporter.escapeCsvCell("Plain text")).isEqualTo("Plain text");
    assertThat(ProjectPlanCsvExporter.escapeCsvCell("Timber, C24")).isEqualTo("\"Timber, C24\"");
    assertThat(ProjectPlanCsvExporter.escapeCsvCell("8\" plate")).isEqualTo("\"8\"\" plate\"");
    assertThat(ProjectPlanCsvExporter.escapeCsvCell("Line1\nLine2")).isEqualTo("\"Line1\nLine2\"");

    assertThat(ProjectPlanCsvExporter.escapeCsvCell("=CMD|' /C calc'!A0"))
        .isEqualTo("'=CMD|' /C calc'!A0");
    assertThat(ProjectPlanCsvExporter.escapeCsvCell("+1+2")).isEqualTo("'+1+2");
    assertThat(ProjectPlanCsvExporter.escapeCsvCell("-100")).isEqualTo("'-100");
    assertThat(ProjectPlanCsvExporter.escapeCsvCell("@SUM(A1:A2)")).isEqualTo("'@SUM(A1:A2)");
    assertThat(ProjectPlanCsvExporter.escapeCsvCell("\t=HYPERLINK(\"x\")"))
        .isEqualTo("\"'\t=HYPERLINK(\"\"x\"\")\"");
    assertThat(ProjectPlanCsvExporter.escapeCsvCell("  =1+1")).isEqualTo("'  =1+1");
  }

  @Test
  void exportsMaterialsAndCutListCsvWithHeadersTotalsAndFormulaSafety() {
    ProjectDetailDto project =
        new ProjectDetailDto(
            UUID.randomUUID(),
            "u1",
            "Shed",
            "Desc",
            Instant.now(),
            "<svg/>",
            "<svg/>",
            List.of(),
            List.of(
                new MaterialItemDto(
                    "=Timber, \"C24\"",
                    new BigDecimal("10"),
                    "m",
                    new BigDecimal("36.00"),
                    "Travis Perkins",
                    "Wall Framing"),
                new MaterialItemDto(
                    "Screws",
                    new BigDecimal("2"),
                    "boxes",
                    new BigDecimal("29.00"),
                    "Screwfix",
                    "Fixings & Hardware")),
            List.of(),
            List.of(
                new CutListItemDto(
                    "Stage 2: Floor",
                    "Internal Joists",
                    "47x100mm (2x4) C24",
                    7,
                    "1906mm",
                    "Standard stock lengths",
                    "+Check level, square")),
            null,
            null,
            List.of(),
            List.of());

    String materialsCsv =
        new String(ProjectPlanCsvExporter.exportMaterialsCsv(project), StandardCharsets.UTF_8);
    assertThat(materialsCsv)
        .startsWith(
            "Category,Material,Quantity,Unit,Unit Price (GBP),Estimated Cost (GBP),Suggested Supplier\r\n")
        .contains("Wall Framing,\"'=Timber, \"\"C24\"\"\",10,m,3.60,36.00,Travis Perkins\r\n")
        .contains("Fixings & Hardware,Screws,2,boxes,14.50,29.00,Screwfix\r\n")
        .endsWith("TOTAL,,,,,65.00,\r\n");

    String cutListCsv =
        new String(ProjectPlanCsvExporter.exportCutListCsv(project), StandardCharsets.UTF_8);
    assertThat(cutListCsv)
        .startsWith("Stage,Component,Material,Quantity,Cut Size,Stock / Source,Notes\r\n")
        .contains(
            "Stage 2: Floor,Internal Joists,47x100mm (2x4) C24,7,1906mm,Standard stock lengths,\"'+Check level, square\"\r\n");

    String emptyCutList =
        new String(ProjectPlanCsvExporter.exportCutListCsv(null), StandardCharsets.UTF_8);
    assertThat(emptyCutList)
        .isEqualTo("Stage,Component,Material,Quantity,Cut Size,Stock / Source,Notes\r\n");
  }
}
