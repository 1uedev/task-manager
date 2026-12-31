package taskmanager.jobs.internal;

import jakarta.annotation.PreDestroy;
import java.net.InetAddress;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import taskmanager.jobs.JobExecution;
import taskmanager.jobs.JobFailure;
import taskmanager.jobs.JobHandler;
import taskmanager.jobs.RecurringTask;

/**
 * Runs the jobs (TASK-054, DEC-083). It exists in the separate {@code worker} process and, unless the operation turns it off,
 * in the web process; the commands of the container never run jobs. Several executors in several processes share the table:
 * each reserves a due job with {@code FOR UPDATE SKIP LOCKED}, so no two executors reserve the same job at once. After a lost
 * lease, an attempt may still run while another one started; handlers therefore keep their effect under the job identifier.
 *
 * <ul>
 *   <li>Worker threads reserve the job that is due longest, run its handler outside any transaction and record the outcome:
 *       done, or a failed attempt that waits for a growing delay, or failed for good after the last attempt or a permanent
 *       failure. The outcome only counts while the lease of this one reservation is still held: an earlier attempt that lost
 *       its lease cannot end or reset a later attempt, also not one of the same executor (TASK-065).</li>
 *   <li>A maintenance thread renews the leases of the running jobs, gives back the jobs of executors that ended without
 *       reporting (their lease expired) and puts due recurring tasks in the table.</li>
 *   <li>An attempt that takes longer than the timeout of its handler is interrupted and counts as failed with
 *       {@code job.timeout}. The log holds the details of every failure under the reference stored with the job.</li>
 *   <li>An attempt that ends at the interrupt of the stop of the executor does not count: the job waits again at once, even
 *       after its last attempt and even when the handler ends only after the stop returned (TASK-055, TASK-056). An error or
 *       a permanent failure that the handler reports keeps its code.</li>
 *   <li>An error of a handler is recorded like an exception and the worker thread goes on. Only an error that leaves the
 *       virtual machine in doubt, such as {@link OutOfMemoryError}, ends the process, so that its environment starts it
 *       again instead of keeping a half working executor; this holds even when its outcome cannot be written (TASK-055,
 *       TASK-056).</li>
 * </ul>
 */
@Component
@ConditionalOnExpression("'${taskmanager.process:web}' == 'worker' or ('${taskmanager.process:web}' == 'web' and ${taskmanager.jobs.worker-enabled:true})")
class JobExecutor {
    private static final Logger LOG = LoggerFactory.getLogger(JobExecutor.class);
    private static final String MDC_KEY = "correlationId";
    static final String RECURRING = "recurring.";

    private interface Target {
        Duration timeout();

        /** The concurrency group of the kind, or {@code null} (TASK-196). */
        default String group() {
            return null;
        }

        void run(JobExecution execution) throws Exception;
    }

    private final JobRepository jobs;
    private final JobsProperties properties;
    private final Clock clock;
    private final TransactionTemplate transaction;
    private final Map<String, Target> targets = new HashMap<>();
    private final Map<String, RecurringTask> recurring = new HashMap<>();
    private final String owner;
    private final Instant startedAt;
    /** The leases of the attempts that run right now; each reservation has its own, so an old attempt never ends a newer one. */
    private final Set<String> active = ConcurrentHashMap.newKeySet();
    /** The attempt that each worker thread runs right now, until it really ended (TASK-056). */
    private final Map<Thread, Watchdog> attempts = new ConcurrentHashMap<>();
    /** How long the stop waits for running attempts before it interrupts them; tests shorten it. */
    Duration stopGrace = Duration.ofSeconds(15);
    /** What happens after an error that leaves the virtual machine in doubt; tests replace it. */
    Consumer<Error> fatal = JobExecutor::exit;
    private final Object idle = new Object();
    /** The group of every reservation that runs right now and belongs to one; guarded by itself (TASK-196). */
    private final Map<String, String> grouped = new HashMap<>();
    private final List<Thread> workers = new ArrayList<>();
    private volatile boolean running;
    private ScheduledExecutorService maintenance;
    private volatile Instant backlogReported = Instant.MIN;

