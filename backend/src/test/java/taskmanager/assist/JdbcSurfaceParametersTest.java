package taskmanager.assist;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.StringReader;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.math.BigDecimal;
import java.sql.Blob;
import java.sql.CallableStatement;
import java.sql.Clob;
import java.sql.Connection;
import java.sql.JDBCType;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import javax.sql.DataSource;
import javax.sql.rowset.serial.SerialBlob;
import javax.sql.rowset.serial.SerialClob;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import taskmanager.TestDatabase;

/**
 * TASK-159, F2 (separate review C1 and C2): the parameter setters of a prepared and a callable statement, the one place where the
 * driver creates a large object from a value ({@code setBlob}, {@code setClob}, {@code setNClob} with a stream, a reader or a
 * foreign object, and {@code setObject} with such a value or with the target type BLOB, CLOB or NCLOB). It does so through the
 * function call interface and not through a statement, so neither the recording nor {@code pg_stat_activity} shows it.
 *
 * <p>Two proofs, both measured on the wire ({@link WireTap}) and in {@code pg_largeobject_metadata}:
 * <ol>
 *   <li>every named way to create a large object really creates one while nothing is recorded (the measurement can see it), and is
 *       refused before the driver call while recording, with no function call on the wire and no large object created;</li>
 *   <li>a grid over every constant of {@link Types}, every value kind the setters accept and every setter that takes a type
 *       ({@code setObject} with {@code int}, with {@code SQLType}, with a scale, {@code setNull} with and without a type name):
 *       while recording, each call is refused or sends nothing but the lookup of a type, and no function call, and creates no large
 *       object.</li>
 * </ol>
 */
class JdbcSurfaceParametersTest {
    private static WireTap tap;
    private static DataSource real;
    private static DataSource observed;
    private static Connection plain;

    @BeforeAll
    static void setUp() throws Exception {
        tap = WireTap.to(TestDatabase.createEmptyDatabase());
        real = new DriverManagerDataSource(tap.url(), TestDatabase.username(), TestDatabase.password());
        try (Connection connection = real.getConnection(); Statement statement = connection.createStatement()) {
            statement.execute("create type param_mood as enum ('ok', 'bad')");
        }
        observed = (DataSource) new HeldStatements().postProcessAfterInitialization(real, "dataSource");
        plain = real.getConnection();
    }

    @AfterAll
    static void tearDown() throws Exception {
        HeldStatements.recordedReads();
        plain.close();
        tap.close();
    }

    private interface Setter {
        void set(PreparedStatement statement) throws SQLException;
    }

