package taskmanager.assist;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * TASK-149 (F2, report): the reads of content in every path of the AI assistance, counted from the SQL that really ran. A test
 * records the statements of one request ({@link HeldStatements#record()}), this class counts, per table of interest, the number of
 * SELECT statements that read it, and writes one line per path into target/ for the report of the own review. The tests assert the
 * counts that make a path one stable state, so the table in the report is a result and no description.
 */
final class ReadsReport {
    private static final Pattern TABLE = Pattern.compile("(?i)\\b(?:from|join)\\s+([a-z_][a-z0-9_]*)");

    private ReadsReport() {
    }

    /** The SELECT statements of the recording that read the table, in the order they ran. */
    static List<String> reading(List<String> sql, String table) {
        List<String> found = new ArrayList<>();
        for (String statement : sql) {
            String text = statement.stripLeading().toLowerCase(java.util.Locale.ROOT);
            if (!text.startsWith("select") && !text.startsWith("with")) {
                continue;
            }
            Matcher tables = TABLE.matcher(statement);
            while (tables.find()) {
                if (tables.group(1).equalsIgnoreCase(table)) {
                    found.add(statement);
                    break;
                }
            }
        }
        return found;
    }

    /** The number of SELECT statements that read each table of interest. */
    static Map<String, Integer> counts(List<String> sql, Set<String> tables) {
        Map<String, Integer> counts = new TreeMap<>();
        for (String table : tables) {
            counts.put(table, reading(sql, table).size());
        }
        return counts;
    }

    /** One line of the table: the path, the counts and the isolation of the connection that read. */
    static String row(String path, List<String> sql, Set<String> tables, String isolation) {
        StringBuilder line = new StringBuilder("| ").append(path).append(" | ");
        counts(sql, tables).forEach((table, count) -> line.append(table).append(' ').append(count).append("; "));
        return line.append("| ").append(isolation).append(" |").toString();
    }

    static void write(String name, List<String> rows) {
        try {
            Path target = Path.of("target", name);
            Files.createDirectories(target.getParent());
            Files.writeString(target, "| Weg | Abfragen je Tabelle | Isolation |\n| --- | --- | --- |\n" + String.join("\n", rows) + "\n");
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }
}
