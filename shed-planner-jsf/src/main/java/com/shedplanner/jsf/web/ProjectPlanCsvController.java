package com.shedplanner.jsf.web;

import com.shedplanner.jsf.client.PlannerServiceClient;
import com.shedplanner.jsf.client.RemoteServiceException;
import com.shedplanner.jsf.dto.ProjectDetailDto;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.UUID;
import java.util.function.Function;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

/** Streams authenticated, formula-safe CSV exports for shopping lists and cut lists. */
@Controller
@RequiredArgsConstructor
public class ProjectPlanCsvController {

  private static final URI LOGIN_URI = URI.create("/login.xhtml");
  private static final MediaType TEXT_CSV_UTF8 =
      new MediaType("text", "csv", StandardCharsets.UTF_8);
  private static final int MAX_SLUG_LENGTH = 60;
  private static final Pattern NON_ALNUM_RUN = Pattern.compile("[^a-z0-9]+");

  private final PlannerServiceClient plannerServiceClient;
  private final UserSessionBean userSession;

  /**
   * Downloads the project's materials shopping list as a UTF-8 CSV attachment. Exposed as a Spring
   * MVC GET endpoint linked from the project plan shopping list view.
   *
   * <p>Delegates to {@link #streamCsv(String, String, Function)} with filename prefix {@code
   * "shed-materials-"} and {@code ProjectPlanCsvExporter::exportMaterialsCsv}.
   *
   * @param projectId path variable containing the target project UUID string
   * @return HTTP response containing the CSV bytes or an authentication/error status
   */
  @GetMapping("/projects/{projectId}/materials.csv")
  public ResponseEntity<byte[]> downloadMaterialsCsv(@PathVariable String projectId) {
    return streamCsv(projectId, "shed-materials-", ProjectPlanCsvExporter::exportMaterialsCsv);
  }

  /**
   * Downloads the project's timber and sheet cut list as a UTF-8 CSV attachment. Exposed as a
   * Spring MVC GET endpoint linked from the project plan cut-list view.
   *
   * <p>Delegates to {@link #streamCsv(String, String, Function)} with filename prefix {@code
   * "shed-cut-list-"} and {@code ProjectPlanCsvExporter::exportCutListCsv}.
   *
   * @param projectId path variable containing the target project UUID string
   * @return HTTP response containing the CSV bytes or an authentication/error status
   */
  @GetMapping("/projects/{projectId}/cut-list.csv")
  public ResponseEntity<byte[]> downloadCutListCsv(@PathVariable String projectId) {
    return streamCsv(projectId, "shed-cut-list-", ProjectPlanCsvExporter::exportCutListCsv);
  }

  /**
   * Shared handler that fetches an authenticated project and streams a generated CSV file download.
   * Used by both the materials and cut-list CSV download endpoints.
   *
   * <p>Redirects to login if the user session is not authenticated, returns {@code 400 Bad Request}
   * for an invalid UUID, loads the project via {@code plannerServiceClient.getProject} (mapping any
   * {@code RemoteServiceException} with {@link #mapRemoteError(RemoteServiceException)}), generates
   * the CSV bytes via {@code exporter}, builds a slugged attachment filename, and sets {@code
   * text/csv;charset=UTF-8}, {@code Content-Disposition}, {@code X-Content-Type-Options: nosniff},
   * and {@code Cache-Control: no-store}.
   *
   * @param projectId raw project ID path variable
   * @param filenamePrefix prefix prepended to the slugged CSV filename
   * @param exporter function that serializes a {@code ProjectDetailDto} into UTF-8 CSV bytes
   * @return {@code 200 OK} CSV attachment response or an appropriate redirect/error response
   */
  private ResponseEntity<byte[]> streamCsv(
      String projectId, String filenamePrefix, Function<ProjectDetailDto, byte[]> exporter) {
    if (!userSession.isLoggedIn()) {
      return redirectToLogin();
    }
    UUID parsedId = parseProjectId(projectId);
    if (parsedId == null) {
      return ResponseEntity.badRequest().build();
    }
    ProjectDetailDto project;
    try {
      project = plannerServiceClient.getProject(userSession.getToken(), parsedId);
    } catch (RemoteServiceException ex) {
      return mapRemoteError(ex);
    }
    byte[] csvBytes = exporter.apply(project);
    String filename = buildCsvFilename(filenamePrefix, project.name());
    ContentDisposition disposition =
        ContentDisposition.attachment().filename(filename, StandardCharsets.UTF_8).build();

    return ResponseEntity.ok()
        .contentType(TEXT_CSV_UTF8)
        .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
        .header("X-Content-Type-Options", "nosniff")
        .cacheControl(CacheControl.noStore())
        .body(csvBytes);
  }

