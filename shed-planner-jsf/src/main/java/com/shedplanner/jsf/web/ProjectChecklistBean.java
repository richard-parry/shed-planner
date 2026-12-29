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

  /**
   * Returns the active project identifier for checklist operations. Used by JSF bindings when
   * rendering or submitting checklist item updates.
   *
   * <p>Returns the request-scoped {@code projectId} field if it is non-null and non-blank, and
   * otherwise falls back to {@code projectPlanBean.getProjectId()}.
   *
   * @return resolved project ID string, or {@code null} if neither source provides one
   */
  public String getProjectId() {
    if (projectId != null && !projectId.isBlank()) {
      return projectId;
    }
    return projectPlanBean.getProjectId();
  }

  /**
   * Persists a completion state toggle for the currently bound {@code itemKey} on the project's DIY
   * build checklist. Invoked as a JSF action when the user checks or unchecks a checklist step.
   *
   * <p>Validates that the user is logged in and that the resolved project ID is a valid {@link
   * UUID}, skips remote calls if {@code itemKey} is blank, and calls {@code
   * plannerServiceClient.updateChecklistItem} with the trimmed key and {@code completed} flag,
   * caching the returned {@code DiyChecklistDto} in {@code updatedChecklist} or reporting errors
   * via {@code notifier}.
   */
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

  /**
   * Returns a human-readable summary of DIY checklist completion progress for the UI header. Used
   * on the project plan page to display completed versus total checklist items.
   *
   * <p>Resolves the most recent checklist via {@link #resolveActiveChecklist()} and formats it
   * through {@code PlanInstructionParser.checklistProgressSummary}.
   *
   * @return formatted checklist progress summary string
   */
  public String getProgressSummary() {
    return PlanInstructionParser.checklistProgressSummary(resolveActiveChecklist());
  }

  /**
   * Resolves the current {@code DiyChecklistDto} to use for rendering progress after a toggle or
   * initial page load. Ensures the UI reflects an in-request update immediately without reloading
   * the full project.
   *
   * <p>Returns {@code updatedChecklist} if a toggle succeeded during this request; otherwise reads
   * {@code diyChecklist()} from {@code projectPlanBean.getProject()}, or returns {@code null} if no
   * project is loaded.
   *
   * @return active {@code DiyChecklistDto}, or {@code null} if unavailable
   */
  private DiyChecklistDto resolveActiveChecklist() {
    if (updatedChecklist != null) {
      return updatedChecklist;
    }
    if (projectPlanBean.getProject() == null) {
      return null;
    }
    return projectPlanBean.getProject().diyChecklist();
  }

  /**
   * Parses the resolved project identifier string into a {@link UUID}. Used internally before
   * issuing checklist update requests to the planner service.
   *
   * <p>Fetches {@link #getProjectId()}, checks for null or blank input, and trims before calling
   * {@link UUID#fromString(String)}, returning {@code null} on {@link IllegalArgumentException}.
   *
   * @return parsed {@link UUID}, or {@code null} if missing or malformed
   */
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
