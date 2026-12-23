package com.shedplanner.jsf.web;

import com.shedplanner.jsf.config.ServiceClientProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.context.annotation.RequestScope;

@Component("adminDbBean")
@RequestScope
@RequiredArgsConstructor
public class AdminDbBean {

  private static final String AUTH_JDBC_URL =
      "jdbc:h2:file:./data/shed-planner-auth-db;AUTO_SERVER=TRUE";
  private static final String PLANNER_JDBC_URL =
      "jdbc:h2:file:./data/shed-planner-service-db;AUTO_SERVER=TRUE";

  private final UserSessionBean userSession;
  private final ServiceClientProperties serviceClientProperties;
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
    return stripTrailingSlash(serviceClientProperties.authBaseUrl()) + "/h2-console-auth";
  }

  public String getPlannerH2AuthUrl() {
    return stripTrailingSlash(serviceClientProperties.plannerBaseUrl()) + "/h2-console-auth";
  }

  public String getAuthJdbcUrl() {
    return AUTH_JDBC_URL;
  }

  public String getPlannerJdbcUrl() {
    return PLANNER_JDBC_URL;
  }

  private String stripTrailingSlash(String url) {
    return url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
  }
}
