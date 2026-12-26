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

  @GetMapping("/projects/{projectId}/materials.csv")
  public ResponseEntity<byte[]> downloadMaterialsCsv(@PathVariable String projectId) {
    return streamCsv(projectId, "shed-materials-", ProjectPlanCsvExporter::exportMaterialsCsv);
  }

  @GetMapping("/projects/{projectId}/cut-list.csv")
  public ResponseEntity<byte[]> downloadCutListCsv(@PathVariable String projectId) {
    return streamCsv(projectId, "shed-cut-list-", ProjectPlanCsvExporter::exportCutListCsv);
  }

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

  private ResponseEntity<byte[]> mapRemoteError(RemoteServiceException ex) {
    return switch (ex.getStatusCode()) {
      case 401 -> redirectToLogin();
      case 403 -> ResponseEntity.status(HttpStatus.FORBIDDEN).build();
      case 404 -> ResponseEntity.notFound().build();
      default -> ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).build();
    };
  }

  private ResponseEntity<byte[]> redirectToLogin() {
    return ResponseEntity.status(HttpStatus.FOUND).location(LOGIN_URI).build();
  }
}
