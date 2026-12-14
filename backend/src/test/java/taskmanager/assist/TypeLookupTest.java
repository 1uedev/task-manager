package taskmanager.assist;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import javax.sql.DataSource;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import taskmanager.TestDatabase;

/**
 * TASK-159, F2 (separate review C2, N1 of the recheck): the class of driver SQL the measurement lets pass without a recording is
 * the fixed list of the lookups of the type cache of the driver, and the list is itself checked: the real lookups of the driver are
 * in it, every entry is a text of the driver class in use, every text of that class that reads {@code pg_type} is part of an
 * entry, and the texts the earlier rules (by the beginning of a text, then by what it reads) let through are not.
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
            assertTrue(TypeLookup.is(text), text);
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
                assertTrue(TypeLookup.is(text), text + " -> " + ReadsSql.safely(text));
            }
        }
    }

    /**
     * TASK-159, N1 of the recheck: the texts the rule by what a text reads let through although none of them is a lookup of the
     * driver: a table of the application behind a comment that ends at a carriage return, a table of the application through a
     * system function, a change of the session, a read of a file and a table of the application called {@code pg_type} in another
     * schema. Each reads like a lookup (only {@code pg_type}) as far as the reading of the text can tell.
     */
    @Test
    void theTextsAnEarlierRuleLetThroughAreNotALookup() throws Exception {
        for (String text : List.of(
            "select t.oid from pg_catalog.pg_type t --\r join lookup_table s on true",
            "select t.oid from pg_catalog.pg_type t -- a comment\r join lookup_table s on true",
            "select query_to_xml('select id from lookup_table', true, true, '') from pg_catalog.pg_type limit 1",
            "select set_config('search_path', 'x', false) from pg_catalog.pg_type limit 1",
            "select pg_read_file('postgresql.conf') from pg_catalog.pg_type limit 1",
            "select * from public.pg_type",
            "select * from lookup_schema.pg_type",
            "select typname from pg_catalog.pg_type where oid = $1 and typname in (select current_setting('x'))")) {
            assertFalse(TypeLookup.is(text), text);
        }
    }

    /** A lookup of the driver is one in any layout the driver or its parameters take, and no change of the text makes another one. */
    @Test
    void aTemplateIsOneInEveryLayoutAndNoChangeOfItsTextIsStillOne() {
        assertEquals(8, TypeLookup.templates().size());
        for (String template : TypeLookup.templates()) {
            // as the wire shows it: numbered parameters, other white space, a closing semicolon
            AtomicInteger number = new AtomicInteger();
            String wire = java.util.regex.Pattern.compile("\\?").matcher(template).replaceAll(match -> "\\$" + number.incrementAndGet());
            assertTrue(TypeLookup.is(wire), wire);
            assertTrue(TypeLookup.is(wire.replace(" ", "  \n\t ") + ";"), wire);
            assertTrue(TypeLookup.is(template), template);
            // every change of the text is no lookup: an addition at either end, a comment, another schema or table, a function
            for (String changed : List.of(template + " --", "/* x */ " + template, template + " FOR UPDATE", template + " UNION SELECT 1",
                template.replace("pg_catalog.pg_type", "public.pg_type"), template.replace("pg_catalog.", ""),
                template.replace("SELECT ", "SELECT query_to_xml('select 1', true, true, ''), "), template.replace(" WHERE ", " --\r WHERE "),
                template.replace("current_schemas(true)", "current_schemas(false)"), template.toLowerCase(java.util.Locale.ROOT),
                template.replace("= ?", "= 1"))) {
                if (!changed.equals(template)) {
                    assertFalse(TypeLookup.is(changed), changed);
                }
            }
        }
        assertFalse(TypeLookup.is(null));
        assertFalse(TypeLookup.is(""));
    }

    /**
     * TASK-160, H2: the numbers of the parameters are part of what a lookup is. The driver sends {@code $1} to {@code $n} in the
     * order the parameters stand; a text with other numbers is no lookup of the driver, however alike (the Codex report showed the
     * first template accepted with {@code $1} and with {@code $2}, because the normalization threw the numbers away).
     */
    @Test
    void theNumbersOfTheParametersRunFromOneInOrderOrTheTextIsNoLookup() {
        for (String template : TypeLookup.templates()) {
            int count = (int) template.chars().filter(c -> c == '?').count();
            assertTrue(count >= 1, template);
            assertTrue(TypeLookup.is(numbered(template, 1, false)), "in order from 1: " + template);
            // shifted: $2.. or $0..
            assertFalse(TypeLookup.is(numbered(template, 2, false)), "from 2: " + template);
            assertFalse(TypeLookup.is(numbered(template, 0, false)), "from 0: " + template);
            assertFalse(TypeLookup.is(numbered(template, 10, false)), "from 10: " + template);
            assertFalse(TypeLookup.is(numbered(template, 1, false).replaceFirst("\\$1(?![0-9])", "\\$01")), "a leading zero: " + template);
            if (count >= 2) {
                // the same number again, numbers that skip one, numbers in another order
                assertFalse(TypeLookup.is(template.replaceAll("\\?", "\\$1")), "all $1: " + template);
                assertFalse(TypeLookup.is(numbered(template, 1, true)), "reversed: " + template);
                assertFalse(TypeLookup.is(skipping(template)), "skipping $2: " + template);
            }
        }
        // the layout and the closing semicolon do not matter, the numbers do
        assertTrue(TypeLookup.is(numbered(TypeLookup.templates().get(2), 1, false).replace(" ", "\n ") + " ;"));
        assertFalse(TypeLookup.is(numbered(TypeLookup.templates().get(2), 2, false).replace(" ", "\n ") + " ;"));
        assertEquals("select ? from t where a = ? and b = ?", TypeLookup.normalize("select $1 from t where a = $2 and b = $3"));
        assertEquals("select $2 from t where a = $1", TypeLookup.normalize("select $2 from t where a = $1"));
    }

    /** The {@code ?} of the template as {@code $first}, {@code $first + 1}, ... (or counting down from {@code $first + n - 1} when reversed). */
    private static String numbered(String template, int first, boolean reversed) {
        int count = (int) template.chars().filter(c -> c == '?').count();
        AtomicInteger number = new AtomicInteger();
        return java.util.regex.Pattern.compile("\\?").matcher(template)
            .replaceAll(match -> "\\$" + (reversed ? first + count - 1 - number.getAndIncrement() : first + number.getAndIncrement()));
    }

    /** Numbers {@code $1}, {@code $3}, {@code $4}, ...: one number missing in the middle. */
    private static String skipping(String template) {
        AtomicInteger number = new AtomicInteger();
        return java.util.regex.Pattern.compile("\\?").matcher(template).replaceAll(match -> "\\$" + (number.incrementAndGet() == 1 ? 1 : number.get() + 1));
    }

    /**
     * The list is the driver's: every template is a text of {@code org.postgresql.jdbc.TypeInfoCache} of the driver on the class
     * path (as a constant, or as the constants it is built from, which follow each other), and every constant of that class that
     * names {@code pg_type} is part of a template. A new text of a new driver therefore turns this red.
     */
    @Test
    void everyTemplateIsATextOfTheDriverAndEveryTextOfTheDriverThatReadsTypesIsPartOfATemplate() throws Exception {
        List<String> constants = driverConstants();
        String pool = constants.stream().map(TypeLookupTest::squeeze).collect(java.util.stream.Collectors.joining());
        for (String template : TypeLookup.templates()) {
            assertTrue(pool.contains(squeeze(template)), "not a text of the driver: " + template);
        }
        int reading = 0;
        for (String constant : constants) {
            String text = squeeze(constant);
            if (text.toUpperCase(java.util.Locale.ROOT).startsWith("SELECT") || text.contains("pg_type")) {
                if (text.contains("pg_type") || text.contains("pg_catalog")) {
                    reading++;
                    assertTrue(TypeLookup.templates().stream().anyMatch(template -> squeeze(template).contains(text)), "a text of the driver that is part of no template: " + constant);
                }
            }
        }
        assertTrue(reading >= 9, "the constants that name the type catalog were found: " + reading);
    }

    /** White space and semicolons removed: the layout of the driver's own source text does not matter. */
    private static String squeeze(String text) {
        return text.replaceAll("[\\s;]+", "");
    }

    /** The string constants of the class file (CONSTANT_Utf8 of its pool), in the order of the pool. */
    private static List<String> driverConstants() throws Exception {
        try (java.io.InputStream stream = org.postgresql.jdbc.PgConnection.class.getClassLoader().getResourceAsStream("org/postgresql/jdbc/TypeInfoCache.class");
             java.io.DataInputStream in = new java.io.DataInputStream(stream)) {
            in.readInt();
            in.readUnsignedShort();
            in.readUnsignedShort();
            int count = in.readUnsignedShort();
            List<String> constants = new java.util.ArrayList<>();
            for (int i = 1; i < count; i++) {
                int tag = in.readUnsignedByte();
                switch (tag) {
                    case 1 -> constants.add(in.readUTF());
                    case 3, 4, 9, 10, 11, 12, 17, 18 -> in.skipNBytes(4);
                    case 5, 6 -> {
                        in.skipNBytes(8);
                        i++;
                    }
                    case 7, 8, 16, 19, 20 -> in.skipNBytes(2);
                    case 15 -> in.skipNBytes(3);
                    default -> throw new IllegalStateException("constant pool tag " + tag);
                }
            }
            return constants;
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
            assertFalse(TypeLookup.is(text), "getTypeInfo is a metadata query, not a type lookup: " + text);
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
            assertFalse(TypeLookup.is(text), text);
        }
    }
}
