package taskmanager.assist;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import taskmanager.TestDatabase;

/**
 * TASK-159, F3 (Codex report on TASK-158): the names of functions and tables are read the way the server reads them, in every
 * spelling the server accepts, and a spelling the server refuses is refused visibly. The class is built from the spellings, not
 * from the one the report named ({@code U&"app\005fwrite"()}):
 * <ul>
 *   <li>per function name: plain, quoted, qualified with the schema (plain, quoted, with a Unicode escaped schema), Unicode escaped
 *       with the default escape character in four forms (every character as four hex digits, as {@code \+} and six hex digits, a
 *       mix of literal characters and escapes, surrogate pairs for characters beyond the BMP), with another escape character given
 *       by {@code UESCAPE} (also with comments and line breaks between, in any case), and the full text of a name longer than the
 *       63 bytes the server keeps;</li>
 *   <li>per spelling: nine places a call can stand in (select list, entry of the from list, {@code rows from}, where, subquery,
 *       common table expression, order by, lateral, case);</li>
 *   <li>per call: the server resolves it to the function ({@code select f()} answers the marker of that function), the plan names
 *       the function, the reading of the text names the same function, and the check against the planner reports exactly that
 *       volatile function of the application;</li>
 *   <li>per refused spelling: the server refuses the statement and the reading refuses it with a named form, and the check against
 *       the planner reports that refusal as a failure.</li>
 * </ul>
 */
class ReadsReportNamesTest {
    private static final String SCHEMA = "rr_names";
    private static Connection connection;

    /**
     * A function of the application: the name as written for creating it, the name the server kept, and its marker. The functions are
     * written in PL/pgSQL: the planner inlines a simple SQL function and shows its body instead of its name, which is right for the
     * report (the body is what the plan shows) but would hide the call this test is about.
     */
    private record Func(String written, String stored, String marker) {
    }

    private static final List<Func> FUNCTIONS = new ArrayList<>();

    private static String quote(String name) {
        return "\"" + name.replace("\"", "\"\"") + "\"";
    }

    private static final List<String> WRITTEN = List.of("app_write", "App_Mixed", "äpp_ünicode", "long_" + "x".repeat(65), "ä".repeat(40),
        "x😀", "app\\w", "app\"q", "a b");

    @BeforeAll
    static void create() throws Exception {
        connection = DriverManager.getConnection(TestDatabase.createEmptyDatabase(), TestDatabase.username(), TestDatabase.password());
        connection.setAutoCommit(true);
        try (Statement statement = connection.createStatement()) {
            statement.execute("create schema " + SCHEMA);
            statement.execute("create table " + SCHEMA + ".t1 (id int primary key, x int, s text)");
            statement.execute("set search_path to " + SCHEMA);
            // The check against the planner opens a connection of its own: it must find the unqualified names as well.
            statement.execute("do $$ begin execute format('alter database %I set search_path to " + SCHEMA + "', current_database()); end $$");
            int n = 0;
            for (String written : WRITTEN) {
                String marker = "f" + (++n);
                statement.execute("create function " + SCHEMA + "." + quote(written) + "() returns text language plpgsql volatile as $$begin return '" + marker + "'; end$$");
                try (ResultSet row = statement.executeQuery("select p.proname from pg_proc p join pg_namespace s on s.oid = p.pronamespace where s.nspname = '"
                    + SCHEMA + "' and p.prosrc = 'begin return ''" + marker + "''; end'")) {
                    row.next();
                    FUNCTIONS.add(new Func(written, row.getString(1), marker));
                }
            }
            // The server cut the long names: the stored name is what a call is resolved to.
            assertEquals(63, FUNCTIONS.get(3).stored().getBytes(java.nio.charset.StandardCharsets.UTF_8).length);
            assertEquals(31, FUNCTIONS.get(4).stored().length(), "cut at the end of a character, not in the middle of one");
        }
    }

    @AfterAll
    static void close() throws Exception {
        connection.close();
    }

