package taskmanager.ai.internal;

import jakarta.annotation.PreDestroy;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.FutureTask;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.Semaphore;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;
import taskmanager.ai.AiRequest;
import taskmanager.ai.AiRuns;
import taskmanager.ai.AiSource;
import taskmanager.ai.AiSuggestionGuard;
import taskmanager.ai.AiUseCase;
import taskmanager.identity.AccountDeactivated;
import taskmanager.permissions.AccessContext;
import taskmanager.platform.ApiProblemException;
import taskmanager.platform.Snapshots;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/**
 * The executions of the AI foundation (TASK-125, rules 9 to 13). A start checks in one transaction the rights, the assignment
 * with its access and model, the skill that applies and the daily limits, builds the prompt in the fixed frame and writes the
 * record; the call itself runs afterwards on one of the places of this process, at most {@code running} at a time and
 * {@code waiting} more in line, so a full line answers 503 at once. Nothing is repeated on its own and nothing moves to
 * another provider. The answer is validated against the format of the use case and kept as a suggestion only for the person
 * who started it, and only if access, model and assignment are still usable when it arrives (prüffall A14). The person can
 * cancel; a cancelled or failed execution keeps no content. Prompts and answers never reach a log.
 */
@Service
public class RunService implements AiRuns {
    private static final Logger LOG = LoggerFactory.getLogger(RunService.class);
    private static final JsonMapper JSON = JsonMapper.builder().build();
    static final int GOAL_MAX = 500;
    static final int SAMPLE_MAX = 20_000;

    private final AiStore store;
    private final AiAccess access;
    private final ConfigService config;
    private final SkillService skills;
    private final AiAdapters adapters;
    private final AiProperties properties;
    private final Clock clock;
    private final TransactionTemplate transaction;
    private final ObjectProvider<AiSuggestionGuard> guards;
    private final Semaphore places;
    private final ThreadPoolExecutor executor;
    private final Map<UUID, Task> pending = new ConcurrentHashMap<>();
    private final TransactionTemplate separate;
    private final Snapshots snapshots;

    RunService(AiStore store, AiAccess access, ConfigService config, SkillService skills, AiAdapters adapters, AiProperties properties, Clock clock,
            PlatformTransactionManager transactions, ObjectProvider<AiSuggestionGuard> guards) {
        this.store = store;
        this.access = access;
        this.config = config;
        this.skills = skills;
        this.adapters = adapters;
        this.properties = properties;
        this.clock = clock;
        this.transaction = new TransactionTemplate(transactions);
        this.separate = new TransactionTemplate(transactions);
        this.separate.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        this.snapshots = Snapshots.of(transactions);
        this.guards = guards;
        this.places = new Semaphore(properties.running() + properties.waiting());
        AtomicInteger number = new AtomicInteger();
        this.executor = new ThreadPoolExecutor(properties.running(), properties.running(), 0, TimeUnit.SECONDS,
            new ArrayBlockingQueue<>(Math.max(1, properties.waiting())), runnable -> {
                Thread thread = new Thread(runnable, "ai-run-" + number.incrementAndGet());
                thread.setDaemon(true);
                return thread;
            });
    }

    @PreDestroy
    void stop() {
        executor.shutdownNow();
    }

    /** What a person sees of an execution: the record, the suggestion while it is valid, otherwise why not. */
    public record View(Run run, JsonNode content, String invalid) {
    }

    /** One execution as it will be sent, prepared in the transaction of the start, with the versions it started with (F4). */
    private record Plan(UUID runId, UUID companyId, String kind, AiUseCase useCase, String language, AiProvider provider, AiModel model,
            AiAdapters.Prompt prompt, List<String> sourceIds, String references, String stamp, String objectKind) {
    }

    /** A start the rules refuse after the rights were checked (TASK-129, F12); it is recorded as refused, then answered. */
    private static final class Refused extends RuntimeException {
        private static final long serialVersionUID = 1L;
        private final transient UUID companyId;
        private final ApiProblemException problem;
        private final String reason;

        Refused(UUID companyId, ApiProblemException problem, String reason) {
            super(reason, null, false, false);
            this.companyId = companyId;
            this.problem = problem;
            this.reason = reason;
        }
    }

    private static final int WAITING = 0;
    private static final int RUNNING = 1;
    private static final int DROPPED = 2;

