package taskmanager.assist;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * TASK-149 (F2, report): the reads of content in every path of the AI assistance, counted from the SQL that really ran. A test
 * records the statements of one request ({@link HeldStatements#record()}), this class counts, per table of interest, the number of
 * SELECT statements that read it per transaction with the isolation the connection reported (TASK-150), and writes one line per
 * path into target/ for the report of the own review. The tests assert the
 * counts that make a path one stable state, so the table in the report is a result and no description.
 */
final class ReadsReport {
    private ReadsReport() {
    }

    /**
     * The queries of the recording that read the table, in the order they ran. A statement the reading cannot classify completely
     * throws {@link ReadsSql.UnknownForm}, so a form that is not understood is a visible failure and never a read that is not counted.
     */
    static List<String> reading(List<String> sql, String table) {
        List<String> found = new ArrayList<>();
        for (String statement : sql) {
            ReadsSql.Analysis analysis = ReadsSql.analyze(statement);
            if (analysis.kind() == ReadsSql.Kind.QUERY && analysis.reads().contains(table.toLowerCase(java.util.Locale.ROOT))) {
                found.add(statement);
            }
        }
        return found;
    }

    // ------------------------------------------------------------------------------------------------ reading SQL (TASK-158, F2.3)

    /**
     * Every table a statement names, read or changed, in whatever form (TASK-158, F2.3): see {@link ReadsSql}, which reads the SQL
     * by structure and is proved against the plans of PostgreSQL in {@link ReadsReportFormsTest}. Throws
     * {@link ReadsSql.UnknownForm} for a statement it cannot classify completely.
     */
    static Set<String> tablesOf(String sql) {
        return ReadsSql.analyze(sql).tables();
    }

    /**
     * Whether a statement writes anywhere in its text: an insert, update, delete, merge, call or schema change, also inside a
     * {@code with} (a writing CTE) or a subquery, a {@code select into} and the functions that write a sequence or notify.
     * {@code for update} of a locking read is no write.
     */
    static boolean writes(String sql) {
        return ReadsSql.analyze(sql).writes();
    }

    /**
     * TASK-158, F2.3: the reading of the recorded SQL checked against PostgreSQL itself. For every distinct statement of a real
     * recording the planner is asked what it reads ({@link PlannerTables}); the reading of the text must name every relation of the
     * plan, and a statement the plan shows to change rows must be seen as a write. A statement the server cannot plan is a failure
     * naming it, never skipped. Tables the reading names beyond the plan are no failure: the planner leaves out what it can prove
     * unused.
     */
    static List<String> againstThePlanner(String name, List<HeldStatements.Read> reads, org.springframework.jdbc.core.JdbcTemplate jdbc) {
        List<String> failures = new ArrayList<>();
        Set<String> seen = new java.util.LinkedHashSet<>();
        reads.forEach(read -> seen.add(read.sql()));
        // The planner connection speaks the simple protocol: only there the server accepts the numbered parameters of a statement
        // in EXPLAIN (GENERIC_PLAN), as in psql; the extended protocol would ask for the values of the parameters first.
        String url = jdbc.execute((org.springframework.jdbc.core.ConnectionCallback<String>) connection -> connection.getMetaData().getURL());
        String simple = url + (url.contains("?") ? "&" : "?") + "preferQueryMode=simple";
        try (java.sql.Connection planner = java.sql.DriverManager.getConnection(simple, taskmanager.TestDatabase.username(), taskmanager.TestDatabase.password())) {
            for (String sql : seen) {
                ReadsSql.Analysis analysis = ReadsSql.safely(sql);
                if (analysis.unknown() != null) {
                    // TASK-159, F3: a form the reading refuses is a failure of the check as well, never a statement it skips.
                    failures.add(name + ": the reading cannot classify the statement (" + analysis.unknown() + "): " + sql);
                    continue;
                }
                if (analysis.kind() == ReadsSql.Kind.NEUTRAL || analysis.kind() == ReadsSql.Kind.UTILITY) {
                    continue;
                }
                PlannerTables.Result planned = PlannerTables.of(planner, sql);
                if (planned.plan() == null) {
                    failures.add(name + ": the server cannot plan the statement, so the reading is not checked (" + planned.failure() + "): " + sql);
                    continue;
                }
                Set<String> missing = new java.util.TreeSet<>(planned.plan().relations());
                missing.removeAll(analysis.tables());
                if (!missing.isEmpty()) {
                    failures.add(name + ": the plan reads " + missing + " that the reading of the text does not name: " + sql);
                }
                if (planned.plan().modifies() && !analysis.writes()) {
                    failures.add(name + ": the plan changes rows, the reading sees no write: " + sql);
                }
                // TASK-158, F2.3 (separate review C2): the plan of a call never shows what a function writes inside the database, so
                // the check names every function of the application the text can call: a volatile one outside the system schemas
                // may write, and what it writes is beyond the reading. A stable or immutable function cannot write (the server refuses).
                List<String> applicationFunctions = applicationFunctions(planner, analysis.calls());
                if (!applicationFunctions.isEmpty()) {
                    failures.add(name + ": the statement calls the volatile function " + applicationFunctions
                        + " of the application, whose content the report cannot read: " + sql);
                }
                // TASK-159, F3: the counter check from the other side. The functions the plan itself calls, in the names the server
                // deparses, are looked up the same way; a volatile function of the application that the plan calls and the
                // reading of the text did not name (a spelling it does not resolve, a function behind a view) is a failure of its
                // own. What the plan does not show by name (operators, implicit casts, triggers, rules, defaults, inlined bodies)
                // is beyond this check, as it is beyond the reading.
                if (!planned.plan().unreadable().isEmpty()) {
                    failures.add(name + ": a part of the plan cannot be read as SQL " + planned.plan().unreadable() + ": " + sql);
                }
                // TASK-160, F2: the same from the other side for the volatile functions of the system schemas. The check of application
                // functions leaves them out, and a volatile system function writes or changes state (pg_notify, nextval, setval, the
                // large object functions, set_config, query_to_xml, ...), so a spelling of the name the reading does not resolve
                // would pass it. Every volatile function of pg_catalog and information_schema the plan calls must be named by the
                // reading of the text too (the class from the catalog, not a list); a statement the reading sees as a write names the
                // ones in its list of side effects wherever they stand.
                List<String> hiddenSystem = new ArrayList<>(volatileSystemFunctions(planner, planned.plan().functions()));
                hiddenSystem.removeAll(volatileSystemFunctions(planner, analysis.calls()));
                if (!hiddenSystem.isEmpty()) {
                    failures.add(name + ": the plan calls the volatile system function " + hiddenSystem
                        + " that the reading of the text does not name: " + sql);
                }
                List<String> fromThePlan = new ArrayList<>(applicationFunctions(planner, planned.plan().functions()));
                fromThePlan.removeAll(applicationFunctions);
                if (!fromThePlan.isEmpty()) {
                    failures.add(name + ": the plan calls the volatile function " + fromThePlan
                        + " of the application that the reading of the text does not name: " + sql);
                }
            }
        } catch (java.sql.SQLException failed) {
            failures.add(name + ": the planner connection failed: " + failed.getMessage());
        }
        return failures;
    }

    /**
     * The volatile functions of the system schemas among the given names (TASK-160, F2), by their plain name: what the server says is
     * volatile, not a list kept here.
     */
    static List<String> volatileSystemFunctions(java.sql.Connection connection, Set<String> names) throws java.sql.SQLException {
        if (names.isEmpty()) {
            return List.of();
        }
        try (java.sql.PreparedStatement statement = connection.prepareStatement("select distinct p.proname from pg_proc p "
                + "join pg_namespace n on n.oid = p.pronamespace where p.proname = any(?) and p.provolatile = 'v' "
                + "and n.nspname in ('pg_catalog', 'information_schema') order by 1")) {
            statement.setArray(1, connection.createArrayOf("text", names.toArray()));
            List<String> found = new ArrayList<>();
            try (java.sql.ResultSet rows = statement.executeQuery()) {
                while (rows.next()) {
                    found.add(rows.getString(1));
                }
            }
            return found;
        }
    }

    /**
     * The volatile functions outside the system schemas ({@code pg_catalog}, {@code information_schema}) among the words that stand
     * before a parenthesis: the ones that can write inside the database without the plan or the text showing it.
     */
    static List<String> applicationFunctions(java.sql.Connection connection, Set<String> calls) throws java.sql.SQLException {
        if (calls.isEmpty()) {
            return List.of();
        }
        try (java.sql.PreparedStatement statement = connection.prepareStatement("select distinct n.nspname || '.' || p.proname from pg_proc p "
                + "join pg_namespace n on n.oid = p.pronamespace where p.proname = any(?) and p.provolatile = 'v' "
                + "and n.nspname not in ('pg_catalog', 'information_schema') order by 1")) {
            statement.setArray(1, connection.createArrayOf("text", calls.toArray()));
            List<String> found = new ArrayList<>();
            try (java.sql.ResultSet rows = statement.executeQuery()) {
                while (rows.next()) {
                    found.add(rows.getString(1));
                }
            }
            return found;
        }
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

    /** Every table any statement reads, whatever its form, system tables left out. An unknown form throws. */
    static Set<String> allRead(List<String> sql) {
        Set<String> tables = new java.util.TreeSet<>();
        for (String statement : sql) {
            tables.addAll(ReadsSql.analyze(statement).reads());
        }
        tables.removeIf(table -> table.startsWith("pg_") || table.equals("information_schema"));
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
     * authentication tables and ran in the authentication filter or the entry check of the route (attributed by the stack of the statement, TASK-157, F2); none
     * of them after the snapshot began, so a later transaction that reads only those tables fails;</li>
     * <li>only for a start, after the snapshot, the transactions of the record that read nothing but the daily limits and the
     * configuration for the comparison, at most three (the record with the limits, the row of the execution, and the worker that checks the configuration before it begins).</li>
     * </ul>
     */
    static List<String> decided(String name, List<HeldStatements.Read> reads, Set<String> sources, boolean start) {
        List<String> failures = new ArrayList<>();
        // TASK-158, F2.3: a statement of a form the reading cannot classify completely is a failure of its own, never a read that is
        // left out of the report; the rest of the report is then not trusted either.
        for (HeldStatements.Read read : reads) {
            String unknown = ReadsSql.safely(read.sql()).unknown();
            if (unknown != null) {
                failures.add(name + ": a statement of a form the reading does not know (" + unknown + "): " + read.sql());
            }
        }
        if (!failures.isEmpty()) {
            return failures;
        }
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
                    ReadsSql.Analysis analysis = ReadsSql.safely(one.sql());
                    if (analysis.kind() != ReadsSql.Kind.QUERY && !analysis.setLocal() || analysis.writes()) {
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
            } else if (i < snapshotIndex && AUTHENTICATION.containsAll(read) && transaction.stream().allMatch(one -> one.caller().equals("authentication"))) {
                // TASK-157, F2: a transaction counts as the authentication of the request only when it ran below the authentication
                // filter or the entry check (the recording names the caller from the stack), not merely because it read the four tables before the snapshot.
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
