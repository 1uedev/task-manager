package taskmanager.identity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.reset;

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
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.CannotCreateTransactionException;
import org.springframework.transaction.TransactionSystemException;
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
import taskmanager.identity.session.LoginThrottle;
import taskmanager.platform.AdministrationRight;
import taskmanager.platform.CompanyContext;

/**
 * TASK-170 (DEC-200): a lock that the database does not grant in time ends every HTTP path of the identity module with
 * 503 {@code auth.busy} and {@code Retry-After}, never with 500. The runs of TASK-168 showed it for the login of one account
 * from several threads: the login locks the account row, a second one waited longer than the lock timeout and was answered
 * with 500 {@code server.internal_error}.
 *
 * <p>Every test holds exactly one lock from a second transaction, like a slow concurrent request, and calls one path. The
 * lock timeout of the connections is 400 ms here instead of 5 s so the cases stay short; the rights check keeps its own 5 s. Each case
 * also proves what the refused request left behind: no session, no failed attempt, an unused one time password, an unchanged
 * password or account. Afterwards the lock is released and the same request succeeds, so 503 really means "repeat".
 */
@ExtendWith(OutputCaptureExtension.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = { "taskmanager.identity.source-failure-threshold=100000", "taskmanager.identity.user-failure-threshold=100000",
        "spring.datasource.hikari.connection-init-sql=SET lock_timeout = '400ms'" })
class IdentityBusyApiTest {
    private static final String DATABASE = freshDatabase();
    private static final String STRONG = "Correct-Horse-Battery-9";
    private static final String OTHER = "Another-Strong-Password-41";
    private static final AtomicInteger COUNTER = new AtomicInteger();
    private static final ExecutorService POOL = Executors.newCachedThreadPool();
    /** The key of the advisory lock of the administration, see {@code AccountRepository}. */
    private static final long ADMINISTRATION_LOCK = 7_240_001L;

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
    /** The counter of failed logins; a spy so the transaction of its clean up can be made to fail like a database that cannot open one. */
    @MockitoSpyBean LoginThrottle throttle;

    private record Person(ApiClient browser, UUID id, String username) {
    }

    private Issued create() {
        return accounts.create("test", "busy-" + COUNTER.incrementAndGet(), null);
    }

    /** A visitor who has fetched the session state, so the CSRF cookie is set like in a browser. */
    private ApiClient visitor() {
        ApiClient browser = new ApiClient(port);
        assertEquals(200, browser.get("/api/v1/session").status());
        return browser;
    }

    private Person login(Issued issued, String password) {
        ApiClient browser = visitor();
        Response login = browser.post("/api/v1/session", Map.of("username", issued.account().username(), "password", password));
        assertEquals(200, login.status(), login.body());
        return new Person(browser, issued.account().id(), issued.account().username());
    }

    /** A person with a complete login who has chosen their own password. */
    private Person person(AdministrationRight... rights) {
        Issued issued = create();
        if (rights.length > 0) {
            AdministrationFixture.grant(jdbc, companies, transactions, issued.account().id(), false, rights);
        }
        Person first = login(issued, issued.oneTimePassword());
        Response changed = first.browser().post("/api/v1/session/password", Map.of("currentPassword", issued.oneTimePassword(), "newPassword", STRONG));
        assertEquals(200, changed.status(), changed.body());
        return first;
    }

    /** A lock held by a transaction of its own until {@link #close()}. */
    private final class Held implements AutoCloseable {
        private final CountDownLatch release = new CountDownLatch(1);
        private final Future<?> transaction;

        Held(String sql, Object... arguments) {
            CountDownLatch locked = new CountDownLatch(1);
            transaction = POOL.submit(() -> new TransactionTemplate(transactions).executeWithoutResult(status -> {
                if (sql.startsWith("lock ")) {
                    jdbc.execute(sql);
                } else {
                    jdbc.queryForList(sql, arguments);
                }
                locked.countDown();
                try {
                    assertTrue(release.await(60, TimeUnit.SECONDS));
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                }
            }));
            try {
                assertTrue(locked.await(15, TimeUnit.SECONDS), "the lock was not taken");
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException(interrupted);
            }
        }

        @Override
        public void close() {
            release.countDown();
            try {
                transaction.get(15, TimeUnit.SECONDS);
            } catch (Exception failure) {
                throw new IllegalStateException(failure);
            }
        }
    }

    private static Held accountRow(IdentityBusyApiTest test, UUID account) {
        return test.new Held("select id from identity_account where id = ? for update", account);
    }

    private static void assertBusy(Response response, String what) {
        assertEquals(503, response.status(), what + ": " + response.body());
        assertEquals("auth.busy", response.code(), what);
        assertEquals("1", response.header("Retry-After"), what);
    }

    private int sessionsOf(UUID account) {
        return jdbc.queryForObject("select count(*) from identity_session where account_id = ?", Integer.class, account);
    }

    private int throttleRows() {
        return jdbc.queryForObject("select count(*) from identity_login_throttle", Integer.class);
    }

    // ------------------------------------------------------------------------------------------------ login

