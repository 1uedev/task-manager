package taskmanager.assist;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.sql.CallableStatement;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.sql.DataSource;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import taskmanager.TestDatabase;

/**
 * TASK-161, F1 (Codex report on TASK-160): an execution the driver rejects changes nothing about the cursor of the result the
 * statement still holds. pgjdbc refuses {@code PreparedStatement.executeQuery(String)} (and its siblings) before it touches the
 * statement, so the earlier result stays reachable through {@code getResultSet()} and {@code getGeneratedKeys()}; the recorder
 * must not let the rejected call stand for the execution that opened that cursor, or {@code next()} continues an old cursor with
 * an Execute nobody refused and nobody recorded.
 *
 * <p>The class is every overload of every execution method that takes a text of a prepared and a callable statement that the
 * driver rejects before it touches the statement, in every situation of the cursor (opened before any recording, under an earlier
 * recording, under the running one), reached through the way the matrix names ({@code getResultSet}; the others are in single
 * tests) and judged by the refusal of the recorder. What the driver runs and then rejects, the plain statement, every way a result
 * is handed out again and the evidence on the wire are in {@link HeldStatementsRejectionOnTheWireTest}.
 */
class HeldStatementsRejectedExecutionTest {
    private static final String CURSOR = "select g from generate_series(1, 4) g";
    private static WireTap tap;
    private static DataSource real;
    private static DataSource observed;

    @BeforeAll
    static void connect() throws Exception {
        tap = WireTap.to(TestDatabase.createEmptyDatabase());
        real = new DriverManagerDataSource(tap.url(), TestDatabase.username(), TestDatabase.password());
        observed = (DataSource) new HeldStatements().postProcessAfterInitialization(real, "dataSource");
    }

    @AfterAll
    static void stop() {
        HeldStatements.recordedReads();
    }

    /** One way the cursor of an earlier result is reached once more: the result set itself or what the statement hands out. */
    private interface Again {
        ResultSet reach(Statement statement) throws Exception;
    }

    private static final Map<String, Again> RESULTS = new LinkedHashMap<>();

    static {
        RESULTS.put("getResultSet", Statement::getResultSet);
    }

    /** How one execution method with its arguments is called, for every overload the statement kinds have. */
    private record Call(Method method, Object[] args) {
        String name() {
            StringBuilder text = new StringBuilder(method.getName()).append('(');
            for (int i = 0; i < method.getParameterTypes().length; i++) {
                text.append(i == 0 ? "" : ", ").append(method.getParameterTypes()[i].getSimpleName());
            }
            return text.append(')').toString();
        }

        /** The call has run; false when the driver rejected it with an SQL exception. */
        boolean accepted(Statement statement) throws Exception {
            try {
                method.invoke(statement, args);
                return true;
            } catch (InvocationTargetException failed) {
                if (failed.getCause() instanceof SQLException) {
                    return false;
                }
                throw new AssertionError(name() + " failed in another way than a rejection", failed.getCause());
            }
        }
    }

    /** Every overload of every execution method that takes the text of a statement, with arguments the driver can take. */
    private static List<Call> overloads(Class<? extends Statement> type) {
        List<Call> calls = new ArrayList<>();
        for (Method method : type.getMethods()) {
            String name = method.getName();
            if (!(name.equals("execute") || name.equals("executeQuery") || name.equals("executeUpdate") || name.equals("executeLargeUpdate"))) {
                continue;
            }
            Class<?>[] types = method.getParameterTypes();
            if (types.length == 0 || types[0] != String.class) {
                continue;
            }
            Object[] args = new Object[types.length];
            args[0] = CURSOR;
            for (int i = 1; i < types.length; i++) {
                if (types[i] == int.class) {
                    args[i] = Statement.NO_GENERATED_KEYS;
                } else if (types[i] == int[].class) {
                    args[i] = new int[] {1};
                } else if (types[i] == String[].class) {
                    args[i] = new String[] {"g"};
                } else {
                    throw new AssertionError("an overload this test does not know: " + method);
                }
            }
            calls.add(new Call(method, args));
        }
        calls.sort(java.util.Comparator.comparing(Call::name));
        return calls;
    }

