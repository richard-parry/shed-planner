package com.shedplanner.jsf.web;

import java.io.Serial;

/** Raised when generating a PDF document for a shed project plan fails. */
public class PdfGenerationException extends RuntimeException {

  @Serial private static final long serialVersionUID = 1L;

  public PdfGenerationException(String message, Throwable cause) {
    super(message, cause);
  }
}
