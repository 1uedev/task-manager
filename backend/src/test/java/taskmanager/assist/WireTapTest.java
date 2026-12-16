package taskmanager.assist;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.List;
import javax.sql.DataSource;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import taskmanager.TestDatabase;

/**
 * TASK-159, F2 (separate review C2): the instrument of the measurement is itself measured. The tap must see what the earlier
 * measurement (the last statement of the serving backend in {@code pg_stat_activity}) could not: the function calls of the large
 * object interface of the driver (fastpath, which leave {@code pg_stat_activity.query} unchanged), the first of several statements
 * of one call, the statement of the extended protocol and the type lookup of the driver. If the tap lost one of these kinds, the
 * sweep of {@link JdbcSurfaceTest} would pass without proving anything.
 */
class WireTapTest {
    private static WireTap tap;
    private static DataSource real;

    @BeforeAll
    static void start() throws Exception {
        tap = WireTap.to(TestDatabase.createEmptyDatabase());
        real = new DriverManagerDataSource(tap.url(), TestDatabase.username(), TestDatabase.password());
    }

    @AfterAll
    static void stop() throws Exception {
        tap.close();
    }

    private static List<WireTap.Message> during(Work work) throws Exception {
        try (Connection connection = real.getConnection()) {
            int from = tap.mark();
            work.run(connection);
            return tap.between(from, tap.mark());
        }
    }

    private interface Work {
        void run(Connection connection) throws Exception;
    }

    @Test
    void aStatementIsSeenWithItsWholeText() throws Exception {
        List<WireTap.Message> wire = during(connection -> {
            try (Statement statement = connection.createStatement()) {
                statement.execute("select 41 + 1 as simple_probe");
            }
        });
        // the driver sends a statement of Statement.execute as a parse message of the extended protocol, with the text as given
        assertTrue(wire.stream().anyMatch(message -> message.text().equals("select 41 + 1 as simple_probe")), wire.toString());
    }

    @Test
    void everyStatementOfACallWithSeveralStatementsIsSeen() throws Exception {
        List<WireTap.Message> wire = during(connection -> {
            try (Statement statement = connection.createStatement()) {
                statement.execute("select 1 as first_probe; select 2 as second_probe");
            }
        });
        // the driver splits the text at the semicolon into one parse message per statement; the second one starts with the blank
        assertTrue(wire.stream().anyMatch(message -> message.text().strip().equals("select 1 as first_probe")), wire.toString());
        assertTrue(wire.stream().anyMatch(message -> message.text().strip().equals("select 2 as second_probe")), wire.toString());
    }

    @Test
    void aStatementWithParametersIsSeenWithNumberedPlaceholders() throws Exception {
        List<WireTap.Message> wire = during(connection -> {
            try (PreparedStatement prepared = connection.prepareStatement("select ?::int as prepared_probe")) {
                prepared.setInt(1, 7);
                try (ResultSet rows = prepared.executeQuery()) {
                    rows.next();
                }
            }
        });
        assertTrue(wire.stream().anyMatch(message -> message.type() == 'P' && message.text().equals("select $1::int as prepared_probe")), wire.toString());
    }

    /** A statement the driver parsed under a name runs again without a parse message: the bind message names it. */
    @Test
    void theExecutionOfAStatementParsedEarlierUnderANameIsSeenWithItsText() throws Exception {
        try (Connection connection = real.getConnection(); PreparedStatement prepared = connection.prepareStatement("select ?::int as named_probe")) {
            prepared.unwrap(org.postgresql.PGStatement.class).setPrepareThreshold(1);
            prepared.setInt(1, 1);
            prepared.executeQuery().close();
            int from = tap.mark();
            prepared.setInt(1, 2);
            prepared.executeQuery().close();
            List<WireTap.Message> second = tap.between(from, tap.mark());
            assertTrue(second.stream().noneMatch(message -> message.type() == 'P'), "no parse message: " + second);
            assertTrue(second.stream().anyMatch(message -> message.type() == 'B' && message.text().equals("select $1::int as named_probe")), second.toString());
        }
    }

