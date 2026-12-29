package com.shedplanner.jsf.web;

import com.shedplanner.jsf.client.GeminiServiceClient;
import com.shedplanner.jsf.client.RemoteServiceException;
import com.shedplanner.jsf.dto.CheckPricesRequest;
import com.shedplanner.jsf.dto.GeminiKeyStatusDto;
import com.shedplanner.jsf.dto.ProjectPriceCheckDto;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.Setter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.context.annotation.RequestScope;

@Component("projectPriceCheckBean")
@RequestScope
@RequiredArgsConstructor
public class ProjectPriceCheckBean {

  private static final Logger LOGGER = LoggerFactory.getLogger(ProjectPriceCheckBean.class);
  private static final String LOGIN_REDIRECT = "/login.xhtml?faces-redirect=true";
  private static final String PROJECTS_REDIRECT = "/projects.xhtml?faces-redirect=true";
  private static final String DEFAULT_REGION = "UK";
  private static final int PRICE_SCALE = 2;

  private final GeminiServiceClient geminiServiceClient;
  private final UserSessionBean userSession;
  private final FacesNotifier notifier;
  private final ProjectPlanBean projectPlanBean;

  @Setter private String projectId;
  @Getter @Setter private String region = DEFAULT_REGION;

  private GeminiKeyStatusDto keyStatus;
  private boolean priceCheckLoaded;
  private Optional<ProjectPriceCheckDto> priceCheck = Optional.empty();

  /**
   * Returns the active project identifier for price-check actions and queries.
   *
   * <p>Uses the bean's explicitly bound {@code projectId} when non-null and non-blank, falling back
   * to {@code projectPlanBean.getProjectId()} when rendered inside the project plan view.
   *
   * @return raw project ID string, or {@code null} if neither source provides one
   */
  public String getProjectId() {
    return projectId != null && !projectId.isBlank() ? projectId : projectPlanBean.getProjectId();
  }

  /**
   * Checks whether the authenticated user has a Gemini API key configured for live price checks.
   *
   * <p>Returns {@code false} if the user is not logged in. Otherwise lazily fetches and caches
   * {@code GeminiKeyStatusDto} for the current request via {@code
   * GeminiServiceClient.getKeyStatus}, falling back to {@code AiProviderUiSupport.EMPTY_STATUS} on
   * {@code RemoteServiceException}, and returns {@code keyStatus.configured()}.
   *
   * @return {@code true} if the user is logged in and has a configured Gemini key
   */
  public boolean isGeminiKeyConfigured() {
    if (!userSession.isLoggedIn()) {
      return false;
    }
    if (keyStatus == null) {
      try {
        keyStatus = geminiServiceClient.getKeyStatus(userSession.getToken());
      } catch (RemoteServiceException ex) {
        keyStatus = AiProviderUiSupport.EMPTY_STATUS;
      }
    }
    return keyStatus.configured();
  }

  /**
   * Lazily loads and returns the latest stored live price check for the current project.
   *
   * <p>On first invocation within the request scope ({@code !priceCheckLoaded}), marks the state
   * loaded, parses {@code getProjectId()} into a UUID, and if the user is logged in and the UUID is
   * valid, queries {@code GeminiServiceClient.getProjectPriceCheck} (falling back to empty on
   * {@code RemoteServiceException}).
   *
   * @return cached price check DTO, or {@code null} if none exists or loading failed
   */
  public ProjectPriceCheckDto getPriceCheck() {
    if (!priceCheckLoaded) {
      priceCheckLoaded = true;
      UUID parsedId = VisualGallerySupport.parseProjectIdOrNull(getProjectId());
      if (userSession.isLoggedIn() && parsedId != null) {
        try {
          priceCheck = geminiServiceClient.getProjectPriceCheck(userSession.getToken(), parsedId);
        } catch (RemoteServiceException ex) {
          priceCheck = Optional.empty();
        }
      }
    }
    return priceCheck.orElse(null);
  }

  /**
   * Indicates whether a live price check result is available for the current project.
   *
   * <p>Evaluates {@code getPriceCheck() != null}, triggering lazy loading if not yet performed.
   *
   * @return {@code true} if a price check DTO was loaded
   */
  public boolean isHasPriceCheck() {
    return getPriceCheck() != null;
  }

  /**
   * Formats a monetary difference as a signed GBP currency string (e.g., {@code "+£12.50"}).
   *
   * <p>Returns {@code "£0.00"} for {@code null} or zero values after scaling to 2 decimal places
   * with {@code RoundingMode.HALF_UP}; prefixes positive values with {@code "+£"} and negative
   * values with {@code "-£"} followed by the absolute plain decimal string.
   *
   * @param value price difference amount; may be {@code null}
   * @return formatted signed GBP string
   */
  public String formatSignedGbp(BigDecimal value) {
    if (value == null) {
      return "£0.00";
    }
    BigDecimal scaled = value.setScale(PRICE_SCALE, RoundingMode.HALF_UP);
    int cmp = scaled.compareTo(BigDecimal.ZERO);
    if (cmp > 0) {
      return "+£" + scaled.toPlainString();
    }
    if (cmp < 0) {
      return "-£" + scaled.abs().toPlainString();
    }
    return "£0.00";
  }