    @Test
    void aLoginThatWaitsLongerThanTheLockTimeoutForTheAccountRowIsBusyAndLeavesNothing() {
        Person target = person();
        int sessions = sessionsOf(target.id());
        int throttles = throttleRows();
        try (Held row = accountRow(this, target.id())) {
            Response busy = visitor().post("/api/v1/session", Map.of("username", target.username(), "password", STRONG));
            assertBusy(busy, "login");
            assertEquals(sessions, sessionsOf(target.id()), "no session was started");
            assertEquals(throttles, throttleRows(), "a refused wait is no failed attempt");
        }
        ApiClient again = visitor();
        assertEquals(200, again.post("/api/v1/session", Map.of("username", target.username(), "password", STRONG)).status());
        assertEquals(sessions + 1, sessionsOf(target.id()));
    }

    @Test
    void aLoginWaitingForTheSettingRowOfTheSessionDurationIsBusy() {
        Person target = person();
        try (Held setting = new Held("select value from identity_setting where name = 'session_duration_hours' for update")) {
            assertBusy(visitor().post("/api/v1/session", Map.of("username", target.username(), "password", STRONG)), "login");
        }
        assertEquals(200, visitor().post("/api/v1/session", Map.of("username", target.username(), "password", STRONG)).status());
    }

    @Test
    void aBusyLoginWithTheOneTimePasswordDoesNotConsumeIt() {
        Issued created = create();
        UUID id = created.account().id();
        try (Held row = accountRow(this, id)) {
            Response busy = visitor().post("/api/v1/session", Map.of("username", created.account().username(), "password", created.oneTimePassword()));
            assertBusy(busy, "login with the one time password");
            assertNull(jdbc.queryForObject("select one_time_used_at from identity_account where id = ?", java.sql.Timestamp.class, id),
                "the one time password is unused");
            assertEquals(0, sessionsOf(id));
        }
        ApiClient again = visitor();
        assertEquals(200, again.post("/api/v1/session",
            Map.of("username", created.account().username(), "password", created.oneTimePassword())).status());
        assertNotNull(jdbc.queryForObject("select one_time_used_at from identity_account where id = ?", java.sql.Timestamp.class, id));
    }

    @Test
    void aWrongPasswordThatCannotBeCountedInTimeIsBusyNotAnInternalError() {
        Person target = person();
        String subject = LoginThrottle.userSubject(target.username());
        // An uncommitted counter row of the same login name: the count of the failed attempt waits for it.
        try (Held counter = new Held("insert into identity_login_throttle (subject, failures, last_failure_at) values (?, 1, now()) returning subject", subject)) {
            assertBusy(visitor().post("/api/v1/session", Map.of("username", target.username(), "password", "wrong-password-1")), "wrong password");
        }
        Response refused = visitor().post("/api/v1/session", Map.of("username", target.username(), "password", "wrong-password-2"));
        assertEquals(401, refused.status());
        assertEquals("auth.invalid_credentials", refused.code());
    }

    @Test
    void aSuccessfulLoginIsNotLostWhenItsCounterCannotBeClearedInTime() {
        Person target = person();
        String subject = LoginThrottle.userSubject(target.username());
        jdbc.update("insert into identity_login_throttle (subject, failures, last_failure_at) values (?, 1, now())", subject);
        try (Held counter = new Held("select subject from identity_login_throttle where subject = ? for update", subject)) {
            ApiClient browser = visitor();
            Response login = browser.post("/api/v1/session", Map.of("username", target.username(), "password", STRONG));
            assertEquals(200, login.status(), "the session is committed, so the answer reports it: " + login.body());
            assertEquals(200, browser.get("/api/v1/session").status());
            assertEquals(true, browser.get("/api/v1/session").json().get("authenticated").asBoolean());
        }
    }

    /**
     * TASK-172, review F1: the login never waits for the row of the session it replaces, because a request of that session
     * holds the row (share) while it takes other account rows, and waiting here with the account held would be a lock cycle.
     * A held row is skipped; the login succeeds and ends the old session after its commit, if it can.
     */
    @Test
    void aLoginOverASessionWhoseRowIsHeldDoesNotWaitForItAndSucceeds() {
        Person target = person();
        UUID previous = latestSession(target.id());
        int sessions = sessionsOf(target.id());
        try (Held old = new Held("select id from identity_session where id = ? for update", previous)) {
            long started = System.nanoTime();
            Response response = target.browser().post("/api/v1/session", Map.of("username", target.username(), "password", STRONG));
            assertEquals(200, response.status(), response.body());
            assertTrue(response.setCookies().size() >= 2, "the cookies of the new session are handed out");
            assertEquals(sessions + 1, sessionsOf(target.id()), "the new session exists and was delivered");
            assertNull(jdbc.queryForObject("select revoked_at from identity_session where id = ?", java.sql.Timestamp.class, previous),
                "the held old session stays open until it expires, a named limit");
            assertTrue(System.nanoTime() - started < TimeUnit.SECONDS.toNanos(5));
        }
        // The request after the release is a login like any other and ends the session it comes with.
        assertEquals(200, target.browser().post("/api/v1/session", Map.of("username", target.username(), "password", STRONG)).status());
    }

