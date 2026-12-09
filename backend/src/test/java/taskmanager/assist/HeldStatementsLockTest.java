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
 * TASK-157 (separate review H3): the wait proof of the withdrawal tests counts only a session that waits for the call under test.
 * A session that waits for some other lock, as a background execution or the clean up may, says nothing about the action.
 */
class HeldStatementsLockTest {
    private static String url() {
        return System.getProperty("taskmanager.test.jdbc-url", "jdbc:postgresql://localhost:5432/taskmanager");
    }

    private static String user() {
        return System.getProperty("taskmanager.test.username", "taskmanager");
    }

    private static String password() {
        return System.getProperty("taskmanager.test.password", "taskmanager");
    }

    private static Connection open() throws Exception {
        Connection connection = DriverManager.getConnection(url(), user(), password());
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

    @Test
    void onlyASessionThatWaitsForTheHolderCountsAsWaiting() throws Exception {
        JdbcTemplate jdbc = new JdbcTemplate(new DriverManagerDataSource(url(), user(), password()));
        jdbc.execute("create table if not exists held_statements_lock_probe (id int primary key)");
        jdbc.update("delete from held_statements_lock_probe");
        jdbc.update("insert into held_statements_lock_probe values (1), (2)");
        ExecutorService threads = Executors.newFixedThreadPool(3);
        try (Connection holder = open(); Connection stranger = open(); Connection strangerWaiting = open(); Connection action = open()) {
            lock(holder, 1);
            lock(stranger, 2);
            // An unrelated session waits for an unrelated lock for the whole test.
            Future<?> unrelated = threads.submit((Callable<Void>) () -> {
                lock(strangerWaiting, 2);
                return null;
            });
            long until = System.nanoTime() + 10_000_000_000L;
            while (jdbc.queryForObject("select count(*) from pg_stat_activity where ? = any(pg_blocking_pids(pid))", Integer.class, pid(stranger)) == 0) {
                if (System.nanoTime() > until) {
                    throw new AssertionError("the unrelated session does not wait");
                }
                Thread.sleep(5);
            }
            // An action that does not wait for the holder finishes: it must not be reported as waiting just because someone else waits.
            HeldStatements.holderIs(pid(holder));
            Future<?> quick = threads.submit(() -> {
                Thread.sleep(300);
                return 1;
            });
            assertEquals(false, HeldStatements.waitsForALockOrFinishes(quick, jdbc), "an action that ends without waiting for the holder");
            // An action that does wait for the holder is reported as waiting.
            Future<?> waits = threads.submit((Callable<Void>) () -> {
                lock(action, 1);
                return null;
            });
            assertEquals(true, HeldStatements.waitsForALockOrFinishes(waits, jdbc), "an action that waits for the holder");
            holder.rollback();
            stranger.rollback();
            waits.get();
            unrelated.get();
        } finally {
            threads.shutdownNow();
            jdbc.execute("drop table if exists held_statements_lock_probe");
        }
    }
}
