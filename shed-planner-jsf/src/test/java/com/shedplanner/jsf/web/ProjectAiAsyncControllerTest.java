package com.shedplanner.jsf.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.shedplanner.jsf.client.GeminiServiceClient;
import com.shedplanner.jsf.client.ProjectCoachClient;
import com.shedplanner.jsf.dto.AiJobStatusDto;
import com.shedplanner.jsf.dto.CheckPricesRequest;
import com.shedplanner.jsf.dto.CoachQuestionRequest;
import com.shedplanner.jsf.dto.GenerateVisualRequest;
import com.shedplanner.jsf.dto.ProjectVisualDto;
import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

class ProjectAiAsyncControllerTest {

  private final GeminiServiceClient geminiClient = mock(GeminiServiceClient.class);
  private final ProjectCoachClient coachClient = mock(ProjectCoachClient.class);
  private final UserSessionBean userSession = mock(UserSessionBean.class);
  private final AiAsyncJobTracker tracker = new AiAsyncJobTracker();
  private final ProjectAiAsyncController controller =
      new ProjectAiAsyncController(geminiClient, coachClient, userSession, tracker);

  @AfterEach
  void tearDown() {
    tracker.shutdown();
  }

  @Test
  void rejectsUnauthenticatedAndInvalidRequests() {
    UUID projectId = UUID.randomUUID();
    when(userSession.isLoggedIn()).thenReturn(false);

    assertThat(controller.startVisualGeneration(projectId.toString(), null).getStatusCode())
        .isEqualTo(HttpStatus.UNAUTHORIZED);
    assertThat(controller.startPriceCheck(projectId.toString(), null).getStatusCode())
        .isEqualTo(HttpStatus.UNAUTHORIZED);
    assertThat(controller.startCoachQuestion(projectId.toString(), null).getStatusCode())
        .isEqualTo(HttpStatus.UNAUTHORIZED);
    assertThat(controller.getJobStatus(projectId.toString(), "j1").getStatusCode())
        .isEqualTo(HttpStatus.UNAUTHORIZED);

    when(userSession.isLoggedIn()).thenReturn(true);
    when(userSession.getToken()).thenReturn("tok");
    when(userSession.getUsername()).thenReturn("alice");

    assertThat(controller.startVisualGeneration("bad-id", null).getStatusCode())
        .isEqualTo(HttpStatus.BAD_REQUEST);
    assertThat(
            controller
                .startCoachQuestion(projectId.toString(), new CoachQuestionRequest("   "))
                .getStatusCode())
        .isEqualTo(HttpStatus.BAD_REQUEST);
  }

  @Test
  void submitsAsyncVisualPriceAndCoachJobsAndDeletesCleanly() throws InterruptedException {
    UUID projectId = UUID.randomUUID();
    when(userSession.isLoggedIn()).thenReturn(true);
    when(userSession.getToken()).thenReturn("tok");
    when(userSession.getUsername()).thenReturn("alice");

    ProjectVisualDto visual =
        new ProjectVisualDto(
            projectId, "image/png", "abc", "Garden", "16:9", "gemini", Instant.now());
    when(geminiClient.generateProjectVisual(
            eq("tok"), eq(projectId), any(GenerateVisualRequest.class)))
        .thenReturn(visual);

    ResponseEntity<Object> started =
        controller.startVisualGeneration(
            projectId.toString(), new GenerateVisualRequest("Garden", "16:9"));
    assertThat(started.getStatusCode()).isEqualTo(HttpStatus.ACCEPTED);
    AiJobStatusDto job = (AiJobStatusDto) started.getBody();
    assertThat(job).isNotNull();

    long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
    AiJobStatusDto finalStatus = job;
    while (System.nanoTime() < deadline
        && AiJobStatusDto.STATUS_RUNNING.equals(finalStatus.status())) {
      ResponseEntity<Object> poll = controller.getJobStatus(projectId.toString(), job.jobId());
      finalStatus = (AiJobStatusDto) poll.getBody();
      Thread.sleep(20);
    }
    assertThat(finalStatus.status()).isEqualTo(AiJobStatusDto.STATUS_COMPLETED);
    assertThat(finalStatus.result()).isEqualTo(visual);

    assertThat(
            controller
                .startPriceCheck(projectId.toString(), new CheckPricesRequest("UK"))
                .getStatusCode())
        .isEqualTo(HttpStatus.ACCEPTED);
    assertThat(
            controller
                .startCoachQuestion(projectId.toString(), new CoachQuestionRequest("Hi?"))
                .getStatusCode())
        .isEqualTo(HttpStatus.ACCEPTED);

    assertThat(controller.deleteVisual(projectId.toString()).getStatusCode())
        .isEqualTo(HttpStatus.NO_CONTENT);
    assertThat(controller.deletePriceCheck(projectId.toString()).getStatusCode())
        .isEqualTo(HttpStatus.NO_CONTENT);
    assertThat(controller.clearCoach(projectId.toString()).getStatusCode())
        .isEqualTo(HttpStatus.NO_CONTENT);

    verify(geminiClient).deleteProjectVisual("tok", projectId);
    verify(geminiClient).deleteProjectPriceCheck("tok", projectId);
    verify(coachClient).clearConversation("tok", projectId);
  }
}
