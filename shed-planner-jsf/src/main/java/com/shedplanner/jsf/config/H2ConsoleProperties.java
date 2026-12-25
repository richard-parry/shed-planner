package com.shedplanner.jsf.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.ConstructorBinding;

@ConfigurationProperties(prefix = "shed.h2")
public record H2ConsoleProperties(
    boolean cookieSecure, String authConsoleBaseUrl, String plannerConsoleBaseUrl, String dataDir) {

  private static final String DEFAULT_DATA_DIR = "./data";

  @ConstructorBinding
  public H2ConsoleProperties {}

  public H2ConsoleProperties(
      String authConsoleBaseUrl, String plannerConsoleBaseUrl, String dataDir) {
    this(false, authConsoleBaseUrl, plannerConsoleBaseUrl, dataDir);
  }

  public String effectiveDataDir() {
    if (dataDir == null || dataDir.isBlank()) {
      return DEFAULT_DATA_DIR;
    }
    String trimmed = dataDir.trim();
    return trimmed.length() > 1 && trimmed.endsWith("/")
        ? trimmed.substring(0, trimmed.length() - 1)
        : trimmed;
  }
}
