package taskmanager.assist;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * TASK-159, F2 (separate review C2): the one class of driver SQL the measurement of {@link JdbcSurfaceTest} and
 * {@link JdbcSurfaceParametersTest} lets pass although nobody records it, named by what it reads and not by how it begins: the lookup
 * of a type by its OID or name in the type cache of the connection. The driver runs it on the first use of a type it does not know
 * (an enum, a domain, a composite or an array of them) during <em>ordinary</em> work, for instance when a column of such a type is
 * read, so refusing it would break the application itself.
 *
 * <p>A text is one when {@link ReadsSql} reads it as a read only query whose only relations are {@code pg_type} and
 * {@code pg_namespace}, and when none of the names written before a parenthesis in it ({@code current_schemas},
 * {@code generate_series}, the alias {@code s(r)} and so on) is the name of a function of the application (outside
 * {@code pg_catalog} and {@code information_schema}). The two table names resolve to {@code pg_catalog} before any schema of the
 * search path, so no table of the application can stand in for them. A text that also reads a table of the application, reads the
 * field metadata of a table ({@code pg_class}), writes, takes row locks ({@code FOR UPDATE} and the other locking clauses) or calls
 * a function of the application is not one. A function of the application that is named like a word the lookup writes before a
 * parenthesis (the alias {@code s(r)}) makes the real lookup fail the test instead of passing: the check errs towards refusing.
 */
final class TypeLookup {
    private static final Set<String> TABLES = Set.of("pg_type", "pg_namespace");

    /** A locking clause takes row locks, which a lookup never does; read as text, so a mention in a literal only refuses more. */
    private static final java.util.regex.Pattern LOCKING = java.util.regex.Pattern.compile("(?is)\\bfor\\s+(no\\s+key\\s+update|key\\s+share|update|share)\\b");

    private TypeLookup() {
    }

    /** Whether the text is a type lookup; {@code plain} is a connection nobody observes, which names the functions of the application. */
    static boolean is(Connection plain, String text) {
        ReadsSql.Analysis analysis = ReadsSql.safely(text);
        return analysis.unknown() == null && !analysis.writes() && analysis.kind() == ReadsSql.Kind.QUERY && !analysis.reads().isEmpty()
            && !LOCKING.matcher(text).find()
            && TABLES.containsAll(analysis.reads()) && applicationFunctionsNamed(plain, analysis.calls()).isEmpty();
    }

    /** The functions of the application that carry one of the names. */
    static List<String> applicationFunctionsNamed(Connection plain, Set<String> names) {
        if (names.isEmpty()) {
            return List.of();
        }
        try (PreparedStatement statement = plain.prepareStatement(
            "select p.proname from pg_proc p join pg_namespace n on n.oid = p.pronamespace "
                + "where n.nspname not in ('pg_catalog', 'information_schema') and lower(p.proname) = any (?)")) {
            statement.setArray(1, plain.createArrayOf("text", names.toArray()));
            List<String> found = new ArrayList<>();
            try (ResultSet rows = statement.executeQuery()) {
                while (rows.next()) {
                    found.add(rows.getString(1));
                }
            }
            return found;
        } catch (SQLException failed) {
            throw new IllegalStateException(failed);
        }
    }
}
