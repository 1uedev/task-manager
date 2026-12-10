package taskmanager.assist;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import taskmanager.TestDatabase;

/**
 * TASK-158, F2.3 (Codex report on TASK-157): the SQL forms the reads report must understand, proved against PostgreSQL itself
 * instead of against a list of cases the author chose. Every form is written once as a template and spelled in seven ways for the
 * names of its tables (plain, quoted, qualified with the schema, quoted and qualified, upper case, and, since TASK-159, written as
 * Unicode escaped names qualified and unqualified with another escape character), once with all names alike and once mixed. For each statement the tables the reading finds must equal the relations of the plan the server makes, and a
 * statement that the plan shows to change rows must be seen as a write.
 */
class ReadsReportFormsTest {
    private static final String SCHEMA = "rr_forms";
    private static Connection connection;

    @BeforeAll
    static void createTables() throws Exception {
        String url = TestDatabase.createEmptyDatabase();
        connection = DriverManager.getConnection(url, TestDatabase.username(), TestDatabase.password());
        connection.setAutoCommit(true);
        try (Statement statement = connection.createStatement()) {
            statement.execute("create schema " + SCHEMA);
            for (int i = 1; i <= 4; i++) {
                statement.execute("create table " + SCHEMA + ".t" + i + " (id int primary key, x int, s text)");
            }
            statement.execute("create sequence " + SCHEMA + ".sq");
            // Functions of the application: one that writes, one that cannot (stable and immutable functions cannot write).
            statement.execute("create function " + SCHEMA + ".app_write() returns int language sql volatile as $$ insert into " + SCHEMA
                + ".t1 values (1, 1, 'x') returning 1 $$");
            statement.execute("create function " + SCHEMA + ".app_pure(int) returns int language sql immutable as 'select $1'");
            statement.execute("create function " + SCHEMA + ".app_stable() returns int language sql stable as 'select 1'");
            statement.execute("set search_path to " + SCHEMA);
        }
    }

    @AfterAll
    static void close() throws Exception {
        connection.close();
    }

    record Form(String name, String sql, boolean writes) {
    }

    private static Form read(String name, String sql) {
        return new Form(name, sql, false);
    }

    private static Form write(String name, String sql) {
        return new Form(name, sql, true);
    }

