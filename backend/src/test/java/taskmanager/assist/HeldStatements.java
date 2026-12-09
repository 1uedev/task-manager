package taskmanager.assist;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;
import javax.sql.DataSource;
import org.springframework.beans.factory.config.BeanPostProcessor;

/**
 * TASK-148, F2 and TASK-149, F2: holds one SQL statement of a request right after it was executed, without a hook in the product code. The data
 * source of the test context hands out connections whose prepared statements, when armed and when their SQL matches, wait after
 * {@code executeQuery} until the test releases them. Under {@code READ COMMITTED} every statement reads its own state of the
 * database, so a save the test commits while the statement is held is visible to every later statement of the same transaction
 * and to none before. Without an armed test the data source works unchanged.
 */
public class HeldStatements implements BeanPostProcessor {
    private static volatile Predicate<String> armed;
    private static volatile CountDownLatch held = new CountDownLatch(0);
    private static volatile CountDownLatch release = new CountDownLatch(0);
    private static volatile String heldSql;
    private static volatile Predicate<String> repeating;
    private static volatile Runnable disturbance;
    private static volatile String isolationOnly;
    private static volatile Predicate<String> failing;
    private static volatile String failingState;
    private static final java.util.concurrent.atomic.AtomicInteger DISTURBED = new java.util.concurrent.atomic.AtomicInteger();
    private static final java.util.List<String> RECORDED = new java.util.concurrent.CopyOnWriteArrayList<>();
    private static volatile boolean recording;
    private static final ThreadLocal<Boolean> INSIDE = ThreadLocal.withInitial(() -> false);

    /** Holds the next statement whose SQL matches, once. */
    public static void arm(Predicate<String> sql) {
        held = new CountDownLatch(1);
        release = new CountDownLatch(1);
        heldSql = null;
        armed = sql;
    }

    /**
     * TASK-149, F2: runs the action in the thread of the request right after every query whose SQL matches, as often as it
     * matches, until {@link #stopDisturbing()}. The action commits a change through another connection, so a test can change the
     * state between any two statements of every pass of a read and count how often it was disturbed.
     */
    public static void disturbEvery(Predicate<String> sql, Runnable action) {
        DISTURBED.set(0);
        disturbance = action;
        repeating = sql;
    }

    /**
     * TASK-155, F2: like {@link #disturbEvery}, but only for a query that runs in a transaction the connection reports with the
     * given isolation ({@code repeatable read} for the snapshot of the decision), so the authentication that read the same table
     * before is not mistaken for the point inside the decision.
     */
    public static void disturbEveryIn(String isolation, Predicate<String> sql, Runnable action) {
        isolationOnly = isolation;
        disturbEvery(sql, action);
    }

    /**
     * TASK-149, F2: the next query whose SQL matches fails once, in the thread of the request, with a database error of the given
     * SQL state (55P03 lock wait expired, 40P01 deadlock, 40001 serialization failure, or any other). The statement itself has run;
     * the error comes where the driver would report it. Answers through {@link #failed()} whether it did.
     */
    public static void failNext(Predicate<String> sql, String sqlState) {
        failed.set(false);
        failingState = sqlState;
        failing = sql;
    }

    private static final java.util.concurrent.atomic.AtomicBoolean failed = new java.util.concurrent.atomic.AtomicBoolean();

    /** Ends the injected failure and answers whether it was thrown. */
    public static boolean failed() {
        failing = null;
        return failed.get();
    }

    private static void failIfDue(String sql) throws java.sql.SQLException {
        Predicate<String> predicate = failing;
        if (predicate == null || INSIDE.get() || !predicate.test(sql)) {
            return;
        }
        synchronized (HeldStatements.class) {
            if (failing != predicate) {
                return;
            }
            failing = null;
        }
        failed.set(true);
        throw new java.sql.SQLException("synthetic failure of the test", failingState);
    }

    /** Ends the disturbance and answers how often it ran. */
    public static int stopDisturbing() {
        repeating = null;
        disturbance = null;
        isolationOnly = null;
        return DISTURBED.get();
    }