    JobExecutor(JobRepository jobs, JobsProperties properties, Clock clock, PlatformTransactionManager transactions,
            ObjectProvider<JobHandler> handlers, ObjectProvider<RecurringTask> tasks) {
        this.jobs = jobs;
        this.properties = properties;
        this.clock = clock;
        this.transaction = new TransactionTemplate(transactions);
        this.transaction.setIsolationLevel(TransactionDefinition.ISOLATION_READ_COMMITTED);
        handlers.orderedStream().forEach(handler -> {
            JobService.validKind(handler.kind());
            if (handler.kind().startsWith(RECURRING)) {
                throw new IllegalStateException("The kind prefix " + RECURRING + " belongs to recurring tasks: " + handler.kind());
            }
            register(handler.kind(), new Target() {
                public Duration timeout() {
                    return handler.timeout();
                }

                public String group() {
                    return handler.concurrencyGroup();
                }

                public void run(JobExecution execution) throws Exception {
                    handler.handle(execution);
                }
            });
        });
        tasks.orderedStream().forEach(task -> {
            String kind = RECURRING + task.name();
            JobService.validKind(kind);
            if (task.interval().toSeconds() < 1) {
                throw new IllegalStateException("A recurring task runs at most once a second: " + task.name());
            }
            recurring.put(task.name(), task);
            register(kind, new Target() {
                public Duration timeout() {
                    return task.timeout();
                }

                public void run(JobExecution execution) throws Exception {
                    task.run();
                }
            });
        });
        this.owner = ownerName();
        this.startedAt = clock.instant();
    }

    private void register(String kind, Target target) {
        if (targets.putIfAbsent(kind, target) != null) {
            throw new IllegalStateException("Two handlers for the job kind " + kind);
        }
    }

    private static String ownerName() {
        String host;
        try {
            host = InetAddress.getLocalHost().getHostName();
        } catch (java.io.IOException | RuntimeException failure) {
            host = "unknown";
        }
        String name = host.length() > 100 ? host.substring(0, 100) : host;
        return name + "/" + ProcessHandle.current().pid() + "/" + UUID.randomUUID().toString().substring(0, 8);
    }

    /** The name of this executor; each of its leases starts with it. */
    String owner() {
        return owner;
    }

    /** Whether an attempt under the lease still runs or records its outcome. */
    boolean runs(String lease) {
        return active.contains(lease);
    }

    @EventListener(ApplicationReadyEvent.class)
    synchronized void start() {
        if (running) {
            return;
        }
        Instant now = clock.instant();
        recurring.values().forEach(task -> transaction.executeWithoutResult(status -> jobs.schedule(task.name(), task.interval().toSeconds(), now)));
        running = true;
        maintenance = Executors.newScheduledThreadPool(2, task -> {
            Thread thread = new Thread(task, "job-maintenance");
            thread.setDaemon(true);
            return thread;
        });
        long poll = Math.max(100, properties.pollInterval().toMillis());
        maintenance.scheduleWithFixedDelay(this::maintain, 0, poll, TimeUnit.MILLISECONDS);
        long renew = Math.max(1000, properties.lease().toMillis() / 3);
        maintenance.scheduleWithFixedDelay(this::renew, renew, renew, TimeUnit.MILLISECONDS);
        for (int i = 1; i <= properties.workerThreads(); i++) {
            // Daemon threads: the worker process waits for the context to close (TaskManagerApplication), the web process for its server.
            Thread thread = new Thread(this::work, "job-worker-" + i);
            thread.setDaemon(true);
            workers.add(thread);
            thread.start();
        }
        LOG.info("Job executor {} started with {} threads for the kinds {}.", owner, properties.workerThreads(), targets.keySet().stream().sorted().toList());
    }

