package com.shedplanner.planner.service;

import java.io.Serial;

public class GeminiKeyNotConfiguredException extends RuntimeException {

  @Serial private static final long serialVersionUID = 1L;

  public GeminiKeyNotConfiguredException(String message) {
    super(message);
  }
}
