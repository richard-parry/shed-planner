package com.shedplanner.jsf.client;

import java.io.Serial;

public class RemoteServiceException extends RuntimeException {

  @Serial private static final long serialVersionUID = 1L;

  private final int statusCode;

  public RemoteServiceException(int statusCode, String message, Throwable cause) {
    super(message, cause);
    this.statusCode = statusCode;
  }

  public int getStatusCode() {
    return statusCode;
  }
}
