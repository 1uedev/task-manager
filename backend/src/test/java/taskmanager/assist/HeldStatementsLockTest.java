package taskmanager.assist;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

/**
 * TASK-157 (separate review H3) and TASK-158, F2.2: the wait proof of the withdrawal tests counts only the backend of the action
 * under test, identified by the label it carries, and only while that backend waits for the holder. A session that waits for some
 * other lock, or for the very same holder as another operation, says nothing about the action.
 */
class HeldStatementsLockTest {
    private static String url() throws java.sql.SQLException {
        return taskmanager.TestDatabase.createEmptyDatabase();
    }

    private static String user() {
        return taskmanager.TestDatabase.username();
    }

    private static String password() {
        return taskmanager.TestDatabase.password();
    }

    private static Connection open(String url) throws Exception {
        Connection connection = DriverManager.getConnection(url, user(), password());
        connection.setAutoCommit(false);
        return connection;
    }

    private static int pid(Connection connection) throws Exception {
        try (Statement statement = connection.createStatement(); var row = statement.executeQuery("select pg_backend_pid()")) {
            row.next();
            return row.getInt(1);
        }
    }

    private static void lock(Connection connection, int id) throws Exception {
        try (Statement statement = connection.createStatement()) {
            statement.execute("select * from held_statements_lock_probe where id = " + id + " for update");
        }
    }

    private static void label(Connection connection, String label) throws Exception {
        try (Statement statement = connection.createStatement()) {
            statement.execute("set application_name = '" + label + "'");
        }
    }

    @Test
    void onlyTheLabelledBackendOfTheActionCountsAsWaiting() throws Exception {
        String url = url();
        JdbcTemplate jdbc = new JdbcTemplate(new DriverManagerDataSource(url, user(), password()));
        jdbc.execute("create table if not exists held_statements_lock_probe (id int primary key)");
        jdbc.update("delete from held_statements_lock_probe");
        jdbc.update("insert into held_statements_lock_probe values (1), (2)");
        ExecutorService threads = Executors.newFixedThreadPool(4);
        try (Connection holder = open(url); Connection stranger = open(url); Connection strangerWaiting = open(url); Connection sameHolder = open(url);
             Connection action = open(url)) {
            lock(holder, 1);
            lock(stranger, 2);
            label(strangerWaiting, "stranger");
            label(sameHolder, "other-operation");
            label(action, "withdrawal");
            // An unrelated session waits for an unrelated lock for the whole test.
            Future<?> unrelated = threads.submit((Callable<Void>) () -> {
                lock(strangerWaiting, 2);
                return null;
            });
            // Another operation waits for the very same holder as the action will.
            Future<?> sameHolderWaits = threads.submit((Callable<Void>) () -> {
                lock(sameHolder, 1);
                return null;
            });
            long until = System.nanoTime() + 10_000_000_000L;
            while (jdbc.queryForObject("select count(*) from pg_stat_activity where ? = any(pg_blocking_pids(pid))", Integer.class, pid(stranger)) == 0
                    || jdbc.queryForObject("select count(*) from pg_stat_activity where ? = any(pg_blocking_pids(pid))", Integer.class, pid(holder)) == 0) {
                if (System.nanoTime() > until) {
                    throw new AssertionError("the unrelated sessions do not wait");
                }
                Thread.sleep(5);
            }
            // An action that does not wait for the holder finishes: it must not be reported as waiting just because someone else
            // waits, not even for the very same holder (TASK-158, F2.2).
            HeldStatements.holderIs(pid(holder));
            Future<?> quick = threads.submit(() -> {
                Thread.sleep(300);
                return 1;
            });
            assertEquals(false, HeldStatements.waitsForALockOrFinishes(quick, jdbc, "withdrawal"), "an action that ends without waiting for the holder");
            // An action that does wait for the holder is reported as waiting; with another label it is not the action.
            Future<?> waits = threads.submit((Callable<Void>) () -> {
                lock(action, 1);
                return null;
            });
            assertEquals(true, HeldStatements.waitsForALockOrFinishes(waits, jdbc, "withdrawal"), "an action that waits for the holder");
            // The other operation was queued first: it gets the row when the holder ends and gives it up for the action.
            holder.rollback();
            stranger.rollback();
            sameHolderWaits.get();
            sameHolder.rollback();
            waits.get();
            unrelated.get();
        } finally {
            threads.shutdownNow();
            jdbc.execute("drop table if exists held_statements_lock_probe");
        }
    }

    /**
     * TASK-158, H5 of the separate review: the label the matrices really use. {@link HeldStatements#labelled} names the backend of
     * an action with {@code set_config(..., true)}, which holds for the transaction only, while the test above sets the session
     * name. Here the action itself is wrapped by {@code labelled}: PostgreSQL shows its backend under the label while it waits for
     * the holder, and the label is gone with the transaction.
     */
    @Test
    void theLabelOfTheWrapperNamesTheBackendOfTheActionForTheWholeTransaction() throws Exception {
        String url = url();
        DriverManagerDataSource dataSource = new DriverManagerDataSource(url, user(), password());
        JdbcTemplate jdbc = new JdbcTemplate(dataSource);
        jdbc.execute("create table if not exists held_statements_lock_probe (id int primary key)");
        jdbc.update("delete from held_statements_lock_probe");
        jdbc.update("insert into held_statements_lock_probe values (1)");
        ExecutorService threads = Executors.newFixedThreadPool(2);
        try (Connection holder = open(url)) {
            lock(holder, 1);
            HeldStatements.holderIs(pid(holder));
            Runnable action = HeldStatements.labelled(new org.springframework.jdbc.datasource.DataSourceTransactionManager(dataSource), jdbc,
                "labelled-withdrawal", () -> jdbc.queryForList("select * from held_statements_lock_probe where id = 1 for update"));
            Future<?> waits = threads.submit(action);
            assertEquals(true, HeldStatements.waitsForALockOrFinishes(waits, jdbc, "labelled-withdrawal"),
                "the labelled action is seen waiting for the holder under its own label");
            holder.rollback();
            waits.get();
            assertEquals(0, jdbc.queryForObject("select count(*) from pg_stat_activity where application_name = 'labelled-withdrawal'", Integer.class),
                "the label ends with the transaction of the action");
        } finally {
            threads.shutdownNow();
            jdbc.execute("drop table if exists held_statements_lock_probe");
        }
    }
}