    // ------------------------------------------------------------------------------------------------------------ spellings

    private static String hex4(int unit) {
        return String.format("%04X", unit);
    }

    /** Every character escaped: {@code escape} + four hex digits (surrogate pairs beyond the BMP), the escape character as itself doubled. */
    private static String allEscaped(String name, char escape, boolean plus) {
        StringBuilder out = new StringBuilder();
        name.codePoints().forEach(point -> {
            if (plus) {
                out.append(escape).append('+').append(String.format("%06X", point));
            } else if (point > 0xffff) {
                for (char unit : Character.toChars(point)) {
                    out.append(escape).append(hex4(unit));
                }
            } else {
                out.append(escape).append(hex4(point));
            }
        });
        return out.toString();
    }

    /**
     * Every character escaped, and every pair beyond the BMP written with the halves in a mix of the two forms: {@code mode} 0 both
     * with six digits, 1 the first with four and the second with six, 2 the first with six and the second with four.
     */
    private static String pairForms(String name, int mode) {
        StringBuilder out = new StringBuilder();
        name.codePoints().forEach(point -> {
            if (point > 0xffff) {
                char[] units = Character.toChars(point);
                String first = mode == 1 ? "\\" + hex4(units[0]) : "\\+" + String.format("%06X", (int) units[0]);
                String second = mode == 2 ? "\\" + hex4(units[1]) : "\\+" + String.format("%06X", (int) units[1]);
                out.append(first).append(second);
            } else {
                out.append('\\').append(hex4(point));
            }
        });
        return out.toString();
    }

    /** Literal letters, digits and underscore, everything else escaped. */
    private static String mixed(String name, char escape) {
        StringBuilder out = new StringBuilder();
        name.codePoints().forEach(point -> {
            if (point < 0x80 && (Character.isLetterOrDigit(point) || point == '_') && point != escape) {
                out.appendCodePoint(point);
            } else if (point > 0xffff) {
                for (char unit : Character.toChars(point)) {
                    out.append(escape).append(hex4(unit));
                }
            } else {
                out.append(escape).append(hex4(point));
            }
        });
        return out.toString();
    }

    private static boolean plainName(String name) {
        return name.matches("[a-z_][a-z0-9_]*") && name.length() <= 63;
    }

    /** Every spelling of a call to the function that the server accepts, without the parentheses. */
    static List<String> spellings(Func f) {
        Set<String> all = new LinkedHashSet<>();
        String name = f.written();
        if (plainName(name)) {
            all.add(name);
            all.add(name.toUpperCase(java.util.Locale.ROOT));
            all.add(SCHEMA + "." + name);
            all.add(SCHEMA.toUpperCase(java.util.Locale.ROOT) + "  .  " + name);
            all.add(SCHEMA + " /* a comment */ . -- another\n" + name);
            // The scanner of the server ends a line comment at a carriage return too (scan.l: non_newline is [^\n\r]), TASK-159, N2.
            all.add(SCHEMA + " /* a comment */ . -- another\r" + name);
            all.add(SCHEMA + " . -- another\r\n" + name);
        }
        all.add(quote(name));
        all.add(SCHEMA + "." + quote(name));
        all.add(quote(SCHEMA) + "." + quote(name));
        all.add("U&\"" + allEscaped(SCHEMA, '\\', false) + "\"." + quote(name));
        all.add("U&\"" + allEscaped(name, '\\', false) + "\"");
        all.add("U&\"" + allEscaped(name, '\\', true) + "\"");
        // A pair beyond the BMP in every mix of the two forms (separate review H1): the server combines a half written with four digits
        // and a half written with six digits.
        for (int mode = 0; mode < 3; mode++) {
            all.add("U&\"" + pairForms(name, mode) + "\"");
        }
        all.add("u&\"" + mixed(name, '\\') + "\"");
        all.add(quote(SCHEMA) + ".U&\"" + mixed(name, '\\') + "\"");
        all.add("U&\"" + allEscaped(name, '!', false) + "\" UESCAPE '!'");
        all.add("u&\"" + mixed(name, '#') + "\" uescape '#'");
        all.add("U&\"" + allEscaped(name, '~', true) + "\" /* a comment */ UeScApE\n  '~'");
        all.add("U&\"" + allEscaped(name, '$', false) + "\"-- a line comment\n UESCAPE '$'");
        all.add("U&\"" + allEscaped(name, '$', false) + "\"-- a line comment\r UESCAPE '$'");
        all.add("U&\"" + allEscaped(name, '$', true) + "\"--\r\n UESCAPE '$'");
        // A name longer than the server keeps is cut, so its full text and the text it was cut to are the same name.
        if (!name.equals(f.stored())) {
            all.add(quote(f.stored()));
            all.add("U&\"" + allEscaped(f.stored(), '\\', false) + "\"");
        }
        return new ArrayList<>(all);
    }

