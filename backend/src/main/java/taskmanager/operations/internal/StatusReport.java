package taskmanager.operations.internal;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.Instant;
import java.util.List;

/**
 * The state of an installation as the operations page and the monitoring endpoint show it (TASK-133, DEC-163). Counts, ages and
 * levels only: no ticket, mail, address, name of a person or key. Every section has a {@code status} of {@code ok},
 * {@code warning} or {@code critical}; the overall status is the worst of them. A section is null when it could not be read
 * because the database is not reachable.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record StatusReport(String status, Instant checkedAt, String version, String revision, String schemaVersion, Database database,
        FileStoreSection fileStore, JobsSection jobs, RepliesSection mailReplies, MailboxesSection mailboxes, BackupSection backup,
        Boolean monitoringConfigured) {
    public static final String OK = "ok";
    public static final String WARNING = "warning";
    public static final String CRITICAL = "critical";

    /** The worse of two levels. */
    public static String worst(String first, String second) {
        return rank(first) >= rank(second) ? first : second;
    }

    private static int rank(String level) {
        return switch (level) {
            case CRITICAL -> 2;
            case WARNING -> 1;
            default -> 0;
        };
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Database(String status) {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record FileStoreSection(String status, boolean readable, int percentUsed, long usedBytes, long availableBytes, int refuseFromPercent,
            int warningFromPercent, int criticalFromPercent) {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record JobsSection(String status, long queued, long running, long failedRecently, long failedRetained, Long oldestDueSeconds,
            long activeWorkers, boolean backlog) {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record RepliesSection(String status, long pending, long failed, long uncertain) {
    }

    /** {@code items} is null in the monitoring answer: the labels of the mailboxes stay with the people who may read them. */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record MailboxesSection(String status, int total, int enabled, int stale, List<MailboxItem> items) {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record MailboxItem(String name, boolean enabled, String status, Instant succeededAt, Instant polledAt, String errorCode) {
    }

    /**
     * The newest complete backup point as the backup service reported it. {@code reported} is false while no point was
     * reported; the status is then a warning, because an installation without a backup is not safe.
     */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record BackupSection(String status, boolean reported, String point, Instant databaseTime, Instant reportedAt, Long ageSeconds,
            long warningAfterSeconds, long criticalAfterSeconds) {
    }

    /** The monitoring answer: everything but the labels of the mailboxes, which stay with the page, and the hint on the key. */
    public StatusReport forMonitoring() {
        MailboxesSection reduced = mailboxes == null ? null : new MailboxesSection(mailboxes.status(), mailboxes.total(), mailboxes.enabled(),
            mailboxes.stale(), null);
        return new StatusReport(status, checkedAt, version, revision, schemaVersion, database, fileStore, jobs, mailReplies, reduced, backup, null);
    }
}
