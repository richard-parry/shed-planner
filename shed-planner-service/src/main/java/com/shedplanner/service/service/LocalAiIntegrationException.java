package com.shedplanner.service.service;

public class LocalAiIntegrationException extends RuntimeException {

  private static final long serialVersionUID = 1L;

  public LocalAiIntegrationException(String message) {
    super(message);
  }

  public LocalAiIntegrationException(String message, Throwable cause) {
    super(message, cause);
  }
}
