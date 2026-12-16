package taskmanager.assist;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.StringReader;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.sql.Array;
import java.sql.Blob;
import java.sql.CallableStatement;
import java.sql.Clob;
import java.sql.Connection;
import java.sql.ConnectionBuilder;
import java.sql.DatabaseMetaData;
import java.sql.ParameterMetaData;
import java.sql.PreparedStatement;
import java.sql.Ref;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.RowId;
import java.sql.SQLXML;
import java.sql.Statement;
import java.sql.JDBCType;
import java.sql.Struct;
import java.sql.Types;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Pattern;
import javax.sql.DataSource;
import javax.sql.rowset.serial.SerialBlob;
import javax.sql.rowset.serial.SerialClob;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import taskmanager.TestDatabase;

/**
 * TASK-159, F2 (Codex report on TASK-158, separate review C1 and C2): the recording stand in lets no JDBC method run SQL unseen and
 * hands out no driver object unobserved. This is proven for the whole class, not for the cases the report named: <strong>every
 * public method of every JDBC interface the observed data source can hand out</strong> (derived by reflection, so a method added to
 * an interface is swept without a change here) is called through the observed objects with three argument sets while recording.
 * The arguments carry real values where the type carries data (streams, readers, large objects of another maker, arrays, numbers,
 * dates), because with {@code null} the driver takes the way of {@code setNull} and never reads the value. The statements of a
 * connection in the automatic commit mode and in a transaction are both swept (the driver refuses large objects in the first).
 *
 * <p>What the driver did is read from the wire ({@link WireTap}), not from {@code pg_stat_activity}, which shows only the last
 * statement of the backend and nothing of a function call: every simple query, every parse message (the first of several
 * statements included), every execution of a statement parsed earlier under a name and every function call that the driver sent
 * between the start and the end of the call. The invariant of every single call:
 * <ol>
 *   <li>each message on the wire is accounted for: an execution the recording holds (the SQL the call was given or the statement
 *       prepared), one of the named housekeeping texts of the driver ({@link #HOUSEKEEPING}), transaction control, the describe of
 *       a prepared statement, or a type lookup in the sense of {@link TypeLookup}; a function call (fastpath) is never accounted
 *       for;</li>
 *   <li>every JDBC object the call handed out, and every object reachable from it by the navigation methods, is an observed one
 *       (a proxy of the stand in) or its navigation fails while recording.</li>
 * </ol>
 * The named scenarios of the report follow as their own tests: a metadata call that runs a query is refused before the driver is
 * called, the arrays of the driver lead to no unobserved statement, and the write and fetch paths of a result set are refused.
 * {@link JdbcSurfaceParametersTest} measures the parameter setters with a grid over every constant of {@code java.sql.Types} and
 * every kind of value, {@link WireTapTest} measures the instrument.
 *
 * <p><strong>Limits, by name:</strong> the sweep reaches the states of the objects it builds (fresh and used objects of each
 * interface, built-in and application defined types, updatable and read only result sets, a connection in both commit modes) and
 * three argument sets per method; a driver that runs SQL only for an argument or a state outside that is found by the grid of the
 * setters, where it exists, and otherwise not. The type lookup is the one class of driver SQL that is neither recorded nor refused.
 */
class JdbcSurfaceTest {
    private static DataSource real;
    private static WireTap tap;
    private static DataSource observed;
    private static Connection observer;
    private static final AtomicInteger MARKERS = new AtomicInteger();

    /** The SQL of the probe the stand in itself runs before an execution, to read isolation and transaction (not a call of the test). */
    private static final String OBSERVATION = HeldStatements.OBSERVATION;

    /**
     * The driver housekeeping the observed objects allow while recording, with the exact fixed text the driver sends (checked per
     * call): transaction control, the isolation level of the transaction and the validity check. None of it names an application
     * table, function or data; all of it is what a transaction manager needs. Everything else that runs SQL of its own is refused
     * before the driver call ({@link JdbcSurface}).
     */
    private static final Map<String, Pattern> HOUSEKEEPING = new LinkedHashMap<>();

    static {
        HOUSEKEEPING.put("DataSource.getConnection", Pattern.compile("(?i)SET application_name = '[^']*'"));
        HOUSEKEEPING.put("Connection.commit", Pattern.compile("COMMIT"));
        HOUSEKEEPING.put("Connection.rollback", Pattern.compile("ROLLBACK( TO SAVEPOINT .*)?"));
        HOUSEKEEPING.put("Connection.setAutoCommit", Pattern.compile("COMMIT"));
        HOUSEKEEPING.put("Connection.setSavepoint", Pattern.compile("SAVEPOINT .*"));
        HOUSEKEEPING.put("Connection.releaseSavepoint", Pattern.compile("RELEASE SAVEPOINT .*"));
        HOUSEKEEPING.put("Connection.setTransactionIsolation", Pattern.compile("(?i)SET SESSION CHARACTERISTICS AS TRANSACTION ISOLATION LEVEL .*"));
        HOUSEKEEPING.put("Connection.getTransactionIsolation", Pattern.compile("(?i)SHOW TRANSACTION ISOLATION LEVEL"));
        HOUSEKEEPING.put("Connection.isValid", Pattern.compile(""));
        HOUSEKEEPING.put("Connection.setReadOnly", Pattern.compile("(?i)SET SESSION CHARACTERISTICS AS TRANSACTION READ ONLY|SET SESSION CHARACTERISTICS AS TRANSACTION READ WRITE"));
    }

    /**
     * The one class of driver SQL that is neither recorded nor refused: the lookup of a type by its OID or name in the type cache of
     * the connection ({@link TypeLookup}).
     */
    private static boolean isTypeLookup(String text) {
        return TypeLookup.is(text);
    }

    /** Transaction control the driver sends with the first statement of a transaction or around a savepoint (no table, function or data). */
    private static final Pattern TRANSACTION_CONTROL = Pattern.compile("(?is)begin( [a-z ,]+)?|commit|end|abort|rollback( to( savepoint)? \\S+)?|savepoint \\S+|release( savepoint)? \\S+");

    @BeforeAll
    static void setUp() throws Exception {
        // Every byte the driver sends passes the tap, which notes the SQL of each message and each function call (separate review, C2).
        tap = WireTap.to(TestDatabase.createEmptyDatabase());
        real = new DriverManagerDataSource(tap.url(), TestDatabase.username(), TestDatabase.password());
        try (Connection connection = real.getConnection(); Statement statement = connection.createStatement()) {
            statement.execute("create table surf_probe (id int primary key, x int)");
            statement.execute("create type surf_mood as enum ('ok', 'bad')");
        }
        observed = (DataSource) new HeldStatements().postProcessAfterInitialization(real, "dataSource");
        observer = real.getConnection();
    }

    @AfterAll
    static void tearDown() throws Exception {
        HeldStatements.recordedReads();
        for (Connection connection : SHARED.values()) {
            connection.close();
        }
        observer.close();
        tap.close();
    }

    // ------------------------------------------------------------------------------------------------------------------------
    // The subjects: one fresh observed object per call, made while nothing is recorded, with the connection that serves it.

    private record Subject(Connection connection, Object target, int pid, boolean inTransaction, String preparedSql, boolean owned, Opener opener) {
        Subject(Connection connection, Object target, int pid, boolean inTransaction, String preparedSql, boolean owned) {
            this(connection, target, pid, inTransaction, preparedSql, owned, null);
        }

        Subject(Connection connection, Object target, int pid, boolean inTransaction, String preparedSql) {
            this(connection, target, pid, inTransaction, preparedSql, true, null);
        }
    }

    /**
     * Makes the target of a subject <em>after</em> the recording started and the tap was marked (TASK-160, F1): a cursor opened
     * while recording has its opening statement in the recording, so a later block fetched by {@code next} is an execution of a
     * recorded text. A subject made before the recording (all the others) holds a cursor nobody recorded.
     */
    private interface Opener {
        Object open() throws Exception;
    }

    /**
     * One observed connection per kind of subject, reused (a fresh one per call would cost more than the call is worth); a
     * {@code null} key means a fresh, owned connection, which the variants of application defined types need: the driver's type
     * cache is per connection and looks a type up on its first use.
     */
    private static final Map<String, Connection> SHARED = new LinkedHashMap<>();
    private static final Map<String, Integer> SHARED_PIDS = new LinkedHashMap<>();

    private static Connection connectionFor(String key, boolean inTransaction) throws Exception {
        Connection connection;
        if (key == null) {
            connection = observed.getConnection();
        } else {
            connection = SHARED.get(key);
            if (connection == null || connection.isClosed()) {
                connection = observed.getConnection();
                SHARED.put(key, connection);
                SHARED_PIDS.put(key, pid(connection));
            }
            if (!connection.getAutoCommit()) {
                connection.rollback();
            }
        }
        connection.setAutoCommit(!inTransaction);
        return connection;
    }

    private static Subject on(String key, Connection connection, boolean inTransaction, Object target, String preparedSql) throws Exception {
        return new Subject(connection, target, key == null ? pid(connection) : SHARED_PIDS.get(key), inTransaction, preparedSql, key == null);
    }

    private interface Maker {
        Subject make() throws Exception;
    }