    /** The forms; {1} to {4} are the four tables in the spelling of the variant, {q1} a table always written with its schema. */
    static List<Form> forms() {
        return List.of(
            read("plain", "select * from {1}"),
            read("comma list", "select * from {1} a, {2} b, {3} c where a.id = b.id and b.id = c.id"),
            read("join on then comma list", "select * from {1} a join {2} b on a.id = b.id, {3} c where c.id = a.id"),
            read("join using", "select * from {1} a join {2} b using (id) join {3} c using (id)"),
            read("natural join", "select * from {1} natural join {2}"),
            read("cross join", "select * from {1} a cross join {2} b"),
            read("left join", "select a.id, b.x from {1} a left join {2} b on a.id = b.id where b.x is not null"),
            read("functions named like joins in on", "select * from {1} a join {2} b on left(a.s, 1) = right(b.s, 1), {3} c where c.id = a.id"),
            read("parenthesized join", "select * from ({1} a join {2} b on a.id = b.id) join {3} c on c.id = a.id"),
            read("subquery in from", "select * from (select * from {1}) q, {2} b where q.id = b.id"),
            read("subqueries in where", "select * from {1} where id in (select id from {2} where x in (select x from {3}))"),
            read("scalar subquery and exists", "select (select max(id) from {2}) as m from {1} a where exists (select 1 from {3} c where c.id = a.id)"),
            read("lateral", "select * from {1} a, lateral (select * from {2} b where b.id = a.id) l"),
            read("subquery in on", "select * from {1} a join {2} b on b.id in (select id from {3})"),
            read("table command", "table {1}"),
            read("table command in a subquery", "select * from (table {1}) q, {2} b where q.id = b.id"),
            read("set operations", "select id from {1} union select id from {2} intersect select id from {3}"),
            read("values with a subquery", "values ((select max(id) from {1}))"),
            read("values in from", "select * from (values (1)) v(i), {2} b where v.i = b.id"),
            read("locking read", "select * from {1} a join {2} b on true for update of a"),
            read("with", "with c as (select * from {1}) select * from c, {2} b where c.id = b.id"),
            read("with name of another table", "with t1 as (select * from {2}) select * from t1"),
            read("with name of its own table in the body", "with t1 as (select * from {1}) select * from t1"),
            read("with name shadows only unqualified names", "with t1 as (select 1 as id) select * from {q1}"),
            read("with chain", "with a1 as (select * from {1}), a2 as (select * from a1 join {2} b using (id)) select * from a2"),
            read("with recursive", "with recursive r(id) as (select id from {1} union all select r.id + 1 from r join {2} b on b.id = r.id) select * from r"),
            read("with in a subquery", "select * from (with c as (select * from {1}) select * from c) q, {2} b where q.id = b.id"),
            read("with name of an unused table", "with t2 as (select * from {1}) select * from t2 a join {3} b on a.id = b.id"),
            read("with materialized", "with c as materialized (select * from {1}) select * from c"),
            write("with update", "with u as (update {1} set x = 1 returning id) select * from u join {2} b using (id)"),
            write("with delete and insert", "with d as (delete from {1} where id = 1 returning id), i as (insert into {2} select * from {3} returning id) select * from d, i"),
            write("insert select", "insert into {1} select * from {2}"),
            write("insert values", "insert into {1} (id) values ((select max(id) from {2}))"),
            write("update from", "update {1} a set x = b.x from {2} b where a.id = b.id"),
            write("update subquery", "update {1} set x = (select max(x) from {2})"),
            write("delete using", "delete from {1} a using {2} b where a.id = b.id"),
            write("delete subquery", "delete from {1} where id in (select id from {2})"),
            write("merge", "merge into {1} t using {2} s on t.id = s.id when matched then delete"),
            write("with select into", "with c as (select * from {1}) select * into scratch_sel from c"),
            write("select into temp", "select * into temp scratch_sel2 from {1}"),
            write("create table as", "create table scratch_ctas as select * from {1}"),
            read("from inside functions", "select extract(year from now()) as y, substring(s from 2) as s2, trim(both 'x' from s) as t, overlay(s placing 'a' from 1) as o from {1}"),
            read("distinct from", "select * from {1} where x is distinct from 1 and x is not distinct from id"),
            read("comments and quoted column", "select 'from t4' as a, \"x\" from {1} /* from t3 /* nested from t2 */ from t3 */ -- from t2"),
            read("dollar quoted", "select $$ from t4 $$ as a, $q$ join t3 $q$ as b from {1}"),
            read("set returning function", "select * from generate_series(1, 3) g(i), {1} a where a.id = g.i"),
            read("unnest with ordinality", "select * from unnest(array[1, 2]) with ordinality as u(v, n), {1} a where a.id = u.v"),
            read("rows from", "select * from rows from (generate_series(1, 2), generate_series(1, 3)) r(a, b), {1} z where z.id = r.a"),
            read("alias with columns", "select * from {1} as a(i, j, k) where a.i = 1"),
            read("only and star", "select * from only {1}, {2} *"),
            read("tablesample", "select * from {1} a tablesample system (100), {2} b"),
            read("aliases that are keywords", "select * from {1} as \"where\", {2} as \"select\" where \"where\".id = \"select\".id"),
            read("filter with subquery", "select count(*) filter (where id in (select id from {3})) from {1}"),
            read("join on with exists then comma", "select * from {1} a join {2} b on a.id = b.id and exists (select 1 from {3} c where c.id = a.id), {4} d where d.id = a.id"),
            read("nested scalar subqueries", "select * from {1} a where a.id = (select id from {2} b where b.x = (select max(x) from {3}) limit 1) limit 10 offset 0"),
            read("limit with a subquery", "select * from {1} order by id limit (select 1)"),
            read("union all with order", "select a.id from {1} a union all select b.id from {2} b order by 1"),
            read("join lateral then comma", "select * from {1} a join lateral (select * from {2} b where b.id = a.id limit 1) l on true, {3} c where c.id = a.id"),
            read("array subquery", "select * from {1} a where a.s = any (array(select s from {2}))"),
            read("locking read of one", "select * from {1} a, {2} b where a.id = b.id for share of b"),
            // TASK-158, F2.3 (separate review C2): a function with a side effect writes wherever the text puts it, also as an entry of
            // the from list, where the plan shows no change of rows.
            write("side effect in the select list", "select nextval('" + SCHEMA + ".sq')"),
            write("side effect as the only from entry", "select * from nextval('" + SCHEMA + ".sq')"),
            write("side effect as a from entry after a table", "select * from {1} a, setval('" + SCHEMA + ".sq', 5) v"),
            write("side effect as a lateral from entry", "select * from {1} a, lateral nextval('" + SCHEMA + ".sq') v"),
            write("side effect as a from entry with column aliases", "select * from nextval('" + SCHEMA + ".sq') as v(n)"),
            write("side effect in a where clause", "select * from {1} where id = nextval('" + SCHEMA + ".sq')"),
            write("side effect in a join condition", "select * from {1} a join {2} b on a.id = b.id and nextval('" + SCHEMA + ".sq') > 0, {3} c"),
            write("side effect qualified with the schema", "select * from pg_catalog.nextval('" + SCHEMA + ".sq')"),
            write("side effect quoted", "select * from \"nextval\"('" + SCHEMA + ".sq')"),
            write("notification", "select pg_notify('c', 'p')"),
            write("notification as a from entry", "select * from pg_notify('c', 'p')"),
            write("large object", "select lo_create(0)"),
            // TASK-158 (separate review H1): forms the reading understands, kept in the catalog so a later change of the reader
            // cannot lose them.
            write("on conflict do update with a subquery", "insert into {1} (id, x) values (1, 1) on conflict (id) do update set x = (select max(x) from {2})"),
            write("insert returning a subquery", "insert into {1} (id) values (1) returning (select max(x) from {2})"),
            write("merge with update and insert", "merge into {1} t using {2} s on t.id = s.id when matched then update set x = s.x when not matched then insert (id) values (s.id)"),
            read("window clause", "select count(*) over w from {1} window w as (partition by id order by x)"),
            read("is distinct from in a join before a comma list", "select * from {1} a join {2} b on a.x is distinct from b.x, {3} c where c.id = a.id"),
            read("exists with table command", "select * from {1} where exists (table {2})"),
            read("locking read for no key update", "select * from {1} for no key update"),
            read("escaped string with a quote", "select E'it\\'s from t4' as a from {1}"),
            read("full join using", "select * from {1} a full join {2} b using (id)"),
            read("chain of joins with conditions", "select * from {1} a join {2} b on a.id = b.id join {3} c on c.id = b.id join {4} d on d.id = c.id"));
    }

