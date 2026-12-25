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

  public String resolveUkSpanTables() {
    return valueOrDefault(ukSpanTables, DEFAULT_UK_SPAN_TABLES);
  }

  public String resolveQuickjackConfig() {
    return valueOrDefault(quickjackConfig, DEFAULT_QUICKJACK_CONFIG);
  }

  public String resolveCatalogDefaults() {
    return valueOrDefault(catalogDefaults, DEFAULT_CATALOG_DEFAULTS);
  }

  public String resolveUkPlanningRules() {
    return valueOrDefault(ukPlanningRules, DEFAULT_UK_PLANNING_RULES);
  }

  private static String valueOrDefault(String raw, String fallback) {
    return raw == null || raw.isBlank() ? fallback : raw.trim();
  }
}
