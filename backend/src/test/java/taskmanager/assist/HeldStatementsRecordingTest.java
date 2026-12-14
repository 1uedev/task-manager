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
}