    private static void reseed() throws Exception {
        try (Statement statement = observer.createStatement()) {
            statement.execute("delete from surf_probe");
            statement.execute("insert into surf_probe values (1, 10), (2, 20)");
        }
    }

    private static int pid(Connection connection) throws Exception {
        try (Statement statement = connection.createStatement(); ResultSet row = statement.executeQuery("select pg_backend_pid()")) {
            row.next();
            return row.getInt(1);
        }
    }

    private static Subject subject(Connection connection, Object target, boolean inTransaction, String preparedSql) throws Exception {
        return new Subject(connection, target, pid(connection), inTransaction, preparedSql);
    }

    private static Maker connections(boolean inTransaction) {
        return () -> {
            Connection connection = observed.getConnection();
            if (inTransaction) {
                connection.setAutoCommit(false);
            }
            return subject(connection, connection, inTransaction, null);
        };
    }

    private static Maker dataSource() {
        return () -> {
            Connection connection = observed.getConnection();
            return new Subject(connection, observed, pid(connection), false, null);
        };
    }

    private static Maker metadata() {
        return () -> {
            Connection connection = connectionFor("metadata", false);
            return on("metadata", connection, false, connection.getMetaData(), null);
        };
    }

    private static final String PREPARED = "select ?::int, ?::text";

    private static Maker statements(Class<?> kind) {
        return statements(kind, false);
    }

    /**
     * The statements of a connection in a transaction too (separate review C1): the driver refuses large objects in the automatic
     * commit mode, so only a statement of a connection in a transaction reaches the function calls of the large object interface.
     */
    private static Maker statements(Class<?> kind, boolean inTransaction) {
        return () -> {
            String key = "statements-" + kind.getSimpleName() + (inTransaction ? "-transaction" : "");
            Connection connection = connectionFor(key, inTransaction);
            if (kind == Statement.class) {
                return on(key, connection, inTransaction, connection.createStatement(), null);
            }
            if (kind == CallableStatement.class) {
                return on(key, connection, inTransaction, connection.prepareCall("select 1"), "select 1");
            }
            PreparedStatement prepared = connection.prepareStatement(PREPARED);
            prepared.setInt(1, 1);
            prepared.setString(2, "x");
            return on(key, connection, inTransaction, prepared, PREPARED);
        };
    }

    /** A result set of the given query, positioned on its first row, with the statement kind that makes it updatable or not. */
    private static Maker results(String sql, boolean updatable, String prelude, boolean inTransaction) {
        return results("results-" + inTransaction, sql, updatable, prelude, inTransaction);
    }

    private static Maker results(String key, String sql, boolean updatable, String prelude, boolean inTransaction) {
        return () -> {
            reseed();
            Connection connection = connectionFor(key, inTransaction);
            Statement statement = updatable
                ? connection.createStatement(ResultSet.TYPE_SCROLL_INSENSITIVE, ResultSet.CONCUR_UPDATABLE)
                : connection.createStatement();
            ResultSet rows = statement.executeQuery(sql);
            rows.next();
            switch (prelude) {
                case "update" -> rows.updateInt(2, 99);
                case "insert" -> {
                    rows.moveToInsertRow();
                    rows.updateInt(1, 100);
                    rows.updateInt(2, 5);
                }
                default -> {
                }
            }
            return on(key, connection, inTransaction, rows, null);
        };
    }

    private static Maker derived(String sql, java.util.function.Function<ResultSet, Object> take) {
        return derived("derived", sql, take);
    }

    private static Maker derived(String key, String sql, java.util.function.Function<ResultSet, Object> take) {
        return () -> {
            reseed();
            Connection connection = connectionFor(key, false);
            Statement statement = connection.createStatement();
            ResultSet rows = statement.executeQuery(sql);
            rows.next();
            return on(key, connection, false, take.apply(rows), null);
        };
    }

    private static <T> java.util.function.Function<ResultSet, Object> from(SqlFunction<ResultSet, T> function) {
        return rows -> {
            try {
                return function.apply(rows);
            } catch (java.sql.SQLException failure) {
                throw new IllegalStateException(failure);
            }
        };
    }

    private interface SqlFunction<A, B> {
        B apply(A argument) throws java.sql.SQLException;
    }

    /** A query of several rows, read in blocks of one row (fetch size 1 in a transaction): the driver keeps a portal open (TASK-160, F1). */
    private static final String CURSOR_QUERY = "select g from generate_series(1, 5) g";

    /**
     * A result set whose cursor was opened <em>before</em> the recording, positioned on its first row: fetching its next block is an
     * execution of a portal that no recording holds (TASK-160, F1).
     */
    private static Maker cursorOpenedBeforeTheRecording() {
        return () -> {
            String key = "cursor-before";
            Connection connection = connectionFor(key, true);
            Statement statement = connection.createStatement();
            statement.setFetchSize(1);
            ResultSet rows = statement.executeQuery(CURSOR_QUERY);
            rows.next();
            return on(key, connection, true, rows, null);
        };
    }

    /**
     * A statement whose execution opened a cursor <em>before</em> the recording (TASK-160, separate review C1): the result sets it
     * hands out afterwards, by {@code getResultSet} and the like, belong to that execution, so moving them continues a portal that no
     * recording holds. The sweep calls every method of the statement and moves what it hands out.
     */
    private static Maker statementWithACursorOpenedBeforeTheRecording() {
        return () -> {
            String key = "statement-cursor-before";
            Connection connection = connectionFor(key, true);
            Statement statement = connection.createStatement();
            statement.setFetchSize(1);
            statement.executeQuery(CURSOR_QUERY).next();
            return on(key, connection, true, statement, null);
        };
    }

    /**
     * A prepared statement whose execution opened a cursor <em>before</em> the recording (TASK-161, F1): a text taking overload such as
     * {@code executeQuery(String)} is rejected by the driver, the old result stays reachable by {@code getResultSet}, and moving it
     * continues a portal no recording holds. The sweep calls every method, also the rejected ones, then moves what is handed out.
     */
    private static Maker preparedStatementWithACursorOpenedBeforeTheRecording() {
        return () -> {
            String key = "prepared-cursor-before";
            Connection connection = connectionFor(key, true);
            PreparedStatement statement = connection.prepareStatement(CURSOR_QUERY);
            statement.setFetchSize(1);
            statement.executeQuery().next();
            return on(key, connection, true, statement, CURSOR_QUERY);
        };
    }

    /** The same cursor, opened by the call's own recording, so its opening statement is held and a later block is an execution of that text. */
    private static Maker cursorOpenedWhileRecording() {
        return () -> {
            String key = "cursor-recording";
            Connection connection = connectionFor(key, true);
            Statement statement = connection.createStatement();
            Opener opener = () -> {
                statement.setFetchSize(1);
                ResultSet rows = statement.executeQuery(CURSOR_QUERY);
                rows.next();
                return rows;
            };
            return new Subject(connection, null, SHARED_PIDS.get(key), true, null, false, opener);
        };
    }

    private static Maker parameterMetadata(String key, String sql) {
        return () -> {
            Connection connection = connectionFor(key, false);
            PreparedStatement prepared = connection.prepareStatement(sql);
            return on(key, connection, false, prepared.getParameterMetaData(), null);
        };
    }

    // ------------------------------------------------------------------------------------------------------------------------
    // The arguments: three sets per method (empty or zero, small values, names), the same for every interface.

    private static Object value(Class<?> type, int set, Method method, int position) {
        String name = method.getName();
        if ("setClientInfo".equals(name) && type == String.class) {
            return position == 0 ? "ApplicationName" : "probe";
        }
        if (type == String.class) {
            return new String[] { "", "x", "public" }[set];
        }
        if (type == int.class) {
            return set;
        }
        if (type == long.class) {
            return (long) set;
        }
        if (type == boolean.class) {
            return set > 0;
        }
        if (type == short.class) {
            return (short) set;
        }
        if (type == byte.class) {
            return (byte) set;
        }
        if (type == float.class) {
            return (float) set;
        }
        if (type == double.class) {
            return (double) set;
        }
        if (type == Object.class) {
            return new Object[] { null, "x", 1 }[set];
        }
        if (type == String[].class) {
            return new String[][] { null, new String[0], new String[] { "a" } }[set];
        }
        if (type == int[].class) {
            return new int[][] { null, new int[0], new int[] { 1 } }[set];
        }
        if (type == Object[].class) {
            return new Object[][] { null, new Object[0], new Object[] { "a" } }[set];
        }
        if (type == Properties.class) {
            Properties properties = new Properties();
            if (set > 0) {
                properties.setProperty("ApplicationName", "probe");
            }
            return properties;
        }
        if (type == Map.class) {
            return Map.of();
        }
        if (type == java.util.concurrent.Executor.class) {
            return (java.util.concurrent.Executor) Runnable::run;
        }
        if (type == Class.class) {
            return new Class<?>[] { Object.class, String.class, ResultSet.class }[set];
        }
        return set == 0 ? null : realValue(type);
    }

