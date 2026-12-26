package com.shedplanner.jsf.web;

import com.shedplanner.jsf.client.PlannerServiceClient;
import com.shedplanner.jsf.client.RemoteServiceException;
import com.shedplanner.jsf.dto.CreateProjectRequest;
import com.shedplanner.jsf.dto.ProjectDetailDto;
import com.shedplanner.jsf.dto.ProjectSummaryDto;
import com.shedplanner.jsf.web.ProjectComparisonSupport.ComparedProject;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.Setter;
import org.springframework.stereotype.Component;
import org.springframework.web.context.annotation.RequestScope;

@Component("projectsBean")
@RequestScope
@RequiredArgsConstructor
public class ProjectsBean {

  private static final int MIN_COMPARE_PROJECTS = 2;
  private static final int MAX_COMPARE_PROJECTS = 3;
  private static final String LOGIN_REDIRECT = "/login.xhtml?faces-redirect=true";

  private final PlannerServiceClient plannerServiceClient;
  private final UserSessionBean userSession;
  private final FacesNotifier notifier;

  private List<ProjectSummaryDto> projects = List.of();
  private List<ComparedProject> comparedProjects = List.of();

  @Getter @Setter private String selectedCompareIds = "";
  @Getter @Setter private String duplicateProjectId = "";

  public List<ProjectSummaryDto> getProjects() {
    return Collections.unmodifiableList(projects);
  }

  public List<ComparedProject> getComparedProjects() {
    return Collections.unmodifiableList(comparedProjects);
  }

  public boolean isHasComparison() {
    return !comparedProjects.isEmpty();
  }

  public String init() {
    if (!userSession.isLoggedIn()) {
      return LOGIN_REDIRECT;
    }
    loadProjects();
    return null;
  }

  public String compareSelected() {
    if (!userSession.isLoggedIn()) {
      return LOGIN_REDIRECT;
    }
    List<UUID> ids = ProjectComparisonSupport.parseSelectedIds(selectedCompareIds);
    if (ids.size() < MIN_COMPARE_PROJECTS || ids.size() > MAX_COMPARE_PROJECTS) {
      notifier.addError("Select 2 or 3 projects to compare");
      comparedProjects = List.of();
      loadProjects();
      return null;
    }
    try {
      List<ProjectDetailDto> details = new ArrayList<>(ids.size());
      for (UUID id : ids) {
        details.add(plannerServiceClient.getProject(userSession.getToken(), id));
      }
      comparedProjects = ProjectComparisonSupport.buildComparison(details);
    } catch (RemoteServiceException ex) {
      comparedProjects = List.of();
      notifier.addError(ex.getMessage());
    }
    loadProjects();
    return null;
  }

  public String clearComparison() {
    selectedCompareIds = "";
    comparedProjects = List.of();
    if (userSession.isLoggedIn()) {
      loadProjects();
    }
    return null;
  }

  public String duplicateProject() {
    if (!userSession.isLoggedIn()) {
      return LOGIN_REDIRECT;
    }
    UUID parsedId = parseUuidOrNull(duplicateProjectId);
    if (parsedId == null) {
      notifier.addError("Invalid project identifier");
      loadProjects();
      return null;
    }
    try {
      ProjectDetailDto original = plannerServiceClient.getProject(userSession.getToken(), parsedId);
      String copyName = ProjectComparisonSupport.buildDuplicateName(original.name());
      String copyDesc =
          original.description() == null || original.description().isBlank()
              ? "Copy of " + original.name()
              : original.description();
      plannerServiceClient.createProject(
          userSession.getToken(),
          new CreateProjectRequest(copyName, copyDesc, original.parameters()));
      notifier.addInfo("Duplicated project as \"" + copyName + "\"");
      return "/projects.xhtml?faces-redirect=true";
    } catch (RemoteServiceException ex) {
      notifier.addError(ex.getMessage());
      loadProjects();
      return null;
    }
  }

  public boolean hasSvg(String svg) {
    return SvgDataUriHelper.isSvgContent(svg);
  }

  public String toSvgDataUri(String svg) {
    return SvgDataUriHelper.toDataUri(svg);
  }

  private void loadProjects() {
    try {
      projects = plannerServiceClient.listProjects(userSession.getToken());
    } catch (RemoteServiceException ex) {
      projects = List.of();
      notifier.addError(ex.getMessage());
    }
  }

  private static UUID parseUuidOrNull(String raw) {
    if (raw == null || raw.isBlank()) {
      return null;
    }
    try {
      return UUID.fromString(raw.trim());
    } catch (IllegalArgumentException ex) {
      return null;
    }
  }
}
