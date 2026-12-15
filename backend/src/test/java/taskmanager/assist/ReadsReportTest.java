package taskmanager.assist;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * TASK-155, F2 (Codex report): the check of the reads proves what it claims. Recordings are built by hand, so each way the report
 * could miss a read has its own case that must fail: a table nobody declared, a second transaction that reads only the
 * authentication tables after the snapshot began, a second snapshot, a decision table read outside the snapshot and a snapshot
 * without the rights.
 */
class ReadsReportTest {
    private static final Set<String> SOURCES = Set.of("ticket");

    private static HeldStatements.Read read(String table, String isolation, String transaction) {
        return read(table, isolation, transaction, "route");
    }

    private static HeldStatements.Read read(String table, String isolation, String transaction, String caller) {
        return new HeldStatements.Read("select * from " + table + " where x = ?", isolation, transaction, caller);
    }

    private static List<HeldStatements.Read> whole() {
        List<HeldStatements.Read> reads = new ArrayList<>();
        reads.add(read("identity_session", "read committed", "1/1", "authentication"));
        reads.add(read("permissions_revision", "read committed", "2/1", "authentication"));
        reads.add(read("permissions_revision", "repeatable read", "3/1"));
        reads.add(read("ai_assignment", "repeatable read", "3/1"));
        reads.add(read("ticket", "repeatable read", "3/1"));
        reads.add(read("ai_limit", "read committed", "4/1"));
        reads.add(read("ai_run", "read committed", "4/1"));
        return reads;
    }

    @Test
    void aCompleteRecordingPasses() {
        assertEquals(List.of(), ReadsReport.decided("whole", whole(), SOURCES, true));
    }

    @Test
    void aTableNobodyDeclaredFailsEvenInsideTheSnapshot() {
        List<HeldStatements.Read> reads = whole();
        reads.add(3, read("wiki_page", "repeatable read", "3/1"));
        String failure = String.join("|", ReadsReport.decided("undeclared", reads, SOURCES, true));
        assertTrue(failure.contains("wiki_page"), failure);
    }

    @Test
    void aLateTransactionThatReadsOnlyTheAuthenticationTablesFails() {
        List<HeldStatements.Read> reads = whole();
        // As authentication, so that only the position after the snapshot (and not the caller) is what refuses it (TASK-157).
        reads.add(read("identity_account", "read committed", "5/1", "authentication"));
        List<String> failures = ReadsReport.decided("late", reads, SOURCES, true);
        assertEquals(1, failures.size(), failures.toString());
        assertTrue(failures.getFirst().contains("after the snapshot"), failures.getFirst());
        List<HeldStatements.Read> fromTheRoute = whole();
        fromTheRoute.add(read("identity_account", "read committed", "5/1"));
        assertEquals(1, ReadsReport.decided("late route", fromTheRoute, SOURCES, true).size());
    }

    @Test
    void aSecondSnapshotFails() {
        List<HeldStatements.Read> reads = whole();
        reads.add(read("ticket", "repeatable read", "6/1"));
        List<String> failures = ReadsReport.decided("second", reads, SOURCES, true);
        assertEquals(1, failures.size(), failures.toString());
        assertTrue(failures.getFirst().contains("2 snapshots, not one"), failures.getFirst());
    }

    @Test
    void aDecisionTableReadOutsideTheSnapshotFails() {
        List<HeldStatements.Read> reads = whole();
        reads.add(read("ticket", "read committed", "7/1"));
        assertTrue(!ReadsReport.decided("outside", reads, SOURCES, true).isEmpty());
    }

    @Test
    void aSnapshotWithoutTheRightsFails() {
        List<HeldStatements.Read> reads = new ArrayList<>(whole());
        reads.remove(2);
        assertTrue(ReadsReport.decided("norights", reads, SOURCES, true).toString().contains("rights are not read"));
    }

    /** TASK-157, F2: a transaction counts as authentication only when it ran in the authentication filter or the entry check of the route. */
    @Test
    void aTransactionOfTheRouteThatReadsOnlyAuthenticationTablesBeforeTheSnapshotIsNoAuthentication() {
        List<HeldStatements.Read> reads = whole();
        reads.add(0, read("identity_account", "read committed", "0/1", "route"));
        List<String> failures = ReadsReport.decided("route", reads, SOURCES, true);
        assertEquals(1, failures.size(), failures.toString());
        assertTrue(failures.getFirst().contains("before the snapshot"), failures.getFirst());
        List<HeldStatements.Read> other = whole();
        other.add(0, read("identity_account", "read committed", "0/1", "authentication"));
        other.add(0, read("identity_setting", "read committed", "0/2", "authentication"));
        assertTrue(ReadsReport.decided("three authentication transactions", other, SOURCES, true).toString().contains("at most two"));
    }

