package com.shedplanner.jsf.web;

import com.shedplanner.jsf.config.H2ConsoleProperties;
import com.shedplanner.jsf.config.ServiceClientProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.context.annotation.RequestScope;

@Component("adminDbBean")
@RequestScope
@RequiredArgsConstructor
public class AdminDbBean {

  private static final String JDBC_PREFIX = "jdbc:h2:file:";
  private static final String AUTH_DB_SUFFIX = "/shed-planner-auth-db;AUTO_SERVER=TRUE";
  private static final String PLANNER_DB_SUFFIX = "/shed-planner-service-db;AUTO_SERVER=TRUE";

  private final UserSessionBean userSession;
  private final ServiceClientProperties serviceClientProperties;
  private final H2ConsoleProperties h2ConsoleProperties;
  private final FacesNotifier notifier;

  public String init() {
    if (!userSession.isLoggedIn()) {
      return "/login.xhtml?faces-redirect=true";
    }
    if (!userSession.isAdmin()) {
      notifier.addError("Administrator access required");
      return "/projects.xhtml?faces-redirect=true";
    }
    return null;
  }

  public String getAuthH2AuthUrl() {
    return resolveConsoleBaseUrl(
            h2ConsoleProperties.authConsoleBaseUrl(), serviceClientProperties.authBaseUrl())
        + "/h2-console-auth";
  }

  public String getPlannerH2AuthUrl() {
    return resolveConsoleBaseUrl(
            h2ConsoleProperties.plannerConsoleBaseUrl(), serviceClientProperties.plannerBaseUrl())
        + "/h2-console-auth";
  }

  public String getAuthJdbcUrl() {
    return JDBC_PREFIX + h2ConsoleProperties.effectiveDataDir() + AUTH_DB_SUFFIX;
  }

  public String getPlannerJdbcUrl() {
    return JDBC_PREFIX + h2ConsoleProperties.effectiveDataDir() + PLANNER_DB_SUFFIX;
  }

  private String resolveConsoleBaseUrl(String overrideUrl, String fallbackUrl) {
    if (overrideUrl != null && !overrideUrl.isBlank()) {
      return stripTrailingSlash(overrideUrl.trim());
    }
    return stripTrailingSlash(fallbackUrl);
  }

  private String stripTrailingSlash(String url) {
    return url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
  }
}
