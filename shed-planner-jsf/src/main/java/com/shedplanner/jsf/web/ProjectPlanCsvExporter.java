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

  /**
   * Exports a project's grouped shopping list as RFC 4180 CSV bytes in UTF-8. Used by {@link
   * ProjectPlanCsvController} to generate downloadable materials spreadsheets.
   *
   * <p>Writes {@link #MATERIALS_HEADER} followed by CRLF, iterates over categories and items
   * produced by {@code MaterialGroupingSupport.groupByCategory(project)}, formats prices and costs
   * to 2 decimal places ({@code RoundingMode.HALF_UP}) while accumulating {@code grandTotal},
   * appends a {@code "TOTAL"} summary row, and encodes the resulting CSV string as UTF-8 bytes with
   * formula-safe escaping on every cell.
   *
   * @param project project detail DTO whose materials are exported (may be {@code null})
   * @return UTF-8 encoded CSV byte array
   */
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

  /**
   * Exports a project's cut list items as RFC 4180 CSV bytes in UTF-8. Used by {@link
   * ProjectPlanCsvController} to generate downloadable cut-list spreadsheets.
   *
   * <p>Writes {@link #CUT_LIST_HEADER} followed by CRLF and, when {@code project} is non-null,
   * appends one formula-safe row per {@code CutListItemDto} in {@code project.cutList()}, encoding
   * the completed output as UTF-8 bytes.
   *
   * @param project project detail DTO whose cut list is exported (may be {@code null})
   * @return UTF-8 encoded CSV byte array
   */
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

  /**
   * Escapes a single CSV cell per RFC 4180 and neutralizes spreadsheet formula injection. Used by
   * {@link #appendRow(StringBuilder, String...)} for every exported column value.
   *
   * <p>Returns {@code ""} for null or empty input; otherwise runs {@link
   * #neutralizeFormulaInjection(String)}, checks whether the result contains {@code ','}, {@code
   * '"'}, {@code '\n'}, or {@code '\r'}, and wraps the cell in double quotes (doubling internal
   * quotes) only when quoting is required.
   *
   * @param raw unescaped cell string, which may be {@code null}
   * @return RFC 4180 escaped and formula-safe cell string
   */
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

  /**
   * Defuses potential spreadsheet formula injection payloads by prefixing an apostrophe when
   * needed. Used by {@link #escapeCsvCell(String)} before RFC 4180 quoting.
   *
   * <p>Skips any leading space characters and inspects the first non-space character; if it matches
   * any character in {@link #FORMULA_PREFIXES} ({@code "=+-@\t\r"}), prepends {@code "'"} to the
   * value, otherwise returns {@code value} unchanged.
   *
   * @param value non-null cell string to inspect
   * @return original string or apostrophe-prefixed string safe for spreadsheet import
   */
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

  /**
   * Formats and appends a complete CSV record terminated by CRLF to a {@link StringBuilder}. Used
   * by {@link #exportMaterialsCsv(ProjectDetailDto)} and {@link
   * #exportCutListCsv(ProjectDetailDto)}.
   *
   * <p>Iterates through {@code cells}, inserts {@code ','} between columns, escapes each cell via
   * {@link #escapeCsvCell(String)}, and appends {@link #CRLF}.
   *
   * @param csv destination {@link StringBuilder} accumulating the CSV document
   * @param cells ordered column values for the row
   */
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