  /**
   * Returns the CSS class name corresponding to the sign of a price difference.
   *
   * <p>Compares {@code value} against {@code BigDecimal.ZERO}: returns {@code "price-diff-up"} when
   * positive, {@code "price-diff-down"} when negative, and {@code "price-diff-even"} when {@code
   * null} or zero.
   *
   * @param value price difference amount; may be {@code null}
   * @return CSS class name for styling price deltas
   */
  public String differenceCssClass(BigDecimal value) {
    if (value == null) {
      return "price-diff-even";
    }
    int cmp = value.compareTo(BigDecimal.ZERO);
    if (cmp > 0) {
      return "price-diff-up";
    }
    if (cmp < 0) {
      return "price-diff-down";
    }
    return "price-diff-even";
  }

  /**
   * Validates that a supplier source URL uses an HTTP or HTTPS scheme before rendering it as a
   * link.
   *
   * <p>Rejects {@code null} or blank strings, trims whitespace, lowercases using {@code
   * Locale.ROOT}, and checks for a prefix of {@code "https://"} or {@code "http://"}.
   *
   * @param url candidate source URL from a price check item
   * @return {@code true} if {@code url} is a non-blank HTTP or HTTPS URL
   */
  public boolean hasValidSourceUrl(String url) {
    if (url == null || url.isBlank()) {
      return false;
    }
    String lower = url.trim().toLowerCase(Locale.ROOT);
    return lower.startsWith("https://") || lower.startsWith("http://");
  }

  /**
   * Triggers a live UK price check via Gemini for the current project and redirects back to the
   * plan page.
   *
   * <p>Redirects to login if unauthenticated, or to the projects list with an error message if
   * {@code getProjectId()} is not a valid UUID. Otherwise trims {@code region} (defaulting to
   * {@code "UK"}), calls {@code GeminiServiceClient.runProjectPriceCheck}, displays an info
   * notification naming the model used (falling back to {@code "Gemini"}), or logs a sanitized
   * warning and adds an error notice on {@code RemoteServiceException}.
   *
   * @return JSF navigation outcome redirecting to the project plan, login, or projects page
   */
  public String runPriceCheck() {
    if (!userSession.isLoggedIn()) {
      return LOGIN_REDIRECT;
    }
    UUID parsedId = VisualGallerySupport.parseProjectIdOrNull(getProjectId());
    if (parsedId == null) {
      notifier.addError("Invalid project identifier");
      return PROJECTS_REDIRECT;
    }
    String redirectTarget = "/project-plan.xhtml?id=" + parsedId + "&faces-redirect=true";
    try {
      String cleanRegion =
          Optional.ofNullable(region)
              .map(String::trim)
              .filter(s -> !s.isEmpty())
              .orElse(DEFAULT_REGION);
      ProjectPriceCheckDto result =
          geminiServiceClient.runProjectPriceCheck(
              userSession.getToken(), parsedId, new CheckPricesRequest(cleanRegion));
      String modelLabel =
          Optional.ofNullable(result)
              .map(ProjectPriceCheckDto::modelName)
              .map(String::trim)
              .filter(s -> !s.isEmpty())
              .orElse("Gemini");
      notifier.addInfo("Live UK prices updated with " + modelLabel);
    } catch (RemoteServiceException ex) {
      String message = Objects.toString(ex.getMessage(), "");
      LOGGER.warn(
          "Live price check failed for project {} (HTTP {}): {}",
          sanitize(parsedId.toString()),
          ex.getStatusCode(),
          sanitize(message));
      notifier.addError(ex.getMessage());
    }
    return redirectTarget;
  }

  /**
   * Deletes the stored live price check for the current project and redirects back to the plan
   * page.
   *
   * <p>Redirects to login if unauthenticated, or to the projects list with an error message if the
   * project ID is invalid. Calls {@code GeminiServiceClient.deleteProjectPriceCheck}, resets the
   * cached {@code priceCheck} to empty with {@code priceCheckLoaded = true}, notifies the user, or
   * logs a sanitized warning and adds an error notice on {@code RemoteServiceException}.
   *
   * @return JSF navigation outcome redirecting to the project plan, login, or projects page
   */
  public String deletePriceCheck() {
    if (!userSession.isLoggedIn()) {
      return LOGIN_REDIRECT;
    }
    UUID parsedId = VisualGallerySupport.parseProjectIdOrNull(getProjectId());
    if (parsedId == null) {
      notifier.addError("Invalid project identifier");
      return PROJECTS_REDIRECT;
    }
    String redirectTarget = "/project-plan.xhtml?id=" + parsedId + "&faces-redirect=true";
    try {
      geminiServiceClient.deleteProjectPriceCheck(userSession.getToken(), parsedId);
      priceCheck = Optional.empty();
      priceCheckLoaded = true;
      notifier.addInfo("Live price check cleared");
    } catch (RemoteServiceException ex) {
      String message = Objects.toString(ex.getMessage(), "");
      LOGGER.warn(
          "Live price check deletion failed for project {} (HTTP {}): {}",
          sanitize(parsedId.toString()),
          ex.getStatusCode(),
          sanitize(message));
      notifier.addError(ex.getMessage());
    }
    return redirectTarget;
  }

  /**
   * Strips carriage returns and newlines from log values to prevent log injection.
   *
   * <p>Replaces {@code "\r"} and {@code "\n"} characters with single spaces.
   *
   * @param value non-null string to sanitize for structured logging
   * @return single-line sanitized string
   */
  private String sanitize(String value) {
    return value.replace("\r", " ").replace("\n", " ");
  }
}