    /**
     * Whether the given action, started in another thread, is waiting for a lock: it answers {@code true} as soon as PostgreSQL
     * shows a backend of this database that the call that holds the disturbance blocks (the lock graph, not a time window) and {@code false} as soon as
     * the action finished without ever being seen waiting. Fails when it does neither within twenty seconds (TASK-157, F2).
     */
    public static boolean waitsForALockOrFinishes(java.util.concurrent.Future<?> action, org.springframework.jdbc.core.JdbcTemplate jdbc)
            throws Exception {
        long until = System.nanoTime() + java.util.concurrent.TimeUnit.SECONDS.toNanos(20);
        while (true) {
            if (action.isDone()) {
                action.get();
                return false;
            }
            // Only a backend that waits for the holder counts (TASK-157, review H3): another session that waits for some lock, such as a
            // background execution or the clean up, says nothing about the action under test.
            Integer waiting = jdbc.queryForObject("select count(*) from pg_stat_activity where datname = current_database() and ? = any(pg_blocking_pids(pid))",
                Integer.class, HOLDER.get());
            if (waiting != null && waiting > 0) {
                return true;
            }
            if (System.nanoTime() > until) {
                throw new AssertionError("the action neither finished nor waits for a lock");
            }
            Thread.sleep(5);
        }
    }

    /** Records the SQL of every executed query and update from now on. */
    public static void record() {
        RECORDED.clear();
        READS.clear();
        recording = true;
    }

    /**
     * TASK-150, F2 (report): one executed statement with what the connection said right after it, in the same transaction: its
     * isolation level and the virtual transaction it ran in, so a test sees the boundaries of transactions and the isolation that
     * really applied instead of a text it passes itself.
     */
    public record Read(String sql, String isolation, String transaction, String caller) {
        /** A statement of a hand built recording whose caller is not told. */
        public Read(String sql, String isolation, String transaction) {
            this(sql, isolation, transaction, "unknown");
        }
    }

    /** The frame that makes a statement the authentication of the request: the filter that runs before the route (TASK-157, F2). */
    private static final String FILTER = "taskmanager.identity.web.AuthenticationFilter";

    /**
     * The frame of the check of the rights revision and the session end that every route makes first, in the entry of its controller
     * ({@code AssistRequests.actor}); it reads in a transaction of its own before the snapshot and is part of the authentication.
     */
    private static final String ENTRY = "taskmanager.RequestPermissionContexts";

    /** The frame of the servlet that calls the route; the filter calls the chain itself, so everything of the route runs below both. */
    private static final String DISPATCHER = "org.springframework.web.servlet.DispatcherServlet";

    /**
     * {@code authentication} for a statement of the authentication filter itself or of the entry check of the rights revision,
     * {@code route} for everything else (TASK-157, F2, review C1): the filter calls the rest of the chain from inside, so the
     * filter on the stack alone says nothing; below the dispatcher servlet a statement belongs to the route unless it is that entry
     * check.
     */
    static String callerOf(java.util.List<String> classNames) {
        boolean authentication = classNames.contains(ENTRY) || classNames.contains(FILTER) && !classNames.contains(DISPATCHER);
        return authentication ? "authentication" : "route";
    }

    private static String caller() {
        return callerOf(StackWalker.getInstance().walk(frames -> frames.map(StackWalker.StackFrame::getClassName).toList()));
    }

    private static final java.util.List<Read> READS = new java.util.concurrent.CopyOnWriteArrayList<>();

    /** Stops recording and answers the statements with isolation and transaction in the order they ran. */
    public static java.util.List<Read> recordedReads() {
        recording = false;
        return java.util.List.copyOf(READS);
    }

    /** The isolation level and the virtual transaction of the connection, read through a plain statement nobody records. */
    private static Read observed(String sql, PreparedStatement statement) {
        try (java.sql.Statement probe = statement.getConnection().createStatement();
             java.sql.ResultSet row = probe.executeQuery("select current_setting('transaction_isolation'), (select virtualtransaction "
                 + "from pg_locks where locktype = 'virtualxid' and pid = pg_backend_pid() and granted limit 1)")) {
            row.next();
            return new Read(sql, row.getString(1), row.getString(2), caller());
        } catch (java.sql.SQLException failed) {
            return new Read(sql, "unknown", "unknown", caller());
        }
    }

    /** Stops recording and answers the SQL in the order it ran. */
    public static java.util.List<String> recorded() {
        recording = false;
        return java.util.List.copyOf(RECORDED);
    }

    /** Waits until a statement is held and returns its SQL; fails after 10 seconds. */
    public static String awaitHeld() throws InterruptedException {
        if (!held.await(10, TimeUnit.SECONDS)) {
            throw new AssertionError("no statement was held");
        }
        return heldSql;
    }

