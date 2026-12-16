package taskmanager.assist;

import static org.junit.jupiter.api.Assertions.assertEquals;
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

    @Test
    void theDriverParsesAndDescribesEachStatementOfATextWithSeveralStatementsOnItsOwn() throws Exception {
        String several = "select ?::int; select ?::text";
        try (Connection connection = observed.getConnection(); PreparedStatement statement = connection.prepareStatement(several)) {
            int from = tap.mark();
            HeldStatements.record();
            ResultSetMetaData described = statement.getMetaData();
            int to = tap.mark();
            HeldStatements.recordedReads();
            List<WireTap.Message> wire = tap.between(from, to);
            // measured: the flow of the driver is a P and a D for each statement of the text (or for none of them), each with its own text
            long parses = wire.stream().filter(message -> message.type() == 'P').count();
            long describes = wire.stream().filter(message -> message.type() == 'D').count();
            assertEquals(parses, describes, "a describe for every parse: " + wire);
            JdbcSurfaceTest.Accounted accounted = JdbcSurfaceTest.account(wire, List.of(), "PreparedStatement.getMetaData", several, true);
            assertEquals(List.of(), accounted.violations(), "each part is granted as its own describe: " + wire);
            assertEquals((int) parses, accounted.describes());
            assertTrue(parses >= 1 || described == null, "the driver sent at least one parse for the metadata");
        }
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
        }
    }
}
