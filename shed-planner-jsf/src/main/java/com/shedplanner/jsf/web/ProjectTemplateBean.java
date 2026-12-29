package com.shedplanner.jsf.web;

import com.shedplanner.jsf.client.PlannerServiceClient;
import com.shedplanner.jsf.client.RemoteServiceException;
import com.shedplanner.jsf.dto.ProjectDetailDto;
import com.shedplanner.jsf.dto.ProjectSummaryDto;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.Setter;
import org.springframework.stereotype.Component;
import org.springframework.web.context.annotation.RequestScope;

@Component("projectTemplateBean")
@RequestScope
@RequiredArgsConstructor
public class ProjectTemplateBean {

  private final PlannerServiceClient plannerServiceClient;
  private final UserSessionBean userSession;
  private final FacesNotifier notifier;
  private final CreateProjectBean createProjectBean;

  @Getter @Setter private String sourceProjectId = "";
  private List<ProjectSummaryDto> existingProjects;

  /**
   * Returns an unmodifiable list of the user's existing projects for use as template sources.
   *
   * <p>Returns an empty list if not logged in. Otherwise lazily fetches and caches the project
   * summaries in {@code existingProjects} for the request scope via {@code
   * PlannerServiceClient.listProjects}, falling back to an empty list and reporting an error via
   * {@code FacesNotifier} on {@code RemoteServiceException}.
   *
   * @return unmodifiable list of existing project summaries
   */
  public List<ProjectSummaryDto> getExistingProjects() {
    if (!userSession.isLoggedIn()) {
      return List.of();
    }
    if (existingProjects == null) {
      try {
        existingProjects = List.copyOf(plannerServiceClient.listProjects(userSession.getToken()));
      } catch (RemoteServiceException ex) {
        existingProjects = List.of();
        notifier.addError(ex.getMessage());
      }
    }
    return Collections.unmodifiableList(existingProjects);
  }

  /**
   * Applies the parameters of a selected existing project onto {@code CreateProjectBean}, or resets
   * to defaults.
   *
   * <p>Returns immediately if unauthenticated. When {@code sourceProjectId} is null or blank, calls
   * {@code createProjectBean.resetParametersToDefaults()}. Otherwise parses {@code sourceProjectId}
   * as a UUID (reporting an invalid-identifier error if malformed), fetches the full {@code
   * ProjectDetailDto} from {@code PlannerServiceClient.getProject}, and applies its parameters to
   * {@code createProjectBean}, notifying on {@code RemoteServiceException}.
   */
  public void loadFromExistingProject() {
    if (!userSession.isLoggedIn()) {
      return;
    }
    if (sourceProjectId == null || sourceProjectId.isBlank()) {
      createProjectBean.resetParametersToDefaults();
      return;
    }
    UUID selectedId;
    try {
      selectedId = UUID.fromString(sourceProjectId.trim());
    } catch (IllegalArgumentException ex) {
      notifier.addError("Invalid project identifier");
      return;
    }
    try {
      ProjectDetailDto source = plannerServiceClient.getProject(userSession.getToken(), selectedId);
      createProjectBean.applyParameters(source.parameters());
    } catch (RemoteServiceException ex) {
      notifier.addError(ex.getMessage());
    }
  }
}
