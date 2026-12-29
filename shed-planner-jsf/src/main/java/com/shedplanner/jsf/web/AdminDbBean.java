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

  /**
   * Guards access to the admin database console page before rendering.
   *
   * <p>Invoked as a JSF view action on the database admin view. Redirects unauthenticated users to
   * {@code /login.xhtml} and non-admin users to {@code /projects.xhtml} after adding an error
   * notification via {@code notifier}; returns {@code null} for authenticated administrators.
   *
   * @return Faces redirect outcome when unauthorized, or {@code null} to stay on the page
   */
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

  /**
   * Builds the H2 console authentication bridge URL for the auth service database.
   *
   * <p>Used by the admin DB view to link or submit credentials to the auth microservice's H2
   * console. Resolves the base URL via {@link #resolveConsoleBaseUrl(String, String)} using {@code
   * h2ConsoleProperties.authConsoleBaseUrl()} with fallback to {@code
   * serviceClientProperties.authBaseUrl()}, then appends {@code /h2-console-auth}.
   *
   * @return full URL to the auth service H2 console auth endpoint
   */
  public String getAuthH2AuthUrl() {
    return resolveConsoleBaseUrl(
            h2ConsoleProperties.authConsoleBaseUrl(), serviceClientProperties.authBaseUrl())
        + "/h2-console-auth";
  }

  /**
   * Builds the H2 console authentication bridge URL for the planner service database.
   *
   * <p>Used by the admin DB view to link or submit credentials to the planner microservice's H2
   * console. Resolves the base URL via {@link #resolveConsoleBaseUrl(String, String)} using {@code
   * h2ConsoleProperties.plannerConsoleBaseUrl()} with fallback to {@code
   * serviceClientProperties.plannerBaseUrl()}, then appends {@code /h2-console-auth}.
   *
   * @return full URL to the planner service H2 console auth endpoint
   */
  public String getPlannerH2AuthUrl() {
    return resolveConsoleBaseUrl(
            h2ConsoleProperties.plannerConsoleBaseUrl(), serviceClientProperties.plannerBaseUrl())
        + "/h2-console-auth";
  }

  /**
   * Constructs the H2 JDBC connection string for the auth service database.
   *
   * <p>Displayed in the admin DB console panel so operators can verify or copy the auth database
   * URL. Concatenates {@code JDBC_PREFIX}, {@code h2ConsoleProperties.effectiveDataDir()}, and
   * {@code AUTH_DB_SUFFIX}.
   *
   * @return JDBC file URL for the auth H2 database with {@code AUTO_SERVER=TRUE}
   */
  public String getAuthJdbcUrl() {
    return JDBC_PREFIX + h2ConsoleProperties.effectiveDataDir() + AUTH_DB_SUFFIX;
  }

  /**
   * Constructs the H2 JDBC connection string for the planner service database.
   *
   * <p>Displayed in the admin DB console panel so operators can verify or copy the planner database
   * URL. Concatenates {@code JDBC_PREFIX}, {@code h2ConsoleProperties.effectiveDataDir()}, and
   * {@code PLANNER_DB_SUFFIX}.
   *
   * @return JDBC file URL for the planner H2 database with {@code AUTO_SERVER=TRUE}
   */
  public String getPlannerJdbcUrl() {
    return JDBC_PREFIX + h2ConsoleProperties.effectiveDataDir() + PLANNER_DB_SUFFIX;
  }

  /**
   * Chooses between an explicit console base URL override and the service client base URL.
   *
   * <p>Allows browser-facing H2 console links to differ from internal service URLs (for example
   * behind proxies or Docker port mappings). Trims and strips any trailing slash from {@code
   * overrideUrl} when non-blank; otherwise strips any trailing slash from {@code fallbackUrl}.
   *
   * @param overrideUrl optional configured H2 console base URL override
   * @param fallbackUrl default service base URL used when {@code overrideUrl} is null or blank
   * @return normalized base URL without a trailing slash
   */
  private String resolveConsoleBaseUrl(String overrideUrl, String fallbackUrl) {
    if (overrideUrl != null && !overrideUrl.isBlank()) {
      return stripTrailingSlash(overrideUrl.trim());
    }
    return stripTrailingSlash(fallbackUrl);
  }

  /**
   * Removes a single trailing slash from a URL string if present.
   *
   * <p>Ensures path segments such as {@code /h2-console-auth} can be concatenated cleanly without
   * producing double slashes. Checks {@code url.endsWith("/")} and returns a substring excluding
   * the final character when matched.
   *
   * @param url non-null URL string to normalize
   * @return {@code url} without a trailing {@code /}
   */
  private String stripTrailingSlash(String url) {
    return url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
  }
}