    @PreDestroy
    synchronized void stop() {
        if (!running) {
            return;
        }
        running = false;
        synchronized (idle) {
            idle.notifyAll();
        }
        long deadline = System.nanoTime() + stopGrace.toNanos();
        for (Thread worker : workers) {
            join(worker, deadline);
        }
        // An attempt that is still running after the grace period is interrupted; when it ends at this interrupt, it runs again
        // without waiting and without counting, even if it ends only after the stop returned (TASK-056). A thread that waits
        // for work or records an outcome is not interrupted.
        workers.stream().filter(Thread::isAlive).forEach(worker -> {
            Watchdog attempt = attempts.get(worker);
            if (attempt != null) {
                attempt.stop();
            }
        });
        long last = System.nanoTime() + Duration.ofSeconds(3).toNanos();
        for (Thread worker : workers) {
            join(worker, last);
        }
        maintenance.shutdownNow();
        try {
            transaction.executeWithoutResult(status -> jobs.gone(owner));
        } catch (RuntimeException failure) {
            LOG.debug("The executor {} could not sign off: {}", owner, failure.toString());
        }
        workers.clear();
        LOG.info("Job executor {} stopped.", owner);
    }

    private static void join(Thread thread, long deadline) {
        long wait = TimeUnit.NANOSECONDS.toMillis(deadline - System.nanoTime());
        if (wait <= 0) {
            return;
        }
        try {
            thread.join(wait);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        }
    }

    private void work() {
        while (running) {
            Optional<JobRepository.Claimed> claimed;
            try {
                Instant now = clock.instant();
                claimed = reserve(now);
            } catch (RuntimeException failure) {
                LOG.warn("The job executor {} could not reserve a job: {}", owner, failure.toString());
                pause();
                continue;
            }
            if (claimed == null || claimed.isEmpty()) {
                pause();
                continue;
            }
            try {
                execute(claimed.get());
            } catch (Error error) {
                // Only an error that leaves the virtual machine in doubt gets here (TASK-055); this thread does not go on.
                LOG.error("The job executor {} ends its process after {}.", owner, error.toString(), error);
                fatal.accept(error);
                return;
            } finally {
                free(claimed.get());
            }
        }
    }

    /**
     * How many worker threads the attempts of one concurrency group may occupy at once: all but one, so that a group of jobs that
     * wait for a mail server never keeps the recurring tasks and the other jobs from running (TASK-196). With a single worker
     * thread there is nothing to spare and the group may take it; the promise holds from two threads on.
     */
    static int groupLimit(int workerThreads) {
        return Math.max(1, workerThreads - 1);
    }

    /**
     * Reserves the next due job. The check of the groups and the reservation are one step, so two worker threads never both take
     * the last share of a group; a job of a group that holds its share waits for the next free slot (TASK-196).
     */
    private Optional<JobRepository.Claimed> reserve(Instant now) {
        synchronized (grouped) {
            Map<String, Integer> held = new HashMap<>();
            grouped.values().forEach(group -> held.merge(group, 1, Integer::sum));
            int limit = groupLimit(properties.workerThreads());
            List<String> excluded = targets.entrySet().stream()
                .filter(entry -> entry.getValue().group() != null && held.getOrDefault(entry.getValue().group(), 0) >= limit)
                .map(Map.Entry::getKey).toList();
            Optional<JobRepository.Claimed> claimed = transaction.execute(status -> jobs.claim(owner, now, now.plus(properties.lease()), excluded));
            if (claimed != null && claimed.isPresent()) {
                Target target = targets.get(claimed.get().kind());
                if (target != null && target.group() != null) {
                    grouped.put(claimed.get().lease(), target.group());
                }
            }
            return claimed;
        }
    }

    /** Gives back the share of a group that the reservation held. */
    private void free(JobRepository.Claimed job) {
        synchronized (grouped) {
            grouped.remove(job.lease());
        }
    }

    /** Whether an error of a handler leaves the virtual machine in doubt; a stack overflow is unwound and harmless. */
    static boolean fatal(Throwable failure) {
        return failure instanceof VirtualMachineError && !(failure instanceof StackOverflowError);
    }

    /** Ends the process from another thread, so that the stop of the executor can wait for this one. */
    private static void exit(Error error) {
        Thread exit = new Thread(() -> System.exit(70), "job-executor-exit");
        exit.setDaemon(false);
        exit.start();
    }

