package com.shedplanner.jsf.web;

import com.shedplanner.jsf.dto.CutListItemDto;
import com.shedplanner.jsf.dto.ProjectDetailDto;
import com.shedplanner.jsf.web.MaterialGroupingSupport.MaterialGroup;
import com.shedplanner.jsf.web.MaterialGroupingSupport.MaterialRow;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * Generates RFC 4180 CSV exports for shopping lists and cut lists with formula-injection
 * neutralization.
 */
final class ProjectPlanCsvExporter {

  private static final String CRLF = "\r\n";
  private static final String EMPTY = "";
  private static final String FORMULA_PREFIXES = "=+-@\t\r";
  private static final String MATERIALS_HEADER =
      "Category,Material,Quantity,Unit,Unit Price (GBP),Estimated Cost (GBP),Suggested Supplier";
  private static final String CUT_LIST_HEADER =
      "Stage,Component,Material,Quantity,Cut Size,Stock / Source,Notes";

  private ProjectPlanCsvExporter() {}

  static byte[] exportMaterialsCsv(ProjectDetailDto project) {
    StringBuilder csv = new StringBuilder(1024);
    csv.append(MATERIALS_HEADER).append(CRLF);
    List<MaterialGroup> groups = MaterialGroupingSupport.groupByCategory(project);
    BigDecimal grandTotal = BigDecimal.ZERO;
    for (MaterialGroup group : groups) {
      for (MaterialRow row : group.items()) {
        appendRow(
            csv,
            row.category(),
            row.name(),
            row.quantity().toPlainString(),
            row.unit(),
            row.unitPrice().setScale(2, RoundingMode.HALF_UP).toPlainString(),
            row.estimatedCost().setScale(2, RoundingMode.HALF_UP).toPlainString(),
            row.suggestedSupplier());
        grandTotal = grandTotal.add(row.estimatedCost());
      }
    }
    appendRow(
        csv,
        "TOTAL",
        EMPTY,
        EMPTY,
        EMPTY,
        EMPTY,
        grandTotal.setScale(2, RoundingMode.HALF_UP).toPlainString(),
        EMPTY);
    return csv.toString().getBytes(StandardCharsets.UTF_8);
  }

  static byte[] exportCutListCsv(ProjectDetailDto project) {
    StringBuilder csv = new StringBuilder(1024);
    csv.append(CUT_LIST_HEADER).append(CRLF);
    if (project != null) {
      for (CutListItemDto item : project.cutList()) {
        appendRow(
            csv,
            item.stage(),
            item.component(),
            item.material(),
            Integer.toString(item.quantity()),
            item.cutDimensions(),
            item.stockSource(),
            item.notes());
      }
    }
    return csv.toString().getBytes(StandardCharsets.UTF_8);
  }

  static String escapeCsvCell(String raw) {
    if (raw == null || raw.isEmpty()) {
      return "";
    }
    String safe = neutralizeFormulaInjection(raw);
    boolean needsQuoting =
        safe.indexOf(',') >= 0
            || safe.indexOf('"') >= 0
            || safe.indexOf('\n') >= 0
            || safe.indexOf('\r') >= 0;
    if (!needsQuoting) {
      return safe;
    }
    return "\"" + safe.replace("\"", "\"\"") + "\"";
  }

  private static String neutralizeFormulaInjection(String value) {
    int idx = 0;
    while (idx < value.length() && value.charAt(idx) == ' ') {
      idx++;
    }
    if (idx < value.length() && FORMULA_PREFIXES.indexOf(value.charAt(idx)) >= 0) {
      return "'" + value;
    }
    return value;
  }

  private static void appendRow(StringBuilder csv, String... cells) {
    for (int i = 0; i < cells.length; i++) {
      if (i > 0) {
        csv.append(',');
      }
      csv.append(escapeCsvCell(cells[i]));
    }
    csv.append(CRLF);
  }
}
