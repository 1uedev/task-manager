package taskmanager.assist;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.sql.CallableStatement;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.util.List;
import javax.sql.DataSource;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import taskmanager.TestDatabase;

/**
 * TASK-158, F2.3 (Codex report on TASK-157): the recording sees every way a statement can run, not only the execution of a
 * prepared statement. A plain {@link Statement}, a batch of either kind and a callable statement are recorded in the order they
 * ran; the ways around the recording (unwrapping the real connection or statement) fail while recording, so a statement can never
 * run unseen.
 */
class HeldStatementsRecordingTest {
    private static DataSource real;
    private static DataSource observed;

    @BeforeAll
    static void createTable() throws Exception {
        real = new DriverManagerDataSource(TestDatabase.createEmptyDatabase(), TestDatabase.username(), TestDatabase.password());
        try (Connection connection = real.getConnection(); Statement statement = connection.createStatement()) {
            statement.execute("create table rec_probe (id int, x int)");
        }
        observed = (DataSource) new HeldStatements().postProcessAfterInitialization(real, "dataSource");
    }

    @AfterAll
    static void stop() {
        HeldStatements.recordedReads();
    }

    private static List<String> ran(Work work) throws Exception {
        HeldStatements.record();
        try (Connection connection = observed.getConnection()) {
            work.run(connection);
        }
        return HeldStatements.recordedReads().stream().map(HeldStatements.Read::sql).toList();
    }

    private interface Work {
        void run(Connection connection) throws Exception;
    }

    @Test
    void aPlainStatementIsRecordedForEveryWayToRunIt() throws Exception {
        List<String> sql = ran(connection -> {
            try (Statement statement = connection.createStatement()) {
                statement.executeQuery("select * from rec_probe").close();
                statement.execute("insert into rec_probe values (1, 1)");
                statement.executeUpdate("update rec_probe set x = 2");
                statement.execute("delete from rec_probe where id = 2", Statement.NO_GENERATED_KEYS);
                statement.executeLargeUpdate("update rec_probe set x = 3");
            }
        });
        assertEquals(List.of("select * from rec_probe", "insert into rec_probe values (1, 1)", "update rec_probe set x = 2",
            "delete from rec_probe where id = 2", "update rec_probe set x = 3"), sql);
    }

    @Test
    void aBatchIsRecordedWithEveryStatementItRuns() throws Exception {
        List<String> sql = ran(connection -> {
            try (Statement statement = connection.createStatement()) {
                statement.addBatch("insert into rec_probe values (10, 1)");
                statement.addBatch("insert into rec_probe values (11, 1)");
                statement.executeBatch();
                statement.addBatch("delete from rec_probe where id = 10");
                statement.clearBatch();
                statement.addBatch("delete from rec_probe where id = 11");
                statement.executeLargeBatch();
            }
            try (PreparedStatement prepared = connection.prepareStatement("insert into rec_probe values (?, ?)")) {
                prepared.setInt(1, 20);
                prepared.setInt(2, 1);
                prepared.addBatch();
                prepared.setInt(1, 21);
                prepared.addBatch();
                prepared.executeBatch();
                prepared.setInt(1, 22);
                prepared.executeLargeUpdate();
            }
        });
        assertEquals(List.of("insert into rec_probe values (10, 1)", "insert into rec_probe values (11, 1)", "delete from rec_probe where id = 11",
            "insert into rec_probe values (?, ?)", "insert into rec_probe values (?, ?)", "insert into rec_probe values (?, ?)"), sql);
    }

    @Test
    void aCallableStatementIsRecorded() throws Exception {
        List<String> sql = ran(connection -> {
            try (CallableStatement call = connection.prepareCall("select count(*) from rec_probe")) {
                call.execute();
            }
        });
        assertEquals(List.of("select count(*) from rec_probe"), sql);
    }