    /**
     * A real value for the parameter types that carry data (separate review, C2): a stream, a reader, a binary or character large
     * object that is no object of the driver, an array, a number, a date, a calendar, an address, a type. With {@code null} for
     * these the driver takes the way of {@code setNull}, and the branch that reads or copies the value, where it may run SQL of its
     * own, is never reached.
     */
    private static Object realValue(Class<?> type) {
        try {
            if (type == java.io.InputStream.class) {
                return new ByteArrayInputStream(new byte[] { 1, 2, 3 });
            }
            if (type == java.io.Reader.class) {
                return new StringReader("abc");
            }
            if (type == Blob.class) {
                return new SerialBlob(new byte[] { 1, 2, 3 });
            }
            if (type == Clob.class) {
                return new SerialClob("abc".toCharArray());
            }
            if (type == java.sql.NClob.class) {
                SerialClob clob = new SerialClob("abc".toCharArray());
                return Proxy.newProxyInstance(JdbcSurfaceTest.class.getClassLoader(), new Class<?>[] { java.sql.NClob.class }, (self, method, arguments) -> {
                    try {
                        return method.invoke(clob, arguments);
                    } catch (InvocationTargetException failure) {
                        throw failure.getCause();
                    }
                });
            }
            if (type == Array.class) {
                return textArray();
            }
            if (type == byte[].class) {
                return new byte[] { 1, 2, 3 };
            }
            if (type == BigDecimal.class) {
                return BigDecimal.ONE;
            }
            if (type == java.sql.Date.class) {
                return java.sql.Date.valueOf("2020-01-02");
            }
            if (type == java.sql.Time.class) {
                return java.sql.Time.valueOf("01:02:03");
            }
            if (type == java.sql.Timestamp.class) {
                return java.sql.Timestamp.valueOf("2020-01-02 01:02:03");
            }
            if (type == Calendar.class) {
                return Calendar.getInstance();
            }
            if (type == java.net.URL.class) {
                return java.net.URI.create("http://example.invalid/").toURL();
            }
            if (type == java.sql.SQLType.class) {
                return JDBCType.INTEGER;
            }
            if (type == java.sql.RowIdLifetime.class) {
                return java.sql.RowIdLifetime.ROWID_UNSUPPORTED;
            }
        } catch (java.io.IOException | java.sql.SQLException impossible) {
            throw new IllegalStateException(impossible);
        }
        return null;
    }

    /** An array that is no object of the driver: the driver reads its type name and its elements and builds its own text from them. */
    static Array textArray() {
        return (Array) Proxy.newProxyInstance(JdbcSurfaceTest.class.getClassLoader(), new Class<?>[] { Array.class }, (self, method, arguments) -> {
            switch (method.getName()) {
                case "getBaseTypeName":
                    return "text";
                case "getBaseType":
                    return Types.VARCHAR;
                case "getArray":
                    return new String[] { "a", "b" };
                case "toString":
                    return "textArray";
                case "hashCode":
                    return 1;
                case "equals":
                    return self == arguments[0];
                default:
                    throw new java.sql.SQLFeatureNotSupportedException(method.getName());
            }
        });
    }

    private static Object[] arguments(Method method, int set) {
        Class<?>[] types = method.getParameterTypes();
        Object[] arguments = new Object[types.length];
        for (int i = 0; i < types.length; i++) {
            arguments[i] = value(types[i], set, method, i);
        }
        return arguments;
    }

    private static List<Method> methodsOf(Class<?> type) {
        Map<String, Method> found = new LinkedHashMap<>();
        for (Method method : type.getMethods()) {
            if (Modifier.isStatic(method.getModifiers()) || method.getDeclaringClass() == Object.class) {
                continue;
            }
            found.putIfAbsent(method.getName() + java.util.Arrays.toString(method.getParameterTypes()), method);
        }
        return new ArrayList<>(found.values());
    }

    // ------------------------------------------------------------------------------------------------------------------------
    // The measurement.

    private static String lastQuery(int pid, String marker) throws Exception {
        try (PreparedStatement statement = observer.prepareStatement("select query from pg_stat_activity where pid = ?")) {
            statement.setInt(1, pid);
            try (ResultSet row = statement.executeQuery()) {
                return row.next() ? row.getString(1) : marker;
            }
        }
    }

    private static String marker(Subject subject) throws Exception {
        String marker = "select 'marker-" + MARKERS.incrementAndGet() + "'";
        try (Statement statement = subject.connection().createStatement()) {
            statement.execute(marker);
        }
        return marker;
    }

    private static String numbered(String sql) {
        StringBuilder text = new StringBuilder();
        int n = 0;
        for (char c : sql.toCharArray()) {
            text.append(c == '?' ? "$" + (++n) : String.valueOf(c));
        }
        return text.toString();
    }

    private static boolean isJdbcObject(Object result) {
        return result instanceof Statement || result instanceof Connection || result instanceof DatabaseMetaData || result instanceof ResultSet
            || result instanceof ResultSetMetaData || result instanceof ParameterMetaData || result instanceof Array || result instanceof Blob
            || result instanceof Clob || result instanceof Struct || result instanceof Ref || result instanceof RowId
            || result instanceof SQLXML || result instanceof ConnectionBuilder || result instanceof DataSource;
    }

    private interface Navigation {
        Object go() throws Exception;
    }

    /** The windows of the tap in which the navigation moved a result set it found: what these sent is accounted like the call itself. */
    private static final List<int[]> MOVES = new ArrayList<>();

    private static void navigate(Object result, String where, List<String> violations, int depth, Set<Object> seen) {
        if (result == null || depth > 3 || !isJdbcObject(result) || !seen.add(java.lang.System.identityHashCode(result))) {
            return;
        }
        if (!Proxy.isProxyClass(result.getClass())) {
            violations.add(where + " hands out an unobserved " + result.getClass().getName());
            return;
        }
        List<Navigation> steps = new ArrayList<>();
        if (result instanceof ResultSet rows) {
            steps.add(rows::getStatement);
            steps.add(rows::getMetaData);
            // A result set handed out by a call is moved as well (TASK-160, separate review C1): the one that the driver hands out
            // again for a cursor opened before the recording must be refused when it is moved, and the accounting of what the move
            // sent (the window after the call) finds a continuation nobody recorded.
            steps.add(() -> {
                int before = tap.mark();
                try {
                    rows.next();
                } finally {
                    MOVES.add(new int[] { before, tap.mark() });
                }
                return null;
            });
            steps.add(() -> {
                int before = tap.mark();
                try {
                    rows.isLast();
                } finally {
                    MOVES.add(new int[] { before, tap.mark() });
                }
                return null;
            });
        }
        if (result instanceof Statement statement) {
            steps.add(statement::getConnection);
            steps.add(statement::getResultSet);
            steps.add(statement::getGeneratedKeys);
        }
        if (result instanceof PreparedStatement prepared) {
            steps.add(prepared::getMetaData);
            steps.add(prepared::getParameterMetaData);
        }
        if (result instanceof Connection connection) {
            steps.add(connection::getMetaData);
        }
        if (result instanceof DatabaseMetaData data) {
            steps.add(data::getConnection);
            steps.add(data::getTableTypes);
        }
        if (result instanceof Array array) {
            steps.add(array::getResultSet);
        }
        for (Navigation step : steps) {
            try {
                navigate(step.go(), where + " -> " + result.getClass().getInterfaces()[0].getSimpleName(), violations, depth + 1, seen);
            } catch (Throwable refusedOrFailed) {
                // a navigation that fails while recording is a refusal, which is what the invariant allows
            }
        }
    }

    private static final class Sweep {
        final List<String> violations = new ArrayList<>();
        int refused;
        int recordedExecutions;
        int housekeeping;
        int typeLookups;
        int continuations;
        int calls;
        final Set<String> seen = new LinkedHashSet<>();
    }

    /**
     * What the driver sent for one call, sorted into what is accounted for (counts) and what is not (violations). {@code
     * continuations} counts the {@code Execute} messages of portals that were bound before the call (a further block of a cursor).
     */
    record Accounted(List<String> violations, int recorded, int housekeeping, int typeLookups, int describes, int continuations) {
    }

    /** The statements of a prepared text as the driver sends them, one per part (it parses and describes each part of a text with several statements on its own). */
    private static Set<String> partsOf(String sql) {
        Set<String> parts = new LinkedHashSet<>();
        for (String part : sql.split(";")) {
            if (!part.isBlank()) {
                // the driver numbers the placeholders of each part from 1
                parts.add(numbered(part).strip());
            }
        }
        return parts;
    }

    /** Whether the text is one statement of what the call was given: the same text, or the text with the {@code RETURNING} the driver appends. */
    private static boolean isHeld(String text, List<String> held) {
        for (String part : held) {
            if (text.equals(part) || text.regionMatches(true, 0, part, 0, part.length())
                && text.substring(part.length()).strip().toLowerCase(java.util.Locale.ROOT).startsWith("returning")) {
                return true;
            }
        }
        return false;
    }