    /** The places a call can stand in; {@code {f}} is the spelling of the function. */
    private static final List<String> PLACES = List.of(
        "select {f}()",
        "select * from {f}() as w(n)",
        "select * from rows from ({f}()) as r(a)",
        "select 1 where {f}() is not null",
        "select * from " + SCHEMA + ".t1 where s = (select {f}())",
        "with c as (select {f}() as v) select * from c",
        "select * from " + SCHEMA + ".t1 order by {f}()",
        "select * from " + SCHEMA + ".t1 a, lateral (select {f}() as v) l",
        "select case when true then {f}() else 'x' end");

    private static org.springframework.jdbc.core.JdbcTemplate jdbc() {
        return new org.springframework.jdbc.core.JdbcTemplate(new org.springframework.jdbc.datasource.SingleConnectionDataSource(connection, true));
    }

    private static List<HeldStatements.Read> recorded(String sql) {
        return List.of(new HeldStatements.Read(sql, "repeatable read", "1"));
    }

    @Test
    void everySpellingOfEveryFunctionInEveryPlaceIsTheFunctionTheServerCalls() throws Exception {
        List<String> mismatches = new ArrayList<>();
        int checked = 0;
        for (Func f : FUNCTIONS) {
            for (String spelling : spellings(f)) {
                // The server resolves the spelling to this function: the marker it answers is the one of the function.
                try (Statement statement = connection.createStatement(); ResultSet row = statement.executeQuery("select " + spelling + "()")) {
                    row.next();
                    if (!f.marker().equals(row.getString(1))) {
                        mismatches.add(spelling + " is resolved by the server to " + row.getString(1) + ", not to " + f.marker());
                        continue;
                    }
                } catch (java.sql.SQLException refused) {
                    mismatches.add(spelling + " is refused by the server: " + refused.getMessage());
                    continue;
                }
                for (String place : PLACES) {
                    String sql = place.replace("{f}", spelling);
                    checked++;
                    PlannerTables.Result planned = PlannerTables.of(connection, sql);
                    if (planned.plan() == null) {
                        mismatches.add("cannot be planned: " + planned.failure() + " :: " + sql);
                        continue;
                    }
                    if (!planned.plan().functions().contains(f.stored())) {
                        mismatches.add("the plan names " + planned.plan().functions() + ", not " + f.stored() + " :: " + sql);
                    }
                    try {
                        Set<String> calls = ReadsSql.analyze(sql).calls();
                        if (!calls.contains(f.stored())) {
                            mismatches.add("the reading names " + calls + ", not " + f.stored() + " :: " + sql);
                        }
                    } catch (RuntimeException unreadable) {
                        mismatches.add("the reading refuses it: " + unreadable.getMessage() + " :: " + sql);
                        continue;
                    }
                    List<String> failures = ReadsReport.againstThePlanner("names", recorded(sql), jdbc());
                    if (failures.size() != 1 || !failures.getFirst().contains(SCHEMA + "." + f.stored()) || !failures.getFirst().contains("volatile function")
                        || !failures.getFirst().contains("the statement calls")) {
                        mismatches.add("the check reports " + failures + " :: " + sql);
                    }
                }
            }
        }
        assertEquals(List.of(), mismatches, mismatches.size() + " mismatches, first: " + (mismatches.isEmpty() ? "" : mismatches.getFirst()));
        int expected = 0;
        for (Func f : FUNCTIONS) {
            expected += spellings(f).size() * PLACES.size();
        }
        assertEquals(expected, checked, "every spelling in every place was checked");
        assertTrue(checked > 1000, "the combinations ran: " + checked);
    }

