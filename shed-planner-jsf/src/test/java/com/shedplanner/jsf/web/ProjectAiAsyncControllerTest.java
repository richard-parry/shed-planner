package com.shedplanner.jsf.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.shedplanner.jsf.client.GeminiServiceClient;
import com.shedplanner.jsf.client.ProjectCoachClient;
import com.shedplanner.jsf.dto.AiJobStatusDto;
import com.shedplanner.jsf.dto.CheckPricesRequest;
import com.shedplanner.jsf.dto.CoachQuestionRequest;
import com.shedplanner.jsf.dto.GeminiKeyStatusDto;
import com.shedplanner.jsf.dto.GenerateVisualRequest;
import com.shedplanner.jsf.dto.GenerateVisualViewRequest;
import com.shedplanner.jsf.dto.ProjectVisualDto;
import com.shedplanner.jsf.dto.ProjectVisualViewDto;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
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

  @Test
  void runsFourSequentialLocalAiRequestsWithSharedSeed() throws InterruptedException {
    UUID projectId = UUID.fromString("22222222-2222-2222-2222-222222222222");
    int expectedSeed = VisualGallerySupport.deterministicSeedForProject(projectId);
    when(userSession.isLoggedIn()).thenReturn(true);
    when(userSession.getToken()).thenReturn("tok");
    when(userSession.getUsername()).thenReturn("alice");
    when(geminiClient.getKeyStatus("tok"))
        .thenReturn(
            new GeminiKeyStatusDto(
                false, "", null, true, "flux.1-dev-ggml", "gemma-3-4b-it", "AUTO"));

    ProjectVisualDto step1 = visualWithViews(projectId, 1);
    ProjectVisualDto step2 = visualWithViews(projectId, 2);
    ProjectVisualDto step3 = visualWithViews(projectId, 3);
    ProjectVisualDto step4 = visualWithViews(projectId, 4);

    GenerateVisualViewRequest r1 =
        new GenerateVisualViewRequest("Garden", "16:9", expectedSeed, true);
    GenerateVisualViewRequest r2 =
        new GenerateVisualViewRequest("Garden", "16:9", expectedSeed, false);
    when(geminiClient.generateProjectVisualView("tok", projectId, "exterior_front_angle", r1))
        .thenReturn(step1);
    when(geminiClient.generateProjectVisualView("tok", projectId, "exterior_rear_side", r2))
        .thenReturn(step2);
    when(geminiClient.generateProjectVisualView("tok", projectId, "interior_from_door", r2))
        .thenReturn(step3);
    when(geminiClient.generateProjectVisualView("tok", projectId, "interior_toward_door", r2))
        .thenReturn(step4);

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
      finalStatus =
          (AiJobStatusDto) controller.getJobStatus(projectId.toString(), job.jobId()).getBody();
      Thread.sleep(20);
    }
    assertThat(finalStatus.status()).isEqualTo(AiJobStatusDto.STATUS_COMPLETED);
    assertThat(finalStatus.result()).isEqualTo(step4);

    InOrder order = inOrder(geminiClient);
    order
        .verify(geminiClient)
        .generateProjectVisualView("tok", projectId, "exterior_front_angle", r1);
    order
        .verify(geminiClient)
        .generateProjectVisualView("tok", projectId, "exterior_rear_side", r2);
    order
        .verify(geminiClient)
        .generateProjectVisualView("tok", projectId, "interior_from_door", r2);
    order
        .verify(geminiClient)
        .generateProjectVisualView("tok", projectId, "interior_toward_door", r2);
    verify(geminiClient, never())
        .generateProjectVisual(eq("tok"), eq(projectId), any(GenerateVisualRequest.class));
  }

  @Test
  void forwardsProviderOverrideForAsyncVisualAndCoachJobs() throws InterruptedException {
    UUID projectId = UUID.fromString("22222222-2222-2222-2222-222222222222");
    when(userSession.isLoggedIn()).thenReturn(true);
    when(userSession.getToken()).thenReturn("tok");
    when(userSession.getUsername()).thenReturn("alice");

    GenerateVisualRequest gemVisualReq = new GenerateVisualRequest("Garden", "16:9", "GEMINI");
    when(geminiClient.generateProjectVisual("tok", projectId, gemVisualReq))
        .thenReturn(visualWithViews(projectId, 1));
    ResponseEntity<Object> visualResp =
        controller.startVisualGeneration(projectId.toString(), gemVisualReq);
    AiJobStatusDto visualJob = (AiJobStatusDto) visualResp.getBody();
    long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
    while (System.nanoTime() < deadline
        && AiJobStatusDto.STATUS_RUNNING.equals(visualJob.status())) {
      visualJob =
          (AiJobStatusDto)
              controller.getJobStatus(projectId.toString(), visualJob.jobId()).getBody();
      Thread.sleep(20);
    }
    assertThat(visualJob.status()).isEqualTo(AiJobStatusDto.STATUS_COMPLETED);
    verify(geminiClient).generateProjectVisual("tok", projectId, gemVisualReq);

    CoachQuestionRequest coachReq = new CoachQuestionRequest("Which screws?", "LOCALAI");
    ResponseEntity<Object> coachResp =
        controller.startCoachQuestion(projectId.toString(), coachReq);
    AiJobStatusDto coachJob = (AiJobStatusDto) coachResp.getBody();
    deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
    while (System.nanoTime() < deadline
        && AiJobStatusDto.STATUS_RUNNING.equals(coachJob.status())) {
      coachJob =
          (AiJobStatusDto)
              controller.getJobStatus(projectId.toString(), coachJob.jobId()).getBody();
      Thread.sleep(20);
    }
    assertThat(coachJob.status()).isEqualTo(AiJobStatusDto.STATUS_COMPLETED);
    verify(coachClient).askQuestion("tok", projectId, coachReq);
  }

  private ProjectVisualDto visualWithViews(UUID projectId, int count) {
    List<ProjectVisualViewDto> views =
        VisualGallerySupport.VISUAL_VIEW_KEYS.subList(0, count).stream()
            .map(
                key ->
                    new ProjectVisualViewDto(
                        key,
                        key,
                        key.startsWith("interior") ? "INTERIOR" : "EXTERIOR",
                        "image/png",
                        "img=="))
            .toList();
    return new ProjectVisualDto(
        projectId, "image/png", "img==", "Garden", "16:9", "flux.1-dev-ggml", Instant.now(), views);
  }
}
