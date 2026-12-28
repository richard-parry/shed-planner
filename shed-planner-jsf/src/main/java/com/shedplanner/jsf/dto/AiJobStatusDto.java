package com.shedplanner.jsf.dto;

/** Status snapshot returned when starting or polling an asynchronous AI operation. */
public record AiJobStatusDto(
    String jobId, String jobType, String status, Object result, String errorMessage) {

  public static final String STATUS_RUNNING = "RUNNING";
  public static final String STATUS_COMPLETED = "COMPLETED";
  public static final String STATUS_FAILED = "FAILED";
}
