package taskmanager.assist;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.sql.CallableStatement;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import javax.sql.DataSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import taskmanager.TestDatabase;

/**
 * TASK-161, F1 on the wire (separate Claude review, C1 and C2): what the recorder refuses is proved by what PostgreSQL receives.
 * The driver treats a call it cannot take in three ways: it rejects it before it touches the statement (the earlier result stays,
 * 42809 and 0A000), it runs it and then throws (two results for {@code executeQuery}, 0100E: the new result stands with an open
 * cursor), or it runs it and the server fails. After each of them every way the driver hands a result out again (the statement's
 * {@code getResultSet}, {@code getGeneratedKeys}, {@code getMoreResults}, the result set's {@code getStatement}) must lead to a
 * result set that is refused when it is moved under a later recording, or that never sends an {@code Execute} for a portal that no
 * recording holds. Both are read from the tap, not from the exception of the recorder alone.
 */
class HeldStatementsRejectionOnTheWireTest {
    private static final String CURSOR = "select g from generate_series(1, 4) g";
    private static WireTap tap;
    private static DataSource observed;

    @BeforeAll
    static void connect() throws Exception {
        tap = WireTap.to(TestDatabase.createEmptyDatabase());
        observed = (DataSource) new HeldStatements().postProcessAfterInitialization(
            new DriverManagerDataSource(tap.url(), TestDatabase.username(), TestDatabase.password()), "dataSource");
    }

    @AfterEach
    void clear() {
        HeldStatements.recordedReads();
    }

    /** Moves the result set and says whether it was refused; fails when the move put an {@code Execute} on the wire that no recording holds. */
    private static boolean moveIsSafe(ResultSet rows, String way) {
        int from = tap.mark();
        try {
            rows.next();
        } catch (IllegalStateException refused) {
            assertTrue(refused.getMessage().contains("refused while the statements are recorded"), way + ": " + refused.getMessage());
            return true;
        } catch (SQLException closedOrExhausted) {
            // the driver closed it: nothing left to continue
        }
        List<WireTap.Message> executes = tap.between(from, tap.mark()).stream().filter(message -> message.type() == 'E').toList();
        assertTrue(executes.isEmpty() || !HeldStatements.recordedReads().isEmpty(), way + ": an Execute no recording holds: " + executes);
        return false;
    }

    /** Every way the statement hands a result out again after the call, moved under a recording that is later than the cursor's. */
    private static int everyWayIsSafe(Statement statement, ResultSet first, String label) throws Exception {
        List<ResultSet> ways = new ArrayList<>();
        List<String> names = new ArrayList<>();
        ways.add(statement.getResultSet());
        names.add("getResultSet");
        try {
            ResultSet keys = statement.getGeneratedKeys();
            ways.add(keys);
            names.add("getGeneratedKeys");
        } catch (SQLException none) {
            // a closed statement has none
        }
        if (first != null) {
            ways.add(first);
            names.add("the first result set");
            try {
                ways.add(first.getStatement().getResultSet());
                names.add("getStatement().getResultSet");
            } catch (SQLException none) {
                // closed
            }
        }
        int refused = 0;
        for (int i = 0; i < ways.size(); i++) {
            ResultSet rows = ways.get(i);
            if (rows != null && moveIsSafe(rows, label + ", " + names.get(i))) {
                refused++;
            }
        }
        try {
            statement.getMoreResults();
            ResultSet more = statement.getResultSet();
            if (more != null) {
                moveIsSafe(more, label + ", getMoreResults");
            }
        } catch (SQLException none) {
            // closed
        } catch (IllegalStateException refusedCall) {
            assertTrue(refusedCall.getMessage().contains("refused while the statements are recorded"), label + ": " + refusedCall.getMessage());
        }
        return refused;
    }

    private static void laterRecording() {
        HeldStatements.recordedReads();
        HeldStatements.record();
    }

