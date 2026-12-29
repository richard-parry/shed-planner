package com.shedplanner.jsf.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.shedplanner.jsf.client.RemoteServiceException;
import com.shedplanner.jsf.dto.AiJobStatusDto;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class AiAsyncJobTrackerTest {

  private final AiAsyncJobTracker tracker = new AiAsyncJobTracker();

  @AfterEach
  void tearDown() {
    tracker.shutdown();
  }

  @Test
  void executesJobAsynchronouslyAndEnforcesOwnership() throws InterruptedException {
    UUID projectId = UUID.randomUUID();
    AiJobStatusDto submitted = tracker.submit(projectId, "alice", "visual", () -> "done-payload");

    assertThat(submitted.jobId()).isNotBlank();
    assertThat(submitted.jobType()).isEqualTo("visual");

    // Wrong owner or project cannot view the job
    assertThat(tracker.findForUser(projectId, "bob", submitted.jobId())).isEmpty();
    assertThat(tracker.findForUser(UUID.randomUUID(), "alice", submitted.jobId())).isEmpty();

    AiJobStatusDto finished = awaitCompletion(projectId, "alice", submitted.jobId());
    assertThat(finished.status()).isEqualTo(AiJobStatusDto.STATUS_COMPLETED);
    assertThat(finished.result()).isEqualTo("done-payload");
  }

  @Test
  void capturesRemoteAndUnexpectedErrorsSafely() throws InterruptedException {
    UUID projectId = UUID.randomUUID();
    AiJobStatusDto remoteFail =
        tracker.submit(
            projectId,
            "alice",
            "price-check",
            () -> {
              throw new RemoteServiceException(502, "Upstream Gemini error", null);
            });
    AiJobStatusDto remoteRes = awaitCompletion(projectId, "alice", remoteFail.jobId());
    assertThat(remoteRes.status()).isEqualTo(AiJobStatusDto.STATUS_FAILED);
    assertThat(remoteRes.errorMessage()).isEqualTo("Upstream Gemini error");

    AiJobStatusDto unexpectedFail =
        tracker.submit(
            projectId,
            "alice",
            "coach",
            () -> {
              throw new IllegalStateException("boom");
            });
    AiJobStatusDto unexpectedRes = awaitCompletion(projectId, "alice", unexpectedFail.jobId());
    assertThat(unexpectedRes.status()).isEqualTo(AiJobStatusDto.STATUS_FAILED);
    assertThat(unexpectedRes.errorMessage())
        .isEqualTo("Unable to complete AI request. Please try again.");
  }

  @Test
  void publishesIntermediateProgressWhileRunning() throws InterruptedException {
    UUID projectId = UUID.randomUUID();
    CountDownLatch progressPublished = new CountDownLatch(1);
    CountDownLatch allowFinish = new CountDownLatch(1);

    AiJobStatusDto submitted =
        tracker.submitWithProgress(
            projectId,
            "alice",
            "visual",
            progress -> {
              progress.accept("partial-1-of-4");
              progressPublished.countDown();
              try {
                allowFinish.await(5, TimeUnit.SECONDS);
              } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
              }
              return "final-4-of-4";
            });

    assertThat(progressPublished.await(5, TimeUnit.SECONDS)).isTrue();
    Optional<AiJobStatusDto> running = tracker.findForUser(projectId, "alice", submitted.jobId());
    assertThat(running).isPresent();
    assertThat(running.get().status()).isEqualTo(AiJobStatusDto.STATUS_RUNNING);
    assertThat(running.get().result()).isEqualTo("partial-1-of-4");

    allowFinish.countDown();
    AiJobStatusDto finished = awaitCompletion(projectId, "alice", submitted.jobId());
    assertThat(finished.status()).isEqualTo(AiJobStatusDto.STATUS_COMPLETED);
    assertThat(finished.result()).isEqualTo("final-4-of-4");
  }

  private AiJobStatusDto awaitCompletion(UUID projectId, String user, String jobId)
      throws InterruptedException {
    long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
    while (System.nanoTime() < deadline) {
      Optional<AiJobStatusDto> found = tracker.findForUser(projectId, user, jobId);
      if (found.isPresent() && !AiJobStatusDto.STATUS_RUNNING.equals(found.get().status())) {
        return found.get();
      }
      Thread.sleep(20);
    }
    throw new AssertionError("Async AI job did not finish in time");
  }
}
