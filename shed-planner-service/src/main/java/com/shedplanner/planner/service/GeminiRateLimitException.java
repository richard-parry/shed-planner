package com.shedplanner.planner.service;

import java.io.Serial;

public class GeminiRateLimitException extends RuntimeException {

  @Serial private static final long serialVersionUID = 1L;

  public GeminiRateLimitException(String message) {
    super(message);
  }

  public GeminiRateLimitException(String message, Throwable cause) {
    super(message, cause);
  }
}
