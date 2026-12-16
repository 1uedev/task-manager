package taskmanager.assist;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import taskmanager.TestDatabase;

/**
 * TASK-160, F2 (Codex report on TASK-159): PostgreSQL reads two string literals as one when only white space with a line break (and
 * line comments) stands between them ({@code quotecontinue} in scan.l). A reader that ended a literal at its first closing quote
 * saw {@code U&"pg!005fnotify" UESCAPE '!'<line break>''} followed by {@code (} as a name, an empty literal and a parenthesis: no
 * call, no write, no unknown form, while the server resolves the escape character to {@code !} and calls {@code pg_notify}.
 *
 * <p>The class is built from the rule of the scanner and from the server, not from the one statement of the report:
 * <ul>
 *   <li>the separating text: every sequence of up to four parts out of space, tab, form feed, vertical tab, line feed, carriage
 *       return, a line comment ended by a line feed, by a carriage return and by nothing, and a block comment (11111 texts); the
 *       server decides for each whether {@code 'a' <text> 'b'} is the literal {@code ab}, and {@link ReadsSql#continuation} must
 *       say the same, never more and never less;</li>
 *   <li>every kind of literal that continues (plain, {@code E}, {@code B}, {@code X}, {@code N}, {@code U&}), with the backslash rule
 *       of an {@code E} piece kept in its continuation and not inherited by a plain one;</li>
 *   <li>the escape character of a {@code U&} name given by a literal in pieces: both orders, three pieces, empty pieces, with
 *       every shape of the separating text that matters (line feed, carriage return, both, blanks, comments), in three places of a
 *       call; the server resolves each to the function and the reading names the same function;</li>
 *   <li>the values the server refuses (two characters, a quote, a space, a hex digit, nothing), also written in pieces: refused by
 *       the reading with a named form;</li>
 *   <li>the check against the plan for the system functions that write ({@code pg_notify}, {@code nextval}, {@code setval},
 *       {@code lo_creat}): a view the text does not show is reported by the plan, a spelling the reading resolves needs no report.</li>
 * </ul>
 */
class ReadsContinuedLiteralsTest {
    private static final String SCHEMA = "rr_cont";
    private static Connection connection;

    @BeforeAll
    static void create() throws Exception {
        connection = DriverManager.getConnection(TestDatabase.createEmptyDatabase(), TestDatabase.username(), TestDatabase.password());
        connection.setAutoCommit(true);
        try (Statement statement = connection.createStatement()) {
            statement.execute("create schema " + SCHEMA);
            statement.execute("create table " + SCHEMA + ".t1 (id int primary key, x int, s text)");
            statement.execute("create sequence " + SCHEMA + ".rr_seq");
            statement.execute("set search_path to " + SCHEMA);
            statement.execute("do $$ begin execute format('alter database %I set search_path to " + SCHEMA + "', current_database()); end $$");
            statement.execute("create function " + SCHEMA + ".run(q text) returns text language plpgsql as $$declare r text; begin execute q into r; return r; end$$");
            statement.execute("create function " + SCHEMA + ".app_write() returns text language plpgsql volatile as $$begin return 'marker'; end$$");
            statement.execute("create view " + SCHEMA + ".v_notify as select pg_notify('c', 'p')::text as n");
            statement.execute("create view " + SCHEMA + ".v_next as select nextval('" + SCHEMA + ".rr_seq') as n");
            statement.execute("create view " + SCHEMA + ".v_set as select setval('" + SCHEMA + ".rr_seq', 1) as n");
            statement.execute("create view " + SCHEMA + ".v_lo as select lo_creat(-1) as n");
            statement.execute("create view " + SCHEMA + ".v_plain as select now() as n");
            statement.execute("create view " + SCHEMA + ".v_random as select random() as n");
            // TASK-161, F4: a stable function of the application that carries the plain name of a volatile one of the system
            statement.execute("create function " + SCHEMA + ".random() returns double precision language sql stable as 'select 0.5::double precision'");
            statement.execute("create view " + SCHEMA + ".v_xml as select query_to_xml('select 1', true, true, '')::text as n");
            statement.execute("create view " + SCHEMA + ".v_config as select set_config('application_name', 'x', true) as n");
        }
        boolean verticalTab = verticalTabIsWhiteSpace();
        CONTINUING = ALL_CONTINUING.stream().filter(shape -> usable(shape, verticalTab)).toList();
        assertEquals(verticalTab ? ALL_CONTINUING.size() : 17, CONTINUING.size(), "separating texts for the tests: " + CONTINUING.size());
        for (String shape : CONTINUING) {
            assertEquals("ab", server("select 'a'" + shape + "'b'"), "the server continues a literal for " + escaped(shape));
        }
    }