    private void pause() {
        synchronized (idle) {
            if (!running) {
                return;
            }
            try {
                idle.wait(Math.max(100, properties.pollInterval().toMillis()));
            } catch (InterruptedException interrupted) {
                // Nothing interrupts an idle thread; the stop wakes it through the monitor.
            }
        }
    }

    /** Runs one reserved job and records its outcome. */
    void execute(JobRepository.Claimed job) {
        active.add(job.lease());
        MDC.put(MDC_KEY, "job-" + job.id());
        try {
            Target target = targets.get(job.kind());
            if (target == null) {
                record(job, JobFailure.permanent("job.handler_missing", "No handler for the kind " + job.kind(), null), false, false);
                return;
            }
            Map<String, String> payload = transaction.execute(status -> jobs.payload(job.id()));
            JobExecution execution = new JobExecution(job.id(), job.companyId(), job.kind(), payload, job.attempt(), job.maxAttempts(),
                job.repeated() || job.attempt() > 1);
            Watchdog watchdog = new Watchdog(Thread.currentThread());
            attempts.put(Thread.currentThread(), watchdog);
            ScheduledFuture<?> alarm = maintenance.schedule(watchdog::fire, Math.max(1, target.timeout().toMillis()), TimeUnit.MILLISECONDS);
            Throwable failure = null;
            try {
                target.run(execution);
            } catch (Throwable thrown) {
                failure = thrown;
            } finally {
                alarm.cancel(false);
                watchdog.done();
                // An interrupt meant for this attempt must not hit the database calls that record its outcome.
                Thread.interrupted();
            }
            if (failure == null) {
                boolean recorded = retrying(() -> jobs.succeed(job.id(), job.lease(), clock.instant()));
                if (!recorded) {
                    LOG.warn("Job {} of kind {} finished, but its lease {} was no longer held; its outcome is not recorded.", job.id(), job.kind(), job.lease());
                }
            } else if (failure instanceof Error error && fatal(error)) {
                // The process ends even when the outcome cannot be written; the lease then decides (TASK-056).
                try {
                    record(job, failure, watchdog.fired(), false);
                } catch (RuntimeException unrecorded) {
                    LOG.warn("The outcome of job {} could not be recorded: {}", job.id(), unrecorded.toString());
                }
                throw error;
            } else {
                record(job, failure, watchdog.fired(), watchdog.stopped());
            }
        } catch (RuntimeException failure) {
            // The outcome could not be written; the lease expires and the job runs again.
            LOG.warn("The outcome of job {} could not be recorded: {}", job.id(), failure.toString());
        } finally {
            attempts.remove(Thread.currentThread());
            active.remove(job.lease());
            MDC.remove(MDC_KEY);
        }
    }

    /**
     * Records a failed attempt. An attempt that the stop interrupted does not count, unless the handler reported an error or a
     * permanent failure: those keep their code and end the job as they would without the stop (TASK-056).
     */
    private void record(JobRepository.Claimed job, Throwable failure, boolean timedOut, boolean stopped) {
        UUID reference = UUID.randomUUID();
        Instant now = clock.instant();
        boolean kept = failure instanceof Error || (failure instanceof JobFailure known && known.permanent());
        if (stopped && !timedOut && !kept) {
            // The stop interrupted the attempt: it does not count, the job waits again at once (TASK-055).
            LOG.warn("Job {} of kind {} was interrupted by the stop of the executor in attempt {} of {} (reference {}); it waits again "
                + "without using up the attempt.", job.id(), job.kind(), job.attempt(), job.maxAttempts(), reference, failure);
            if (!retrying(() -> jobs.giveBack(job.id(), job.lease(), now, "job.interrupted", reference))) {
                LOG.warn("The lease {} of job {} was no longer held; it is not given back.", job.lease(), job.id());
            }
            return;
        }
        String code;
        boolean permanent = false;
        if (failure instanceof JobFailure known) {
            code = known.code();
            permanent = known.permanent();
        } else if (timedOut) {
            code = "job.timeout";
        } else {
            code = "job.failed";
        }
        boolean last = permanent || job.attempt() >= job.maxAttempts();
        Instant retryAt = last ? null : now.plus(properties.delayAfter(job.attempt()));
        LOG.warn("Job {} of kind {} failed in attempt {} of {} with {} (reference {}){}.", job.id(), job.kind(), job.attempt(), job.maxAttempts(),
            code, reference, last ? ", it does not run again" : ", next attempt at " + retryAt, failure);
        boolean recorded = retrying(() -> jobs.fail(job.id(), job.lease(), now, retryAt, code, reference));
        if (!recorded) {
            LOG.warn("The lease {} of job {} was no longer held; its failure is not recorded.", job.lease(), job.id());
        }
    }

