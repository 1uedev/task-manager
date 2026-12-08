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

    /** The daily limits a start counts against (TASK-155, F2: read for the record, so part of what a start decides from). */
    static final Set<String> LIMITS = Set.of("ai_limit");

    /** What a start reads in its own transaction after the snapshot: the limits, the daily counts and the comparison of the configuration. */
    static final Set<String> RECORD_STEP = Set.of("ai_run", "ai_limit", "ai_assignment", "ai_provider", "ai_model", "ai_skill_selection",
        "ai_skill_version");

    /**
     * The one row that names the company of the installation. It is created at the setup and never changes while the application
     * runs, so it is declared but not counted as a read of the decision (TASK-155, F2).
     */
    static final Set<String> INSTALLATION = Set.of("platform_company");

    /** The rows the authentication of the request reads before the route, in transactions of their own and before the snapshot. */
    static final Set<String> AUTHENTICATION = Set.of("permissions_revision", "identity_account", "identity_session", "identity_setting");

    /** Every table a path decides from, with the sources of the use case. */
    static Set<String> decision(Set<String> sources) {
        Set<String> all = new java.util.TreeSet<>(sources);
        all.addAll(RIGHTS);
        all.addAll(CONFIGURATION);
        all.addAll(RECORD);
        all.addAll(LIMITS);
        all.addAll(INSTALLATION);
        return all;
    }

    private static final Pattern READ_TABLE = Pattern.compile("(?i)\\b(?:from|join)\\s+([a-z_][a-z0-9_]*)\\b(?!\\s*\\()");

    /** Every table a SELECT of the statements reads, whatever it is, system tables left out. */
    static Set<String> allRead(List<String> sql) {
        Set<String> tables = new java.util.TreeSet<>();
        for (String statement : sql) {
            String text = statement.stripLeading().toLowerCase(java.util.Locale.ROOT);
            if (!text.startsWith("select") && !text.startsWith("with")) {
                continue;
            }
            Matcher found = READ_TABLE.matcher(statement);
            while (found.find()) {
                String table = found.group(1).toLowerCase(java.util.Locale.ROOT);
                if (!table.startsWith("pg_") && !table.equals("information_schema") && !table.equals("lateral") && !table.equals("only")) {
                    tables.add(table);
                }
            }
        }
        return tables;
    }

    /**
     * TASK-153, F2; TASK-155, F2: what one path decides from comes from one snapshot, and the report is complete. Every table that
     * any SELECT of the path reads, in any transaction, is either a table of the decision declared by the caller (sources, rights,
     * configuration, record, limits) or fails as undeclared, so a new reading path cannot hide behind a filter. Every transaction
     * that reads a table of the decision is one of these and nothing else:
     * <ul>
     * <li>exactly one transaction the connection reports as {@code repeatable read}, which reads the rights revision (and for a
     * start the assignment) and holds only statements of that isolation;</li>
     * <li>before it, at most two read committed transactions of the authentication of the request that read nothing but the four
     * authentication tables; none of them after the snapshot began, so a later transaction that reads only those tables fails;</li>
     * <li>only for a start, after the snapshot, the transactions of the record that read nothing but the daily limits and the
     * configuration for the comparison, at most three (the record with the limits, the row of the execution, and the worker that checks the configuration before it begins).</li>
     * </ul>
     */
    static List<String> decided(String name, List<HeldStatements.Read> reads, Set<String> sources, boolean start) {
        List<String> failures = new ArrayList<>();
        Set<String> decision = decision(sources);
        Set<String> undeclared = new java.util.TreeSet<>(allRead(reads.stream().map(HeldStatements.Read::sql).toList()));
        undeclared.removeAll(decision);
        if (!undeclared.isEmpty()) {
            failures.add(name + ": tables read that the report does not declare: " + undeclared);
        }
        List<List<HeldStatements.Read>> all = transactions(reads);
        int snapshotIndex = -1;
        int snapshots = 0;
        for (int i = 0; i < all.size(); i++) {
            List<HeldStatements.Read> transaction = all.get(i);
            if (transaction.stream().map(HeldStatements.Read::isolation).distinct().count() > 1
                    && transaction.getFirst().isolation().equals("repeatable read")) {
                transaction.stream().filter(one -> !one.isolation().equals("repeatable read"))
                    .forEach(one -> failures.add(name + ": " + one.isolation() + " inside the snapshot for " + one.sql()));
            }
            if (transaction.getFirst().isolation().equals("repeatable read")) {
                // TASK-155, H1: a snapshot only reads (Snapshots.execute ends it in a rollback when marked). A statement of any other
                // kind in it, an insert, update, delete or call, would be rolled back or committed by accident; only `set local` is allowed.
                for (HeldStatements.Read one : transaction) {
                    String text = one.sql().stripLeading().toLowerCase(java.util.Locale.ROOT);
                    if (!text.startsWith("select") && !text.startsWith("with") && !text.startsWith("set local")) {
                        failures.add(name + ": a snapshot writes: " + one.sql());
                    }
                }
            }
            if (transaction.getFirst().isolation().equals("repeatable read") && !allRead(sqlOf(transaction)).isEmpty()) {
                snapshots++;
                if (snapshotIndex < 0) {
                    snapshotIndex = i;
                }
            }
        }
        if (snapshots != 1) {
            failures.add(name + ": the decision is read in " + snapshots + " snapshots, not one");
            return failures;
        }
        int authentications = 0;
        int records = 0;
        List<Set<String>> after = new ArrayList<>();
        for (int i = 0; i < all.size(); i++) {
            List<HeldStatements.Read> transaction = all.get(i);
            Set<String> read = new java.util.TreeSet<>(allRead(sqlOf(transaction)));
            read.retainAll(decision);
            read.removeAll(INSTALLATION);
            if (read.isEmpty() || i == snapshotIndex) {
                continue;
            }
            String isolation = transaction.getFirst().isolation();
            if (isolation.equals("repeatable read")) {
                failures.add(name + ": a second snapshot reads " + read);
            } else if (i < snapshotIndex && AUTHENTICATION.containsAll(read)) {
                authentications++;
            } else if (start && i > snapshotIndex && RECORD_STEP.containsAll(read)) {
                records++;
                after.add(read);
            } else {
                failures.add(name + ": " + read + " are read in a transaction of " + isolation + (i < snapshotIndex ? " before" : " after")
                    + " the snapshot, outside what the path may read there");
            }
        }
        if (authentications > 2) {
            failures.add(name + ": " + authentications + " transactions of the authentication, at most two");
        }
        if (records > 3) {
            failures.add(name + ": " + records + " transactions after the snapshot, at most three (the record with the limits, the execution row, the check of the configuration of the worker): " + after);
        }
        List<String> sql = sqlOf(all.get(snapshotIndex));
        if (reading(sql, "permissions_revision").isEmpty()) {
            failures.add(name + ": the rights are not read in the snapshot");
        }
        if (start && reading(sql, "ai_assignment").isEmpty()) {
            failures.add(name + ": the assignment is not read in the snapshot");
        }
        return failures;
    }

    private static List<String> sqlOf(List<HeldStatements.Read> transaction) {
        return transaction.stream().map(HeldStatements.Read::sql).toList();
    }
}
