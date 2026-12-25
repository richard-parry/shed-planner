package com.shedplanner.planner.service;

public class GeminiInteractionExpiredException extends GeminiIntegrationException {

  private static final long serialVersionUID = 1L;

  public GeminiInteractionExpiredException(String message, Throwable cause) {
    super(message, cause);
  }
}