    /** Writes an outcome; a short database failure is tried twice more before the lease decides. */
    private boolean retrying(Supplier<Boolean> write) {
        RuntimeException last = null;
        for (int attempt = 0; attempt < 3; attempt++) {
            try {
                return Boolean.TRUE.equals(transaction.execute(status -> write.get()));
            } catch (RuntimeException failure) {
                last = failure;
                try {
                    Thread.sleep(200L * (attempt + 1));
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
        }
        throw last;
    }

    /** Signs of life, expired leases and recurring tasks; one run per poll interval. */
    void maintain() {
        try {
            Instant now = clock.instant();
            transaction.executeWithoutResult(status -> jobs.seen(owner, startedAt, now));
            Integer released = transaction.execute(status -> jobs.releaseExpired(now));
            if (released != null && released > 0) {
                LOG.warn("{} jobs of executors that ended without reporting were given back.", released);
            }
            enqueueDue(now);
            reportBacklog(now);
        } catch (RuntimeException failure) {
            LOG.warn("The maintenance of the job executor {} failed: {}", owner, failure.toString());
        }
    }

    /** Warns in the log when a due job waits longer than the backlog limit, at most once per limit. */
    private void reportBacklog(Instant now) {
        if (backlogReported.isAfter(now.minus(properties.backlogAfter()))) {
            return;
        }
        Optional<Instant> oldest = transaction.execute(status -> jobs.oldestDue(now));
        if (oldest != null && oldest.isPresent() && oldest.get().isBefore(now.minus(properties.backlogAfter()))) {
            backlogReported = now;
            LOG.warn("Job backlog: the oldest due job waits since {}; the executors do not keep up.", oldest.get());
        }
    }

    private void enqueueDue(Instant now) {
        if (recurring.isEmpty()) {
            return;
        }
        transaction.executeWithoutResult(status -> {
            for (String name : jobs.lockDueSchedules(List.copyOf(recurring.keySet()), now)) {
                String kind = RECURRING + name;
                boolean enqueue = !jobs.pending(kind);
                if (enqueue) {
                    jobs.insert(UUID.randomUUID(), null, kind, Map.of(), null, now, 1, now);
                }
                jobs.advanceSchedule(name, now, enqueue);
            }
        });
    }

    private void renew() {
        try {
            List<String> leases = List.copyOf(active);
            if (!leases.isEmpty()) {
                Instant until = clock.instant().plus(properties.lease());
                transaction.execute(status -> jobs.renew(leases, until));
            }
        } catch (RuntimeException failure) {
            LOG.warn("The executor {} could not renew its leases: {}", owner, failure.toString());
        }
    }

    /** Interrupts an attempt that took too long or that the stop ends, but never after it ended. */
    private static final class Watchdog {
        private final Thread thread;
        private boolean finished;
        private boolean fired;
        private boolean stopped;

        Watchdog(Thread thread) {
            this.thread = thread;
        }

        synchronized void fire() {
            if (!finished) {
                fired = true;
                thread.interrupt();
            }
        }

        synchronized void stop() {
            if (!finished) {
                stopped = true;
                thread.interrupt();
            }
        }

        synchronized void done() {
            finished = true;
        }

        synchronized boolean fired() {
            return fired;
        }

        synchronized boolean stopped() {
            return stopped;
        }
    }
}