    /**
     * Every message the driver sent for one call must be accounted for (TASK-160, F1: by the flow of the protocol, with the portal
     * and the text each message names, resolved by {@link WireTap}):
     * <ul>
     *   <li>{@code Q} (a simple query), {@code P} (a parse), {@code B} (a bind) and {@code E} (the execution of a portal, the first
     *       block of rows or a further one) carry a statement text, and each statement of it is an execution the recording holds,
     *       transaction control, the named housekeeping of that method, or a type lookup in the sense of {@link #isTypeLookup};
     *       a text the tap never saw parsed or bound ({@link WireTap#UNKNOWN}) is never accounted for;</li>
     *   <li>a {@code P} is the describe of a prepared statement only for a describing method, when the same call also sent a
     *       {@code D} of that very statement (its name) after it and nothing in the call runs or binds that text; a simple query is
     *       never a describe (TASK-160, H4; TASK-161, F3);</li>
     *   <li>a {@code D} the tap cannot resolve ({@link WireTap#UNKNOWN}) is never accounted for;</li>
     *   <li>{@code D} and {@code C} run nothing; a function call ({@code F}) and a message of an unknown type ({@code ?}) are never
     *       accounted for.</li>
     * </ul>
     */
    static Accounted account(List<WireTap.Message> wire, List<String> recordedSql, String key, String preparedSql, boolean describes) {
        List<String> violations = new ArrayList<>();
        int recorded = 0;
        int housekeeping = 0;
        int lookups = 0;
        int described = 0;
        int continuations = 0;
        List<String> held = new ArrayList<>();
        for (String sql : recordedSql) {
            for (String part : numbered(sql).split(";")) {
                if (!part.isBlank()) {
                    held.add(part.strip());
                }
            }
        }
        Pattern special = HOUSEKEEPING.get(key);
        // What the flow of this call shows: the statements it describes, the texts it runs or binds, the portals it bound itself.
        Set<String> runTexts = new LinkedHashSet<>();
        Set<String> boundHere = new LinkedHashSet<>();
        Set<String> executedHere = new LinkedHashSet<>();
        for (WireTap.Message message : wire) {
            if (message.type() == 'Q' || message.type() == 'B' || message.type() == 'E') {
                for (String part : message.text().split(";")) {
                    runTexts.add(part.strip());
                }
                if (message.type() == 'B') {
                    boundHere.add(message.target());
                }
            }
        }
        for (int index = 0; index < wire.size(); index++) {
            WireTap.Message message = wire.get(index);
            char type = message.type();
            if (type == 'F') {
                violations.add("a fastpath function call (OID " + message.function() + ") that no recording holds");
                continue;
            }
            if (type == '?') {
                violations.add(message.text());
                continue;
            }
            if (type == 'D' && message.text().equals(WireTap.UNKNOWN)) {
                // a describe of a statement or portal the tap never saw parsed or bound cannot be told from one that runs something
                // the recording does not hold: it is never skipped (TASK-161, F3)
                violations.add("the D of " + message.target() + " whose text the tap never saw");
                continue;
            }
            if (type == 'D' || type == 'C') {
                continue;
            }
            if (message.text().equals(WireTap.UNKNOWN)) {
                violations.add("the " + type + " of " + (message.target().isEmpty() ? "a statement" : "portal " + message.target())
                    + " whose text the tap never saw");
                continue;
            }
            if (type == 'E' && (!boundHere.contains(message.target()) || !executedHere.add(message.target()))) {
                // a further block of a portal: one that an earlier call bound, or one this call already executed once. Counted, and
                // accounted for like any other execution.
                continuations++;
            }
            // A simple query may carry several statements: each one is accounted for on its own.
            for (String part : message.text().split(";")) {
                String text = part.strip();
                if (text.isEmpty()) {
                    // an empty statement ({@code execute("")}, the validity check) names no table, function or data and runs nothing
                    continue;
                } else if (text.equals(OBSERVATION)) {
                    continue;
                } else if (isHeld(text, held)) {
                    recorded++;
                } else if (TRANSACTION_CONTROL.matcher(text).matches() || special != null && special.matcher(text).matches()) {
                    housekeeping++;
                } else if (type == 'P' && describes && preparedSql != null && partsOf(preparedSql).contains(text)
                    && describedAfter(wire, index, message) && !runTexts.contains(text)) {
                    // the flow is parse of the statement and the describe of that same statement after it, with no bind and no execution
                    // of that text in the call: nothing is read or written
                    described++;
                } else if (isTypeLookup(type != 'Q' ? message.text().strip() : text)) {
                    lookups++;
                } else {
                    violations.add("the SQL " + type + " " + text);
                }
            }
        }
        return new Accounted(violations, recorded, housekeeping, lookups, described, continuations);
    }

    /**
     * Whether a {@code D} of the very parse instance the {@code P} at {@code index} made follows that {@code P} in the call
     * (TASK-162, F3). The identity of a statement is its parse instance on its connection, not its name: the unnamed statement is
     * replaced by the next parse, a closed name can be parsed again, and two connections use the same names, so a {@code D} of the same
     * name and the same text can describe another instance (the tap resolves a {@code D} to the instance the statement has at that
     * moment). The describe must come after the parse, be on the same connection, name that instance and carry its text.
     */
    private static boolean describedAfter(List<WireTap.Message> wire, int index, WireTap.Message parse) {
        for (int next = index + 1; next < wire.size(); next++) {
            WireTap.Message message = wire.get(next);
            if (message.type() == 'D' && message.session() == parse.session() && message.instance() == parse.instance()
                && message.target().equals("S:" + parse.target()) && message.text().equals(parse.text())) {
                return true;
            }
        }
        return false;
    }

    private static void sweep(Sweep sweep, String family, Maker maker, Class<?> type) throws Exception {
        for (Method method : methodsOf(type)) {
            for (int set = 0; set < 3; set++) {
                Subject subject = maker.make();
                Object[] arguments = arguments(method, set);
                String label = family + "." + method.getName() + java.util.Arrays.deepToString(arguments);
                int from = tap.mark();
                HeldStatements.record();
                Object result = null;
                Throwable thrown = null;
                int to;
                MOVES.clear();
                try {
                    try {
                        // a subject with an opener is made now, so what it runs is part of this call's recording and bracket
                        Object target = subject.opener() != null ? subject.opener().open() : subject.target();
                        result = method.invoke(target, arguments);
                    } catch (InvocationTargetException failure) {
                        thrown = failure.getCause();
                    }
                    to = tap.mark();
                    navigate(result, label, sweep.violations, 0, new LinkedHashSet<>());
                } finally {
                    sweep.calls++;
                }
                List<String> recorded = HeldStatements.recordedReads().stream().map(HeldStatements.Read::sql).toList();
                if (subject.owned()) {
                    try {
                        subject.connection().close();
                    } catch (java.sql.SQLException alreadyClosed) {
                        // a method of the sweep may have closed or aborted it
                    }
                }
                sweep.seen.add(family + "." + method.getName());
                if (thrown instanceof IllegalStateException refusal && refusal.getMessage() != null
                    && (refusal.getMessage().contains("refused") || refusal.getMessage().contains("not observed"))) {
                    sweep.refused++;
                }
                boolean describes = (family.startsWith("PreparedStatement") || family.startsWith("CallableStatement"))
                    && (method.getName().equals("getMetaData") || method.getName().equals("getParameterMetaData"));
                Accounted accounted = account(tap.between(from, to), recorded, family.replaceAll("\\(.*\\)", "") + "." + method.getName(),
                    subject.preparedSql(), describes);
                sweep.recordedExecutions += accounted.recorded() > 0 ? 1 : 0;
                sweep.housekeeping += accounted.housekeeping() > 0 ? 1 : 0;
                sweep.typeLookups += accounted.typeLookups();
                sweep.continuations += accounted.continuations() > 0 ? 1 : 0;
                for (String violation : accounted.violations()) {
                    sweep.violations.add(label + " sent " + violation + (thrown != null ? " (threw " + thrown + ")" : ""));
                }
                // what the moves of the result sets the call handed out sent is accounted like the call
                for (int[] window : List.copyOf(MOVES)) {
                    Accounted moved = account(tap.between(window[0], window[1]), recorded, family.replaceAll("\\(.*\\)", "") + "." + method.getName() + " (moved)",
                        subject.preparedSql(), false);
                    sweep.continuations += moved.continuations() > 0 ? 1 : 0;
                    for (String violation : moved.violations()) {
                        sweep.violations.add(label + " then moved a result set it handed out, which sent " + violation);
                    }
                }
            }
        }
    }