    private static void assertRefused(ResultSet rows, String way) {
        for (String name : List.of("next", "isLast")) {
            IllegalStateException refused = assertThrows(IllegalStateException.class, () -> {
                if ("next".equals(name)) {
                    rows.next();
                } else {
                    rows.isLast();
                }
            }, way + ": " + name);
            assertTrue(refused.getMessage().contains("refused while the statements are recorded") && refused.getMessage().contains("opened before"),
                way + ": " + name + ": " + refused.getMessage());
        }
    }

    /**
     * The cursor opened under the running recording is never refused, whatever the rejection did to it: the driver rejects some
     * calls only after it ran the text (a text that returns rows given to executeLargeUpdate), and then the earlier result is
     * gone and holds no row, while a call rejected before it touched the statement leaves all remaining rows to read.
     */
    private static void assertReadable(ResultSet rows, int already, String way) throws Exception {
        int count = already;
        while (rows.next()) {
            count++;
        }
        assertTrue(count == 4 || count == already, way + ": " + count + " rows");
    }

    private static void prepareWhenCursorOpened(PreparedStatement statement, Connection connection) throws Exception {
        connection.setAutoCommit(false);
        statement.setFetchSize(1);
    }

    @Test
    void theCursorOfAPreparedStatementSurvivesTheRejectionOfExecuteQueryWithAText() throws Exception {
        // the reproduction of the report: the rejected call must not stand for the execution that opened the cursor
        try (Connection connection = observed.getConnection(); PreparedStatement statement = connection.prepareStatement(CURSOR)) {
            prepareWhenCursorOpened(statement, connection);
            ResultSet first = statement.executeQuery();
            assertTrue(first.next());
            HeldStatements.record();
            assertThrows(SQLException.class, () -> statement.executeQuery("select 1"));
            assertRefused(statement.getResultSet(), "statement.getResultSet after the rejected executeQuery(String)");
            assertRefused(first.getStatement().getResultSet(), "rows.getStatement().getResultSet after the rejected executeQuery(String)");
            assertRefused(first, "the result set the first execution made");
            assertEquals(List.of("select 1"), HeldStatements.recordedReads().stream().map(HeldStatements.Read::sql).toList(),
                "the refused continuation recorded nothing; the rejected text is recorded like one that ran");
            connection.rollback();
        }
    }

    @Test
    void theKeysOfAnExecutionBeforeTheRecordingSurviveTheRejectionToo() throws Exception {
        try (Connection connection = observed.getConnection()) {
            connection.setAutoCommit(false);
            try (Statement setup = connection.createStatement()) {
                setup.execute("create temp table rejected_keys (id serial, v int)");
            }
            try (PreparedStatement statement = connection.prepareStatement(
                "insert into rejected_keys (v) values (1), (2), (3) returning id", Statement.RETURN_GENERATED_KEYS)) {
                statement.setFetchSize(1);
                statement.executeUpdate();
                HeldStatements.record();
                assertThrows(SQLException.class, () -> statement.executeUpdate("select 1"));
                assertRefused(statement.getGeneratedKeys(), "statement.getGeneratedKeys after the rejected executeUpdate(String)");
                HeldStatements.recordedReads();
            }
            connection.rollback();
        }
    }