    /**
     * TASK-160, F1 (Codex report on TASK-159): a cursor is continued with {@code Execute} messages of the open portal, with no parse
     * and no bind. pgjdbc with a fetch size inside a transaction fetches the next block when {@code ResultSet.next} reaches the end
     * of the block it has. The first version of the tap noted {@code Q}, {@code P}, {@code B} of a named statement and {@code F} only,
     * so this call showed nothing: the sweep could not tie the read to any call.
     */
    @Test
    void theContinuationOfACursorIsSeenAsAnExecuteOfItsPortalWithTheTextOfItsStatement() throws Exception {
        String query = "select g from generate_series(1, 3) g";
        try (Connection connection = real.getConnection(); Statement statement = connection.createStatement()) {
            connection.setAutoCommit(false);
            statement.setFetchSize(1);
            int opened = tap.mark();
            ResultSet rows = statement.executeQuery(query);
            List<WireTap.Message> opening = tap.between(opened, tap.mark());
            WireTap.Message bind = opening.stream().filter(message -> message.type() == 'B').findFirst().orElseThrow(() -> new AssertionError(opening.toString()));
            WireTap.Message first = opening.stream().filter(message -> message.type() == 'E').findFirst().orElseThrow(() -> new AssertionError(opening.toString()));
            assertEquals(query, first.text(), "the first block is an Execute of the bound text");
            assertEquals(bind.target(), first.target(), "of the portal the bind made");
            assertTrue(rows.next());
            int from = tap.mark();
            assertTrue(rows.next(), "the second row is in the next block of the cursor");
            List<WireTap.Message> continued = tap.between(from, tap.mark());
            assertTrue(continued.stream().noneMatch(message -> message.type() == 'P' || message.type() == 'B' || message.type() == 'Q'),
                "a further block has no parse, no bind and no simple query: " + continued);
            WireTap.Message again = continued.stream().filter(message -> message.type() == 'E').findFirst()
                .orElseThrow(() -> new AssertionError("no Execute for the next block of the cursor: " + continued));
            assertEquals(query, again.text(), "the continuation names the text of its statement");
            assertEquals(first.target(), again.target(), "and the portal of the first block");
            // isLast looks ahead into the next block as well
            int ahead = tap.mark();
            assertFalse(rows.isLast(), "the second of three rows is not the last");
            assertTrue(tap.between(ahead, tap.mark()).stream().anyMatch(message -> message.type() == 'E' && message.text().equals(query)),
                "isLast reads the next block");
            connection.rollback();
        }
    }

    // ------------------------------------------------------------------------------------------------------------------------
    // The state of a connection the tap keeps, proved on hand built payloads (TASK-160, F1).