    /**
     * One execution and its place, managed together (TASK-129, F7). A waiting execution that is dropped leaves the line and frees
     * its place exactly once, by whoever wins the change of its state; a running one frees its place only when it really ended.
     */
    private final class Task implements Runnable {
        private final Plan plan;
        private final AtomicInteger state = new AtomicInteger(WAITING);
        private volatile FutureTask<Void> future;
        private volatile String abort;

        Task(Plan plan) {
            this.plan = plan;
        }

        @Override
        public void run() {
            if (!state.compareAndSet(WAITING, RUNNING)) {
                return;
            }
            try {
                execute(this);
            } finally {
                pending.remove(plan.runId(), this);
                places.release();
            }
        }

        /** Takes a waiting execution out of the line; returns whether it did, and then its place is free again. */
        boolean drop() {
            if (!state.compareAndSet(WAITING, DROPPED)) {
                return false;
            }
            if (future != null) {
                executor.remove(future);
            }
            pending.remove(plan.runId(), this);
            places.release();
            return true;
        }

        /** Ends the execution with a code: a waiting one at once, a running one by cancelling its request. */
        void stop(String code) {
            abort = code;
            if (drop()) {
                finish(plan.runId(), "failed", code, null);
            } else if (future != null) {
                future.cancel(true);
            }
        }
    }

    // ------------------------------------------------------------------------------------------------ start

    @Override
    public UUID start(AccessContext actor, AiRequest request) {
        AiAccess.internal(actor);
        validate(request);
        return begin(actor.userId(), "use", request, () -> {
            access.requireUse(actor, request.projectId());
            return actor.companyId();
        }, companyId -> design(companyId, actor.userId(), "use", request, true, null));
    }

    @Override
    @Transactional
    public boolean usable(AccessContext actor, UUID projectId, AiUseCase useCase) {
        if (actor.external() || projectId == null || useCase == null || !access.mayUse(actor, projectId)) {
            return false;
        }
        return config.availability().stream().anyMatch(a -> a.useCase() == useCase && a.available());
    }

    /** The trial of a skill by the administration (rule 7): the draft or what applies, with a sample text as the only source. */
    public UUID trial(UUID accountId, AiUseCase useCase, String language, String sample, String goal) {
        String text = sample == null ? null : sample.strip();
        if (text == null || text.isEmpty() || text.length() > SAMPLE_MAX) {
            throw ApiProblemException.withViolations(400, "request.invalid", List.of("sample.invalid"));
        }
        AiRequest request = new AiRequest(useCase, SkillService.language(language), null, null, null, null, goal,
            List.of(new AiSource("S1", "de".equals(language) ? "Beispiel" : "Sample", text, true)), null, false);
        validate(request);
        return begin(accountId, "test", request, access::requireManage,
            companyId -> design(companyId, accountId, "test", request, false, skills.forTrial(companyId, useCase, request.language())));
    }

