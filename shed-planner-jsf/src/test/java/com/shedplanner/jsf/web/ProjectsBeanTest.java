package com.shedplanner.jsf.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.shedplanner.jsf.client.PlannerServiceClient;
import com.shedplanner.jsf.client.RemoteServiceException;
import com.shedplanner.jsf.dto.AuthResponse;
import com.shedplanner.jsf.dto.CreateProjectRequest;
import com.shedplanner.jsf.dto.MaterialItemDto;
import com.shedplanner.jsf.dto.ProjectDetailDto;
import com.shedplanner.jsf.dto.ProjectParameterDto;
import com.shedplanner.jsf.dto.ProjectSummaryDto;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class ProjectsBeanTest {

  private static final UUID PROJECT_ID = UUID.randomUUID();

  private PlannerServiceClient client;
  private UserSessionBean session;
  private FacesNotifier notifier;
  private ProjectsBean bean;

  @BeforeEach
  void setUp() {
    client = mock(PlannerServiceClient.class);
    session = new UserSessionBean("admin");
    notifier = mock(FacesNotifier.class);
    bean = new ProjectsBean(client, session, notifier);
  }

  @Test
  void initRedirectsWhenLoggedOutAndLoadsWhenLoggedIn() {
    assertThat(bean.init()).isEqualTo("/login.xhtml?faces-redirect=true");

    session.login(new AuthResponse("tok", "u1", "alice"));
    ProjectSummaryDto summary =
        new ProjectSummaryDto(
            PROJECT_ID, "Shed", "Desc", Instant.now(), "<svg id='f'/>", "<svg id='s'/>");
    when(client.listProjects("tok")).thenReturn(List.of(summary));

    assertThat(bean.init()).isNull();
    assertThat(bean.getProjects()).containsExactly(summary);
    assertThat(bean.hasSvg("<svg id='f'/>")).isTrue();
    assertThat(bean.hasSvg("not-svg")).isFalse();
    assertThat(bean.hasSvg(null)).isFalse();
    assertThat(bean.toSvgDataUri("<svg id='f'/>")).startsWith("data:image/svg+xml;base64,");
    assertThat(bean.toSvgDataUri("not-svg")).isEmpty();
  }

  @Test
  void initHandlesClientErrorGracefully() {
    session.login(new AuthResponse("tok", "u1", "alice"));
    when(client.listProjects("tok"))
        .thenThrow(new RemoteServiceException(503, "Planner service unavailable", null));

    assertThat(bean.init()).isNull();
    assertThat(bean.getProjects()).isEmpty();
    verify(notifier).addError("Planner service unavailable");
  }

  @Test
  void comparesTwoToThreeProjectsAndHandlesValidationAndErrors() {
    assertThat(bean.compareSelected()).isEqualTo("/login.xhtml?faces-redirect=true");

    session.login(new AuthResponse("tok", "u1", "alice"));
    when(client.listProjects("tok")).thenReturn(List.of());

    bean.setSelectedCompareIds(PROJECT_ID.toString());
    assertThat(bean.compareSelected()).isNull();
    assertThat(bean.isHasComparison()).isFalse();
    verify(notifier).addError("Select 2 or 3 projects to compare");

    UUID id2 = UUID.randomUUID();
    ProjectDetailDto d1 = sampleDetail(PROJECT_ID, "Shed 1", "100.00");
    ProjectDetailDto d2 = sampleDetail(id2, "Shed 2", "150.00");
    when(client.getProject("tok", PROJECT_ID)).thenReturn(d1);
    when(client.getProject("tok", id2)).thenReturn(d2);

    bean.setSelectedCompareIds(PROJECT_ID + "," + id2);
    assertThat(bean.compareSelected()).isNull();
    assertThat(bean.isHasComparison()).isTrue();
    assertThat(bean.getComparedProjects()).hasSize(2);
    assertThat(bean.getComparedProjects().get(0).lowestCost()).isTrue();
    assertThat(bean.getComparedProjects().get(1).lowestCost()).isFalse();

    assertThat(bean.clearComparison()).isNull();
    assertThat(bean.isHasComparison()).isFalse();
    assertThat(bean.getSelectedCompareIds()).isEmpty();

    when(client.getProject("tok", id2)).thenThrow(new RemoteServiceException(404, "Missing", null));
    bean.setSelectedCompareIds(PROJECT_ID + "," + id2);
    bean.compareSelected();
    assertThat(bean.isHasComparison()).isFalse();
    verify(notifier).addError("Missing");
  }

  @Test
  void duplicatesProjectAndHandlesInvalidIdAndErrors() {
    assertThat(bean.duplicateProject()).isEqualTo("/login.xhtml?faces-redirect=true");

    session.login(new AuthResponse("tok", "u1", "alice"));
    when(client.listProjects("tok")).thenReturn(List.of());

    bean.setDuplicateProjectId("not-a-uuid");
    assertThat(bean.duplicateProject()).isNull();
    verify(notifier).addError("Invalid project identifier");

    ProjectDetailDto original = sampleDetail(PROJECT_ID, "My Workshop", "250.00");
    when(client.getProject("tok", PROJECT_ID)).thenReturn(original);
    when(client.createProject(
            org.mockito.ArgumentMatchers.eq("tok"), org.mockito.ArgumentMatchers.any()))
        .thenReturn(original);

    bean.setDuplicateProjectId(PROJECT_ID.toString());
    assertThat(bean.duplicateProject()).isEqualTo("/projects.xhtml?faces-redirect=true");
    ArgumentCaptor<CreateProjectRequest> captor =
        ArgumentCaptor.forClass(CreateProjectRequest.class);
    verify(client).createProject(org.mockito.ArgumentMatchers.eq("tok"), captor.capture());
    assertThat(captor.getValue().name()).isEqualTo("My Workshop (Copy)");
    assertThat(captor.getValue().parameters())
        .containsExactly(new ProjectParameterDto("width", "2.4", "m"));
    verify(notifier).addInfo("Duplicated project as \"My Workshop (Copy)\"");

    when(client.getProject("tok", PROJECT_ID))
        .thenThrow(new RemoteServiceException(500, "Failed", null));
    assertThat(bean.duplicateProject()).isNull();
    verify(notifier).addError("Failed");
  }

  private static ProjectDetailDto sampleDetail(UUID id, String name, String cost) {
    return new ProjectDetailDto(
        id,
        "u1",
        name,
        "Desc",
        Instant.now(),
        "<svg/>",
        "<svg/>",
        List.of(new ProjectParameterDto("width", "2.4", "m")),
        List.of(
            new MaterialItemDto(
                "Timber", BigDecimal.TEN, "m", new BigDecimal(cost), "Merchant", "Wall Framing")),
        List.of(),
        List.of(),
        null,
        null,
        List.of(),
        List.of());
  }
}
