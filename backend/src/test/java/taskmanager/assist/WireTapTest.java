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
        try (Connection plain = real.getConnection()) {
            long lookups = wire.stream().filter(message -> message.text().contains("pg_type") && TypeLookup.is(plain, message.text())).count();
            assertTrue(lookups >= 1, "a type lookup of the driver was seen: " + wire);
        }
    }

    private static long largeObjects(Connection connection) throws Exception {
        try (Statement statement = connection.createStatement(); ResultSet rows = statement.executeQuery("select count(*) from pg_largeobject_metadata")) {
            rows.next();
            return rows.getLong(1);
        }
    }
}