    private static final int VARIANTS = 8;

    /** Every character of the name as a Unicode escape of four hex digits (TASK-159, F3). */
    private static String escaped(String name, char escape) {
        StringBuilder out = new StringBuilder();
        name.chars().forEach(c -> out.append(escape).append(String.format("%04X", c)));
        return out.toString();
    }

    /**
     * The table {@code n} spelled as variant 0 to 4; variant 5 mixes them by table number; variants 6 and 7 write the names as
     * Unicode escaped quoted names ({@code U&"..."}), qualified with the schema and with another escape character given by
     * {@code UESCAPE} (TASK-159, F3).
     */
    private static String spell(int n, int variant, boolean qualified) {
        int how = variant == 5 ? n % 5 : variant;
        if (qualified && (how == 0 || how == 1 || how == 4)) {
            how = how == 1 ? 3 : 2;
        }
        if (qualified && how == 7) {
            how = 6;
        }
        return switch (how) {
            case 0 -> "t" + n;
            case 1 -> "\"t" + n + "\"";
            case 2 -> SCHEMA + ".t" + n;
            case 3 -> "\"" + SCHEMA + "\".\"t" + n + "\"";
            case 6 -> "U&\"" + escaped(SCHEMA, '\\') + "\".U&\"" + escaped("t" + n, '\\') + "\"";
            case 7 -> "u&\"" + escaped("t" + n, '!') + "\" uescape '!'";
            default -> "T" + n;
        };
    }

    static String spelled(String template, int variant) {
        String sql = template;
        for (int n = 1; n <= 4; n++) {
            sql = sql.replace("{q" + n + "}", spell(n, variant, true)).replace("{" + n + "}", spell(n, variant, false));
        }
        return sql;
    }

    @Test
    void everyFormInEverySpellingReadsTheTablesThePlannerReads() {
        List<String> mismatches = new ArrayList<>();
        int checked = 0;
        for (Form form : forms()) {
            for (int variant = 0; variant < VARIANTS; variant++) {
                String sql = spelled(form.sql(), variant);
                PlannerTables.Result planned = PlannerTables.of(connection, sql);
                if (planned.plan() == null) {
                    mismatches.add(form.name() + " [" + variant + "] cannot be planned: " + planned.failure() + " :: " + sql);
                    continue;
                }
                checked++;
                try {
                    if (!planned.plan().relations().equals(ReadsReport.tablesOf(sql))) {
                        mismatches.add(form.name() + " [" + variant + "] planner " + planned.plan().relations() + " reading " + ReadsReport.tablesOf(sql) + " :: " + sql);
                    }
                    if (ReadsReport.writes(sql) != form.writes()) {
                        mismatches.add(form.name() + " [" + variant + "] writes " + ReadsReport.writes(sql) + ", expected " + form.writes() + " :: " + sql);
                    }
                    if (planned.plan().modifies() && !ReadsReport.writes(sql)) {
                        mismatches.add(form.name() + " [" + variant + "] the plan changes rows, the reading does not see a write :: " + sql);
                    }
                } catch (RuntimeException unreadable) {
                    mismatches.add(form.name() + " [" + variant + "] cannot be read: " + unreadable.getMessage() + " :: " + sql);
                }
            }
        }
        assertEquals(forms().size() * VARIANTS, checked, "every form in every spelling ran");
        assertTrue(checked > 300, "the forms ran: " + checked);
        assertEquals(List.of(), mismatches, mismatches.size() + " mismatches");
    }