    /**
     * What the server refuses is refused by the reading with a named form, so a statement is never read as a different name: each
     * spelling is run on the server first (it must be refused there too), then read, then given to the check against the planner,
     * which names the refusal as a failure instead of skipping the statement.
     */
    @Test
    void aSpellingTheServerRefusesIsRefusedVisiblyByTheReading() throws Exception {
        List<String> refused = List.of(
            "U&\"app\\00\"",                  // an escape that is not complete
            "U&\"app\\+0000\"",               // six digits expected
            "U&\"x\\D83D\"",                  // a first half of a surrogate pair alone
            "U&\"x\\DE00\"",                  // a second half alone
            "U&\"x\\D83Dy\"",                 // a first half followed by a literal character
            "U&\"x\\D83D\\0041\"",            // a first half followed by a character that is not a second half
            "U&\"x\\0000\"",                  // the character zero
            "U&\"x\\+110000\"",               // beyond the last character
            "U&\"x\\+00D800\"",               // a surrogate written as one character
            "U&\"\"",                         // no characters
            "U&\"x!00\" UESCAPE '!'",         // incomplete under another escape character
            "U&\"x\" UESCAPE 'ab'",           // two characters
            "U&\"x\" UESCAPE ''",             // none
            "U&\"x\" UESCAPE '0'",            // a hex digit
            "U&\"x\" UESCAPE 'f'",            // a hex digit
            "U&\"x\" UESCAPE '+'",            // a plus
            "U&\"x\" UESCAPE ''''",           // a quote
            "U&\"x\" UESCAPE '\"'",           // a double quote
            "U&\"x\" UESCAPE ' '",            // white space
            "U&\"x\" UESCAPE",                // the character is missing
            "U&\"x\\zzzz\"");                 // not hex digits
        int checked = 0;
        for (String spelling : refused) {
            String sql = "select " + spelling + "()";
            org.junit.jupiter.api.Assertions.assertThrows(java.sql.SQLException.class, () -> {
                try (Statement statement = connection.createStatement()) {
                    statement.execute(sql);
                }
            }, "the server must refuse " + sql);
            ReadsSql.UnknownForm unknown = assertThrows(ReadsSql.UnknownForm.class, () -> ReadsSql.analyze(sql), sql);
            assertTrue(unknown.getMessage() != null && !unknown.getMessage().isBlank(), sql);
            List<String> failures = ReadsReport.againstThePlanner("refused", recorded(sql), jdbc());
            assertEquals(1, failures.size(), sql + " " + failures);
            assertTrue(failures.getFirst().contains("cannot classify the statement") && failures.getFirst().contains(unknown.getMessage()), failures.getFirst());
            checked++;
        }
        assertEquals(refused.size(), checked);
    }

    /**
     * A backslash has no lexical meaning in a U& string: the string ends at the next quote that is not doubled. A statement the
     * server accepts, with a string that ends in a backslash because another escape character is given, is read to its end.
     */
    @Test
    void aUnicodeStringThatEndsInABackslashDoesNotSwallowTheText() throws Exception {
        String sql = "select U&'a\\' UESCAPE '!', " + SCHEMA + ".app_write()";
        try (Statement statement = connection.createStatement(); ResultSet row = statement.executeQuery(sql)) {
            row.next();
            assertEquals("a\\", row.getString(1));
        }
        assertEquals(Set.of("app_write"), ReadsSql.analyze(sql).calls());
        // And a string with a doubled quote and an escape in it keeps its end.
        String doubled = "select U&'it''s \\0041' , " + SCHEMA + ".app_write() from " + SCHEMA + ".t1";
        assertEquals(Set.of("app_write"), ReadsSql.analyze(doubled).calls());
        assertEquals(Set.of("t1"), ReadsSql.analyze(doubled).tables());
    }

