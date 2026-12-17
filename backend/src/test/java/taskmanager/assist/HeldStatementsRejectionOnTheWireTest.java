package taskmanager.assist;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.sql.CallableStatement;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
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
 * TASK-161, F1 on the wire, brought to the width of its class by TASK-162 (F1 and F2 of the Codex report on TASK-161) and given a
 * window for the preparatory move by TASK-163 (F1 of the Codex report on TASK-162): what the recorder refuses is proved by what
 * PostgreSQL receives, for every way a rejected or failed execution can leave results, in every state of the recording, for every
 * way the statement hands a result out again and for every move that continues a cursor.
 *
 * <p><strong>The class, enumerated.</strong> An execution the driver does not take is one of: rejected before the driver touches the
 * statement (the earlier results stay: {@code executeQuery(String)} of a prepared statement 42809, a column index list of a plain
 * statement 0A000, an invalid key flag 22023), run and then thrown (two results for {@code executeQuery} 0100E, a callable
 * statement whose OUT type does not match 42821, {@code executeUpdate} and {@code executeLargeUpdate} of a text that returns rows),
 * run with a server error after the first statement (22012), a failing batch with keys (23505, {@code executeBatch} and
 * {@code executeLargeBatch}), or taken (a name list that runs the execution path); and, since TASK-163, the same refusals after an
 * insert with generated keys whose key cursor was opened before (seven cases with {@link Case#withKeys()}). Each is a {@link Case},
 * 30 in all (TASK-165 added a statement with three results). The recording is in one of four states relative to the steps of a case
 * ({@link Phase}): the earlier execution ran before the recording and the call that leaves results behind runs under it (BEFORE), both
 * ran before the recording (UNRECORDED), both run under the running recording (SAME), or the recording they ran under is over and a
 * later one runs (LATER). BEFORE is absent from 8 cases: three have no earlier execution at all (the two with two results and the
 * one with three), and five have an earlier statement that leaves no cursor relevant to the move (a {@code select 1} read to its end
 * before the call that leaves the results behind; for {@code PreparedStatement.executeQuery() with two statements} an {@code execute()} of the text with two statements whose results stay unread), so BEFORE would repeat UNRECORDED for them: 112 phases in all. The ways are the fourteen of {@link #WAYS}: the seven of TASK-162, since TASK-163
 * {@code getMoreResults(CLOSE_ALL_RESULTS)} and the first result set read after {@code getMoreResults} with each of the three close
 * modes, and since TASK-165 the three jumps run through {@code first.getStatement()} (the statement the result set returns, taken
 * before the move because a close mode closes the first result). The moves are four: {@code next} and {@code isLast} after the first
 * row, and the same two without it, 112 &times; 14 &times; 4 = 6272 cells, every one executed: each of the {@link Group}s counts the
 * cells it ran and compares them with its nominal width, and every case belongs to exactly one group (TASK-165, F1).
 *
 * <p><strong>Two windows per cell (TASK-163, F1).</strong> The preparatory move (the {@code next} that consumes the first row of the
 * reached result, so that the measured move continues the cursor with an {@code Execute}) is not the measured move. Window one covers
 * the way back and that preparatory move: the way must not send an {@code Execute} nobody holds, a refused preparatory move names the
 * refusal and sends nothing, and the first row of the reached result is fetched <em>before</em> the recording switch where the case
 * allows it ({@code Subject#finish}). The result of a jump ({@code getMoreResults}) is identified by its return value and by the
 * first row it hands out. Window two covers the measured move alone. A cell whose preparatory move is itself refused cannot reach the
 * measured move after the first row: it is the letter {@code P}, the cells that are such are named in {@link #UNREACHED} and
 * compared as a list, so a cell that stops being reached or starts to be reached is loud. On the state of TASK-162 the reach was not measured: 115 of 567
 * {@code next} cells and 115 of 567 {@code isLast} cells after the first row never ran their measured move because the preparatory
 * {@code next} of the same {@code try} was refused first, and the table was green for them. The 15 cells are named in
 * {@link #UNREACHED} (8 {@code getGeneratedKeys()} of a statement without keys, 7 jumps to the real second cursor of one case: 30 moves
 * after the first row not reached, and the same 30 moves observed directly as refused).
 *
 * <p><strong>What a cell proves.</strong> Every cell has an expected outcome (the strings of {@link Case}, one letter per way) and is
 * read from the tap in the windows of its moves only; the recording is read per move with {@link HeldStatements#recordedSoFar()} and
 * never cleared by the check:
 * <ul>
 *   <li>{@code R}, refused: the way hands out a result set, the move throws the refusal of the recorder and <em>no</em>
 *       {@code Execute} is on the wire;</li>
 *   <li>{@code P}, the preparatory move is refused (see above), the move after the first row is not reached and the direct moves say
 *       {@code R};</li>
 *   <li>{@code r}, readable: the move returns the second row (value 2) and at least one {@code Execute} was sent;</li>
 *   <li>{@code s}, readable, a result of one row ({@code select 1}): the move reads the end of it, with an {@code Execute};</li>
 *   <li>{@code e}, empty: a result that never had a row (the preparatory {@code next} returned false, letter {@code z} of the cell)
 *       and a measured move that reads nothing and sends nothing; a readable row without an {@code Execute} is not {@code e}: it is
 *       {@code q} (rows the driver already held in memory) and the end of rows without an {@code Execute} after a first row is
 *       {@code b}; both are outcomes no expectation of the table names, so a cell that reads a row without the wire where an empty
 *       result is promised fails (TASK-165, F3);</li>
 *   <li>{@code n}, no result set; {@code x}, the driver closed it (55000), nothing on the wire.</li>
 * </ul>
 * In every cell, whatever the letter, each statement of each {@code Execute} is compared with the recording: it must be one of its
 * statements (whitespace normalised, the two rewrites the driver makes named in {@link #REWRITES}), so a statement that no recording
 * holds fails the cell and a readable cell is no accepted-by-count.
 */
class HeldStatementsRejectionOnTheWireTest {
    private static final String CURSOR = "select g from generate_series(1, 4) g";
    private static final String CALL = "{ ? = call pg_temp.pr_call() }";
    private static final String KEYS_TABLE = "create temp table pr_keys(v int, id int generated always as identity)";
    private static final String KEYS_INSERT = "insert into pr_keys(v) select g from generate_series(1, 4) g";
    /**
     * The text the driver sends for a statement: its own rewrites, named here as the exceptions of the comparison. A call becomes a
     * select of its function, and a statement that asks for its generated keys gets {@code RETURNING *} appended (measured on the key
     * cursors of TASK-163: the continuation of such a cursor carries that text, not the one the application wrote).
     */
    private static final Map<String, String> REWRITES = Map.of(CALL, "select * from pg_temp.pr_call($1) as result",
        KEYS_INSERT, KEYS_INSERT + " RETURNING *");
    private static final String REFUSAL = "refused while the statements are recorded";
    private static WireTap tap;
    private static DataSource observed;

    @BeforeAll
    static void connect() throws Exception {
        tap = WireTap.to(TestDatabase.createEmptyDatabase());
        observed = (DataSource) new HeldStatements().postProcessAfterInitialization(
            new DriverManagerDataSource(tap.url(), TestDatabase.username(), TestDatabase.password()), "dataSource");
    }

    /** The groups a test has really run to the end, and the tests that started (TASK-165, review F1). */
    private static final java.util.Set<Group> RAN = java.util.EnumSet.noneOf(Group.class);
    private static final java.util.Set<String> STARTED = java.util.concurrent.ConcurrentHashMap.newKeySet();

    @org.junit.jupiter.api.BeforeEach
    void rememberTheTest(org.junit.jupiter.api.TestInfo info) {
        info.getTestMethod().ifPresent(method -> STARTED.add(method.getName()));
    }

    @AfterAll
    static void close() throws Exception {
        HeldStatements.recordedReads();
        tap.close();
        // a test of a group that started must have run that group to the end: an empty test or a test that runs another group fails here
        for (Group group : Group.values()) {
            if (STARTED.contains(group.test)) {
                assertTrue(RAN.contains(group), "the test " + group.test + " started but did not run its group " + group);
            }
        }
    }

    private enum Phase {
        /** The earlier execution ran before the recording started; the call that leaves results behind runs under the recording. */
        BEFORE,
        /** Everything, the earlier execution and the call that leaves results behind, ran before the recording started. */
        UNRECORDED,
        /** The cursor was opened under the running recording and is moved under it. */
        SAME,
        /** The cursor was opened under a recording that is over, and a later recording runs. */
        LATER
    }

    /**
     * What a case leaves behind: the statement, the first result set where the case holds one, the value of the first row of the
     * result the statement currently holds ({@code current}) and of the one {@code getMoreResults} reaches ({@code more}) where the case
     * makes them tell apart (null: not asked), and the last step of the case ({@code finish}: the recording a phase starts or replaces
     * last), which the cell runs after the way and the preparatory move and before the measured one (TASK-163, F1).
     */
    private record Subject(Statement statement, ResultSet first, Integer current, Integer more, Runnable finish) {
    }

    private static Subject subject(Phase phase, Statement statement, ResultSet first) {
        return subject(phase, statement, first, null, null);
    }

    private static Subject subject(Phase phase, Statement statement, ResultSet first, Integer current, Integer more) {
        return new Subject(statement, first, current, more, () -> {
            recordAt(phase, 2);
            afterwards(phase);
        });
    }

    private interface Setup {
        Subject run(Connection connection, Phase phase) throws Exception;
    }

    private interface Way {
        /** The result the way hands out; {@code notes} takes what the way returned besides it ({@code more=true}: a result is next). */
        ResultSet get(Subject subject, List<String> notes) throws Exception;
    }

    private static ResultSet moreResults(Subject subject, List<String> notes, int mode, boolean thenTheFirst) throws SQLException {
        return moreResults(subject, notes, mode, thenTheFirst, false);
    }

    /**
     * {@code viaFirst}: the statement is taken from the first result set ({@code first.getStatement()}, before the move, because a close
     * mode closes the first result) and not from the subject, so the jump and the result handed out after it run through the object the
     * result set returns (TASK-165, F1). Where the case has no open first result set, the subject's statement is used.
     */
    private static ResultSet moreResults(Subject subject, List<String> notes, int mode, boolean thenTheFirst, boolean viaFirst) throws SQLException {
        Statement statement = viaFirst && subject.first() != null && !subject.first().isClosed() ? subject.first().getStatement() : subject.statement();
        boolean more = mode == Integer.MIN_VALUE ? statement.getMoreResults() : statement.getMoreResults(mode);
        notes.add("more=" + more);
        return thenTheFirst ? subject.first() : statement.getResultSet();
    }

    /**
     * The fourteen ways a statement hands a result out again, in the order of the letters of an expectation: the seven of TASK-162, the three of TASK-163 (the third close mode and the first result after each mode, four with {@code KEEP}) and,
     * after TASK-163 (F1), the third close mode and the first result after each of the three modes (the result a mode keeps open or
     * closes is the first one of the statement, not the one {@code getResultSet} hands out afterwards).
     */
    private static final Map<String, Way> WAYS = new LinkedHashMap<>();
    /** The letters of the first seven ways come with the case; the other seven follow from the contract of the close modes (TASK-165: fourteen ways). */
    private static final int OWN_WAYS = 7;

    static {
        WAYS.put("getResultSet", (subject, notes) -> subject.statement().getResultSet());
        WAYS.put("getGeneratedKeys", (subject, notes) -> subject.statement().getGeneratedKeys());
        WAYS.put("the first result set", (subject, notes) -> subject.first());
        WAYS.put("first.getStatement().getResultSet", (subject, notes) -> subject.first() == null ? null : subject.first().getStatement().getResultSet());
        WAYS.put("getMoreResults()", (subject, notes) -> moreResults(subject, notes, Integer.MIN_VALUE, false));
        WAYS.put("getMoreResults(CLOSE_CURRENT_RESULT)", (subject, notes) -> moreResults(subject, notes, Statement.CLOSE_CURRENT_RESULT, false));
        WAYS.put("getMoreResults(KEEP_CURRENT_RESULT)", (subject, notes) -> moreResults(subject, notes, Statement.KEEP_CURRENT_RESULT, false));
        WAYS.put("getMoreResults(CLOSE_ALL_RESULTS)", (subject, notes) -> moreResults(subject, notes, Statement.CLOSE_ALL_RESULTS, false));
        WAYS.put("the first result set after getMoreResults(KEEP_CURRENT_RESULT)", (subject, notes) -> moreResults(subject, notes, Statement.KEEP_CURRENT_RESULT, true));
        WAYS.put("the first result set after getMoreResults(CLOSE_CURRENT_RESULT)", (subject, notes) -> moreResults(subject, notes, Statement.CLOSE_CURRENT_RESULT, true));
        WAYS.put("the first result set after getMoreResults(CLOSE_ALL_RESULTS)", (subject, notes) -> moreResults(subject, notes, Statement.CLOSE_ALL_RESULTS, true));
        WAYS.put("getMoreResults(CLOSE_CURRENT_RESULT) through first.getStatement()", (subject, notes) -> moreResults(subject, notes, Statement.CLOSE_CURRENT_RESULT, false, true));
        WAYS.put("getMoreResults(KEEP_CURRENT_RESULT) through first.getStatement()", (subject, notes) -> moreResults(subject, notes, Statement.KEEP_CURRENT_RESULT, false, true));
        WAYS.put("getMoreResults(CLOSE_ALL_RESULTS) through first.getStatement()", (subject, notes) -> moreResults(subject, notes, Statement.CLOSE_ALL_RESULTS, false, true));
    }

    /**
     * A way to leave results behind, the SQL state its call fails with (null: it is taken), what to prepare once, and the expected
     * letters per phase. A phase whose expectation is null does not exist for the case: where the case has no earlier execution,
     * BEFORE would run exactly the steps of UNRECORDED or SAME again.
     */
    private record Case(String name, String state, List<String> prepare, Setup setup, String before, String unrecorded, String same, String later,
                         boolean keys) {
        Case(String name, String state, List<String> prepare, Setup setup, String before, String unrecorded, String same, String later) {
            this(name, state, prepare, setup, before, unrecorded, same, later, false);
        }

        /** The same case where the first result set is the generated keys of an execution, which is no current result. */
        Case withKeys() {
            return new Case(name, state, prepare, setup, before, unrecorded, same, later, true);
        }

        /** The letters of the case for the seven ways it states, followed by the seven the contract of the close modes decides. */
        String expected(Phase phase) {
            String own = switch (phase) {
                case BEFORE -> before;
                case UNRECORDED -> unrecorded;
                case SAME -> same;
                case LATER -> later;
            };
            return own == null ? null : extend(own, keys);
        }

        /**
         * {@code CLOSE_ALL_RESULTS} hands out what {@code CLOSE_CURRENT_RESULT} does (the next result of the execution, or none). The
         * first result after {@code KEEP_CURRENT_RESULT} is the first result as it was (a case without a first result has none: n),
         * and after either closing mode it is closed (x, where the case has one): the contract of {@link Statement#getMoreResults(int)}.
         * Where the first result set is the generated keys of an execution, only {@code CLOSE_ALL_RESULTS} closes it.
         */
        private static String extend(String own, boolean keys) {
            char first = own.charAt(2);
            // the generated keys of an execution are no current result: CLOSE_CURRENT_RESULT leaves them open and CLOSE_ALL_RESULTS closes
            // them with every other open result (measured on pgjdbc 42.7.13)
            char closed = first == 'n' ? 'n' : 'x';
            char afterCurrent = keys && first != 'n' ? first : closed;
            // the three jumps through first.getStatement() reach what the same mode reaches through the statement itself
            return own + own.charAt(5) + first + afterCurrent + closed + own.charAt(5) + own.charAt(6) + own.charAt(5);
        }
    }

    /**
     * Where the recording starts relative to the three steps of a case: 0 before everything, 1 after the earlier execution, 2 after
     * the call that leaves results behind. SAME and LATER start it at 0, BEFORE at 1 and UNRECORDED at 2, so the call that leaves
     * results behind runs outside a recording in exactly one phase.
     */
    private static void recordAt(Phase phase, int point) {
        boolean now = switch (phase) {
            case SAME, LATER -> point == 0;
            case BEFORE -> point == 1;
            case UNRECORDED -> point == 2;
        };
        if (now) {
            HeldStatements.record();
        }
    }

    /** The end of the case: a later recording replaces the one the cursor was opened under. */
    private static void afterwards(Phase phase) {
        if (phase == Phase.LATER) {
            HeldStatements.recordedReads();
            HeldStatements.record();
        }
    }

    /** Runs the call that the driver does not take; checks its SQL state; returns the messages it put on the wire. */
    private static List<WireTap.Message> failing(String state, ThrowingCall call) throws Exception {
        int from = tap.mark();
        if (state == null) {
            call.run();
        } else {
            SQLException failure = assertThrows(SQLException.class, call::run);
            assertEquals(state, failure.getSQLState(), "the SQL state of the call: " + failure);
        }
        return tap.between(from, tap.mark());
    }

    private interface ThrowingCall {
        void run() throws SQLException;
    }

    /** What the Execute messages in {@code window} send that the recording does not hold, each statement of each message on its own. */
    static List<String> unheld(List<WireTap.Message> window, List<String> recorded) {
        List<String> held = new ArrayList<>();
        for (String sql : recorded) {
            String text = REWRITES.getOrDefault(sql.strip(), sql);
            for (String part : text.split(";")) {
                if (!part.isBlank()) {
                    held.add(part.strip().replaceAll("\\s+", " "));
                }
            }
        }
        List<String> missing = new ArrayList<>();
        for (WireTap.Message message : window) {
            if (message.type() != 'E') {
                continue;
            }
            if (message.text().equals(WireTap.UNKNOWN)) {
                // an Execute of a portal the tap never saw bound names no statement, whatever the recording holds
                missing.add(WireTap.UNKNOWN);
                continue;
            }
            for (String part : message.text().split(";")) {
                String text = part.strip().replaceAll("\\s+", " ");
                if (!text.isEmpty() && !held.contains(text)) {
                    missing.add(text);
                }
            }
        }
        return missing;
    }

    private static List<Case> cases() {
        List<Case> cases = new ArrayList<>();
        // 0100E: the driver ran both statements and then threw; the new result stands with an open cursor of this execution
        cases.add(new Case("Statement.executeQuery with two statements", "0100E", List.of(), (connection, phase) -> {
            Statement statement = connection.createStatement();
            recordAt(phase, 0);
            statement.executeQuery("select 1").next();
            statement.setFetchSize(1);
            recordAt(phase, 1);
            failing("0100E", () -> statement.executeQuery(CURSOR + "; select 100"));
            return subject(phase, statement, null, 1, 100);
        }, null, "RRnnRRR", "rennsss", "RRnnRRR"));
        cases.add(new Case("PreparedStatement.executeQuery() with two statements", "0100E", List.of(), (connection, phase) -> {
            PreparedStatement statement = connection.prepareStatement(CURSOR + "; select 100");
            recordAt(phase, 0);
            statement.execute();
            statement.setFetchSize(1);
            recordAt(phase, 1);
            failing("0100E", statement::executeQuery);
            return subject(phase, statement, null, 1, 100);
        }, null, "RRnnRRR", "rennsss", "RRnnRRR"));
        // a server error after the first statement: nothing the driver keeps can be continued
        cases.add(new Case("Statement.executeQuery with a server error after the first statement", "22012", List.of(), (connection, phase) -> {
            Statement statement = connection.createStatement();
            recordAt(phase, 0);
            statement.executeQuery("select 1").next();
            statement.setFetchSize(1);
            recordAt(phase, 1);
            List<WireTap.Message> wire = failing("22012", () -> statement.executeQuery(CURSOR + "; select 1 / 0"));
            // the first statement was really executed on the wire before the second failed
            assertTrue(wire.stream().anyMatch(message -> message.type() == 'E' && message.text().strip().equals(CURSOR)),
                "the first statement ran on the wire: " + wire);
            return subject(phase, statement, null);
        }, null, "nRnnnnn", "nennnnn", "nRnnnnn"));
        // the same server error with an earlier cursor that is open: the driver keeps nothing of it
        cases.add(new Case("Statement.executeQuery with a server error after the first statement and an earlier open cursor", "22012", List.of(),
            (connection, phase) -> {
                Statement statement = connection.createStatement();
                statement.setFetchSize(1);
                recordAt(phase, 0);
                ResultSet first = statement.executeQuery(CURSOR);
                first.next();
                recordAt(phase, 1);
                failing("22012", () -> statement.executeQuery("select 1; select 1 / 0"));
                return subject(phase, statement, first);
            }, "nexxnnn", "nRxxnnn", "nexxnnn", "nRxxnnn"));
        // executeUpdate and executeLargeUpdate of a text that returns rows: the driver ran it, then threw 0100E
        for (boolean large : new boolean[] {false, true}) {
            cases.add(new Case("Statement." + (large ? "executeLargeUpdate" : "executeUpdate") + " of a text that returns rows", "0100E", List.of(),
                (connection, phase) -> {
                    Statement statement = connection.createStatement();
                    recordAt(phase, 0);
                    statement.executeQuery("select 1").next();
                    statement.setFetchSize(1);
                    recordAt(phase, 1);
                    failing("0100E", () -> {
                        if (large) {
                            statement.executeLargeUpdate(CURSOR);
                        } else {
                            statement.executeUpdate(CURSOR);
                        }
                    });
                    return subject(phase, statement, null);
                }, null, "RRnnnnn", "eennnnn", "RRnnnnn"));
        }
        // rejected before the driver touches the statement: the earlier cursor stays, the call leaves no new one
        for (String call : List.of("execute", "executeUpdate", "executeLargeUpdate")) {
            cases.add(overload("Statement." + call + "(sql, int[])", call, "0A000", "select 1", new int[] {1}, "RPRRnnn", "RRRRnnn", "rerrnnn", "RRRRnnn"));
            cases.add(overload("Statement." + call + "(sql, String[])", call, "?", "select 1", new String[] {"g"}, "sexxnnn", "RRxxnnn", "sexxnnn", "RRxxnnn"));
            cases.add(overload("Statement." + call + "(sql, 99)", call, "22023", "select 1", 99, "RPRRnnn", "RRRRnnn", "rerrnnn", "RRRRnnn"));
        }
        // the keys of an earlier execution are a cursor of their own (four rows, a fetch size of one): the rejected call must not stand for it
        for (String call : List.of("execute", "executeUpdate", "executeLargeUpdate")) {
            cases.add(keyCursor("Statement." + call + "(sql, int[]) after keys", call, "0A000", new int[] {1}, "nRRnnnn", "nRRnnnn", "nrrnnnn", "nRRnnnn"));
            cases.add(keyCursor("Statement." + call + "(sql, 99) after keys", call, "22023", 99, "nRRnnnn", "nRRnnnn", "nrrnnnn", "nRRnnnn"));
        }
        cases.add(new Case("PreparedStatement.executeQuery(String) after keys", "42809", List.of(KEYS_TABLE), (connection, phase) -> {
            PreparedStatement statement = connection.prepareStatement(KEYS_INSERT, Statement.RETURN_GENERATED_KEYS);
            statement.setFetchSize(1);
            recordAt(phase, 0);
            statement.execute();
            ResultSet keys = statement.getGeneratedKeys();
            keys.next();
            recordAt(phase, 1);
            failing("42809", () -> statement.executeQuery("select 1"));
            return subject(phase, statement, keys);
        }, "nRRnnnn", "nRRnnnn", "nrrnnnn", "nRRnnnn").withKeys());
        cases.add(new Case("PreparedStatement.executeQuery(String)", "42809", List.of(), (connection, phase) -> {
            PreparedStatement statement = connection.prepareStatement(CURSOR);
            statement.setFetchSize(1);
            recordAt(phase, 0);
            ResultSet first = statement.executeQuery();
            first.next();
            recordAt(phase, 1);
            failing("42809", () -> statement.executeQuery("select 1"));
            return subject(phase, statement, first);
        }, "RPRRnnn", "RRRRnnn", "rerrnnn", "RRRRnnn"));
        // a failing batch with keys: the driver replaces the keys, no cursor is left
        for (boolean large : new boolean[] {false, true}) {
            cases.add(new Case("PreparedStatement." + (large ? "executeLargeBatch" : "executeBatch") + " with keys that fails", "23505",
                List.of("create temp table pr_t(id int generated always as identity, v int unique)"), (connection, phase) -> {
                    PreparedStatement statement = connection.prepareStatement("insert into pr_t(v) values (?)", Statement.RETURN_GENERATED_KEYS);
                    recordAt(phase, 0);
                    statement.setInt(1, 1);
                    statement.execute();
                    recordAt(phase, 1);
                    statement.setInt(1, 2);
                    statement.addBatch();
                    statement.setInt(1, 2);
                    statement.addBatch();
                    failing("23505", () -> {
                        if (large) {
                            statement.executeLargeBatch();
                        } else {
                            statement.executeBatch();
                        }
                    });
                    return subject(phase, statement, null);
                }, "nennnnn", "nennnnn", "nennnnn", "nennnnn"));
        }
        // a call with an OUT result whose registered type the driver rejects after it ran the call
        cases.add(new Case("CallableStatement.execute with a changed OUT type", "42821",
            List.of("create function pg_temp.pr_call() returns setof integer language sql as 'select generate_series(1, 4)'"), (connection, phase) -> {
                CallableStatement statement = connection.prepareCall(CALL);
                statement.setFetchSize(1);
                statement.registerOutParameter(1, Types.INTEGER);
                recordAt(phase, 0);
                statement.execute();
                recordAt(phase, 1);
                statement.registerOutParameter(1, Types.BIGINT);
                failing("42821", statement::execute);
                return subject(phase, statement, null);
            }, "rennnnn", "RRnnnnn", "rennnnn", "RRnnnnn"));
        // getMoreResults reaches a second result of the same execution (a cursor of its own)
        cases.add(new Case("PreparedStatement with two results", null, List.of(), (connection, phase) -> {
            PreparedStatement statement = connection.prepareStatement("select 100; " + CURSOR);
            statement.setFetchSize(1);
            recordAt(phase, 0);
            statement.execute();
            recordAt(phase, 1);
            return subject(phase, statement, null, 100, 1);
        }, null, "RRnnRRR", "sennrrr", "RRnnRRR"));
        cases.add(new Case("PreparedStatement with two results and a rejected call", "42809", List.of(), (connection, phase) -> {
            PreparedStatement statement = connection.prepareStatement("select 100; " + CURSOR);
            statement.setFetchSize(1);
            recordAt(phase, 0);
            statement.execute();
            // the first result is a row that ends at once: its first row is read before the recording starts where the case has one
            statement.getResultSet().next();
            recordAt(phase, 1);
            failing("42809", () -> statement.executeQuery("select 1"));
            return subject(phase, statement, null, 100, 1);
        }, "RPnnPPP", "RRnnRRR", "sennrrr", "RRnnRRR"));
        // getMoreResults(KEEP_CURRENT_RESULT) keeps the first result open: it is a way of its own, and its cursor is moved too
        cases.add(new Case("Statement with two results and the first kept", null, List.of(), (connection, phase) -> {
            Statement statement = connection.createStatement();
            statement.setFetchSize(1);
            recordAt(phase, 0);
            statement.execute(CURSOR + "; select 2");
            ResultSet first = statement.getResultSet();
            recordAt(phase, 1);
            return subject(phase, statement, first, 1, 2);
        }, null, "RRRRRRR", "rerrsss", "RRRRRRR"));
        // three results: the jump reaches the second, and only its first value tells it from the third (TASK-165, H1)
        cases.add(new Case("Statement with three results and the first kept", null, List.of(), (connection, phase) -> {
            Statement statement = connection.createStatement();
            statement.setFetchSize(1);
            recordAt(phase, 0);
            statement.execute(CURSOR + "; select 200; select 300");
            ResultSet first = statement.getResultSet();
            recordAt(phase, 1);
            return subject(phase, statement, first, 1, 200);
        }, null, "RRRRRRR", "rerrsss", "RRRRRRR"));
        return cases;
    }

    private static Case keyCursor(String name, String call, String state, Object keys, String before, String unrecorded, String same, String later) {
        return new Case(name, state, List.of(KEYS_TABLE), (connection, phase) -> {
            Statement statement = connection.createStatement();
            statement.setFetchSize(1);
            recordAt(phase, 0);
            statement.execute(KEYS_INSERT, Statement.RETURN_GENERATED_KEYS);
            ResultSet earlier = statement.getGeneratedKeys();
            earlier.next();
            recordAt(phase, 1);
            failing(state, () -> overloadCall(statement, call, "select 1", keys));
            return subject(phase, statement, earlier);
        }, before, unrecorded, same, later).withKeys();
    }

    private static Case overload(String name, String call, String state, String sql, Object keys, String before, String unrecorded, String same,
        String later) {
        return new Case(name, state, List.of(), (connection, phase) -> {
            Statement statement = connection.createStatement();
            statement.setFetchSize(1);
            recordAt(phase, 0);
            ResultSet first = statement.executeQuery(CURSOR);
            first.next();
            recordAt(phase, 1);
            failing(state.equals("?") ? null : state, () -> overloadCall(statement, call, sql, keys));
            return subject(phase, statement, first);
        }, before, unrecorded, same, later);
    }

    /** Calls the overload of {@code call} that matches the kind of {@code keys}: a column index list, a name list or a key flag. */
    private static void overloadCall(Statement statement, String call, String sql, Object keys) throws SQLException {
        switch (call) {
            case "execute" -> {
                if (keys instanceof int[] list) {
                    statement.execute(sql, list);
                } else if (keys instanceof String[] names) {
                    statement.execute(sql, names);
                } else {
                    statement.execute(sql, (Integer) keys);
                }
            }
            case "executeUpdate" -> {
                if (keys instanceof int[] list) {
                    statement.executeUpdate(sql, list);
                } else if (keys instanceof String[] names) {
                    statement.executeUpdate(sql, names);
                } else {
                    statement.executeUpdate(sql, (Integer) keys);
                }
            }
            default -> {
                if (keys instanceof int[] list) {
                    statement.executeLargeUpdate(sql, list);
                } else if (keys instanceof String[] names) {
                    statement.executeLargeUpdate(sql, names);
                } else {
                    statement.executeLargeUpdate(sql, (Integer) keys);
                }
            }
        }
    }

    /**
     * What one cell saw, in three parts that are never merged (TASK-163, F1): {@code way}, what the way handed out (n: nothing,
     * x: the driver closed it, o: a result set); {@code prep}, the preparatory move that consumes the first row of a fresh result
     * (-: none needed, k: consumed, R: refused by the recorder, x: the driver said closed); {@code move}, the measured move (R, x, r, s,
     * e, or o for the direct {@code isLast}; - when the cell did not reach it, because the way gave nothing or the preparatory move
     * was refused or closed).
     */
    private record Cell(char way, char prep, char move) {
        @Override
        public String toString() {
            return "way " + way + ", preparatory " + prep + ", move " + move;
        }
    }

    /** The move that is measured after the way, the preparatory move and the last step of the case, in this order. */
    private static Cell observe(Subject subject, String wayName, Way way, String move, List<String> problems, String label) throws Exception {
        boolean direct = move.endsWith("without the first row");
        // window one: the way and the preparatory move; the first row is fetched before the last step of the case changes the recording
        int from = tap.mark();
        List<String> heldBefore = HeldStatements.recordedSoFar();
        boolean runningBefore = HeldStatements.isRecording();
        List<String> notes = new ArrayList<>();
        ResultSet rows = null;
        char wayLetter;
        try {
            rows = way.get(subject, notes);
            wayLetter = rows == null ? 'n' : 'o';
        } catch (SQLException ended) {
            if (!"55000".equals(ended.getSQLState())) {
                throw ended;
            }
            wayLetter = 'x';
        }
        char prep = '-';
        Integer first = null;
        if (rows != null && !direct) {
            try {
                if (rows.getRow() == 0) {
                    if (rows.next()) {
                        first = rows.getInt(1);
                        prep = 'k';
                    } else {
                        // consumed, and there was no first row: the measured move runs on a result that never had one
                        prep = 'z';
                    }
                }
            } catch (IllegalStateException refused) {
                if (!refused.getMessage().contains(REFUSAL)) {
                    problems.add(label + ": the preparatory move threw an IllegalStateException that is no refusal: " + refused.getMessage());
                }
                prep = 'R';
            } catch (SQLException ended) {
                if (!"55000".equals(ended.getSQLState())) {
                    throw ended;
                }
                prep = 'x';
            }
        }
        List<WireTap.Message> prepared = tap.between(from, tap.mark());
        long preparedExecutes = prepared.stream().filter(message -> message.type() == 'E').count();
        List<String> foreignPrepared = unheld(prepared, HeldStatements.recordedSoFar());
        if (!HeldStatements.recordedSoFar().equals(heldBefore) || HeldStatements.isRecording() != runningBefore) {
            problems.add(label + ": the way or the preparatory move changed the recording: " + heldBefore + " -> " + HeldStatements.recordedSoFar());
        }
        if (!foreignPrepared.isEmpty()) {
            problems.add(label + ": the way or the preparatory move sent an Execute that the recording does not hold: " + foreignPrepared);
        }
        if ((wayLetter != 'o' || prep == 'R' || prep == 'x') && preparedExecutes != 0) {
            problems.add(label + ": the way gave " + wayLetter + " and the preparatory move " + prep + ", but " + preparedExecutes + " Execute on the wire: " + prepared);
        }
        identified(subject, wayName, notes, rows, first, problems, label);
        // the last step of the case: the recording a phase starts or replaces last
        subject.finish().run();
        if (rows == null || (!direct && prep != '-' && prep != 'k' && prep != 'z')) {
            return new Cell(wayLetter, prep, '-');
        }
        // window two: the measured move only
        int measured = tap.mark();
        List<String> heldMeasured = HeldStatements.recordedSoFar();
        boolean runningMeasured = HeldStatements.isRecording();
        String letter;
        try {
            if (direct) {
                // no first row consumed: nothing but the move itself can be refused, so a refusal is attributed to the move it names
                letter = "direct:" + (move.startsWith("next") ? rows.next() : rows.isLast());
            } else if (move.equals("next")) {
                boolean more = rows.next();
                letter = more ? "next:" + rows.getInt(1) : "next:end";
            } else {
                letter = "isLast:" + rows.isLast();
            }
        } catch (IllegalStateException refused) {
            if (!refused.getMessage().contains(REFUSAL)) {
                problems.add(label + ": an IllegalStateException that is no refusal: " + refused.getMessage());
            }
            letter = "R";
        } catch (SQLException ended) {
            if (!"55000".equals(ended.getSQLState())) {
                throw ended;
            }
            letter = "x";
        }
        List<WireTap.Message> window = tap.between(measured, tap.mark());
        long executes = window.stream().filter(message -> message.type() == 'E').count();
        List<String> foreign = unheld(window, HeldStatements.recordedSoFar());
        if (!HeldStatements.recordedSoFar().equals(heldMeasured) || HeldStatements.isRecording() != runningMeasured) {
            problems.add(label + ": the move or its check changed the recording: " + heldMeasured + " -> " + HeldStatements.recordedSoFar());
        }
        if (!foreign.isEmpty()) {
            problems.add(label + ": an Execute that the recording does not hold: " + foreign + " (recorded " + HeldStatements.recordedSoFar() + ")");
        }
        char outcome;
        switch (letter) {
            case "R", "x" -> {
                if (executes != 0) {
                    problems.add(label + ": " + letter + " but " + executes + " Execute on the wire: " + window);
                }
                outcome = letter.charAt(0);
            }
            case "direct:true", "direct:false" -> outcome = 'o';
            case "next:2", "isLast:false", "next:end", "isLast:true" -> {
                outcome = outcomeOfMove(letter, executes, prep);
                if (outcome == '?') {
                    problems.add(label + ": " + letter + " after a result that never had a row (z)");
                }
            }
            default -> {
                problems.add(label + ": unexpected outcome " + letter);
                outcome = '?';
            }
        }
        return new Cell(wayLetter, prep, outcome);
    }

    /**
     * The letter of a move that read a row or the end (TASK-165, F3 and review H1): a cursor that goes on (an {@code Execute}) is
     * {@code r} (a row) or {@code s} (the end), rows the driver already held in memory are {@code q} (a readable row) and {@code b}
     * (the end), a result that never had a row ({@code prep == 'z'}) is {@code e} (its {@code isLast()} is {@code false} as well,
     * there is no last row), and a {@code next()} that reads a row after it is {@code ?} and a problem, never an empty result.
     */
    static char outcomeOfMove(String letter, long executes, char prep) {
        boolean row = letter.equals("next:2") || letter.equals("isLast:false");
        if (executes > 0) {
            return row ? 'r' : 's';
        }
        if (prep == 'z') {
            // next() that reads a row after a result without one cannot be; isLast() of an empty result is false (there is no last row)
            return letter.equals("next:2") ? '?' : 'e';
        }
        return row ? 'q' : 'b';
    }

    /**
     * Which result a way reached, by what it returned and by the first row of what it handed out (TASK-163, F1): {@code getMoreResults}
     * says in its return value whether a result set is next, and a result that was consumed identifies itself by its first value, so
     * a way that stops at the wrong result is no longer read as the right one.
     */
    private static void identified(Subject subject, String wayName, List<String> notes, ResultSet rows, Integer first, List<String> problems,
        String label) {
        boolean moves = wayName.startsWith("getMoreResults") || wayName.contains("after getMoreResults");
        if (moves) {
            String expected = "more=" + (subject.more() != null);
            if (!notes.equals(List.of(expected))) {
                problems.add(label + ": getMoreResults returned " + notes + ", expected " + expected);
            }
        }
        if (rows == null || first == null) {
            return;
        }
        Integer expected = wayName.startsWith("getMoreResults") ? subject.more() : subject.current();
        if (expected != null && !expected.equals(first)) {
            problems.add(label + ": the result the way reached starts with " + first + ", expected " + expected);
        }
    }

    /** The moves of one way, in the order of its cells: from the first row, and without it (a refusal is then the move's own). */
    private static final List<String> MOVES = List.of("next", "isLast", "next without the first row", "isLast without the first row");

    /** Whether the four cells of one way (next, isLast, the direct next and the direct isLast) are what the letter of the case says. */
    private static boolean fits(char want, List<Cell> cells) {
        List<Cell> after = cells.subList(0, 2);
        List<Cell> direct = cells.subList(2, 4);
        return switch (want) {
            case 'n' -> cells.stream().allMatch(cell -> cell.way() == 'n');
            // closed by the driver at the way, at the preparatory move or at the move; a direct move is refused by its name first or closed
            case 'x' -> after.stream().allMatch(cell -> cell.way() == 'x' || cell.prep() == 'x' || cell.move() == 'x')
                && direct.stream().allMatch(cell -> cell.way() == 'x' || cell.move() == 'x' || cell.move() == 'R');
            // refused at the measured move itself, after the preparatory move ran: both next and isLast are reached
            case 'R' -> after.stream().allMatch(cell -> cell.way() == 'o' && cell.prep() != 'R' && cell.prep() != 'x' && cell.move() == 'R')
                && direct.stream().allMatch(cell -> cell.way() == 'o' && cell.move() == 'R');
            // the preparatory move (a next from the first row) is itself refused, so next and isLast after the first row are not reached;
            // the direct next and the direct isLast say the refusal of both moves
            case 'P' -> after.stream().allMatch(cell -> cell.way() == 'o' && cell.prep() == 'R' && cell.move() == '-')
                && direct.stream().allMatch(cell -> cell.way() == 'o' && cell.move() == 'R');
            default -> after.stream().allMatch(cell -> cell.way() == 'o' && cell.prep() != 'R' && cell.prep() != 'x' && cell.move() == want)
                && direct.stream().allMatch(cell -> cell.way() == 'o' && cell.move() == 'o');
        };
    }

    /**
     * The executing groups of the table (TASK-165, F1): every case of {@link #cases()} belongs to exactly one of them, and a test
     * runs each group, so a case that no group selects cannot be defined and stay unexecuted (TASK-163 added a case that no test
     * selected, 176 cells never ran, and the width test only counted it).
     */
    private enum Group {
        TWO_STATEMENTS("aTextOfTwoStatementsThatTheDriverRunsAndThenRejectsHandsOutTheCursorOfThatExecution",
            one -> one.name().contains("two statements") || one.name().contains("returns rows")),
        SERVER_ERROR("aServerErrorAfterTheFirstStatementLeavesNothingToContinueOrOnlyARefusedCursor",
            one -> one.name().contains("server error")),
        PLAIN_OVERLOADS("theOverloadsOfAPlainStatementThatTheDriverRejectsBeforeItTouchesTheStatementLeaveTheEarlierCursorRefused",
            one -> one.name().startsWith("Statement.execute") && !one.name().contains("two statements")
                && !one.name().contains("returns rows") && !one.name().contains("server error")),
        PREPARED_TEXT("aPreparedStatementThatRejectsATextOverloadKeepsItsEarlierCursorRefused",
            one -> one.name().equals("PreparedStatement.executeQuery(String)") || one.name().equals("PreparedStatement.executeQuery(String) after keys")),
        BATCH_AND_CALL("aFailingBatchWithKeysAndACallableWithAChangedOutTypeAreSafeToo",
            one -> one.name().contains("Batch") || one.name().startsWith("CallableStatement")),
        TWO_RESULTS("getMoreResultsReachesTheSecondResultOfTheExecutionAndItsCursorIsRefusedOrRecorded",
            one -> one.name().contains("two results") || one.name().contains("three results"));

        private final String test;
        private final java.util.function.Predicate<Case> selects;

        Group(String test, java.util.function.Predicate<Case> selects) {
            this.test = test;
            this.selects = selects;
        }

        List<Case> cases() {
            return HeldStatementsRejectionOnTheWireTest.cases().stream().filter(selects).toList();
        }
    }

    /** The cells of a group as the table promises them: its phases times the ways times the moves. */
    private static int nominalCells(List<Case> chosen) {
        int cells = 0;
        for (Case current : chosen) {
            for (Phase phase : Phase.values()) {
                if (current.expected(phase) != null) {
                    cells += WAYS.size() * MOVES.size();
                }
            }
        }
        return cells;
    }

    /** Runs every case of the group and requires that every nominal cell was really executed, not only counted (TASK-165, F1). */
    private static void runGroup(Group group) throws Exception {
        String caller = StackWalker.getInstance().walk(frames -> frames.skip(1).findFirst().orElseThrow().getMethodName());
        assertEquals(group.test, caller, "a group runs only in the test that names it");
        List<Case> chosen = group.cases();
        assertEquals(nominalCells(chosen), runCases(chosen), "the cells the group executed and the cells its cases promise: " + group);
        RAN.add(group);
    }

    private static int runCases(List<Case> chosen) throws Exception {
        List<String> problems = new ArrayList<>();
        int cells = 0;
        for (Case current : chosen) {
            for (Phase phase : Phase.values()) {
                String expected = current.expected(phase);
                if (expected == null) {
                    continue;
                }
                try (Connection connection = observed.getConnection()) {
                    for (String ddl : current.prepare()) {
                        try (Statement statement = connection.createStatement()) {
                            statement.execute(ddl);
                        }
                    }
                    connection.setAutoCommit(false);
                    int index = 0;
                    for (Map.Entry<String, Way> way : WAYS.entrySet()) {
                        List<Cell> got = new ArrayList<>();
                        for (String move : MOVES) {
                            String label = current.name() + " / " + phase + " / " + way.getKey() + " / " + move;
                            HeldStatements.recordedReads();
                            Subject subject = current.setup().run(connection, phase);
                            got.add(observe(subject, way.getKey(), way.getValue(), move, problems, label));
                            cells++;
                            HeldStatements.recordedReads();
                            connection.rollback();
                        }
                        char want = expected.length() > index ? expected.charAt(index) : '!';
                        if (!fits(want, got)) {
                            problems.add(current.name() + " / " + phase + " / " + way.getKey() + ": expected " + want
                                + " for next, isLast after the first row and the direct next and isLast, got " + got);
                        }
                        index++;
                    }
                } finally {
                    HeldStatements.recordedReads();
                }
            }
        }
        assertTrue(cells > 0);
        assertEquals(List.of(), problems);
        return cells;
    }

    /**
     * The width of the table and the cells that do not reach the move after the first row (TASK-163, F1): in these the way hands out a
     * result at its first row that was opened before the recording that runs now, so even the first {@code next} is refused (letter
     * P): {@code next} is proved refused by that move, {@code isLast} by the direct {@code isLast} alone, and the move after the first
     * row is not reached. Their number is fixed here so that no cell can turn into one unnoticed.
     */
    @Test
    void theTableHasTheNamedWidthAndOnlyTheNamedCellsDoNotReachTheMoveAfterTheFirstRow() {
        List<Case> cases = cases();
        int phases = 0;
        List<String> unreached = new ArrayList<>();
        for (Case current : cases) {
            for (Phase phase : Phase.values()) {
                String expected = current.expected(phase);
                if (expected == null) {
                    continue;
                }
                phases++;
                assertEquals(WAYS.size(), expected.length(), current.name() + " / " + phase);
                int index = 0;
                for (String way : WAYS.keySet()) {
                    if (expected.charAt(index++) == 'P') {
                        unreached.add(current.name() + " / " + phase + " / " + way);
                    }
                }
            }
        }
        assertEquals(30, cases.size());
        assertEquals(8, cases.stream().filter(one -> one.expected(Phase.BEFORE) == null).count(), "the cases without a BEFORE phase");
        assertEquals(14, WAYS.size());
        assertEquals(PHASES, phases);
        assertEquals(UNREACHED, unreached, "the (case, phase, way) cells whose preparatory move is refused and that never reach the move after the first row");
    }

    /**
     * The window of a cell opens before the way back (TASK-163, F1; Claude review C3): a way that sends a statement of its own before
     * it returns is reported, in the phase where no recording runs yet (UNRECORDED) every Execute is foreign. A window that opened
     * after the way would not see it. The control is the plain way, which sends nothing.
     */
    @Test
    void aWayThatSendsAnExecuteBeforeItReturnsIsReportedBecauseTheWindowOpensBeforeTheWay() throws Exception {
        Case current = cases().stream().filter(one -> one.expected(Phase.UNRECORDED) != null && one.name().equals("PreparedStatement.executeQuery(String)")).findFirst().orElseThrow();
        for (boolean sends : new boolean[] {true, false}) {
            List<String> problems = new ArrayList<>();
            try (Connection connection = observed.getConnection()) {
                for (String ddl : current.prepare()) {
                    try (Statement statement = connection.createStatement()) {
                        statement.execute(ddl);
                    }
                }
                connection.setAutoCommit(false);
                HeldStatements.recordedReads();
                Subject subject = current.setup().run(connection, Phase.UNRECORDED);
                Way way = (given, notes) -> {
                    if (sends) {
                        try (PreparedStatement foreign = given.statement().getConnection().prepareStatement("select 77")) {
                            foreign.executeQuery();
                        }
                    }
                    return given.statement().getResultSet();
                };
                observe(subject, "a way of its own", way, "next", problems, "window test");
            } finally {
                HeldStatements.recordedReads();
            }
            boolean reported = problems.stream().anyMatch(problem -> problem.contains("sent an Execute that the recording does not hold"));
            assertEquals(sends, reported, "a way that sends an Execute is reported, one that does not is not: " + problems);
        }
    }


    /**
     * Every case of the table is executed by exactly one group (TASK-165, F1): complete and without overlap, every group selects
     * something, and the test a group names exists. A case that no group selects fails here by name.
     */
    @Test
    void everyCaseOfTheTableBelongsToExactlyOneExecutingGroupAndEveryGroupHasItsTest() throws Exception {
        List<String> problems = new ArrayList<>();
        for (Case current : cases()) {
            List<Group> owners = java.util.Arrays.stream(Group.values()).filter(group -> group.selects.test(current)).toList();
            if (owners.size() != 1) {
                problems.add(current.name() + " belongs to " + owners.size() + " groups: " + owners);
            }
        }
        for (Group group : Group.values()) {
            if (group.cases().isEmpty()) {
                problems.add(group + " selects no case");
            }
            java.lang.reflect.Method method = HeldStatementsRejectionOnTheWireTest.class.getDeclaredMethod(group.test);
            assertNotNull(method.getAnnotation(Test.class), group.test);
            assertNull(method.getAnnotation(org.junit.jupiter.api.Disabled.class), group.test + " is disabled");
        }
        assertEquals(List.of(), problems);
        int nominal = 0;
        for (Group group : Group.values()) {
            nominal += nominalCells(group.cases());
        }
        assertEquals(PHASES * WAYS.size() * MOVES.size(), nominal, "the groups together promise every cell of the table");
        assertEquals(6272, nominal);
    }

    /**
     * What the letter {@code e} means (TASK-165, F3): a result that never had a row. A result the driver already holds in memory reads
     * its second row without an {@code Execute}: that is {@code q}, and its end without an {@code Execute} is {@code b}, so a cell that
     * promises an empty result and meets such a result fails. The controls are a result without a row (z, then e) and a cursor that
     * continues with an {@code Execute} (r).
     */
    @Test
    void aReadableRowWithoutTheWireIsNotAnEmptyResult() throws Exception {
        record Sample(String sql, int fetch, String move, String prep, char outcome) {
        }
        List<Sample> samples = List.of(
            new Sample("select g from generate_series(1, 3) g", 0, "next", "k", 'q'),
            new Sample("select g from generate_series(1, 3) g", 0, "isLast", "k", 'q'),
            new Sample("select 1", 0, "next", "k", 'b'),
            new Sample("select 1", 0, "isLast", "k", 'b'),
            new Sample("select 1 where false", 0, "next", "z", 'e'),
            new Sample("select 1 where false", 0, "isLast", "z", 'e'),
            new Sample(CURSOR, 1, "next", "k", 'r'),
            new Sample(CURSOR, 1, "isLast", "k", 'r'));
        for (Sample sample : samples) {
            List<String> problems = new ArrayList<>();
            try (Connection connection = observed.getConnection()) {
                connection.setAutoCommit(false);
                try (Statement statement = connection.createStatement()) {
                    statement.setFetchSize(sample.fetch());
                    HeldStatements.record();
                    ResultSet rows = statement.executeQuery(sample.sql());
                    Subject subject = new Subject(statement, rows, null, null, () -> {
                    });
                    Cell cell = observe(subject, "the first result set", (given, notes) -> given.first(), sample.move(), problems, sample.toString());
                    assertEquals(List.of(), problems);
                    assertEquals(sample.prep().charAt(0), cell.prep(), sample.toString());
                    assertEquals(sample.outcome(), cell.move(), sample.toString());
                }
                connection.rollback();
            } finally {
                HeldStatements.recordedReads();
            }
        }
    }

    @Test
    void theLetterOfAMoveFollowsTheWireAndTheStateOfTheFirstResultInEveryCombination() {
        // wire, first result had a row (k) or none (z): the letter of a row and of the end (TASK-165, review H1)
        for (String row : List.of("next:2", "isLast:false")) {
            assertEquals('r', outcomeOfMove(row, 1, 'k'), row);
            assertEquals('r', outcomeOfMove(row, 2, 'z'), row);
            assertEquals('q', outcomeOfMove(row, 0, 'k'), row);
            assertEquals('q', outcomeOfMove(row, 0, '-'), row);
        }
        assertEquals('?', outcomeOfMove("next:2", 0, 'z'));
        assertEquals('e', outcomeOfMove("isLast:false", 0, 'z'));
        for (String end : List.of("next:end", "isLast:true")) {
            assertEquals('s', outcomeOfMove(end, 1, 'k'), end);
            assertEquals('b', outcomeOfMove(end, 0, 'k'), end);
            assertEquals('b', outcomeOfMove(end, 0, '-'), end);
            assertEquals('e', outcomeOfMove(end, 0, 'z'), end);
        }
    }

    /** The phases of all cases (112), and with fourteen ways and four moves each 6272 cells. */
    private static final int PHASES = 112;
    /**
     * The named cells whose measured move after the first row is not reached (TASK-165, H1): 15 (case, phase, way) cells, each with two
     * unreached moves ({@code next} and {@code isLast} after the first row, 30 in all) and the same two moves observed directly, without
     * a first row, as refused (30 more observed refusals). Eight are {@code getGeneratedKeys()} of a statement that has no keys, in the
     * phase BEFORE: the six plain overloads that the driver rejects, the prepared 42809 case and the prepared case with two results and
     * a rejected call; seven are the jumps of that last case to its second result, a real cursor opened before the recording that runs
     * now ({@code getMoreResults()}, the three close modes, and the three close modes through {@code first.getStatement()}).
     */
    private static final List<String> UNREACHED = List.of(
        "Statement.execute(sql, int[]) / BEFORE / getGeneratedKeys",
        "Statement.execute(sql, 99) / BEFORE / getGeneratedKeys",
        "Statement.executeUpdate(sql, int[]) / BEFORE / getGeneratedKeys",
        "Statement.executeUpdate(sql, 99) / BEFORE / getGeneratedKeys",
        "Statement.executeLargeUpdate(sql, int[]) / BEFORE / getGeneratedKeys",
        "Statement.executeLargeUpdate(sql, 99) / BEFORE / getGeneratedKeys",
        "PreparedStatement.executeQuery(String) / BEFORE / getGeneratedKeys",
        "PreparedStatement with two results and a rejected call / BEFORE / getGeneratedKeys",
        "PreparedStatement with two results and a rejected call / BEFORE / getMoreResults()",
        "PreparedStatement with two results and a rejected call / BEFORE / getMoreResults(CLOSE_CURRENT_RESULT)",
        "PreparedStatement with two results and a rejected call / BEFORE / getMoreResults(KEEP_CURRENT_RESULT)",
        "PreparedStatement with two results and a rejected call / BEFORE / getMoreResults(CLOSE_ALL_RESULTS)",
        "PreparedStatement with two results and a rejected call / BEFORE / getMoreResults(CLOSE_CURRENT_RESULT) through first.getStatement()",
        "PreparedStatement with two results and a rejected call / BEFORE / getMoreResults(KEEP_CURRENT_RESULT) through first.getStatement()",
        "PreparedStatement with two results and a rejected call / BEFORE / getMoreResults(CLOSE_ALL_RESULTS) through first.getStatement()");

    @Test
    void aTextOfTwoStatementsThatTheDriverRunsAndThenRejectsHandsOutTheCursorOfThatExecution() throws Exception {
        runGroup(Group.TWO_STATEMENTS);
    }

    @Test
    void aServerErrorAfterTheFirstStatementLeavesNothingToContinueOrOnlyARefusedCursor() throws Exception {
        runGroup(Group.SERVER_ERROR);
    }

    @Test
    void theOverloadsOfAPlainStatementThatTheDriverRejectsBeforeItTouchesTheStatementLeaveTheEarlierCursorRefused() throws Exception {
        runGroup(Group.PLAIN_OVERLOADS);
    }

    @Test
    void aPreparedStatementThatRejectsATextOverloadKeepsItsEarlierCursorRefused() throws Exception {
        runGroup(Group.PREPARED_TEXT);
    }

    @Test
    void aFailingBatchWithKeysAndACallableWithAChangedOutTypeAreSafeToo() throws Exception {
        runGroup(Group.BATCH_AND_CALL);
    }

    @Test
    void getMoreResultsReachesTheSecondResultOfTheExecutionAndItsCursorIsRefusedOrRecorded() throws Exception {
        runGroup(Group.TWO_RESULTS);
    }

    @Test
    void theKeysOfAFailedBatchAreANewObjectAndTheEarlierOneIsClosed() throws Exception {
        for (boolean large : new boolean[] {false, true}) {
            try (Connection connection = observed.getConnection()) {
                try (Statement ddl = connection.createStatement()) {
                    ddl.execute("create temp table pr_k(id int generated always as identity, v int unique)");
                }
                int columns;
                try (Statement columnsOf = connection.createStatement(); ResultSet all = columnsOf.executeQuery("select * from pr_k")) {
                    columns = all.getMetaData().getColumnCount();
                }
                connection.setAutoCommit(false);
                try (PreparedStatement statement = connection.prepareStatement("insert into pr_k(v) values (?)", Statement.RETURN_GENERATED_KEYS)) {
                    HeldStatements.record();
                    statement.setInt(1, 1);
                    statement.execute();
                    ResultSet earlier = statement.getGeneratedKeys();
                    assertTrue(earlier.next());
                    statement.setInt(1, 2);
                    statement.addBatch();
                    statement.setInt(1, 2);
                    statement.addBatch();
                    SQLException failure = assertThrows(SQLException.class, large ? statement::executeLargeBatch : statement::executeBatch);
                    assertEquals("23505", failure.getSQLState());
                    assertNull(statement.getResultSet(), "no result set is left");
                    assertTrue(earlier.isClosed(), "the earlier keys are closed by the driver");
                    ResultSet replaced = statement.getGeneratedKeys();
                    assertNotSame(earlier, replaced, "the keys of the failed batch are a new object");
                    assertEquals(columns, replaced.getMetaData().getColumnCount(), "RETURN_GENERATED_KEYS asks for every column of the table");
                    int from = tap.mark();
                    assertFalse(replaced.next(), "no key was generated");
                    assertEquals(List.of(), tap.between(from, tap.mark()).stream().filter(message -> message.type() == 'E').toList());
                }
                HeldStatements.recordedReads();
                connection.rollback();
            }
        }
    }

    /**
     * The failing batch with a real key cursor (TASK-163, Claude review C1; rule 3): the earlier execution is an insert of four rows
     * with its generated keys read in blocks of one, so the keys are an open cursor at a block boundary. The driver closes them when
     * the batch fails (closeForNextExecution), the statement hands out a new empty keys object, and no way back sends an {@code Execute}:
     * the old cursor is closed (or refused by the recorder before the driver is asked), whichever is reached first, for both batch methods.
     */
    @Test
    void aFailedBatchWithKeysClosesTheRealKeyCursorOfTheEarlierExecutionAndNothingContinuesIt() throws Exception {
        for (boolean large : new boolean[] {false, true}) {
            try (Connection connection = observed.getConnection()) {
                try (Statement ddl = connection.createStatement()) {
                    ddl.execute("create temp table pr_kc(id int generated always as identity, v int unique)");
                }
                connection.setAutoCommit(false);
                try (PreparedStatement statement = connection.prepareStatement("insert into pr_kc(v) select g from generate_series(10, 13) g", Statement.RETURN_GENERATED_KEYS)) {
                    statement.setFetchSize(1);
                    statement.execute();
                    ResultSet earlier = statement.getGeneratedKeys();
                    assertTrue(earlier.next(), "the first key of a cursor of four");
                    HeldStatements.record();
                    statement.addBatch();
                    statement.addBatch();
                    SQLException failure = assertThrows(SQLException.class, large ? statement::executeLargeBatch : statement::executeBatch);
                    assertEquals("23505", failure.getSQLState());
                    assertTrue(earlier.isClosed(), "the driver closed the key cursor of the earlier execution");
                    ResultSet replaced = statement.getGeneratedKeys();
                    assertNotSame(earlier, replaced);
                    int from = tap.mark();
                    assertThrows(Exception.class, earlier::next, "a closed or refused cursor cannot be continued");
                    assertFalse(replaced.next(), "the keys of the failed batch hold no row");
                    assertEquals(List.of(), tap.between(from, tap.mark()).stream().filter(message -> message.type() == 'E').toList(),
                        "no way back sends an Execute");
                }
                HeldStatements.recordedReads();
                connection.rollback();
            }
        }
    }

    @Test
    void theComparisonOfAnExecuteWithTheRecordingRefusesAForeignStatementAndAcceptsTheNamedRewriteOnly() {
        WireTap.Message ofCursor = new WireTap.Message('E', CURSOR, 0, "C_1");
        // a recording of another statement does not cover the Execute (the recording of one statement used to pass any Execute)
        assertEquals(List.of(CURSOR), unheld(List.of(ofCursor), List.of("select 1")));
        assertEquals(List.of(), unheld(List.of(ofCursor), List.of("select 1", CURSOR)));
        // each statement of a text with several is compared on its own, whitespace normalised
        assertEquals(List.of(), unheld(List.of(new WireTap.Message('E', " select 1", 0, "C_1")), List.of("select 1;  " + CURSOR)));
        assertEquals(List.of("select 2"), unheld(List.of(new WireTap.Message('E', "select 1; select 2", 0, "C_1")), List.of("select 1")));
        // the rewrite of a call is the one named exception, and only for exactly that recorded text
        WireTap.Message rewritten = new WireTap.Message('E', "select * from pg_temp.pr_call($1)  as result", 0, "C_1");
        assertEquals(List.of(), unheld(List.of(rewritten), List.of(CALL)));
        assertEquals(List.of("select * from pg_temp.pr_call($1) as result"), unheld(List.of(rewritten), List.of("{ ? = call pg_temp.other() }")));
        // the appended RETURNING * of a key request is the second, and again only for exactly that recorded text
        WireTap.Message keyed = new WireTap.Message('E', KEYS_INSERT + " RETURNING *", 0, "C_1");
        assertEquals(List.of(), unheld(List.of(keyed), List.of(KEYS_INSERT)));
        assertEquals(List.of(KEYS_INSERT + " RETURNING *"), unheld(List.of(keyed), List.of("select 1")));
        // an Execute of a portal the tap never saw bound names nothing the recording holds
        assertEquals(List.of(WireTap.UNKNOWN), unheld(List.of(new WireTap.Message('E', WireTap.UNKNOWN, 0, "C_9")), List.of(WireTap.UNKNOWN)));
        // messages that are no Execute are not compared
        assertEquals(List.of(), unheld(List.of(new WireTap.Message('Q', "select 99", 0)), List.of()));
        assertNotNull(HeldStatements.recordedSoFar());
    }
}