    /**
     * Takes a place, checks the rights and prepares the execution. A start of an authorized person that the rules refuse (no
     * usable assignment, a daily limit, all places taken, too large a context) is recorded without content as {@code refused}
     * in a transaction of its own, so it stays after the rollback, and never counts against a daily limit (TASK-129, F12).
     *
     * <p>Three ways, by the transaction the caller is in (TASK-153, F2). Without one, or inside one without a snapshot, the plan is
     * made and written together in one transaction, as the rules always read it. Inside a transaction with a snapshot (the AI
     * assistance builds the sources in one) the plan is made from that same snapshot, so rights, assignment, access, model and skill
     * come from the state the sources were read in; only the daily limits, which need the newest state under the lock of the
     * limits, and the record are written in a transaction of their own, which compares the configuration once more and refuses with
     * {@code ai.configuration_changed} when it changed in between. The execution is handed over right then, because the record is
     * committed and the snapshot has nothing more to decide.
     */
    private UUID begin(UUID accountId, String kind, AiRequest request, Supplier<UUID> authorize, Function<UUID, Draft> design) {
        boolean outer = TransactionSynchronizationManager.isActualTransactionActive();
        boolean snapshot = Snapshots.active();
        if (!places.tryAcquire()) {
            UUID companyId = outer ? authorize.get() : transaction.execute(status -> authorize.get());
            recordRefused(companyId, accountId, kind, request, "ai.busy");
            throw ApiProblemException.retryAfter(503, "ai.busy", 10);
        }
        boolean handed = false;
        try {
            Plan plan;
            try {
                if (snapshot) {
                    Draft draft = design.apply(authorize.get());
                    plan = separate.execute(status -> admit(draft, true));
                    submit(plan);
                } else if (outer) {
                    plan = admit(design.apply(authorize.get()), false);
                    TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                        @Override
                        public void afterCompletion(int status) {
                            if (status == STATUS_COMMITTED) {
                                submit(plan);
                            } else {
                                places.release();
                            }
                        }
                    });
                } else {
                    plan = transaction.execute(status -> admit(design.apply(authorize.get()), false));
                    submit(plan);
                }
            } catch (Refused refused) {
                recordRefused(refused.companyId, accountId, kind, request, refused.reason);
                throw refused.problem;
            }
            handed = true;
            return plan.runId();
        } finally {
            if (!handed) {
                places.release();
            }
        }
    }

    private void recordRefused(UUID companyId, UUID accountId, String kind, AiRequest request, String reason) {
        // TASK-157, F4 (C2): every time of a run row is the time of the database, so no process clock enters the age of a run.
        Instant now = store.databaseNow();
        separate.executeWithoutResult(status -> store.insertRun(new Run(UUID.randomUUID(), companyId, accountId, kind, request.useCase(),
            request.language(), request.projectId(), request.objectKind(), request.objectId(), request.objectVersion(), null, null, null, null, null,
            null, "refused", reason, false, null, null, now, now, false)));
    }

    /**
     * What a start decides from one state of the database, without writing: the assignment with its access and model, the skill
     * that applies, the prompt in the fixed frame and the stamp of the versions it depends on. A context too large for the model
     * is kept as a refusal and raised only after the daily limits, as the rules always ordered them.
     */
    private record Draft(UUID companyId, UUID accountId, String kind, AiRequest request, AiProvider provider, AiModel model, String applied,
            String stamp, String vector, AiFrame.Built built, Refused tooLarge) {
    }

    private Draft design(UUID companyId, UUID accountId, String kind, AiRequest request, boolean requireEnabled, SkillService.Applied skill) {
        Assignment assignment = store.assignments(companyId).get(request.useCase());
        ConfigService.Availability availability = config.availability(companyId, assignment, requireEnabled);
        if (!availability.available()) {
            throw new Refused(companyId, ApiProblemException.withViolations(409, "ai.unavailable", List.of(availability.reason())),
                availability.reason());
        }
        SkillService.Applied applied = skill != null ? skill : skills.applied(companyId, request.useCase(), request.language());
        AiFrame.Built built = null;
        Refused tooLarge = null;
        try {
            built = AiFrame.build(request.useCase(), request.language(), applied.content(), request.goal(), request.sources(),
                request.truncated(), properties.contextCharacters(), availability.model());
        } catch (AiFrame.TooLarge large) {
            tooLarge = new Refused(companyId, ApiProblemException.of(400, "ai.context_too_large"), "ai.context_too_large");
        }
        return new Draft(companyId, accountId, kind, request, availability.provider(), availability.model(), applied.label(),
            stamp(assignment, availability.provider(), availability.model(), applied.stampLabel()),
            store.configurationVector(companyId, request.useCase(), request.language(), !"use".equals(kind)), built, tooLarge);
    }

    /**
     * Writes the record of the start: the daily limits under the lock of the limits, then, for a plan made in another transaction,
     * the comparison of the configuration, then a context too large, then the record itself.
     */
    private Plan admit(Draft draft, boolean compare) {
        UUID companyId = draft.companyId();
        AiRequest request = draft.request();
        store.lockLimits(companyId);
        Limits limits = store.limits(companyId);
        Instant now = store.databaseNow();
        Instant day = LocalDate.ofInstant(now, ZoneOffset.UTC).atStartOfDay(ZoneOffset.UTC).toInstant();
        if (store.countSince(companyId, draft.accountId(), day) >= limits.personDaily()) {
            throw new Refused(companyId, ApiProblemException.of(429, "ai.daily_limit_person"), "ai.daily_limit_person");
        }
        if (store.countSince(companyId, null, day) >= limits.companyDaily()) {
            throw new Refused(companyId, ApiProblemException.of(429, "ai.daily_limit_company"), "ai.daily_limit_company");
        }
        if (compare && (configurationChanged(companyId, draft.kind(), request.useCase(), request.language(), draft.stamp()) != null
                // The last read is one statement over the whole configuration: the many reads above may mix two states, but nothing
                // committed up to this read stays unseen, and what changes after it is caught by the check before the send (TASK-157, F2).
                || !draft.vector().equals(store.configurationVector(companyId, request.useCase(), request.language(), !"use".equals(draft.kind()))))) {
            throw new Refused(companyId, ApiProblemException.of(409, "ai.configuration_changed"), "ai.configuration_changed");
        }
        if (draft.tooLarge() != null) {
            throw draft.tooLarge();
        }
        UUID runId = UUID.randomUUID();
        store.insertRun(new Run(runId, companyId, draft.accountId(), draft.kind(), request.useCase(), request.language(), request.projectId(),
            request.objectKind(), request.objectId(), request.objectVersion(), draft.applied(), draft.provider().id(), draft.model().id(),
            draft.model().modelKey(), draft.provider().dataPath().key(), draft.stamp(), "queued", null, draft.built().truncated(), null, null, now,
            null, false));
        String references = request.references() == null ? "null" : JSON.writeValueAsString(request.references());
        return new Plan(runId, companyId, draft.kind(), request.useCase(), request.language(), draft.provider(), draft.model(),
            draft.built().prompt(), draft.built().sourceIds(), references, draft.stamp(), "use".equals(draft.kind()) ? request.objectKind() : null);
    }

    /** The versions an execution depends on: assignment, access, model and the applied skill (TASK-129, F4). */
    static String stamp(Assignment assignment, AiProvider provider, AiModel model, String skillLabel) {
        return assignment.version() + "|" + provider.id() + ":" + provider.version() + "|" + model.id() + ":" + model.version() + "|" + skillLabel;
    }

    /**
     * {@code null} while the configuration of an execution is still the one it started with and still usable; otherwise
     * {@code ai.configuration_changed}. Turning an assignment off and on again counts as a change, because it raises the
     * version; so does a new version of the same model, another skill and a changed draft for a trial.
     */
    private String configurationChanged(UUID companyId, String kind, AiUseCase useCase, String language, String stamp) {
        if (stamp == null) {
            return "ai.configuration_changed";
        }
        boolean use = "use".equals(kind);
        Assignment assignment = store.assignments(companyId).get(useCase);
        ConfigService.Availability now = config.availability(companyId, assignment, use);
        if (!now.available()) {
            return "ai.configuration_changed";
        }
        SkillService.Applied skill = use ? skills.applied(companyId, useCase, language) : skills.forTrial(companyId, useCase, language);
        return stamp.equals(stamp(assignment, now.provider(), now.model(), skill.stampLabel())) ? null : "ai.configuration_changed";
    }

    private String configurationChanged(Run run) {
        return configurationChanged(run.companyId(), run.kind(), run.useCase(), run.language(), run.configStamp());
    }

    private static void validate(AiRequest request) {
        List<String> violations = new java.util.ArrayList<>();
        if (request == null || request.useCase() == null) {
            throw ApiProblemException.withViolations(400, "request.invalid", List.of("useCase.invalid"));
        }
        if (!SkillService.LANGUAGES.contains(request.language())) {
            violations.add("language.invalid");
        }
        if (request.goal() != null && request.goal().length() > GOAL_MAX) {
            violations.add("goal.invalid");
        }
        if (request.sources() == null || request.sources().isEmpty() || request.sources().size() > 500) {
            violations.add("sources.invalid");
        } else {
            HashSet<String> ids = new HashSet<>();
            for (AiSource source : request.sources()) {
                if (source == null || source.id() == null || !source.id().matches("S[1-9][0-9]{0,3}") || !ids.add(source.id()) || source.text() == null) {
                    violations.add("sources.invalid");
                    break;
                }
            }
        }
        if (!violations.isEmpty()) {
            throw ApiProblemException.withViolations(400, "request.invalid", violations);
        }
    }

    // ------------------------------------------------------------------------------------------------ execution

    private void submit(Plan plan) {
        Task task = new Task(plan);
        task.future = new FutureTask<>(task, null);
        pending.put(plan.runId(), task);
        try {
            executor.execute(task.future);
        } catch (RejectedExecutionException rejected) {
            if (task.drop()) {
                finish(plan.runId(), "failed", "ai.busy", null);
            }
        }
    }

    private void execute(Task task) {
        Plan plan = task.plan;
        if (!transaction.execute(status -> lockLive(plan.runId()) != null && store.markRunning(plan.runId()))) {
            finish(plan.runId(), "cancelled", null, null);
            return;
        }
        String before = transaction.execute(status -> configurationChanged(plan.companyId(), plan.kind(), plan.useCase(), plan.language(),
            plan.stamp()));
        if (before != null) {
            finish(plan.runId(), "failed", before, null);
            return;
        }
        long started = System.nanoTime();
        try {
            String key = config.key(plan.provider());
            if (task.abort != null || Thread.currentThread().isInterrupted()) {
                // TASK-130, F4: a cancellation that was already taken in must stop the execution before anything is sent.
                throw new AiHttp.Failure("ai.cancelled", null);
            }
            AiAdapters.Completion completion = counted(adapters.complete(plan.provider(), key, plan.model(), plan.prompt(), properties.timeout()),
                key);
            ObjectNode content;
            try {
                if (key != null && completion.text().contains(key)) {
                    // F2: an answer that repeats the key is never kept.
                    throw new KeyRepeated();
                }
                content = AiFormats.parse(plan.useCase(), completion.text(), new HashSet<>(plan.sourceIds()));
                if (key != null && AiFormats.mentions(content, key)) {
                    // TASK-130, F2: also what only the decoding or the cleaning turns into the key is never kept.
                    throw new KeyRepeated();
                }
                String problem = contentProblem(plan, content);
                if (problem != null) {
                    // TASK-127: the module of the use case refuses the answer, for example a wiki revision without its placeholders.
                    throw new AiFormats.Invalid(problem);
                }
            } catch (KeyRepeated repeated) {
                // TASK-138, F2: an answer that repeats the key keeps none of the counts its provider reported.
                finish(plan.runId(), "failed", repeated.code(), null);
                LOG.info("AI run {} answered outside the format: {}", plan.runId(), repeated.code());
                return;
            } catch (AiFormats.Invalid invalid) {
                finish(plan.runId(), "failed", invalid.code(), completion);
                LOG.info("AI run {} answered outside the format: {}", plan.runId(), invalid.code());
                return;
            }
            transaction.executeWithoutResult(status -> deliver(plan, completion, content));
        } catch (AiHttp.Failure failure) {
            Thread.interrupted();
            String abort = task.abort;
            boolean cancelled = "ai.cancelled".equals(failure.code());
            if (cancelled && abort != null) {
                finish(plan.runId(), "failed", abort, null);
            } else {
                finish(plan.runId(), cancelled ? "cancelled" : "failed", cancelled ? null : failure.code(), null);
            }
            LOG.info("AI run {} ended with {} after {} ms", plan.runId(), cancelled && abort != null ? abort : failure.code(),
                Duration.ofNanos(System.nanoTime() - started).toMillis());
        } catch (ConfigService.Unavailable unavailable) {
            finish(plan.runId(), "failed", unavailable.getMessage(), null);
        } catch (RuntimeException unexpected) {
            Thread.interrupted();
            LOG.warn("AI run {} failed unexpectedly: {}", plan.runId(), unexpected.getClass().getName());
            finish(plan.runId(), "failed", task.abort != null ? task.abort : "ai.internal_error", null);
        }
    }

    /** The first refusal of a guard of the use case and kind of object of the execution, or {@code null}. */
    private String contentProblem(Plan plan, ObjectNode content) {
        for (AiSuggestionGuard guard : guards) {
            if (plan.objectKind() != null && guard.useCase() == plan.useCase() && guard.objectKind().equals(plan.objectKind())) {
                String problem = guard.contentProblem(plan.references(), content);
                if (problem != null) {
                    return problem;
                }
            }
        }
        return null;
    }

    /** An answer that repeats the key; it ends like any answer outside the format, but without counts (TASK-138, F2). */
    private static final class KeyRepeated extends AiFormats.Invalid {
        private static final long serialVersionUID = 1L;

        KeyRepeated() {
            super("ai.invalid_output");
        }
    }

    /**
     * The counts a provider reported, without any whose decimal form contains the key (TASK-138, F2): a key of digits only is
     * allowed, and a provider could hand it back as a number of tokens, which the record of the execution shows its person.
     */
    static AiAdapters.Completion counted(AiAdapters.Completion completion, String key) {
        if (key == null) {
            return completion;
        }
        return new AiAdapters.Completion(completion.text(), safeCount(completion.inputTokens(), key), safeCount(completion.outputTokens(), key));
    }

    private static Integer safeCount(Integer count, String key) {
        return count == null || String.valueOf(count).contains(key) ? null : count;
    }

    /**
     * Keeps the suggestion if the execution is still open, was not cancelled and its configuration is unchanged (prüffall A14,
     * TASK-129, F4). The run row is locked first, which orders this against the deactivation of the account (F5).
     */
    private void deliver(Plan plan, AiAdapters.Completion completion, ObjectNode content) {
        // The suggestion lives by the clock of this process (its expiry is read with the same clock); the end of the run is the
        // time of the database, like its start (TASK-157, F4).
        Instant now = clock.instant();
        Run run = lockLive(plan.runId());
        if (run == null) {
            return;
        }
        if (run.cancelRequested()) {
            store.finish(run.id(), "cancelled", null, run.truncated(), completion.inputTokens(), completion.outputTokens(), store.databaseNow());
            return;
        }
        String changed = configurationChanged(run);
        if (changed != null) {
            store.finish(run.id(), "failed", changed, run.truncated(), completion.inputTokens(), completion.outputTokens(), store.databaseNow());
            return;
        }
        ObjectNode sources = JSON.createObjectNode();
        sources.set("ids", JSON.valueToTree(plan.sourceIds()));
        sources.set("references", JSON.readTree(plan.references()));
        store.insertSuggestion(run.id(), run.companyId(), run.accountId(), JSON.writeValueAsString(sources), JSON.writeValueAsString(content), now,
            now.plus(properties.keep()));
        store.finish(run.id(), "succeeded", null, run.truncated(), completion.inputTokens(), completion.outputTokens(), store.databaseNow());
    }

    /**
     * Locks an execution and returns it when it is still open and no older than the longest it can stay open; otherwise {@code null}
     * (TASK-155, F4). One that is open but reads as interrupted by its age (see {@link #effective}) is closed here with exactly the
     * end the clean up stores, the start plus that time, whatever its process was about to report: every writer of an outcome, the
     * start of a queued one, a result and a failure, uses this, so the answer of an old execution is the same before the clean up,
     * after it and after a late result of a process that still runs it.
     */
    private Run lockLive(UUID runId) {
        Run run = store.lockRun(runId).orElse(null);
        if (run == null || !run.open()) {
            return null;
        }
        Run read = effective(run, store.databaseNow());
        if (read.open()) {
            return run;
        }
        store.finish(runId, read.state(), read.code(), run.truncated(), null, null, read.finishedAt());
        return null;
    }

    /** Ends an open execution in a transaction of its own, also when called after the commit of another one. */
    private void finish(UUID runId, String state, String code, AiAdapters.Completion completion) {
        separate.executeWithoutResult(status -> {
            Run run = lockLive(runId);
            if (run == null) {
                return;
            }
            String finalState = run.cancelRequested() && !"succeeded".equals(state) ? "cancelled" : state;
            store.finish(runId, finalState, "cancelled".equals(finalState) ? null : code, run.truncated(),
                completion == null ? null : completion.inputTokens(), completion == null ? null : completion.outputTokens(), store.databaseNow());
        });
    }

    /**
     * After the commit of a change of the configuration the executions of the company in this process compare their versions; an
     * execution whose configuration changed ends with {@code ai.configuration_changed}, a running request is cancelled (F4).
     */
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    void configurationChanged(AiConfigurationChanged event) {
        for (Task task : List.copyOf(pending.values())) {
            Plan plan = task.plan;
            if (!plan.companyId().equals(event.companyId())) {
                continue;
            }
            String changed = separate.execute(status -> configurationChanged(plan.companyId(), plan.kind(), plan.useCase(), plan.language(),
                plan.stamp()));
            if (changed != null) {
                task.stop(changed);
            }
        }
    }

    // ------------------------------------------------------------------------------------------------ reading and cancelling

    /**
     * An execution of the person; another one answers 404 like an unknown one. The record, the suggestion, the configuration, the
     * rights and the check of the sources are read in one snapshot of the database (TASK-153, F2); inside a snapshot of the caller
     * the reading joins it, so a route that decides on more than the suggestion decides on the same state.
     */
    public View read(AccessContext actor, UUID runId) {
        return snapshots.execute(status -> load(actor, runId).view());
    }

    /**
     * The view of an execution together with the references of its suggestion, taken from one reading of the suggestion row and
     * one moment read after it (TASK-149, F3; TASK-150, F4). The references are present only for a suggestion that is still valid in time: after its expiry
     * the answer is {@code ai.suggestion_expired} whether the clean up already deleted the row or not, and never depends on that
     * recurring task.
     */
    private Loaded load(AccessContext actor, UUID runId) {
        AiAccess.internal(actor);
        Run recorded = store.run(runId).filter(r -> r.accountId().equals(actor.userId()) && r.companyId().equals(actor.companyId()))
            .orElseThrow(() -> ApiProblemException.of(404, "ai.run_not_found"));
        // TASK-153, F4: an open execution no process finishes any more reads as interrupted by its age alone, as the clean up ends it.
        Run run = effective(recorded, store.databaseNow());
        if (!"succeeded".equals(run.state())) {
            return new Loaded(new View(run, null, null), null);
        }
        Optional<AiStore.Suggestion> row = store.suggestion(runId);
        // TASK-150, F4: the clock is read after the row. The clean up deletes only suggestions expired for CLEAN_UP_GRACE already,
        // so a row read here that is expired by this clock answers expired, and a row the clean up deleted was expired by this
        // clock too; both orders of reading and cleaning give the same answer, also with clocks of the processes apart by less
        // than the grace.
        Instant now = clock.instant();
        Optional<AiStore.Suggestion> suggestion = row.filter(s -> s.expiresAt().isAfter(now));
        if (suggestion.isEmpty()) {
            return new Loaded(new View(run, null, "ai.suggestion_expired"), null);
        }
        // TASK-148, F3: the references also of an invalid suggestion, so a take over can tell a changed revision or version from
        // another invalidation; they carry numbers and digests only, never content.
        JsonNode stored = JSON.readTree(suggestion.get().sources()).path("references");
        String changed = configurationChanged(run);
        if (changed != null) {
            return new Loaded(new View(run, null, changed), stored);
        }
        if ("use".equals(run.kind())) {
            if (run.projectId() == null || !access.mayUse(actor, run.projectId())) {
                return new Loaded(new View(run, null, "ai.rights_changed"), stored);
            }
            JsonNode references = stored;
            boolean guarded = false;
            for (AiSuggestionGuard guard : guards) {
                if (guard.useCase() != run.useCase() || !guard.objectKind().equals(run.objectKind())) {
                    continue;
                }
                guarded = true;
                if (!guard.stillValid(actor, run.projectId(), run.objectKind(), run.objectId(), run.objectVersion(),
                        JSON.writeValueAsString(references))) {
                    return new Loaded(new View(run, null, "ai.source_changed"), stored);
                }
            }
            if (!guarded) {
                // F8: without a responsible guard of its use case no content leaves the foundation.
                return new Loaded(new View(run, null, "ai.source_unchecked"), stored);
            }
        } else if (!access.holdsManage()) {
            return new Loaded(new View(run, null, "ai.rights_changed"), stored);
        }
        return new Loaded(new View(run, JSON.readTree(suggestion.get().content()), null), stored);
    }

    /**
     * A view with the references of its suggestion: Java {@code null} when the suggestion is expired, gone or the execution did not
     * succeed; otherwise the node of the stored record, which is a missing node or a JSON null for a broken record (TASK-159, F1).
     */
    private record Loaded(View view, JsonNode references) {
    }

    @Override
    public Suggestion suggestion(AccessContext actor, UUID runId) {
        return snapshots.execute(status -> {
            Loaded loaded = load(actor, runId);
            View view = loaded.view();
            Run run = view.run();
            return new Suggestion(run.useCase(), run.objectKind(), run.objectId(), run.language(), run.state(), run.code(), view.content(),
                loaded.references(), view.invalid());
        });
    }

    /** Cancels an execution of the person that is still waiting or running; a finished one stays as it is. */
    public View cancel(AccessContext actor, UUID runId) {
        AiAccess.internal(actor);
        transaction.executeWithoutResult(status -> {
            Run recorded = store.lockRun(runId).filter(r -> r.accountId().equals(actor.userId()) && r.companyId().equals(actor.companyId()))
                .orElseThrow(() -> ApiProblemException.of(404, "ai.run_not_found"));
            Run run = effective(recorded, store.databaseNow());
            // TASK-153, F4: an execution that reads as interrupted is no longer open, so cancelling it changes nothing of its outcome.
            if (run.open()) {
                store.requestCancel(runId);
                if ("queued".equals(run.state())) {
                    store.finish(runId, "cancelled", null, run.truncated(), null, null, store.databaseNow());
                }
            } else if (recorded.open()) {
                // TASK-157, F4: the row is still stored open, and the task dropped below leaves no worker that would close it; the
                // cancel writes the end the clean up would write, so the row is closed at once and the clean up finds nothing to do.
                store.finish(runId, run.state(), run.code(), run.truncated(), null, null, run.finishedAt());
            }
        });
        Task task = pending.get(runId);
        if (task != null && !task.drop() && task.future != null) {
            task.future.cancel(true);
        }
        return transaction.execute(status -> new View(effective(store.run(runId).orElseThrow(), store.databaseNow()), null, null));
    }

    // ------------------------------------------------------------------------------------------------ administration

    /** The record of the company, newest first, with {@code ai.manage}; one more than a page of 200 tells of a next page (H2). */
    @Transactional
    public List<Run> records(Instant beforeAt, UUID beforeId, int limit) {
        UUID companyId = access.requireManage();
        List<Run> runs = store.runs(companyId, beforeAt, beforeId, Math.max(1, Math.min(limit, 201)));
        Instant now = store.databaseNow();
        return runs.stream().map(run -> effective(run, now)).toList();
    }

    /** Executions and reported tokens per day and use case of the last days, with {@code ai.manage}. */
    @Transactional
    public List<Usage> usage(int days) {
        UUID companyId = access.requireManage();
        Instant from = LocalDate.ofInstant(store.databaseNow(), ZoneOffset.UTC).minusDays(Math.max(0, Math.min(days, 90) - 1L))
            .atStartOfDay(ZoneOffset.UTC).toInstant();
        return store.usage(companyId, from);
    }

    /** Executions of the person and of the company today (UTC), for the display of the limits. */
    @Transactional
    public long[] countToday(UUID accountId) {
        UUID companyId = access.company();
        Instant day = LocalDate.ofInstant(store.databaseNow(), ZoneOffset.UTC).atStartOfDay(ZoneOffset.UTC).toInstant();
        return new long[] { store.countSince(companyId, accountId, day), store.countSince(companyId, null, day) };
    }

    /**
     * The deactivation of an account, in its transaction (TASK-129, F5): it first ends the open executions of the person under
     * their row locks, so a late result finds them closed and is never kept, then removes the suggestions; after the commit the
     * requests of this process are cancelled.
     */
    @EventListener
    void deactivated(AccountDeactivated event) {
        List<UUID> open = store.failOpenOf(event.accountId(), "ai.account_deactivated", longest());
        store.deleteSuggestionsOf(event.accountId());
        if (open.isEmpty()) {
            return;
        }
        Runnable stop = () -> open.forEach(id -> {
            Task task = pending.get(id);
            if (task != null) {
                task.stop("ai.account_deactivated");
            }
        });
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    stop.run();
                }
            });
        } else {
            stop.run();
        }
    }

    /**
     * How long an expired suggestion stays in the table before the clean up deletes it (TASK-150, F4). Its content is never handed
     * out after the expiry; the grace only makes the answer at the expiry independent of when the clean up runs.
     */
    static final Duration CLEAN_UP_GRACE = Duration.ofSeconds(60);

    /** The longest an execution can stay open: every place of the line and the running ones at the longest time limit, and some reserve. */
    private Duration longest() {
        return properties.timeout().multipliedBy(properties.waiting() + 2L).plusMinutes(5);
    }

    /**
     * An execution as it reads now (TASK-153, F4): an open one older than the longest it can stay open is interrupted, with the
     * end the clean up gives it, the start plus that time. The answer so never depends on whether the recurring clean up ran
     * already; it changes only with time, as the clean up would. The time is that of the database (TASK-157, F4), the same for
     * every reader, writer and the clean up, so the clock of the process that answers or cleans up never changes the answer.
     */
    private Run effective(Run run, Instant now) {
        Duration longest = longest();
        if (!run.open() || !run.startedAt().isBefore(now.minus(longest))) {
            return run;
        }
        return new Run(run.id(), run.companyId(), run.accountId(), run.kind(), run.useCase(), run.language(), run.projectId(), run.objectKind(),
            run.objectId(), run.objectVersion(), run.skillVersion(), run.providerId(), run.modelId(), run.modelKey(), run.dataPath(), run.configStamp(),
            "failed", "ai.interrupted", run.truncated(), run.inputTokens(), run.outputTokens(), run.startedAt(), run.startedAt().plus(longest),
            run.cancelRequested());
    }

    /** The clean up of the recurring task: expired suggestions and executions no process finishes any more. */
    public void cleanUp() {
        Instant now = clock.instant();
        Duration longest = longest();
        transaction.executeWithoutResult(status -> {
            int deleted = store.deleteExpired(now.minus(CLEAN_UP_GRACE));
            // TASK-157, F4: the age is judged by the clock of the database, as every read judges it, never by this process.
            int stale = store.failStale(longest);
            if (deleted > 0 || stale > 0) {
                LOG.info("AI clean up removed {} suggestions and ended {} interrupted runs", deleted, stale);
            }
        });
    }
}
