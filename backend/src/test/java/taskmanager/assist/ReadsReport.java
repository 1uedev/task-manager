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

    /** The rows every right of the person is decided from, so a revocation of any of them is seen or refused (TASK-153, F2). */
    static final Set<String> RIGHTS = Set.of("permissions_revision", "permissions_group", "permissions_membership", "permissions_action",
        "permissions_field", "identity_account", "identity_session", "identity_setting", "project", "project_member", "project_configuration");

    /** The configuration a start plans from: assignment, access, model and skill. */
    static final Set<String> CONFIGURATION = Set.of("ai_assignment", "ai_provider", "ai_model", "ai_skill_selection", "ai_skill_version");

    /** The record of the execution and its suggestion. */
    static final Set<String> RECORD = Set.of("ai_run", "ai_suggestion");

    /** Every table a path decides from, with the sources of the use case. */
    static Set<String> decision(Set<String> sources) {
        Set<String> all = new java.util.TreeSet<>(sources);
        all.addAll(RIGHTS);
        all.addAll(CONFIGURATION);
        all.addAll(RECORD);
        return all;
    }

    /**
     * TASK-153, F2: what one path decides from comes from one snapshot. Every transaction that reads a table of the decision
     * (sources, rights, configuration, record of the execution and its suggestion) is the one transaction the connection reports as
     * {@code repeatable read}, with these exceptions that are named here and nowhere else: the authentication of the request before
     * the route reads only the rights revision and the identity in a transaction of its own; and a start writes its record after
     * the snapshot in a transaction of its own that reads the daily limits (the record of the executions) and compares the
     * configuration once more, and nothing of the sources or the rights. The snapshot must have read the rights revision, and for a
     * start the assignment of the use case, so the exceptions are never the only reading.
     */
    static List<String> decided(String name, List<HeldStatements.Read> reads, Set<String> sources, boolean start) {
        List<String> failures = new ArrayList<>();
        Set<String> authentication = Set.of("permissions_revision", "identity_account", "identity_session", "identity_setting");
        Set<String> decision = decision(sources);
        List<List<HeldStatements.Read>> snapshots = new ArrayList<>();
        for (List<HeldStatements.Read> transaction : readingTransactions(reads, decision)) {
            List<String> sql = transaction.stream().map(HeldStatements.Read::sql).toList();
            Set<String> read = new java.util.TreeSet<>();
            decision.forEach(table -> {
                if (!reading(sql, table).isEmpty()) {
                    read.add(table);
                }
            });
            String isolation = transaction.getFirst().isolation();
            boolean snapshot = isolation.equals("repeatable read");
            if (snapshot) {
                snapshots.add(transaction);
                transaction.stream().filter(one -> !one.isolation().equals("repeatable read"))
                    .forEach(one -> failures.add(name + ": " + one.isolation() + " inside the snapshot for " + one.sql()));
            } else if (authentication.containsAll(read)) {
                continue;
            } else if (start && Set.of("ai_run", "ai_assignment", "ai_provider", "ai_model", "ai_skill_selection", "ai_skill_version").containsAll(read)
                    && !snapshots.isEmpty()) {
                continue;
            } else {
                failures.add(name + ": " + read + " are read in a transaction of " + isolation + ", outside the snapshot");
            }
        }
        if (snapshots.size() != 1) {
            failures.add(name + ": the decision is read in " + snapshots.size() + " snapshots, not one");
            return failures;
        }
        List<String> sql = snapshots.getFirst().stream().map(HeldStatements.Read::sql).toList();
        if (reading(sql, "permissions_revision").isEmpty()) {
            failures.add(name + ": the rights are not read in the snapshot");
        }
        if (start && reading(sql, "ai_assignment").isEmpty()) {
            failures.add(name + ": the assignment is not read in the snapshot");
        }
        return failures;
    }
}