    /**
     * TASK-159, N2 of the recheck: a line comment ends at a line feed and at a carriage return, as in the scanner of the server
     * ({@code non_newline [^\n\r]}). With the end only at the line feed the reading took everything up to the next line feed for
     * comment, so a table or a function after the comment was read as nothing.
     */
    @Test
    void aLineCommentEndsAtACarriageReturnAsAtALineFeed() throws Exception {
        for (String end : List.of("\n", "\r", "\r\n", "\n\r")) {
            String sql = "select 1 -- a comment" + end + ", " + SCHEMA + ".app_write() from " + SCHEMA + ".t1";
            String shown = sql.replace("\r", "<CR>").replace("\n", "<LF>");
            try (Statement statement = connection.createStatement(); ResultSet row = statement.executeQuery(sql)) {
                assertEquals(2, row.getMetaData().getColumnCount(), "the server reads the text after the comment: " + shown);
            }
            ReadsSql.Analysis analysis = ReadsSql.analyze(sql);
            assertEquals(Set.of("app_write"), analysis.calls(), shown);
            assertEquals(Set.of("t1"), analysis.tables(), shown);
            // the same in the place where only blanks and comments are skipped before UESCAPE: with the comment taken to its end the
            // word is not seen and the default escape character applies, so the name of the table would stay t!0031
            String named = "select 1 from " + SCHEMA + ".U&\"t!0031\" -- c" + end + " UESCAPE '!'";
            try (Statement statement = connection.createStatement(); ResultSet row = statement.executeQuery(named)) {
                assertEquals(1, row.getMetaData().getColumnCount(), "the server reads UESCAPE behind the comment: " + shown);
            }
            assertEquals(Set.of("t1"), ReadsSql.analyze(named).tables(), shown);
        }
    }

    /** What the plan calls and the text does not name (a function behind a view) is a failure of its own. */
    @Test
    void aVolatileFunctionTheTextDoesNotNameButThePlanCallsIsAFailure() throws Exception {
        try (Statement statement = connection.createStatement()) {
            statement.execute("create or replace view " + SCHEMA + ".v_write as select " + SCHEMA + ".app_write() as w");
            statement.execute("create or replace view " + SCHEMA + ".v_write_deep as select * from " + SCHEMA + ".v_write");
        }
        for (String sql : List.of("select * from " + SCHEMA + ".v_write", "select * from " + SCHEMA + ".v_write_deep",
                "select w from " + SCHEMA + ".v_write_deep where w is not null")) {
            assertEquals(Set.of(), ReadsSql.analyze(sql).calls(), "the text names no function: " + sql);
            List<String> failures = ReadsReport.againstThePlanner("view", recorded(sql), jdbc());
            assertEquals(1, failures.size(), sql + " " + failures);
            assertTrue(failures.getFirst().contains("the plan calls the volatile function [" + SCHEMA + ".app_write]")
                && failures.getFirst().contains("does not name"), failures.getFirst());
        }
        // A function that cannot write is no finding, in the text and behind a view alike.
        try (Statement statement = connection.createStatement()) {
            statement.execute("create or replace function " + SCHEMA + ".app_stable() returns int language sql stable as 'select 1'");
            statement.execute("create or replace view " + SCHEMA + ".v_stable as select " + SCHEMA + ".app_stable() as w");
        }
        assertEquals(List.of(), ReadsReport.againstThePlanner("stable", recorded("select * from " + SCHEMA + ".v_stable"), jdbc()));
        assertEquals(List.of(), ReadsReport.againstThePlanner("stable", recorded("select " + SCHEMA + ".app_stable()"), jdbc()));
    }

