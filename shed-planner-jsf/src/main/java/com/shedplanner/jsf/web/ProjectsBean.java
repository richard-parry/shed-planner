package com.shedplanner.jsf.web;

import com.shedplanner.jsf.client.PlannerServiceClient;
import com.shedplanner.jsf.client.RemoteServiceException;
import com.shedplanner.jsf.dto.ProjectSummaryDto;
import java.util.Collections;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.context.annotation.RequestScope;

@Component("projectsBean")
@RequestScope
@RequiredArgsConstructor
public class ProjectsBean {

  private final PlannerServiceClient plannerServiceClient;
  private final UserSessionBean userSession;
  private final FacesNotifier notifier;

  private List<ProjectSummaryDto> projects = List.of();

  public List<ProjectSummaryDto> getProjects() {
    return Collections.unmodifiableList(projects);
  }

  public String init() {
    if (!userSession.isLoggedIn()) {
      return "/login.xhtml?faces-redirect=true";
    }
    loadProjects();
    return null;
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
}
