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
