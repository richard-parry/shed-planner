package com.shedplanner.jsf.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.shedplanner.jsf.client.PlannerServiceClient;
import com.shedplanner.jsf.client.RemoteServiceException;
import com.shedplanner.jsf.dto.AuthResponse;
import com.shedplanner.jsf.dto.ChecklistItemDto;
import com.shedplanner.jsf.dto.DiyChecklistDto;
import com.shedplanner.jsf.dto.ProjectDetailDto;
import com.shedplanner.jsf.dto.UpdateChecklistItemRequest;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ProjectChecklistBeanTest {

  private static final UUID PROJECT_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");

  private PlannerServiceClient client;
  private UserSessionBean session;
  private FacesNotifier notifier;
  private ProjectPlanBean projectPlanBean;
  private ProjectChecklistBean bean;

  @BeforeEach
  void setUp() {
    client = mock(PlannerServiceClient.class);
    session = new UserSessionBean("admin");
    notifier = mock(FacesNotifier.class);
    projectPlanBean = mock(ProjectPlanBean.class);
    bean = new ProjectChecklistBean(client, session, notifier, projectPlanBean);
  }

  @Test
  void resolvesProjectIdWithFallbackAndComputesProgressSummary() {
    when(projectPlanBean.getProjectId()).thenReturn(PROJECT_ID.toString());
    assertThat(bean.getProjectId()).isEqualTo(PROJECT_ID.toString());
    assertThat(bean.getProgressSummary()).isEmpty();

    bean.setProjectId("custom-id");
    assertThat(bean.getProjectId()).isEqualTo("custom-id");

    ProjectDetailDto emptyChecklistProject =
        detailWith(new DiyChecklistDto(List.of(), List.of(), List.of(), List.of()));
    when(projectPlanBean.getProject()).thenReturn(emptyChecklistProject);
    assertThat(bean.getProgressSummary()).isEmpty();

    ProjectDetailDto partialChecklistProject =
        detailWith(
            new DiyChecklistDto(
                List.of(
                    new ChecklistItemDto("ppe_eyes_ears", "PPE", "Glasses", "Wear", true, true)),
                List.of(new ChecklistItemDto("base_diagonals", "Base", "Diag", "5mm", true, false)),
                List.of(new ChecklistItemDto("roof_drip", "Roof", "Drip", "Edge", true, false)),
                List.of(new ChecklistItemDto("cost_bags", "Cost", "Bags", "Bulk", false, true))));
    when(projectPlanBean.getProject()).thenReturn(partialChecklistProject);
    assertThat(bean.getProgressSummary()).isEqualTo("2 / 4 completed");
  }

  @Test
  void toggleItemGuardsAuthProjectIdAndBlankKey() {
    bean.toggleItem();
    verify(notifier).addError("Please log in to update checklist progress");
    verifyNoInteractions(client);

    session.login(new AuthResponse("tok", "u1", "alice"));
    bean.setProjectId("");
    when(projectPlanBean.getProjectId()).thenReturn(null);
    bean.toggleItem();
    verify(notifier).addError("Invalid project identifier");

    bean.setProjectId("not-a-uuid");
    bean.toggleItem();
    verifyNoInteractions(client);

    bean.setProjectId(PROJECT_ID.toString());
    bean.setItemKey("   ");
    bean.toggleItem();
    verifyNoInteractions(client);
  }

  @Test
  void toggleItemPersistsChangeUpdatesProgressAndHandlesErrors() {
    session.login(new AuthResponse("tok", "u1", "alice"));
    bean.setProjectId(PROJECT_ID.toString());
    bean.setItemKey(" ppe_eyes_ears ");
    bean.setCompleted(true);

    DiyChecklistDto updated =
        new DiyChecklistDto(
            List.of(new ChecklistItemDto("ppe_eyes_ears", "PPE", "Glasses", "Wear", true, true)),
            List.of(new ChecklistItemDto("base_diagonals", "Base", "Diag", "5mm", true, false)),
            List.of(),
            List.of());
    when(client.updateChecklistItem(
            "tok", PROJECT_ID, new UpdateChecklistItemRequest("ppe_eyes_ears", true)))
        .thenReturn(updated);

    bean.toggleItem();
    assertThat(bean.getProgressSummary()).isEqualTo("1 / 2 completed");

    when(client.updateChecklistItem(
            "tok", PROJECT_ID, new UpdateChecklistItemRequest("ppe_eyes_ears", false)))
        .thenThrow(new RemoteServiceException(503, "Service down", null));
    bean.setCompleted(false);
    bean.toggleItem();
    verify(notifier).addError("Service down");
  }

  private ProjectDetailDto detailWith(DiyChecklistDto checklist) {
    return new ProjectDetailDto(
        PROJECT_ID,
        "u1",
        "Shed",
        "Desc",
        Instant.now(),
        "<svg/>",
        "<svg/>",
        List.of(),
        List.of(),
        List.of(),
        List.of(),
        null,
        checklist,
        List.of(),
        List.of());
  }
}
