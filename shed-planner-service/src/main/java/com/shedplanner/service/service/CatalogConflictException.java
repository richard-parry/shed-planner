package com.shedplanner.service.service;

import java.io.Serial;

public class CatalogConflictException extends RuntimeException {

  @Serial private static final long serialVersionUID = 1L;

  public CatalogConflictException(String message) {
    super(message);
  }
}