    /** The names of the plan are read with the tokens of a statement, in the forms the server deparses them. */
    @Test
    void theNamesOfDeparsedPlanTextAreRead() {
        assertEquals(Set.of("app_write"), ReadsSql.callNames("rr_names.app_write()"));
        assertEquals(Set.of("App_Mixed"), ReadsSql.callNames("\"App_Mixed\"()"));
        assertEquals(Set.of("coalesce", "f"), ReadsSql.callNames("COALESCE(x, f())"));
        assertEquals(Set.of("f"), ReadsSql.callNames("(f('a)b'::text))::integer"));
        assertEquals(Set.of("x😀"), ReadsSql.callNames("\"x😀\"()"));
        assertEquals(Set.of(), ReadsSql.callNames("(a.id = b.id)"));
    }

    /** Table names follow the same rules: the cut at 63 bytes and the Unicode escapes give the relation the plan names. */
    @Test
    void aTableNameInEverySpellingIsTheRelationThePlanNames() throws Exception {
        String longName = "table_" + "y".repeat(70);
        String bigName = "tä".repeat(30);
        List<String> mismatches = new ArrayList<>();
        try (Statement statement = connection.createStatement()) {
            statement.execute("create table " + SCHEMA + "." + quote(longName) + " (id int)");
            statement.execute("create table " + SCHEMA + "." + quote(bigName) + " (id int)");
        }
        int checked = 0;
        for (String written : List.of("t1", longName, bigName)) {
            Set<String> spellings = new LinkedHashSet<>();
            spellings.add(quote(written));
            spellings.add(SCHEMA + "." + quote(written));
            spellings.add("U&\"" + allEscaped(written, '\\', false) + "\"");
            spellings.add(quote(SCHEMA) + ".U&\"" + allEscaped(written, '\\', true) + "\"");
            spellings.add("u&\"" + mixed(written, '!') + "\" uescape '!'");
            if (plainName(written)) {
                spellings.add(written);
                spellings.add(written.toUpperCase(java.util.Locale.ROOT));
            }
            for (String spelling : spellings) {
                String sql = "select * from " + spelling;
                PlannerTables.Result planned = PlannerTables.of(connection, sql);
                checked++;
                if (planned.plan() == null) {
                    mismatches.add("cannot be planned: " + planned.failure() + " :: " + sql);
                } else if (!planned.plan().relations().equals(ReadsReport.tablesOf(sql))) {
                    mismatches.add("planner " + planned.plan().relations() + " reading " + ReadsReport.tablesOf(sql) + " :: " + sql);
                }
            }
        }
        assertTrue(checked >= 15, "checked " + checked);
        assertEquals(List.of(), mismatches);
    }

    /** The long names themselves: the cut is at 63 bytes and never inside a character. */
    @Test
    void theCutOfALongNameIsTheCutOfTheServer() throws Exception {
        Map<String, String> cases = new LinkedHashMap<>();
        cases.put("a".repeat(63), "a".repeat(63));
        cases.put("a".repeat(64), "a".repeat(63));
        cases.put("ä".repeat(31), "ä".repeat(31));
        cases.put("ä".repeat(32), "ä".repeat(31));
        cases.put("a" + "ä".repeat(32), "a" + "ä".repeat(31));
        cases.put("x".repeat(61) + "😀", "x".repeat(61));
        cases.put("x".repeat(59) + "😀", "x".repeat(59) + "😀");
        for (Map.Entry<String, String> one : cases.entrySet()) {
            assertEquals(one.getValue(), ReadsSql.limit(one.getKey()));
            // The server cuts the same way: a table created with the long name carries the cut one.
            try (Statement statement = connection.createStatement()) {
                String table = "cut_" + Math.abs(one.getKey().hashCode());
                statement.execute("create table if not exists " + SCHEMA + "." + quote(one.getKey()) + " (id int)");
                try (ResultSet row = statement.executeQuery("select relname from pg_class c join pg_namespace s on s.oid = c.relnamespace where s.nspname = '"
                    + SCHEMA + "' and c.relname = '" + one.getValue().replace("'", "''") + "'")) {
                    assertTrue(row.next(), "the server kept " + one.getValue().length() + " characters of " + one.getKey().length() + " " + table);
                }
            }
        }
    }