    @Test
    void noMethodOfAnyJdbcInterfaceRunsSqlUnseenOrHandsOutAnUnobservedObject() throws Exception {
        Sweep sweep = new Sweep();
        sweep(sweep, "DataSource", dataSource(), DataSource.class);
        sweep(sweep, "Connection(autocommit)", connections(false), Connection.class);
        sweep(sweep, "Connection(transaction)", connections(true), Connection.class);
        sweep(sweep, "DatabaseMetaData", metadata(), DatabaseMetaData.class);
        sweep(sweep, "Statement", statements(Statement.class), Statement.class);
        sweep(sweep, "PreparedStatement", statements(PreparedStatement.class), PreparedStatement.class);
        sweep(sweep, "CallableStatement", statements(CallableStatement.class), CallableStatement.class);
        sweep(sweep, "Statement(transaction)", statements(Statement.class, true), Statement.class);
        sweep(sweep, "PreparedStatement(transaction)", statements(PreparedStatement.class, true), PreparedStatement.class);
        sweep(sweep, "CallableStatement(transaction)", statements(CallableStatement.class, true), CallableStatement.class);
        sweep(sweep, "ResultSet(read)", results("select id, x from surf_probe order by id", false, "none", false), ResultSet.class);
        sweep(sweep, "ResultSet(updatable, fresh)", results("select id, x from surf_probe order by id", true, "none", false), ResultSet.class);
        sweep(sweep, "ResultSet(pending update)", results("select id, x from surf_probe order by id", true, "update", false), ResultSet.class);
        sweep(sweep, "ResultSet(insert row)", results("select id, x from surf_probe order by id", true, "insert", false), ResultSet.class);
        sweep(sweep, "ResultSet(refcursor)", results("select 'abc'::refcursor as x, 1 as id", false, "none", true), ResultSet.class);
        sweep(sweep, "ResultSet(large object)", results("select 1::oid as x, 1 as id", false, "none", true), ResultSet.class);
        sweep(sweep, "ResultSet(array)", results("select array['a','b']::text[] as x, 1 as id", false, "none", false), ResultSet.class);
        sweep(sweep, "ResultSetMetaData(table)", derived("select id, x from surf_probe order by id", from(rows -> rows.getMetaData())), ResultSetMetaData.class);
        sweep(sweep, "ResultSetMetaData(computed)", derived("select 1 as id, 'x'::text as x", from(rows -> rows.getMetaData())), ResultSetMetaData.class);
        sweep(sweep, "ParameterMetaData", parameterMetadata("parameters", PREPARED), ParameterMetaData.class);
        sweep(sweep, "Array(from result set)", derived("select array['a','b']::text[] as x", from(rows -> rows.getArray(1))), Array.class);
        sweep(sweep, "Array(from getObject)", derived("select array['a','b']::text[] as x", from(rows -> rows.getObject(1))), Array.class);
        // Application defined types: the driver looks a type up in its catalog on first use, on a fresh connection every time.
        sweep(sweep, "ResultSet(custom type)", results(null, "select 'ok'::surf_mood as x, 1 as id", false, "none", false), ResultSet.class);
        sweep(sweep, "ResultSetMetaData(custom type)", derived(null, "select 'ok'::surf_mood as x", from(rows -> rows.getMetaData())), ResultSetMetaData.class);
        sweep(sweep, "ParameterMetaData(custom type)", parameterMetadata(null, "select ?::surf_mood"), ParameterMetaData.class);
        sweep(sweep, "Array(custom type)", derived(null, "select array['ok']::surf_mood[] as x", from(rows -> rows.getArray(1))), Array.class);
        // A cursor (fetch size 1 in a transaction): the next block is fetched by an Execute of the open portal, with no parse and no
        // bind (TASK-160, F1). Opened by the call's own recording it is an execution of a recorded text; opened before, it is refused.
        sweep(sweep, "ResultSet(cursor opened while recording)", cursorOpenedWhileRecording(), ResultSet.class);
        sweep(sweep, "ResultSet(cursor opened before recording)", cursorOpenedBeforeTheRecording(), ResultSet.class);
        sweep(sweep, "Statement(cursor opened before recording)", statementWithACursorOpenedBeforeTheRecording(), Statement.class);
        sweep(sweep, "PreparedStatement(cursor opened before recording)", preparedStatementWithACursorOpenedBeforeTheRecording(), PreparedStatement.class);
        sweep(sweep, "Blob", derived("select 1::oid as x", from(rows -> rows.getBlob(1))), Blob.class);
        sweep(sweep, "Clob", derived("select 1::oid as x", from(rows -> rows.getClob(1))), Clob.class);
        assertTrue(sweep.violations.isEmpty(), sweep.violations.size() + " violations:\n" + String.join("\n", sweep.violations));
        // The sweep is not vacuous: it refused calls, recorded executions and met the driver's housekeeping.
        assertTrue(sweep.calls > 2000, "calls " + sweep.calls);
        assertTrue(sweep.refused > 50, "refused " + sweep.refused);
        assertTrue(sweep.recordedExecutions > 30, "recorded executions " + sweep.recordedExecutions);
        assertTrue(sweep.housekeeping > 8, "housekeeping " + sweep.housekeeping);
        assertTrue(sweep.typeLookups > 20, "type lookups " + sweep.typeLookups);
        // The continuations of a portal are really on the wire and accounted for (next and isLast fetch the next block): on the first
        // version of the tap, which noted no Execute message, this count was zero.
        assertTrue(sweep.continuations >= 6, "continuations of an open portal " + sweep.continuations);
        for (String family : List.of("DatabaseMetaData.getTables", "Connection(autocommit).createArrayOf", "ResultSet(pending update).updateRow",
                "ResultSet(insert row).insertRow", "ResultSet(read).deleteRow", "PreparedStatement.executeUpdate", "Array(from result set).getResultSet",
                "PreparedStatement(transaction).setBlob", "PreparedStatement(transaction).setObject", "CallableStatement(transaction).setClob",
                "Statement(transaction).execute", "Connection(transaction).createBlob",
                // the cursor families (TASK-160, F1): the methods that move the position, in both stages of the cursor
                "ResultSet(cursor opened before recording).next", "ResultSet(cursor opened before recording).isLast",
                "ResultSet(cursor opened while recording).next", "ResultSet(cursor opened while recording).isLast",
                "Statement(cursor opened before recording).getResultSet", "Statement(cursor opened before recording).getGeneratedKeys",
                "Statement(cursor opened before recording).getMoreResults",
                // a rejected execution next to a cursor opened before the recording (TASK-161, F1)
                "PreparedStatement(cursor opened before recording).executeQuery", "PreparedStatement(cursor opened before recording).getResultSet",
                "PreparedStatement(cursor opened before recording).executeUpdate")) {
            assertTrue(sweep.seen.contains(family), family + " was not swept");
        }
    }

    // ------------------------------------------------------------------------------------------------------------------------
    // The measurement itself (separate review C2): its accounting and its arguments are proved on their own, because a sweep that is
    // green with a weakened accounting or with null arguments proves nothing.

    private static Accounted accountOf(String key, boolean describes, String preparedSql, List<String> recorded, WireTap.Message... wire) {
        return account(List.of(wire), recorded, key, preparedSql, describes);
    }

    @Test
    void theAccountingSortsEveryKindOfMessageAndNamesWhatNoRecordingHolds() {
        List<String> recorded = List.of("select id from surf_probe where id = ?");
        String held = "select id from surf_probe where id = $1";
        String lookup = "SELECT e.typdelim FROM pg_catalog.pg_type t, pg_catalog.pg_type e WHERE t.oid = $1 and t.typelem = e.oid";
        // Everything that is accounted for: a recorded execution as a simple query with two statements, as a parse and as the bind of
        // a named statement, transaction control, the housekeeping of the method and a type lookup.
        Accounted fine = accountOf("DataSource.getConnection", false, null, recorded,
            new WireTap.Message('Q', held + "; " + held, 0), new WireTap.Message('P', held, 0), new WireTap.Message('B', held, 0),
            new WireTap.Message('Q', "BEGIN", 0), new WireTap.Message('P', "SET application_name = 'probe'", 0),
            new WireTap.Message('P', lookup, 0), new WireTap.Message('Q', lookup, 0));
        assertEquals(List.of(), fine.violations());
        assertEquals(4, fine.recorded());
        assertEquals(2, fine.housekeeping());
        assertEquals(2, fine.typeLookups());
        // Every message of the following kinds is a violation on its own.
        assertEquals(1, accountOf("Statement.execute", false, null, recorded, new WireTap.Message('F', "", 954)).violations().size(), "a function call");
        // a message of a type the tap does not know, noted as such (TASK-160, F1), and an Execute or a Describe of a statement it never saw
        Accounted unknown = accountOf("Statement.execute", false, null, recorded, new WireTap.Message('?', "a frontend message of the unknown type 'z'", 0));
        assertEquals(List.of("a frontend message of the unknown type 'z'"), unknown.violations(), "an unknown type of message");
        assertEquals(1, accountOf("Statement.execute", false, null, recorded, new WireTap.Message('E', WireTap.UNKNOWN, 0, "C_9")).violations().size(),
            "an Execute of a portal the tap never saw bound");
        assertEquals(1, accountOf("Statement.execute", false, null, recorded, new WireTap.Message('Q', "select secret from surf_probe", 0)).violations().size(), "unknown SQL");
        assertEquals(1, accountOf("Statement.execute", false, null, recorded, new WireTap.Message('P', "select secret from surf_probe", 0)).violations().size(), "unknown SQL in a parse");
        assertEquals(1, accountOf("Statement.execute", false, null, recorded, new WireTap.Message('B', "select secret from surf_probe", 0)).violations().size(), "unknown SQL in a bind");
        assertEquals(1, accountOf("Statement.execute", false, null, recorded, new WireTap.Message('Q', held + "; select secret from surf_probe", 0)).violations().size(),
            "the second statement of a held first one");
        assertEquals(1, accountOf("Statement.execute", false, null, recorded, new WireTap.Message('Q', "select secret from surf_probe; " + held, 0)).violations().size(),
            "the first statement before a held second one");
        assertEquals(1, accountOf("Statement.execute", false, null, recorded, new WireTap.Message('P', "SET application_name = 'probe'", 0)).violations().size(),
            "the housekeeping of another method");
        assertEquals(1, accountOf("Statement.execute", false, null, recorded, new WireTap.Message('P', lookup.replace("pg_catalog.pg_type t,", "pg_catalog.pg_class t,"), 0)).violations().size(),
            "a lookup in another table");
        assertEquals(1, accountOf("Statement.execute", false, null, recorded, new WireTap.Message('P', lookup + " for update", 0)).violations().size(),
            "a lookup that locks");
        assertEquals(1, accountOf("Statement.execute", false, "select 1", recorded, new WireTap.Message('P', "select 1", 0)).violations().size(), "a describe nobody asked for");
        // A describing method: the flow is a parse and a describe of that statement (TASK-160, H4).
        Accounted described = accountOf("Statement.execute", true, "select 1", recorded,
            new WireTap.Message('P', "select 1", 0, ""), new WireTap.Message('D', "select 1", 0, "S:"));
        assertEquals(List.of(), described.violations());
        assertEquals(1, described.describes());
        // The instrument's own observation of the isolation level is ignored, an empty statement runs nothing.
        assertEquals(List.of(), accountOf("Statement.execute", false, null, recorded, new WireTap.Message('Q', OBSERVATION, 0), new WireTap.Message('Q', ";", 0)).violations());
        // Only the instrument's own observation is ignored, and transaction control is only that: no addition makes a statement of it.
        assertEquals(1, accountOf("Statement.execute", false, null, recorded, new WireTap.Message('Q', OBSERVATION + " from surf_probe", 0)).violations().size(), "an observation with more");
        assertEquals(List.of(), accountOf("Statement.execute", false, null, recorded, new WireTap.Message('Q', "BEGIN READ ONLY", 0),
            new WireTap.Message('Q', "BEGIN ISOLATION LEVEL REPEATABLE READ, READ ONLY", 0), new WireTap.Message('Q', "ROLLBACK TO SAVEPOINT s1", 0)).violations());
        assertEquals(1, accountOf("Statement.execute", false, null, recorded, new WireTap.Message('Q', "COMMIT AND CHAIN", 0)).violations().size(), "commit with an addition");
        assertEquals(1, accountOf("Statement.execute", false, null, recorded, new WireTap.Message('Q', "SAVEPOINT s1 select 1", 0)).violations().size(), "savepoint with an addition");
        assertEquals(1, accountOf("Statement.execute", false, null, recorded, new WireTap.Message('Q', "BEGIN select 1", 0)).violations().size(), "begin with a statement");
    }