    @AfterAll
    static void close() throws Exception {
        connection.close();
    }

    private static org.springframework.jdbc.core.JdbcTemplate jdbc() {
        return new org.springframework.jdbc.core.JdbcTemplate(new org.springframework.jdbc.datasource.SingleConnectionDataSource(connection, true));
    }

    private static List<HeldStatements.Read> recorded(String sql) {
        return List.of(new HeldStatements.Read(sql, "repeatable read", "1"));
    }

    /**
     * What the server answers for a statement that returns one text: the value, or {@code null} for a syntax error (nothing else is
     * tolerated). The text is handed over as a <em>value</em> and run by the server itself ({@code execute} in PL/pgSQL), so only the
     * scanner of the server reads it: the driver reads the text of a statement it is given too, and reads an {@code E} literal's
     * continuation wrongly (it refuses {@code E'a'<line break>'\''} as unterminated), which would be the driver's rule and not the
     * server's.
     */
    private static String server(String sql) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("select " + SCHEMA + ".run(?)")) {
            statement.setString(1, sql);
            try (ResultSet row = statement.executeQuery()) {
                row.next();
                return row.getString(1);
            }
        } catch (SQLException refused) {
            if (!"42601".equals(refused.getSQLState())) {
                throw refused;
            }
            return null;
        }
    }

    // ------------------------------------------------------------------------------------------------------ the separating text

    /**
     * Whether the server takes the vertical tab as white space: PostgreSQL 18 does (the version of the tests in the CI), PostgreSQL 16
     * does not. The reading follows 18; where the server is older, the shapes with a vertical tab are left out, so the class is the
     * same one the server decides for.
     */
    private static boolean verticalTabIsWhiteSpace() throws SQLException {
        return "2".equals(server("select 1\u000b+ 1"));
    }

    private static boolean usable(String shape, boolean verticalTab) {
        return verticalTab || shape.indexOf('\u000b') < 0;
    }

    private static final List<String> PARTS = List.of(" ", "\t", "\f", "\u000b", "\n", "\r", "-- c\n", "-- c\r", "-- c", "/*c*/");

    private static List<String> shapes(int longest) {
        List<String> all = new ArrayList<>();
        all.add("");
        List<String> layer = List.of("");
        for (int length = 1; length <= longest; length++) {
            List<String> next = new ArrayList<>();
            for (String shape : layer) {
                for (String part : PARTS) {
                    next.add(shape + part);
                }
            }
            all.addAll(next);
            layer = next;
        }
        return all;
    }

    /**
     * The server decides, for every separating text of up to four parts, whether {@code 'a'<text>'b'} is one literal; the reading
     * says the same. A text the server accepts as a continuation must end behind the opening quote of the second piece, a text it
     * does not accept (no line break, a block comment, a vertical tab before the line break, a comment that runs to the end of the
     * line and swallows the second piece) must give {@code -1}.
     */
    @Test
    void theReadingContinuesALiteralForExactlyTheSeparatingTextsTheServerContinuesItFor() throws Exception {
        boolean verticalTab = verticalTabIsWhiteSpace();
        int continued = 0;
        int separate = 0;
        List<String> mismatches = new ArrayList<>();
        for (String shape : shapes(4)) {
            if (!usable(shape, verticalTab)) {
                continue;
            }
            String literals = "'a'" + shape + "'b'";
            String value = server("select " + literals);
            boolean serverContinues = "ab".equals(value);
            int expected = serverContinues ? 3 + shape.length() + 1 : -1;
            int read = ReadsSql.continuation(literals, 3);
            if (read != expected) {
                mismatches.add(escaped(shape) + ": server " + (value == null ? "refuses" : "answers " + value) + ", reading " + read + " instead of " + expected);
            }
            if (serverContinues) {
                continued++;
            } else {
                separate++;
            }
        }
        assertEquals(List.of(), mismatches, mismatches.size() + " mismatches, first: " + (mismatches.isEmpty() ? "" : mismatches.getFirst()));
        assertTrue(continued > 1000, "separating texts the server continues for: " + continued);
        assertTrue(separate > 1000, "separating texts the server does not continue for: " + separate);
    }

    private static String escaped(String text) {
        return text.replace("\n", "\\n").replace("\r", "\\r").replace("\t", "\\t").replace("\f", "\\f").replace("\u000b", "\\v");
    }

    /** Separating texts that continue a literal, for the tests that need a few instead of the whole class. */
    private static final List<String> ALL_CONTINUING = List.of("\n", "\r", "\r\n", "\n\r", " \n", "\n ", " \t\f\n", "\n\t\f\u000b ", "\f\n\f", "-- c\n",
        " -- c\r", "\n-- c\n", "\n-- c\r\n  -- d\n", "-- c\n-- d\n", "--\n", "\t-- c\r\n", "\n\n\n", "\r\r", "\n\u000b",
        " \u000b\n", "\u000b-- c\n", "\n\u000b\n");

    /** The separating texts of {@link #ALL_CONTINUING} the server this runs on continues a literal for. */
    private static List<String> CONTINUING;

    // ------------------------------------------------------------------------------------------------------ every kind of literal

    @Test
    void everyKindOfLiteralThatContinuesIsOneTokenAndTheBackslashRuleOfItsPiecesIsTheOneOfItsKind() throws Exception {
        Set<String> expected = ReadsSql.analyze("select 1 from " + SCHEMA + ".t1").tables();
        String[][] kinds = { { "", "a", "b" }, { "E", "a", "b" }, { "e", "a", "b" }, { "B", "1", "0" }, { "X", "1f", "2a" }, { "N", "a", "b" }, { "U&", "a", "b" } };
        int checked = 0;
        for (String[] kind : kinds) {
            for (String shape : CONTINUING) {
                String sql = "select " + kind[0] + "'" + kind[1] + "'" + shape + "'" + kind[2] + "' from " + SCHEMA + ".t1";
                assertNotNull(server(sql.replace("from " + SCHEMA + ".t1", "")), "the server accepts " + escaped(sql));
                assertEquals(expected, ReadsSql.analyze(sql).tables(), escaped(sql));
                checked++;
            }
        }
        // A backslash escapes the quote in the pieces of an E literal, and only there: the second piece of each statement is valid
        // for the server in its own kind, and the reading must end the literal where the server ends it.
        for (String shape : CONTINUING) {
            String escapedPiece = "select E'a'" + shape + "'\\'' from " + SCHEMA + ".t1";
            assertNotNull(server(escapedPiece.replace("from " + SCHEMA + ".t1", "")), "the server accepts " + escaped(escapedPiece));
            assertEquals(expected, ReadsSql.analyze(escapedPiece).tables(), escaped(escapedPiece));
            String plainPiece = "select 'a'" + shape + "'\\' from " + SCHEMA + ".t1";
            assertNotNull(server(plainPiece.replace("from " + SCHEMA + ".t1", "")), "the server accepts " + escaped(plainPiece));
            assertEquals(expected, ReadsSql.analyze(plainPiece).tables(), escaped(plainPiece));
            // A U& literal has no backslash escape of the first stage either (the escape character of its second stage is another one
            // here): the piece ends at its quote, and what follows it is read as code.
            String unicodePiece = "select U&'a'" + shape + "'\\' UESCAPE '!' from " + SCHEMA + ".t1";
            assertNotNull(server(unicodePiece.replace("from " + SCHEMA + ".t1", "")), "the server accepts " + escaped(unicodePiece));
            assertEquals(expected, ReadsSql.analyze(unicodePiece).tables(), escaped(unicodePiece));
            checked += 3;
        }
        assertEquals(7 * CONTINUING.size() + 3 * CONTINUING.size(), checked);
    }

    /**
     * TASK-160, separate review H1: a doubled quote is one quote of the literal in a plain, an E, an N and a U& string, and in a B and
     * an X string it is not (the scanner has no {@code xqdouble} there): the first quote ends the literal and the next one starts a
     * literal of its own, which no statement of the server accepts after a bit or hex literal. The reading counts the literals the
     * way the scanner does, so the same text is one literal where the server accepts it as one and two where the server has two tokens.
     */
    @Test
    void aDoubledQuoteIsOneQuoteInEveryKindOfStringButBAndXWhereTheFirstQuoteEndsTheLiteral() throws Exception {
        String[][] kinds = { { "", "a", "b", "1" }, { "E", "a", "b", "1" }, { "N", "a", "b", "1" }, { "U&", "a", "b", "1" }, { "B", "1", "0", "2" }, { "X", "1f", "2a", "2" } };
        for (String[] kind : kinds) {
            String sql = "select " + kind[0] + "'" + kind[1] + "''" + kind[2] + "'";
            boolean oneLiteral = server(sql) != null;
            assertEquals(Long.parseLong(kind[3]), ReadsSql.literals(sql), escaped(sql) + (oneLiteral ? " (the server accepts it)" : " (the server refuses it)"));
            assertEquals("1".equals(kind[3]), oneLiteral, escaped(sql));
        }
        // the continuation joins the pieces of a B and an X string, as before, and the quote of a piece is no doubled quote
        assertEquals(1, ReadsSql.literals("select B'1'\n'0'"));
        assertEquals(1, ReadsSql.literals("select X'1f'\n'2a'"));
        // a doubled quote at the end of a plain string is the quote itself, the string goes on
        assertEquals(1, ReadsSql.literals("select 'a'''"));
        assertEquals(2, ReadsSql.literals("select B'1'''"));
    }

    // ------------------------------------------------------------------------------------------------------ the escape character in pieces

    /** The pieces whose concatenation is the one character {@code !}, in every order and with empty pieces. */
    private static final List<List<String>> ESCAPE_IN_PIECES = List.of(List.of("!", ""), List.of("", "!"), List.of("", "", "!"), List.of("!", "", ""),
        List.of("", "!", ""));

    private static String uescape(String name, List<String> pieces, String shape) {
        StringBuilder out = new StringBuilder("U&\"" + name + "\" UESCAPE ");
        for (int i = 0; i < pieces.size(); i++) {
            out.append(i == 0 ? "" : shape).append("'").append(pieces.get(i)).append("'");
        }
        return out.toString();
    }

    private static final List<String> PLACES = List.of("select {f}()", "select * from {f}() as w(n)", "select 1 where {f}() is not null");

    @Test
    void aEscapeCharacterWrittenInPiecesIsTheOneTheServerResolvesInEveryOrderEveryShapeAndEveryPlace() throws Exception {
        List<String> mismatches = new ArrayList<>();
        int checked = 0;
        for (List<String> pieces : ESCAPE_IN_PIECES) {
            for (String shape : CONTINUING) {
                String spelling = uescape("app!005fwrite", pieces, shape);
                // The server resolves the spelling to the function: the marker it answers is the one of the function.
                String value = server("select " + spelling + "()");
                if (!"marker".equals(value)) {
                    mismatches.add(escaped(spelling) + " is answered with " + value + " by the server");
                    continue;
                }
                for (String place : PLACES) {
                    String sql = place.replace("{f}", spelling);
                    checked++;
                    ReadsSql.Analysis analysis = ReadsSql.safely(sql);
                    if (analysis.unknown() != null || !analysis.calls().contains("app_write")) {
                        mismatches.add("the reading names " + analysis.calls() + " (" + analysis.unknown() + "), not app_write :: " + escaped(sql));
                        continue;
                    }
                    List<String> failures = ReadsReport.againstThePlanner("pieces", recorded(sql), jdbc());
                    if (failures.size() != 1 || !failures.getFirst().contains(SCHEMA + ".app_write") || !failures.getFirst().contains("volatile function")) {
                        mismatches.add("the check reports " + failures + " :: " + escaped(sql));
                    }
                }
            }
        }
        assertEquals(List.of(), mismatches, mismatches.size() + " mismatches, first: " + (mismatches.isEmpty() ? "" : mismatches.getFirst()));
        assertEquals(ESCAPE_IN_PIECES.size() * CONTINUING.size() * PLACES.size(), checked);
    }

    /** The statement of the report: a system function that writes, called through a continued escape literal, in both orders. */
    @Test
    void aSystemFunctionThatWritesIsSeenAsAWriteThroughAContinuedEscapeLiteralInBothOrders() throws Exception {
        for (List<String> pieces : ESCAPE_IN_PIECES) {
            for (String shape : CONTINUING) {
                String sql = "select " + uescape("pg!005fnotify", pieces, shape) + "('c', 'p')";
                ReadsSql.Analysis analysis = ReadsSql.safely(sql);
                assertEquals(null, analysis.unknown(), escaped(sql));
                assertTrue(analysis.calls().contains("pg_notify"), escaped(sql) + " names " + analysis.calls());
                assertTrue(analysis.writes(), "a notify is a write: " + escaped(sql));
                assertEquals(List.of(), ReadsReport.againstThePlanner("notify", recorded(sql), jdbc()), escaped(sql));
            }
        }
    }

    /** What the server refuses as an escape character is refused by the reading with a named form, also when it is written in pieces. */
    @Test
    void anEscapeValueTheServerRefusesIsRefusedVisiblyAlsoWhenWrittenInPieces() throws Exception {
        List<String> tails = List.of("'!'\n'!'", "'!!'\n''", "''''\n''", "''\n''", "' '\n''", "'a'\n''", "'+'\n''", "''\n'ab'", "'!'\n'' \n'!'", "'\"'\n''", "'\t'\n''");
        for (String tail : tails) {
            String sql = "select U&\"app!005fwrite\" UESCAPE " + tail + " ()";
            assertEquals(null, server(sql), "the server refuses " + escaped(sql));
            ReadsSql.Analysis analysis = ReadsSql.safely(sql);
            assertNotNull(analysis.unknown(), "the reading refuses " + escaped(sql));
            List<String> failures = ReadsReport.againstThePlanner("refused", recorded(sql), jdbc());
            assertEquals(1, failures.size(), failures.toString());
            assertTrue(failures.getFirst().contains("the reading cannot classify the statement"), failures.getFirst());
        }
    }

    // ------------------------------------------------------------------------------------------------------ the check against the plan

    /**
     * The plan names a volatile function of the system schemas inside a view, which the text of the statement does not show: the
     * check against the plan reports it, for every function the server calls volatile (the check of application functions leaves the
     * system schemas out, so it did not). The class is the one of the catalog (<code>pg_proc.provolatile</code>), tried here with the
     * five that write data or state and two others, and not a list of the reading.
     */
    @Test
    void thePlanCheckNamesEveryVolatileSystemFunctionInsideAViewTheTextDoesNotShow() {
        // the ones with a data side effect of the reader's list, and others of the class the server calls volatile
        for (String[] view : new String[][] { { "v_notify", "pg_notify" }, { "v_next", "nextval" }, { "v_set", "setval" }, { "v_lo", "lo_creat" },
            { "v_random", "random" }, { "v_xml", "query_to_xml" }, { "v_config", "set_config" } }) {
            String sql = "select * from " + SCHEMA + "." + view[0];
            ReadsSql.Analysis analysis = ReadsSql.analyze(sql);
            assertTrue(!analysis.writes() && analysis.calls().isEmpty(), "the text shows no call: " + sql);
            List<String> failures = ReadsReport.againstThePlanner("views", recorded(sql), jdbc());
            assertEquals(1, failures.size(), view[1] + ": " + failures);
            assertTrue(failures.getFirst().contains("volatile system function") && failures.getFirst().contains(view[1])
                && failures.getFirst().contains("does not name"), failures.getFirst());
        }
        // a stable function of the system is none, and a volatile one the text names itself is named by the reading
        assertEquals(List.of(), ReadsReport.againstThePlanner("views", recorded("select * from " + SCHEMA + ".v_plain"), jdbc()), "a view of a stable function");
        assertEquals(List.of(), ReadsReport.againstThePlanner("named", recorded("select random()"), jdbc()), "a volatile function the text names");
        assertEquals(List.of(), ReadsReport.againstThePlanner("named", recorded("select set_config('application_name', 'x', true)"), jdbc()), "a volatile function the text names");
    }

    /**
     * The named limit of the plan check (TASK-161, F4): it compares the functions of the plan with those of the reading by their
     * plain name. A stable function of the application with the plain name of a volatile one of the system, named in the text next
     * to a view that calls the system function, hides it. The plan does not show both as {@code random} (TASK-162, H2): it shows the
     * stable function of the application as the constant {@code '0.5'::double precision} and the system function behind the view as
     * {@code random()}. The collision comes from the two names that are compared: the reading of the text names the plain name
     * {@code random} (the call of the application function), the plan shows the name {@code random} (the system function), and the
     * comparison by plain name takes the plan's call for one the text already named. The check is then silent. The test pins the plan
     * text it rests on and that state, so the limit stays a stated one (and a later fix has to change this test and the README with
     * it); the same view alone is still reported, which is the proof that the view and the report themselves work.
     */
    @Test
    void aStableApplicationFunctionWithTheNameOfAVolatileSystemFunctionHidesItFromThePlanCheckWhichIsANamedLimit() {
        String alone = "select * from " + SCHEMA + ".v_random";
        assertEquals(1, ReadsReport.againstThePlanner("limit", recorded(alone), jdbc()).size(), "the view alone is reported");
        String hidden = "select " + SCHEMA + ".random(), * from " + SCHEMA + ".v_random";
        assertTrue(ReadsSql.analyze(hidden).calls().contains("random"), "the reading names the plain name random");
        String plan = String.join("\n", jdbc().queryForList("explain (verbose, costs off) " + hidden, String.class));
        assertTrue(plan.contains("'0.5'::double precision"), "the plan shows the stable function of the application as a constant: " + plan);
        assertTrue(plan.contains("random()"), "the plan shows the system function behind the view by its name: " + plan);
        assertEquals(List.of(), ReadsReport.againstThePlanner("limit", recorded(hidden), jdbc()),
            "named limit: the plain name of the application function covers the system function behind the view");
    }

    /**
     * The vertical tab is white space of the scanner from PostgreSQL 18 on ({@code non_newline_space [ \t\f\v]}, {@code space}), the
     * version of the tests in the CI. The reading follows 18 whatever server this runs on, so the shapes with a vertical tab are
     * pinned by their expected place here, where the grid above leaves them out on an older server.
     */
    @Test
    void theVerticalTabIsWhiteSpaceOfTheContinuationAsInPostgres18() {
        // before the line break and after it: continued; the place is the one behind the opening quote of the next piece
        assertEquals(6, ReadsSql.continuation("'a'\u000b\n'b'", 3));
        assertEquals(6, ReadsSql.continuation("'a'\n\u000b'b'", 3));
        assertEquals(9, ReadsSql.continuation("'a' \u000b\n\u000b 'b'", 3));
        // without a line break it is no continuation, whatever white space stands there
        assertEquals(-1, ReadsSql.continuation("'a'\u000b'b'", 3));
        assertEquals(-1, ReadsSql.continuation("'a' \u000b\t\f'b'", 3));
    }

    @Test
    void theContinuationIsReadInLinearTime() {
        // a long run of white space behind a closing quote that no quote follows: each character is looked at once
        String spaces = " ".repeat(2_000_000);
        assertTimeoutPreemptively(Duration.ofSeconds(10), () -> {
            assertEquals(-1, ReadsSql.continuation("'a'" + spaces + "x", 3));
            assertEquals(-1, ReadsSql.continuation("'a'" + spaces, 3));
            assertEquals(3 + spaces.length() + 2, ReadsSql.continuation("'a'" + spaces + "\n'b'", 3));
            // many comments that each end in a line break, then the quote, and the same without the quote
            String comments = "\n" + "-- c\n".repeat(200_000);
            assertEquals(3 + comments.length() + 1, ReadsSql.continuation("'a'" + comments + "'b'", 3));
            assertEquals(-1, ReadsSql.continuation("'a'" + comments + "x", 3));
            assertEquals(-1, ReadsSql.continuation("'a'\n" + "-- c\n".repeat(200_000) + "-- no end", 3));
            // many literals side by side, each with a failed attempt behind its closing quote
            ReadsSql.analyze("select " + "'a' ".repeat(100_000) + "from " + SCHEMA + ".t1");
            ReadsSql.analyze("select 'a'" + "\n'a'".repeat(100_000) + " from " + SCHEMA + ".t1");
        });
    }
}