    @Test
    void theWaysAroundTheRecordingFailWhileRecording() throws Exception {
        HeldStatements.record();
        try (Connection connection = observed.getConnection(); Statement statement = connection.createStatement();
             PreparedStatement prepared = connection.prepareStatement("select 1")) {
            assertThrows(IllegalStateException.class, () -> connection.unwrap(Connection.class));
            assertThrows(IllegalStateException.class, () -> statement.unwrap(Statement.class));
            assertThrows(IllegalStateException.class, () -> prepared.unwrap(PreparedStatement.class));
            // The connection a statement reports is the observed one, so a statement run through it is recorded too.
            statement.getConnection().createStatement().execute("select 2");
            prepared.getConnection().prepareStatement("select 3").execute();
        } finally {
            List<String> sql = HeldStatements.recordedReads().stream().map(HeldStatements.Read::sql).toList();
            assertTrue(sql.containsAll(List.of("select 2", "select 3")), sql.toString());
        }
    }

    /**
     * TASK-158, F2.3 (separate review C3): the objects a result set, a statement and the metadata hand out lead to the observed
     * objects, never to the real connection or statement: a statement run through any of them is recorded.
     */
    @Test
    void everyWayFromAResultSetOrTheMetadataBackToAStatementIsObserved() throws Exception {
        List<String> sql = ran(connection -> {
            try (Statement statement = connection.createStatement()) {
                try (java.sql.ResultSet rows = statement.executeQuery("select 'rows'")) {
                    org.junit.jupiter.api.Assertions.assertSame(statement, rows.getStatement(), "the statement of a result set is the observed one");
                    rows.getStatement().getConnection().createStatement().execute("select 'via result set'");
                }
                statement.execute("select 'result'");
                statement.getResultSet().getStatement().getConnection().createStatement().execute("select 'via getResultSet'");
                statement.executeUpdate("insert into rec_probe values (5, 5)", Statement.RETURN_GENERATED_KEYS);
                statement.getGeneratedKeys().getStatement().getConnection().prepareStatement("select 'via generated keys'").execute();
            }
            try (PreparedStatement prepared = connection.prepareStatement("select 'prepared'")) {
                try (java.sql.ResultSet rows = prepared.executeQuery()) {
                    org.junit.jupiter.api.Assertions.assertSame(prepared, rows.getStatement());
                    rows.getStatement().getConnection().createStatement().execute("select 'via prepared result set'");
                }
            }
            connection.getMetaData().getConnection().createStatement().execute("select 'via metadata'");
            connection.getMetaData().getConnection().getMetaData().getConnection().prepareStatement("select 'via metadata twice'").execute();
        });
        for (String expected : List.of("select 'rows'", "select 'via result set'", "select 'result'", "select 'via getResultSet'",
                "insert into rec_probe values (5, 5)", "select 'via generated keys'", "select 'prepared'", "select 'via prepared result set'",
                "select 'via metadata'", "select 'via metadata twice'")) {
            assertTrue(sql.contains(expected), expected + " is not recorded in " + sql);
        }
    }

    /** The objects that cannot be observed fail while recording instead of letting a statement run unseen. */
    @Test
    void whatCannotBeObservedFailsWhileRecording() throws Exception {
        HeldStatements.record();
        try (Connection connection = observed.getConnection(); Statement statement = connection.createStatement()) {
            try (java.sql.ResultSet rows = statement.executeQuery("select 1")) {
                assertThrows(IllegalStateException.class, () -> rows.unwrap(java.sql.ResultSet.class));
            }
            assertThrows(IllegalStateException.class, () -> connection.getMetaData().unwrap(java.sql.DatabaseMetaData.class));
            // TASK-159, F2: a metadata call that makes the driver run a query of its own is refused at the call itself, before the
            // driver runs it (the whole class of such methods is swept by JdbcSurfaceTest).
            assertThrows(IllegalStateException.class, () -> connection.getMetaData().getTables(null, null, "rec_probe", null));
            // The result sets of the metadata that need no query come from a statement of the driver nobody observes.
            try (java.sql.ResultSet types = connection.getMetaData().getTableTypes()) {
                assertThrows(IllegalStateException.class, types::getStatement);
            }
        } finally {
            HeldStatements.recordedReads();
        }
    }

