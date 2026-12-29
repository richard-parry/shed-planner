package com.shedplanner.jsf.web;

import com.shedplanner.jsf.client.PlannerServiceClient;
import com.shedplanner.jsf.client.RemoteServiceException;
import com.shedplanner.jsf.dto.CreateProjectRequest;
import com.shedplanner.jsf.dto.ProjectDetailDto;
import com.shedplanner.jsf.dto.ProjectParameterDto;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

/** Helpers for loading and updating existing shed projects from CreateProjectBean. */
final class ProjectEditSupport {

  private static final String LOGIN_REDIRECT = "/login.xhtml?faces-redirect=true";
  private static final String PROJECTS_REDIRECT = "/projects.xhtml?faces-redirect=true";
  private static final String INVALID_PROJECT_ID = "Invalid project identifier";

  private ProjectEditSupport() {}

  /**
   * Checks whether an edit-mode project identifier was provided. Used to distinguish between
   * creating a new project and editing an existing one in the project wizard.
   *
   * <p>Returns {@code true} when {@code editId} is non-null and not blank.
   *
   * @param editId raw edit project ID parameter
   * @return {@code true} if {@code editId} contains a non-whitespace identifier
   */
  static boolean hasEditId(String editId) {
    return editId != null && !editId.isBlank();
  }

  /**
   * Initializes the create/edit project page by verifying authentication and, when editing, loading
   * the existing project into the form bean. Called during JSF pre-render view initialization.
   *
   * <p>Redirects to login if unauthenticated, returns {@code null} (stay on page) when {@link
   * #hasEditId(String)} is {@code false}, validates {@code editId} as a UUID (redirecting to the
   * projects page on error), and fetches {@code client.getProject} to pass to {@code populator},
   * notifying and redirecting to projects if the remote call throws {@code RemoteServiceException}.
   *
   * @param client planner REST client used to fetch the existing project
   * @param userSession active user session supplying auth state and bearer token
   * @param notifier Faces message notifier for validation and remote errors
   * @param editId optional project ID string indicating edit mode
   * @param populator callback that populates wizard fields from the loaded {@code ProjectDetailDto}
   * @return redirect outcome string, or {@code null} to remain on the current view
   */
  static String initPage(
      PlannerServiceClient client,
      UserSessionBean userSession,
      FacesNotifier notifier,
      String editId,
      Consumer<ProjectDetailDto> populator) {
    if (!userSession.isLoggedIn()) {
      return LOGIN_REDIRECT;
    }
    if (!hasEditId(editId)) {
      return null;
    }
    UUID parsedId = parseUuidOrNotify(editId, notifier);
    if (parsedId == null) {
      return PROJECTS_REDIRECT;
    }
    try {
      ProjectDetailDto existing = client.getProject(userSession.getToken(), parsedId);
      populator.accept(existing);
      return null;
    } catch (RemoteServiceException ex) {
      notifier.addError(ex.getMessage());
      return PROJECTS_REDIRECT;
    }
  }

  /**
   * Creates a new project or updates an existing project depending on whether {@code editId} is
   * present. Called when the user submits the shed planner wizard form.
   *
   * <p>Delegates to {@code ShedFormOptions.submitProject} when {@link #hasEditId(String)} is {@code
   * false}. In edit mode, checks session login and parses {@code editId} as a UUID, calls {@code
   * client.updateProject} with a {@code CreateProjectRequest}, adds info notifications for the
   * updated project name and enabled UK planning headline, and redirects to the project plan page
   * (or notifies and returns {@code null} on {@code RemoteServiceException}).
   *
   * @param client planner REST client used to create or update the project
   * @param userSession active user session supplying auth state and bearer token
   * @param notifier Faces message notifier for feedback and error messages
   * @param editId optional existing project ID string; blank triggers project creation
   * @param name project name entered by the user
   * @param description project description entered by the user
   * @param parameters list of shed configuration parameters
   * @return JSF navigation outcome string, or {@code null} to stay on the form on error
   */
  static String saveProject(
      PlannerServiceClient client,
      UserSessionBean userSession,
      FacesNotifier notifier,
      String editId,
      String name,
      String description,
      List<ProjectParameterDto> parameters) {
    if (!hasEditId(editId)) {
      return ShedFormOptions.submitProject(
          client, userSession, notifier, name, description, parameters);
    }
    if (!userSession.isLoggedIn()) {
      notifier.addError("Please log in to update a project");
      return LOGIN_REDIRECT;
    }
    UUID parsedId = parseUuidOrNotify(editId, notifier);
    if (parsedId == null) {
      return PROJECTS_REDIRECT;
    }
    try {
      ProjectDetailDto updated =
          client.updateProject(
              userSession.getToken(),
              parsedId,
              new CreateProjectRequest(name, description, parameters));
      notifier.addInfo("Project updated: " + updated.name());
      if (updated.ukPlanningAssessment() != null && updated.ukPlanningAssessment().enabled()) {
        notifier.addInfo("UK Planning Check: " + updated.ukPlanningAssessment().headline());
      }
      return "/project-plan.xhtml?id=" + parsedId + "&faces-redirect=true";
    } catch (RemoteServiceException ex) {
      notifier.addError(ex.getMessage());
      return null;
    }
  }

  /**
   * Parses a raw project identifier into a {@link UUID} and emits a Faces error message if invalid.
   * Used by {@link #initPage} and {@link #saveProject} to validate edit identifiers uniformly.
   *
   * <p>Checks for null or blank input and parses the trimmed value via {@link
   * UUID#fromString(String)}, calling {@code notifier.addError} with {@link #INVALID_PROJECT_ID}
   * and returning {@code null} on failure.
   *
   * @param rawId raw project identifier string
   * @param notifier Faces notifier used to report invalid identifiers
   * @return parsed {@link UUID}, or {@code null} when missing or malformed
   */
  private static UUID parseUuidOrNotify(String rawId, FacesNotifier notifier) {
    if (rawId == null || rawId.isBlank()) {
      notifier.addError(INVALID_PROJECT_ID);
      return null;
    }
    try {
      return UUID.fromString(rawId.trim());
    } catch (IllegalArgumentException ex) {
      notifier.addError(INVALID_PROJECT_ID);
      return null;
    }
  }
}
