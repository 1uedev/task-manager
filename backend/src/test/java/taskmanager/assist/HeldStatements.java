package taskmanager.assist;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.sql.CallableStatement;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.Statement;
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
     * TASK-158, F2.2: wraps an action so that it runs in one transaction whose backend carries {@code label} as its application
     * name. The lock graph then names the backend of exactly this action ({@link #waitsForALockOrFinishes}), not just any backend
     * that waits for the same holder.
     */
    public static Runnable labelled(org.springframework.transaction.PlatformTransactionManager transactions,
            org.springframework.jdbc.core.JdbcTemplate jdbc, String label, Runnable action) {
        return () -> new org.springframework.transaction.support.TransactionTemplate(transactions).executeWithoutResult(status -> {
            jdbc.queryForObject("select set_config('application_name', ?, true)", String.class, label);
            action.run();
        });
    }

    /**
     * Whether the given action, started in another thread and wrapped by {@link #labelled} with {@code label}, is waiting for a
     * lock: it answers {@code true} as soon as PostgreSQL shows the backend of that action (the one that carries the label) blocked, directly or
     * through other waiters, by the call that holds the disturbance, and {@code false} as soon as the action finished without ever being seen waiting. A backend of
     * another operation that waits for the same holder says nothing about the action. Fails when it does neither within twenty seconds
     * (TASK-157, F2; TASK-158, F2.2).
     */
    public static boolean waitsForALockOrFinishes(java.util.concurrent.Future<?> action, org.springframework.jdbc.core.JdbcTemplate jdbc,
            String label) throws Exception {
        long until = System.nanoTime() + java.util.concurrent.TimeUnit.SECONDS.toNanos(20);
        while (true) {
            if (action.isDone()) {
                action.get();
                return false;
            }
            // The backend of the action is blocked by the holder directly or behind another waiter of the same row, which the holder
            // blocks in turn (a row lock queues its waiters), so the chain of blockers is followed.
            Integer waiting = jdbc.queryForObject("with recursive chain(pid) as ("
                + " select b from pg_stat_activity p cross join lateral unnest(pg_blocking_pids(p.pid)) as b"
                + " where p.datname = current_database() and p.application_name = ?"
                + " union select b from chain c cross join lateral unnest(pg_blocking_pids(c.pid)) as b)"
                + " select count(*) from chain where pid = ?", Integer.class, label, HOLDER.get());
            if (waiting != null && waiting > 0) {
                return true;
            }
            if (System.nanoTime() > until) {
                throw new AssertionError("the action neither finished nor waits for a lock");
            }
            Thread.sleep(5);
        }
    }

    /** The number of the current recording; a result set remembers the recording it was opened under (TASK-160, F1). */
    private static volatile int generation;

    /** Records the SQL of every executed query and update from now on. */
    public static void record() {
        RECORDED.clear();
        READS.clear();
        generation++;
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

    /**
     * The one text of the observation the instrument runs itself before an execution: the isolation level and the virtual transaction
     * of the connection. {@code JdbcSurfaceTest} accepts exactly this text on the wire and nothing that only starts with it.
     */
    static final String OBSERVATION = "select current_setting('transaction_isolation'), (select virtualtransaction "
        + "from pg_locks where locktype = 'virtualxid' and pid = pg_backend_pid() and granted limit 1)";

    /** The isolation level and the virtual transaction of the connection, read through a plain statement nobody records. */
    private static Read observed(String sql, Statement statement) {
        try (java.sql.Statement probe = statement.getConnection().createStatement();
             java.sql.ResultSet row = probe.executeQuery(OBSERVATION)) {
            row.next();
            return new Read(sql, row.getString(1), row.getString(2), caller());
        } catch (java.sql.SQLException failed) {
            return new Read(sql, "unknown", "unknown", caller());
        }
    }

    /** The SQL recorded so far, in the order it ran, without ending the recording (TASK-162, F1: a wire proof reads it per move). */
    static java.util.List<String> recordedSoFar() {
        return java.util.List.copyOf(RECORDED);
    }

    /** Whether a recording runs (TASK-162, F1: a wire proof checks that the check of a move does not end it). */
    static boolean isRecording() {
        return recording;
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
            return proxy(DataSource.class, real, null, (self, method, args, result) -> handedOut(result));
        }
        return bean;
    }

    /**
     * TASK-158, F2.3 (separate review C3) and TASK-159, F2: every JDBC object a call hands out is handed out as an observed one,
     * whatever way it was reached: a connection from the data source, a connection builder, the metadata or a statement, a statement
     * of any kind, a result set, the metadata of a result set or of the parameters, an array, a large object, a SQL/XML value. A
     * result set that no observed statement made (the ones of the metadata and of an array) answers {@code getStatement} with a
     * refusal while recording; a statement that no observed connection made refuses every execution whose SQL it does not know. What
     * the driver runs by itself without a statement of the application is refused by {@link JdbcSurface} before the driver is called.
     */
    private static Object handedOut(Object result) {
        if (result == null || Proxy.isProxyClass(result.getClass()) && Proxy.getInvocationHandler(result) instanceof Observed) {
            return result;
        }
        if (result instanceof Connection connection) {
            return proxy(Connection.class, connection, null, HeldStatements::connection);
        }
        if (result instanceof java.sql.ConnectionBuilder builder) {
            return proxy(java.sql.ConnectionBuilder.class, builder, null, (self, method, args, built) -> built == builder ? self : handedOut(built));
        }
        if (result instanceof java.sql.DatabaseMetaData metadata) {
            return proxy(java.sql.DatabaseMetaData.class, metadata, null, (me, m, a, r) -> r instanceof java.sql.ResultSet rows ? resultSet(rows, null, null) : handedOut(r));
        }
        if (result instanceof java.sql.ResultSet rows) {
            return resultSet(rows, null, null);
        }
        if (result instanceof java.sql.ResultSetMetaData metadata) {
            return proxy(java.sql.ResultSetMetaData.class, metadata, null, (me, m, a, r) -> handedOut(r));
        }
        if (result instanceof java.sql.ParameterMetaData metadata) {
            return proxy(java.sql.ParameterMetaData.class, metadata, null, (me, m, a, r) -> handedOut(r));
        }
        if (result instanceof java.sql.Array array) {
            return proxy(java.sql.Array.class, array, null, (me, m, a, r) -> r instanceof java.sql.ResultSet rows ? resultSet(rows, null, null) : handedOut(r));
        }
        if (result instanceof java.sql.NClob lob) {
            return proxy(java.sql.NClob.class, lob, null, (me, m, a, r) -> handedOut(r));
        }
        if (result instanceof java.sql.Clob lob) {
            return proxy(java.sql.Clob.class, lob, null, (me, m, a, r) -> handedOut(r));
        }
        if (result instanceof java.sql.Blob lob) {
            return proxy(java.sql.Blob.class, lob, null, (me, m, a, r) -> handedOut(r));
        }
        if (result instanceof java.sql.SQLXML xml) {
            return proxy(java.sql.SQLXML.class, xml, null, (me, m, a, r) -> handedOut(r));
        }
        if (result instanceof java.sql.Struct struct) {
            return proxy(java.sql.Struct.class, struct, null, (me, m, a, r) -> handedOut(r));
        }
        if (result instanceof java.sql.Ref ref) {
            return proxy(java.sql.Ref.class, ref, null, (me, m, a, r) -> handedOut(r));
        }
        if (result instanceof java.sql.RowId id) {
            return proxy(java.sql.RowId.class, id, null, (me, m, a, r) -> handedOut(r));
        }
        if (result instanceof CallableStatement call) {
            return statementOf(CallableStatement.class, call, null);
        }
        if (result instanceof PreparedStatement statement) {
            return statementOf(PreparedStatement.class, statement, null);
        }
        if (result instanceof Statement statement) {
            return statementOf(Statement.class, statement, null);
        }
        return result;
    }

    /**
     * What a connection hands out: statements, callable statements, the metadata and the rest through {@link #handedOut}. The SQL
     * of a prepared or callable statement is given when it is prepared; a plain statement gets its SQL at the call.
     */
    private static Object connection(Object self, java.lang.reflect.Method method, Object[] args, Object result) {
        String name = method.getName();
        String sql = args != null && args.length > 0 && args[0] instanceof String text ? text : null;
        if (result instanceof CallableStatement call && "prepareCall".equals(name) && sql != null) {
            return statementOf(CallableStatement.class, call, sql);
        }
        if (result instanceof PreparedStatement statement && "prepareStatement".equals(name) && sql != null) {
            return statementOf(PreparedStatement.class, statement, sql);
        }
        if (result instanceof Statement statement && "createStatement".equals(name)) {
            return statementOf(Statement.class, statement, null);
        }
        return handedOut(result);
    }

    /**
     * A result set whose statement is the observed one that made it ({@code owner}), or refused while recording when there is none.
     * A cursor handed out as a value is fetched by a statement of the driver nobody observes: {@code getObject} of such a column is
     * refused before the driver is called (TASK-159, F2).
     */
    private static java.sql.ResultSet resultSet(java.sql.ResultSet rows, Statement owner, Opening opening) {
        // How and under which recording the cursor of this result set was opened belongs to the execution that made it and not to
        // the proxy: the driver hands out the same result set again from getResultSet, and a proxy made then must not count as one
        // opened under the recording that runs now (TASK-160, separate review C1). A result set no observed execution made (the
        // ones of the metadata and of an array) counts as opened before every recording, and holds a cursor when its fetch size says so.
        Opening opened = opening != null ? opening : new Opening(-1, mayContinue(rows));
        int openedUnder = opened.recording();
        boolean cursor = opened.cursor();
        return proxyOf(java.sql.ResultSet.class, rows, new Hook() {
            @Override
            public void before(Object self, java.lang.reflect.Method method, Object[] args) {
                if (recording && "getObject".equals(method.getName()) && args != null && args.length > 0) {
                    refuseCursor(rows, args[0]);
                }
                if (recording && openedUnder != generation && JdbcSurface.POSITIONING.contains(method.getName()) && cursor) {
                    throw new IllegalStateException("ResultSet." + method.getName() + " is refused while the statements are recorded: "
                        + JdbcSurface.CONTINUATION);
                }
            }

            @Override
            public Object after(Object self, java.lang.reflect.Method method, Object[] args, Object result) {
                if ("getStatement".equals(method.getName())) {
                    if (owner != null) {
                        return owner;
                    }
                    if (recording && result != null) {
                        throw new IllegalStateException("the statement of this result set is not observed");
                    }
                }
                return handedOut(result);
            }
        });
    }

    /**
     * How the result sets of one execution were opened (TASK-160, F1): the number of the recording that was running when the
     * statement was executed (-1: none) and whether a cursor can be open. The driver fetches a result in blocks only when a fetch
     * size is set when the statement runs; a fetch size set later changes the size of the next block and nothing about the cursor,
     * which the driver continues with an Execute whatever size is set then (own review S9). A statement with a fetch size is
     * taken to hold a cursor also in autocommit, where the driver makes none: the refusal is strict, never lenient.
     */
    private record Opening(int recording, boolean cursor) {
    }

    private static Opening openingOf(Statement statement) {
        boolean cursor;
        try {
            cursor = statement.getFetchSize() > 0;
        } catch (java.sql.SQLException unreadable) {
            cursor = true;
        }
        return new Opening(recording ? generation : -1, cursor);
    }

    /** Whether a result set that no observed execution made may hold a cursor, from its own fetch size. */
    private static boolean mayContinue(java.sql.ResultSet rows) {
        try {
            return rows.getFetchSize() > 0;
        } catch (java.sql.SQLException closed) {
            return false;
        }
    }

    private static void refuseCursor(java.sql.ResultSet rows, Object column) {
        try {
            int index = column instanceof Integer number ? number : rows.findColumn((String) column);
            java.sql.ResultSetMetaData metadata = rows.getMetaData();
            if (metadata != null && metadata.getColumnType(index) == java.sql.Types.REF_CURSOR) {
                throw new IllegalStateException("ResultSet.getObject is refused while the statements are recorded: " + JdbcSurface.CURSOR);
            }
        } catch (java.sql.SQLException | ClassCastException unusable) {
            // an unknown column or label: the driver reports it itself and runs nothing
        }
    }

    private static final java.util.Set<String> EXECUTIONS = java.util.Set.of("executeQuery", "executeUpdate", "execute", "executeLargeUpdate");

    private static final java.util.Set<String> BATCHES = java.util.Set.of("executeBatch", "executeLargeBatch");

    /**
     * The observation of a statement of any kind. A prepared or callable statement has its SQL ({@code sql}); a plain one gets it at
     * the call, and a batch records what was added when it runs. <strong>Every</strong> execution that is given a text records that
     * text, whatever the kind of statement: the driver runs the text it is given for the overloads of a prepared statement that it
     * does not override (TASK-159, F2). The execution is recorded <em>before</em> the real call, so a statement the server refuses is
     * in the report like one that ran (a refused write is exactly what the report must show). A prepared or callable statement
     * whose SQL is not known (one that no observed connection prepared) refuses to execute while recording.
     */
    private static <T extends Statement> T statementOf(Class<T> type, T real, String sql) {
        java.util.concurrent.atomic.AtomicInteger added = new java.util.concurrent.atomic.AtomicInteger();
        java.util.List<String> batch = new java.util.ArrayList<>();
        // the opening of the last execution of this statement: every result set it hands out afterwards, however often and through
        // whatever proxy, belongs to that execution
        java.util.concurrent.atomic.AtomicReference<Opening> opening = new java.util.concurrent.atomic.AtomicReference<>();
        // the opening of the execution that is running now: it becomes the one above only when the driver accepted the call, because
        // the driver rejects some calls before it touches the statement (pgjdbc: PreparedStatement.executeQuery(String), TASK-161, F1)
        // and then still hands out the result of the execution before, which keeps its own opening
        java.util.concurrent.atomic.AtomicReference<Opening> pending = new java.util.concurrent.atomic.AtomicReference<>();
        // the results the driver held before the execution that runs now (identities of getResultSet and getGeneratedKeys), to tell
        // after a thrown exception whether the driver ran the call and replaced them (TASK-161, separate review C1)
        java.util.concurrent.atomic.AtomicReference<Object[]> held = new java.util.concurrent.atomic.AtomicReference<>();
        Hook hook = new Hook() {
            @Override
            public void before(Object self, java.lang.reflect.Method method, Object[] args) {
                String name = method.getName();
                boolean noArguments = args == null || args.length == 0;
                String text = !noArguments && args[0] instanceof String given ? given : null;
                if ("addBatch".equals(name)) {
                    if (text != null) {
                        batch.add(text);
                    } else if (noArguments) {
                        added.incrementAndGet();
                    }
                } else if ("clearBatch".equals(name)) {
                    batch.clear();
                    added.set(0);
                } else if (BATCHES.contains(name)) {
                    requireKnown(name);
                    int count = added.getAndSet(0);
                    java.util.List<String> run = java.util.List.copyOf(batch);
                    batch.clear();
                    for (int i = 0; i < count; i++) {
                        seen(sql, real);
                    }
                    run.forEach(one -> seen(one, real));
                } else if (EXECUTIONS.contains(name)) {
                    if (text != null) {
                        seen(text, real);
                    } else if (sql != null) {
                        seen(sql, real);
                    } else {
                        requireKnown(name);
                    }
                }
                if (EXECUTIONS.contains(name) || BATCHES.contains(name)) {
                    pending.set(openingOf(real));
                    held.set(resultsOf(real));
                }
            }

            /**
             * pgjdbc handles a call in one of five ways (measured on the bound driver, {@code HeldStatementsRejectionOnTheWireTest}); the first four end with an
             * exception and reach this hook, the fifth (the call is taken and runs) does not:
             * it rejects it before it touches the statement and the earlier results stay ({@code executeQuery(String)} of a prepared
             * statement 42809, a column index list of a plain statement 0A000, an invalid key flag 22023); it runs the call and
             * throws after it has stored the new results ({@code Multiple ResultSets} 0100E, a callable statement whose OUT type does
             * not match 42821, {@code executeUpdate} and {@code executeLargeUpdate} of a text that returns rows), so the open new cursor belongs to that late driver error and
             * to the execution it ran; it fails on the server after the first statement of a text (22012) and the driver has closed the
             * earlier results, leaving no result to continue or only a new empty keys object; or it fails a batch (23505), and the
             * driver replaces the keys in a {@code finally}; the fifth way is a name list ({@code String[]}) of a plain statement and a plain run. Whether the driver replaced the results is read from the real statement
             * (neither call runs SQL): replaced means the opening of this execution, unchanged means the earlier one stays.
             *
             * <p>The five are the cases observed, not a proof about every call (TASK-163, F2, a named limit with a test each). The outcome
             * table of the call is that of the 26 text signatures of {@code PreparedStatement} and {@code CallableStatement}
             * ({@code HeldStatementsRejectedExecutionTest.OUTCOMES}); the plain {@code Statement} overloads with a text, empty lists
             * (they give the outcome of the call without a list), the key flags that are valid, {@code null} lists (an {@code int[]}
             * that is {@code null} differs between {@code execute} and the update methods) and a failed batch without keys are measured
             * as listed in {@code PLAIN} of that class and are not part of the promise. Which result the hook leaves open differs too, and
             * each statement is limited to the window the wire table observes for it (TASK-165, F3): at a late 0100E of
             * {@code executeQuery} with two statements (plain and prepared) the new result is a really open cursor (letter {@code r}: its
             * rows are fetched and the cursor continues with {@code E}); at a late 0100E of {@code executeUpdate} and
             * {@code executeLargeUpdate} of a text that returns rows the new result has no row (letter {@code e}, the preparatory
             * {@code next} returns false and nothing is on the wire), so no continuation is claimed for it; after 22012 the table observes
             * the missing regular result and, with an earlier open cursor, the closed old one (the first of the two 22012 set ups also
             * requires the first statement as an {@code E} in its execution window; the window of the second is not measured), and after a
             * failed batch the driver leaves a new empty keys object (the two 23505 execution windows are not measured, the {@code next}
             * after the call is); the three calls with a name list ({@code String[]}) are taken, and their execution windows are not
             * measured either.
             */
            @Override
            public void failed(Object self, java.lang.reflect.Method method, Object[] args, Throwable thrown) {
                if ((EXECUTIONS.contains(method.getName()) || BATCHES.contains(method.getName())) && held.get() != null
                    && !java.util.Arrays.equals(held.get(), resultsOf(real), (left, right) -> left == right ? 0 : 1)) {
                    opening.set(pending.get());
                }
            }

            private void requireKnown(String name) {
                if (sql == null && type != Statement.class && recording) {
                    throw new IllegalStateException(type.getSimpleName() + "." + name
                        + " is refused while the statements are recorded: the SQL of this statement is not known");
                }
            }

            @Override
            public Object after(Object self, java.lang.reflect.Method method, Object[] args, Object result) throws Exception {
                String name = method.getName();
                boolean noArguments = args == null || args.length == 0;
                String text = !noArguments && args[0] instanceof String given ? given : null;
                String given = text != null ? text : (noArguments ? sql : null);
                if (EXECUTIONS.contains(name) || BATCHES.contains(name)) {
                    // only a call the driver accepted (this hook does not run for one it rejected) is the execution of the results
                    opening.set(pending.get());
                }
                if ("executeQuery".equals(name) && given != null) {
                    failIfDue(given);
                    disturb(given, real);
                    hold(given);
                }
                if (result instanceof java.sql.ResultSet rows) {
                    return resultSet(rows, (Statement) self, opening.get());
                }
                return handedOut(result);
            }
        };
        return proxy(type, real, hook, null);
    }

    /** The results the driver holds for a statement right now, as identities: {@code getResultSet} and {@code getGeneratedKeys}, null where it has none or the call fails. */
    private static Object[] resultsOf(Statement statement) {
        Object[] found = new Object[2];
        try {
            found[0] = statement.getResultSet();
        } catch (java.sql.SQLException none) {
            found[0] = null;
        }
        try {
            // a statement without keys hands out a new empty result every time: only keys with columns are results of an execution
            java.sql.ResultSet keys = statement.getGeneratedKeys();
            found[1] = keys != null && keys.getMetaData().getColumnCount() > 0 ? keys : null;
        } catch (java.sql.SQLException | RuntimeException none) {
            found[1] = null;
        }
        return found;
    }

    private static void seen(String sql, Statement statement) {
        if (recording) {
            RECORDED.add(sql);
            READS.add(observed(sql, statement));
        }
    }

    /** The database backend of the call whose statement the disturbance ran in: the one the disturbing action must wait for. */
    private static final java.util.concurrent.atomic.AtomicInteger HOLDER = new java.util.concurrent.atomic.AtomicInteger();

    /** Names the backend the action under test must wait for, for a test of {@link #waitsForALockOrFinishes} itself. */
    static void holderIs(int pid) {
        HOLDER.set(pid);
    }

    private static int backendPid(Statement statement) {
        try (java.sql.Statement probe = statement.getConnection().createStatement(); java.sql.ResultSet row = probe.executeQuery("select pg_backend_pid()")) {
            row.next();
            return row.getInt(1);
        } catch (java.sql.SQLException failed) {
            throw new IllegalStateException(failed);
        }
    }

    private static void disturb(String sql, Statement statement) {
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

    /** What a proxy does around the call of the real object: {@code before} sees the call, {@code after} the result. */
    private interface Hook {
        default void before(Object self, java.lang.reflect.Method method, Object[] args) {
        }

        Object after(Object self, java.lang.reflect.Method method, Object[] args, Object result) throws Exception;

        /** The real call threw {@code thrown}: what the driver did before it threw is for the hook to find out (TASK-161, C1). */
        default void failed(Object self, java.lang.reflect.Method method, Object[] args, Throwable thrown) {
        }
    }

    private interface After {
        Object apply(Object self, java.lang.reflect.Method method, Object[] args, Object result) throws Exception;
    }

    private static <T> T proxy(Class<T> type, T real, Hook hook, After after) {
        return proxyOf(type, real, hook != null ? hook : after::apply);
    }

    /** The handler of every observed object: refuses what {@link JdbcSurface} refuses while recording, then lets the hook see call and result. */
    private static final class Observed implements InvocationHandler {
        private final Class<?> type;
        private final Object real;
        private final Hook hook;

        Observed(Class<?> type, Object real, Hook hook) {
            this.type = type;
            this.real = real;
            this.hook = hook;
        }

        @Override
        public Object invoke(Object self, java.lang.reflect.Method method, Object[] args) throws Throwable {
            if (recording) {
                String reason = JdbcSurface.refusal(type, method, args);
                if (reason != null) {
                    throw new IllegalStateException(type.getSimpleName() + "." + method.getName() + " is refused while the statements are recorded: " + reason);
                }
            }
            hook.before(self, method, args);
            Object result;
            try {
                result = method.invoke(real, args);
            } catch (InvocationTargetException failure) {
                hook.failed(self, method, args, failure.getCause());
                throw failure.getCause();
            }
            return hook.after(self, method, args, result);
        }
    }

    @SuppressWarnings("unchecked")
    private static <T> T proxyOf(Class<T> type, T real, Hook hook) {
        return (T) Proxy.newProxyInstance(HeldStatements.class.getClassLoader(), new Class<?>[] { type }, new Observed(type, real, hook));
    }
}