    private static byte[] cstrings(String... parts) {
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        for (String part : parts) {
            out.writeBytes(part.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            out.write(0);
        }
        return out.toByteArray();
    }

    private static byte[] withKind(char kind, String name) {
        byte[] text = cstrings(name);
        byte[] all = new byte[text.length + 1];
        all[0] = (byte) kind;
        System.arraycopy(text, 0, all, 1, text.length);
        return all;
    }

    private static byte[] parse(String name, String text) {
        return cstrings(name, text, "");
    }

    private static byte[] bind(String portal, String statement) {
        return cstrings(portal, statement, "");
    }

    private static byte[] execute(String portal) {
        byte[] name = cstrings(portal);
        byte[] all = new byte[name.length + 4];
        System.arraycopy(name, 0, all, 0, name.length);
        all[all.length - 1] = 1;
        return all;
    }

    private static WireTap.Message only(List<WireTap.Message> messages) {
        assertEquals(1, messages.size(), messages.toString());
        return messages.get(0);
    }

    @Test
    void anExecuteIsBoundToThePortalAndTheTextOfTheStatementThePortalWasBoundTo() {
        WireTap.Session session = new WireTap.Session();
        assertEquals("select 1", only(session.note('P', parse("s1", "select 1"))).text());
        WireTap.Message bound = only(session.note('B', bind("C_1", "s1")));
        assertEquals("select 1", bound.text());
        assertEquals("C_1", bound.target());
        WireTap.Message run = only(session.note('E', execute("C_1")));
        assertEquals('E', run.type());
        assertEquals("select 1", run.text());
        assertEquals("C_1", run.target());
        // the same portal is continued: the same text again, with no bind in between
        assertEquals("select 1", only(session.note('E', execute("C_1"))).text());
        // two portals of two statements stay apart
        session.note('P', parse("s2", "select 2"));
        session.note('B', bind("C_2", "s2"));
        assertEquals("select 2", only(session.note('E', execute("C_2"))).text());
        assertEquals("select 1", only(session.note('E', execute("C_1"))).text());
        // a portal bound again names the text of the new statement
        session.note('B', bind("C_1", "s2"));
        assertEquals("select 2", only(session.note('E', execute("C_1"))).text());
    }

    @Test
    void theUnnamedStatementAndPortalFollowTheRulesOfTheProtocol() {
        WireTap.Session session = new WireTap.Session();
        session.note('P', parse("", "select 10"));
        session.note('B', bind("", ""));
        assertEquals("select 10", only(session.note('E', execute(""))).text());
        // a new parse replaces the unnamed statement; a portal bound afterwards names the new text
        session.note('P', parse("", "select 11"));
        session.note('B', bind("", ""));
        assertEquals("select 11", only(session.note('E', execute(""))).text());
        // a simple query destroys the unnamed statement and the unnamed portal: nothing is assumed about them afterwards
        assertEquals("select 12", only(session.note('Q', cstrings("select 12"))).text());
        assertEquals(WireTap.UNKNOWN, only(session.note('E', execute(""))).text(), "the unnamed portal is gone");
        assertEquals(WireTap.UNKNOWN, only(session.note('B', bind("p", ""))).text(), "the unnamed statement is gone");
    }

    @Test
    void anExecuteOfAPortalTheTapNeverSawBoundIsNotedAsUnknownAndNeverAsKnownSql() {
        WireTap.Session session = new WireTap.Session();
        WireTap.Message run = only(session.note('E', execute("C_7")));
        assertEquals('E', run.type());
        assertEquals(WireTap.UNKNOWN, run.text());
        assertEquals("C_7", run.target());
        // a bind of a statement it never saw parsed binds to nothing it knows
        assertEquals(WireTap.UNKNOWN, only(session.note('B', bind("C_8", "never"))).text());
        assertEquals(WireTap.UNKNOWN, only(session.note('E', execute("C_8"))).text());
    }

    /**
     * The named limits of the session model (TASK-161, F2). The tap reads the frontend messages only, so it never sees an answer of
     * the server: a Parse the server rejects (42P05, the name is in use) is noted like one it accepted, and a Close of a statement
     * forgets portals that the server keeps in an open transaction (measured on PostgreSQL 18.6). The first can leave a stale text
     * for a name, the second makes a later Execute of such a portal {@code UNKNOWN}. The second is the safe direction (a violation of
     * the accounting, never a false reading). The first is not excluded for the driver: it numbers its statements per connection and
     * the tests saw no reuse of a name, but that is an observation, no proof, and part of the limit. The test pins the model,
     * so the limits stay stated ones.
     */
    @Test
    void theSessionModelFollowsWhatTheClientSentAndNeverWhatTheServerAnswered() {
        WireTap.Session session = new WireTap.Session();
        session.note('P', parse("s1", "select 1"));
        // a second Parse of a used name: the server answers 42P05 and keeps "select 1", the model takes the text that was sent
        session.note('P', parse("s1", "select 2"));
        session.note('B', bind("C_1", "s1"));
        assertEquals("select 2", only(session.note('E', execute("C_1"))).text(), "named limit: the text of the rejected Parse");
        // a Close of the statement: the model closes its portals, the server may keep them in a transaction
        only(session.note('C', withKind('S', "s1")));
        assertEquals(WireTap.UNKNOWN, only(session.note('E', execute("C_1"))).text(),
            "named limit, safe direction: the portal is unknown, which the accounting counts as a violation");
        // the unnamed statement is replaced by the protocol itself (the one reuse of a name the protocol defines)
        session.note('P', parse("", "select 3"));
        session.note('P', parse("", "select 4"));
        session.note('B', bind("", ""));
        assertEquals("select 4", only(session.note('E', execute(""))).text());
    }

    /**
     * The third flow of the Codex report on TASK-160, at the level of the model (TASK-162, H1): a transaction ends, the server
     * destroys its named portals, and a portal of the same name appears again, made by SQL ({@code DECLARE "C_1" CURSOR ...}) and
     * continued with an {@code Execute} of that name. The tap reads frontend messages only: it never sees the end of a transaction
     * (it does not parse {@code COMMIT} or {@code ROLLBACK}), and it does not read a {@code DECLARE}, so the entry of the bound portal
     * stays and the {@code Execute} names the text of the statement the earlier portal was bound to, which is not the text the server
     * runs. That is the named limit: a stale text is possible for a portal name that something other than the driver's own binds
     * makes again. The test pins the model, and the sweep does not cover this flow because the driver numbers its portals per
     * connection and no test makes a portal by SQL (pgjdbc 42.7.13, {@code QueryExecutorImpl.sendParse}: {@code S_} and
     * {@code C_} names from one counter of the connection, so a collision needs a name chosen by SQL or by another client).
     */
    @Test
    void aPortalNameThatSqlMakesAgainAfterTheTransactionEndedKeepsTheStaleTextInTheModel() {
        WireTap.Session session = new WireTap.Session();
        session.note('P', parse("S_1", "select 1"));
        session.note('B', bind("C_1", "S_1"));
        // the end of the transaction and a cursor made by SQL under the same name: neither is a message the model follows
        session.note('Q', cstrings("ROLLBACK"));
        session.note('Q', cstrings("BEGIN"));
        session.note('Q', cstrings("DECLARE \"C_1\" CURSOR FOR select 2"));
        assertEquals("select 1", only(session.note('E', execute("C_1"))).text(),
            "named limit: the model names the text of the bind, the server would run the cursor of the DECLARE");
        // a statement name of the driver that the server reuses after a rejected Parse is the same limit for statements
        session.note('P', parse("S_2", "select 3"));
        session.note('P', parse("S_2", "select 4"));
        session.note('B', bind("C_2", "S_2"));
        assertEquals("select 4", only(session.note('E', execute("C_2"))).text(), "named limit: the text of the Parse the server rejected");
    }

    /** TASK-162, F3: a message carries the connection it was sent on and the parse instance it belongs to. */
    @Test
    void everyMessageNamesItsConnectionAndEveryParseMakesANewInstanceThatADescribeAndACloseResolve() {
        WireTap.Session one = new WireTap.Session();
        WireTap.Session two = new WireTap.Session();
        WireTap.Message first = only(one.note('P', parse("", "select 1")));
        WireTap.Message second = only(one.note('P', parse("", "select 1")));
        assertTrue(first.instance() > 0 && second.instance() > first.instance(), "a parse makes a new instance: " + first + " " + second);
        assertEquals(second.instance(), only(one.note('D', withKind('S', ""))).instance(), "the describe resolves to the statement as it is now");
        WireTap.Message otherConnection = only(two.note('P', parse("", "select 1")));
        assertTrue(otherConnection.session() != first.session() && first.session() == second.session(), "the connection of each message");
        assertEquals(first.instance(), otherConnection.instance(), "instances are numbered per connection: the identity is the pair, never the number alone");
        // a describe of a statement the connection never parsed resolves to no instance, and so does one after the close
        assertEquals(0L, only(two.note('D', withKind('S', "S_9"))).instance());
        assertEquals(otherConnection.instance(), only(two.note('C', withKind('S', ""))).instance(), "the close names the instance it closed");
        assertEquals(0L, only(two.note('D', withKind('S', ""))).instance(), "the closed statement is gone");
        // messages that name no statement carry the connection and no instance
        WireTap.Message query = only(one.note('Q', cstrings("select 2")));
        assertEquals(first.session(), query.session());
        assertEquals(0L, query.instance());
    }

    @Test
    void closingAPortalOrAStatementForgetsItAndClosingAStatementClosesItsPortals() {
        WireTap.Session session = new WireTap.Session();
        session.note('P', parse("s1", "select 1"));
        session.note('B', bind("C_1", "s1"));
        session.note('B', bind("C_2", "s1"));
        WireTap.Message closedPortal = only(session.note('C', withKind('P', "C_1")));
        assertEquals('C', closedPortal.type());
        assertEquals("P:C_1", closedPortal.target());
        assertEquals(WireTap.UNKNOWN, only(session.note('E', execute("C_1"))).text());
        assertEquals("select 1", only(session.note('E', execute("C_2"))).text(), "the other portal is untouched");
        only(session.note('C', withKind('S', "s1")));
        assertEquals(WireTap.UNKNOWN, only(session.note('E', execute("C_2"))).text(), "a portal made from a closed statement is closed with it");
        assertEquals(WireTap.UNKNOWN, only(session.note('B', bind("C_3", "s1"))).text());
    }

    @Test
    void aDescribeNamesTheStatementOrPortalItDescribes() {
        WireTap.Session session = new WireTap.Session();
        session.note('P', parse("s1", "select 1"));
        session.note('B', bind("C_1", "s1"));
        WireTap.Message ofStatement = only(session.note('D', withKind('S', "s1")));
        assertEquals('D', ofStatement.type());
        assertEquals("S:s1", ofStatement.target());
        assertEquals("select 1", ofStatement.text());
        WireTap.Message ofPortal = only(session.note('D', withKind('P', "C_1")));
        assertEquals("P:C_1", ofPortal.target());
        assertEquals("select 1", ofPortal.text());
        assertEquals(WireTap.UNKNOWN, only(session.note('D', withKind('S', "other"))).text());
    }

    /** The frontend message types of the chapter "Message Formats" of the protocol documentation (after the startup packet). */
    private static final String DOCUMENTED = "BCfDEFHPQSXdcp";

    @Test
    void everyFrontendMessageTypeOfTheProtocolHasAClassAndTheTableHoldsNothingElse() {
        java.util.Set<Character> documented = new java.util.TreeSet<>();
        for (char type : DOCUMENTED.toCharArray()) {
            documented.add(type);
        }
        assertEquals(documented, new java.util.TreeSet<>(WireTap.FRONTEND.keySet()));
        // what runs SQL, what runs a function and what only prepares or describes is the class the accounting relies on
        assertEquals(java.util.Set.of('Q', 'E'), classOf(WireTap.Kind.RUNS_SQL));
        assertEquals(java.util.Set.of('F'), classOf(WireTap.Kind.CALLS_FUNCTION));
        assertEquals(java.util.Set.of('P'), classOf(WireTap.Kind.PREPARES));
        assertEquals(java.util.Set.of('B'), classOf(WireTap.Kind.BINDS));
        assertEquals(java.util.Set.of('D'), classOf(WireTap.Kind.DESCRIBES));
        assertEquals(java.util.Set.of('C'), classOf(WireTap.Kind.CLOSES));
        assertEquals(java.util.Set.of('H', 'S', 'X'), classOf(WireTap.Kind.CONTROL));
        assertEquals(java.util.Set.of('d', 'c', 'f'), classOf(WireTap.Kind.COPY));
        assertEquals(java.util.Set.of('p'), classOf(WireTap.Kind.AUTHENTICATION));
    }

    private static java.util.Set<Character> classOf(WireTap.Kind kind) {
        java.util.Set<Character> types = new java.util.TreeSet<>();
        WireTap.FRONTEND.forEach((type, own) -> {
            if (own == kind) {
                types.add(type);
            }
        });
        return types;
    }

    @Test
    void everyTypeThatCarriesSqlOrCallsAFunctionIsNotedAndNoOtherTypeIsNotedAndAnUnknownTypeIsNotedAsSuch() {
        for (char type : DOCUMENTED.toCharArray()) {
            WireTap.Kind kind = WireTap.FRONTEND.get(type);
            byte[] payload = switch (type) {
                case 'Q' -> cstrings("select 1");
                case 'P' -> parse("", "select 1");
                case 'B' -> bind("", "");
                case 'E' -> execute("");
                case 'D', 'C' -> withKind('S', "");
                case 'F' -> new byte[] { 0, 0, 3, (byte) 0xba, 0, 0 };
                default -> new byte[0];
            };
            List<WireTap.Message> noted = new WireTap.Session().note(type, payload);
            boolean noteworthy = kind != WireTap.Kind.CONTROL && kind != WireTap.Kind.COPY && kind != WireTap.Kind.AUTHENTICATION;
            assertEquals(noteworthy ? 1 : 0, noted.size(), type + " " + kind + " " + noted);
            if (noteworthy) {
                assertEquals(type, noted.get(0).type());
            }
        }
        WireTap.Message unknown = only(new WireTap.Session().note('Z', new byte[0]));
        assertEquals('?', unknown.type());
        assertTrue(unknown.text().contains("'Z'"), unknown.text());
    }

    /** What the earlier measurement never saw: a large object is created and written through function calls, not through SQL. */
    @Test
    void theFunctionCallsOfALargeObjectAreSeenWhichNoStatementShows() throws Exception {
        long[] before = new long[1];
        List<WireTap.Message> wire = during(connection -> {
            connection.setAutoCommit(false);
            before[0] = largeObjects(connection);
            try (PreparedStatement prepared = connection.prepareStatement("select ?::oid")) {
                int from = tap.mark();
                prepared.setBlob(1, new ByteArrayInputStream(new byte[] { 1, 2, 3 }));
                List<WireTap.Message> own = tap.between(from, tap.mark());
                assertTrue(own.stream().anyMatch(message -> message.type() == 'F'), "the large object is made by function calls: " + own);
                // the only statement the driver sends is the lookup of the numbers of the functions it is going to call
                assertTrue(own.stream().filter(message -> message.type() != 'F').allMatch(message -> message.text().contains("pg_proc") && message.text().contains("lo_creat")),
                    "no statement carries the large object itself: " + own);
                assertEquals(before[0] + 1, largeObjects(connection), "a large object was really created");
            }
            connection.rollback();
        });
        assertFalse(wire.isEmpty());
        assertTrue(wire.stream().filter(message -> message.type() == 'F').count() >= 3, "lo_creat, lo_open and lowrite at least: " + wire);
    }

    @Test
    void theDriverLooksATypeUpOnTheWireAndTheTapSeesTheText() throws Exception {
        try (Connection connection = real.getConnection(); Statement statement = connection.createStatement()) {
            statement.execute("create type wire_mood as enum ('ok', 'bad')");
        }
        List<WireTap.Message> wire = during(connection -> {
            try (Statement statement = connection.createStatement(); ResultSet rows = statement.executeQuery("select 'ok'::wire_mood as x")) {
                rows.next();
                assertEquals("ok", rows.getString(1));
                assertEquals("wire_mood", rows.getMetaData().getColumnTypeName(1));
            }
        });
        // the lookup of a type by its OID names only the catalog tables, and the text counts as the class the sweep allows
        long lookups = wire.stream().filter(message -> message.text().contains("pg_type") && TypeLookup.is(message.text())).count();
        assertTrue(lookups >= 1, "a type lookup of the driver was seen: " + wire);
    }

    private static long largeObjects(Connection connection) throws Exception {
        try (Statement statement = connection.createStatement(); ResultSet rows = statement.executeQuery("select count(*) from pg_largeobject_metadata")) {
            rows.next();
            return rows.getLong(1);
        }
    }
}
