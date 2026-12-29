package com.shedplanner.jsf.web;

import com.shedplanner.jsf.client.GeminiServiceClient;
import com.shedplanner.jsf.client.PlannerServiceClient;
import com.shedplanner.jsf.client.ProjectAiAdvisorClient;
import com.shedplanner.jsf.client.ProjectCoachClient;
import com.shedplanner.jsf.client.RemoteServiceException;
import com.shedplanner.jsf.dto.ProjectDetailDto;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;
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
  private final ProjectAiAdvisorClient advisorClient;
  private final ProjectCoachClient coachClient;
  private final UserSessionBean userSession;
  private final ProjectPlanPdfRenderer pdfRenderer;

  /**
   * Streams a generated PDF build plan for the specified project as an HTTP attachment download.
   *
   * <p>Verifies that the current user session is authenticated (redirecting to login otherwise) and
   * parses {@code projectId} as a UUID, returning {@code 400 Bad Request} when invalid. Fetches the
   * project details via {@code PlannerServiceClient} (mapping remote errors to HTTP statuses),
   * optionally retrieves any stored concept visual without failing on errors, renders the PDF bytes
   * with {@code ProjectPlanPdfRenderer}, and returns the payload with {@code application/pdf}, a
   * sanitized UTF-8 attachment filename, and {@code Cache-Control: no-store}.
   *
   * @param projectId raw project UUID path variable from the request URL
   * @return HTTP response containing the PDF bytes, a redirect to login, or an error status
   */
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

    String token = userSession.getToken();
    ProjectPlanAiSections aiSections =
        new ProjectPlanAiSections(
            fetchSafely(() -> geminiServiceClient.getProjectVisual(token, parsedId)),
            fetchSafely(() -> advisorClient.getDesignAudit(token, parsedId)),
            fetchSafely(() -> geminiServiceClient.getProjectPriceCheck(token, parsedId)),
            fetchSafely(() -> advisorClient.getMaterialSubstitutions(token, parsedId)),
            fetchSafely(() -> advisorClient.getPlanningExplainer(token, parsedId)),
            fetchSafely(() -> advisorClient.getWeekendSchedule(token, parsedId)),
            fetchSafely(() -> coachClient.getConversation(token, parsedId)));
    byte[] pdfBytes = pdfRenderer.render(project, aiSections);
    String filename = buildPdfFilename(project.name());
    ContentDisposition disposition =
        ContentDisposition.attachment().filename(filename, StandardCharsets.UTF_8).build();

    return ResponseEntity.ok()
        .contentType(MediaType.APPLICATION_PDF)
        .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
        .cacheControl(CacheControl.noStore())
        .body(pdfBytes);
  }

  /**
   * Builds a sanitized attachment filename for the downloaded project plan PDF.
   *
   * <p>Lowercases {@code projectName} using {@code Locale.ROOT}, replaces runs of non-alphanumeric
   * characters with single hyphens, trims leading/trailing hyphens, caps the slug at 60 characters
   * (re-trimming any trailing hyphen), and falls back to {@code "project"} if the result is empty
   * before formatting {@code "shed-plan-<slug>.pdf"}.
   *
   * @param projectName project title used to derive the filename slug; may be {@code null}
   * @return sanitized PDF filename ending in {@code .pdf}
   */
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

  /**
   * Removes leading and trailing {@code '-'} characters from a filename slug.
   *
   * <p>Advances {@code start} past leading hyphens and decrements {@code end} past trailing
   * hyphens, returning the bounded substring without regex allocation.
   *
   * @param value non-null slug string to trim
   * @return substring with leading and trailing hyphens removed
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
   * Parses a raw project identifier string into a {@code UUID}, returning {@code null} if invalid.
   *
   * <p>Rejects {@code null} or blank inputs immediately, then trims and delegates to {@code
   * UUID.fromString}, catching {@code IllegalArgumentException} to signal malformed identifiers.
   *
   * @param raw raw string representation of a UUID
   * @return parsed {@code UUID}, or {@code null} if blank or malformed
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
   * Fetches the project's concept visual for PDF embedding without failing the download on errors.
   *
   * <p>Calls {@code GeminiServiceClient.getProjectVisual} with the active session token, unwrapping
   * the optional result or returning {@code null} if absent or if a {@code RemoteServiceException}
   * occurs.
   *
   * @param projectId parsed project UUID whose visual should be retrieved
   * @return concept visual DTO if available, or {@code null} when absent or unreachable
   */
  private <T> T fetchSafely(Supplier<Optional<T>> call) {
    try {
      return call.get().orElse(null);
    } catch (RemoteServiceException ex) {
      return null;
    }
  }

  /**
   * Translates a backend {@code RemoteServiceException} into an appropriate HTTP PDF response.
   *
   * <p>Maps HTTP {@code 401} to a login redirect, {@code 403} to Forbidden, {@code 404} to Not
   * Found, and any other status code to {@code 503 Service Unavailable}.
   *
   * @param ex exception thrown by the upstream planner service client
   * @return HTTP error or redirect response corresponding to the remote status code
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
   * Builds a {@code 302 Found} redirect response pointing to the JSF login page.
   *
   * <p>Used when an unauthenticated user or an expired token ({@code 401}) attempts to download a
   * project PDF.
   *
   * @return redirect response with {@code Location: /login.xhtml}
   */
  private ResponseEntity<byte[]> redirectToLogin() {
    return ResponseEntity.status(HttpStatus.FOUND).location(LOGIN_URI).build();
  }
}