    /**
     * TASK-159, separate review H2: the scanner of the server takes every byte from 128 on as a letter of an identifier. A name that
     * starts with a character Java calls a digit ({@code U+0660}) or white space ({@code U+3000}) is one name, and it is neither
     * a number nor the end of the token before it. The reading used the Java classes and read such a call as a number, naming no
     * function at all (and a table as no table).
     */
    @Test
    void aNameThatStartsWithACharacterJavaCallsADigitOrWhiteSpaceIsOneName() throws Exception {
        String digit = "\u0660";
        String space = "\u3000";
        assertTrue(Character.isDigit(digit.charAt(0)) && Character.isWhitespace(space.charAt(0)), "the characters are the ones Java classes differently");
        try (Statement statement = connection.createStatement()) {
            for (String name : List.of(digit + "t", space + "t", "a" + space + "t")) {
                statement.execute("create table if not exists " + SCHEMA + "." + quote(name) + " (id int)");
            }
            int n = 100;
            for (String name : List.of(digit + "f", space + "f", "a" + space + "f")) {
                statement.execute("create or replace function " + SCHEMA + "." + quote(name) + "() returns text language plpgsql volatile as $$begin return 'g" + (++n) + "'; end$$");
            }
        }
        int checked = 0;
        for (String name : List.of(digit + "t", space + "t", "a" + space + "t")) {
            String sql = "select * from " + SCHEMA + "." + name;
            PlannerTables.Result planned = PlannerTables.of(connection, sql);
            assertTrue(planned.plan() != null, "the server reads " + sql + " as one name: " + planned.failure());
            assertEquals(Set.of(name), planned.plan().relations(), sql);
            assertEquals(Set.of(name), ReadsReport.tablesOf(sql), sql);
            checked++;
        }
        for (String name : List.of(digit + "f", space + "f", "a" + space + "f")) {
            for (String sql : List.of("select " + SCHEMA + "." + name + "()", "select 1 where " + SCHEMA + "." + name + "() is not null",
                    "select * from rows from (" + SCHEMA + "." + name + "()) as r(a)")) {
                PlannerTables.Result planned = PlannerTables.of(connection, sql);
                assertTrue(planned.plan() != null, "the server reads " + sql + " as a call: " + planned.failure());
                assertTrue(planned.plan().functions().contains(name), planned.plan().functions() + " " + sql);
                // the words written before a parenthesis are all named (a superset on purpose), among them the name itself
                assertTrue(ReadsSql.analyze(sql).calls().contains(name), ReadsSql.analyze(sql).calls() + " " + sql);
                List<String> failures = ReadsReport.againstThePlanner("unicode", recorded(sql), jdbc());
                assertEquals(1, failures.size(), sql + " " + failures);
                assertTrue(failures.getFirst().contains(SCHEMA + "." + name) && failures.getFirst().contains("volatile function"), failures.getFirst());
                checked++;
            }
        }
        // White space is exactly what the scanner names: a form feed and a vertical tab separate, a no break space and the others do not.
        assertEquals(Set.of("t1"), ReadsReport.tablesOf("select\f*\u000bfrom\r\n\t " + SCHEMA + ".t1"));
        assertTrue(checked >= 12, "checked " + checked);
    }