    /**
     * TASK-157, F2 (separate review C1): the filter calls the chain from inside, so the filter on the stack alone is no caller; below
     * the dispatcher servlet a statement belongs to the route.
     */
    @Test
    void theCallerIsTheFilterOnlyWhereTheDispatcherIsNotBelowIt() {
        String filter = "taskmanager.identity.web.AuthenticationFilter";
        String dispatcher = "org.springframework.web.servlet.DispatcherServlet";
        assertEquals("authentication", HeldStatements.callerOf(List.of("a.Dao", filter, "x.Chain")));
        assertEquals("route", HeldStatements.callerOf(List.of("a.Dao", "b.Controller", dispatcher, filter, "x.Chain")));
        assertEquals("route", HeldStatements.callerOf(List.of("a.Dao", "b.Controller", dispatcher, "x.Chain")));
        assertEquals("route", HeldStatements.callerOf(List.of("a.Dao")));
        // The entry check of the rights revision, called by the controller below the dispatcher, is authentication.
        assertEquals("authentication", HeldStatements.callerOf(List.of("a.Dao", "taskmanager.RequestPermissionContexts", "b.Controller", dispatcher, filter)));
    }

    /** TASK-157, F2: the tables of a statement in every form that reads one. */
    @Test
    void theTablesOfAStatementAreFoundInEveryFormThatReadsOne() {
        record Case(String sql, Set<String> tables) {
        }
        List<Case> cases = List.of(
            new Case("select * from ticket", Set.of("ticket")),
            new Case("select * from ticket t, wiki_page w where t.x = w.x", Set.of("ticket", "wiki_page")),
            new Case("select * from ticket as t , project p, requirement r", Set.of("ticket", "project", "requirement")),
            new Case("select * from ticket t join wiki_page w on w.id = t.id left join ai_run r using (id)", Set.of("ticket", "wiki_page", "ai_run")),
            new Case("select * from ticket t join (select x from wiki_page) w on true", Set.of("ticket", "wiki_page")),
            new Case("select (select max(id) from wiki_page), t.id from ticket t", Set.of("ticket", "wiki_page")),
            new Case("select * from (select id from ticket) a, (select id from project) b", Set.of("ticket", "project")),
            new Case("select * from ticket t, lateral (select 1 from ai_run where ai_run.id = t.id) l", Set.of("ticket", "ai_run")),
            new Case("with c as (select id from ticket) select * from c, project", Set.of("ticket", "project")),
            new Case("with a as (select 1 from ticket), b (n) as (select 2 from project) select * from a, b", Set.of("ticket", "project")),
            new Case("select * from unnest(?) as u(x), ticket", Set.of("ticket")),
            new Case("select * from public.ticket", Set.of("ticket")),
            new Case("select * from ticket where a is distinct from b", Set.of("ticket")),
            new Case("select * from ticket /* from wiki_page */ where x = 'from project'", Set.of("ticket")),
            new Case("select * from ticket -- from wiki_page\n where x = 1", Set.of("ticket")),
            new Case("select * from only ticket, only project", Set.of("ticket", "project")));
        for (Case one : cases) {
            assertEquals(one.tables(), ReadsReport.tablesOf(one.sql()), one.sql());
        }
    }

    /** TASK-157, F2: a table in a comma list, a join or a subquery is as visible to the report as one after the first from. */
    @Test
    void aTableInACommaListAJoinOrASubqueryIsReportedAsUndeclared() {
        for (String sql : List.of("select * from ticket, wiki_page", "select * from ticket t join wiki_page w on true",
                "select * from ticket where id in (select id from wiki_page)", "select * from ticket t, (select 1 from wiki_page) w",
                "with c as (select 1 from wiki_page) select * from ticket, c")) {
            List<HeldStatements.Read> reads = whole();
            reads.add(3, new HeldStatements.Read(sql, "repeatable read", "3/1"));
            String failure = String.join("|", ReadsReport.decided("form", reads, SOURCES, true));
            assertTrue(failure.contains("wiki_page"), sql + " " + failure);
        }
    }

