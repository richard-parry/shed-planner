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

  /**
   * Returns the cached lookup data loaded from {@code lookups/shed-form-options.yml}.
   *
   * <p>Reads the {@code AtomicReference<FormOptionsData>} holding the parsed YAML option lists.
   *
   * @return shared {@code FormOptionsData} configuration instance
   */
  static FormOptionsData options() {
    return DATA.get();
  }

  /**
   * Computes and formats a human-readable flat-roof pitch and drainage fall summary.
   *
   * <p>Determines whether the fall runs along length or width from {@code fallDirectionRaw}, parses
   * and clamps the corresponding span via {@code parseDimension}, calculates {@code atan(0.15 /
   * span)} in degrees, clamps the pitch to {@code [1.5, 9.5]} degrees rounded to 1 decimal place,
   * computes the resulting rise/fall in millimetres, and formats the summary using {@code
   * Locale.ROOT}.
   *
   * @param widthRaw raw width input in meters
   * @param lengthRaw raw length input in meters
   * @param fallDirectionRaw selected fall direction ({@code "Length"} or width otherwise)
   * @return formatted summary describing the calculated angle, fall in millimetres, and span
   */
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

  /**
   * Normalizes boolean-like window selection strings into canonical {@code "Yes"} or {@code "No"}
   * labels.
   *
   * <p>Returns {@code ""} for null or blank inputs. Otherwise trims the value, folds ASCII
   * uppercase letters to lowercase without locale-dependent rules, maps {@code true/yes/1} to
   * {@code "Yes"} and {@code false/no/0} to {@code "No"}, and returns the trimmed input unchanged
   * for any other string.
   *
   * @param raw raw window option value; may be {@code null}
   * @return {@code "Yes"}, {@code "No"}, {@code ""}, or the trimmed original string
   */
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

  /**
   * Parses a shed dimension string into a finite positive number clamped to {@code [min, max]}.
   *
   * <p>Returns {@code defaultValue} if {@code raw} is null, blank, fails {@code
   * Double.parseDouble}, is non-finite, or is less than or equal to zero; otherwise clamps the
   * parsed value using {@code Math.max(min, Math.min(max, parsed))}.
   *
   * @param raw raw dimension text to parse
   * @param defaultValue fallback value used when {@code raw} is invalid or non-positive
   * @param min minimum allowed dimension (inclusive)
   * @param max maximum allowed dimension (inclusive)
   * @return parsed and clamped dimension, or {@code defaultValue} on invalid input
   */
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

  /**
   * Converts a list of {@code ProjectParameterDto} entries into a trimmed key-to-value map.
   *
   * <p>Returns an empty map if {@code parameters} is {@code null}. Otherwise filters out null
   * entries or entries with null keys, trims keys and values (converting null values to {@code
   * ""}), and resolves duplicate keys by keeping the later entry.
   *
   * @param parameters list of project parameter DTOs; may be {@code null}
   * @return map of trimmed parameter keys to trimmed values
   */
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

  /**
   * Finds the matching {@code ShedOptionInfo} entry by exact option name.
   *
   * <p>Returns {@code null} immediately when {@code selectedName} is null or blank; otherwise
   * streams {@code options} and returns the first element whose {@code name()} equals {@code
   * selectedName}, or {@code null} if none matches.
   *
   * @param options candidate option metadata list
   * @param selectedName exact option name to search for
   * @return matching {@code ShedOptionInfo}, or {@code null} if not found or blank
   */
  static ShedOptionInfo findOption(List<ShedOptionInfo> options, String selectedName) {
    if (selectedName == null || selectedName.isBlank()) {
      return null;
    }
    return options.stream()
        .filter(option -> option.name().equals(selectedName))
        .findFirst()
        .orElse(null);
  }

  /**
   * Appends a {@code ProjectParameterDto} to the target list only when {@code value} is non-blank.
   *
   * <p>Checks {@code value != null && !value.isBlank()} and adds a new DTO with the trimmed value
   * and specified unit.
   *
   * @param parameters mutable list of project parameters to append to
   * @param key parameter key name
   * @param value candidate parameter value; ignored if null or blank
   * @param unit unit label for the parameter (may be empty or {@code null})
   */
  static void addParameterIfPresent(
      List<ProjectParameterDto> parameters, String key, String value, String unit) {
    if (value != null && !value.isBlank()) {
      parameters.add(new ProjectParameterDto(key, value.trim(), unit));
    }
  }

  /**
   * Submits a new shed project to the planner service and returns the JSF navigation outcome.
   *
   * <p>Checks {@code userSession.isLoggedIn()} and redirects to login with an error notice if
   * unauthenticated. Otherwise calls {@code PlannerServiceClient.createProject}, notifies the user
   * with the created project name and any enabled UK planning assessment headline, and redirects to
   * {@code /projects.xhtml}. On {@code RemoteServiceException}, posts an error notice and returns
   * {@code null} to remain on the form.
   *
   * @param plannerServiceClient REST client for creating the project
   * @param userSession current user session providing login state and auth token
   * @param notifier JSF message notifier for success and error feedback
   * @param name project name
   * @param description project description
   * @param parameters list of configured shed parameters
   * @return redirect outcome to projects or login, or {@code null} if submission failed
   */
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