    /** A statement the server refuses is in the report like one that ran: a refused write is what a report of reads must show. */
    @Test
    void aStatementTheServerRefusesIsRecordedToo() throws Exception {
        List<String> sql = ran(connection -> {
            try (Statement statement = connection.createStatement()) {
                assertThrows(java.sql.SQLException.class, () -> statement.executeQuery("select 1/0"));
            }
            try (Connection other = observed.getConnection(); Statement statement = other.createStatement()) {
                assertThrows(java.sql.SQLException.class, () -> statement.execute("insert into no_such_table values (1)"));
                assertThrows(java.sql.SQLException.class, () -> statement.executeUpdate("update no_such_table set x = 1"));
                statement.addBatch("delete from no_such_table");
                assertThrows(java.sql.SQLException.class, statement::executeBatch);
            }
            try (Connection other = observed.getConnection(); PreparedStatement prepared = other.prepareStatement("select 2/0")) {
                assertThrows(java.sql.SQLException.class, prepared::executeQuery);
            }
            try (Connection other = observed.getConnection(); PreparedStatement prepared = other.prepareStatement("insert into rec_probe values (?, ?)")) {
                prepared.setInt(1, 1);
                prepared.setString(2, "no number");
                assertThrows(java.sql.SQLException.class, prepared::execute);
            }
        });
        assertEquals(List.of("select 1/0", "insert into no_such_table values (1)", "update no_such_table set x = 1", "delete from no_such_table",
            "select 2/0", "insert into rec_probe values (?, ?)"), sql);
    }

    /** A connection from the connection builder of the data source is observed like one from the data source. */
    @Test
    void aConnectionFromAConnectionBuilderIsObserved() throws Exception {
        DataSource builderSource = new DataSource() {
            @Override
            public Connection getConnection() throws java.sql.SQLException {
                return real.getConnection();
            }

            @Override
            public Connection getConnection(String user, String password) throws java.sql.SQLException {
                return real.getConnection(user, password);
            }

            @Override
            public java.sql.ConnectionBuilder createConnectionBuilder() {
                return new java.sql.ConnectionBuilder() {
                    @Override
                    public java.sql.ConnectionBuilder user(String username) {
                        return this;
                    }

                    @Override
                    public java.sql.ConnectionBuilder password(String password) {
                        return this;
                    }

                    @Override
                    public java.sql.ConnectionBuilder shardingKey(java.sql.ShardingKey key) {
                        return this;
                    }

                    @Override
                    public java.sql.ConnectionBuilder superShardingKey(java.sql.ShardingKey key) {
                        return this;
                    }

                    @Override
                    public Connection build() throws java.sql.SQLException {
                        return real.getConnection();
                    }
                };
            }

            @Override
            public java.io.PrintWriter getLogWriter() {
                return null;
            }

            @Override
            public void setLogWriter(java.io.PrintWriter out) {
            }

            @Override
            public void setLoginTimeout(int seconds) {
            }

            @Override
            public int getLoginTimeout() {
                return 0;
            }

            @Override
            public java.util.logging.Logger getParentLogger() {
                return null;
            }

            @Override
            public <T> T unwrap(Class<T> type) {
                return null;
            }

            @Override
            public boolean isWrapperFor(Class<?> type) {
                return false;
            }
        };
        DataSource observedBuilder = (DataSource) new HeldStatements().postProcessAfterInitialization(builderSource, "dataSource");
        HeldStatements.record();
        try (Connection connection = observedBuilder.createConnectionBuilder().user("x").password("y").build();
             Statement statement = connection.createStatement()) {
            statement.execute("select 'via builder'");
        }
        List<String> sql = HeldStatements.recordedReads().stream().map(HeldStatements.Read::sql).toList();
        assertEquals(List.of("select 'via builder'"), sql);
    }