    @Test
    void aTextOfTwoStatementsThatTheDriverRunsAndThenRejectsHandsOutTheCursorOfThatExecution() throws Exception {
        // C1: the earlier execution had no cursor, the rejected one has: the result it left must not carry the earlier opening
        try (Connection connection = observed.getConnection(); Statement statement = connection.createStatement()) {
            connection.setAutoCommit(false);
            statement.executeQuery("select 1").next();
            statement.setFetchSize(1);
            HeldStatements.record();
            SQLException rejected = assertThrows(SQLException.class, () -> statement.executeQuery(CURSOR + "; select 1"));
            assertEquals("0100E", rejected.getSQLState());
            ResultSet rows = statement.getResultSet();
            assertNotNull(rows, "the driver left the result of the execution it ran");
            assertFalse(moveIsSafe(rows, "under the running recording"), "the cursor opened under the running recording is readable by it");
            laterRecording();
            assertTrue(everyWayIsSafe(statement, rows, "Statement, two statements") >= 2, "refused under a later recording by every way");
            connection.rollback();
        }
    }

    @Test
    void thePreparedStatementOfTwoStatementsDoesTheSame() throws Exception {
        try (Connection connection = observed.getConnection(); PreparedStatement statement = connection.prepareStatement(CURSOR + "; select 1")) {
            connection.setAutoCommit(false);
            statement.execute();
            statement.setFetchSize(1);
            HeldStatements.record();
            SQLException rejected = assertThrows(SQLException.class, statement::executeQuery);
            assertEquals("0100E", rejected.getSQLState());
            ResultSet rows = statement.getResultSet();
            assertNotNull(rows);
            assertFalse(moveIsSafe(rows, "prepared, under the running recording"));
            laterRecording();
            assertTrue(everyWayIsSafe(statement, rows, "PreparedStatement, two statements") >= 2);
            connection.rollback();
        }
    }

    @Test
    void aServerErrorAfterTheFirstStatementLeavesNothingToContinueOrOnlyARefusedCursor() throws Exception {
        try (Connection connection = observed.getConnection(); Statement statement = connection.createStatement()) {
            connection.setAutoCommit(false);
            statement.executeQuery("select 1").next();
            statement.setFetchSize(1);
            HeldStatements.record();
            assertThrows(SQLException.class, () -> statement.executeQuery(CURSOR + "; select 1 / 0"));
            laterRecording();
            everyWayIsSafe(statement, null, "Statement, server error after the first statement");
            connection.rollback();
        }
    }

    @Test
    void theOverloadsThatTheDriverRejectsBeforeItTouchesAPlainStatementLeaveTheEarlierCursorRefused() throws Exception {
        // 0A000: "Returning autogenerated keys by column index is not supported" for a plain statement
        try (Connection connection = observed.getConnection(); Statement statement = connection.createStatement()) {
            connection.setAutoCommit(false);
            statement.setFetchSize(1);
            ResultSet first = statement.executeQuery(CURSOR);
            assertTrue(first.next());
            HeldStatements.record();
            int rejections = 0;
            for (String kind : List.of("execute", "executeUpdate", "executeLargeUpdate")) {
                try {
                    switch (kind) {
                        case "execute" -> statement.execute("select 1", new int[] {1});
                        case "executeUpdate" -> statement.executeUpdate("select 1", new int[] {1});
                        default -> statement.executeLargeUpdate("select 1", new String[] {"g"});
                    }
                } catch (SQLException rejected) {
                    rejections++;
                }
                assertTrue(everyWayIsSafe(statement, first, "Statement." + kind) >= 1, kind);
            }
            assertTrue(rejections >= 1, "the driver rejects at least one of the overloads");
            connection.rollback();
        }
    }

    @Test
    void getMoreResultsAfterARejectionDoesNotContinueTheEarlierCursor() throws Exception {
        try (Connection connection = observed.getConnection(); PreparedStatement statement = connection.prepareStatement("select 1; " + CURSOR)) {
            connection.setAutoCommit(false);
            statement.setFetchSize(1);
            statement.execute();
            HeldStatements.record();
            assertThrows(SQLException.class, () -> statement.executeQuery("select 1"));
            everyWayIsSafe(statement, statement.getResultSet(), "PreparedStatement, getMoreResults");
            connection.rollback();
        }
    }

    @Test
    void aCallableStatementRejectedAfterItsExecutionIsSafeToo() throws Exception {
        try (Connection connection = observed.getConnection(); CallableStatement statement = connection.prepareCall(CURSOR)) {
            connection.setAutoCommit(false);
            statement.executeQuery().next();
            statement.setFetchSize(1);
            HeldStatements.record();
            assertThrows(SQLException.class, () -> statement.executeQuery("select 1"));
            laterRecording();
            everyWayIsSafe(statement, statement.getResultSet(), "CallableStatement");
            connection.rollback();
        }
    }
}
