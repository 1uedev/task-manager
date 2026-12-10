package taskmanager.assist;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.sql.Connection;
import java.sql.DatabaseMetaData;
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
 * TASK-159, F2 (separate review C2): the class of driver SQL the measurement lets pass without a recording is named by what the
 * text reads, and the naming is itself checked: the real lookup of the driver is in it, and the texts the earlier, broader rule
 * ({@code SELECT ... FROM pg_catalog.pg_type ...} by its beginning, anywhere in the text) let through are not.
 */
class TypeLookupTest {
    private static WireTap tap;
    private static DataSource real;
    private static Connection plain;

    @BeforeAll
    static void setUp() throws Exception {
        tap = WireTap.to(TestDatabase.createEmptyDatabase());
        real = new DriverManagerDataSource(tap.url(), TestDatabase.username(), TestDatabase.password());
        plain = real.getConnection();
        try (Statement statement = plain.createStatement()) {
            statement.execute("create table lookup_table (id int)");
            statement.execute("create function lookup_fn() returns int language sql as 'select 1'");
            statement.execute("create type lookup_mood as enum ('ok', 'bad')");
        }
    }

    @AfterAll
    static void tearDown() throws Exception {
        plain.close();
        tap.close();
    }

    private static List<String> wireDuring(Work work) throws Exception {
        try (Connection connection = real.getConnection()) {
            int from = tap.mark();
            work.run(connection);
            return tap.between(from, tap.mark()).stream().map(WireTap.Message::text).toList();
        }
    }

    private interface Work {
        void run(Connection connection) throws Exception;
    }

    @Test
    void theRealLookupOfTheDriverIsOneAndSoIsTheLookupByName() throws Exception {
        List<String> byOid = wireDuring(connection -> {
            try (Statement statement = connection.createStatement(); ResultSet rows = statement.executeQuery("select 'ok'::lookup_mood")) {
                rows.next();
                rows.getMetaData().getColumnTypeName(1);
            }
        });
        List<String> lookups = byOid.stream().filter(text -> text.contains("pg_type")).toList();
        assertFalse(lookups.isEmpty(), "the driver looked a type up: " + byOid);
        for (String text : lookups) {
            assertTrue(TypeLookup.is(plain, text), text);
        }
        // by name, with the schema of the search path ({@code getTypeInfo(String, ...)} of the type cache of the driver)
        List<String> byName = wireDuring(connection -> {
            try (var prepared = connection.prepareStatement("select ?::lookup_mood[]")) {
                prepared.setNull(1, java.sql.Types.ARRAY, "lookup_mood");
            } catch (java.sql.SQLException unusable) {
                // only the text on the wire counts
            }
        });
        for (String text : byName) {
            if (text.contains("pg_type")) {
                assertTrue(TypeLookup.is(plain, text), text + " -> " + ReadsSql.safely(text));
            }
        }
    }

    @Test
    void aTextThatReadsAnythingElseOrCallsAFunctionOfTheApplicationIsNotOne() throws Exception {
        // the query of getTypeInfo reads the catalog of columns and tables too
        List<String> typeInfo = wireDuring(connection -> {
            DatabaseMetaData data = connection.getMetaData();
            data.getTypeInfo().close();
        });
        // (the driver also looks a type up while it answers: only the text that reads the table catalog is the metadata query)
        List<String> typeInfoTexts = typeInfo.stream().filter(text -> text.contains("pg_class")).toList();
        assertFalse(typeInfoTexts.isEmpty(), "getTypeInfo ran a query that reads pg_class: " + typeInfo);
        for (String text : typeInfoTexts) {
            assertFalse(TypeLookup.is(plain, text), "getTypeInfo is a metadata query, not a type lookup: " + text);
        }
        for (String text : List.of(
            "select * from lookup_table",
            "select typname from pg_catalog.pg_type, lookup_table",
            "select typname from pg_type join pg_class on true",
            "select lookup_fn() from pg_type",
            "select typname from pg_type where oid = lookup_fn()",
            "select 1 from pg_type where oid in (select id from lookup_table)",
            "delete from pg_type",
            "insert into lookup_table select oid from pg_type",
            "select 'pg_type' /* pg_namespace */ from lookup_table",
            "select typname from pg_type; select * from lookup_table",
            "with x as (delete from lookup_table returning id) select typname from pg_type",
            "select typname from pg_type for update",
            "select typname from pg_type for share",
            "select typname from pg_type for no key update",
            "select typname from pg_type for key share",
            "")) {
            assertFalse(TypeLookup.is(plain, text), text);
        }
    }
}