    @Test
    void nothingIsRecordedWhenNotRecording() throws Exception {
        HeldStatements.record();
        HeldStatements.recordedReads();
        try (Connection connection = observed.getConnection(); Statement statement = connection.createStatement()) {
            statement.execute("select 1");
            assertEquals(connection.getClass() != null, true);
        }
        assertEquals(List.of(), HeldStatements.recordedReads());
    }

    private static final String CURSOR = "select g from generate_series(1, 4) g";

    /**
     * TASK-160, F1: a result set that holds a cursor (a fetch size inside a transaction) fetches its next block with an execution of
     * its portal. When the statement that opened it was recorded under the recording that runs, that execution is of a recorded text
     * and needs no entry of its own. When the cursor was opened before the recording, nobody recorded its text, so every call that
     * moves the position (and so may fetch) is refused before the driver is called, like the other ways around the recording.
     */
    @Test
    void aCursorOpenedBeforeTheRecordingIsRefusedAtEveryCallThatMovesItsPosition() throws Exception {
        try (Connection connection = observed.getConnection(); Statement statement = connection.createStatement()) {
            connection.setAutoCommit(false);
            statement.setFetchSize(1);
            java.sql.ResultSet rows = statement.executeQuery(CURSOR);
            assertTrue(rows.next());
            HeldStatements.record();
            for (String name : JdbcSurface.POSITIONING) {
                java.lang.reflect.Method method = java.util.Arrays.stream(java.sql.ResultSet.class.getMethods()).filter(each -> each.getName().equals(name))
                    .findFirst().orElseThrow(() -> new AssertionError(name + " is no method of ResultSet"));
                Object[] arguments = new Object[method.getParameterCount()];
                for (int i = 0; i < arguments.length; i++) {
                    arguments[i] = 1;
                }
                java.lang.reflect.InvocationTargetException refused = assertThrows(java.lang.reflect.InvocationTargetException.class, () -> method.invoke(rows, arguments), name);
                assertTrue(refused.getCause() instanceof IllegalStateException && refused.getCause().getMessage().contains("refused while the statements are recorded")
                    && refused.getCause().getMessage().contains("opened before"), name + ": " + refused.getCause());
            }
            // what reads the current row fetches nothing and stays allowed
            assertEquals(1, rows.getInt(1));
            assertTrue(HeldStatements.recordedReads().isEmpty(), "the refused calls recorded nothing");
            // without a recording the same calls work as before
            assertTrue(rows.next());
            assertEquals(2, rows.getInt(1));
            connection.rollback();
        }
    }

    /**
     * TASK-160, F1 (own review S9): whether a result set holds a cursor is decided when the driver makes it. A later
     * {@code setFetchSize(0)} does not end the cursor (the driver continues it with an Execute for all remaining rows), so the
     * refusal must not read the fetch size at the moment of the call; a fetch size set later on a result that holds no cursor
     * makes none.
     */
    @Test
    void whetherAResultSetHoldsACursorIsDecidedWhenItIsMadeAndNotByALaterFetchSize() throws Exception {
        try (Connection connection = observed.getConnection(); Statement withCursor = connection.createStatement(); Statement without = connection.createStatement()) {
            connection.setAutoCommit(false);
            withCursor.setFetchSize(1);
            java.sql.ResultSet cursor = withCursor.executeQuery(CURSOR);
            assertTrue(cursor.next());
            java.sql.ResultSet whole = without.executeQuery(CURSOR);
            assertTrue(whole.next());
            HeldStatements.record();
            cursor.setFetchSize(0);
            IllegalStateException refused = assertThrows(IllegalStateException.class, cursor::next, "the cursor goes on whatever fetch size is set now");
            assertTrue(refused.getMessage().contains("opened before"), refused.getMessage());
            // a result without a cursor has all its rows: setting a fetch size makes no cursor
            whole.setFetchSize(1);
            assertTrue(whole.next());
            assertEquals(2, whole.getInt(1));
            HeldStatements.recordedReads();
            connection.rollback();
        }
    }

