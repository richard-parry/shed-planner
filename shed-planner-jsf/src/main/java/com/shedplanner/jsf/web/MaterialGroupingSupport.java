package com.shedplanner.jsf.web;

import com.shedplanner.jsf.dto.MaterialItemDto;
import com.shedplanner.jsf.dto.ProjectDetailDto;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/** Groups material items by build category or supplier with computed unit prices and subtotals. */
@SuppressWarnings("PMD.AvoidInstantiatingObjectsInLoops")
public final class MaterialGroupingSupport {

  private static final String DEFAULT_CATEGORY = "General Materials";
  private static final String DEFAULT_SUPPLIER = "General Merchant";
  private static final int PRICE_SCALE = 2;
  private static final Pattern NON_ALNUM_RUN = Pattern.compile("[^a-z0-9]+");

  private static final List<String> CATEGORY_ORDER =
      List.of(
          "Base & Floor",
          "Wall Framing",
          "Roof Structure",
          "Cladding",
          "Roofing",
          "Openings",
          "Insulation & Lining",
          "Fixings & Hardware");

  private MaterialGroupingSupport() {}

  static List<MaterialGroup> groupByCategory(ProjectDetailDto project) {
    List<MaterialRow> rows = toRows(project);
    if (rows.isEmpty()) {
      return List.of();
    }
    Map<String, List<MaterialRow>> grouped = new LinkedHashMap<>();
    for (MaterialRow row : rows) {
      grouped.computeIfAbsent(row.category(), k -> new ArrayList<>()).add(row);
    }
    List<String> orderedKeys = new ArrayList<>(grouped.keySet());
    orderedKeys.sort(
        Comparator.comparingInt(MaterialGroupingSupport::categoryRank)
            .thenComparing(String::compareToIgnoreCase));
    return buildGroups(orderedKeys, grouped);
  }

  static List<MaterialGroup> groupBySupplier(ProjectDetailDto project) {
    List<MaterialRow> rows = toRows(project);
    if (rows.isEmpty()) {
      return List.of();
    }
    Map<String, List<MaterialRow>> grouped = new LinkedHashMap<>();
    for (MaterialRow row : rows) {
      grouped.computeIfAbsent(row.suggestedSupplier(), k -> new ArrayList<>()).add(row);
    }
    List<String> orderedKeys = new ArrayList<>(grouped.keySet());
    orderedKeys.sort(String::compareToIgnoreCase);
    return buildGroups(orderedKeys, grouped);
  }

  private static List<MaterialRow> toRows(ProjectDetailDto project) {
    if (project == null || project.materials().isEmpty()) {
      return List.of();
    }
    List<MaterialRow> rows = new ArrayList<>(project.materials().size());
    Map<String, Integer> seenKeys = new HashMap<>();
    for (MaterialItemDto item : project.materials()) {
      String name = nonBlankOrDefault(item.name(), "Material");
      String unit = nonBlankOrDefault(item.unit(), "units");
      String supplier = nonBlankOrDefault(item.suggestedSupplier(), DEFAULT_SUPPLIER);
      String category = nonBlankOrDefault(item.category(), DEFAULT_CATEGORY);
      BigDecimal qty = item.quantity() == null ? BigDecimal.ZERO : item.quantity();
      BigDecimal cost =
          item.estimatedCost() == null
              ? BigDecimal.ZERO.setScale(PRICE_SCALE, RoundingMode.HALF_UP)
              : item.estimatedCost().setScale(PRICE_SCALE, RoundingMode.HALF_UP);
      BigDecimal unitPrice =
          qty.compareTo(BigDecimal.ZERO) > 0
              ? cost.divide(qty, PRICE_SCALE, RoundingMode.HALF_UP)
              : cost;
      String key = deduplicateKey(buildSlug(name + "-" + unit), seenKeys);
      rows.add(new MaterialRow(key, name, qty, unit, unitPrice, cost, supplier, category));
    }
    return rows;
  }

  private static List<MaterialGroup> buildGroups(
      List<String> orderedKeys, Map<String, List<MaterialRow>> grouped) {
    List<MaterialGroup> result = new ArrayList<>(orderedKeys.size());
    for (String key : orderedKeys) {
      List<MaterialRow> items = grouped.get(key);
      BigDecimal subtotal =
          items.stream()
              .map(MaterialRow::estimatedCost)
              .reduce(BigDecimal.ZERO, BigDecimal::add)
              .setScale(PRICE_SCALE, RoundingMode.HALF_UP);
      result.add(new MaterialGroup(key, items.size(), subtotal, items));
    }
    return List.copyOf(result);
  }

  private static int categoryRank(String category) {
    int idx = CATEGORY_ORDER.indexOf(category);
    return idx >= 0 ? idx : CATEGORY_ORDER.size();
  }

  private static String nonBlankOrDefault(String value, String fallback) {
    return value == null || value.isBlank() ? fallback : value.trim();
  }

  private static String buildSlug(String raw) {
    String slug = NON_ALNUM_RUN.matcher(raw.toLowerCase(Locale.ROOT)).replaceAll("-");
    int start = 0;
    int end = slug.length();
    while (start < end && slug.charAt(start) == '-') {
      start++;
    }
    while (end > start && slug.charAt(end - 1) == '-') {
      end--;
    }
    String trimmed = slug.substring(start, end);
    return trimmed.isEmpty() ? "item" : trimmed;
  }

  private static String deduplicateKey(String base, Map<String, Integer> seen) {
    int count = seen.merge(base, 1, Integer::sum);
    return count == 1 ? base : base + "-" + count;
  }

  public record MaterialRow(
      String itemKey,
      String name,
      BigDecimal quantity,
      String unit,
      BigDecimal unitPrice,
      BigDecimal estimatedCost,
      String suggestedSupplier,
      String category) {}

  public record MaterialGroup(
      String title, int itemCount, BigDecimal subtotal, List<MaterialRow> items) {

    public MaterialGroup {
      items = items == null ? List.of() : List.copyOf(items);
    }
  }
}