    /**
     * The old session is ended after the commit when its row is held only for a short time: the login commits first (its new session
     * is visible), the end of the old one then waits for the row, and nobody waits for the login. The row is released only when that
     * concrete wait of the end statement is seen, not when any request waits for any lock.
     */
    @Test
    void aSkippedOldSessionIsEndedAfterTheCommitWhenItsRowIsFreedInTime() throws Exception {
        Person target = person();
        UUID previous = latestSession(target.id());
        int sessions = sessionsOf(target.id());
        Held old = new Held("select id from identity_session where id = ? for update", previous);
        Future<Response> login = POOL.submit(() -> target.browser().post("/api/v1/session", Map.of("username", target.username(), "password", STRONG)));
        try {
            waitForWaiters("update identity_session set revoked_at = $1, revoke_reason = 'logout' where id = $2", 1);
            assertEquals(sessions + 1, sessionsOf(target.id()), "the new session was committed before the old one is ended");
            assertNull(jdbc.queryForObject("select revoked_at from identity_session where id = ?", java.sql.Timestamp.class, previous),
                "the old session is still open while its row is held");
        } finally {
            old.close();
        }
        Response response = login.get(30, TimeUnit.SECONDS);
        assertEquals(200, response.status(), response.body());
        assertNotNull(jdbc.queryForObject("select revoked_at from identity_session where id = ?", java.sql.Timestamp.class, previous),
            "the session the login came with ended after the commit");
    }

    /** TASK-172, review F1 (Claude): the old session never closes a cycle with an action of that session that locks the account logged in to. */
    @Test
    void aLoginIntoAnAccountThatAnActionOfTheOldSessionAlsoWantsNeitherDeadlocksNorFails() throws Exception {
        Person admin = person(AdministrationRight.ACCOUNTS_MANAGE);
        Person target = person();
        // Two tabs of the same session, each with a client of its own: the cookie jars of one client are not made for two requests at once.
        ApiClient loginTab = admin.browser().sameSession();
        ApiClient actionTab = admin.browser().sameSession();
        long before = deadlocks();
        Future<Response> login;
        Future<Response> action;
        try (Held row = accountRow(this, target.id())) {
            login = POOL.submit(() -> loginTab.post("/api/v1/session", Map.of("username", target.username(), "password", STRONG)));
            waitForWaiters(ACCOUNT_LOCK, 1);
            action = POOL.submit(() -> actionTab.post("/api/v1/accounts/" + target.id() + "/clear-login-delay", Map.of()));
            waitForWaiters(ACCOUNT_LOCK, 2);
        }
        // Both requests were queued behind the held account row; whichever is first, none may wait for the other.
        Response l = login.get(30, TimeUnit.SECONDS);
        Response a = action.get(30, TimeUnit.SECONDS);
        assertEquals(200, l.status(), l.body());
        assertTrue(a.status() < 300, a.body());
        assertEquals(before, deadlocksAfterTheStatisticsCaughtUp(), "PostgreSQL detected no deadlock");
    }

