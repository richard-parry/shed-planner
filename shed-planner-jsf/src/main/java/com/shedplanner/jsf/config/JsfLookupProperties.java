package com.shedplanner.jsf.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Locations of externalized YAML lookup files for the JSF frontend. */
@ConfigurationProperties(prefix = "shed.lookups")
public record JsfLookupProperties(String formOptions) {

  public static final String DEFAULT_FORM_OPTIONS = "classpath:lookups/shed-form-options.yml";

  public JsfLookupProperties {
    formOptions =
        formOptions == null || formOptions.isBlank() ? DEFAULT_FORM_OPTIONS : formOptions.trim();
  }
}
