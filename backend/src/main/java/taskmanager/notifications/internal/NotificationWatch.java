package taskmanager.notifications.internal;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import taskmanager.jobs.Jobs;
import taskmanager.jobs.RecurringTask;

/**
 * Settles notifications whose send job ended without recording an outcome (TASK-194), as the recurring task
 * {@code notifications.watch} once a minute. A notification that still waits or is being sent and did not change for
 * {@link #GRACE} while its job is no longer active would wait for ever: after the last attempt, after a cancel in the job
 * administration or after the clean up of the job. A waiting one fails ({@code notifications.job_ended}); one that was being sent
 * is uncertain ({@code notifications.send_interrupted}) because the server may have accepted the mail, and nobody sends it
 * again by itself. Each one is settled in a transaction of its own under its row lock; the job is read through
 * {@link Jobs#active}, which holds it share locked so that a retry of the administration and the settling exclude each other.
 */
@Component
class NotificationWatch implements RecurringTask {
    private static final Logger LOG = LoggerFactory.getLogger(NotificationWatch.class);
    static final Duration GRACE = Duration.ofMinutes(10);
    private static final int BATCH = 200;

    private final NotificationRepository repository;
    private final Jobs jobs;
    private final Clock clock;
    private final TransactionTemplate transaction;

    NotificationWatch(NotificationRepository repository, Jobs jobs, Clock clock, PlatformTransactionManager transactions) {
        this.repository = repository;
        this.jobs = jobs;
        this.clock = clock;
        this.transaction = new TransactionTemplate(transactions);
    }

    @Override
    public String name() {
        return "notifications.watch";
    }

    @Override
    public Duration interval() {
        return Duration.ofMinutes(1);
    }

    @Override
    public Duration timeout() {
        return Duration.ofMinutes(5);
    }

    @Override
    public void run() {
        settle();
    }

    /** Settles the notifications whose job ended; returns how many changed. Goes through every waiting one page by page. */
    int settle() {
        int settled = 0;
        UUID after = null;
        List<UUID> page;
        do {
            Instant before = clock.instant().minus(GRACE);
            page = repository.unsettled(before, after, BATCH);
            for (UUID id : page) {
                Boolean changed = transaction.execute(status -> repository.lock(id).map(item -> settle(item, before)).orElse(false));
                if (Boolean.TRUE.equals(changed)) {
                    settled++;
                }
            }
            after = page.isEmpty() ? after : page.get(page.size() - 1);
        } while (page.size() == BATCH);
        return settled;
    }

    private boolean settle(Item item, Instant before) {
        boolean open = item.state().equals(Item.PENDING) || item.state().equals(Item.SENDING);
        if (!open || !item.updatedAt().isBefore(before) || (item.jobId() != null && jobs.active(item.jobId()))) {
            return false;
        }
        boolean sending = item.state().equals(Item.SENDING);
        LOG.warn("Notification {} waited for a job that ended without an outcome; it is settled", item.id());
        repository.state(item.id(), sending ? Item.UNCERTAIN : Item.FAILED, sending ? "notifications.send_interrupted" : "notifications.job_ended",
            false, null, clock.instant());
        return true;
    }
}
