package com.shedplanner.jsf.web;

import com.shedplanner.jsf.config.JsfLookupProperties;
import com.shedplanner.jsf.config.YamlLookupLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.ResourceLoader;
import org.springframework.stereotype.Component;

/** Loads externalized JSF shed form option lists from YAML on startup. Holds no fields. */
@Component
public class FormOptionsStartupLoader {

  private static final Logger LOG = LoggerFactory.getLogger(FormOptionsStartupLoader.class);

  public FormOptionsStartupLoader(ResourceLoader resourceLoader, JsfLookupProperties properties) {
    FormOptionsData data =
        YamlLookupLoader.load(
            resourceLoader.getResource(properties.formOptions()), FormOptionsData.class);
    ShedFormOptions.DATA.set(data);
    LOG.info(
        "Loaded JSF form options YAML: {} base materials, {} roof types, {} cladding options",
        data.baseMaterials().size(),
        data.roofTypes().size(),
        data.claddings().size());
  }
}
