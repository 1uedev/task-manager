package taskmanager.jobs;

import java.time.Instant;

/**
 * What the operation may see of the background jobs without the right {@code jobs.manage} (TASK-133, DEC-163): counts and
 * the age of the oldest due job, never a payload, a kind or a reference. The caller, the operations module, decides who may
 * see it.
 */
public interface JobStatus {
    /**
     * The queue now.
     *
     * @param queued jobs that wait
     * @param running jobs that run
     * @param failedRetained jobs that failed for good and are still kept
     * @param failedRecently of those, the ones that failed within the last 24 hours
     * @param oldestDueSeconds how long the oldest due job has waited, null without one
     * @param activeWorkers executors seen lately
     * @param backlog a due job waited longer than the limit of the jobs module, or jobs wait and nobody runs them
     * @param checkedAt the time of the reading
     */
    record Snapshot(long queued, long running, long failedRetained, long failedRecently, Long oldestDueSeconds, long activeWorkers,
            boolean backlog, Instant checkedAt) {
    }

    /** A job that failed for good: the stable code and the reference under which the log holds the details. No payload. */
    record Failure(String kind, String errorCode, java.util.UUID errorReference, Instant finishedAt, int attempts) {
    }

    Snapshot snapshot();

    /** The newest failed jobs, at most {@code limit}, for the diagnostics package. */
    java.util.List<Failure> recentFailures(int limit);
}
