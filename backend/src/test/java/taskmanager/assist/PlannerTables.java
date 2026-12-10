package taskmanager.assist;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Set;
import java.util.TreeSet;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * TASK-158, F2.3 (Codex report): a second, independent source for the tables of a statement. {@link ReadsReport} reads the SQL as
 * text; this class asks PostgreSQL itself what the planner of the statement reads and changes ({@code EXPLAIN (FORMAT JSON)}, with
 * a generic plan when the statement has parameters). The planner resolves quoting, schema names, aliases and the names of
 * {@code with} queries the way the server does, so a test that compares both finds a form the text reading gets wrong.
 */
final class PlannerTables {
    private static final JsonMapper JSON = JsonMapper.builder().build();

    private PlannerTables() {
    }

    /**
     * What the planner shows: the relations of the plan (reads and targets of changes), whether a node changes rows, and the names
     * of the functions the plan calls in its expressions and function scans (TASK-159, F3), read from the text the server deparses
     * with the same tokens as a statement. {@code unreadable} names a piece of plan text that could not be read (never skipped).
     */
    record Plan(Set<String> relations, boolean modifies, Set<String> functions, Set<String> unreadable) {
    }

    /** Whether the statement could be planned; a statement that cannot is reported by its message, never silently skipped. */
    record Result(Plan plan, String failure) {
    }

    /** The statement with the {@code ?} placeholders of JDBC numbered as {@code $1}, {@code $2} and so on, outside literals and quoted names. */
    static String numbered(String sql) {
        StringBuilder out = new StringBuilder();
        int count = 0;
        int i = 0;
        while (i < sql.length()) {
            char c = sql.charAt(i);
            if (c == '\'' || c == '"') {
                int j = i + 1;
                while (j < sql.length()) {
                    if (sql.charAt(j) == c) {
                        if (j + 1 < sql.length() && sql.charAt(j + 1) == c) {
                            j += 2;
                            continue;
                        }
                        break;
                    }
                    j++;
                }
                out.append(sql, i, Math.min(j + 1, sql.length()));
                i = j + 1;
            } else if (c == '?') {
                out.append('$').append(++count);
                i++;
            } else {
                out.append(c);
                i++;
            }
        }
        return out.toString();
    }

    /**
     * The plan of the statement. A statement with parameters is planned generically; when the server cannot infer the type of a
     * parameter it is planned once more with every parameter replaced by {@code null}, which changes no table the statement names.
     */
    static Result of(Connection connection, String sql) {
        String numbered = numbered(sql);
        Result generic = plan(connection, numbered, numbered.contains("$") ? "generic_plan, verbose, format json" : "verbose, format json");
        if (generic.plan() != null || !numbered.contains("$") || generic.failure() == null || !generic.failure().contains("could not determine data type")) {
            return generic;
        }
        return plan(connection, numbered.replaceAll("\\$\\d+", "null"), "verbose, format json");
    }

    private static Result plan(Connection connection, String numbered, String options) {
        try (Statement statement = connection.createStatement(); ResultSet row = statement.executeQuery("explain (" + options + ") " + numbered)) {
            StringBuilder text = new StringBuilder();
            while (row.next()) {
                text.append(row.getString(1));
            }
            Set<String> relations = new TreeSet<>();
            Set<String> functions = new TreeSet<>();
            Set<String> unreadable = new TreeSet<>();
            boolean[] modifies = { false };
            walk(JSON.readTree(text.toString()), relations, modifies, functions, unreadable, null);
            return new Result(new Plan(relations, modifies[0], functions, unreadable), null);
        } catch (SQLException failed) {
            return new Result(null, failed.getMessage());
        }
    }

    private static void walk(JsonNode node, Set<String> relations, boolean[] modifies, Set<String> functions, Set<String> unreadable, String key) {
        if (node.isString()) {
            // The expressions of a plan (Output, Filter, the conditions, Function Call) are SQL text the server deparsed: the names
            // before a parenthesis are the functions it calls. The name of a function scan stands alone.
            if ("Function Name".equals(key)) {
                functions.add(node.asString());
            } else if (node.asString().indexOf('(') >= 0) {
                try {
                    functions.addAll(ReadsSql.callNames(node.asString()));
                } catch (ReadsSql.UnknownForm unknown) {
                    unreadable.add(node.asString() + " (" + unknown.getMessage() + ")");
                }
            }
            return;
        }
        if (node.isObject()) {
            JsonNode relation = node.get("Relation Name");
            if (relation != null && relation.isString()) {
                relations.add(relation.asString());
            }
            JsonNode type = node.get("Node Type");
            if (type != null && "ModifyTable".equals(type.asString())) {
                modifies[0] = true;
            }
        }
        if (node.isObject()) {
            for (java.util.Map.Entry<String, JsonNode> entry : node.properties()) {
                walk(entry.getValue(), relations, modifies, functions, unreadable, entry.getKey());
            }
        } else {
            for (JsonNode child : node) {
                walk(child, relations, modifies, functions, unreadable, key);
            }
        }
    }
}