    @Test
    void aCursorOpenedUnderTheRunningRecordingMayBeReadOnAndItsStatementIsRecordedOnce() throws Exception {
        HeldStatements.record();
        int rowCount = 0;
        try (Connection connection = observed.getConnection(); Statement statement = connection.createStatement()) {
            connection.setAutoCommit(false);
            statement.setFetchSize(1);
            try (java.sql.ResultSet rows = statement.executeQuery(CURSOR)) {
                while (rows.next()) {
                    rowCount++;
                }
            }
            connection.rollback();
        }
        List<String> sql = HeldStatements.recordedReads().stream().map(HeldStatements.Read::sql).toList();
        assertEquals(4, rowCount);
        assertEquals(List.of(CURSOR), sql, "one execution of the text, however many blocks the cursor fetched");
    }

    @Test
    void aCursorOpenedUnderAnEarlierRecordingIsRefusedUnderALaterOneAndAResultWithoutACursorIsNot() throws Exception {
        try (Connection connection = observed.getConnection(); Statement cursor = connection.createStatement(); Statement plain = connection.createStatement()) {
            connection.setAutoCommit(false);
            cursor.setFetchSize(1);
            HeldStatements.record();
            java.sql.ResultSet withCursor = cursor.executeQuery(CURSOR);
            assertTrue(withCursor.next());
            java.sql.ResultSet withoutCursor = plain.executeQuery(CURSOR);
            assertTrue(withoutCursor.next());
            HeldStatements.recordedReads();
            // a new recording: the cursor belongs to the earlier one
            HeldStatements.record();
            IllegalStateException refused = assertThrows(IllegalStateException.class, withCursor::next);
            assertTrue(refused.getMessage().contains("opened before"), refused.getMessage());
            // a result that was read completely has no cursor to continue: its position moves without the wire
            assertTrue(withoutCursor.next());
            assertEquals(2, withoutCursor.getInt(1));
            HeldStatements.recordedReads();
            connection.rollback();
        }
    }

    // ------------------------------------------------------------------------------------------------------------------------
    // TASK-160, separate review C1: the opening of a cursor belongs to the execution of its statement and not to the proxy that
    // happens to be handed out for it. The driver hands out the same result set again from getResultSet, so a second proxy for the
    // same cursor must be refused like the first one.

    /** The ways to reach the result set of an execution again, as the application can, all for the same cursor. */
    private interface Again {
        java.sql.ResultSet reach(Statement statement, java.sql.ResultSet rows) throws Exception;
    }

