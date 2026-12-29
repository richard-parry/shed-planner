package com.shedplanner.jsf.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.shedplanner.jsf.client.ProjectAiAdvisorClient;
import com.shedplanner.jsf.client.RemoteServiceException;
import com.shedplanner.jsf.dto.AiJobStatusDto;
import com.shedplanner.jsf.dto.DesignAuditRequest;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

class ProjectAiAdvisorAsyncControllerTest {

  private static final UUID PROJECT_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");

  private ProjectAiAdvisorClient advisorClient;
  private UserSessionBean userSession;
  private AiAsyncJobTracker jobTracker;
  private ProjectAiAdvisorAsyncController controller;

  @BeforeEach
  void setUp() {
    advisorClient = mock(ProjectAiAdvisorClient.class);
    userSession = mock(UserSessionBean.class);
    jobTracker = mock(AiAsyncJobTracker.class);
    controller = new ProjectAiAdvisorAsyncController(advisorClient, userSession, jobTracker);
  }

  @Test
  void submitsAsyncJobsAndHandlesDeletesAndValidation() {
    when(userSession.isLoggedIn()).thenReturn(false);
    assertThat(controller.startDesignAudit(PROJECT_ID.toString(), null).getStatusCode())
        .isEqualTo(HttpStatus.UNAUTHORIZED);

    when(userSession.isLoggedIn()).thenReturn(true);
    when(userSession.getToken()).thenReturn("tok");
    when(userSession.getUsername()).thenReturn("alice");
    assertThat(controller.startDesignAudit("bad-id", null).getStatusCode())
        .isEqualTo(HttpStatus.BAD_REQUEST);

    AiJobStatusDto job =
        new AiJobStatusDto("j1", "design-audit", AiJobStatusDto.STATUS_RUNNING, null, null);
    when(jobTracker.submit(eq(PROJECT_ID), eq("alice"), any(), any())).thenReturn(job);

    ResponseEntity<Object> auditResp = controller.startDesignAudit(PROJECT_ID.toString(), null);
    assertThat(auditResp.getStatusCode()).isEqualTo(HttpStatus.ACCEPTED);
    assertThat(
            controller
                .startDesignAudit(PROJECT_ID.toString(), new DesignAuditRequest("LOCALAI"))
                .getStatusCode())
        .isEqualTo(HttpStatus.ACCEPTED);
    assertThat(controller.startSubstitutions(PROJECT_ID.toString(), null).getStatusCode())
        .isEqualTo(HttpStatus.ACCEPTED);
    assertThat(controller.startSchedule(PROJECT_ID.toString(), null).getStatusCode())
        .isEqualTo(HttpStatus.ACCEPTED);
    assertThat(controller.startPlanningExplainer(PROJECT_ID.toString(), null).getStatusCode())
        .isEqualTo(HttpStatus.ACCEPTED);

    assertThat(controller.deleteDesignAudit(PROJECT_ID.toString()).getStatusCode())
        .isEqualTo(HttpStatus.NO_CONTENT);
    verify(advisorClient).deleteDesignAudit("tok", PROJECT_ID);

    org.mockito.Mockito.doThrow(new RemoteServiceException(502, "Failed", null))
        .when(advisorClient)
        .deleteWeekendSchedule("tok", PROJECT_ID);
    assertThat(controller.deleteSchedule(PROJECT_ID.toString()).getStatusCode())
        .isEqualTo(HttpStatus.BAD_GATEWAY);
  }
}
