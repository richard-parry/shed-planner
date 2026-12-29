package com.shedplanner.jsf.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record CoachQuestionRequest(String question, String providerOverride) {

  public CoachQuestionRequest {
    providerOverride = AiProviderOverrideNormalizer.normalize(providerOverride);
  }

  public CoachQuestionRequest(String question) {
    this(question, null);
  }
}