    private static void assertRefusedFurther(java.sql.ResultSet rows, String way) {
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

    @Test
    void theCursorOfAnExecutionBeforeTheRecordingIsRefusedOnEveryResultSetItsStatementHandsOutAgain() throws Exception {
        java.util.Map<String, Again> ways = new java.util.LinkedHashMap<>();
        ways.put("the same result set", (statement, rows) -> rows);
        ways.put("statement.getResultSet", (statement, rows) -> statement.getResultSet());
        ways.put("rows.getStatement().getResultSet", (statement, rows) -> rows.getStatement().getResultSet());
        ways.put("getResultSet after a later setFetchSize(0) of the result set", (statement, rows) -> {
            rows.setFetchSize(0);
            return statement.getResultSet();
        });
        ways.put("getResultSet after a later setFetchSize(0) of the statement", (statement, rows) -> {
            statement.setFetchSize(0);
            return statement.getResultSet();
        });
        for (java.util.Map.Entry<String, Again> way : ways.entrySet()) {
            try (Connection connection = observed.getConnection(); Statement statement = connection.createStatement()) {
                connection.setAutoCommit(false);
                statement.setFetchSize(1);
                java.sql.ResultSet rows = statement.executeQuery(CURSOR);
                assertTrue(rows.next());
                HeldStatements.record();
                assertRefusedFurther(way.getValue().reach(statement, rows), way.getKey());
                assertTrue(HeldStatements.recordedReads().isEmpty(), way.getKey() + ": the refused calls recorded nothing");
                connection.rollback();
            }
        }
    }

    @Test
    void theCursorOfAnExecuteBeforeTheRecordingIsRefusedWhenItsResultSetIsFirstFetchedUnderTheRecording() throws Exception {
        try (Connection connection = observed.getConnection(); Statement statement = connection.createStatement()) {
            connection.setAutoCommit(false);
            statement.setFetchSize(1);
            assertTrue(statement.execute(CURSOR));
            HeldStatements.record();
            // the first proxy of this result set is made now, under the recording, but the cursor was opened before it
            assertRefusedFurther(statement.getResultSet(), "execute, then getResultSet");
            HeldStatements.recordedReads();
            connection.rollback();
        }
    }

    @Test
    void theCursorOfEveryKindOfStatementOpenedBeforeTheRecordingIsRefusedThroughItsGetResultSet() throws Exception {
        try (Connection connection = observed.getConnection()) {
            connection.setAutoCommit(false);
            try (PreparedStatement prepared = connection.prepareStatement(CURSOR)) {
                prepared.setFetchSize(1);
                prepared.executeQuery().next();
                HeldStatements.record();
                assertRefusedFurther(prepared.getResultSet(), "PreparedStatement.getResultSet");
                HeldStatements.recordedReads();
            }
            try (CallableStatement call = connection.prepareCall(CURSOR)) {
                call.setFetchSize(1);
                call.executeQuery().next();
                HeldStatements.record();
                assertRefusedFurther(call.getResultSet(), "CallableStatement.getResultSet");
                HeldStatements.recordedReads();
            }
            try (Statement statement = connection.createStatement()) {
                statement.execute("create temp table gen_probe (id serial, v int)");
                statement.setFetchSize(1);
                statement.executeUpdate("insert into gen_probe (v) values (1), (2), (3)", Statement.RETURN_GENERATED_KEYS);
                HeldStatements.record();
                // the keys of an execution that ran before the recording are no new execution
                assertRefusedFurther(statement.getGeneratedKeys(), "Statement.getGeneratedKeys");
                HeldStatements.recordedReads();
            }
            connection.rollback();
        }
    }

    @Test
    void aStatementThatRunsAgainUnderTheRecordingHoldsAnOpeningOfItsOwnAndItsCursorIsReadable() throws Exception {
        try (Connection connection = observed.getConnection(); Statement statement = connection.createStatement()) {
            connection.setAutoCommit(false);
            statement.setFetchSize(1);
            statement.executeQuery(CURSOR).next();
            HeldStatements.record();
            // the execution under the recording is recorded once and its cursor, however it is reached, is readable
            statement.execute(CURSOR);
            java.sql.ResultSet rows = statement.getResultSet();
            int count = 0;
            while (rows.next()) {
                count++;
            }
            assertEquals(4, count);
            assertEquals(List.of(CURSOR), HeldStatements.recordedReads().stream().map(HeldStatements.Read::sql).toList());
            connection.rollback();
        }
    }

    @Test
    void aCursorOpenedUnderTheRunningRecordingStaysReadableThroughItsStatementToo() throws Exception {
        HeldStatements.record();
        try (Connection connection = observed.getConnection(); Statement statement = connection.createStatement()) {
            connection.setAutoCommit(false);
            statement.setFetchSize(1);
            statement.executeQuery(CURSOR).next();
            java.sql.ResultSet again = statement.getResultSet();
            int count = 1;
            while (again.next()) {
                count++;
            }
            assertEquals(4, count);
            assertEquals(List.of(CURSOR), HeldStatements.recordedReads().stream().map(HeldStatements.Read::sql).toList());
            connection.rollback();
        }
    }
}
