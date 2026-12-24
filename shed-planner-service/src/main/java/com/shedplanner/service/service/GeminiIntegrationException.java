package com.shedplanner.service.service;

import java.io.Serial;

public class GeminiIntegrationException extends RuntimeException {

  @Serial private static final long serialVersionUID = 1L;

  public GeminiIntegrationException(String message) {
    super(message);
  }

  public GeminiIntegrationException(String message, Throwable cause) {
    super(message, cause);
  }
}