    /** Lets the held statement go on. */
    public static void release() {
        armed = null;
        release.countDown();
    }

    @Override
    public Object postProcessAfterInitialization(Object bean, String beanName) {
        if (bean instanceof DataSource real) {
            return proxy(DataSource.class, real, (method, args, result) -> result instanceof Connection connection
                ? proxy(Connection.class, connection, HeldStatements::statement) : result);
        }
        return bean;
    }

    private static Object statement(java.lang.reflect.Method method, Object[] args, Object result) {
        if (result instanceof PreparedStatement statement && "prepareStatement".equals(method.getName()) && args != null
                && args.length > 0 && args[0] instanceof String sql) {
            return proxy(PreparedStatement.class, statement, (m, a, r) -> {
                if (("executeQuery".equals(m.getName()) || "executeUpdate".equals(m.getName()) || "execute".equals(m.getName()))
                        && (a == null || a.length == 0)) {
                    if (recording) {
                        RECORDED.add(sql);
                        READS.add(observed(sql, statement));
                    }
                    if ("executeQuery".equals(m.getName())) {
                        failIfDue(sql);
                        disturb(sql, statement);
                        hold(sql);
                    }
                }
                return r;
            });
        }
        return result;
    }

    /** The database backend of the call whose statement the disturbance ran in: the one the disturbing action must wait for. */
    private static final java.util.concurrent.atomic.AtomicInteger HOLDER = new java.util.concurrent.atomic.AtomicInteger();

    /** Names the backend the action under test must wait for, for a test of {@link #waitsForALockOrFinishes} itself. */
    static void holderIs(int pid) {
        HOLDER.set(pid);
    }

    private static int backendPid(PreparedStatement statement) {
        try (java.sql.Statement probe = statement.getConnection().createStatement(); java.sql.ResultSet row = probe.executeQuery("select pg_backend_pid()")) {
            row.next();
            return row.getInt(1);
        } catch (java.sql.SQLException failed) {
            throw new IllegalStateException(failed);
        }
    }

    private static void disturb(String sql, PreparedStatement statement) {
        Predicate<String> predicate = repeating;
        Runnable action = disturbance;
        if (predicate == null || action == null || INSIDE.get() || !predicate.test(sql)) {
            return;
        }
        String only = isolationOnly;
        if (only != null && !observed(sql, statement).isolation().equals(only)) {
            return;
        }
        HOLDER.set(backendPid(statement));
        INSIDE.set(true);
        try {
            DISTURBED.incrementAndGet();
            // In a thread of its own: a JdbcTemplate call of the action would otherwise use the connection and the transaction of
            // the request, and the change would not be one of someone else.
            java.util.concurrent.atomic.AtomicReference<Throwable> failure = new java.util.concurrent.atomic.AtomicReference<>();
            Thread other = new Thread(() -> {
                try {
                    action.run();
                } catch (Throwable thrown) {
                    failure.set(thrown);
                }
            }, "disturbance");
            other.start();
            try {
                other.join(30_000);
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
            }
            if (other.isAlive()) {
                throw new IllegalStateException("the disturbance did not end");
            }
            if (failure.get() != null) {
                throw new IllegalStateException("the disturbance failed", failure.get());
            }
        } finally {
            INSIDE.set(false);
        }
    }

    private static void hold(String sql) {
        Predicate<String> predicate = armed;
        if (predicate == null || !predicate.test(sql)) {
            return;
        }
        synchronized (HeldStatements.class) {
            if (armed != predicate) {
                return;
            }
            armed = null;
        }
        heldSql = sql;
        CountDownLatch waiting = release;
        held.countDown();
        try {
            if (!waiting.await(10, TimeUnit.SECONDS)) {
                throw new IllegalStateException("the held statement was never released");
            }
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        }
    }

    private interface After {
        Object apply(java.lang.reflect.Method method, Object[] args, Object result) throws Exception;
    }

    @SuppressWarnings("unchecked")
    private static <T> T proxy(Class<T> type, T real, After after) {
        InvocationHandler handler = (self, method, args) -> {
            Object result;
            try {
                result = method.invoke(real, args);
            } catch (InvocationTargetException failure) {
                throw failure.getCause();
            }
            return after.apply(method, args, result);
        };
        return (T) Proxy.newProxyInstance(HeldStatements.class.getClassLoader(), new Class<?>[] { type }, handler);
    }
}
