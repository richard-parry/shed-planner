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

  public String getProjectId() {
    return projectId != null && !projectId.isBlank() ? projectId : projectPlanBean.getProjectId();
  }

  public boolean isGeminiKeyConfigured() {
    if (!userSession.isLoggedIn()) {
      return false;
    }
    if (keyStatus == null) {
      try {
        keyStatus = geminiServiceClient.getKeyStatus(userSession.getToken());
      } catch (RemoteServiceException ex) {
        keyStatus = new GeminiKeyStatusDto(false, "", null, false, "");
      }
    }
    return keyStatus.configured();
  }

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

  public boolean isHasPriceCheck() {
    return getPriceCheck() != null;
  }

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

  public boolean hasValidSourceUrl(String url) {
    if (url == null || url.isBlank()) {
      return false;
    }
    String lower = url.trim().toLowerCase(Locale.ROOT);
    return lower.startsWith("https://") || lower.startsWith("http://");
  }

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

  private String sanitize(String value) {
    return value.replace("\r", " ").replace("\n", " ");
  }
}
