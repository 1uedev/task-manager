package taskmanager.operations.internal;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.TransactionException;
import org.springframework.transaction.annotation.Transactional;
import taskmanager.files.FileStoreStatus;
import taskmanager.helpdesk.HelpdeskStatus;
import taskmanager.jobs.JobStatus;
import taskmanager.operations.internal.StatusReport.BackupSection;
import taskmanager.operations.internal.StatusReport.Database;
import taskmanager.operations.internal.StatusReport.FileStoreSection;
import taskmanager.operations.internal.StatusReport.JobsSection;
import taskmanager.operations.internal.StatusReport.MailboxItem;
import taskmanager.operations.internal.StatusReport.MailboxesSection;
import taskmanager.operations.internal.StatusReport.RepliesSection;
import taskmanager.platform.AdministrationRight;
import taskmanager.platform.AdministrationRights;
import taskmanager.platform.ApiProblemException;

/**
 * Collects the state of the installation from what the other modules offer (TASK-133, DEC-163, rule 1): the volume of the
 * file store, the queue of the background jobs, the replies and mailboxes of the helpdesk and the newest backup point the
 * backup service reported. The levels follow fixed rules:
 *
 * <ul>
 *   <li>database: critical when it cannot be read;</li>
 *   <li>file store: warning from 70 percent used, critical from 85 percent or when it cannot be read; from 90 percent
 *       the application refuses new uploads with 507;</li>
 *   <li>jobs: critical on a backlog (a due job waited longer than the limit of the jobs module, or jobs wait and no executor
 *       runs), warning when a job failed for good in the last 24 hours;</li>
 *   <li>mail replies: warning while a reply is failed or uncertain, because a person has to decide;</li>
 *   <li>mailboxes: warning when an enabled mailbox has no successful fetch within its limit or its last fetch failed;</li>
 *   <li>backup: warning without a report and over 30 minutes, critical over 45 minutes of age (TASK-131).</li>
 * </ul>
 *
 * A failure of AI or Git never lowers the status: neither is part of it (rule 1).
 */
@Service
public class StatusService {
    private static final Logger LOG = LoggerFactory.getLogger(StatusService.class);
    /** The levels of the file store (rule 1 of TASK-133). */
    static final int WARNING_PERCENT = 70;
    static final int CRITICAL_PERCENT = 85;

    private final JdbcClient jdbc;
    private final OperationsProperties properties;
    private final MonitoringKey key;
    private final FileStoreStatus files;
    private final JobStatus jobs;
    private final HelpdeskStatus helpdesk;
    private final Clock clock;
    private final ObjectProvider<AdministrationRights> rights;

    StatusService(JdbcClient jdbc, OperationsProperties properties, MonitoringKey key, FileStoreStatus files, JobStatus jobs,
            HelpdeskStatus helpdesk, Clock clock, ObjectProvider<AdministrationRights> rights) {
        this.jdbc = jdbc;
        this.properties = properties;
        this.key = key;
        this.files = files;
        this.jobs = jobs;
        this.helpdesk = helpdesk;
        this.clock = clock;
        this.rights = rights;
    }

    /** The report for the page: needs {@code operations.read}, checked first in the transaction, and names the mailboxes. */
    @Transactional
    public StatusReport overview() {
        var port = AdministrationRights.unique(rights);
        if (port == null) {
            throw ApiProblemException.of(403, "auth.forbidden");
        }
        port.require(AdministrationRight.OPERATIONS_READ);
        StatusReport report = named();
        return new StatusReport(report.status(), report.checkedAt(), report.version(), report.revision(), report.schemaVersion(), report.database(),
            report.fileStore(), report.jobs(), report.mailReplies(), report.mailboxes(), report.backup(), key.configured());
    }

    /**
     * The report for the monitoring endpoint: no right, the caller proved the key; no label of a mailbox. It starts no
     * transaction of its own, so a database that cannot be reached shows as a critical report instead of an error.
     */
    public StatusReport monitoring() {
        return collect(false).forMonitoring();
    }

    /**
     * The report for the diagnostics package, which the operator runs on the host with the settings of the installation. It
     * is the monitoring report: the package is attached to requests for help, so it names no mailbox either.
     */
    public StatusReport diagnostics() {
        return monitoring();
    }

    /** The report with the labels of the mailboxes, without a rights check: only for the page, after its check, and for tests. */
    StatusReport named() {
        return collect(true);
    }

