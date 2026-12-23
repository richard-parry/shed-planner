package com.shedplanner.jsf.web;

import com.shedplanner.jsf.client.PlannerServiceClient;
import com.shedplanner.jsf.client.RemoteServiceException;
import com.shedplanner.jsf.dto.MaterialItemDto;
import com.shedplanner.jsf.dto.ProjectDetailDto;
import com.shedplanner.jsf.dto.StageDiagramDto;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Objects;
import java.util.UUID;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.Setter;
import org.springframework.stereotype.Component;
import org.springframework.web.context.annotation.RequestScope;

@Component("projectPlanBean")
@RequestScope
@RequiredArgsConstructor
public class ProjectPlanBean {

  private final PlannerServiceClient plannerServiceClient;
  private final UserSessionBean userSession;
  private final FacesNotifier notifier;

  @Getter @Setter private String projectId;
  @Getter private ProjectDetailDto project;

  public String init() {
    if (!userSession.isLoggedIn()) {
      return "/login.xhtml?faces-redirect=true";
    }
    if (projectId == null || projectId.isBlank()) {
      notifier.addError("No project selected");
      return "/projects.xhtml?faces-redirect=true";
    }
    UUID parsedId;
    try {
      parsedId = UUID.fromString(projectId.trim());
    } catch (IllegalArgumentException ex) {
      notifier.addError("Invalid project identifier");
      return "/projects.xhtml?faces-redirect=true";
    }
    try {
      project = plannerServiceClient.getProject(userSession.getToken(), parsedId);
      return null;
    } catch (RemoteServiceException ex) {
      notifier.addError(ex.getMessage());
      return "/projects.xhtml?faces-redirect=true";
    }
  }

  public BigDecimal getTotalEstimatedCost() {
    if (project == null) {
      return BigDecimal.ZERO;
    }
    return project.materials().stream()
        .map(MaterialItemDto::estimatedCost)
        .filter(Objects::nonNull)
        .reduce(BigDecimal.ZERO, BigDecimal::add);
  }

  public boolean isSvgDiagram(StageDiagramDto diagram) {
    if (diagram == null || diagram.format() == null || diagram.contentRef() == null) {
      return false;
    }
    String fmt = diagram.format().trim();
    return ("SVG".equals(fmt) || "svg".equals(fmt))
        && diagram.contentRef().trim().startsWith("<svg");
  }

  public String toSvgDataUri(StageDiagramDto diagram) {
    if (!isSvgDiagram(diagram)) {
      return "";
    }
    String encoded =
        Base64.getEncoder()
            .encodeToString(diagram.contentRef().trim().getBytes(StandardCharsets.UTF_8));
    return "data:image/svg+xml;base64," + encoded;
  }
}
