package com.shedplanner.jsf.web;

import com.shedplanner.jsf.client.PlannerServiceClient;
import com.shedplanner.jsf.client.RemoteServiceException;
import com.shedplanner.jsf.dto.MaterialItemDto;
import com.shedplanner.jsf.dto.ProjectDetailDto;
import com.shedplanner.jsf.dto.StageDiagramDto;
import java.math.BigDecimal;
import java.util.List;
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

  public boolean hasSvg(String svg) {
    return SvgDataUriHelper.isSvgContent(svg);
  }

  public String toSvgDataUri(String svg) {
    return SvgDataUriHelper.toDataUri(svg);
  }

  public boolean isSvgDiagram(StageDiagramDto diagram) {
    if (diagram == null || diagram.format() == null || diagram.contentRef() == null) {
      return false;
    }
    String fmt = diagram.format().trim();
    return ("SVG".equals(fmt) || "svg".equals(fmt))
        && SvgDataUriHelper.isSvgContent(diagram.contentRef());
  }

  public String toSvgDataUri(StageDiagramDto diagram) {
    if (!isSvgDiagram(diagram)) {
      return "";
    }
    return SvgDataUriHelper.toDataUri(diagram.contentRef());
  }

  public List<InstructionLine> parseInstructions(String instructions) {
    if (instructions == null || instructions.isBlank()) {
      return List.of();
    }
    return instructions
        .lines()
        .map(String::trim)
        .filter(line -> !line.isEmpty())
        .map(this::toInstructionLine)
        .toList();
  }

  private InstructionLine toInstructionLine(String line) {
    if (line.endsWith(":") && line.length() <= 40) {
      return new InstructionLine("HEADING", line);
    }
    if (line.startsWith("- ")) {
      return new InstructionLine("BULLET", line.substring(2).trim());
    }
    int dotSpace = line.indexOf(". ");
    if (dotSpace > 0 && line.substring(0, dotSpace).chars().allMatch(Character::isDigit)) {
      return new InstructionLine("STEP", line);
    }
    return new InstructionLine("PARAGRAPH", line);
  }

  public record InstructionLine(String type, String text) {}
}