    /**
     * TASK-159, separate review H1: a pair of UTF-16 halves is one character in every mix of the two escape forms, as the server
     * combines them ({@code \D83D\+00DE00} too). Every mix gives the table the plan names.
     */
    @Test
    void aSurrogatePairInEveryMixOfTheTwoEscapeFormsIsOneCharacter() throws Exception {
        String name = "x\uD83D\uDE00y";
        try (Statement statement = connection.createStatement()) {
            statement.execute("create table if not exists " + SCHEMA + "." + quote(name) + " (id int)");
        }
        List<String> forms = new ArrayList<>();
        for (int mode = 0; mode < 3; mode++) {
            forms.add("U&\"\\0078" + pairForms("\uD83D\uDE00", mode) + "\\0079\"");
        }
        forms.add("U&\"\\0078\\D83D\\DE00\\0079\"");
        forms.add("U&\"\\0078\\+01F600\\0079\"");
        forms.add("U&\"x\\+00D83D\\+00DE00y\"");
        forms.add("U&\"x!D83D!+00DE00y\" UESCAPE '!'");
        for (String form : forms) {
            String sql = "select * from " + SCHEMA + "." + form;
            PlannerTables.Result planned = PlannerTables.of(connection, sql);
            assertTrue(planned.plan() != null, "the server accepts " + sql + ": " + planned.failure());
            assertEquals(Set.of(name), planned.plan().relations(), sql);
            assertEquals(Set.of(name), ReadsReport.tablesOf(sql), sql);
        }
        // What the server refuses in the same family stays refused: a first half with a six digit escape of a character that is no second half.
        for (String refused : List.of("U&\"x\\+00D83D\\+000041\"", "U&\"x\\D83D\\+000041\"", "U&\"x\\+00DE00\"", "U&\"x\\+00D83D\"",
                "U&\"x\\+00D83Dy\"", "U&\"x\\+00D83D\\\\\"")) {
            String sql = "select * from " + SCHEMA + "." + refused;
            org.junit.jupiter.api.Assertions.assertThrows(java.sql.SQLException.class, () -> {
                try (Statement statement = connection.createStatement()) {
                    statement.execute(sql);
                }
            }, "the server must refuse " + sql);
            assertThrows(ReadsSql.UnknownForm.class, () -> ReadsSql.analyze(sql), sql);
        }
    }

    /**
     * TASK-159, separate review H1: {@code UESCAPE} followed by a string the reading does not parse ({@code E'!'} or a dollar
     * quoted string) is accepted by the server and refused visibly by the reading (a named form, and a failure of the check
     * against the planner), never read as another name. A limit of the reading, named here and in the README.
     */
    @Test
    void uescapeWithAStringTheReadingDoesNotParseIsRefusedVisiblyAlthoughTheServerAcceptsIt() throws Exception {
        try (Statement statement = connection.createStatement()) {
            statement.execute("create or replace function " + SCHEMA + ".app_ok() returns text language plpgsql stable as $$begin return 'ok'; end$$");
        }
        int checked = 0;
        for (String literal : List.of("E'!'", "e'!'", "$$!$$", "$tag$!$tag$")) {
            String sql = "select " + SCHEMA + ".U&\"app!005fok\" UESCAPE " + literal + "()";
            try (Statement statement = connection.createStatement(); ResultSet row = statement.executeQuery(sql)) {
                row.next();
                assertEquals("ok", row.getString(1), "the server accepts " + sql);
            }
            ReadsSql.UnknownForm unknown = assertThrows(ReadsSql.UnknownForm.class, () -> ReadsSql.analyze(sql), sql);
            List<String> failures = ReadsReport.againstThePlanner("uescape", recorded(sql), jdbc());
            assertEquals(1, failures.size(), sql + " " + failures);
            assertTrue(failures.getFirst().contains("cannot classify the statement") && failures.getFirst().contains(unknown.getMessage()), failures.getFirst());
            checked++;
        }
        // The same name with the plain literal is read.
        assertEquals(Set.of("app_ok"), ReadsSql.analyze("select " + SCHEMA + ".U&\"app!005fok\" UESCAPE '!'()").calls());
        assertEquals(4, checked);
    }
}