    private static long largeObjects(Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement(); ResultSet rows = statement.executeQuery("select count(*) from pg_largeobject_metadata")) {
            rows.next();
            return rows.getLong(1);
        }
    }

    /** One way to put a value into a parameter, with the values made fresh for every use (a stream is read only once). */
    private static Map<String, Setter> largeObjectSetters() {
        Map<String, Setter> setters = new LinkedHashMap<>();
        Supplier<ByteArrayInputStream> stream = () -> new ByteArrayInputStream(new byte[] { 1, 2, 3 });
        Supplier<StringReader> reader = () -> new StringReader("abc");
        setters.put("setBlob(InputStream)", statement -> statement.setBlob(1, stream.get()));
        setters.put("setBlob(InputStream, long)", statement -> statement.setBlob(1, stream.get(), 3L));
        setters.put("setBlob(Blob)", statement -> statement.setBlob(1, blob()));
        setters.put("setClob(Reader)", statement -> statement.setClob(1, reader.get()));
        setters.put("setClob(Reader, long)", statement -> statement.setClob(1, reader.get(), 3L));
        setters.put("setClob(Clob)", statement -> statement.setClob(1, clob()));
        setters.put("setNClob(Reader)", statement -> statement.setNClob(1, reader.get()));
        setters.put("setNClob(Reader, long)", statement -> statement.setNClob(1, reader.get(), 3L));
        setters.put("setNClob(NClob)", statement -> statement.setNClob(1, nclob()));
        setters.put("setObject(Blob)", statement -> statement.setObject(1, blob()));
        setters.put("setObject(Clob)", statement -> statement.setObject(1, clob()));
        setters.put("setObject(Blob, BLOB)", statement -> statement.setObject(1, blob(), Types.BLOB));
        setters.put("setObject(Clob, CLOB)", statement -> statement.setObject(1, clob(), Types.CLOB));
        setters.put("setObject(InputStream, BLOB)", statement -> statement.setObject(1, stream.get(), Types.BLOB));
        setters.put("setObject(InputStream, CLOB)", statement -> statement.setObject(1, stream.get(), Types.CLOB));
        setters.put("setObject(InputStream, NCLOB)", statement -> statement.setObject(1, stream.get(), Types.NCLOB));
        setters.put("setObject(Blob, BLOB, scale)", statement -> statement.setObject(1, blob(), Types.BLOB, 0));
        setters.put("setObject(Blob, JDBCType.BLOB)", statement -> statement.setObject(1, blob(), JDBCType.BLOB));
        setters.put("setObject(Clob, JDBCType.CLOB)", statement -> statement.setObject(1, clob(), JDBCType.CLOB));
        setters.put("setObject(Clob, JDBCType.NCLOB)", statement -> statement.setObject(1, clob(), JDBCType.NCLOB));
        setters.put("setObject(InputStream, JDBCType.BLOB)", statement -> statement.setObject(1, stream.get(), JDBCType.BLOB));
        setters.put("setObject(Blob, JDBCType.BLOB, scale)", statement -> statement.setObject(1, blob(), JDBCType.BLOB, 0));
        return setters;
    }

    private static Blob blob() throws SQLException {
        return new SerialBlob(new byte[] { 1, 2, 3 });
    }

    private static Clob clob() throws SQLException {
        return new SerialClob("abc".toCharArray());
    }

    private static java.sql.NClob nclob() throws SQLException {
        SerialClob clob = new SerialClob("abc".toCharArray());
        return (java.sql.NClob) java.lang.reflect.Proxy.newProxyInstance(JdbcSurfaceParametersTest.class.getClassLoader(), new Class<?>[] { java.sql.NClob.class },
            (self, method, arguments) -> {
                try {
                    return method.invoke(clob, arguments);
                } catch (java.lang.reflect.InvocationTargetException failure) {
                    throw failure.getCause();
                }
            });
    }

    /** C1: each way creates a large object when nothing is recorded, and is refused with nothing on the wire while recording. */
    @Test
    void everyWayToCreateALargeObjectIsRefusedWhileRecordingAndReallyCreatesOneOtherwise() throws Exception {
        int creating = 0;
        List<String> problems = new ArrayList<>();
        for (boolean callable : new boolean[] { false, true }) {
            for (Map.Entry<String, Setter> way : largeObjectSetters().entrySet()) {
                String label = (callable ? "CallableStatement." : "PreparedStatement.") + way.getKey();
                try (Connection connection = observed.getConnection()) {
                    connection.setAutoCommit(false);
                    try (PreparedStatement statement = callable ? connection.prepareCall("select ?::oid") : connection.prepareStatement("select ?::oid")) {
                        // the measurement can see it: without the recording the call puts function calls on the wire and creates an object
                        long before = largeObjects(connection);
                        int from = tap.mark();
                        Throwable open = attempt(way.getValue(), statement);
                        List<WireTap.Message> wire = tap.between(from, tap.mark());
                        boolean fastpath = wire.stream().anyMatch(message -> message.type() == 'F');
                        long created = largeObjects(connection) - before;
                        connection.rollback();
                        if (created > 0 || fastpath) {
                            creating++;
                        }
                        if (open != null && !(open instanceof SQLException)) {
                            problems.add(label + " failed in an unexpected way without the recording: " + open);
                        }
                        // while recording: refused before the driver is called, nothing on the wire, nothing created
                        before = largeObjects(connection);
                        int recordedFrom = tap.mark();
                        HeldStatements.record();
                        Throwable refused;
                        try {
                            refused = attempt(way.getValue(), statement);
                        } finally {
                            HeldStatements.recordedReads();
                        }
                        List<WireTap.Message> recordedWire = tap.between(recordedFrom, tap.mark());
                        long madeWhileRecording = largeObjects(connection) - before;
                        connection.rollback();
                        if (!(refused instanceof IllegalStateException) || refused.getMessage() == null || !refused.getMessage().contains("refused")) {
                            problems.add(label + " was not refused while recording: " + refused);
                        }
                        if (!recordedWire.isEmpty()) {
                            problems.add(label + " put " + recordedWire + " on the wire while recording");
                        }
                        if (madeWhileRecording != 0) {
                            problems.add(label + " created " + madeWhileRecording + " large objects while recording");
                        }
                    }
                }
            }
        }
        assertTrue(problems.isEmpty(), String.join("\n", problems));
        // the proof is not vacuous: most of the ways really create a large object through the function call interface
        assertTrue(creating >= 20, "ways that create a large object without the recording: " + creating);
    }

    private static Throwable attempt(Setter setter, PreparedStatement statement) {
        try {
            setter.set(statement);
            return null;
        } catch (Throwable thrown) {
            return thrown;
        }
    }

    /** A value made fresh at every use. */
    private interface Make {
        Object get() throws SQLException;
    }

    /** What the grid puts into a parameter: every kind of value a setter takes, made fresh at every use (a stream is read only once). */
    private static List<Make> values() throws Exception {
        List<Make> values = new ArrayList<>();
        values.add(() -> null);
        values.add(() -> "x");
        values.add(() -> 1);
        values.add(() -> 1L);
        values.add(() -> true);
        values.add(() -> BigDecimal.ONE);
        values.add(() -> new byte[] { 1, 2, 3 });
        values.add(() -> new ByteArrayInputStream(new byte[] { 1, 2, 3 }));
        values.add(() -> new StringReader("abc"));
        values.add(() -> blob());
        values.add(() -> clob());
        values.add(() -> nclob());
        values.add(() -> JdbcSurfaceTest.textArray());
        values.add(() -> new String[] { "a" });
        values.add(() -> new int[] { 1 });
        values.add(() -> java.sql.Date.valueOf("2020-01-02"));
        values.add(() -> java.sql.Time.valueOf("01:02:03"));
        values.add(() -> java.sql.Timestamp.valueOf("2020-01-02 01:02:03"));
        values.add(() -> new java.util.Date());
        values.add(() -> java.time.LocalDate.of(2020, 1, 2));
        values.add(() -> java.time.OffsetDateTime.parse("2020-01-02T01:02:03Z"));
        values.add(() -> java.util.UUID.randomUUID());
        values.add(() -> {
            try {
                return java.net.URI.create("http://example.invalid/").toURL();
            } catch (java.net.MalformedURLException impossible) {
                throw new IllegalStateException(impossible);
            }
        });
        values.add(() -> new Object());
        return values;
    }

    private static Map<String, Integer> typeConstants() throws Exception {
        Map<String, Integer> constants = new LinkedHashMap<>();
        for (Field field : Types.class.getFields()) {
            if (Modifier.isStatic(field.getModifiers()) && field.getType() == int.class) {
                constants.put(field.getName(), field.getInt(null));
            }
        }
        return constants;
    }

    /** C2: no setter that takes a type or a value runs SQL unseen or puts a function call on the wire while recording. */
    @Test
    void noParameterSetterRunsSqlUnseenOrCreatesALargeObjectWhileRecording() throws Exception {
        Map<String, Integer> constants = typeConstants();
        assertEquals(JDBCType.values().length, constants.size(), "every constant of java.sql.Types has its JDBCType");
        List<String> problems = new ArrayList<>();
        int calls = 0;
        int refused = 0;
        try (Connection connection = observed.getConnection()) {
            connection.setAutoCommit(false);
            for (boolean callable : new boolean[] { false, true }) {
                try (PreparedStatement statement = callable ? connection.prepareCall("select ?") : connection.prepareStatement("select ?")) {
                    for (Map.Entry<String, Integer> type : constants.entrySet()) {
                        JDBCType jdbcType = jdbcTypeOf(type.getValue());
                        for (Make make : values()) {
                            Object sample = make.get();
                            String kind = sample == null ? "null" : sample.getClass().getSimpleName();
                            List<Map.Entry<String, Setter>> setters = new ArrayList<>(List.of(
                                Map.entry("setObject(" + kind + ", " + type.getKey() + ")", s -> s.setObject(1, make.get(), type.getValue())),
                                Map.entry("setObject(" + kind + ", " + type.getKey() + ", 2)", s -> s.setObject(1, make.get(), type.getValue(), 2))));
                            if (jdbcType != null) {
                                setters.add(Map.entry("setObject(" + kind + ", JDBCType." + jdbcType + ")", s -> s.setObject(1, make.get(), jdbcType)));
                                setters.add(Map.entry("setObject(" + kind + ", JDBCType." + jdbcType + ", 2)", s -> s.setObject(1, make.get(), jdbcType, 2)));
                            }
                            if (sample == null) {
                                setters.add(Map.entry("setNull(" + type.getKey() + ")", s -> s.setNull(1, type.getValue())));
                                setters.add(Map.entry("setNull(" + type.getKey() + ", text)", s -> s.setNull(1, type.getValue(), "text")));
                                setters.add(Map.entry("setNull(" + type.getKey() + ", param_mood)", s -> s.setNull(1, type.getValue(), "param_mood")));
                            }
                            for (Map.Entry<String, Setter> setter : setters) {
                                String label = (callable ? "CallableStatement." : "PreparedStatement.") + setter.getKey();
                                long before = largeObjects(connection);
                                int from = tap.mark();
                                HeldStatements.record();
                                Throwable thrown;
                                try {
                                    thrown = attempt(setter.getValue(), statement);
                                } finally {
                                    HeldStatements.recordedReads();
                                }
                                List<WireTap.Message> wire = tap.between(from, tap.mark());
                                long made = largeObjects(connection) - before;
                                connection.rollback();
                                calls++;
                                boolean wasRefused = thrown instanceof IllegalStateException && thrown.getMessage() != null && thrown.getMessage().contains("refused");
                                if (wasRefused) {
                                    refused++;
                                }
                                for (WireTap.Message message : wire) {
                                    if (message.type() == 'F') {
                                        problems.add(label + " called function " + message.function() + " on the wire");
                                    } else if (!TypeLookup.is(message.text())) {
                                        problems.add(label + " sent " + message.type() + " " + message.text());
                                    }
                                }
                                if (made != 0) {
                                    problems.add(label + " created " + made + " large objects");
                                }
                                // What else the driver does with a value it cannot convert (an exception of its own parsing) is of no interest here:
                                // the proof is about the wire and the large objects.
                                if (problems.size() > 60) {
                                    break;
                                }
                            }
                        }
                    }
                }
            }
        }
        assertTrue(problems.isEmpty(), problems.size() + " problems:\n" + String.join("\n", problems));
        assertTrue(calls > 3000, "calls " + calls);
        assertTrue(refused > 100, "refused " + refused);
        assertEquals(0, largeObjects(plain), "no large object exists at the end");
    }

    private static JDBCType jdbcTypeOf(int number) {
        try {
            return JDBCType.valueOf(number);
        } catch (IllegalArgumentException unknown) {
            return null;
        }
    }
}
