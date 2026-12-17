package taskmanager.assist;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSetMetaData;
import java.util.ArrayList;
import java.util.List;
import javax.sql.DataSource;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import taskmanager.TestDatabase;

/**
 * TASK-162, F3 (Codex report on TASK-161): the exception that lets a parse and a describe of a prepared statement pass the accounting
 * is granted for the parse <em>instance</em> the describe resolves to, on the same connection, and not for a name and a text. Every
 * flow here is built by a real {@link WireTap.Session} from frontend payloads, so the messages carry the connection and the instance
 * the tap gives them; a hand built message with no instance would hide the very difference these cases are about.
 *
 * <p>The class of the difference: what can make a {@code D} of the same name and text describe another statement than the {@code P}
 * of the call. The protocol has four causes and each has a case: the next parse of the unnamed statement replaces it, a closed name
 * is parsed again, a simple query destroys the unnamed statement, and another connection uses the same name. The control for each
 * is the flow that is a describe. The last test measures the flow of the driver for a prepared text with several statements.
 */
class DescribeFlowTest {
    private static final String SQL = "select ?::int, ?::text";
    private static final String TEXT = "select $1::int, $2::text";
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
        tap.close();
    }

    private static byte[] cstrings(String... parts) {
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        for (String part : parts) {
            out.writeBytes(part.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            out.write(0);
        }
        return out.toByteArray();
    }

    private static byte[] kind(char kind, String name) {
        byte[] text = cstrings(name);
        byte[] all = new byte[text.length + 1];
        all[0] = (byte) kind;
        System.arraycopy(text, 0, all, 1, text.length);
        return all;
    }

    /** What one connection sent, in order, as the tap notes it. */
    private static final class Connected {
        private final WireTap.Session session = new WireTap.Session();
        private final List<WireTap.Message> sent = new ArrayList<>();

        Connected parse(String name, String text) {
            sent.addAll(session.note('P', cstrings(name, text, "")));
            return this;
        }

        Connected describe(String name) {
            sent.addAll(session.note('D', kind('S', name)));
            return this;
        }

        Connected close(String name) {
            sent.addAll(session.note('C', kind('S', name)));
            return this;
        }

        Connected query(String text) {
            sent.addAll(session.note('Q', cstrings(text)));
            return this;
        }
    }

    private static JdbcSurfaceTest.Accounted accounted(List<WireTap.Message> wire) {
        return JdbcSurfaceTest.account(wire, List.of(), "PreparedStatement.getMetaData", SQL, true);
    }

    @Test
    void theFlowThatIsADescribeIsGrantedOnceAndNothingElseInThatConnectionIsNeeded() {
        Connected one = new Connected().parse("", TEXT).describe("");
        JdbcSurfaceTest.Accounted accounted = accounted(one.sent);
        assertEquals(List.of(), accounted.violations());
        assertEquals(1, accounted.describes());
        Connected named = new Connected().parse("S_1", TEXT).describe("S_1");
        assertEquals(List.of(), accounted(named.sent).violations());
        assertEquals(1, accounted(named.sent).describes());
    }

    @Test
    void theUnnamedStatementTheNextParseReplacedIsNotTheOneTheDescribeResolvesTo() {
        // P("", A), P("", A), D(""): the server replaced the first statement at the second parse, the describe is of the second one
        Connected flow = new Connected().parse("", TEXT).parse("", TEXT).describe("");
        JdbcSurfaceTest.Accounted accounted = accounted(flow.sent);
        assertEquals(1, accounted.describes(), "one describe is granted, to the parse that is still the statement");
        assertEquals(1, accounted.violations().size(), "the replaced parse stays a violation: " + accounted.violations());
        // the same with a describe in between: both parses are described by the instance they had at that moment
        Connected both = new Connected().parse("", TEXT).describe("").parse("", TEXT).describe("");
        assertEquals(2, accounted(both.sent).describes());
        assertEquals(List.of(), accounted(both.sent).violations());
    }

    @Test
    void aNameClosedAndParsedAgainIsAnotherStatement() {
        // P(S_1, A), C(S_1), P(S_1, A), D(S_1)
        Connected flow = new Connected().parse("S_1", TEXT).close("S_1").parse("S_1", TEXT).describe("S_1");
        JdbcSurfaceTest.Accounted accounted = accounted(flow.sent);
        assertEquals(1, accounted.describes());
        assertEquals(1, accounted.violations().size(), "the closed instance is no described statement: " + accounted.violations());
        // a describe between the first parse and the close covers the first instance, and the second one is covered by its own
        Connected each = new Connected().parse("S_1", TEXT).describe("S_1").close("S_1").parse("S_1", TEXT).describe("S_1");
        assertEquals(2, accounted(each.sent).describes());
        assertEquals(List.of(), accounted(each.sent).violations());
        // a describe after the close, with no new parse, resolves to nothing: the closed statement is gone
        Connected closed = new Connected().parse("S_1", TEXT).close("S_1").describe("S_1");
        JdbcSurfaceTest.Accounted afterClose = accounted(closed.sent);
        assertEquals(0, afterClose.describes(), "the parse is not described by a describe of the closed name");
        assertTrue(afterClose.violations().stream().anyMatch(violation -> violation.contains("whose text the tap never saw")), afterClose.violations().toString());
    }

    @Test
    void aSimpleQueryDestroysTheUnnamedStatementSoALaterDescribeResolvesToNothing() {
        Connected flow = new Connected().parse("", TEXT).query("select 99").describe("");
        JdbcSurfaceTest.Accounted accounted = accounted(flow.sent);
        assertEquals(0, accounted.describes(), "the parse is not described: the statement is gone");
        assertTrue(accounted.violations().stream().anyMatch(violation -> violation.contains("whose text the tap never saw")), accounted.violations().toString());
        assertTrue(accounted.violations().size() >= 2, "the parse, the simple query and the describe are each named: " + accounted.violations());
    }

    @Test
    void theSameNameAndTextOnAnotherConnectionIsNotTheSameStatement() {
        // the first connection parsed S_1 before the call; the parse of the call is on the second connection, its describe on the first
        Connected first = new Connected().parse("S_1", TEXT);
        Connected second = new Connected();
        int firstFrom = first.sent.size();
        second.parse("S_1", TEXT);
        first.describe("S_1");
        WireTap.Message parse = second.sent.get(0);
        WireTap.Message describe = first.sent.get(firstFrom);
        assertEquals(parse.instance(), describe.instance(), "both are the first instance of their connection: only the connection tells them apart");
        assertEquals(parse.target(), describe.target().substring(2), "the same name");
        JdbcSurfaceTest.Accounted accounted = accounted(List.of(parse, describe));
        assertEquals(0, accounted.describes(), "a D of another connection describes nothing of this parse");
        assertEquals(1, accounted.violations().size(), accounted.violations().toString());
        // the other way round: the parse on the first connection, the describe on the second
        Connected third = new Connected().parse("S_1", TEXT);
        Connected fourth = new Connected().parse("S_1", TEXT);
        int fromFourth = fourth.sent.size();
        fourth.describe("S_1");
        assertEquals(0, accounted(List.of(third.sent.get(0), fourth.sent.get(fromFourth))).describes());
        // the control: both on one connection
        Connected one = new Connected().parse("S_1", TEXT).describe("S_1");
        assertEquals(1, accounted(one.sent).describes());
    }

    /**
     * What a window of a text with several statements must show to prove "each part is parsed and described" (TASK-163, F3): exactly
     * one {@code P} for each expected text, each followed by a {@code D} of that very parse instance, and no other {@code P} or {@code D}.
     * Texts are compared stripped, like the accounting does per part: the driver sends the second part with the blank that followed the
     * semicolon (measured, see the test of the driver). Returns the reasons it does not, empty when it does. A window with one pair, with none, or with two pairs of the same text is
     * therefore a problem, whatever the counts of parses and describes say.
     */
    static List<String> pairProblems(List<WireTap.Message> wire, List<String> expectedTexts) {
        List<String> problems = new ArrayList<>();
        List<WireTap.Message> parses = wire.stream().filter(message -> message.type() == 'P').toList();
        List<WireTap.Message> describes = wire.stream().filter(message -> message.type() == 'D').toList();
        if (parses.size() != expectedTexts.size()) {
            problems.add(parses.size() + " parses, expected " + expectedTexts.size() + ": " + wire);
        }
        if (describes.size() != expectedTexts.size()) {
            problems.add(describes.size() + " describes, expected " + expectedTexts.size() + ": " + wire);
        }
        List<String> missing = new ArrayList<>(expectedTexts);
        for (WireTap.Message parse : parses) {
            boolean described = describes.stream().anyMatch(describe -> describe.session() == parse.session()
                && describe.instance() == parse.instance() && describe.target().equals("S:" + parse.target())
                && describe.text().equals(parse.text()) && wire.indexOf(describe) > wire.indexOf(parse));
            if (!described) {
                problems.add("the parse " + parse.text() + " has no describe of its own instance after it");
            }
            if (!missing.remove(parse.text().strip())) {
                problems.add("the parse " + parse.text() + " is not an expected text, or its text came twice");
            }
        }
        if (!missing.isEmpty()) {
            problems.add("no parse of " + missing);
        }
        return problems;
    }

    @Test
    void theDriverParsesAndDescribesEachStatementOfATextWithSeveralStatementsAsTwoPairsWithTheirOwnTexts() throws Exception {
        String several = "select ?::int; select ?::text";
        List<String> texts = List.of("select $1::int", "select $1::text");
        try (Connection connection = observed.getConnection(); PreparedStatement statement = connection.prepareStatement(several)) {
            int from = tap.mark();
            HeldStatements.record();
            ResultSetMetaData described = statement.getMetaData();
            int to = tap.mark();
            HeldStatements.recordedReads();
            List<WireTap.Message> wire = tap.between(from, to);
            assertTrue(described != null, "the driver describes the statement: no null answer stands for a flow that never ran");
            // measured: the flow of the driver is a P and a D for each statement of the text, each pair with its own text; the second one
            // carries the blank that followed the semicolon, the accepted whitespace difference of the per part comparison
            assertTrue(wire.stream().anyMatch(message -> message.type() == 'P' && message.text().equals(" select $1::text")), "the blank is on the wire: " + wire);
            assertEquals(List.of(), pairProblems(wire, texts), "two pairs with the two texts of the parts: " + wire);
            JdbcSurfaceTest.Accounted accounted = JdbcSurfaceTest.account(wire, List.of(), "PreparedStatement.getMetaData", several, true);
            assertEquals(List.of(), accounted.violations(), "each part is granted as its own describe: " + wire);
            assertEquals(2, accounted.describes(), "exactly the two parts");
        }
    }

    /** The negative cases of the pair proof: a window it must refuse, built by a real session from frontend payloads. */
    @Test
    void theProofOfTwoPairsRefusesAnEmptyWindowASinglePairAndTwoPairsOfTheSameText() {
        List<String> texts = List.of("select $1::int", "select $1::text");
        // the control: two pairs with the two texts, in the order of the driver and with both parses before both describes
        Connected both = new Connected().parse("S_1", texts.get(0)).describe("S_1").parse("S_2", texts.get(1)).describe("S_2");
        assertEquals(List.of(), pairProblems(both.sent, texts));
        Connected crossed = new Connected().parse("S_1", texts.get(0)).parse("S_2", texts.get(1)).describe("S_1").describe("S_2");
        assertEquals(List.of(), pairProblems(crossed.sent, texts));
        // an empty window (the case of a getMetaData that returned null or never reached the wire)
        assertFalse(pairProblems(new Connected().sent, texts).isEmpty(), "an empty window proves nothing");
        // a single pair
        Connected single = new Connected().parse("S_1", texts.get(0)).describe("S_1");
        assertFalse(pairProblems(single.sent, texts).isEmpty(), "one pair is one part");
        // two pairs with the same text
        Connected twice = new Connected().parse("S_1", texts.get(0)).describe("S_1").parse("S_2", texts.get(0)).describe("S_2");
        assertFalse(pairProblems(twice.sent, texts).isEmpty(), "the second part has a text of its own");
        // equal counts without a describe of the instance (a describe of a name the parse of that moment does not carry)
        Connected otherName = new Connected().parse("S_1", texts.get(0)).parse("S_2", texts.get(1)).describe("S_1").describe("S_1");
        assertFalse(pairProblems(otherName.sent, texts).isEmpty(), "the second parse is described by no D of its own");
        // two parses and describes, but an extra parse of a foreign text
        Connected extra = new Connected().parse("S_1", texts.get(0)).describe("S_1").parse("S_2", texts.get(1)).describe("S_2")
            .parse("S_3", "select 1").describe("S_3");
        assertFalse(pairProblems(extra.sent, texts).isEmpty(), "a third pair is no part of the text");
    }

    /**
     * Each condition of the pair proof refused on its own (TASK-165, H2): a window that satisfies every condition but one is refused for
     * that one, and the window with the condition restored is accepted. The order of the window (a {@code D} listed before its
     * {@code P}), the session (a {@code D} of another connection with the same name, text and instance number) and the parse instance
     * (a {@code D} of the first parse of a name that the window's parse of the same name replaced).
     */
    @Test
    void theProofOfPairsRefusesAnOutOfOrderDescribeADescribeOfAnotherSessionAndOneOfAnotherParseInstanceEachOnItsOwn() {
        String text = "select $1::int";
        List<String> expected = List.of(text);
        // the order alone: the same messages of one valid flow, the describe listed first
        Connected ordered = new Connected().parse("S_1", text).describe("S_1");
        assertEquals(List.of(), pairProblems(ordered.sent, expected), "control: the describe after its parse");
        List<String> outOfOrder = pairProblems(List.of(ordered.sent.get(1), ordered.sent.get(0)), expected);
        assertEquals(1, outOfOrder.size(), outOfOrder.toString());
        assertTrue(outOfOrder.get(0).contains("has no describe of its own instance after it"), outOfOrder.toString());
        // the session alone: the describe is of another connection that parsed the same name and text (the same instance number)
        Connected here = new Connected().parse("S_1", text);
        Connected there = new Connected().parse("S_1", text).describe("S_1");
        WireTap.Message parseHere = here.sent.get(0);
        WireTap.Message parseThere = there.sent.get(0);
        WireTap.Message describeThere = there.sent.get(1);
        assertEquals(parseHere.instance(), describeThere.instance(), "the same instance number");
        assertEquals(parseHere.text(), describeThere.text(), "the same text");
        assertEquals("S:" + parseHere.target(), describeThere.target(), "the same name");
        assertNotEquals(parseHere.session(), describeThere.session(), "only the connection differs");
        assertEquals(List.of(), pairProblems(List.of(parseThere, describeThere), expected), "control: the describe of the connection of the parse");
        List<String> foreignSession = pairProblems(List.of(parseHere, describeThere), expected);
        assertEquals(1, foreignSession.size(), foreignSession.toString());
        assertTrue(foreignSession.get(0).contains("has no describe of its own instance after it"), foreignSession.toString());
        // the parse instance alone: the window holds the second parse of S_1 and the describe of the first one
        Connected replaced = new Connected().parse("S_1", text).describe("S_1").close("S_1").parse("S_1", text).describe("S_1");
        List<WireTap.Message> parses = replaced.sent.stream().filter(message -> message.type() == 'P').toList();
        List<WireTap.Message> describes = replaced.sent.stream().filter(message -> message.type() == 'D').toList();
        assertEquals(2, parses.size());
        assertEquals(2, describes.size());
        assertNotEquals(parses.get(1).instance(), describes.get(0).instance(), "two parse instances of one name and text");
        assertEquals(parses.get(1).session(), describes.get(0).session());
        assertEquals("S:" + parses.get(1).target(), describes.get(0).target());
        assertEquals(parses.get(1).text(), describes.get(0).text());
        assertEquals(List.of(), pairProblems(List.of(parses.get(1), describes.get(1)), expected), "control: the describe of the second instance");
        List<String> otherInstance = pairProblems(List.of(parses.get(1), describes.get(0)), expected);
        assertEquals(1, otherInstance.size(), otherInstance.toString());
        assertTrue(otherInstance.get(0).contains("has no describe of its own instance after it"), otherInstance.toString());
    }

    /**
     * The split at the semicolon (TASK-162, F3) is the one of the whole accounting, and it is applied to both sides alike: the text
     * of a message and the prepared text. A semicolon inside a literal therefore splits the text of the message and the prepared text
     * at the same place, every part equals a part of the prepared text, and the describe stays a describe (no violation). What it
     * changes is the count: {@code describes} counts parts, here two for one parse. Measured, so that nobody reads the count as the
     * number of parses.
     */
    @Test
    void aSemicolonInsideALiteralOfThePreparedTextSplitsBothSidesAlikeAndTheCountIsPerPart() throws Exception {
        String sql = "select ';'::text";
        try (Connection connection = observed.getConnection(); PreparedStatement statement = connection.prepareStatement(sql)) {
            int from = tap.mark();
            HeldStatements.record();
            statement.getMetaData();
            int to = tap.mark();
            HeldStatements.recordedReads();
            List<WireTap.Message> wire = tap.between(from, to);
            assertEquals(1, wire.stream().filter(message -> message.type() == 'P').count(), "the driver parses the whole text once: " + wire);
            assertTrue(wire.stream().anyMatch(message -> message.type() == 'P' && message.text().equals(sql)), "as one text: " + wire);
            JdbcSurfaceTest.Accounted accounted = JdbcSurfaceTest.account(wire, List.of(), "PreparedStatement.getMetaData", sql, true);
            assertEquals(List.of(), accounted.violations());
            assertEquals(2, accounted.describes(), "counted per part of the split");
            // a describe of another text with a semicolon is still no describe of this parse
            WireTap.Message other = new WireTap.Message('P', "select ';'::int", 0, "S_9");
            // the part "select '" is part of the prepared text but is not described, the part "'::int" is no part of it: two violations
            List<String> foreign = JdbcSurfaceTest.account(List.of(other), List.of(), "PreparedStatement.getMetaData", sql, true).violations();
            assertEquals(2, foreign.size(), "a parse of another text with a semicolon in a literal is no describe of this one: " + foreign);
            // the accepted difference (TASK-163, F3; named limit N6 of TASK-162): the comparison is per part and each part is stripped, so a
            // literal that differs from the prepared one only in the space around its semicolon gives the same two parts. It is accepted
            // on purpose and counted per part: both parts are described, none is a violation
            Connected spaced = new Connected().parse("S_1", "select ' ; '::text").describe("S_1");
            JdbcSurfaceTest.Accounted accepted = JdbcSurfaceTest.account(spaced.sent, List.of(), "PreparedStatement.getMetaData", sql, true);
            assertEquals(List.of(), accepted.violations(), "the space around the semicolon in the literal is accepted: " + accepted.violations());
            assertEquals(2, accepted.describes(), "counted per part, two for one parse");
            // a literal with other content is no accepted difference
            Connected other2 = new Connected().parse("S_1", "select 'x'::text").describe("S_1");
            assertFalse(JdbcSurfaceTest.account(other2.sent, List.of(), "PreparedStatement.getMetaData", sql, true).violations().isEmpty(),
                "another literal is a violation");
        }
    }
}
