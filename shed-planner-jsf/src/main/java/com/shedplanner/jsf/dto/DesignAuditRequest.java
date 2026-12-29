package com.shedplanner.jsf.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record DesignAuditRequest(String providerOverride) {

  public DesignAuditRequest {
    providerOverride = AiProviderOverrideNormalizer.normalize(providerOverride);
  }
}
