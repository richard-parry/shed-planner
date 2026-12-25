package com.shedplanner.planner.service;

import java.io.Serial;

public class GeminiInvalidKeyException extends RuntimeException {

  @Serial private static final long serialVersionUID = 1L;

  public GeminiInvalidKeyException(String message) {
    super(message);
  }

  public GeminiInvalidKeyException(String message, Throwable cause) {
    super(message, cause);
  }
}
