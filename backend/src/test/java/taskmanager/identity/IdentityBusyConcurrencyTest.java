package taskmanager.identity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import taskmanager.AdministrationFixture;
import taskmanager.TestDatabase;
import taskmanager.identity.ApiClient.Response;
import taskmanager.identity.account.AccountService;
import taskmanager.identity.account.AccountService.Issued;
import taskmanager.platform.AdministrationRight;
import taskmanager.platform.CompanyContext;

/**
 * TASK-172 (Codex review of TASK-170, H2 and H3; evidence, not a fix): the measured case of TASK-168 is many logins of one
 * account at once. This class holds the account row and lets eight requests wait for it at the same time, proved at the
 * database through {@code pg_stat_activity} and not by sleeping, in two waves one after the other. A second test mixes logins
 * over an own session with administrative reads of other people for a while and requires that no answer is 500 and that
 * PostgreSQL detected no deadlock (a deadlock would be answered 503 and so hide behind the right status).
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = { "taskmanager.identity.source-failure-threshold=100000", "taskmanager.identity.user-failure-threshold=100000",
        "spring.datasource.hikari.connection-init-sql=SET lock_timeout = '3s'", "spring.datasource.hikari.maximum-pool-size=40" })
class IdentityBusyConcurrencyTest {
    private static final String DATABASE = freshDatabase();
    private static final String STRONG = "Correct-Horse-Battery-9";
    private static final ExecutorService POOL = Executors.newCachedThreadPool();

    private static String freshDatabase() {
        try {
            return TestDatabase.createEmptyDatabase();
        } catch (SQLException failure) {
            throw new IllegalStateException(failure);
        }
    }

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> DATABASE);
        registry.add("spring.datasource.username", TestDatabase::username);
        registry.add("spring.datasource.password", TestDatabase::password);
    }

    @AfterAll
    static void stopThreads() {
        POOL.shutdownNow();
    }

    @Value("${local.server.port}") int port;
    @Autowired AccountService accounts;
    @Autowired JdbcTemplate jdbc;
    @Autowired CompanyContext companies;
    @Autowired PlatformTransactionManager transactions;

    private record Person(ApiClient browser, UUID id, String username) {
    }

    private Person person(String name, AdministrationRight... rights) {
        Issued issued = accounts.create("test", name, null);
        if (rights.length > 0) {
            AdministrationFixture.grant(jdbc, companies, transactions, issued.account().id(), false, rights);
        }
        ApiClient browser = new ApiClient(port);
        assertEquals(200, browser.get("/api/v1/session").status());
        assertEquals(200, browser.post("/api/v1/session", Map.of("username", name, "password", issued.oneTimePassword())).status());
        assertEquals(200, browser.post("/api/v1/session/password", Map.of("currentPassword", issued.oneTimePassword(), "newPassword", STRONG)).status());
        return new Person(browser, issued.account().id(), name);
    }

    private ApiClient visitor() {
        ApiClient browser = new ApiClient(port);
        assertEquals(200, browser.get("/api/v1/session").status());
        return browser;
    }

    private long deadlocks() {
        return jdbc.queryForObject("select deadlocks from pg_stat_database where datname = current_database()", Long.class);
    }

    private int waitingForLocks() {
        return jdbc.queryForObject("select count(*) from pg_stat_activity where datname = current_database() and wait_event_type = 'Lock'", Integer.class);
    }

    @Test
    void eightLoginsOfOneAccountWaitingAtTheSameTimeAreAllBusyInTwoWavesAndTheNextOneSucceeds() throws Exception {
        Person target = person("wave-target");
        int sessions = jdbc.queryForObject("select count(*) from identity_session where account_id = ?", Integer.class, target.id());
        CountDownLatch locked = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        Future<?> holder = POOL.submit(() -> new TransactionTemplate(transactions).executeWithoutResult(status -> {
            jdbc.queryForList("select id from identity_account where id = ? for update", target.id());
            locked.countDown();
            try {
                release.await(60, TimeUnit.SECONDS);
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
            }
        }));
        assertTrue(locked.await(15, TimeUnit.SECONDS));
        try {
            for (int wave = 1; wave <= 2; wave++) {
                List<Future<Response>> answers = new ArrayList<>();
                for (int i = 0; i < 8; i++) {
                    ApiClient browser = visitor();
                    answers.add(POOL.submit(() -> browser.post("/api/v1/session", Map.of("username", target.username(), "password", STRONG))));
                }
                long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
                int waiting = 0;
                while (waiting < 8 && System.nanoTime() < deadline) {
                    waiting = waitingForLocks();
                    Thread.sleep(25);
                }
                assertTrue(waiting >= 8, "wave " + wave + ": eight logins wait for the row at the same time, saw " + waiting);
                for (Future<Response> answer : answers) {
                    Response response = answer.get(30, TimeUnit.SECONDS);
                    assertEquals(503, response.status(), "wave " + wave + ": " + response.body());
                    assertEquals("auth.busy", response.code());
                    assertEquals("1", response.header("Retry-After"));
                    assertEquals(List.of(), response.setCookies(), "no session cookie");
                }
                assertEquals(sessions, jdbc.queryForObject("select count(*) from identity_session where account_id = ?", Integer.class, target.id()),
                    "wave " + wave + ": no session was left behind");
            }
        } finally {
            release.countDown();
            holder.get(15, TimeUnit.SECONDS);
        }
        Response again = visitor().post("/api/v1/session", Map.of("username", target.username(), "password", STRONG));
        assertEquals(200, again.status(), again.body());
    }

    /**
     * TASK-173, review F1 of the Codex review of TASK-172, as a fixed queue and not as luck: a mass revoke of the sessions of one
     * account (here the deactivation by an administrator) takes the expired open row E of that account first and then the open
     * session S the person is logging in with. If the login held S and then waited for E (the clean up of old sessions), the two
     * would wait for each other. E is held by a transaction of the test until the revoke has queued for it and the login has run;
     * the login must finish without waiting for E, so the revoke gets E, then S, and neither is a deadlock or a failure.
     */
    @Test
    void aMassRevokeThatHoldsAnExpiredSessionRowOfTheOldSessionAccountNeverMakesALoginWaitForIt() throws Exception {
        Person admin = person("cycle-admin", AdministrationRight.ACCOUNTS_MANAGE);
        Person target = person("cycle-target");
        Issued created = accounts.create("test", "cycle-old", null);
        UUID old = created.account().id();
        ApiClient browser = new ApiClient(port);
        assertEquals(200, browser.get("/api/v1/session").status());
        assertEquals(200, browser.post("/api/v1/session", Map.of("username", "cycle-old", "password", created.oneTimePassword())).status());
        assertEquals(200, browser.post("/api/v1/session/password", Map.of("currentPassword", created.oneTimePassword(), "newPassword", STRONG)).status());
        // The expired row comes after the logins, because a login deletes expired rows it can reach. The open session is then written
        // again behind it, so that the sessions of the account are scanned in the order E, S.
        UUID expired = UUID.randomUUID();
        jdbc.update("""
            insert into identity_session (id, account_id, token_hash, csrf_hash, started_at, expires_at, restricted, created_at)
            values (?, ?, decode(md5(random()::text) || md5(random()::text), 'hex'), decode(md5(random()::text) || md5(random()::text), 'hex'),
                    now() - interval '20 days', now() - interval '10 days', false, now() - interval '20 days')
            """, expired, old);
        UUID open = jdbc.queryForObject("select id from identity_session where account_id = ? and revoked_at is null and id <> ?", UUID.class, old, expired);
        jdbc.update("with moved as (delete from identity_session where id = ? returning *) insert into identity_session select * from moved", open);
        long before = deadlocks();
        CountDownLatch locked = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        Future<?> holder = POOL.submit(() -> new TransactionTemplate(transactions).executeWithoutResult(status -> {
            jdbc.queryForList("select id from identity_session where id = ? for update", expired);
            locked.countDown();
            try {
                release.await(60, TimeUnit.SECONDS);
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
            }
        }));
        assertTrue(locked.await(15, TimeUnit.SECONDS));
        Future<Response> revoke;
        Future<Response> login;
        try {
            revoke = POOL.submit(() -> admin.browser().post("/api/v1/accounts/" + old + "/deactivate", Map.of()));
            long end = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
            while (waitingForLocks() < 1 && !revoke.isDone() && System.nanoTime() < end) {
                Thread.sleep(10);
            }
            assertTrue(waitingForLocks() >= 1, "the mass revoke waits for the expired row"
                + (revoke.isDone() ? ", but it answered " + revoke.get().status() + " " + revoke.get().body() : ""));
            login = POOL.submit(() -> browser.post("/api/v1/session", Map.of("username", target.username(), "password", STRONG)));
            // Either the login finished (the fix) or it queued behind the revoke for the same row (the cycle).
            end = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
            while (!login.isDone() && waitingForLocks() < 2 && System.nanoTime() < end) {
                Thread.sleep(10);
            }
        } finally {
            release.countDown();
            holder.get(15, TimeUnit.SECONDS);
        }
        Response l = login.get(30, TimeUnit.SECONDS);
        Response r = revoke.get(30, TimeUnit.SECONDS);
        assertEquals(200, l.status(), "the login: " + l.body());
        assertEquals(200, r.status(), "the mass revoke: " + r.body());
        // A deadlock ends one request with 503, caught above; the counter is the second line and lags by up to a second.
        Thread.sleep(2500);
        assertEquals(before, deadlocks(), "PostgreSQL detected no deadlock");
    }

    @Test
    void loginsOverOwnSessionsAndAdministrativeReadsNeverEndInAnInternalErrorOrADeadlock() throws Exception {
        Person admin = person("mix-admin", AdministrationRight.ACCOUNTS_MANAGE, AdministrationRight.SESSION_DURATION_MANAGE);
        List<Person> people = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            people.add(person("mix-" + i));
        }
        long before = deadlocks();
        List<Future<List<Integer>>> runs = new ArrayList<>();
        for (Person person : people) {
            runs.add(POOL.submit(() -> {
                List<Integer> statuses = new ArrayList<>();
                for (int round = 0; round < 15; round++) {
                    statuses.add(person.browser().post("/api/v1/session", Map.of("username", person.username(), "password", STRONG)).status());
                    statuses.add(person.browser().get("/api/v1/session").status());
                    statuses.add(person.browser().delete("/api/v1/session").status());
                    // The logout removes the CSRF cookie too; a visit sets it again like a browser would.
                    statuses.add(person.browser().get("/api/v1/session").status());
                    statuses.add(person.browser().post("/api/v1/session", Map.of("username", person.username(), "password", STRONG)).status());
                }
                return statuses;
            }));
        }
        // The administration works on the same accounts the people log in to: each action locks its target account after the rights check
        // has taken the session row of the administrator, the pairing review F1 of TASK-172 found a cycle for.
        runs.add(POOL.submit(() -> {
            List<Integer> statuses = new ArrayList<>();
            for (int round = 0; round < 40; round++) {
                statuses.add(admin.browser().get("/api/v1/accounts").status());
                statuses.add(admin.browser().get("/api/v1/accounts/audit").status());
                statuses.add(admin.browser().get("/api/v1/settings/session-duration").status());
                statuses.add(admin.browser().post("/api/v1/accounts/" + people.get(round % people.size()).id() + "/clear-login-delay", Map.of()).status());
            }
            return statuses;
        }));
        int answers = 0;
        for (Future<List<Integer>> run : runs) {
            for (int status : run.get(120, TimeUnit.SECONDS)) {
                answers++;
                // Only success: a 503 here would be a lock wait that ran out, possibly a deadlock; a 401 a failed login.
                assertTrue(status == 200 || status == 204, "unexpected status " + status);
            }
        }
        // A deadlock would end a request with 503, caught above; the counter is the second line and lags by up to a second.
        Thread.sleep(2500);
        assertTrue(answers > 300);
        assertEquals(before, deadlocks(), "PostgreSQL detected no deadlock; a 503 would hide one");
    }
}