    /**
     * TASK-160, H4: the exception for a describing method is granted from the flow of the protocol, not from the flag of the method
     * and the text of the statement. Every one of these messages carries the text of the prepared statement and a describing method
     * is asked for, and only the parse followed by the describe of that very statement, with nothing in the call that runs or binds
     * it, is a describe.
     */
    @Test
    void aDescribeIsGrantedFromTheFlowOfTheProtocolAndNeverFromTheFlagAndTheTextAlone() {
        List<String> recorded = List.of();
        String sql = "select ?::int, ?::text";
        String text = "select $1::int, $2::text";
        WireTap.Message parse = new WireTap.Message('P', text, 0, "");
        WireTap.Message describe = new WireTap.Message('D', text, 0, "S:");
        assertEquals(List.of(), accountOf("PreparedStatement.getMetaData", true, sql, recorded, parse, describe).violations(), "the flow of a describe");
        assertEquals(1, accountOf("PreparedStatement.getMetaData", true, sql, recorded, parse, describe).describes());
        // the flag and the text alone, without a describe on the wire
        assertEquals(1, accountOf("PreparedStatement.getMetaData", true, sql, recorded, parse).violations().size(), "a parse alone");
        // a simple query with the very same text, with a describe of that statement next to it
        assertEquals(1, accountOf("PreparedStatement.getMetaData", true, sql, recorded, new WireTap.Message('Q', text, 0), describe).violations().size(),
            "a simple query is never a describe");
        assertEquals(1, accountOf("PreparedStatement.getMetaData", true, sql, recorded, new WireTap.Message('Q', text, 0)).violations().size(),
            "a simple query alone");
        // a parse and a describe of that statement, but the call also binds or runs the text
        // (the parse is then no describe either, and the bind or the execution is a violation of its own: two of them)
        assertEquals(2, accountOf("PreparedStatement.getMetaData", true, sql, recorded, parse, describe, new WireTap.Message('B', text, 0, "")).violations().size(),
            "a bind of the text");
        assertEquals(2, accountOf("PreparedStatement.getMetaData", true, sql, recorded, parse, describe, new WireTap.Message('E', text, 0, "")).violations().size(),
            "an execution of the text");
        // a describe of another statement, a describe of a portal, a method that does not describe
        assertEquals(1, accountOf("PreparedStatement.getMetaData", true, sql, recorded, parse, new WireTap.Message('D', "select 2", 0, "S:")).violations().size(),
            "the describe names another statement");
        assertEquals(1, accountOf("PreparedStatement.getMetaData", true, sql, recorded, parse, new WireTap.Message('D', text, 0, "P:C_1")).violations().size(),
            "the describe is of a portal");
        assertEquals(1, accountOf("PreparedStatement.executeQuery", false, sql, recorded, parse, describe).violations().size(),
            "a method that does not describe");
        // a describe whose statement the tap never saw is no flow either
        assertEquals(2, accountOf("PreparedStatement.getMetaData", true, sql, recorded, parse, new WireTap.Message('D', WireTap.UNKNOWN, 0, "S:x")).violations().size(),
            "the parse is no describe and the describe nobody can resolve is a violation (TASK-161, F3)");
    }

    /**
     * TASK-161, F3 (Codex report on TASK-160): the describe is granted for a parse only when a {@code D} of the very same statement
     * (its name, not only its text) follows that parse in the same call. The class is the order of the two messages, the identity of
     * the statement by name for equal and different text, several describes in one call, and a describe the tap cannot resolve.
     */
    @Test
    void aDescribeIsGrantedOnlyForTheStatementItsParseNamesAndOnlyWhenTheDescribeFollowsTheParse() {
        List<String> recorded = List.of();
        String sql = "select ?::int, ?::text";
        String text = "select $1::int, $2::text";
        String method = "PreparedStatement.getMetaData";
        WireTap.Message parse1 = new WireTap.Message('P', text, 0, "S_1");
        WireTap.Message parse2 = new WireTap.Message('P', text, 0, "S_2");
        WireTap.Message describe1 = new WireTap.Message('D', text, 0, "S:S_1");
        WireTap.Message describe2 = new WireTap.Message('D', text, 0, "S:S_2");
        // the control: a parse and the describe of the same statement
        assertEquals(List.of(), accountOf(method, true, sql, recorded, parse2, describe2).violations(), "P(S_2), D(S_2)");
        assertEquals(1, accountOf(method, true, sql, recorded, parse2, describe2).describes());
        // the same text under another name: the describe is of another statement
        assertEquals(1, accountOf(method, true, sql, recorded, parse2, describe1).violations().size(), "P(S_2), D(S_1) with the same text");
        // the describe before the parse, whatever the names
        assertEquals(1, accountOf(method, true, sql, recorded, describe1, parse2).violations().size(), "D(S_1), P(S_2) with the same text");
        assertEquals(1, accountOf(method, true, sql, recorded, describe2, parse2).violations().size(), "D(S_2), P(S_2): the describe comes first");
        // several describes in one call: each parse needs its own describe after it
        Accounted both = accountOf(method, true, sql, recorded, parse1, describe1, parse2, describe2);
        assertEquals(List.of(), both.violations(), "P(S_1), D(S_1), P(S_2), D(S_2)");
        assertEquals(2, both.describes());
        assertEquals(1, accountOf(method, true, sql, recorded, parse1, parse2, describe2).violations().size(), "P(S_1), P(S_2), D(S_2): S_1 is never described");
        assertEquals(1, accountOf(method, true, sql, recorded, parse1, describe2, parse2, describe1).violations().size(),
            "P(S_1), D(S_2), P(S_2), D(S_1): S_1 is described after its parse, S_2 only before its parse, so the parse of S_2 is the one without a describe");
        // a describe the tap cannot resolve is a violation of its own and is never skipped (with and without a parse of the same call)
        WireTap.Message unknown = new WireTap.Message('D', WireTap.UNKNOWN, 0, "S:S_9");
        assertEquals(1, accountOf(method, false, sql, recorded, unknown).violations().size(), "a lone describe of a statement the tap never saw");
        assertTrue(accountOf(method, false, sql, recorded, unknown).violations().getFirst().contains("whose text the tap never saw"),
            "named as such, not as an execution of some text: " + accountOf(method, false, sql, recorded, unknown).violations());
        // the same name parsed twice with different text: the describe of the second text is no describe of the first parse
        WireTap.Message reparse = new WireTap.Message('P', "select 7", 0, "S_1");
        WireTap.Message describeReparse = new WireTap.Message('D', "select 7", 0, "S:S_1");
        assertEquals(2, accountOf(method, true, sql, recorded, parse1, reparse, describeReparse).violations().size(),
            "P(S_1, text), P(S_1, other), D(S_1, other): the text of the describe is not the text of the first parse");
        assertEquals(2, accountOf(method, true, sql, recorded, parse2, unknown).violations().size(), "the parse is no describe and the describe is a violation");
        assertEquals(1, accountOf(method, true, sql, recorded, parse2, describe2, unknown).violations().size(), "a described parse and one more unresolvable describe");
        // a describe of a portal is no describe of a statement and runs nothing by itself
        assertEquals(1, accountOf(method, true, sql, recorded, parse2, new WireTap.Message('D', text, 0, "P:C_1")).violations().size(), "a portal describe is not a describe of the parse");
    }

