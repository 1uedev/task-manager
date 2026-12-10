package taskmanager.assist;

import java.lang.reflect.Method;
import java.sql.Blob;
import java.sql.CallableStatement;
import java.sql.Clob;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * TASK-159, F2: what the observed JDBC objects ({@link HeldStatements}) refuse while the statements are recorded. The recording
 * holds every statement the application gives the driver. Some methods of the JDBC interfaces make the driver run SQL <em>of its
 * own</em> that nobody gave it: a metadata call, the type lookup of an array, the statement a result set builds to write a row or to
 * fetch a cursor, the function calls of a large object. Those cannot be observed through the interface, so they fail <strong>before
 * the driver is called</strong> and name the reason, instead of running unseen.
 *
 * <p>What is not listed is allowed because it was measured: {@code JdbcSurfaceTest} calls every public method of every JDBC
 * interface the data source can hand out, with three argument sets, and reads from the backend what ran. A method that runs SQL
 * and is neither recorded nor listed here, or whose result is an unobserved driver object, fails that test. So a method that a new
 * driver or JDBC version adds, or that starts to run SQL, is found there and not by a later review.
 *
 * <p>Allowed although the driver runs fixed text of its own (the housekeeping of a transaction, named with its exact texts in the
 * test): {@code commit}, {@code rollback}, {@code setAutoCommit}, {@code setSavepoint}, {@code releaseSavepoint},
 * {@code setTransactionIsolation}, {@code getTransactionIsolation}, {@code setReadOnly}, {@code isValid}. None of it names a table,
 * a function or data of the application, and a transaction manager needs all of it.
 *
 * <p>Allowed although the driver describes a statement it already carries: {@code getMetaData} and {@code getParameterMetaData} of a
 * prepared statement (a parse and describe of its own text, which nothing executes).
 *
 * <p><strong>Not covered, by name:</strong> the lookup of a type by OID or name in the type cache of the connection (a read of
 * {@code pg_catalog.pg_type} and {@code pg_namespace}, run on the first use of a type the driver does not know, for instance when a
 * column of an enum type is read). It happens during ordinary work and cannot be refused without breaking it; it reads no table of
 * the application and calls no function of it. {@code JdbcSurfaceTest} lets exactly this class of text pass and nothing else. The
 * measurement also reaches only the states of the objects it builds (fresh and used objects of each interface, built-in and
 * application defined types, updatable and read only result sets); a driver that runs SQL in a state the test does not build is not
 * found by it.
 */
final class JdbcSurface {
    private JdbcSurface() {
    }

    static final String QUERY = "the driver answers it with a query of its own that nobody records";
    static final String SESSION = "it changes a setting of the session through a statement of the driver, which later statements depend on";
    static final String OWN_STATEMENT = "the driver builds and runs a statement of its own for it";
    static final String LARGE_OBJECT = "a large object is read and written through the function call interface of the driver, not through a statement";
    static final String CURSOR = "an object of this kind can be a cursor the driver fetches with a statement of its own";
    static final String UNWRAP = "unwrap hands out the real object, which runs statements unseen";

    private static final Map<Class<?>, Map<String, String>> REFUSED = new LinkedHashMap<>();

    private static void refuse(Class<?> type, String reason, String... names) {
        Map<String, String> table = REFUSED.computeIfAbsent(type, key -> new LinkedHashMap<>());
        for (String name : names) {
            table.put(name, reason);
        }
    }

    /** Every method of the object runs something nobody observes: refused as a whole ({@code *}). */
    private static void refuseAll(Class<?> type, String reason) {
        refuse(type, reason, "*");
    }

    /** The metadata methods the driver answers with a query of its own (measured per method by {@code JdbcSurfaceTest}). */
    static final String[] METADATA_QUERIES = { "getBestRowIdentifier", "getCatalogs", "getClientInfoProperties", "getColumnPrivileges", "getColumns",
        "getCrossReference", "getDefaultTransactionIsolation", "getExportedKeys", "getFunctionColumns", "getFunctions", "getImportedKeys", "getIndexInfo",
        "getMaxCatalogNameLength", "getMaxColumnNameLength", "getMaxColumnsInIndex", "getMaxCursorNameLength", "getMaxProcedureNameLength",
        "getMaxSchemaNameLength", "getMaxTableNameLength", "getMaxUserNameLength", "getPrimaryKeys", "getProcedureColumns", "getProcedures",
        "getSQLKeywords", "getSchemas", "getTablePrivileges", "getTables", "getTypeInfo", "getUDTs", "getVersionColumns" };

    static {
        refuse(Connection.class, QUERY, "getCatalog", "getSchema", "createArrayOf");
        refuse(Connection.class, SESSION, "setSchema", "setClientInfo");
        refuse(Connection.class, LARGE_OBJECT, "createBlob", "createClob", "createNClob", "createStruct");
        refuse(DatabaseMetaData.class, QUERY, METADATA_QUERIES);
        // setNull with a type name looks the type up in the catalog; setNull with two arguments (what the JDBC template uses) does not.
        refuse(PreparedStatement.class, QUERY, "setNull/3");
        refuse(CallableStatement.class, CURSOR, "getObject", "getArray", "getBlob", "getClob", "getNClob", "getRef", "getRowId", "getSQLXML");
        // An updatable result set looks up the primary key of its table on first use and writes through statements the driver builds:
        // every update method (derived from the interface, so a new one is covered), the row operations and the insert row.
        refuse(ResultSet.class, OWN_STATEMENT, "insertRow", "deleteRow", "refreshRow", "moveToInsertRow", "moveToCurrentRow", "cancelRowUpdates");
        for (Method method : ResultSet.class.getMethods()) {
            if (method.getName().startsWith("update")) {
                refuse(ResultSet.class, OWN_STATEMENT, method.getName());
            }
        }
        refuse(ResultSet.class, LARGE_OBJECT, "getBlob", "getClob", "getNClob");
        // The four the driver answers for a column of a table by a query on the catalog; the others read what came with the result.
        refuse(ResultSetMetaData.class, QUERY, "getColumnTypeName", "getTableName", "isAutoIncrement", "isNullable");
        refuseAll(Blob.class, LARGE_OBJECT);
        refuseAll(Clob.class, LARGE_OBJECT);
    }

    /**
     * The reason the method is refused for an object of this interface, or {@code null} when it is allowed. {@code name/n} entries
     * name one overload by its number of parameters; a plain name covers all overloads (the conservative reading where overloads
     * of one name differ in what they run, as {@code setClientInfo} does).
     */
    static String refusal(Class<?> type, Method method) {
        if ("unwrap".equals(method.getName())) {
            return UNWRAP;
        }
        if (method.getDeclaringClass() == Object.class) {
            return null;
        }
        for (Map.Entry<Class<?>, Map<String, String>> entry : REFUSED.entrySet()) {
            if (!entry.getKey().isAssignableFrom(type)) {
                continue;
            }
            Map<String, String> table = entry.getValue();
            String reason = table.get("*");
            if (reason == null) {
                reason = table.get(method.getName() + "/" + method.getParameterCount());
            }
            if (reason == null) {
                reason = table.get(method.getName());
            }
            if (reason != null) {
                return reason;
            }
        }
        return null;
    }

    /** The interfaces whose objects carry refusals, for the test that checks the table against the methods the interfaces have. */
    static Map<Class<?>, Map<String, String>> table() {
        return Map.copyOf(REFUSED);
    }
}
