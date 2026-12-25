package com.shedplanner.planner.service;

import com.shedplanner.planner.config.LookupProperties;
import com.shedplanner.planner.config.YamlLookupLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.ResourceLoader;
import org.springframework.stereotype.Component;

/**
 * Loads all externalized YAML lookup tables on Spring Boot startup before {@link CatalogDataSeeder}
 * runs. Holds no collaborator references.
 */
@Component
public class LookupStartupLoader {

  private static final Logger LOG = LoggerFactory.getLogger(LookupStartupLoader.class);

  public LookupStartupLoader(ResourceLoader resourceLoader, LookupProperties properties) {
    UkSpanTableData spanTables =
        YamlLookupLoader.load(
            resourceLoader.getResource(properties.resolveUkSpanTables()), UkSpanTableData.class);
    QuickJackLookupData quickJack =
        YamlLookupLoader.load(
            resourceLoader.getResource(properties.resolveQuickjackConfig()),
            QuickJackLookupData.class);
    CatalogDefaultsData catalogDefaults =
        YamlLookupLoader.load(
            resourceLoader.getResource(properties.resolveCatalogDefaults()),
            CatalogDefaultsData.class);
    UkPlanningRulesData planningRules =
        YamlLookupLoader.load(
            resourceLoader.getResource(properties.resolveUkPlanningRules()),
            UkPlanningRulesData.class);

    UkSpanTables.DATA.set(spanTables);
    QuickJackPlanCalculator.DATA.set(quickJack);
    CatalogDataSeeder.CATALOG_DEFAULTS.set(catalogDefaults);
    UkPlanningPermissionEvaluator.RULES.set(planningRules);

    LOG.info(
        "Loaded YAML lookups: {} floor joists, {} QuickJack plates, {} suppliers/{} materials, {}"
            + " planning notes",
        spanTables.floorJoists().size(),
        quickJack.basePlates().size(),
        catalogDefaults.suppliers().size(),
        catalogDefaults.materials().size(),
        planningRules.advisoryNotes().size());
  }
}