    /**
     * TASK-160, F1: every {@code Execute} is accounted for by the text of the statement its portal was bound to, whether the portal
     * was bound in the call (the first block) or before it (a further block of a cursor).
     */
    @Test
    void everyExecuteOfAPortalIsAccountedForByTheTextItsPortalWasBoundTo() {
        List<String> recorded = List.of("select g from generate_series(1, 5) g");
        String held = "select g from generate_series(1, 5) g";
        // the first block: parsed, bound and executed in one call, all of the held text
        Accounted first = accountOf("Statement.executeQuery", false, null, recorded, new WireTap.Message('P', held, 0, ""),
            new WireTap.Message('B', held, 0, "C_1"), new WireTap.Message('E', held, 0, "C_1"));
        assertEquals(List.of(), first.violations());
        assertEquals(0, first.continuations());
        // the same portal executed twice in one call: the second Execute is a further block
        Accounted twice = accountOf("Statement.executeQuery", false, null, recorded, new WireTap.Message('B', held, 0, "C_1"),
            new WireTap.Message('E', held, 0, "C_1"), new WireTap.Message('E', held, 0, "C_1"));
        assertEquals(List.of(), twice.violations());
        assertEquals(1, twice.continuations());
        // a further block: an Execute with no bind in the call, of the held text, is accounted for and counted
        Accounted further = accountOf("ResultSet.next", false, null, recorded, new WireTap.Message('E', held, 0, "C_1"));
        assertEquals(List.of(), further.violations());
        assertEquals(1, further.continuations());
        assertEquals(1, further.recorded());
        // a further block of a portal whose statement no recording holds
        Accounted unrecorded = accountOf("ResultSet.next", false, null, List.of(), new WireTap.Message('E', held, 0, "C_1"));
        assertEquals(1, unrecorded.violations().size(), "a continuation nobody recorded");
        assertEquals(1, unrecorded.continuations());
        // an Execute of a portal the tap never saw bound, a bind of a statement it never saw parsed
        assertEquals(1, accountOf("ResultSet.next", false, null, recorded, new WireTap.Message('E', WireTap.UNKNOWN, 0, "C_9")).violations().size());
        assertEquals(1, accountOf("Statement.executeQuery", false, null, recorded, new WireTap.Message('B', WireTap.UNKNOWN, 0, "C_9")).violations().size());
        // an Execute of a portal bound to housekeeping or to a type lookup is accounted for like the statement itself
        assertEquals(List.of(), accountOf("Connection.commit", false, null, List.of(), new WireTap.Message('E', "COMMIT", 0, "")).violations());
        assertEquals(1, accountOf("Statement.execute", false, null, List.of(), new WireTap.Message('E', "select secret from surf_probe", 0, "")).violations().size());
        // a describe and a close run nothing; a message of an unknown type is never accounted for
        assertEquals(List.of(), accountOf("ResultSet.close", false, null, List.of(), new WireTap.Message('C', held, 0, "P:C_1"), new WireTap.Message('D', held, 0, "P:C_1")).violations());
        assertEquals(1, accountOf("ResultSet.close", false, null, List.of(), new WireTap.Message('?', "a frontend message of the unknown type 'Z'", 0)).violations().size());
    }

    @Test
    void theArgumentsOfTheSweepCarryRealValuesForEveryTypeThatCarriesData() throws Exception {
        for (Object[] expectation : new Object[][] {
            { "setBinaryStream", java.io.InputStream.class }, { "setCharacterStream", java.io.Reader.class }, { "setBlob", Blob.class },
            { "setClob", Clob.class }, { "setNClob", java.sql.NClob.class }, { "setArray", Array.class }, { "setBytes", byte[].class },
            { "setBigDecimal", BigDecimal.class }, { "setDate", java.sql.Date.class }, { "setTime", java.sql.Time.class },
            { "setTimestamp", java.sql.Timestamp.class }, { "setURL", java.net.URL.class } }) {
            Class<?> type = (Class<?>) expectation[1];
            Method method = PreparedStatement.class.getMethod((String) expectation[0], int.class, type);
            assertEquals(null, arguments(method, 0)[1], expectation[0] + " takes null in the first set");
            for (int set = 1; set < 3; set++) {
                Object value = arguments(method, set)[1];
                assertTrue(type.isInstance(value), expectation[0] + " must be given a real " + type.getSimpleName() + " in set " + set + " and was given " + value);
            }
        }
        // The driver's own catalog lookups need a real calendar and a real target type too.
        assertTrue(arguments(PreparedStatement.class.getMethod("setObject", int.class, Object.class, java.sql.SQLType.class), 1)[2] instanceof java.sql.SQLType);
    }

    @Test
    void theSubjectsOfTheTransactionFamiliesReallyRunInATransaction() throws Exception {
        for (Class<?> kind : List.of(Statement.class, PreparedStatement.class, CallableStatement.class)) {
            Subject subject = statements(kind, true).make();
            assertTrue(subject.inTransaction());
            assertFalse(subject.connection().getAutoCommit(), kind.getSimpleName() + " in a transaction must not be in the automatic commit mode");
            subject.connection().rollback();
            assertTrue(statements(kind, false).make().connection().getAutoCommit(), kind.getSimpleName() + " in the other family must be in the automatic commit mode");
        }
    }

    // ------------------------------------------------------------------------------------------------------------------------
    // The scenarios of the report.

    private static String lastQueryOf(Connection connection, String marker) throws Exception {
        return lastQuery(pid(connection), marker);
    }

    /** F2, first proof: {@code getTables} (like every metadata call that runs a query) is refused at the call, before the driver runs it. */
    @Test
    void aMetadataCallThatRunsAQueryIsRefusedBeforeTheDriverIsCalled() throws Exception {
        Connection connection = observed.getConnection();
        int pid = pid(connection);
        String marker = marker(new Subject(connection, connection, pid, false, null));
        HeldStatements.record();
        List<String> sql;
        try {
            DatabaseMetaData data = connection.getMetaData();
            assertThrows(IllegalStateException.class, () -> data.getTables(null, null, "surf_probe", null));
            assertThrows(IllegalStateException.class, () -> data.getColumns(null, null, "surf_probe", null));
            assertThrows(IllegalStateException.class, () -> data.getPrimaryKeys(null, null, "surf_probe"));
            assertThrows(IllegalStateException.class, data::getTypeInfo);
            assertThrows(IllegalStateException.class, data::getMaxUserNameLength);
            assertEquals(marker, lastQuery(pid, marker), "the driver must not have run the metadata query");
            // What needs no query stays usable, and its result sets lead to no unobserved statement.
            assertEquals("PostgreSQL", data.getDatabaseProductName());
            try (ResultSet types = data.getTableTypes()) {
                assertThrows(IllegalStateException.class, types::getStatement);
            }
        } finally {
            sql = HeldStatements.recordedReads().stream().map(HeldStatements.Read::sql).toList();
        }
        assertEquals(List.of(), sql);
        connection.close();
    }

    /** F2, second proof: no array of the driver, from a result set or from the connection, leads to an unobserved statement. */
    @Test
    void anArrayOfTheDriverLeadsToNoUnobservedStatement() throws Exception {
        Connection connection = observed.getConnection();
        int pid = pid(connection);
        String marker = marker(new Subject(connection, connection, pid, false, null));
        HeldStatements.record();
        List<String> sql;
        try (Statement statement = connection.createStatement(); ResultSet rows = statement.executeQuery("select array['a','b']::text[] as x")) {
            rows.next();
            Array array = rows.getArray(1);
            assertTrue(Proxy.isProxyClass(array.getClass()), "the array of a result set is an observed one");
            assertEquals(List.of("a", "b"), List.of((Object[]) array.getArray()));
            try (ResultSet elements = array.getResultSet()) {
                assertThrows(IllegalStateException.class, elements::getStatement);
            }
            Object viaGetObject = rows.getObject(1);
            assertTrue(Proxy.isProxyClass(viaGetObject.getClass()), "getObject of an array column hands out an observed array");
            // The array made by the connection never reaches the driver: it needs a catalog query of its own.
            String before = lastQuery(pid, marker);
            assertThrows(IllegalStateException.class, () -> connection.createArrayOf("text", new Object[] { "a" }));
            assertEquals(before, lastQuery(pid, marker));
            // An observed array is still a usable parameter, and the statement that takes it is recorded.
            try (PreparedStatement prepared = connection.prepareStatement("select ?::text[] = array['a','b']::text[]")) {
                prepared.setArray(1, array);
                try (ResultSet equal = prepared.executeQuery()) {
                    equal.next();
                    assertTrue(equal.getBoolean(1));
                }
            }
        } finally {
            sql = HeldStatements.recordedReads().stream().map(HeldStatements.Read::sql).toList();
        }
        assertEquals(List.of("select array['a','b']::text[] as x", "select ?::text[] = array['a','b']::text[]"), sql);
        connection.close();
    }