  /**
   * Builds a sanitized, length-bounded {@code .csv} attachment filename from a prefix and project
   * name. Used by {@link #streamCsv(String, String, Function)} to produce safe {@code
   * Content-Disposition} filenames.
   *
   * <p>Lowercases {@code projectName} in {@link Locale#ROOT}, replaces non-alphanumeric runs with
   * hyphens, trims leading/trailing hyphens via {@link #trimHyphens(String)}, caps the slug at
   * {@link #MAX_SLUG_LENGTH} (60) characters (re-trimming hyphens), defaults an empty slug to
   * {@code "project"}, and returns {@code prefix + slug + ".csv"}.
   *
   * @param prefix fixed filename prefix (for example {@code "shed-materials-"})
   * @param projectName project display name, which may be {@code null} or contain punctuation
   * @return sanitized CSV filename ending with {@code ".csv"}
   */
  static String buildCsvFilename(String prefix, String projectName) {
    String base = projectName == null ? "" : projectName.toLowerCase(Locale.ROOT);
    String slug = trimHyphens(NON_ALNUM_RUN.matcher(base).replaceAll("-"));
    if (slug.length() > MAX_SLUG_LENGTH) {
      slug = trimHyphens(slug.substring(0, MAX_SLUG_LENGTH));
    }
    if (slug.isEmpty()) {
      slug = "project";
    }
    return prefix + slug + ".csv";
  }

  /**
   * Strips leading and trailing {@code '-'} characters from a filename slug. Used by {@link
   * #buildCsvFilename(String, String)} both before and after slug truncation.
   *
   * <p>Advances {@code start} past leading hyphens and retreats {@code end} past trailing hyphens,
   * returning {@code value.substring(start, end)}.
   *
   * @param value slug string to trim
   * @return substring without leading or trailing hyphens
   */
  private static String trimHyphens(String value) {
    int start = 0;
    int end = value.length();
    while (start < end && value.charAt(start) == '-') {
      start++;
    }
    while (end > start && value.charAt(end - 1) == '-') {
      end--;
    }
    return value.substring(start, end);
  }

  /**
   * Parses a raw project identifier string into a {@link UUID}. Used by {@link #streamCsv(String,
   * String, Function)} to validate the requested project ID before calling the backend.
   *
   * <p>Returns {@code null} for null or blank strings, and invokes {@link UUID#fromString(String)}
   * on the trimmed input inside a try-catch for {@link IllegalArgumentException}.
   *
   * @param raw raw project identifier string
   * @return parsed {@link UUID}, or {@code null} if missing or malformed
   */
  private UUID parseProjectId(String raw) {
    if (raw == null || raw.isBlank()) {
      return null;
    }
    try {
      return UUID.fromString(raw.trim());
    } catch (IllegalArgumentException ex) {
      return null;
    }
  }

  /**
   * Maps a {@code RemoteServiceException} from the planner service into an HTTP download response.
   * Used when fetching project data for CSV export fails remotely.
   *
   * <p>Switches on {@code ex.getStatusCode()}: maps {@code 401} to {@link #redirectToLogin()},
   * {@code 403} to {@code 403 Forbidden}, {@code 404} to {@code 404 Not Found}, and all other codes
   * to {@code 503 Service Unavailable}.
   *
   * @param ex remote service exception thrown by {@code PlannerServiceClient}
   * @return corresponding HTTP response entity with an empty body
   */
  private ResponseEntity<byte[]> mapRemoteError(RemoteServiceException ex) {
    return switch (ex.getStatusCode()) {
      case 401 -> redirectToLogin();
      case 403 -> ResponseEntity.status(HttpStatus.FORBIDDEN).build();
      case 404 -> ResponseEntity.notFound().build();
      default -> ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).build();
    };
  }

  /**
   * Builds a {@code 302 Found} redirect response pointing to the login page. Used when an
   * unauthenticated user requests a CSV download or the backend rejects the token with 401.
   *
   * <p>Returns {@code ResponseEntity.status(HttpStatus.FOUND)} with the {@code Location} header set
   * to {@link #LOGIN_URI}.
   *
   * @return {@code 302 Found} response redirecting to {@code /login.xhtml}
   */
  private ResponseEntity<byte[]> redirectToLogin() {
    return ResponseEntity.status(HttpStatus.FOUND).location(LOGIN_URI).build();
  }
}
