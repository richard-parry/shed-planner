package com.shedplanner.jsf.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.shedplanner.jsf.client.PlannerServiceClient;
import com.shedplanner.jsf.client.RemoteServiceException;
import com.shedplanner.jsf.dto.AuthResponse;
import com.shedplanner.jsf.dto.ProjectSummaryDto;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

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
}
