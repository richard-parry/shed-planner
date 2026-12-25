package com.shedplanner.jsf.web;

import com.shedplanner.jsf.client.PlannerServiceClient;
import com.shedplanner.jsf.client.RemoteServiceException;
import com.shedplanner.jsf.config.YamlLookupLoader;
import com.shedplanner.jsf.dto.CreateProjectRequest;
import com.shedplanner.jsf.dto.ProjectDetailDto;
import com.shedplanner.jsf.dto.ProjectParameterDto;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Collectors;

/** Shared shed configuration option lists (from YAML) and pure helpers for CreateProjectBean. */
final class ShedFormOptions {

  static final double DEFAULT_WIDTH_M = 2.4;
  static final double DEFAULT_LENGTH_M = 3.0;
  static final double MIN_DIMENSION_M = 1.0;
  static final double MAX_WIDTH_M = 12.0;
  static final double MAX_LENGTH_M = 20.0;
  private static final double FLAT_ROOF_TARGET_DROP_M = 0.15;
  private static final double FLAT_ROOF_MIN_PITCH_DEG = 1.5;
  private static final double FLAT_ROOF_MAX_PITCH_DEG = 9.5;
  private static final int ASCII_CASE_OFFSET = 'a' - 'A';
  private static final Set<String> YES_VALUES = Set.of("true", "yes", "1");
  private static final Set<String> NO_VALUES = Set.of("false", "no", "0");

  static final AtomicReference<FormOptionsData> DATA =
      new AtomicReference<>(
          YamlLookupLoader.loadClasspath("lookups/shed-form-options.yml", FormOptionsData.class));

  private ShedFormOptions() {}

  static FormOptionsData options() {
    return DATA.get();
  }

  static String formatFlatRoofSummary(String widthRaw, String lengthRaw, String fallDirectionRaw) {
    boolean alongLength = "Length".equals(fallDirectionRaw == null ? "" : fallDirectionRaw.trim());
    double span =
        alongLength
            ? parseDimension(lengthRaw, DEFAULT_LENGTH_M, MIN_DIMENSION_M, MAX_LENGTH_M)
            : parseDimension(widthRaw, DEFAULT_WIDTH_M, MIN_DIMENSION_M, MAX_WIDTH_M);
    double rawDeg = Math.toDegrees(Math.atan(FLAT_ROOF_TARGET_DROP_M / span));
    double clamped = Math.max(FLAT_ROOF_MIN_PITCH_DEG, Math.min(FLAT_ROOF_MAX_PITCH_DEG, rawDeg));
    double pitchDeg = Math.round(clamped * 10.0) / 10.0;
    long riseMm = Math.round(span * Math.tan(Math.toRadians(pitchDeg)) * 1000.0);
    String axisLabel = alongLength ? "length" : "width";
    return String.format(
        java.util.Locale.ROOT,
        "Calculated flat roof angle: %.1f° (~%dmm fall across %.1fm %s)",
        pitchDeg,
        riseMm,
        span,
        axisLabel);
  }

  static String normalizeWindowsOption(String raw) {
    if (raw == null || raw.isBlank()) {
      return "";
    }
    String trimmed = raw.trim();
    StringBuilder sb = new StringBuilder(trimmed.length());
    for (int i = 0; i < trimmed.length(); i++) {
      char c = trimmed.charAt(i);
      sb.append(c >= 'A' && c <= 'Z' ? (char) (c + ASCII_CASE_OFFSET) : c);
    }
    String lower = sb.toString();
    if (YES_VALUES.contains(lower)) {
      return "Yes";
    }
    return NO_VALUES.contains(lower) ? "No" : trimmed;
  }

  static double parseDimension(String raw, double defaultValue, double min, double max) {
    if (raw == null || raw.isBlank()) {
      return defaultValue;
    }
    try {
      double parsed = Double.parseDouble(raw.trim());
      if (!Double.isFinite(parsed) || parsed <= 0) {
        return defaultValue;
      }
      return Math.max(min, Math.min(max, parsed));
    } catch (NumberFormatException ex) {
      return defaultValue;
    }
  }

  static Map<String, String> toParameterMap(List<ProjectParameterDto> parameters) {
    if (parameters == null) {
      return Map.of();
    }
    return parameters.stream()
        .filter(p -> p != null && p.key() != null)
        .collect(
            Collectors.toMap(
                p -> p.key().trim(),
                p -> p.value() == null ? "" : p.value().trim(),
                (existing, replacement) -> replacement));
  }

  static ShedOptionInfo findOption(List<ShedOptionInfo> options, String selectedName) {
    if (selectedName == null || selectedName.isBlank()) {
      return null;
    }
    return options.stream()
        .filter(option -> option.name().equals(selectedName))
        .findFirst()
        .orElse(null);
  }

  static void addParameterIfPresent(
      List<ProjectParameterDto> parameters, String key, String value, String unit) {
    if (value != null && !value.isBlank()) {
      parameters.add(new ProjectParameterDto(key, value.trim(), unit));
    }
  }

  static String submitProject(
      PlannerServiceClient plannerServiceClient,
      UserSessionBean userSession,
      FacesNotifier notifier,
      String name,
      String description,
      List<ProjectParameterDto> parameters) {
    if (!userSession.isLoggedIn()) {
      notifier.addError("Please log in to create a project");
      return "/login.xhtml?faces-redirect=true";
    }
    try {
      ProjectDetailDto created =
          plannerServiceClient.createProject(
              userSession.getToken(), new CreateProjectRequest(name, description, parameters));
      notifier.addInfo("Project created: " + created.name());
      if (created.ukPlanningAssessment() != null && created.ukPlanningAssessment().enabled()) {
        notifier.addInfo("UK Planning Check: " + created.ukPlanningAssessment().headline());
      }
      return "/projects.xhtml?faces-redirect=true";
    } catch (RemoteServiceException ex) {
      notifier.addError(ex.getMessage());
      return null;
    }
  }
}