    private StatusReport collect(boolean names) {
        Instant now = clock.instant();
        FileStoreSection fileStore = fileStore();
        try {
            // The database answers, or nothing else can be read.
            String schema = jdbc.sql("select version from flyway_schema_history where success and version is not null order by installed_rank desc limit 1")
                .query(String.class).optional().orElse("none");
            JobsSection jobsSection = jobsSection();
            RepliesSection replies = replies();
            MailboxesSection mailboxes = mailboxes(now, names);
            BackupSection backup = backup(now);
            String status = StatusReport.OK;
            for (String level : List.of(fileStore.status(), jobsSection.status(), replies.status(), mailboxes.status(), backup.status())) {
                status = StatusReport.worst(status, level);
            }
            return new StatusReport(status, now, properties.version(), properties.revision(), schema, new Database(StatusReport.OK), fileStore,
                jobsSection, replies, mailboxes, backup, null);
        } catch (DataAccessException | TransactionException unreachable) {
            LOG.error("The operations status cannot read the database: {}", unreachable.getClass().getSimpleName());
            return new StatusReport(StatusReport.CRITICAL, now, properties.version(), properties.revision(), null,
                new Database(StatusReport.CRITICAL), fileStore, null, null, null, null, null);
        }
    }

    private FileStoreSection fileStore() {
        FileStoreStatus.Capacity capacity = files.capacity();
        String level = !capacity.readable() || capacity.percentUsed() >= CRITICAL_PERCENT ? StatusReport.CRITICAL
            : capacity.percentUsed() >= WARNING_PERCENT ? StatusReport.WARNING : StatusReport.OK;
        return new FileStoreSection(level, capacity.readable(), capacity.percentUsed(), capacity.usedBytes(), capacity.availableBytes(),
            capacity.refuseFromPercent(), WARNING_PERCENT, CRITICAL_PERCENT);
    }

    private JobsSection jobsSection() {
        JobStatus.Snapshot snapshot = jobs.snapshot();
        String level = snapshot.backlog() ? StatusReport.CRITICAL : snapshot.failedRecently() > 0 ? StatusReport.WARNING : StatusReport.OK;
        return new JobsSection(level, snapshot.queued(), snapshot.running(), snapshot.failedRecently(), snapshot.failedRetained(),
            snapshot.oldestDueSeconds(), snapshot.activeWorkers(), snapshot.backlog());
    }

    private RepliesSection replies() {
        HelpdeskStatus.Replies replies = helpdesk.replies();
        String level = replies.failed() + replies.uncertain() > 0 ? StatusReport.WARNING : StatusReport.OK;
        return new RepliesSection(level, replies.pending(), replies.failed(), replies.uncertain());
    }

    private MailboxesSection mailboxes(Instant now, boolean names) {
        List<HelpdeskStatus.Mailbox> all = helpdesk.mailboxes();
        Instant limit = now.minus(properties.mailboxStale());
        int enabled = 0;
        int stale = 0;
        List<MailboxItem> items = new ArrayList<>();
        for (HelpdeskStatus.Mailbox mailbox : all) {
            boolean late = mailbox.enabled() && (mailbox.succeededAt() == null || mailbox.succeededAt().isBefore(limit) || mailbox.errorCode() != null);
            if (mailbox.enabled()) {
                enabled++;
            }
            if (late) {
                stale++;
            }
            items.add(new MailboxItem(mailbox.name(), mailbox.enabled(), late ? StatusReport.WARNING : StatusReport.OK, mailbox.succeededAt(),
                mailbox.polledAt(), mailbox.errorCode()));
        }
        return new MailboxesSection(stale > 0 ? StatusReport.WARNING : StatusReport.OK, all.size(), enabled, stale, names ? items : null);
    }

    private BackupSection backup(Instant now) {
        long warning = properties.backupWarning().toSeconds();
        long critical = properties.backupCritical().toSeconds();
        return jdbc.sql("select point, database_time, reported_at from operations_backup_report where id = 1")
            .query((rs, n) -> {
                Instant databaseTime = rs.getTimestamp("database_time").toInstant();
                long age = Math.max(0, Duration.between(databaseTime, now).toSeconds());
                String level = age > critical ? StatusReport.CRITICAL : age > warning ? StatusReport.WARNING : StatusReport.OK;
                return new BackupSection(level, true, rs.getString("point"), databaseTime, rs.getTimestamp("reported_at").toInstant(), age, warning,
                    critical);
            })
            .optional()
            .orElseGet(() -> new BackupSection(StatusReport.WARNING, false, null, null, null, null, warning, critical));
    }
}
