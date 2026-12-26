package com.shedplanner.jsf.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.shedplanner.jsf.client.PlannerServiceClient;
import com.shedplanner.jsf.client.RemoteServiceException;
import com.shedplanner.jsf.dto.AuthResponse;
import com.shedplanner.jsf.dto.ProjectDetailDto;
import com.shedplanner.jsf.dto.ProjectParameterDto;
import com.shedplanner.jsf.dto.ProjectSummaryDto;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ProjectTemplateBeanTest {

  private static final UUID SOURCE_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");

  private PlannerServiceClient client;
  private UserSessionBean session;
  private FacesNotifier notifier;
  private CreateProjectBean createProjectBean;
  private ProjectTemplateBean templateBean;

  @BeforeEach
  void setUp() {
    client = mock(PlannerServiceClient.class);
    session = new UserSessionBean("admin");
    notifier = mock(FacesNotifier.class);
    createProjectBean =
        new CreateProjectBean(
            client, session, notifier, new OpeningsAndRoofForm(), new MaterialsAndFinishForm());
    templateBean = new ProjectTemplateBean(client, session, notifier, createProjectBean);
  }

  @Test
  void listsExistingProjectsLazilyAndHandlesErrors() {
    assertThat(templateBean.getExistingProjects()).isEmpty();
    verifyNoInteractions(client);

    session.login(new AuthResponse("tok", "u1", "alice"));
    ProjectSummaryDto summary =
        new ProjectSummaryDto(SOURCE_ID, "Workshop", "Big shed", Instant.now(), "<svg/>", "<svg/>");
    when(client.listProjects("tok")).thenReturn(List.of(summary));

    assertThat(templateBean.getExistingProjects()).containsExactly(summary);
    assertThat(templateBean.getExistingProjects()).containsExactly(summary);
    verify(client, times(1)).listProjects("tok");

    ProjectTemplateBean failing =
        new ProjectTemplateBean(client, session, notifier, createProjectBean);
    when(client.listProjects("tok"))
        .thenThrow(new RemoteServiceException(503, "Service down", null));
    assertThat(failing.getExistingProjects()).isEmpty();
    verify(notifier).addError("Service down");
  }

  @Test
  void loadsParametersFromSelectedProjectResetsWhenBlankAndHandlesErrors() {
    // Logged out does nothing
    templateBean.loadFromExistingProject();
    verifyNoInteractions(client);

    session.login(new AuthResponse("tok", "u1", "alice"));
    createProjectBean.setName("New Copy");
    createProjectBean.setDescription("Copied shed");

    // Valid source project populates parameters without touching name/description
    ProjectDetailDto detail =
        new ProjectDetailDto(
            SOURCE_ID,
            "u1",
            "Original Shed",
            "Original desc",
            Instant.now(),
            "<svg/>",
            "<svg/>",
            List.of(
                new ProjectParameterDto("width", "3.0", "m"),
                new ProjectParameterDto("length", "4.0", "m"),
                new ProjectParameterDto("base_material", "Ground Screws", ""),
                new ProjectParameterDto("roof_type", "Apex Roof", ""),
                new ProjectParameterDto("uk_planning_check", "true", ""),
                new ProjectParameterDto("uk_planning_boundary", "within_2m", "")),
            List.of(),
            List.of(),
            List.of(),
            null,
            null,
            List.of(),
            List.of());
    when(client.getProject("tok", SOURCE_ID)).thenReturn(detail);

    templateBean.setSourceProjectId(" " + SOURCE_ID + " ");
    templateBean.loadFromExistingProject();
    assertThat(createProjectBean.getName()).isEqualTo("New Copy");
    assertThat(createProjectBean.getDescription()).isEqualTo("Copied shed");
    assertThat(createProjectBean.getWidthMeters()).isEqualTo("3.0");
    assertThat(createProjectBean.getLengthMeters()).isEqualTo("4.0");
    assertThat(createProjectBean.getBaseMaterial()).isEqualTo("Ground Screws");
    assertThat(createProjectBean.getRoofType()).isEqualTo("Apex Roof");
    assertThat(createProjectBean.isCheckUkPlanningPermission()).isTrue();
    assertThat(createProjectBean.getUkPlanningBoundary()).isEqualTo("within_2m");

    // Blank resets back to defaults
    templateBean.setSourceProjectId("");
    templateBean.loadFromExistingProject();
    assertThat(createProjectBean.getWidthMeters()).isEmpty();
    assertThat(createProjectBean.getBaseMaterial())
        .isEqualTo(CreateProjectBean.DEFAULT_BASE_MATERIAL);
    assertThat(createProjectBean.isCheckUkPlanningPermission()).isFalse();

    // Invalid UUID notifies error
    templateBean.setSourceProjectId("not-a-uuid");
    templateBean.loadFromExistingProject();
    verify(notifier).addError("Invalid project identifier");

    // Remote error notifies error
    templateBean.setSourceProjectId(SOURCE_ID.toString());
    when(client.getProject("tok", SOURCE_ID))
        .thenThrow(new RemoteServiceException(404, "Project not found", null));
    templateBean.loadFromExistingProject();
    verify(notifier).addError("Project not found");
  }
}
