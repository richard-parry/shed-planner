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
import java.util.function.Consumer;
import java.util.function.Function;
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

  /**
   * Submits an asynchronous AI task for background execution and returns its initial status.
   *
   * <p>Used by AI controller/bean endpoints so long-running text or image generation does not block
   * the HTTP request thread. Evicts expired entries via {@link #evictExpired()}, generates a random
   * {@link UUID} job identifier, stores a running {@link TrackedJob} in {@code jobs}, schedules
   * {@link #executeJob(TrackedJob, Supplier)} on the daemon {@code executor}, and returns the
   * initial {@link AiJobStatusDto}.
   *
   * @param projectId identifier of the project owning the AI job
   * @param ownerUsername authenticated username allowed to poll this job
   * @param jobType logical job kind (e.g., guidance or render)
   * @param task supplier executing the remote AI operation
   * @return initial {@link AiJobStatusDto} with status {@code RUNNING}
   */
  public AiJobStatusDto submit(
      UUID projectId, String ownerUsername, String jobType, Supplier<Object> task) {
    return submitWithProgress(projectId, ownerUsername, jobType, progress -> task.get());
  }

  /**
   * Submits an asynchronous AI task that can publish intermediate progress payloads while running.
   *
   * @param projectId identifier of the project owning the AI job
   * @param ownerUsername authenticated username allowed to poll this job
   * @param jobType logical job kind
   * @param task function receiving a progress consumer and returning the final result payload
   * @return initial {@link AiJobStatusDto} with status {@code RUNNING}
   */
  public AiJobStatusDto submitWithProgress(
      UUID projectId,
      String ownerUsername,
      String jobType,
      Function<Consumer<Object>, Object> task) {
    evictExpired();
    String jobId = UUID.randomUUID().toString();
    TrackedJob tracked = new TrackedJob(jobId, projectId, ownerUsername, jobType, Instant.now());
    jobs.put(jobId, tracked);

    Consumer<Object> progressConsumer =
        partialResult ->
            tracked.state.set(new JobState(AiJobStatusDto.STATUS_RUNNING, partialResult, null));
    executor.execute(() -> executeJob(tracked, () -> task.apply(progressConsumer)));
    return tracked.toDto();
  }

  /**
   * Looks up the current status of an asynchronous AI job scoped to a project and user.
   *
   * <p>Called by polling requests from the UI to retrieve progress or results. Returns {@link
   * Optional#empty()} when {@code jobId} is null/blank, unknown, or belongs to a different {@code
   * projectId} or {@code ownerUsername}; otherwise converts the {@link TrackedJob} via {@code
   * toDto()}.
   *
   * @param projectId identifier of the project associated with the job
   * @param ownerUsername username of the requesting user
   * @param jobId identifier of the submitted AI job
   * @return present {@link AiJobStatusDto} if found and owned by the user/project, else empty
   */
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

  /**
   * Executes a queued AI supplier on a worker thread and updates the tracked job state.
   *
   * <p>Runs inside {@code executor} for each submitted job. Invokes {@code task.get()} and records
   * {@code STATUS_COMPLETED} with the returned payload; catches {@link RemoteServiceException}
   * (logging HTTP status and sanitized message, preserving non-blank service error text or falling
   * back to {@code "AI request failed"}) and unexpected {@link RuntimeException} (logging sanitized
   * error and storing a generic retry message) with {@code STATUS_FAILED}.
   *
   * @param tracked job metadata and atomic state holder to update on completion
   * @param task supplier performing the AI call
   */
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

  /**
   * Prunes finished jobs from the in-memory tracking map to bound memory usage.
   *
   * <p>Invoked on every {@link #submit(UUID, String, String, Supplier)} call. First removes all
   * non-running jobs created before {@code Instant.now().minus(JOB_RETENTION)} (10 minutes); if the
   * map still exceeds {@code MAX_JOBS} (200), removes all remaining completed or failed jobs
   * regardless of age while preserving active running jobs.
   */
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

  /**
   * Stops the background AI worker pool when the Spring application context shuts down.
   *
   * <p>Annotated with {@link PreDestroy} to interrupt active worker threads promptly via {@link
   * ExecutorService#shutdownNow()} during container teardown.
   */
  @PreDestroy
  void shutdown() {
    executor.shutdownNow();
  }

  /**
   * Neutralizes CR and LF characters in untrusted values before writing to logs.
   *
   * <p>Prevents log-forging/newline injection when recording job IDs, types, or remote error
   * messages. Replaces {@code '\r'} and {@code '\n'} with spaces, returning {@code ""} for {@code
   * null}.
   *
   * @param value raw string to sanitize for single-line logging
   * @return non-null string with line breaks replaced by spaces
   */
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

    /**
     * Captures a consistent snapshot of this tracked job as an immutable status DTO.
     *
     * <p>Used when returning the initial submission response and on subsequent status polls. Reads
     * the {@link AtomicReference} {@code state} once and maps its status, result, and error message
     * alongside the job's ID and type into a new {@link AiJobStatusDto}.
     *
     * @return immutable {@link AiJobStatusDto} representing the job's current state
     */
    AiJobStatusDto toDto() {
      JobState current = state.get();
      return new AiJobStatusDto(
          jobId, jobType, current.status(), current.result(), current.errorMessage());
    }
  }
}
