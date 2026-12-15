package taskmanager.assist;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * TASK-159, F2 (separate review C2 and N1 of the recheck): the one class of driver SQL the measurement of {@link JdbcSurfaceTest}
 * and {@link JdbcSurfaceParametersTest} lets pass although nobody records it: the lookup of a type by its OID or name in the type
 * cache of the connection. The driver runs it on the first use of a type it does not know (an enum, a domain, a composite or an
 * array of them) during <em>ordinary</em> work, for instance when a column of such a type is read, so refusing it would break the
 * application itself.
 *
 * <p>A text is a lookup when it <em>is</em> one of the normalized templates of the type cache of the driver in use
 * ({@link #templates()}), up to the layout: white space is one blank, a closing semicolon is dropped and the numbered parameters
 * {@code $1} to {@code $n}, in this order, are the {@code ?} the driver is written with. <strong>What this proves and what not
 * (TASK-160, H2):</strong> the match is by the normalized text of the statement; it is no proof of where the text came from, so a
 * statement of the application with exactly such a text would pass as well, and it does not stand for the type cache of the driver
 * as such. Nothing else passes: not a text that reads the same two catalog tables and something else,
 * not one that only looks like a lookup to a reader of the text (a comment, a system function that reads a table or a file, a table
 * of the application called {@code pg_type} in another schema). The earlier rule by what a text reads let all of these through
 * (N1). Two tests keep the list true: every template is a text of the driver class of the version in use, and every text of the type
 * cache that reads {@code pg_type} is part of a template ({@code TypeLookupTest}), so a new driver text turns the measurement red
 * until it is looked at and listed.
 */
final class TypeLookup {
    /**
     * The texts of {@code org.postgresql.jdbc.TypeInfoCache} of the driver in use (42.7.x), in the layout of {@link #normalize}. The
     * first lookup by OID is built from several parts in the driver; the text is the one it sends.
     */
    private static final List<String> TEMPLATES = List.of(
        "SELECT e.oid, n.nspname = ANY(current_schemas(true)), n.nspname, e.typname FROM pg_catalog.pg_type t JOIN pg_catalog.pg_type e ON t.typelem = e.oid"
            + " JOIN pg_catalog.pg_namespace n ON t.typnamespace = n.oid WHERE t.oid = ?",
        "SELECT typinput='pg_catalog.array_in'::regproc as is_array, typtype, typname, pg_type.oid FROM pg_catalog.pg_type LEFT JOIN (select ns.oid as nspoid,"
            + " ns.nspname, r.r from pg_namespace as ns join ( select s.r, (current_schemas(false))[s.r] as nspname from generate_series(1,"
            + " array_upper(current_schemas(false), 1)) as s(r) ) as r using ( nspname ) ) as sp ON sp.nspoid = typnamespace WHERE pg_type.oid = ?"
            + " ORDER BY sp.r, pg_type.oid DESC",
        "SELECT e.typdelim FROM pg_catalog.pg_type t, pg_catalog.pg_type e WHERE t.oid = ? and t.typelem = e.oid",
        "SELECT n.nspname = ANY(current_schemas(true)), n.nspname, t.typname FROM pg_catalog.pg_type t JOIN pg_catalog.pg_namespace n"
            + " ON t.typnamespace = n.oid WHERE t.oid = ?",
        "SELECT pg_type.oid, typname FROM pg_catalog.pg_type LEFT JOIN (select ns.oid as nspoid, ns.nspname, r.r from pg_namespace as ns join"
            + " ( select s.r, (current_schemas(false))[s.r] as nspname from generate_series(1, array_upper(current_schemas(false), 1)) as s(r) ) as r"
            + " using ( nspname ) ) as sp ON sp.nspoid = typnamespace WHERE typname = ? ORDER BY sp.r, pg_type.oid DESC LIMIT 1",
        "SELECT t.typarray, arr.typname FROM pg_catalog.pg_type t JOIN pg_catalog.pg_namespace n ON t.typnamespace = n.oid JOIN pg_catalog.pg_type arr"
            + " ON arr.oid = t.typarray WHERE t.typname = ? AND (n.nspname = ? OR ? AND n.nspname = ANY (current_schemas(true))) ORDER BY t.oid DESC LIMIT 1",
        "SELECT t.oid, t.typname FROM pg_catalog.pg_type t JOIN pg_catalog.pg_namespace n ON t.typnamespace = n.oid WHERE t.typelem = (SELECT oid FROM"
            + " pg_catalog.pg_type WHERE typname = ?) AND substring(t.typname, 1, 1) = '_' AND t.typlen = -1 AND (n.nspname = ? OR ? AND n.nspname ="
            + " ANY (current_schemas(true))) ORDER BY t.typelem DESC LIMIT 1",
        "SELECT t.oid, t.typname FROM pg_catalog.pg_type t JOIN pg_catalog.pg_namespace n ON t.typnamespace = n.oid WHERE t.typname = ? AND (n.nspname = ?"
            + " OR ? AND n.nspname = ANY (current_schemas(true))) ORDER BY t.oid DESC LIMIT 1");

    private static final Set<String> NORMALIZED = TEMPLATES.stream().map(TypeLookup::normalize).collect(Collectors.toUnmodifiableSet());

    private TypeLookup() {
    }

    /**
     * Whether the text matches one of the normalized templates of the type cache of the bound driver (pgjdbc 42.7): a pattern
     * comparison of templates, no proof of where the SQL came from (TASK-161, H3).
     */
    static boolean is(String text) {
        return text != null && NORMALIZED.contains(normalize(text));
    }

    /** The texts, for the test that holds them against the driver. */
    static List<String> templates() {
        return TEMPLATES;
    }

    /**
     * One blank for every run of white space, no closing semicolon, and {@code ?} for the numbered parameters {@code $1}, {@code $2},
     * ... <strong>when they are exactly {@code $1} to {@code $n} in this order</strong> (TASK-160, H2): the driver numbers the
     * parameters of a text in the order they stand, so a text whose numbers differ (the first template with {@code $2}, the third
     * parameter before the second, a number used twice, a leading zero) keeps them, and so matches no template.
     */
    static String normalize(String text) {
        String blanks = text.replaceAll("\\s+", " ").strip();
        if (blanks.endsWith(";")) {
            blanks = blanks.substring(0, blanks.length() - 1).strip();
        }
        java.util.regex.Matcher parameter = java.util.regex.Pattern.compile("\\$([0-9]+)").matcher(blanks);
        StringBuilder out = new StringBuilder();
        int taken = 0;
        int expected = 1;
        while (parameter.find()) {
            if (!parameter.group(1).equals(Integer.toString(expected))) {
                return blanks;
            }
            out.append(blanks, taken, parameter.start()).append('?');
            taken = parameter.end();
            expected++;
        }
        return out.append(blanks, taken, blanks.length()).toString();
    }
}
