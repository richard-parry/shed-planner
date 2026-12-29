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

  /**
   * Groups a project's bill of materials by build category in canonical construction order.
   *
   * <p>Used by project detail views when displaying materials organized by structural/build phase.
   *
   * <p>Implementation: converts project materials via {@link #toRows(ProjectDetailDto)}, returns an
   * empty list if none exist, buckets rows into a {@link LinkedHashMap} keyed by {@code category},
   * sorts category keys by {@link #categoryRank(String)} then case-insensitive alphabetical order,
   * and builds immutable {@link MaterialGroup} instances via {@link #buildGroups(List, Map)}.
   *
   * @param project project detail DTO containing material items (may be {@code null})
   * @return immutable list of category-grouped {@link MaterialGroup} records
   */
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

  /**
   * Groups a project's bill of materials alphabetically by suggested supplier.
   *
   * <p>Used by project detail views when users switch to a merchant/shopping-list breakdown.
   *
   * <p>Implementation: converts project materials via {@link #toRows(ProjectDetailDto)}, returns an
   * empty list if none exist, buckets rows by {@code suggestedSupplier}, sorts supplier names
   * case-insensitively, and delegates group construction and subtotaling to {@link
   * #buildGroups(List, Map)}.
   *
   * @param project project detail DTO containing material items (may be {@code null})
   * @return immutable list of supplier-grouped {@link MaterialGroup} records
   */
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

  /**
   * Converts raw {@link MaterialItemDto} entries from a project into normalized {@link MaterialRow}
   * view models with computed unit prices and unique item keys.
   *
   * <p>Used as the shared row-preparation step for both category and supplier grouping.
   *
   * <p>Implementation: returns an empty list when {@code project} is {@code null} or has no
   * materials. For each item, normalizes blank text fields via {@link #nonBlankOrDefault(String,
   * String)}, defaults missing quantity/cost to zero, scales cost to {@link #PRICE_SCALE} decimal
   * places ({@link RoundingMode#HALF_UP}), calculates unit price as {@code cost / qty} when {@code
   * qty > 0} (or {@code cost} otherwise), and generates a unique slug key via {@link
   * #buildSlug(String)} and {@link #deduplicateKey(String, Map)}.
   *
   * @param project project detail DTO whose materials are transformed (may be {@code null})
   * @return list of normalized {@link MaterialRow} instances
   */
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

  /**
   * Materializes ordered {@link MaterialGroup} records with item counts and summed cost subtotals.
   *
   * <p>Used by {@link #groupByCategory(ProjectDetailDto)} and {@link
   * #groupBySupplier(ProjectDetailDto)} once keys have been sorted.
   *
   * <p>Implementation: iterates over {@code orderedKeys}, retrieves each bucket's row list from
   * {@code grouped}, sums {@link MaterialRow#estimatedCost()} using {@link BigDecimal#add} scaled
   * to {@link #PRICE_SCALE} ({@link RoundingMode#HALF_UP}), and returns an unmodifiable copy of the
   * resulting {@link MaterialGroup} list.
   *
   * @param orderedKeys sorted group titles
   * @param grouped map from group title to its constituent {@link MaterialRow} items
   * @return immutable list of {@link MaterialGroup} records in {@code orderedKeys} order
   */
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

  /**
   * Returns the sort rank of a material category according to the canonical build sequence.
   *
   * <p>Used by {@link #groupByCategory(ProjectDetailDto)} to order known construction categories
   * ahead of custom or fallback categories.
   *
   * <p>Implementation: looks up {@code category} in {@link #CATEGORY_ORDER} and returns its index,
   * or {@code CATEGORY_ORDER.size()} when the category is not in the predefined list.
   *
   * @param category normalized category name
   * @return non-negative sort rank (smaller values sort earlier)
   */
  private static int categoryRank(String category) {
    int idx = CATEGORY_ORDER.indexOf(category);
    return idx >= 0 ? idx : CATEGORY_ORDER.size();
  }

  /**
   * Returns a trimmed string when non-blank, or a fallback default otherwise.
   *
   * <p>Used by {@link #toRows(ProjectDetailDto)} to sanitize material names, units, suppliers, and
   * categories.
   *
   * <p>Implementation: returns {@code fallback} when {@code value} is {@code null} or blank, and
   * {@code value.trim()} otherwise.
   *
   * @param value candidate string value (may be {@code null})
   * @param fallback default value returned when {@code value} is {@code null} or blank
   * @return trimmed non-blank string or {@code fallback}
   */
  private static String nonBlankOrDefault(String value, String fallback) {
    return value == null || value.isBlank() ? fallback : value.trim();
  }

  /**
   * Builds a URL- and DOM-safe lowercase hyphenated slug from a raw material label.
   *
   * <p>Used by {@link #toRows(ProjectDetailDto)} to derive stable base keys for material checklist
   * rows.
   *
   * <p>Implementation: lowercases {@code raw} in {@code Locale.ROOT}, replaces runs matching {@link
   * #NON_ALNUM_RUN} with {@code "-"}, trims leading and trailing hyphens, and falls back to {@code
   * "item"} if the resulting slug is empty.
   *
   * @param raw source text (typically {@code "<name>-<unit>"})
   * @return normalized non-empty slug string
   */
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

  /**
   * Ensures a base item slug is unique within a project's row list by appending a numeric suffix on
   * collisions.
   *
   * <p>Used by {@link #toRows(ProjectDetailDto)} when multiple material rows share the same name
   * and unit slug.
   *
   * <p>Implementation: increments the occurrence counter for {@code base} in {@code seen} via
   * {@link Map#merge}; returns {@code base} on the first occurrence ({@code count == 1}) and {@code
   * base + "-" + count} on subsequent occurrences.
   *
   * @param base candidate slug produced by {@link #buildSlug(String)}
   * @param seen mutable map tracking occurrence counts per base slug
   * @return unique item key
   */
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
