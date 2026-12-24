package com.shedplanner.jsf.web;

import com.shedplanner.jsf.client.PlannerServiceClient;
import com.shedplanner.jsf.client.RemoteServiceException;
import com.shedplanner.jsf.dto.DiyChecklistDto;
import com.shedplanner.jsf.dto.UpdateChecklistItemRequest;
import java.util.UUID;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.Setter;
import org.springframework.stereotype.Component;
import org.springframework.web.context.annotation.RequestScope;

@Component("projectChecklistBean")
@RequestScope
@RequiredArgsConstructor
public class ProjectChecklistBean {

  private final PlannerServiceClient plannerServiceClient;
  private final UserSessionBean userSession;
  private final FacesNotifier notifier;
  private final ProjectPlanBean projectPlanBean;

  @Setter private String projectId;
  @Getter @Setter private String itemKey = "";
  @Getter @Setter private boolean completed;

  private DiyChecklistDto updatedChecklist;

  public String getProjectId() {
    if (projectId != null && !projectId.isBlank()) {
      return projectId;
    }
    return projectPlanBean.getProjectId();
  }

  public void toggleItem() {
    if (!userSession.isLoggedIn()) {
      notifier.addError("Please log in to update checklist progress");
      return;
    }
    UUID parsedId = parseProjectIdOrNull();
    if (parsedId == null) {
      notifier.addError("Invalid project identifier");
      return;
    }
    if (itemKey == null || itemKey.isBlank()) {
      return;
    }
    try {
      updatedChecklist =
          plannerServiceClient.updateChecklistItem(
              userSession.getToken(),
              parsedId,
              new UpdateChecklistItemRequest(itemKey.trim(), completed));
    } catch (RemoteServiceException ex) {
      notifier.addError(ex.getMessage());
    }
  }

  public String getProgressSummary() {
    return PlanInstructionParser.checklistProgressSummary(resolveActiveChecklist());
  }

  private DiyChecklistDto resolveActiveChecklist() {
    if (updatedChecklist != null) {
      return updatedChecklist;
    }
    if (projectPlanBean.getProject() == null) {
      return null;
    }
    return projectPlanBean.getProject().diyChecklist();
  }

  private UUID parseProjectIdOrNull() {
    String raw = getProjectId();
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