    /** TASK-157, F2: a write is found wherever it stands in a statement; a locking read is no write. */
    @Test
    void aWriteIsFoundInACteASubqueryAndEveryOtherPlace() {
        for (String statement : List.of("with changed as (update ai_run set state = 'x' returning id) select id from changed",
                "WITH c AS (INSERT INTO ai_run (id) VALUES (1) RETURNING id) SELECT id FROM c",
                "with c as (delete from ai_run returning id) select * from c",
                "select * from ticket where id in (with c as (update ai_run r set state = 'y' returning id) select id from c)",
                "select nextval('x')", "select pg_notify('a', 'b')", "select * into scratch from ticket", "with c as (select 1) select 1; drop table x",
                "with m as (merge into ai_run using ticket on true when matched then delete returning 1) select 1")) {
            assertTrue(ReadsReport.writes(statement), statement);
            List<HeldStatements.Read> written = whole();
            written.add(3, new HeldStatements.Read(statement, "repeatable read", "3/1"));
            assertTrue(ReadsReport.decided("write", written, SOURCES, true).toString().contains("a snapshot writes"), statement);
        }
        for (String statement : List.of("select * from ai_run for update", "select * from ai_run for no key update skip locked",
                "select * from ticket where title = 'update ai_run set x' or note = 'insert into y'", "select * from ticket /* delete from x */",
                "select * from ai_run r for update of r nowait", "select * from ticket where state = 'insert'")) {
            assertEquals(false, ReadsReport.writes(statement), statement);
        }
    }

    @Test
    void aWriteInsideTheSnapshotFailsButASetLocalAndALockingReadDoNot() {
        List<HeldStatements.Read> reads = whole();
        reads.add(3, new HeldStatements.Read("set local lock_timeout = 1000", "repeatable read", "3/1"));
        reads.add(3, new HeldStatements.Read("select * from permissions_revision for share", "repeatable read", "3/1"));
        assertEquals(List.of(), ReadsReport.decided("allowed", reads, SOURCES, true));
        for (String statement : List.of("insert into ai_run (id) values (?)", "update ai_run set state = ?", "delete from ai_run",
                "  UPDATE ai_run set x = 1", "call something()")) {
            List<HeldStatements.Read> written = whole();
            written.add(3, new HeldStatements.Read(statement, "repeatable read", "3/1"));
            List<String> failures = ReadsReport.decided("write", written, SOURCES, true);
            assertEquals(1, failures.size(), statement + " " + failures);
            assertTrue(failures.getFirst().contains("a snapshot writes"), failures.getFirst());
        }
    }

    /**
     * TASK-158, F2.3 (Codex report on TASK-157): the forms the report named, each with its table set. The full matrix against the
     * plans of PostgreSQL is {@link ReadsReportFormsTest}; these are the cases that need no database and stay readable.
     */
    @Test
    void theFormsOfTheReportAreReadCompletely() {
        record Case(String sql, Set<String> tables, boolean writes) {
        }
        List<Case> cases = List.of(
            new Case("select * from \"ticket\"", Set.of("ticket"), false),
            new Case("select * from \"public\".\"ticket\" t, \"wiki_page\" w", Set.of("ticket", "wiki_page"), false),
            new Case("select * from ticket t join wiki_page w on w.id = t.id, project p where p.id = t.id", Set.of("ticket", "wiki_page", "project"), false),
            new Case("select * from ticket t left join wiki_page w on left(w.x, 1) = t.x, project p", Set.of("ticket", "wiki_page", "project"), false),
            new Case("with ticket as (select * from ticket) select * from ticket", Set.of("ticket"), false),
            new Case("with ticket as (select 1) select * from public.ticket", Set.of("ticket"), false),
            new Case("with c as (select * from ticket) select * into scratch from c", Set.of("ticket"), true),
            new Case("update \"ai_run\" set state = 'x'", Set.of("ai_run"), true),
            new Case("update public.\"ai_run\" r set state = 'x' from \"ticket\" t where t.id = r.id", Set.of("ai_run", "ticket"), true),
            new Case("delete from \"ai_run\" using ticket", Set.of("ai_run", "ticket"), true),
            new Case("table ticket", Set.of("ticket"), false),
            new Case("select * from (table ticket) q", Set.of("ticket"), false),
            new Case("select extract(epoch from now()), substring(x from 2) from ticket", Set.of("ticket"), false),
            new Case("select * from ticket where x = $q$ from wiki_page $q$ and y = E'it\\'s from project'", Set.of("ticket"), false),
            new Case("set local lock_timeout = 1000", Set.of(), false));
        for (Case one : cases) {
            assertEquals(one.tables(), ReadsReport.tablesOf(one.sql()), one.sql());
            assertEquals(one.writes(), ReadsReport.writes(one.sql()), one.sql());
        }
    }

