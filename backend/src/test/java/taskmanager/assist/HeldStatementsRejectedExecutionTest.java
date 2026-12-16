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
 * <p>The class is every overload of every execution method that takes a text of a prepared and a callable statement, in every
 * situation of the cursor (opened before any recording, under an earlier recording, under the running one), with the outcome the
 * bound driver gives it stated in {@link #OUTCOMES}: rejected before it touches the statement, run on the wire and then rejected,
 * or taken as an execution of its own. A rejected one leaves the earlier cursor refused (or readable when it was opened under the
 * running recording); one that ran or was taken hands out the result of that execution, and reading it sends only statements the
 * recording holds. What else the driver runs and rejects, the plain statement, every way a result is handed out again and the
 * evidence on the wire are in {@link HeldStatementsRejectionOnTheWireTest}.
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

    /**
     * The measured outcome of every overload, per kind of statement (TASK-162, F2): {@code rejected} (the driver refused before it
     * touched the statement), {@code ran} (it executed the text on the wire and then threw), {@code taken} (it took the call as an
     * execution of its own). Every overload has a stated outcome and the test compares the whole table, so a driver that changes
     * one is loud and no overload is skipped for being accepted.
     */
    private static final Map<String, String> OUTCOMES = new LinkedHashMap<>();

    static {
        for (String kind : List.of("PreparedStatement", "CallableStatement")) {
            for (String name : List.of("execute(String)", "executeQuery(String)", "executeUpdate(String)", "execute(String, int)", "executeUpdate(String, int)",
                "execute(String, int[])", "executeUpdate(String, int[])", "executeLargeUpdate(String, int[])")) {
                OUTCOMES.put(kind + "." + name, "rejected");
            }
            // the driver runs the text and then rejects it: a text that returns rows given to a large update
            for (String name : List.of("executeLargeUpdate(String)", "executeLargeUpdate(String, int)")) {
                OUTCOMES.put(kind + "." + name, "ran");
            }
            // a list of column names is no rejection for the driver: it runs the execution path
            for (String name : List.of("execute(String, String[])", "executeUpdate(String, String[])", "executeLargeUpdate(String, String[])")) {
                OUTCOMES.put(kind + "." + name, "taken");
            }
        }
    }

    @Test
    void everyOverloadOfEveryExecutionMethodLeavesTheOpeningOfTheCursorAsTheDriverLeftTheResult() throws Exception {
        Map<String, String> measured = new LinkedHashMap<>();
        List<String> problems = new ArrayList<>();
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
                        // what ran is read from the wire: an Execute or a simple query of the text (a Parse or a Bind alone runs nothing)
                        boolean ran = tap.between(wireFrom, tap.mark()).stream()
                            .anyMatch(message -> (message.type() == 'E' || message.type() == 'Q') && message.text().strip().equals(CURSOR));
                        String outcome = accepted ? "taken" : ran ? "ran" : "rejected";
                        String key = kind.getSimpleName() + "." + call.name();
                        String earlier = measured.put(key, outcome);
                        if (earlier != null && !earlier.equals(outcome)) {
                            problems.add(way + ": the outcome " + outcome + " differs from " + earlier + " in another situation");
                        }
                        ResultSet again = statement.getResultSet();
                        if (accepted || ran) {
                            // a new execution (or one the driver ran before it threw): the result it holds is of this recording, readable and
                            // recorded, and every Execute of reading it is of a recorded statement
                            if (again != null && !again.isClosed()) {
                                int from = tap.mark();
                                while (again.next()) {
                                    // read to the end
                                }
                                List<String> foreign = HeldStatementsRejectionOnTheWireTest.unheld(tap.between(from, tap.mark()), HeldStatements.recordedSoFar());
                                if (!foreign.isEmpty()) {
                                    problems.add(way + ": reading the result of the new execution sent " + foreign);
                                }
                            }
                            if (accepted && situation.equals("under the running recording") && !first.isClosed()) {
                                problems.add(way + ": the earlier result of an accepted execution is still open");
                            }
                        } else {
                            assertNotNull(again, way);
                            if (situation.equals("under the running recording")) {
                                assertReadable(again, 1, way + ": getResultSet");
                            } else {
                                assertRefused(again, way + ": getResultSet");
                            }
                        }
                        HeldStatements.recordedReads();
                        connection.rollback();
                    }
                }
            }
        }
        assertEquals(List.of(), problems);
        assertEquals(OUTCOMES, measured, "the outcome of every overload, as measured against the bound driver");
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

    /**
     * Named limit (TASK-163, F2): the table {@link #OUTCOMES} is the one of the 26 text signatures of {@code PreparedStatement} and
     * {@code CallableStatement} (13 each: {@code execute} 4, {@code executeQuery} 1, {@code executeUpdate} 4, {@code executeLargeUpdate}
     * 4; 8 rejected before the statement is touched, 2 run and then rejected, 3 taken, per interface). It says nothing about the plain
     * {@code Statement}, whose calls with a text take a list or a key flag as well, and the cases below pin what was measured for them
     * on the bound driver (PostgreSQL 16.15, pgjdbc 42.7.13), so nobody reads the table as a promise about those calls. Empty lists and
     * the key flags that are valid are no rejection for the driver (an empty list gives the outcome of the call without a list), and
     * {@code null} differs: an {@code int[]} that is {@code null} is rejected by {@code execute} (0A000) but not by the update methods,
     * whose 0100E comes from the text returning rows, and a {@code String[]} that is {@code null} is taken by all three. A failed batch
     * without keys is not part of the promise: its wire sequence is not measured here.
     */
    @Test
    void theOutcomeTableIsLimitedToTheTextSignaturesOfPreparedAndCallableAndTheCallsItLeavesOutAreMeasured() throws Exception {
        assertEquals(26, OUTCOMES.size());
        assertEquals(13, OUTCOMES.keySet().stream().filter(key -> key.startsWith("PreparedStatement.")).count());
        assertEquals(13, OUTCOMES.keySet().stream().filter(key -> key.startsWith("CallableStatement.")).count());
        assertEquals(8, OUTCOMES.values().stream().filter("rejected"::equals).count() / 2);
        assertEquals(2, OUTCOMES.values().stream().filter("ran"::equals).count() / 2);
        assertEquals(3, OUTCOMES.values().stream().filter("taken"::equals).count() / 2);
        assertTrue(OUTCOMES.keySet().stream().noneMatch(key -> key.startsWith("Statement.")), "no plain Statement overload is in the table");
        Map<String, Run> calls = new LinkedHashMap<>();
        calls.put("execute(String, int[] empty)", statement -> statement.execute(CURSOR, new int[0]));
        calls.put("executeUpdate(String, int[] empty)", statement -> statement.executeUpdate(CURSOR, new int[0]));
        calls.put("executeLargeUpdate(String, int[] empty)", statement -> statement.executeLargeUpdate(CURSOR, new int[0]));
        calls.put("execute(String, String[] empty)", statement -> statement.execute(CURSOR, new String[0]));
        calls.put("executeUpdate(String, String[] empty)", statement -> statement.executeUpdate(CURSOR, new String[0]));
        calls.put("executeLargeUpdate(String, String[] empty)", statement -> statement.executeLargeUpdate(CURSOR, new String[0]));
        calls.put("execute(String, int[] null)", statement -> statement.execute(CURSOR, (int[]) null));
        calls.put("executeUpdate(String, int[] null)", statement -> statement.executeUpdate(CURSOR, (int[]) null));
        calls.put("executeLargeUpdate(String, int[] null)", statement -> statement.executeLargeUpdate(CURSOR, (int[]) null));
        calls.put("execute(String, String[] null)", statement -> statement.execute(CURSOR, (String[]) null));
        calls.put("executeUpdate(String, String[] null)", statement -> statement.executeUpdate(CURSOR, (String[]) null));
        calls.put("executeLargeUpdate(String, String[] null)", statement -> statement.executeLargeUpdate(CURSOR, (String[]) null));
        calls.put("execute(String, int NO_GENERATED_KEYS)", statement -> statement.execute(CURSOR, Statement.NO_GENERATED_KEYS));
        calls.put("executeUpdate(String, int NO_GENERATED_KEYS)", statement -> statement.executeUpdate(CURSOR, Statement.NO_GENERATED_KEYS));
        calls.put("executeLargeUpdate(String, int NO_GENERATED_KEYS)", statement -> statement.executeLargeUpdate(CURSOR, Statement.NO_GENERATED_KEYS));
        calls.put("execute(String, int RETURN_GENERATED_KEYS)", statement -> statement.execute(CURSOR, Statement.RETURN_GENERATED_KEYS));
        calls.put("executeUpdate(String, int RETURN_GENERATED_KEYS)", statement -> statement.executeUpdate(CURSOR, Statement.RETURN_GENERATED_KEYS));
        calls.put("executeLargeUpdate(String, int RETURN_GENERATED_KEYS)", statement -> statement.executeLargeUpdate(CURSOR, Statement.RETURN_GENERATED_KEYS));
        Map<String, String> measured = new LinkedHashMap<>();
        for (Map.Entry<String, Run> call : calls.entrySet()) {
            try (Connection connection = observed.getConnection(); Statement statement = connection.createStatement()) {
                connection.setAutoCommit(false);
                statement.setFetchSize(1);
                String outcome;
                try {
                    call.getValue().run(statement);
                    outcome = "taken";
                } catch (SQLException failed) {
                    outcome = "SQLSTATE " + failed.getSQLState();
                }
                measured.put(call.getKey(), outcome);
                HeldStatements.recordedReads();
                connection.rollback();
            }
        }
        assertEquals(PLAIN, measured, "the calls of a plain Statement the outcome table does not cover, as measured against the bound driver");
    }

    @FunctionalInterface
    private interface Run {
        void run(Statement statement) throws SQLException;
    }

    private static final Map<String, String> PLAIN = new LinkedHashMap<>();

    /** The measured outcome of the calls the outcome table leaves out ({@code taken}: no exception; the text returns rows, so an update method ends with 0100E). */
    static {
        PLAIN.put("execute(String, int[] empty)", "taken");
        PLAIN.put("executeUpdate(String, int[] empty)", "SQLSTATE 0100E");
        PLAIN.put("executeLargeUpdate(String, int[] empty)", "SQLSTATE 0100E");
        PLAIN.put("execute(String, String[] empty)", "taken");
        PLAIN.put("executeUpdate(String, String[] empty)", "SQLSTATE 0100E");
        PLAIN.put("executeLargeUpdate(String, String[] empty)", "SQLSTATE 0100E");
        PLAIN.put("execute(String, int[] null)", "SQLSTATE 0A000");
        PLAIN.put("executeUpdate(String, int[] null)", "SQLSTATE 0100E");
        PLAIN.put("executeLargeUpdate(String, int[] null)", "SQLSTATE 0100E");
        PLAIN.put("execute(String, String[] null)", "taken");
        PLAIN.put("executeUpdate(String, String[] null)", "taken");
        PLAIN.put("executeLargeUpdate(String, String[] null)", "taken");
        PLAIN.put("execute(String, int NO_GENERATED_KEYS)", "taken");
        PLAIN.put("executeUpdate(String, int NO_GENERATED_KEYS)", "SQLSTATE 0100E");
        PLAIN.put("executeLargeUpdate(String, int NO_GENERATED_KEYS)", "SQLSTATE 0100E");
        PLAIN.put("execute(String, int RETURN_GENERATED_KEYS)", "taken");
        PLAIN.put("executeUpdate(String, int RETURN_GENERATED_KEYS)", "taken");
        PLAIN.put("executeLargeUpdate(String, int RETURN_GENERATED_KEYS)", "taken");
    }
}