    @Test
    void everyRejectedOverloadOfEveryExecutionMethodLeavesTheOpeningOfTheCursorAsItWas() throws Exception {
        List<String> rejectedSomewhere = new ArrayList<>();
        for (Class<? extends Statement> kind : List.of(PreparedStatement.class, CallableStatement.class)) {
            for (Call call : overloads(kind)) {
                for (String situation : List.of("before any recording", "under an earlier recording", "under the running recording")) {
                    try (Connection connection = observed.getConnection();
                         Statement statement = kind == PreparedStatement.class ? connection.prepareStatement(CURSOR) : connection.prepareCall(CURSOR)) {
                        connection.setAutoCommit(false);
                        statement.setFetchSize(1);
                        String way = kind.getSimpleName() + "." + call.name() + ", cursor opened " + situation;
                        if (situation.equals("under the running recording")) {
                            HeldStatements.record();
                        }
                        ResultSet first = ((PreparedStatement) statement).executeQuery();
                        assertTrue(first.next(), way);
                        if (situation.equals("under an earlier recording")) {
                            HeldStatements.recordedReads();
                            HeldStatements.record();
                        } else if (situation.equals("before any recording")) {
                            HeldStatements.record();
                        }
                        int wireFrom = tap.mark();
                        boolean accepted = call.accepted(statement);
                        // some overloads the driver runs and then rejects (a text that returns rows given to executeLargeUpdate): the
                        // text was recorded as an execution, and what the statement holds afterwards is the result of that execution
                        boolean ran = tap.between(wireFrom, tap.mark()).stream().anyMatch(message -> CURSOR.equals(message.text()));
                        if (accepted) {
                            // the driver ran the text itself: a new execution, which the recorder sees and which closed the old cursor
                            HeldStatements.recordedReads();
                            connection.rollback();
                            continue;
                        }
                        rejectedSomewhere.add(kind.getSimpleName() + "." + call.name());
                        for (Map.Entry<String, Again> result : RESULTS.entrySet()) {
                            ResultSet again = result.getValue().reach(statement);
                            assertNotNull(again, way + ": " + result.getKey());
                            if (situation.equals("under the running recording")) {
                                assertReadable(again, 1, way + ": " + result.getKey());
                            } else if (ran) {
                                assertReadable(again, 0, way + ": the driver ran the text, " + result.getKey());
                            } else {
                                assertRefused(again, way + ": " + result.getKey());
                            }
                        }
                        HeldStatements.recordedReads();
                        connection.rollback();
                    }
                }
            }
        }
        // the class is not empty: the driver rejects at least the four string overloads of a prepared statement
        for (String name : List.of("execute(String)", "executeQuery(String)", "executeUpdate(String)", "executeLargeUpdate(String)")) {
            assertTrue(rejectedSomewhere.contains("PreparedStatement." + name), name + " was rejected: " + rejectedSomewhere);
        }
    }

    @Test
    void anAcceptedBatchUnderTheRecordingTakesTheOpeningOfItsOwnAndNotTheOneOfTheEarlierCursor() throws Exception {
        // the other side of F1: what the driver accepted is the execution of the results the statement hands out afterwards
        try (Connection connection = observed.getConnection(); Statement statement = connection.createStatement()) {
            connection.setAutoCommit(false);
            statement.execute("create temp table accepted_batch (id int)");
            statement.setFetchSize(1);
            ResultSet first = statement.executeQuery(CURSOR);
            assertTrue(first.next());
            HeldStatements.record();
            statement.addBatch("insert into accepted_batch values (1)");
            statement.executeBatch();
            ResultSet keys = statement.getGeneratedKeys();
            assertFalse(keys.next(), "the batch handed out its own (empty) keys, readable under the running recording");
            assertRefused(first, "the cursor of the execution before the recording stays refused");
            HeldStatements.recordedReads();
            connection.rollback();
        }
    }

    @Test
    void aRejectionAfterTheDriverClosedTheOldResultLeavesNothingToContinue() throws Exception {
        // a server error (not a rejection before the statement is touched): the driver closes the earlier result first
        try (Connection connection = observed.getConnection(); Statement statement = connection.createStatement()) {
            connection.setAutoCommit(false);
            statement.setFetchSize(1);
            ResultSet first = statement.executeQuery(CURSOR);
            assertTrue(first.next());
            HeldStatements.record();
            assertThrows(SQLException.class, () -> statement.executeQuery("select 1 / 0"));
            ResultSet again = statement.getResultSet();
            assertTrue(again == null || again.isClosed(), "nothing is left of the earlier cursor to continue");
            assertFalse(HeldStatements.recordedReads().isEmpty(), "the refused text is recorded like one that ran");
            connection.rollback();
        }
    }
}
