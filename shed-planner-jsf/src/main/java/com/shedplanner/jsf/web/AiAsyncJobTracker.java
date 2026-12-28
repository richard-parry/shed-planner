package com.shedplanner.jsf.web;

import com.shedplanner.jsf.client.RemoteServiceException;
import com.shedplanner.jsf.dto.AiJobStatusDto;
import jakarta.annotation.PreDestroy;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Tracks asynchronous AI jobs on a bounded daemon thread pool so HTTP requests return immediately
 * without blocking the browser.
 */
@Component
@SuppressWarnings("PMD.DoNotUseThreads")
public class AiAsyncJobTracker {

  private static final Logger LOGGER = LoggerFactory.getLogger(AiAsyncJobTracker.class);
  private static final Duration JOB_RETENTION = Duration.ofMinutes(10);
  private static final int MAX_JOBS = 200;
  private static final int WORKER_THREADS = 4;
  private static final AtomicInteger THREAD_COUNTER = new AtomicInteger(1);

  private final ExecutorService executor =
      Executors.newFixedThreadPool(
          WORKER_THREADS,
          runnable -> {
            Thread thread =
                new Thread(runnable, "shed-ai-async-" + THREAD_COUNTER.getAndIncrement());
            thread.setDaemon(true);
            return thread;
          });

  private final Map<String, TrackedJob> jobs = new ConcurrentHashMap<>();

  public AiJobStatusDto submit(
      UUID projectId, String ownerUsername, String jobType, Supplier<Object> task) {
    evictExpired();
    String jobId = UUID.randomUUID().toString();
    TrackedJob tracked = new TrackedJob(jobId, projectId, ownerUsername, jobType, Instant.now());
    jobs.put(jobId, tracked);

    executor.execute(() -> executeJob(tracked, task));
    return tracked.toDto();
  }

  public Optional<AiJobStatusDto> findForUser(UUID projectId, String ownerUsername, String jobId) {
    if (jobId == null || jobId.isBlank()) {
      return Optional.empty();
    }
    TrackedJob tracked = jobs.get(jobId.trim());
    if (tracked == null
        || !tracked.projectId.equals(projectId)
        || !tracked.ownerUsername.equals(ownerUsername)) {
      return Optional.empty();
    }
    return Optional.of(tracked.toDto());
  }

  private void executeJob(TrackedJob tracked, Supplier<Object> task) {
    try {
      Object result = task.get();
      tracked.state.set(new JobState(AiJobStatusDto.STATUS_COMPLETED, result, null));
    } catch (RemoteServiceException ex) {
      LOGGER.warn(
          "Async AI job {} ({}) failed with HTTP {}: {}",
          sanitize(tracked.jobId),
          sanitize(tracked.jobType),
          ex.getStatusCode(),
          sanitize(ex.getMessage()));
      String msg =
          ex.getMessage() == null || ex.getMessage().isBlank()
              ? "AI request failed"
              : ex.getMessage();
      tracked.state.set(new JobState(AiJobStatusDto.STATUS_FAILED, null, msg));
    } catch (RuntimeException ex) {
      LOGGER.warn(
          "Async AI job {} ({}) failed unexpectedly: {}",
          sanitize(tracked.jobId),
          sanitize(tracked.jobType),
          sanitize(ex.getMessage()));
      tracked.state.set(
          new JobState(
              AiJobStatusDto.STATUS_FAILED,
              null,
              "Unable to complete AI request. Please try again."));
    }
  }

  private void evictExpired() {
    Instant cutoff = Instant.now().minus(JOB_RETENTION);
    jobs.entrySet()
        .removeIf(
            entry -> {
              TrackedJob job = entry.getValue();
              boolean done = !AiJobStatusDto.STATUS_RUNNING.equals(job.state.get().status());
              return done && job.createdAt.isBefore(cutoff);
            });
    if (jobs.size() > MAX_JOBS) {
      jobs.entrySet()
          .removeIf(
              entry ->
                  !AiJobStatusDto.STATUS_RUNNING.equals(entry.getValue().state.get().status()));
    }
  }

  @PreDestroy
  void shutdown() {
    executor.shutdownNow();
  }

  private static String sanitize(String value) {
    return value == null ? "" : value.replace("\r", " ").replace("\n", " ");
  }

  private record JobState(String status, Object result, String errorMessage) {}

  private static final class TrackedJob {
    final String jobId;
    final UUID projectId;
    final String ownerUsername;
    final String jobType;
    final Instant createdAt;
    final AtomicReference<JobState> state =
        new AtomicReference<>(new JobState(AiJobStatusDto.STATUS_RUNNING, null, null));

    TrackedJob(
        String jobId, UUID projectId, String ownerUsername, String jobType, Instant createdAt) {
      this.jobId = jobId;
      this.projectId = projectId;
      this.ownerUsername = ownerUsername;
      this.jobType = jobType;
      this.createdAt = createdAt;
    }

    AiJobStatusDto toDto() {
      JobState current = state.get();
      return new AiJobStatusDto(
          jobId, jobType, current.status(), current.result(), current.errorMessage());
    }
  }
}