    /**
     * TASK-158, F2.3 (separate review C2): what a function of the application writes inside the database is beyond the text and
     * beyond the plan, so the check against the planner names every volatile function of the application a statement can call,
     * in the select list and as an entry of the from list alike; a function that cannot write (stable or immutable) and the
     * functions of the system schemas are no finding.
     */
    @Test
    void aCallOfAVolatileFunctionOfTheApplicationIsNamedByTheCheckAgainstThePlanner() throws Exception {
        org.springframework.jdbc.core.JdbcTemplate jdbc = new org.springframework.jdbc.core.JdbcTemplate(
            new org.springframework.jdbc.datasource.SingleConnectionDataSource(connection, true));
        java.util.function.Function<String, List<HeldStatements.Read>> recorded = sql -> List.of(new HeldStatements.Read(sql, "repeatable read", "1"));
        for (String sql : List.of("select " + SCHEMA + ".app_write()", "select * from " + SCHEMA + ".app_write() as w(n)",
                "select * from " + SCHEMA + ".t2 where id = " + SCHEMA + ".app_write()", "select " + SCHEMA + ".\"app_write\"()")) {
            List<String> failures = ReadsReport.againstThePlanner("function", recorded.apply(sql), jdbc);
            assertEquals(1, failures.size(), sql + " " + failures);
            assertTrue(failures.getFirst().contains(SCHEMA + ".app_write") && failures.getFirst().contains("volatile function"), failures.getFirst());
        }
        for (String sql : List.of("select " + SCHEMA + ".app_pure(1)", "select " + SCHEMA + ".app_stable()", "select random(), now(), count(*) from " + SCHEMA + ".t1",
                "select coalesce(max(x), 0) from " + SCHEMA + ".t1 where id in (1, 2)")) {
            assertEquals(List.of(), ReadsReport.againstThePlanner("function", recorded.apply(sql), jdbc), sql);
        }
    }

    /**
     * The check of recorded statements against the planner ({@link ReadsReport#againstThePlanner}) is itself proved: a statement
     * whose reading agrees with the plan passes, a statement the server cannot plan is a failure that names it, and a statement
     * whose plan reads a table the text does not name (a view over another table, the one thing a reading of the text cannot know)
     * is a failure too, never a silent pass.
     */
    @Test
    void theCheckAgainstThePlannerFailsWhereTheReadingAndThePlanDiffer() throws Exception {
        try (Statement statement = connection.createStatement()) {
            statement.execute("create or replace view " + SCHEMA + ".v1 as select * from " + SCHEMA + ".t1");
        }
        org.springframework.jdbc.core.JdbcTemplate jdbc = new org.springframework.jdbc.core.JdbcTemplate(
            new org.springframework.jdbc.datasource.SingleConnectionDataSource(connection, true));
        java.util.function.Function<String, List<HeldStatements.Read>> recorded = sql -> List.of(new HeldStatements.Read(sql, "repeatable read", "1"));
        assertEquals(List.of(), ReadsReport.againstThePlanner("agreeing", recorded.apply("select * from " + SCHEMA + ".t1 a join " + SCHEMA + ".t2 b on a.id = b.id"), jdbc));
        List<String> unplannable = ReadsReport.againstThePlanner("unplannable", recorded.apply("select * from " + SCHEMA + ".no_such_table"), jdbc);
        assertEquals(1, unplannable.size(), unplannable.toString());
        assertTrue(unplannable.getFirst().contains("cannot plan") && unplannable.getFirst().contains("no_such_table"), unplannable.getFirst());
        List<String> hidden = ReadsReport.againstThePlanner("view", recorded.apply("select * from " + SCHEMA + ".v1"), jdbc);
        assertEquals(1, hidden.size(), hidden.toString());
        assertTrue(hidden.getFirst().contains("the plan reads [t1]"), hidden.getFirst());
        List<String> writing = ReadsReport.againstThePlanner("write", recorded.apply("delete from " + SCHEMA + ".t1 where id = 1"), jdbc);
        assertEquals(List.of(), writing, "a write the reading sees too passes");
    }
}
