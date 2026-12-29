package com.shedplanner.planner.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Locations of externalized YAML lookup files loaded on startup. */
@ConfigurationProperties(prefix = "shed.lookups")
public record LookupProperties(
    String ukSpanTables, String quickjackConfig, String catalogDefaults, String ukPlanningRules) {

  public static final String DEFAULT_UK_SPAN_TABLES = "classpath:lookups/uk-span-tables.yml";
  public static final String DEFAULT_QUICKJACK_CONFIG = "classpath:lookups/quickjack-config.yml";
  public static final String DEFAULT_CATALOG_DEFAULTS = "classpath:lookups/catalog-defaults.yml";
  public static final String DEFAULT_UK_PLANNING_RULES = "classpath:lookups/uk-planning-rules.yml";

  /**
   * Resolves the resource location for UK timber span tables.
   *
   * <p>Delegates to {@link #valueOrDefault(String, String)} with {@code ukSpanTables} and {@code
   * DEFAULT_UK_SPAN_TABLES} so callers receive a trimmed configured path or the classpath default.
   *
   * @return the effective UK span tables resource location
   */
  public String resolveUkSpanTables() {
    return valueOrDefault(ukSpanTables, DEFAULT_UK_SPAN_TABLES);
  }

  /**
   * Resolves the resource location for QuickJack configuration defaults.
   *
   * <p>Delegates to {@link #valueOrDefault(String, String)} with {@code quickjackConfig} and {@code
   * DEFAULT_QUICKJACK_CONFIG} so callers receive a trimmed configured path or the classpath
   * default.
   *
   * @return the effective QuickJack configuration resource location
   */
  public String resolveQuickjackConfig() {
    return valueOrDefault(quickjackConfig, DEFAULT_QUICKJACK_CONFIG);
  }

  /**
   * Resolves the resource location for default catalog suppliers and materials.
   *
   * <p>Delegates to {@link #valueOrDefault(String, String)} with {@code catalogDefaults} and {@code
   * DEFAULT_CATALOG_DEFAULTS} so callers receive a trimmed configured path or the classpath
   * default.
   *
   * @return the effective catalog defaults resource location
   */
  public String resolveCatalogDefaults() {
    return valueOrDefault(catalogDefaults, DEFAULT_CATALOG_DEFAULTS);
  }

  /**
   * Resolves the resource location for UK permitted development and planning rules.
   *
   * <p>Delegates to {@link #valueOrDefault(String, String)} with {@code ukPlanningRules} and {@code
   * DEFAULT_UK_PLANNING_RULES} so callers receive a trimmed configured path or the classpath
   * default.
   *
   * @return the effective UK planning rules resource location
   */
  public String resolveUkPlanningRules() {
    return valueOrDefault(ukPlanningRules, DEFAULT_UK_PLANNING_RULES);
  }

  /**
   * Returns a trimmed property value or a default location when the property is unset or blank.
   *
   * <p>Checks {@code raw == null || raw.isBlank()}; returns {@code fallback} if true and {@code
   * raw.trim()} otherwise.
   *
   * @param raw configured property string, possibly {@code null} or blank
   * @param fallback default classpath resource string to return when {@code raw} is empty
   * @return {@code raw.trim()} when non-blank, otherwise {@code fallback}
   */
  private static String valueOrDefault(String raw, String fallback) {
    return raw == null || raw.isBlank() ? fallback : raw.trim();
  }
}
