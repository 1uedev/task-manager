package taskmanager.jobs.internal;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import taskmanager.jobs.JobStatus;
import taskmanager.platform.CompanyContext;

/** The reading of the queue for the operations view (TASK-133); the same rules as {@link JobAdministration#overview()}. */
@Service
class JobStatusService implements JobStatus {
    static final Duration RECENT = Duration.ofHours(24);

    private final JobRepository jobs;
    private final JobsProperties properties;
    private final CompanyContext company;
    private final Clock clock;

    JobStatusService(JobRepository jobs, JobsProperties properties, CompanyContext company, Clock clock) {
        this.jobs = jobs;
        this.properties = properties;
        this.company = company;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public Snapshot snapshot() {
        // Without a company (before the bootstrap) only the jobs of the installation are visible.
        UUID companyId = company.find().orElse(new UUID(0, 0));
        Instant now = clock.instant();
        Instant since = now.minus(properties.pollInterval().multipliedBy(3).plus(properties.lease().dividedBy(3)));
        JobRepository.Summary summary = jobs.summary(companyId, now, since);
        long queued = summary.states().get("queued");
        boolean stale = summary.oldestDue() != null && summary.oldestDue().isBefore(now.minus(properties.backlogAfter()));
        boolean unattended = summary.activeWorkers() == 0 && queued > 0;
        Long age = summary.oldestDue() == null ? null : Math.max(0, Duration.between(summary.oldestDue(), now).toSeconds());
        return new Snapshot(queued, summary.states().get("running"), summary.states().get("failed"), jobs.failedSince(companyId, now.minus(RECENT)),
            age, summary.activeWorkers(), stale || unattended, now);
    }

    @Override
    @Transactional(readOnly = true)
    public java.util.List<Failure> recentFailures(int limit) {
        return jobs.recentFailures(company.find().orElse(new UUID(0, 0)), Math.max(1, Math.min(limit, 100)));
    }
}
