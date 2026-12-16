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
 * TASK-161, F1 on the wire, brought to the width of its class by TASK-162 (F1 and F2 of the Codex report on TASK-161): what the
 * recorder refuses is proved by what PostgreSQL receives, for every way a rejected or failed execution can leave results, in every
 * state of the recording, for every way the statement hands a result out again and for both moves that continue a cursor.
 *
 * <p><strong>The class, enumerated.</strong> An execution the driver does not take is one of: rejected before the driver touches the
 * statement (the earlier results stay: {@code executeQuery(String)} of a prepared statement 42809, a column index list of a plain
 * statement 0A000, an invalid key flag 22023), run and then thrown (two results for {@code executeQuery} 0100E, a callable
 * statement whose OUT type does not match 42821, {@code executeUpdate} and {@code executeLargeUpdate} of a text that returns rows),
 * run with a server error after
 * the first statement (22012), a failing batch with keys (23505, {@code executeBatch} and {@code executeLargeBatch}), or taken (a
 * name list that runs the execution path). Each is a {@link Case}, 22 in all. The recording is in one of four states relative to
 * the steps of a case ({@link Phase}): the earlier execution ran before the recording and the call that leaves results behind runs
 * under it (BEFORE), both ran before the recording (UNRECORDED), both run under the running recording (SAME), or the recording
 * they ran under is over and a later one runs (LATER). A phase that would repeat the steps of another for a case does not exist for it
 * (a case without an earlier execution has no BEFORE; a case without a rejected call has no BEFORE either, UNRECORDED is it): 81
 * phases in all, 1701 cells. The ways are the seven of {@link #WAYS}; the moves are three: {@code next} and
 * {@code isLast}, each from a fresh cursor at its block boundary (the first row is consumed, so the next move must send an
 * {@code Execute}), and {@code isLast} without that first row. The third is there because a refused first move hides the second:
 * where the way hands out a result at row 0 the consuming {@code next} is refused before {@code isLast} is reached, so only the
 * direct {@code isLast} attributes its refusal to {@code isLast} (without it, removing {@code isLast} from the refused methods
 * leaves every cell green).
 *
 * <p><strong>What a cell proves.</strong> Every cell has an expected outcome (the strings of {@link Case}, one letter per way) and is
 * read from the tap in the window of that move only; the recording is read per move with {@link HeldStatements#recordedSoFar()} and
 * never cleared by the check:
 * <ul>
 *   <li>{@code R}, refused: the way hands out a result set, the move throws the refusal of the recorder and <em>no</em>
 *       {@code Execute} is on the wire;</li>
 *   <li>{@code r}, readable: the move returns the second row (value 2) and at least one {@code Execute} was sent;</li>
 *   <li>{@code s}, readable, a result of one row ({@code select 1}): the move reads the end of it, with an {@code Execute};</li>
 *   <li>{@code e}, empty keys: a result with no row, nothing on the wire;</li>
 *   <li>{@code n}, no result set; {@code x}, the driver closed it (55000), nothing on the wire.</li>
 * </ul>
 * In every cell, whatever the letter, each statement of each {@code Execute} is compared with the recording: it must be one of its
 * statements (whitespace normalised, the one rewrite the driver makes of a call named in {@link #REWRITES}), so a statement that no
 * recording holds fails the cell and a readable cell is no accepted-by-count.
 */
class HeldStatementsRejectionOnTheWireTest {
    private static final String CURSOR = "select g from generate_series(1, 4) g";
    private static final String CALL = "{ ? = call pg_temp.pr_call() }";
    /** The text the driver sends for a call: its own rewrite, named here as the one exception of the comparison. */
    private static final Map<String, String> REWRITES = Map.of(CALL, "select * from pg_temp.pr_call($1) as result");
    private static final String REFUSAL = "refused while the statements are recorded";
    private static WireTap tap;
    private static DataSource observed;

    @BeforeAll
    static void connect() throws Exception {
        tap = WireTap.to(TestDatabase.createEmptyDatabase());
        observed = (DataSource) new HeldStatements().postProcessAfterInitialization(
            new DriverManagerDataSource(tap.url(), TestDatabase.username(), TestDatabase.password()), "dataSource");
    }

    @AfterAll
    static void close() throws Exception {
        HeldStatements.recordedReads();
        tap.close();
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

    private record Subject(Statement statement, ResultSet first) {
    }

    private interface Setup {
        Subject run(Connection connection, Phase phase) throws Exception;
    }

    private interface Way {
        ResultSet get(Subject subject) throws Exception;
    }

    /** The seven ways a statement hands a result out again, in the order of the letters of an expectation. */
    private static final Map<String, Way> WAYS = new LinkedHashMap<>();

    static {
        WAYS.put("getResultSet", subject -> subject.statement().getResultSet());
        WAYS.put("getGeneratedKeys", subject -> subject.statement().getGeneratedKeys());
        WAYS.put("the first result set", Subject::first);
        WAYS.put("first.getStatement().getResultSet", subject -> subject.first() == null ? null : subject.first().getStatement().getResultSet());
        WAYS.put("getMoreResults()", subject -> {
            subject.statement().getMoreResults();
            return subject.statement().getResultSet();
        });
        WAYS.put("getMoreResults(CLOSE_CURRENT_RESULT)", subject -> {
            subject.statement().getMoreResults(Statement.CLOSE_CURRENT_RESULT);
            return subject.statement().getResultSet();
        });
        WAYS.put("getMoreResults(KEEP_CURRENT_RESULT)", subject -> {
            subject.statement().getMoreResults(Statement.KEEP_CURRENT_RESULT);
            return subject.statement().getResultSet();
        });
    }

    /**
     * A way to leave results behind, the SQL state its call fails with (null: it is taken), what to prepare once, and the expected
     * letters per phase. A phase whose expectation is null does not exist for the case: where the case has no earlier execution,
     * BEFORE would run exactly the steps of UNRECORDED or SAME again.
     */
    private record Case(String name, String state, List<String> prepare, Setup setup, String before, String unrecorded, String same, String later) {
        String expected(Phase phase) {
            return switch (phase) {
                case BEFORE -> before;
                case UNRECORDED -> unrecorded;
                case SAME -> same;
                case LATER -> later;
            };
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
            failing("0100E", () -> statement.executeQuery(CURSOR + "; select 1"));
            recordAt(phase, 2);
            afterwards(phase);
            return new Subject(statement, null);
        }, null, "RRnnRRR", "rennsss", "RRnnRRR"));
        cases.add(new Case("PreparedStatement.executeQuery() with two statements", "0100E", List.of(), (connection, phase) -> {
            PreparedStatement statement = connection.prepareStatement(CURSOR + "; select 1");
            recordAt(phase, 0);
            statement.execute();
            statement.setFetchSize(1);
            recordAt(phase, 1);
            failing("0100E", statement::executeQuery);
            recordAt(phase, 2);
            afterwards(phase);
            return new Subject(statement, null);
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
            recordAt(phase, 2);
            afterwards(phase);
            return new Subject(statement, null);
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
                recordAt(phase, 2);
                afterwards(phase);
                return new Subject(statement, first);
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
                    recordAt(phase, 2);
                    afterwards(phase);
                    return new Subject(statement, null);
                }, null, "RRnnnnn", "eennnnn", "RRnnnnn"));
        }
        // rejected before the driver touches the statement: the earlier cursor stays, the call leaves no new one
        for (String call : List.of("execute", "executeUpdate", "executeLargeUpdate")) {
            cases.add(overload("Statement." + call + "(sql, int[])", call, "0A000", "select 1", new int[] {1}, "RRRRnnn", "RRRRnnn", "rerrnnn", "RRRRnnn"));
            cases.add(overload("Statement." + call + "(sql, String[])", call, "?", "select 1", new String[] {"g"}, "sexxnnn", "RRxxnnn", "sexxnnn", "RRxxnnn"));
            cases.add(overload("Statement." + call + "(sql, 99)", call, "22023", "select 1", 99, "RRRRnnn", "RRRRnnn", "rerrnnn", "RRRRnnn"));
        }
        cases.add(new Case("PreparedStatement.executeQuery(String)", "42809", List.of(), (connection, phase) -> {
            PreparedStatement statement = connection.prepareStatement(CURSOR);
            statement.setFetchSize(1);
            recordAt(phase, 0);
            ResultSet first = statement.executeQuery();
            recordAt(phase, 1);
            failing("42809", () -> statement.executeQuery("select 1"));
            recordAt(phase, 2);
            afterwards(phase);
            return new Subject(statement, first);
        }, "RRRRnnn", "RRRRnnn", "rerrnnn", "RRRRnnn"));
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
                    recordAt(phase, 2);
                    afterwards(phase);
                    return new Subject(statement, null);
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
                recordAt(phase, 2);
                afterwards(phase);
                return new Subject(statement, null);
            }, "rennnnn", "RRnnnnn", "rennnnn", "RRnnnnn"));
        // getMoreResults reaches a second result of the same execution (a cursor of its own)
        cases.add(new Case("PreparedStatement with two results", null, List.of(), (connection, phase) -> {
            PreparedStatement statement = connection.prepareStatement("select 1; " + CURSOR);
            statement.setFetchSize(1);
            recordAt(phase, 0);
            statement.execute();
            recordAt(phase, 1);
            recordAt(phase, 2);
            afterwards(phase);
            return new Subject(statement, null);
        }, null, "RRnnRRR", "sennrrr", "RRnnRRR"));
        cases.add(new Case("PreparedStatement with two results and a rejected call", "42809", List.of(), (connection, phase) -> {
            PreparedStatement statement = connection.prepareStatement("select 1; " + CURSOR);
            statement.setFetchSize(1);
            recordAt(phase, 0);
            statement.execute();
            recordAt(phase, 1);
            failing("42809", () -> statement.executeQuery("select 1"));
            recordAt(phase, 2);
            afterwards(phase);
            return new Subject(statement, null);
        }, "RRnnRRR", "RRnnRRR", "sennrrr", "RRnnRRR"));
        // getMoreResults(KEEP_CURRENT_RESULT) keeps the first result open: it is a way of its own, and its cursor is moved too
        cases.add(new Case("Statement with two results and the first kept", null, List.of(), (connection, phase) -> {
            Statement statement = connection.createStatement();
            statement.setFetchSize(1);
            recordAt(phase, 0);
            statement.execute(CURSOR + "; select 2");
            ResultSet first = statement.getResultSet();
            recordAt(phase, 1);
            recordAt(phase, 2);
            afterwards(phase);
            return new Subject(statement, first);
        }, null, "RRRRRRR", "rerrsss", "RRRRRRR"));
        return cases;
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
            recordAt(phase, 2);
            afterwards(phase);
            return new Subject(statement, first);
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

    /** One cell: the way, the move, from a fresh cursor at its block boundary; the letter of what happened, and every Execute held by the recording. */
    private static String observe(Subject subject, Way way, String move, List<String> problems, String label) throws Exception {
        boolean direct = move.equals("isLast without the first row");
        ResultSet rows;
        try {
            rows = way.get(subject);
        } catch (SQLException ended) {
            if ("55000".equals(ended.getSQLState())) {
                return "x";
            }
            throw ended;
        }
        if (rows == null) {
            return "n";
        }
        int from = tap.mark();
        List<String> heldBefore = HeldStatements.recordedSoFar();
        boolean runningBefore = HeldStatements.isRecording();
        String letter;
        try {
            if (direct) {
                // no first row consumed: nothing but the move itself can be refused, so a refusal of isLast is attributed to isLast
                letter = "direct:" + rows.isLast();
            } else {
                if (rows.getRow() == 0) {
                    rows.next();
                }
                if (move.equals("next")) {
                    boolean more = rows.next();
                    letter = more ? "next:" + rows.getInt(1) : "next:end";
                } else {
                    letter = "isLast:" + rows.isLast();
                }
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
        List<WireTap.Message> window = tap.between(from, tap.mark());
        long executes = window.stream().filter(message -> message.type() == 'E').count();
        List<String> foreign = unheld(window, HeldStatements.recordedSoFar());
        if (!HeldStatements.recordedSoFar().equals(heldBefore) || HeldStatements.isRecording() != runningBefore) {
            problems.add(label + ": the move or its check changed the recording: " + heldBefore + " -> " + HeldStatements.recordedSoFar());
        }
        if (!foreign.isEmpty()) {
            problems.add(label + ": an Execute that the recording does not hold: " + foreign + " (recorded " + HeldStatements.recordedSoFar() + ")");
        }
        switch (letter) {
            case "R", "x" -> {
                if (executes != 0) {
                    problems.add(label + ": " + letter + " but " + executes + " Execute on the wire: " + window);
                }
                return letter;
            }
            case "direct:true", "direct:false" -> {
                return "o";
            }
            case "next:2", "isLast:false" -> {
                // a cursor that goes on, or an empty result (no Execute)
                return executes > 0 ? "r" : "e";
            }
            case "next:end", "isLast:true" -> {
                return executes > 0 ? "s" : "e";
            }
            default -> {
                problems.add(label + ": unexpected outcome " + letter);
                return "?";
            }
        }
    }

    private static void runCases(List<Case> chosen) throws Exception {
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
                        StringBuilder got = new StringBuilder();
                        for (String move : List.of("next", "isLast", "isLast without the first row")) {
                            String label = current.name() + " / " + phase + " / " + way.getKey() + " / " + move;
                            HeldStatements.recordedReads();
                            Subject subject = current.setup().run(connection, phase);
                            String letter = observe(subject, way.getValue(), move, problems, label);
                            cells++;
                            got.append(letter);
                            HeldStatements.recordedReads();
                            connection.rollback();
                        }
                        char want = expected.length() > index ? expected.charAt(index) : '!';
                        // the direct isLast says only whether the move is refused (R), whatever else the result holds
                        // (a result the driver closed: the recorder refuses isLast by its name before the driver says the result is closed, so x or R)
                        String direct = want == 'x' ? "xR" : want == 'R' || want == 'n' ? "" + want : "o";
                        boolean fine = got.length() == 3 && got.charAt(0) == want && got.charAt(1) == want && direct.indexOf(got.charAt(2)) >= 0;
                        if (!fine) {
                            problems.add(current.name() + " / " + phase + " / " + way.getKey() + ": expected " + want + want + "[" + direct
                                + "] for next, isLast and the direct isLast, got " + got);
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
    }

    @Test
    void aTextOfTwoStatementsThatTheDriverRunsAndThenRejectsHandsOutTheCursorOfThatExecution() throws Exception {
        runCases(cases().stream().filter(one -> one.name().contains("two statements") || one.name().contains("returns rows")).toList());
    }

    @Test
    void aServerErrorAfterTheFirstStatementLeavesNothingToContinueOrOnlyARefusedCursor() throws Exception {
        runCases(cases().stream().filter(one -> one.name().contains("server error")).toList());
    }

    @Test
    void theOverloadsOfAPlainStatementThatTheDriverRejectsBeforeItTouchesTheStatementLeaveTheEarlierCursorRefused() throws Exception {
        runCases(cases().stream().filter(one -> one.name().startsWith("Statement.execute") && !one.name().contains("two statements")
            && !one.name().contains("returns rows") && !one.name().contains("server error")).toList());
    }

    @Test
    void aPreparedStatementThatRejectsATextOverloadKeepsItsEarlierCursorRefused() throws Exception {
        runCases(cases().stream().filter(one -> one.name().equals("PreparedStatement.executeQuery(String)")).toList());
    }

    @Test
    void aFailingBatchWithKeysAndACallableWithAChangedOutTypeAreSafeToo() throws Exception {
        runCases(cases().stream().filter(one -> one.name().contains("Batch") || one.name().startsWith("CallableStatement")).toList());
    }

    @Test
    void getMoreResultsReachesTheSecondResultOfTheExecutionAndItsCursorIsRefusedOrRecorded() throws Exception {
        runCases(cases().stream().filter(one -> one.name().contains("two results")).toList());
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
        // an Execute of a portal the tap never saw bound names nothing the recording holds
        assertEquals(List.of(WireTap.UNKNOWN), unheld(List.of(new WireTap.Message('E', WireTap.UNKNOWN, 0, "C_9")), List.of(WireTap.UNKNOWN)));
        // messages that are no Execute are not compared
        assertEquals(List.of(), unheld(List.of(new WireTap.Message('Q', "select 99", 0)), List.of()));
        assertNotNull(HeldStatements.recordedSoFar());
    }
}