    /**
     * TASK-158, F2.3: what the reading cannot classify completely is a failure that names the statement, never a read that is left
     * out of the report. Truncated statements, forms of statements it does not know and text that does not close.
     */
    @Test
    void aFormTheReadingDoesNotKnowIsAFailureAndNeverSilentlyEmpty() {
        for (String sql : List.of("select * from", "select * from (", "select * from t1 join", "select * from t1 join t2 on a, ", "explain select 1",
                "{call something()}", "select 'open", "select /* open", "select $$ open", "select * from \"open", "select * from 1x", "foo bar",
                ";", "", "select * from t1 where a in (select * from)", "with c as select 1 select * from c", "with (select 1) select 1")) {
            assertThrows(ReadsSql.UnknownForm.class, () -> ReadsReport.tablesOf(sql), sql);
            List<HeldStatements.Read> reads = whole();
            reads.add(3, new HeldStatements.Read(sql, "repeatable read", "3/1"));
            String failure = String.join("|", ReadsReport.decided("unknown", reads, SOURCES, true));
            assertTrue(failure.contains("a form the reading does not know"), sql + " -> " + failure);
        }
    }

    /** TASK-158, F2.3: a statement that ran through a plain statement or a batch is as much part of the report as a prepared one. */
    @Test
    void aStatementThatWritesIsFoundWhicheverWayItWasRecorded() {
        List<HeldStatements.Read> reads = whole();
        reads.add(3, new HeldStatements.Read("with c as (update \"ai_run\" set state = 'x' returning id) select id from c", "repeatable read", "3/1"));
        assertTrue(ReadsReport.decided("quoted", reads, SOURCES, true).toString().contains("a snapshot writes"));
        List<HeldStatements.Read> batch = whole();
        batch.add(3, new HeldStatements.Read("with c as (select * from ai_run) select * into scratch from c", "repeatable read", "3/1"));
        assertTrue(ReadsReport.decided("select into", batch, SOURCES, true).toString().contains("a snapshot writes"));
    }

    /**
     * TASK-160, separate review H3, a named limit: which called system functions count as a write is decided by the list of
     * {@code SIDE_EFFECTS} of the reading (the functions that write: sequences, notifications, the large object functions that
     * create, change or delete). A system function that writes and that the list does not hold counts as a write only if the list is
     * extended; the reading names the call (so the check against the plan sees it), but a statement with it is no write for the report.
     * The statements the application records call none of them. The test keeps the boundary visible: a function moved into or out of the
     * list changes the answer here.
     */
    @Test
    void aSystemFunctionThatWritesIsAWriteOnlyWhenTheListOfSideEffectsHoldsItAndOthersAreNamedButNoWrite() {
        for (String listed : List.of("nextval('s')", "setval('s', 1)", "pg_notify('c', 'p')", "lo_create(0)", "lo_creat(-1)", "lo_import('/x')", "lo_unlink(1)",
                "lowrite(1, 'a')", "lo_put(1, 0, 'a')", "lo_from_bytea(0, 'a')", "lo_truncate(1, 0)", "lo_truncate64(1, 0)")) {
            assertTrue(ReadsReport.writes("select " + listed), listed);
        }
        for (String unlisted : List.of("pg_logical_emit_message(true, 'a', 'b')", "lo_export(1, '/tmp/x')", "lo_open(1, 131072)", "pg_replication_origin_create('x')")) {
            ReadsSql.Analysis analysis = ReadsSql.analyze("select " + unlisted);
            assertTrue(analysis.calls().contains(unlisted.substring(0, unlisted.indexOf('('))), unlisted + " is named: " + analysis.calls());
            assertEquals(false, analysis.writes(), unlisted + " is no write for the reading, a named limit of the list");
        }
    }
}