    /**
     * The write paths of a result set (and the first use of an updatable one, which looks up the primary key of its table) run
     * statements the driver builds itself: refused while recording, nothing written, also for a result set that was made and
     * changed while nothing was recorded.
     */
    @Test
    void theWritePathsOfAResultSetAndTheFetchOfACursorAreRefused() throws Exception {
        reseed();
        Connection connection = observed.getConnection();
        int pid = pid(connection);
        String marker = marker(new Subject(connection, connection, pid, false, null));
        Statement writing = connection.createStatement(ResultSet.TYPE_SCROLL_INSENSITIVE, ResultSet.CONCUR_UPDATABLE);
        ResultSet writable = writing.executeQuery("select id, x from surf_probe order by id");
        writable.next();
        writable.updateInt(2, 98);
        String before = lastQuery(pid, marker);
        HeldStatements.record();
        try {
            assertThrows(IllegalStateException.class, writable::updateRow);
            assertThrows(IllegalStateException.class, writable::refreshRow);
            assertThrows(IllegalStateException.class, writable::deleteRow);
            assertThrows(IllegalStateException.class, () -> writable.updateInt(2, 99));
            assertThrows(IllegalStateException.class, () -> writable.updateString("x", "99"));
            assertThrows(IllegalStateException.class, writable::moveToInsertRow);
            assertThrows(IllegalStateException.class, writable::insertRow);
            assertThrows(IllegalStateException.class, writable::cancelRowUpdates);
            assertEquals(before, lastQuery(pid, marker), "the driver must not have run a statement of its own");
        } finally {
            HeldStatements.recordedReads();
        }
        // The same for a result set that nobody has used yet: its first use would look up the primary key.
        ResultSet fresh = connection.createStatement(ResultSet.TYPE_SCROLL_INSENSITIVE, ResultSet.CONCUR_UPDATABLE)
            .executeQuery("select id, x from surf_probe order by id");
        fresh.next();
        String freshBefore = lastQuery(pid, marker);
        HeldStatements.record();
        try {
            assertThrows(IllegalStateException.class, () -> fresh.updateInt(2, 1));
            assertEquals(freshBefore, lastQuery(pid, marker));
        } finally {
            HeldStatements.recordedReads();
        }
        try (Connection raw = real.getConnection(); Statement statement = raw.createStatement(); ResultSet rows = statement.executeQuery("select id, x from surf_probe order by id")) {
            rows.next();
            assertEquals(10, rows.getInt(2));
            rows.next();
            assertEquals(20, rows.getInt(2));
            assertFalse(rows.next(), "no row was inserted");
        }
        connection.close();
        // A cursor handed out as a value is fetched by a statement of the driver nobody sees: refused, its name stays readable.
        try (Connection cursors = observed.getConnection()) {
            cursors.setAutoCommit(false);
            HeldStatements.record();
            try (Statement statement = cursors.createStatement(); ResultSet rows = statement.executeQuery("select 'abc'::refcursor as x")) {
                rows.next();
                assertEquals("abc", rows.getString(1));
                assertThrows(IllegalStateException.class, () -> rows.getObject(1));
                assertThrows(IllegalStateException.class, () -> rows.getObject("x"));
                assertThrows(IllegalStateException.class, () -> rows.getObject(1, Object.class));
            } finally {
                HeldStatements.recordedReads();
            }
        }
    }

    /**
     * {@code setNull} with a type name asks the type cache of the driver, which looks the type up by its name (a read of the catalog
     * that nobody records); the form with two arguments, which the application uses, does not. The one is refused while recording
     * and works otherwise, the other stays usable on a prepared and on a callable statement (TASK-159, F2: the sweep passes the
     * type lookup as the allowed class, so this refusal needs a test of its own).
     */
    @Test
    void setNullWithATypeNameIsRefusedWhileRecordingAndTheFormOfTwoArgumentsIsNot() throws Exception {
        try (Connection connection = observed.getConnection();
             PreparedStatement prepared = connection.prepareStatement("select ?::text");
             CallableStatement call = connection.prepareCall("select ?::text")) {
            prepared.setNull(1, java.sql.Types.VARCHAR, "text");
            call.setNull(1, java.sql.Types.VARCHAR, "text");
            HeldStatements.record();
            try {
                for (PreparedStatement statement : List.of(prepared, call)) {
                    String kind = statement == prepared ? "PreparedStatement" : "CallableStatement";
                    IllegalStateException refused = assertThrows(IllegalStateException.class,
                        () -> statement.setNull(1, java.sql.Types.OTHER, "surf_mood"), kind);
                    assertTrue(refused.getMessage().contains("setNull") && refused.getMessage().contains("refused while the statements are recorded"), refused.getMessage());
                    statement.setNull(1, java.sql.Types.VARCHAR);
                }
            } finally {
                HeldStatements.recordedReads();
            }
        }
    }

    /** Large objects are read and written through the function call interface of the driver, not through a statement: refused. */
    @Test
    void largeObjectsAreRefusedWhileRecording() throws Exception {
        try (Connection connection = observed.getConnection()) {
            connection.setAutoCommit(false);
            Blob blob;
            Clob clob;
            try (Statement statement = connection.createStatement(); ResultSet rows = statement.executeQuery("select 1::oid as x")) {
                rows.next();
                // Made while nothing is recorded, used while recording: the object is observed from the start.
                blob = rows.getBlob(1);
                clob = rows.getClob(1);
                assertTrue(Proxy.isProxyClass(blob.getClass()));
                assertTrue(Proxy.isProxyClass(clob.getClass()));
                HeldStatements.record();
                try {
                    assertThrows(IllegalStateException.class, () -> rows.getBlob(1));
                    assertThrows(IllegalStateException.class, () -> rows.getClob(1));
                    assertThrows(IllegalStateException.class, () -> rows.getNClob(1));
                    assertThrows(IllegalStateException.class, blob::length);
                    assertThrows(IllegalStateException.class, () -> blob.getBytes(1, 1));
                    assertThrows(IllegalStateException.class, clob::length);
                    assertThrows(IllegalStateException.class, () -> connection.createBlob());
                } finally {
                    HeldStatements.recordedReads();
                }
            }
        }
    }

    /**
     * Every way to run a SQL text on a statement is recorded, for every kind of statement: all overloads of the execute family that
     * take a text, also on prepared and callable statements, where the driver runs the given text instead of the prepared one for
     * the overloads it does not override. Recorded before the call, so a text the driver refuses is in the report too.
     */
    @Test
    void everyExecuteOverloadThatTakesATextIsRecordedOnEveryKindOfStatement() throws Exception {
        int overloads = 0;
        for (Class<?> kind : List.of(Statement.class, PreparedStatement.class, CallableStatement.class)) {
            for (Method method : methodsOf(kind)) {
                if (!method.getName().startsWith("execute") || method.getName().endsWith("Batch") || method.getParameterCount() == 0
                    || method.getParameterTypes()[0] != String.class) {
                    continue;
                }
                overloads++;
                Subject subject = statements(kind).make();
                String text = "select 'recorded " + kind.getSimpleName() + "." + method.getName() + method.getParameterCount() + "'";
                Object[] arguments = arguments(method, 1);
                arguments[0] = text;
                HeldStatements.record();
                try {
                    method.invoke(subject.target(), arguments);
                } catch (InvocationTargetException refusedByTheDriver) {
                    // the driver may refuse the overload for a prepared statement; the text must be recorded all the same
                }
                List<String> sql = HeldStatements.recordedReads().stream().map(HeldStatements.Read::sql).toList();
                subject.connection().close();
                assertTrue(sql.contains(text), kind.getSimpleName() + "." + method.getName() + signature(method) + " is not recorded: " + sql);
            }
        }
        assertTrue(overloads >= 30, "overloads checked: " + overloads);
    }

    private static String signature(Method method) {
        return java.util.Arrays.toString(method.getParameterTypes());
    }

    /** The housekeeping a transaction manager needs works while recording, and it is not recorded as a statement of the application. */
    @Test
    void theHousekeepingOfATransactionStaysUsable() throws Exception {
        HeldStatements.record();
        List<String> sql;
        try (Connection connection = observed.getConnection()) {
            connection.setAutoCommit(false);
            connection.setTransactionIsolation(Connection.TRANSACTION_REPEATABLE_READ);
            assertEquals(Connection.TRANSACTION_REPEATABLE_READ, connection.getTransactionIsolation());
            try (Statement statement = connection.createStatement()) {
                statement.execute("select 1");
                java.sql.Savepoint savepoint = connection.setSavepoint();
                statement.execute("select 2");
                connection.rollback(savepoint);
                java.sql.Savepoint second = connection.setSavepoint();
                connection.releaseSavepoint(second);
            }
            assertTrue(connection.isValid(1));
            connection.commit();
            connection.rollback();
            connection.setAutoCommit(true);
        } finally {
            sql = HeldStatements.recordedReads().stream().map(HeldStatements.Read::sql).toList();
        }
        assertEquals(List.of("select 1", "select 2"), sql);
    }
}
