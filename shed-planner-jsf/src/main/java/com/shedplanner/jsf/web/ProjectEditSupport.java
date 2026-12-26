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

  static boolean hasEditId(String editId) {
    return editId != null && !editId.isBlank();
  }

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
