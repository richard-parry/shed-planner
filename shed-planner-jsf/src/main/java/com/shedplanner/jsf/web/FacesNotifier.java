package com.shedplanner.jsf.web;

public interface FacesNotifier {

  /**
   * Publishes an error notification message for display in the current or redirected JSF view.
   *
   * <p>Used by backing beans when validation fails or remote service calls return an error.
   *
   * <p>Implementation: implementations emit a JSF error-severity message (and typically enable
   * flash-scope message retention across redirects).
   *
   * @param summary human-readable error summary text
   */
  void addError(String summary);

  /**
   * Publishes an informational notification message for display in the current or redirected JSF
   * view.
   *
   * <p>Used by backing beans to confirm successful actions such as saving settings or deleting
   * keys.
   *
   * <p>Implementation: implementations emit a JSF info-severity message (and typically retain it in
   * flash scope across redirects).
   *
   * @param summary human-readable informational summary text
   */
  void addInfo(String summary);

  /**
   * Expires an HTTP cookie in the active servlet response.
   *
   * <p>Used during logout or session cleanup to instruct the client browser to delete a cookie.
   *
   * <p>Implementation: implementations write an expired {@code Set-Cookie} header matching the
   * specified cookie {@code name} and {@code path} when a servlet response is available.
   *
   * @param name cookie name to expire
   * @param path cookie path scope that must match the original cookie
   */
  void clearCookie(String name, String path);
}
