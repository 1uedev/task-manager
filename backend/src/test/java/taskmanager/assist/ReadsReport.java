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
 * SELECT statements that read it per transaction with the isolation the connection reported (TASK-150), and writes one line per
 * path into target/ for the report of the own review. The tests assert the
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

    /**
     * TASK-150, F2: one line of the table from the observed statements: per transaction in the order they ran, its isolation as the
     * connection reported it and the number of SELECT statements per table of interest it read. A path that reads in one snapshot
     * shows one transaction with {@code repeatable read} for all its sources.
     */
    static String row(String path, List<HeldStatements.Read> reads, Set<String> tables) {
        StringBuilder line = new StringBuilder("| ").append(path).append(" | ");
        int number = 0;
        for (List<HeldStatements.Read> transaction : transactions(reads)) {
            List<String> sql = transaction.stream().map(HeldStatements.Read::sql).toList();
            StringBuilder counted = new StringBuilder();
            counts(sql, tables).forEach((table, count) -> {
                if (count > 0) {
                    counted.append(table).append(' ').append(count).append("; ");
                }
            });
            if (counted.isEmpty()) {
                continue;
            }
            number++;
            line.append("T").append(number).append(" (").append(transaction.getFirst().isolation()).append("): ").append(counted).append("<br>");
        }
        return line.append(" |").toString();
    }

    /** The statements grouped by the transaction they ran in, in the order the transactions began. */
    static List<List<HeldStatements.Read>> transactions(List<HeldStatements.Read> reads) {
        Map<String, List<HeldStatements.Read>> grouped = new java.util.LinkedHashMap<>();
        for (HeldStatements.Read read : reads) {
            grouped.computeIfAbsent(read.transaction(), key -> new ArrayList<>()).add(read);
        }
        return List.copyOf(grouped.values());
    }

    /** The transactions that read at least one of the tables, each with its isolation and its statements. */
    static List<List<HeldStatements.Read>> readingTransactions(List<HeldStatements.Read> reads, Set<String> tables) {
        List<List<HeldStatements.Read>> found = new ArrayList<>();
        for (List<HeldStatements.Read> transaction : transactions(reads)) {
            List<String> sql = transaction.stream().map(HeldStatements.Read::sql).toList();
            if (tables.stream().anyMatch(table -> !reading(sql, table).isEmpty())) {
                found.add(transaction);
            }
        }
        return found;
    }

    static void write(String name, List<String> rows) {
        try {
            Path target = Path.of("target", name);
            Files.createDirectories(target.getParent());
            String header = "| Weg | Transaktionen mit Isolation und Abfragen je Tabelle |\n| --- | --- |\n";
            Files.writeString(target, header + String.join("\n", rows) + "\n");
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }
}
