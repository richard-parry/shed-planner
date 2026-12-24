package com.shedplanner.jsf.web;

import com.shedplanner.jsf.client.GeminiServiceClient;
import com.shedplanner.jsf.client.PlannerServiceClient;
import com.shedplanner.jsf.client.RemoteServiceException;
import com.shedplanner.jsf.dto.ProjectDetailDto;
import com.shedplanner.jsf.dto.ProjectVisualDto;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.UUID;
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

/** Streams a downloadable PDF build plan for an authenticated user's shed project. */
@Controller
@RequiredArgsConstructor
public class ProjectPlanPdfController {

  private static final URI LOGIN_URI = URI.create("/login.xhtml");
  private static final int MAX_SLUG_LENGTH = 60;
  private static final Pattern NON_ALNUM_RUN = Pattern.compile("[^a-z0-9]+");

  private final PlannerServiceClient plannerServiceClient;
  private final GeminiServiceClient geminiServiceClient;
  private final UserSessionBean userSession;
  private final ProjectPlanPdfRenderer pdfRenderer;

  @GetMapping("/projects/{projectId}/pdf")
  public ResponseEntity<byte[]> downloadProjectPlanPdf(@PathVariable String projectId) {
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

    ProjectVisualDto visual = fetchVisualSafely(parsedId);
    byte[] pdfBytes = pdfRenderer.render(project, visual);
    String filename = buildPdfFilename(project.name());
    ContentDisposition disposition =
        ContentDisposition.attachment().filename(filename, StandardCharsets.UTF_8).build();

    return ResponseEntity.ok()
        .contentType(MediaType.APPLICATION_PDF)
        .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
        .cacheControl(CacheControl.noStore())
        .body(pdfBytes);
  }

  static String buildPdfFilename(String projectName) {
    String base = projectName == null ? "" : projectName.toLowerCase(Locale.ROOT);
    String slug = NON_ALNUM_RUN.matcher(base).replaceAll("-");
    slug = trimHyphens(slug);
    if (slug.length() > MAX_SLUG_LENGTH) {
      slug = trimHyphens(slug.substring(0, MAX_SLUG_LENGTH));
    }
    if (slug.isEmpty()) {
      slug = "project";
    }
    return "shed-plan-" + slug + ".pdf";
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

  private ProjectVisualDto fetchVisualSafely(UUID projectId) {
    try {
      return geminiServiceClient.getProjectVisual(userSession.getToken(), projectId).orElse(null);
    } catch (RemoteServiceException ex) {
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