    /** An open session row of an account that expired long ago, the kind the clean up of a login deletes. */
    private UUID expiredOpenSession(UUID account) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
            insert into identity_session (id, account_id, token_hash, csrf_hash, started_at, expires_at, restricted, created_at)
            values (?, ?, decode(md5(random()::text) || md5(random()::text), 'hex'), decode(md5(random()::text) || md5(random()::text), 'hex'),
                    now() - interval '20 days', now() - interval '10 days', false, now() - interval '20 days')
            """, id, account);
        return id;
    }

    private int rows(UUID session) {
        return jdbc.queryForObject("select count(*) from identity_session where id = ?", Integer.class, session);
    }

    /** A trigger that fails every insert of a session with a lock timeout, after everything a login wrote before it (TASK-173, review F3). */
    private final class FailingSessionInsert implements AutoCloseable {
        FailingSessionInsert() {
            jdbc.execute("create or replace function t173_fail_session_insert() returns trigger language plpgsql as $$ "
                + "begin raise exception 'lock not available' using errcode = '55P03'; end $$");
            jdbc.execute("create trigger t173_fail_session_insert before insert on identity_session for each row execute function t173_fail_session_insert()");
        }

        @Override
        public void close() {
            jdbc.execute("drop trigger if exists t173_fail_session_insert on identity_session");
            jdbc.execute("drop function if exists t173_fail_session_insert()");
        }
    }

    /**
     * TASK-173, review F1: once the old session row is locked a login waits for no row any more, so the clean up of expired sessions
     * skips a row that another transaction holds. A held expired row is no reason to wait or to fail: the login succeeds, ends the
     * session it came with, and the skipped row is removed by the next login.
     */
    @Test
    void aLoginNeverWaitsForAnExpiredSessionRowThatAnotherTransactionHolds() {
        Person target = person();
        Person other = person();
        UUID expired = expiredOpenSession(other.id());
        UUID previous = latestSession(target.id());
        try (Held row = new Held("select id from identity_session where id = ? for update", expired)) {
            long started = System.nanoTime();
            Response response = target.browser().post("/api/v1/session", Map.of("username", target.username(), "password", STRONG));
            assertEquals(200, response.status(), "an expired row held by someone else is skipped: " + response.body());
            assertTrue(System.nanoTime() - started < TimeUnit.SECONDS.toNanos(3), "the login did not wait");
            assertNotNull(jdbc.queryForObject("select revoked_at from identity_session where id = ?", java.sql.Timestamp.class, previous),
                "the old session ended with the login");
            assertEquals(1, rows(expired), "the held row stays");
        }
        assertEquals(200, visitor().post("/api/v1/session", Map.of("username", target.username(), "password", STRONG)).status());
        assertEquals(0, rows(expired), "the next login removes it");
    }

    /**
     * TASK-173, review F3: an error after the first successful writes of a login with a one time password. The consumption of the
     * password, the end of the session the request came with and every other write are rolled back together; the person gets 503
     * and can repeat the login with the same password.
     */
    @Test
    void aFailureAfterTheFirstWritesOfALoginWithTheOneTimePasswordRollsBackEverything() {
        Person old = person();
        UUID previous = latestSession(old.id());
        Issued created = create();
        UUID id = created.account().id();
        try (FailingSessionInsert failing = new FailingSessionInsert()) {
            Response busy = old.browser().post("/api/v1/session",
                Map.of("username", created.account().username(), "password", created.oneTimePassword()));
            assertBusy(busy, "insert of the session fails");
        }
        assertNull(jdbc.queryForObject("select one_time_used_at from identity_account where id = ?", java.sql.Timestamp.class, id),
            "the one time password is not consumed");
        assertEquals(0, sessionsOf(id));
        assertNull(jdbc.queryForObject("select revoked_at from identity_session where id = ?", java.sql.Timestamp.class, previous),
            "the session the request came with stays open");
        assertEquals(0, jdbc.queryForObject("select count(*) from identity_login_throttle where subject = ?", Integer.class,
            LoginThrottle.userSubject(created.account().username())), "no failed attempt was counted");
        ApiClient again = visitor();
        assertEquals(200, again.post("/api/v1/session",
            Map.of("username", created.account().username(), "password", created.oneTimePassword())).status());
        assertNotNull(jdbc.queryForObject("select one_time_used_at from identity_account where id = ?", java.sql.Timestamp.class, id));
    }

    /** The same failure at a login with the ordinary password: nothing of it is committed and the old session stays open. */
    @Test
    void aFailureAfterTheFirstWritesOfALoginWithThePasswordLeavesTheOldSessionOpen() {
        Person target = person();
        UUID previous = latestSession(target.id());
        int sessions = sessionsOf(target.id());
        try (FailingSessionInsert failing = new FailingSessionInsert()) {
            assertBusy(target.browser().post("/api/v1/session", Map.of("username", target.username(), "password", STRONG)), "insert fails");
        }
        assertEquals(sessions, sessionsOf(target.id()));
        assertNull(jdbc.queryForObject("select revoked_at from identity_session where id = ?", java.sql.Timestamp.class, previous));
        assertEquals(200, target.browser().post("/api/v1/session", Map.of("username", target.username(), "password", STRONG)).status());
    }

    /**
     * TASK-173 (Claude review F1): the end of a skipped old session after the commit fails for a reason that is no held row. The login
     * is committed, so the answer stays 200 with the cookies of the new session; the old session stays open and the log names the
     * class of the error. {@code trigger} makes the update of the old session fail, once it gets the row after the hold ended.
     */
    private void aFailingEndOfTheOldSessionAfterTheCommitDoesNotTurnTheLoginIntoAnError(String trigger, CapturedOutput output) throws Exception {
        Person target = person();
        UUID previous = latestSession(target.id());
        int sessions = sessionsOf(target.id());
        jdbc.execute("create or replace function t173_fail_session_update() returns trigger language plpgsql as $$ "
            + "begin raise exception 'internal failure' using errcode = 'XX000'; end $$");
        jdbc.execute(trigger);
        Response response;
        try {
            Held old = new Held("select id from identity_session where id = ? for update", previous);
            Future<Response> login = POOL.submit(() -> target.browser().post("/api/v1/session", Map.of("username", target.username(), "password", STRONG)));
            try {
                waitForWaiters("update identity_session set revoked_at = $1, revoke_reason = 'logout' where id = $2", 1);
            } finally {
                old.close();
            }
            response = login.get(30, TimeUnit.SECONDS);
        } finally {
            jdbc.execute("drop trigger if exists t173_fail_session_update on identity_session");
            jdbc.execute("drop function if exists t173_fail_session_update()");
        }
        assertEquals(200, response.status(), "the login is committed, so it is answered: " + response.body());
        assertTrue(response.setCookies().size() >= 2, "the cookies of the new session are handed out");
        assertEquals(sessions + 1, sessionsOf(target.id()));
        assertNull(jdbc.queryForObject("select revoked_at from identity_session where id = ?", java.sql.Timestamp.class, previous),
            "the old session stays open until it expires, a named limit");
        assertTrue(output.getAll().contains("The session a login replaced stays open until it expires"), "the log names the failure");
    }

    /** An error of the database that is no lock failure: the update of the old session fails inside its own transaction. */
    @Test
    void anErrorThatIsNoLockFailureWhenTheOldSessionIsEndedAfterTheCommitKeepsTheLogin(CapturedOutput output) throws Exception {
        aFailingEndOfTheOldSessionAfterTheCommitDoesNotTurnTheLoginIntoAnError(
            "create trigger t173_fail_session_update before update on identity_session for each row execute function t173_fail_session_update()", output);
    }

    /** The transaction of the end fails when it is committed; Spring translates that into a {@code DataAccessException}. */
    @Test
    void aFailureAtTheCommitWhenTheOldSessionIsEndedAfterTheCommitKeepsTheLogin(CapturedOutput output) throws Exception {
        aFailingEndOfTheOldSessionAfterTheCommitDoesNotTurnTheLoginIntoAnError(
            "create constraint trigger t173_fail_session_update after update on identity_session deferrable initially deferred "
                + "for each row execute function t173_fail_session_update()", output);
    }

    private long deadlocks() {
        return jdbc.queryForObject("select deadlocks from pg_stat_database where datname = current_database()", Long.class);
    }

    /**
     * The deadlock counter after the statistics of the database caught up. A deadlock ends one of its requests with 503, which the
     * status checks of the tests catch first; the counter is the second line and needs the pause because the backend that detects a
     * deadlock reports it to the statistics up to a second later.
     */
    private long deadlocksAfterTheStatisticsCaughtUp() throws InterruptedException {
        Thread.sleep(2500);
        return deadlocks();
    }

    /** Waits until {@code count} requests wait for a lock in a statement that contains {@code statement}; other waiters do not count. */
    private void waitForWaiters(String statement, int count) throws InterruptedException {
        long end = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
        int waiting = 0;
        while (System.nanoTime() < end) {
            waiting = jdbc.queryForObject("select count(*) from pg_stat_activity where datname = current_database() "
                + "and wait_event_type = 'Lock' and strpos(query, ?) > 0", Integer.class, statement);
            if (waiting >= count) {
                return;
            }
            Thread.sleep(10);
        }
        throw new AssertionError(count + " requests were to wait in '" + statement + "', saw " + waiting);
    }

    private static final String ACCOUNT_LOCK = "from identity_account where id = $1 for update";

    @Test
    void severalLoginsOfOneAccountAtOnceNeverEndInAnInternalError() throws Exception {
        Person target = person();
        int threads = 8;
        // The clients are ready before anything starts, and all requests are released together.
        List<ApiClient> clients = new ArrayList<>();
        for (int i = 0; i < threads; i++) {
            clients.add(visitor());
        }
        List<Future<Integer>> results = new ArrayList<>();
        CountDownLatch start = new CountDownLatch(1);
        try (Held row = accountRow(this, target.id())) {
            for (ApiClient client : clients) {
                results.add(POOL.submit(() -> {
                    start.await();
                    return client.post("/api/v1/session", Map.of("username", target.username(), "password", STRONG)).status();
                }));
            }
            start.countDown();
            for (Future<Integer> result : results) {
                assertEquals(503, result.get(30, TimeUnit.SECONDS));
            }
        }
        List<ApiClient> again = new ArrayList<>();
        for (int i = 0; i < threads; i++) {
            again.add(visitor());
        }
        CountDownLatch second = new CountDownLatch(1);
        List<Future<Integer>> repeated = new ArrayList<>();
        for (ApiClient client : again) {
            repeated.add(POOL.submit(() -> {
                second.await();
                return client.post("/api/v1/session", Map.of("username", target.username(), "password", STRONG)).status();
            }));
        }
        second.countDown();
        for (Future<Integer> result : repeated) {
            int status = result.get(30, TimeUnit.SECONDS);
            assertTrue(status == 200 || status == 503, "status " + status);
        }
    }

    // ------------------------------------------------------------------------------------------------ password change

    @Test
    void aPasswordChangeWaitingForTheAccountRowIsBusyAndChangesNothing() {
        Person person = person();
        String before = jdbc.queryForObject("select password_hash from identity_account where id = ?", String.class, person.id());
        try (Held row = accountRow(this, person.id())) {
            assertBusy(person.browser().post("/api/v1/session/password", Map.of("currentPassword", STRONG, "newPassword", OTHER)), "password change");
            assertEquals(before, jdbc.queryForObject("select password_hash from identity_account where id = ?", String.class, person.id()));
        }
        assertEquals(200, person.browser().post("/api/v1/session/password", Map.of("currentPassword", STRONG, "newPassword", OTHER)).status());
    }

    // ------------------------------------------------------------------------------------------------ accounts

    private record Call(String name, Supplier<Response> run) {
    }

    @Test
    void everyAdministrationCallOnAHeldAccountIsBusyAndKeepsTheAccount() {
        Person admin = person(AdministrationRight.ACCOUNTS_MANAGE);
        UUID target = create().account().id();
        String audit = "select count(*) from identity_audit_event";
        List<Call> calls = List.of(
            new Call("rename", () -> admin.browser().put("/api/v1/accounts/" + target, Map.of("displayName", "Neuer Name"))),
            new Call("change the mail address", () -> admin.browser().put("/api/v1/accounts/" + target + "/email", Map.of("email", "busy@firma.example"))),
            new Call("clear login delay", () -> admin.browser().post("/api/v1/accounts/" + target + "/clear-login-delay", Map.of())),
            new Call("deactivate", () -> admin.browser().post("/api/v1/accounts/" + target + "/deactivate", Map.of())),
            new Call("reactivate", () -> admin.browser().post("/api/v1/accounts/" + target + "/reactivate", Map.of())),
            new Call("convert to local", () -> admin.browser().post("/api/v1/accounts/" + target + "/convert-to-local", Map.of())),
            new Call("reset password", () -> admin.browser().post("/api/v1/accounts/" + target + "/password-reset", Map.of())));
        int events = jdbc.queryForObject(audit, Integer.class);
        String hash = jdbc.queryForObject("select password_hash from identity_account where id = ?", String.class, target);
        try (Held row = accountRow(this, target)) {
            for (Call call : calls) {
                assertBusy(call.run().get(), call.name());
            }
        }
        assertEquals(events, jdbc.queryForObject(audit, Integer.class), "no refused call wrote an entry of the audit trail");
        assertEquals(hash, jdbc.queryForObject("select password_hash from identity_account where id = ?", String.class, target));
        assertNull(jdbc.queryForObject("select email from identity_account where id = ?", String.class, target), "the refused change stored no address");
        assertEquals(200, admin.browser().post("/api/v1/accounts/" + target + "/password-reset", Map.of()).status());
    }

    @Test
    void creatingAnAccountWhoseNameIsBeingTakenByASlowRequestIsBusy() {
        Person admin = person(AdministrationRight.ACCOUNTS_MANAGE);
        String name = "busy-new-" + COUNTER.incrementAndGet();
        // An uncommitted account of the same name: the unique index makes the second insert wait for it.
        try (Held slow = new Held("""
                insert into identity_account (id, username, password_hash, password_change_required, active, created_at, updated_at, auth_kind, kind)
                values (gen_random_uuid(), ?, 'not-a-hash', false, true, now(), now(), 'local', 'internal') returning id
                """, name)) {
            assertBusy(admin.browser().post("/api/v1/accounts", Map.of("username", name)), "create account");
        }
        jdbc.update("delete from identity_account where username = ?", name);
        assertEquals(201, admin.browser().post("/api/v1/accounts", Map.of("username", name)).status());
    }

    @Test
    void anAdministrationRequestWaitingForTheAdministrationLockIsBusy() {
        Person admin = person(AdministrationRight.ACCOUNTS_MANAGE);
        UUID target = create().account().id();
        try (Held lock = new Held("select pg_advisory_xact_lock(?)", ADMINISTRATION_LOCK)) {
            assertBusy(admin.browser().put("/api/v1/accounts/" + target, Map.of("displayName", "Wartet")), "rename");
            assertBusy(admin.browser().post("/api/v1/accounts/" + target + "/deactivate", Map.of()), "deactivate");
        }
        assertEquals(200, admin.browser().put("/api/v1/accounts/" + target, Map.of("displayName", "Wartet")).status());
    }

    @Test
    void anAdministrationRequestWhoseOwnAccountRowIsHeldIsBusy() {
        Person admin = person(AdministrationRight.ACCOUNTS_MANAGE);
        try (Held row = accountRow(this, admin.id())) {
            assertBusy(admin.browser().get("/api/v1/accounts"), "list accounts");
        }
        assertEquals(200, admin.browser().get("/api/v1/accounts").status());
    }

    @Test
    void changingTheSessionDurationWhileItsSettingRowIsHeldIsBusy() {
        Person admin = person(AdministrationRight.SESSION_DURATION_MANAGE);
        try (Held setting = new Held("select value from identity_setting where name = 'session_duration_hours' for update")) {
            assertBusy(admin.browser().put("/api/v1/settings/session-duration", Map.of("hours", 12)), "session duration");
        }
        assertEquals("24", jdbc.queryForObject("select value from identity_setting where name = 'session_duration_hours'", String.class));
        assertEquals(200, admin.browser().put("/api/v1/settings/session-duration", Map.of("hours", 12)).status());
        jdbc.update("update identity_setting set value = '24' where name = 'session_duration_hours'");
    }

    @Test
    void changingTheLdapSettingsWhileTheirRowIsHeldIsBusy() {
        Person admin = person(AdministrationRight.ACCOUNTS_MANAGE);
        jdbc.update("""
            insert into identity_ldap_setting (id, enabled, url, security, bind_dn, search_base, user_filter, id_attribute, name_attribute, updated_at)
            values (1, false, 'ldap://127.0.0.1:1', 'none', null, 'ou=people,dc=example,dc=test', '(uid={0})', 'entryUUID', null, now())
            on conflict (id) do nothing
            """);
        Map<String, Object> input = Map.of("enabled", false, "url", "ldap://127.0.0.1:1", "security", "none", "bindDn", "cn=search,dc=example,dc=test",
            "searchBase", "ou=people,dc=example,dc=test", "userFilter", "(uid={0})", "idAttribute", "entryUUID", "nameAttribute", "cn");
        try (Held row = new Held("select id from identity_ldap_setting where id = 1 for update")) {
            Response busy = admin.browser().put("/api/v1/settings/ldap", input);
            assertBusy(busy, "ldap settings");
        }
        assertNotEquals(500, admin.browser().put("/api/v1/settings/ldap", input).status());
    }

    // ------------------------------------------------------------------------------------------------ TASK-172

    private UUID latestSession(UUID account) {
        return jdbc.queryForObject("select id from identity_session where account_id = ? and revoked_at is null order by created_at desc limit 1",
            UUID.class, account);
    }

    /**
     * F1 of both reviews of TASK-170: a login with a one time password over another session never ends in a 503 that has
     * used the password up. The session row is not waited for any more (TASK-172, review F1), so the login succeeds; the
     * one time password is consumed together with a session the person really receives.
     */
    @Test
    void aReplacementOverAHeldSessionDeliversTheSessionOfTheNewAccountAndConsumesItsOneTimePasswordWithIt() {
        Person current = person();
        Issued other = create();
        UUID previous = latestSession(current.id());
        try (Held old = new Held("select id from identity_session where id = ? for update", previous)) {
            Response response = current.browser().post("/api/v1/session",
                Map.of("username", other.account().username(), "password", other.oneTimePassword()));
            assertEquals(200, response.status(), response.body());
            assertTrue(response.setCookies().size() >= 2, "the cookies are handed out");
            assertNotNull(jdbc.queryForObject("select one_time_used_at from identity_account where id = ?", java.sql.Timestamp.class, other.account().id()));
            assertEquals(1, sessionsOf(other.account().id()), "the session that was delivered");
        }
    }

    /** A password change takes the session rows of the account; one held by another browser makes it busy and changes nothing. */
    @Test
    void aPasswordChangeWaitingForAnotherSessionRowOfTheSameAccountIsBusyAndChangesNothing() {
        Person first = person();
        ApiClient second = visitor();
        assertEquals(200, second.post("/api/v1/session", Map.of("username", first.username(), "password", STRONG)).status());
        UUID other = latestSession(first.id());
        String hash = jdbc.queryForObject("select password_hash from identity_account where id = ?", String.class, first.id());
        try (Held row = new Held("select id from identity_session where id = ? for update", other)) {
            Response busy = first.browser().post("/api/v1/session/password", Map.of("currentPassword", STRONG, "newPassword", OTHER));
            assertBusy(busy, "password change");
            assertEquals(hash, jdbc.queryForObject("select password_hash from identity_account where id = ?", String.class, first.id()));
        }
        Response again = first.browser().post("/api/v1/session/password", Map.of("currentPassword", STRONG, "newPassword", OTHER));
        assertEquals(200, again.status(), again.body());
    }

    /** The session a login replaces ends in the same transaction: it is gone exactly when the new one exists. */
    @Test
    void theReplacedSessionEndsWithTheNewOneAndNotBefore() {
        Person current = person();
        UUID previous = latestSession(current.id());
        assertEquals(200, current.browser().post("/api/v1/session", Map.of("username", current.username(), "password", STRONG)).status());
        assertNotNull(jdbc.queryForObject("select revoked_at from identity_session where id = ?", java.sql.Timestamp.class, previous));
        assertEquals("logout", jdbc.queryForObject("select revoke_reason from identity_session where id = ?", String.class, previous));
        // A wrong password does not end the session the visitor has.
        UUID second = latestSession(current.id());
        assertEquals(401, current.browser().post("/api/v1/session", Map.of("username", current.username(), "password", "wrong-password-3")).status());
        assertNull(jdbc.queryForObject("select revoked_at from identity_session where id = ?", java.sql.Timestamp.class, second));
    }

    /** F3 of the Codex review: the clean up of the counter after the commit fails in the transaction itself, not in a statement. */
    @Test
    void aCommittedLoginAndPasswordChangeStayCommittedWhenTheCounterTransactionFails() {
        List<RuntimeException> failures = List.of(new CannotCreateTransactionException("no connection for the transaction of the counter"),
            new TransactionSystemException("commit of the counter failed", new SQLException("could not obtain lock", "55P03")),
            new TransactionSystemException("commit of the counter failed", new SQLException("something else", "08006")));
        for (RuntimeException failure : failures) {
            Person target = person();
            try {
                doThrow(failure).when(throttle).recordSuccess(anyString());
                ApiClient browser = visitor();
                Response login = browser.post("/api/v1/session", Map.of("username", target.username(), "password", STRONG));
                assertEquals(200, login.status(), failure + ": " + login.body());
                assertTrue(browser.get("/api/v1/session").json().get("authenticated").asBoolean(), "the session was handed out");
                Response changed = browser.post("/api/v1/session/password", Map.of("currentPassword", STRONG, "newPassword", OTHER));
                assertEquals(200, changed.status(), failure + ": " + changed.body());
                assertTrue(browser.get("/api/v1/session").json().get("authenticated").asBoolean());
            } finally {
                reset(throttle);
            }
        }
    }

    /** H2 of the Codex review: the two counters of a failed attempt are written in one transaction, so a refusal at the second leaves none. */
    @Test
    void aFailedAttemptThatCannotBeCountedAtTheSourceLeavesNoCounterOfTheNameEither() {
        Person target = person();
        String name = LoginThrottle.userSubject(target.username());
        String source = LoginThrottle.sourceSubject("127.0.0.1");
        jdbc.update("delete from identity_login_throttle where subject in (?, ?)", name, source);
        try (Held counter = new Held("insert into identity_login_throttle (subject, failures, last_failure_at) values (?, 1, now()) returning subject", source)) {
            assertBusy(visitor().post("/api/v1/session", Map.of("username", target.username(), "password", "wrong-password-1")), "wrong password");
        }
        jdbc.update("delete from identity_login_throttle where subject = ?", source);
        assertEquals(0, jdbc.queryForObject("select count(*) from identity_login_throttle where subject = ?", Integer.class, name),
            "the count of the name was rolled back with the refused count of the source");
    }

    /** H1 of the Codex review: the filter resolves the session before any controller; a lock that cannot be had there is 503 as well. */
    @Test
    void aSessionLookupThatWaitsForATableLockIsBusyBeforeAnyRouteRuns() {
        Person person = person();
        try (Held table = new Held("lock table identity_session in access exclusive mode")) {
            assertBusy(person.browser().get("/api/v1/directory/accounts"), "directory list");
            assertBusy(person.browser().get("/api/v1/session"), "session state");
            assertBusy(person.browser().get("/api/v1/does-not-exist"), "unknown path");
        }
        assertEquals(200, person.browser().get("/api/v1/directory/accounts").status());
    }

    /** F2 of the Codex review: the rights check behind these routes locks the account of the requester; each one is 503 then. */
    @Test
    void everyRouteThatChecksARightIsBusyWhileTheAccountRowOfTheRequesterIsHeld() throws Exception {
        Person admin = person(AdministrationRight.ACCOUNTS_MANAGE, AdministrationRight.SESSION_DURATION_MANAGE);
        Person plain = person();
        Map<String, Object> ldap = Map.of("enabled", false, "url", "ldap://127.0.0.1:1", "security", "none", "bindDn", "cn=search,dc=example,dc=test",
            "searchBase", "ou=people,dc=example,dc=test", "userFilter", "(uid={0})", "idAttribute", "entryUUID", "nameAttribute", "cn");
        List<Call> calls = List.of(
            new Call("GET /session of an administrator", () -> admin.browser().get("/api/v1/session")),
            new Call("GET /session of a person without rights", () -> plain.browser().get("/api/v1/session")),
            new Call("GET /accounts/audit", () -> admin.browser().get("/api/v1/accounts/audit")),
            new Call("GET /settings/session-duration", () -> admin.browser().get("/api/v1/settings/session-duration")),
            new Call("PUT /settings/session-duration", () -> admin.browser().put("/api/v1/settings/session-duration", Map.of("hours", 12))),
            new Call("GET /settings/ldap", () -> admin.browser().get("/api/v1/settings/ldap")),
            new Call("PUT /settings/ldap", () -> admin.browser().put("/api/v1/settings/ldap", ldap)),
            new Call("POST /settings/ldap/test", () -> admin.browser().post("/api/v1/settings/ldap/test", Map.of())));
        List<Future<Response>> answers = new ArrayList<>();
        try (Held first = accountRow(this, admin.id()); Held second = accountRow(this, plain.id())) {
            for (Call call : calls) {
                answers.add(POOL.submit(() -> call.run().get()));
            }
            for (int i = 0; i < calls.size(); i++) {
                assertBusy(answers.get(i).get(60, TimeUnit.SECONDS), calls.get(i).name());
            }
            // No lock is taken for the directory list: it is answered while both rows are held.
            assertEquals(200, admin.browser().get("/api/v1/directory/accounts").status());
        }
        for (Call call : calls) {
            Response again = call.run().get();
            assertTrue(again.status() == 200, call.name() + " again: " + again.status() + " " + again.body());
        }
        jdbc.update("update identity_setting set value = '24' where name = 'session_duration_hours'");
    }

    /** H1 of the Claude review: logout writes the session row; a lock on it is 503 and keeps the cookies. */
    @Test
    void aLogoutWaitingForTheSessionRowIsBusyAndKeepsTheCookies() {
        Person person = person();
        UUID session = latestSession(person.id());
        try (Held row = new Held("select id from identity_session where id = ? for update", session)) {
            Response busy = person.browser().delete("/api/v1/session");
            assertBusy(busy, "logout");
            assertEquals(List.of(), busy.setCookies(), "the cookies stay: the session is not ended yet");
            assertNull(jdbc.queryForObject("select revoked_at from identity_session where id = ?", java.sql.Timestamp.class, session));
        }
        assertEquals(204, person.browser().delete("/api/v1/session").status());
        assertNotNull(jdbc.queryForObject("select revoked_at from identity_session where id = ?", java.sql.Timestamp.class, session));
    }
}
