package taskmanager.identity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.reset;

import com.unboundid.ldap.listener.InMemoryDirectoryServer;
import com.unboundid.ldap.listener.InMemoryDirectoryServerConfig;
import com.unboundid.ldap.listener.InMemoryListenerConfig;
import com.unboundid.ldap.sdk.LDAPException;
import java.net.ServerSocket;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.CannotCreateTransactionException;
import org.springframework.transaction.TransactionSystemException;
import org.springframework.transaction.PlatformTransactionManager;
import taskmanager.AdministrationFixture;
import taskmanager.TestDatabase;
import taskmanager.identity.ApiClient.Response;
import taskmanager.identity.account.AccountService;
import taskmanager.identity.account.AccountService.Issued;
import taskmanager.identity.account.PausableAccountRepository;
import taskmanager.identity.directory.DirectoryClient;
import taskmanager.identity.directory.LdapSettings;
import taskmanager.identity.session.LoginThrottle;
import taskmanager.platform.AdministrationRight;
import taskmanager.platform.CompanyContext;

/**
 * Sign in with the LDAP directory (TASK-046, DEC-075) against a real PostgreSQL and a directory that runs inside the test.
 * The directory holds a few people and a search account; the application knows the search account's password only from its
 * environment property.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = { "taskmanager.identity.source-failure-threshold=100000", "taskmanager.identity.ldap.bind-password=" + LdapLoginTest.SEARCH_SECRET,
        "taskmanager.identity.ldap.timeout=2s" })
@ExtendWith(OutputCaptureExtension.class)
@org.springframework.context.annotation.Import(LdapLoginTest.Pausable.class)
class LdapLoginTest {
    @org.springframework.boot.test.context.TestConfiguration(proxyBeanMethods = false)
    static class Pausable {
        @org.springframework.context.annotation.Bean
        @org.springframework.context.annotation.Primary
        taskmanager.identity.account.PausableAccountRepository pausableAccountRepository(org.springframework.jdbc.core.simple.JdbcClient jdbc) {
            return new taskmanager.identity.account.PausableAccountRepository(jdbc);
        }
    }

    static final String SEARCH_SECRET = "search-account-secret-7";
    private static final String BASE = "dc=example,dc=test";
    private static final String PEOPLE = "ou=people," + BASE;
    private static final String SEARCH_DN = "cn=search," + BASE;
    private static final String STRONG = "Correct-Horse-Battery-9";
    private static final String DATABASE = freshDatabase();
    private static final AtomicInteger COUNTER = new AtomicInteger();
    private static final InMemoryDirectoryServer DIRECTORY = directory();
    private static final ExecutorService HELD = Executors.newCachedThreadPool();

    private static String freshDatabase() {
        try {
            return TestDatabase.createEmptyDatabase();
        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }

    private static InMemoryDirectoryServer directory() {
        try {
            InMemoryDirectoryServerConfig config = new InMemoryDirectoryServerConfig(BASE);
            config.addAdditionalBindCredentials(SEARCH_DN, SEARCH_SECRET);
            config.setSchema(null);
            config.setGenerateOperationalAttributes(true);
            config.setListenerConfigs(InMemoryListenerConfig.createLDAPConfig("plain", 0));
            InMemoryDirectoryServer server = new InMemoryDirectoryServer(config);
            server.add("dn: " + BASE, "objectClass: top", "objectClass: domain", "dc: example");
            server.add("dn: " + PEOPLE, "objectClass: top", "objectClass: organizationalUnit", "ou: people");
            server.startListening();
            return server;
        } catch (LDAPException | com.unboundid.ldif.LDIFException e) {
            throw new IllegalStateException(e);
        }
    }

    @AfterAll
    static void stopDirectory() {
        HELD.shutdownNow();
        DIRECTORY.shutDown(true);
    }

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> DATABASE);
        registry.add("spring.datasource.username", TestDatabase::username);
        registry.add("spring.datasource.password", TestDatabase::password);
    }

    @Value("${local.server.port}") int port;
    @Autowired AccountService accounts;
    @Autowired JdbcTemplate jdbc;
    @Autowired CompanyContext companies;
    @Autowired PlatformTransactionManager transactions;
    @Autowired DirectoryClient client;

    private ApiClient admin;
    private UUID adminId;

    // ---------------------------------------------------------------- helpers

    private static String name(String prefix) {
        return prefix + "-" + COUNTER.incrementAndGet();
    }

    private ApiClient browser() {
        ApiClient client = new ApiClient(port);
        assertEquals(200, client.get("/api/v1/session").status());
        return client;
    }

    private Response login(ApiClient browser, String username, String password) {
        return browser.post("/api/v1/session", Map.of("username", username, "password", password));
    }

    /** A logged in administrator of the company. */
    private ApiClient administrator() {
        Issued issued = accounts.create("test", name("admin"), null);
        adminId = issued.account().id();
        AdministrationFixture.grantAdministration(jdbc, companies, transactions, issued.account().id());
        ApiClient browser = browser();
        assertEquals(200, login(browser, issued.account().username(), issued.oneTimePassword()).status());
        assertEquals(200, browser.post("/api/v1/session/password", Map.of("currentPassword", issued.oneTimePassword(), "newPassword", STRONG)).status());
        return browser;
    }

    private static int freePort() {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        } catch (java.io.IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private static Map<String, Object> settings(String url, boolean enabled) {
        Map<String, Object> body = new HashMap<>();
        body.put("enabled", enabled);
        body.put("url", url);
        body.put("security", "none");
        body.put("bindDn", SEARCH_DN);
        body.put("searchBase", PEOPLE);
        body.put("userFilter", "(uid={0})");
        body.put("idAttribute", "entryUUID");
        body.put("nameAttribute", "cn");
        return body;
    }

    private static String directoryUrl() {
        return "ldap://localhost:" + DIRECTORY.getListenPort();
    }

    private void configure(boolean enabled) {
        Response saved = admin.put("/api/v1/settings/ldap", settings(directoryUrl(), enabled));
        assertEquals(200, saved.status(), saved.body());
    }

    /** Adds a person to the directory and returns the login name. */
    private String person(String prefix, String password, String displayName) throws Exception {
        String uid = name(prefix);
        DIRECTORY.add("dn: uid=" + uid + "," + PEOPLE, "objectClass: top", "objectClass: inetOrgPerson", "uid: " + uid, "cn: " + displayName,
            "sn: Test", "userPassword: " + password);
        return uid;
    }

    private JsonAccount accountOf(String username) {
        Response list = admin.get("/api/v1/accounts");
        assertEquals(200, list.status());
        for (var node : list.json()) {
            if (username.equals(node.get("username").asString())) {
                return new JsonAccount(node.get("id").asString(), node.get("authKind").asString(), node.get("active").asBoolean(),
                    node.get("displayName").isNull() ? null : node.get("displayName").asString());
            }
        }
        throw new AssertionError("no account " + username);
    }

    private record JsonAccount(String id, String authKind, boolean active, String displayName) {
    }

    @BeforeEach
    void setUp() {
        admin = administrator();
        configure(true);
    }

    // ---------------------------------------------------------------- the setting

    @Test
    void theSettingIsStoredWithoutTheSecretAndLogged() {
        Response read = admin.get("/api/v1/settings/ldap");
        assertEquals(200, read.status());
        assertTrue(read.json().get("configured").asBoolean());
        assertTrue(read.json().get("enabled").asBoolean());
        assertTrue(read.json().get("bindPasswordSet").asBoolean());
        assertEquals(SEARCH_DN, read.json().get("bindDn").asString());
        assertFalse(read.body().contains(SEARCH_SECRET));
        Response audit = admin.get("/api/v1/accounts/audit?limit=100");
        assertTrue(audit.body().contains("ldap.configured"), audit.body());
        assertFalse(audit.body().contains(SEARCH_SECRET));
    }

    @Test
    void theSettingNeedsTheRightToManageAccountsAndValidInput() {
        Issued plain = accounts.create("test", name("plain"), null);
        ApiClient nobody = browser();
        assertEquals(200, login(nobody, plain.account().username(), plain.oneTimePassword()).status());
        assertEquals(200, nobody.post("/api/v1/session/password", Map.of("currentPassword", plain.oneTimePassword(), "newPassword", STRONG)).status());
        assertEquals(403, nobody.get("/api/v1/settings/ldap").status());
        assertEquals(403, nobody.put("/api/v1/settings/ldap", settings(directoryUrl(), true)).status());
        assertEquals(403, nobody.post("/api/v1/settings/ldap/test", Map.of()).status());

        Map<String, Object> broken = settings("http://example.test", true);
        broken.put("security", "ldaps");
        broken.put("bindDn", "not a dn");
        broken.put("searchBase", "");
        broken.put("userFilter", "(uid=fixed)");
        broken.put("idAttribute", "bad attribute");
        Response refused = admin.put("/api/v1/settings/ldap", broken);
        assertEquals(400, refused.status());
        String body = refused.body();
        for (String violation : List.of("ldap.url.invalid", "ldap.bindDn.invalid", "ldap.searchBase.invalid", "ldap.userFilter.invalid", "ldap.idAttribute.invalid")) {
            assertTrue(body.contains(violation), violation + " in " + body);
        }
        Map<String, Object> mismatch = settings("ldap://localhost:389", true);
        mismatch.put("security", "ldaps");
        assertTrue(admin.put("/api/v1/settings/ldap", mismatch).body().contains("ldap.security.mismatch"));
        for (String filter : List.of("(uid={0})(cn=x)", "uid={0}", "(uid={1})", "(|(uid={0})", "(uid={0}){")) {
            Map<String, Object> wrongFilter = settings(directoryUrl(), true);
            wrongFilter.put("userFilter", filter);
            assertEquals(400, admin.put("/api/v1/settings/ldap", wrongFilter).status(), filter);
        }
        Map<String, Object> userInfo = settings("ldap://user:secret@localhost:389", true);
        assertEquals(400, admin.put("/api/v1/settings/ldap", userInfo).status());
        // Nothing of the refused requests was stored.
        assertEquals(directoryUrl(), admin.get("/api/v1/settings/ldap").json().get("url").asString());
    }

    @Test
    void theConnectionCheckNamesTheFailingStep() throws Exception {
        String known = person("check", "check-pass-1", "Check Person");
        assertEquals(Map.of("ok", true), Map.of("ok", admin.post("/api/v1/settings/ldap/test", Map.of()).json().get("ok").asBoolean()));
        Response withUser = admin.post("/api/v1/settings/ldap/test", Map.of("username", known));
        assertTrue(withUser.json().get("ok").asBoolean(), withUser.body());

        assertEquals("directory.user_not_found", reason(Map.of("username", "nobody-here")));
        DIRECTORY.add("dn: uid=twin-a," + PEOPLE, "objectClass: top", "objectClass: inetOrgPerson", "uid: twin-a", "mail: twin@example.test", "cn: A", "sn: A");
        DIRECTORY.add("dn: uid=twin-b," + PEOPLE, "objectClass: top", "objectClass: inetOrgPerson", "uid: twin-b", "mail: twin@example.test", "cn: B", "sn: B");
        Map<String, Object> byMail = settings(directoryUrl(), true);
        byMail.put("userFilter", "(mail={0})");
        assertEquals("directory.user_ambiguous", reason(Map.of("settings", byMail, "username", "twin@example.test")));

        Map<String, Object> closed = settings("ldap://localhost:" + freePort(), true);
        assertEquals("directory.unreachable", reason(Map.of("settings", closed)));
        Map<String, Object> wrongBase = settings(directoryUrl(), true);
        wrongBase.put("searchBase", "ou=missing," + BASE);
        assertEquals("directory.search_failed", reason(Map.of("settings", wrongBase)));
        Map<String, Object> wrongAccount = settings(directoryUrl(), true);
        wrongAccount.put("bindDn", "cn=other," + BASE);
        assertEquals("directory.bind_failed", reason(Map.of("settings", wrongAccount)));
        Map<String, Object> noId = settings(directoryUrl(), true);
        noId.put("idAttribute", "employeeNumber");
        assertEquals("directory.id_attribute_missing", reason(Map.of("settings", noId, "username", known)));
        // The failed checks stored nothing.
        assertEquals(directoryUrl(), admin.get("/api/v1/settings/ldap").json().get("url").asString());
    }

    private String reason(Map<String, Object> body) {
        Response response = admin.post("/api/v1/settings/ldap/test", body);
        assertEquals(200, response.status(), response.body());
        assertFalse(response.json().get("ok").asBoolean(), response.body());
        assertFalse(response.body().contains(SEARCH_SECRET));
        return response.json().get("reason").asString();
    }

    // ---------------------------------------------------------------- first login and assignment

    @Test
    void theAccountIsCreatedAtTheFirstLoginWithoutRightsAndFoundAgainByTheIdentifier() throws Exception {
        String uid = person("anna", "anna-pass-123", "Anna Beispiel");
        ApiClient anna = browser();
        Response first = login(anna, uid, "anna-pass-123");
        assertEquals(200, first.status(), first.body());
        assertEquals("full", first.json().get("level").asString());
        assertEquals("ldap", first.json().get("authKind").asString());
        assertEquals("Anna Beispiel", first.json().get("displayName").asString());
        Response state = anna.get("/api/v1/session");
        assertEquals(List.of(), toList(state.json().get("rights")));
        assertEquals(403, anna.get("/api/v1/accounts").status());

        JsonAccount account = accountOf(uid);
        assertEquals("ldap", account.authKind());
        assertTrue(account.active());
        assertEquals(1, jdbc.queryForObject("select count(*) from identity_account where external_id is not null and username = ?", Integer.class, uid));
        assertEquals(0, jdbc.queryForObject("select count(*) from permissions_membership where user_id = ?::uuid", Integer.class, account.id()));

        ApiClient again = browser();
        assertEquals(200, login(again, uid, "anna-pass-123").status());
        assertEquals(account.id(), accountOf(uid).id());
        assertEquals(1, jdbc.queryForObject("select count(*) from identity_account where username = ?", Integer.class, uid));
    }

    /**
     * TASK-170 (DEC-200): a directory login that waits longer than the lock timeout for a row is answered 503 {@code auth.busy},
     * not 500, and leaves nothing: no account for a person who never logged in, no session for one who did. The directory was
     * asked outside of every transaction, so repeating the request asks it again and then succeeds.
     */
    @Test
    void aDirectoryLoginWaitingForALockLongerThanTheTimeoutIsBusyAndLeavesNothing() throws Exception {
        String known = person("busy-known", "known-pass-123", "Bekannt");
        assertEquals(200, login(browser(), known, "known-pass-123").status());
        UUID knownId = UUID.fromString(accountOf(known).id());
        int sessions = jdbc.queryForObject("select count(*) from identity_session where account_id = ?", Integer.class, knownId);
        try (var row = holding("select id from identity_account where id = ? for update", knownId)) {
            Response busy = login(browser(), known, "known-pass-123");
            assertEquals(503, busy.status(), busy.body());
            assertEquals("auth.busy", busy.code());
            assertEquals("1", busy.header("Retry-After"));
        }
        assertEquals(sessions, jdbc.queryForObject("select count(*) from identity_session where account_id = ?", Integer.class, knownId));
        assertEquals(200, login(browser(), known, "known-pass-123").status());

        String fresh = person("busy-fresh", "fresh-pass-123", "Neu");
        try (var setting = holding("select value from identity_setting where name = 'session_duration_hours' for update")) {
            Response busy = login(browser(), fresh, "fresh-pass-123");
            assertEquals(503, busy.status(), busy.body());
            assertEquals("auth.busy", busy.code());
            assertEquals(0, jdbc.queryForObject("select count(*) from identity_account where username = ?", Integer.class, fresh),
                "no account was created for the person");
        }
        assertEquals(200, login(browser(), fresh, "fresh-pass-123").status());
        assertEquals(1, jdbc.queryForObject("select count(*) from identity_account where username = ?", Integer.class, fresh));
    }

    @MockitoSpyBean LoginThrottle throttle;

    /**
     * TASK-172, F1 of both reviews and the review F1 of the separate check: a directory login from a browser that already has a
     * session never waits for the row of that session. A held row is skipped, so the login succeeds, for a known person and for one
     * who logs in the first time, and the old session stays open until it expires (a named limit).
     */
    @Test
    void aDirectoryLoginOverASessionWhoseRowIsHeldDoesNotWaitForItAndSucceeds() throws Exception {
        String known = person("replace-known", "known-pass-123", "Bekannt");
        String fresh = person("replace-fresh", "fresh-pass-123", "Neu");
        ApiClient current = browser();
        assertEquals(200, login(current, known, "known-pass-123").status());
        UUID knownId = UUID.fromString(accountOf(known).id());
        UUID previous = jdbc.queryForObject("select id from identity_session where account_id = ? and revoked_at is null", UUID.class, knownId);
        try (var old = holding("select id from identity_session where id = ? for update", previous)) {
            Response response = login(current, fresh, "fresh-pass-123");
            assertEquals(200, response.status(), response.body());
            assertTrue(response.setCookies().size() >= 2, "the cookies of the new session are handed out");
            assertEquals(1, jdbc.queryForObject("select count(*) from identity_account where username = ?", Integer.class, fresh));
            assertNull(jdbc.queryForObject("select revoked_at from identity_session where id = ?", java.sql.Timestamp.class, previous));
        }
        // Without the hold the same login from a session ends that session.
        ApiClient second = browser();
        assertEquals(200, login(second, known, "known-pass-123").status());
        UUID secondSession = jdbc.queryForObject("select id from identity_session where account_id = ? and revoked_at is null order by created_at desc limit 1",
            UUID.class, knownId);
        assertEquals(200, login(second, fresh, "fresh-pass-123").status());
        assertNotNull(jdbc.queryForObject("select revoked_at from identity_session where id = ?", java.sql.Timestamp.class, secondSession));
    }

    /**
     * TASK-172, hint H3 of the separate check: the first directory login of a person waits at the insert of the account for an
     * open transaction that holds the same name. That is 503, nothing is created, and the repetition succeeds once the other
     * transaction has rolled back.
     */
    @Test
    void aFirstDirectoryLoginWaitingForAnOpenAccountOfTheSameNameIsBusyAndLeavesNothing() throws Exception {
        String uid = person("insert-wait", "insert-pass-123", "Einfuegen");
        java.util.concurrent.CountDownLatch inserted = new java.util.concurrent.CountDownLatch(1);
        java.util.concurrent.CountDownLatch release = new java.util.concurrent.CountDownLatch(1);
        Future<?> open = HELD.submit(() -> new org.springframework.transaction.support.TransactionTemplate(transactions).executeWithoutResult(status -> {
            jdbc.update("insert into identity_account (id, username, password_hash, password_change_required, active, created_at, updated_at) "
                + "values (?, ?, 'x', false, true, now(), now())", UUID.randomUUID(), uid);
            inserted.countDown();
            try {
                release.await(60, java.util.concurrent.TimeUnit.SECONDS);
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
            }
            status.setRollbackOnly();
        }));
        try {
            assertTrue(inserted.await(15, java.util.concurrent.TimeUnit.SECONDS));
            Response busy = login(browser(), uid, "insert-pass-123");
            assertEquals(503, busy.status(), busy.body());
            assertEquals("auth.busy", busy.code());
            assertEquals("1", busy.header("Retry-After"));
            assertEquals(List.of(), busy.setCookies());
        } finally {
            release.countDown();
            open.get(15, java.util.concurrent.TimeUnit.SECONDS);
        }
        assertEquals(0, jdbc.queryForObject("select count(*) from identity_account where username = ?", Integer.class, uid), "the open account was rolled back");
        assertEquals(200, login(browser(), uid, "insert-pass-123").status());
        assertEquals(1, jdbc.queryForObject("select count(*) from identity_account where username = ?", Integer.class, uid));
    }

    /** TASK-172, F3 of the Codex review: a transaction of the counter that cannot be opened or committed after the commit of a directory login. */
    @Test
    void aCommittedDirectoryLoginStaysCommittedWhenTheCounterTransactionFails() throws Exception {
        String uid = person("counter-fails", "counter-pass-123", "Zaehler");
        try {
            doThrow(new CannotCreateTransactionException("no connection for the transaction of the counter")).when(throttle).recordSuccess(anyString());
            ApiClient browser = browser();
            Response first = login(browser, uid, "counter-pass-123");
            assertEquals(200, first.status(), first.body());
            assertTrue(browser.get("/api/v1/session").json().get("authenticated").asBoolean());
            reset(throttle);
            doThrow(new TransactionSystemException("commit of the counter failed", new SQLException("could not obtain lock", "55P03")))
                .when(throttle).recordSuccess(anyString());
            Response second = login(browser(), uid, "counter-pass-123");
            assertEquals(200, second.status(), second.body());
        } finally {
            reset(throttle);
        }
    }

    private int audits(String event, String username) {
        return jdbc.queryForObject("select count(*) from identity_audit_event e where e.event = ? and e.actor = ?", Integer.class, event, username);
    }

    /**
     * TASK-173, review F3: an error after the first writes of the first directory login of a person, here the insert of the session
     * after the account and its audit entry were written. Account, audit entry and session are rolled back together, the person gets
     * 503 and the repetition creates everything once.
     */
    @Test
    void aFailureAfterAccountAndAuditOfAFirstDirectoryLoginRollsBackAllOfIt() throws Exception {
        String uid = person("rollback-first", "rollback-pass-123", "Rueckgaengig");
        jdbc.execute("create or replace function t173_fail_session_insert() returns trigger language plpgsql as $$ "
            + "begin raise exception 'lock not available' using errcode = '55P03'; end $$");
        jdbc.execute("create trigger t173_fail_session_insert before insert on identity_session for each row execute function t173_fail_session_insert()");
        try {
            Response busy = login(browser(), uid, "rollback-pass-123");
            assertEquals(503, busy.status(), busy.body());
            assertEquals("auth.busy", busy.code());
            assertEquals("1", busy.header("Retry-After"));
            assertEquals(List.of(), busy.setCookies());
        } finally {
            jdbc.execute("drop trigger if exists t173_fail_session_insert on identity_session");
            jdbc.execute("drop function if exists t173_fail_session_insert()");
        }
        assertEquals(0, jdbc.queryForObject("select count(*) from identity_account where username = ?", Integer.class, uid), "no account");
        assertEquals(0, audits("account.directory_created", uid), "no audit entry of an account that does not exist");
        assertEquals(200, login(browser(), uid, "rollback-pass-123").status());
        assertEquals(1, jdbc.queryForObject("select count(*) from identity_account where username = ?", Integer.class, uid));
        assertEquals(1, audits("account.directory_created", uid));
    }

    /**
     * TASK-173, review F3: the second attempt of the directory login over HTTP with a controlled double of the account lookup
     * (one scripted entry per attempt). The first attempt meets a duplicate key (the same person logged in for the first time at the
     * same moment); what the second one meets decides the answer: success, a lock failure (503, nothing counted) or a second
     * duplicate key (401, counted as a failed attempt).
     */
    @Test
    void theSecondAttemptOfADirectoryLoginAnswersByWhatItMeets() throws Exception {
        String uid = person("second-attempt", "second-pass-123", "Zweiter");
        String busyUid = person("second-busy", "second-pass-123", "Zweiter Beschaeftigt");
        String takenUid = person("second-taken", "second-pass-123", "Zweiter Vergeben");
        try {
            PausableAccountRepository.script(new org.springframework.dao.DuplicateKeyException("the other login was first"), null);
            Response succeeds = login(browser(), uid, "second-pass-123");
            assertEquals(200, succeeds.status(), "the second attempt succeeds: " + succeeds.body());
            assertEquals(1, jdbc.queryForObject("select count(*) from identity_account where username = ?", Integer.class, uid));

            PausableAccountRepository.script(new org.springframework.dao.DuplicateKeyException("the other login was first"),
                new org.springframework.dao.CannotAcquireLockException("the account is locked"));
            Response busy = login(browser(), busyUid, "second-pass-123");
            assertEquals(503, busy.status(), busy.body());
            assertEquals("auth.busy", busy.code());
            assertEquals("1", busy.header("Retry-After"));
            assertEquals(List.of(), busy.setCookies());
            assertEquals(0, jdbc.queryForObject("select count(*) from identity_account where username = ?", Integer.class, busyUid));
            assertEquals(0, jdbc.queryForObject("select count(*) from identity_login_throttle where subject = ?", Integer.class,
                LoginThrottle.userSubject(busyUid)), "a lock failure is no failed attempt");

            PausableAccountRepository.script(new org.springframework.dao.DuplicateKeyException("taken"),
                new org.springframework.dao.DuplicateKeyException("taken again"));
            Response taken = login(browser(), takenUid, "second-pass-123");
            assertEquals(401, taken.status(), taken.body());
            assertEquals("auth.invalid_credentials", taken.code());
            assertEquals(1, jdbc.queryForObject("select count(*) from identity_login_throttle where subject = ?", Integer.class,
                LoginThrottle.userSubject(takenUid)), "a name taken by another account is a failed attempt");
        } finally {
            PausableAccountRepository.clearScript();
        }
        assertEquals(200, login(browser(), busyUid, "second-pass-123").status(), "the repetition after the lock failure succeeds");
    }

    /**
     * TASK-173 (Claude review H4): the first attempt of a first directory login meets a duplicate key, the second one finds the old
     * session of the browser held. The login succeeds, the held old session is skipped (it stays open, a named limit) and the account
     * exists once.
     */
    @Test
    void aSecondAttemptOverASessionWhoseRowIsHeldSucceedsAndSkipsIt() throws Exception {
        String known = person("second-held-known", "known-pass-123", "Bekannt");
        String fresh = person("second-held-fresh", "fresh-pass-123", "Neu");
        ApiClient current = browser();
        assertEquals(200, login(current, known, "known-pass-123").status());
        UUID knownId = UUID.fromString(accountOf(known).id());
        UUID previous = jdbc.queryForObject("select id from identity_session where account_id = ? and revoked_at is null", UUID.class, knownId);
        try (var old = holding("select id from identity_session where id = ? for update", previous)) {
            PausableAccountRepository.script(new org.springframework.dao.DuplicateKeyException("the other login was first"), null);
            Response response = login(current, fresh, "fresh-pass-123");
            assertEquals(200, response.status(), response.body());
            assertTrue(response.setCookies().size() >= 2);
            assertEquals(1, jdbc.queryForObject("select count(*) from identity_account where username = ?", Integer.class, fresh));
            assertNull(jdbc.queryForObject("select revoked_at from identity_session where id = ?", java.sql.Timestamp.class, previous));
        } finally {
            PausableAccountRepository.clearScript();
        }
    }

    /** TASK-173, hint H3: the counter row of a directory login held for real, not only an injected exception. */
    @Test
    void aCommittedDirectoryLoginStaysCommittedWhenTheCounterRowIsHeld() throws Exception {
        String uid = person("counter-held", "counter-pass-123", "Zaehler Gehalten");
        String subject = LoginThrottle.userSubject(uid);
        jdbc.update("insert into identity_login_throttle (subject, failures, last_failure_at) values (?, 1, now())", subject);
        try (var counter = holding("select subject from identity_login_throttle where subject = ? for update", subject)) {
            ApiClient browser = browser();
            Response first = login(browser, uid, "counter-pass-123");
            assertEquals(200, first.status(), "the session is committed, so the answer reports it: " + first.body());
            assertTrue(browser.get("/api/v1/session").json().get("authenticated").asBoolean());
        }
    }

    /** A lock held by a transaction of its own until closed. */
    private AutoCloseable holding(String sql, Object... arguments) throws Exception {
        java.util.concurrent.CountDownLatch locked = new java.util.concurrent.CountDownLatch(1);
        java.util.concurrent.CountDownLatch release = new java.util.concurrent.CountDownLatch(1);
        Future<?> transaction = HELD.submit(() -> new org.springframework.transaction.support.TransactionTemplate(transactions).executeWithoutResult(status -> {
            jdbc.queryForList(sql, arguments);
            locked.countDown();
            try {
                release.await(60, java.util.concurrent.TimeUnit.SECONDS);
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
            }
        }));
        assertTrue(locked.await(15, java.util.concurrent.TimeUnit.SECONDS), "the lock was not taken");
        return () -> {
            release.countDown();
            transaction.get(15, java.util.concurrent.TimeUnit.SECONDS);
        };
    }

    private static List<String> toList(tools.jackson.databind.JsonNode node) {
        List<String> values = new ArrayList<>();
        node.forEach(n -> values.add(n.asString()));
        return values;
    }

    @Test
    void theAssignmentFollowsTheIdentifierAndNotTheName() throws Exception {
        String uid = person("frank", "frank-pass-123", "Frank Erster");
        assertEquals(200, login(browser(), uid, "frank-pass-123").status());
        String id = accountOf(uid).id();

        // The entry is renamed; the same person signs in under the new name and reaches the same account.
        String renamed = name("frank-neu");
        try (com.unboundid.ldap.sdk.LDAPConnection connection = DIRECTORY.getConnection()) {
            connection.modifyDN("uid=" + uid + "," + PEOPLE, "uid=" + renamed, true);
        }
        ApiClient viaNewName = browser();
        Response response = login(viaNewName, renamed, "frank-pass-123");
        assertEquals(200, response.status(), response.body());
        assertEquals(uid, response.json().get("username").asString());
        assertEquals(id, accountOf(uid).id());
        assertEquals(0, jdbc.queryForObject("select count(*) from identity_account where username = ?", Integer.class, renamed));

        // A different person later gets the old name. That person does not take over the account of the first one.
        DIRECTORY.add("dn: uid=" + uid + "," + PEOPLE, "objectClass: top", "objectClass: inetOrgPerson", "uid: " + uid, "cn: Frank Zweiter",
            "sn: Test", "userPassword: second-pass-123");
        Response other = login(browser(), uid, "second-pass-123");
        assertEquals(401, other.status(), other.body());
        assertEquals("auth.invalid_credentials", other.code());
        assertEquals(id, accountOf(uid).id());
        assertEquals("Frank Erster", accountOf(uid).displayName());
    }

    @Test
    void aLocalAccountOfTheSameNameDecidesAloneAndNeverBecomesADirectoryAccount() throws Exception {
        String uid = person("bob", "directory-pass-1", "Bob Directory");
        Issued local = accounts.create("test", uid, "Bob Lokal");
        ApiClient localBrowser = browser();
        // The directory password does not open the local account of that name.
        Response viaDirectory = login(localBrowser, uid, "directory-pass-1");
        assertEquals(401, viaDirectory.status(), viaDirectory.body());
        // Its own one time password does.
        Response viaLocal = login(localBrowser, uid, local.oneTimePassword());
        assertEquals(200, viaLocal.status(), viaLocal.body());
        assertEquals("local", viaLocal.json().get("authKind").asString());
        assertEquals("local", accountOf(uid).authKind());
        assertEquals(0, jdbc.queryForObject("select count(*) from identity_account where external_id is not null and username = ?", Integer.class, uid));
    }

    @Test
    void aDirectoryAccountKeepsItsNameAgainstALocalAccount() throws Exception {
        String uid = person("carla", "carla-pass-123", "Carla");
        assertEquals(200, login(browser(), uid, "carla-pass-123").status());
        Response taken = admin.post("/api/v1/accounts", Map.of("username", uid));
        assertEquals(409, taken.status());
        assertEquals("account.username_taken", taken.code());
        // Not even the one time password of nothing: the name still belongs to the directory account.
        assertEquals("ldap", accountOf(uid).authKind());
    }

    @Test
    void wrongPasswordsUnknownNamesAndEmptyPasswordsAreRefusedAlike() throws Exception {
        String uid = person("dora", "dora-pass-123", "Dora");
        for (Map.Entry<String, String> attempt : List.of(Map.entry(uid, "wrong-password"), Map.entry(uid, ""), Map.entry("no-such-person", "dora-pass-123"),
                Map.entry("ab", "x"), Map.entry(uid + "*", "dora-pass-123"), Map.entry("*", "anything"))) {
            Response response = login(browser(), attempt.getKey(), attempt.getValue());
            assertEquals(401, response.status(), attempt + " " + response.body());
            assertEquals("auth.invalid_credentials", response.code());
        }
        assertEquals(0, jdbc.queryForObject("select count(*) from identity_account where username = ?", Integer.class, uid));
    }

    @Test
    void inputWithSpecialCharactersNeverReachesTheFilter() throws Exception {
        person("eve", "eve-pass-123", "Eve");
        LdapSettings settings = new LdapSettings(true, directoryUrl(), "none", SEARCH_DN, PEOPLE, "(uid={0})", "entryUUID", "cn", null);
        for (String name : List.of("*", "eve*", "*)(uid=*", "x)(|(uid=*", "\\2a", "a\u0000b", "(", ")", "eve)(cn=*")) {
            assertTrue(client.authenticate(settings, name, "eve-pass-123").isEmpty(), name);
            assertTrue(client.authenticate(settings, name, "").isEmpty(), name);
        }
        // The filter is the administrator's and may combine the name with other conditions; the name still stays a value.
        LdapSettings narrowed = new LdapSettings(true, directoryUrl(), "none", SEARCH_DN, PEOPLE, "(&(objectClass=inetOrgPerson)(uid={0}))", "entryUUID", "cn", null);
        assertTrue(client.authenticate(narrowed, "*", "x").isEmpty());
        // A base with a slash in a name is not split up as a composite name.
        DIRECTORY.add("dn: ou=a/b," + BASE, "objectClass: top", "objectClass: organizationalUnit", "ou: a/b");
        DIRECTORY.add("dn: uid=slash-eve,ou=a\\/b," + BASE, "objectClass: top", "objectClass: inetOrgPerson", "uid: slash-eve", "cn: Slash Eve", "sn: S", "userPassword: slash-pass-1");
        LdapSettings slashed = new LdapSettings(true, directoryUrl(), "none", SEARCH_DN, "ou=a\\/b," + BASE, "(uid={0})", "entryUUID", "cn", null);
        assertTrue(client.authenticate(slashed, "slash-eve", "slash-pass-1").isPresent());
    }

    @Test
    void theNameFromTheDirectoryIsRefreshedAtTheNextLogin() throws Exception {
        String uid = person("gina", "gina-pass-123", "Gina Alt");
        assertEquals(200, login(browser(), uid, "gina-pass-123").status());
        assertEquals("Gina Alt", accountOf(uid).displayName());
        DIRECTORY.modify("dn: uid=" + uid + "," + PEOPLE, "changetype: modify", "replace: cn", "cn: Gina Neu");
        assertEquals(200, login(browser(), uid, "gina-pass-123").status());
        assertEquals("Gina Neu", accountOf(uid).displayName());
    }

    // ---------------------------------------------------------------- the account in the application

    @Test
    void aDirectoryAccountCanBeDeactivatedAndHasNoPasswordOfItsOwn() throws Exception {
        String uid = person("hans", "hans-pass-123", "Hans");
        ApiClient hans = browser();
        assertEquals(200, login(hans, uid, "hans-pass-123").status());
        String id = accountOf(uid).id();

        Response reset = admin.post("/api/v1/accounts/" + id + "/password-reset", Map.of());
        assertEquals(409, reset.status());
        assertEquals("account.directory_managed", reset.code());
        assertEquals(409, admin.put("/api/v1/accounts/" + id, Map.of("displayName", "Anders")).status());
        Response change = hans.post("/api/v1/session/password", Map.of("currentPassword", "hans-pass-123", "newPassword", STRONG));
        assertEquals(409, change.status(), change.body());
        assertEquals("account.directory_managed", change.code());
        assertEquals(200, hans.get("/api/v1/session").status());

        assertEquals(200, admin.post("/api/v1/accounts/" + id + "/deactivate", Map.of()).status());
        assertFalse(hans.get("/api/v1/session").json().get("authenticated").asBoolean());
        Response refused = login(browser(), uid, "hans-pass-123");
        assertEquals(401, refused.status());
        assertEquals("auth.invalid_credentials", refused.code());

        assertEquals(200, admin.post("/api/v1/accounts/" + id + "/reactivate", Map.of()).status());
        assertEquals(200, login(browser(), uid, "hans-pass-123").status());
    }

    @Test
    void theDirectoryAccountHasNoUsableLocalPassword() throws Exception {
        String uid = person("ida", "ida-pass-123", "Ida");
        assertEquals(200, login(browser(), uid, "ida-pass-123").status());
        // Directory switched off: the same name and password open nothing, because the account has no password of its own.
        configure(false);
        Response response = login(browser(), uid, "ida-pass-123");
        assertEquals(401, response.status());
        configure(true);
        assertEquals(200, login(browser(), uid, "ida-pass-123").status());
    }

    // ---------------------------------------------------------------- outage and throttling

    @Test
    void anOutageStopsOnlyTheDirectoryLogin() throws Exception {
        String uid = person("jonas", "jonas-pass-123", "Jonas");
        ApiClient jonas = browser();
        assertEquals(200, login(jonas, uid, "jonas-pass-123").status());
        Issued local = accounts.create("test", name("lokal"), null);

        assertEquals(200, admin.put("/api/v1/settings/ldap", settings("ldap://localhost:" + freePort(), true)).status());
        for (int i = 0; i < 8; i++) {
            Response down = login(browser(), uid, "jonas-pass-123");
            assertEquals(503, down.status(), down.body());
            assertEquals("auth.directory_unavailable", down.code());
        }
        // Local accounts and the open session are not affected.
        assertEquals(200, login(browser(), local.account().username(), local.oneTimePassword()).status());
        assertTrue(jonas.get("/api/v1/session").json().get("authenticated").asBoolean());
        assertEquals(200, jonas.get("/api/v1/session").status());
        // The outage did not count as failed attempts: the person signs in right after the directory is back.
        configure(true);
        assertEquals(200, login(browser(), uid, "jonas-pass-123").status());
    }

    @Test
    void wrongDirectoryPasswordsAreSlowedDownLikeLocalOnes() throws Exception {
        String uid = person("karl", "karl-pass-123", "Karl");
        int blocked = 0;
        for (int i = 0; i < 8; i++) {
            Response response = login(browser(), uid, "wrong-" + i);
            if (response.status() == 429) {
                blocked++;
                assertNotNull(response.header("Retry-After"));
            } else {
                assertEquals(401, response.status());
            }
        }
        assertTrue(blocked > 0, "the waiting time starts after repeated failures");
    }

    @Test
    void twoFirstLoginsOfTheSamePersonCreateOneAccount() throws Exception {
        String uid = person("lena", "lena-pass-123", "Lena");
        ExecutorService pool = Executors.newFixedThreadPool(4);
        try {
            List<Future<Integer>> results = new ArrayList<>();
            for (int i = 0; i < 4; i++) {
                results.add(pool.submit(() -> login(browser(), uid, "lena-pass-123").status()));
            }
            for (Future<Integer> result : results) {
                assertEquals(200, result.get());
            }
        } finally {
            pool.shutdownNow();
        }
        assertEquals(1, jdbc.queryForObject("select count(*) from identity_account where username = ?", Integer.class, uid));
    }

    // ---------------------------------------------------------------- the local administration (TASK-047)

    /** Removes every other holder of the right to manage rights, so the accounts named are the whole administration. */
    private void isolate(UUID... keep) {
        new org.springframework.transaction.support.TransactionTemplate(transactions).executeWithoutResult(status -> {
            jdbc.update("""
                delete from permissions_membership m using permissions_action a
                where a.company_id = m.company_id and a.group_id = m.group_id and a.project_id is null and a.action_key = 'permissions.manage'
                  and m.user_id <> all (?)
                """, (Object) keep);
            jdbc.update("update permissions_revision set revision = revision + 1");
        });
    }

    private UUID groupOf(UUID account, String action) {
        return jdbc.queryForObject("""
            select a.group_id from permissions_membership m join permissions_action a on a.company_id = m.company_id and a.group_id = m.group_id
            where m.user_id = ? and a.project_id is null and a.action_key = ?
            """, UUID.class, account, action);
    }

    private Response rightChange(ApiClient by, UUID group, String action, boolean enabled) {
        Map<String, Object> body = new HashMap<>(Map.of("action", action, "enabled", enabled));
        body.put("projectId", null);
        return by.put("/api/v1/permissions/groups/" + group + "/actions", body);
    }

    @Test
    void aDirectoryAdministrationCannotLockOutTheLastLocalOne() throws Exception {
        String uid = person("dirk", "dirk-pass-123", "Dirk Verzeichnis");
        ApiClient dirk = browser();
        assertEquals(200, login(dirk, uid, "dirk-pass-123").status());
        UUID dirkId = UUID.fromString(accountOf(uid).id());
        AdministrationFixture.grantAdministration(jdbc, companies, transactions, dirkId);
        isolate(adminId, dirkId);

        // The directory administration holds both rights too, but only the local account counts as the way out.
        Response deactivation = dirk.post("/api/v1/accounts/" + adminId + "/deactivate", Map.of());
        assertEquals(409, deactivation.status(), deactivation.body());
        assertEquals("account.last_administrator", deactivation.code());
        UUID group = groupOf(adminId, "permissions.manage");
        Response removal = dirk.delete("/api/v1/permissions/groups/" + group + "/members/" + adminId);
        assertEquals(409, removal.status(), removal.body());
        assertEquals("permissions.last_local_administrator", removal.code());
        for (String right : List.of("accounts.manage", "permissions.manage")) {
            Response withdrawal = rightChange(dirk, groupOf(adminId, right), right, false);
            assertEquals(409, withdrawal.status(), right + " " + withdrawal.body());
        }
        // The local account still administers, and a change that does not touch its two rights is fine.
        assertTrue(admin.get("/api/v1/accounts").status() == 200);
        assertEquals(200, rightChange(dirk, groupOf(adminId, "permissions.manage"), "appearance.manage", false).status());
        // The directory administration itself may be deactivated: the local one remains.
        assertEquals(200, admin.post("/api/v1/accounts/" + dirkId + "/deactivate", Map.of()).status());
    }

    @Test
    void theLocalAdministrationConvertsADirectoryAccountWhileTheDirectoryIsDown() throws Exception {
        String uid = person("emil", "emil-pass-123", "Emil Verzeichnis");
        ApiClient emil = browser();
        assertEquals(200, login(emil, uid, "emil-pass-123").status());
        UUID emilId = UUID.fromString(accountOf(uid).id());
        AdministrationFixture.grant(jdbc, companies, transactions, emilId, AdministrationRight.PROJECTS_MANAGE);

        assertEquals(200, admin.put("/api/v1/settings/ldap", settings("ldap://localhost:" + freePort(), true)).status());
        assertEquals(503, login(browser(), uid, "emil-pass-123").status());

        Response converted = admin.post("/api/v1/accounts/" + emilId + "/convert-to-local", Map.of());
        assertEquals(200, converted.status(), converted.body());
        String oneTime = converted.json().get("oneTimePassword").asString();
        assertEquals("local", converted.json().get("account").get("authKind").asString());
        assertEquals("open", converted.json().get("account").get("oneTimePasswordState").asString());
        assertFalse(converted.body().contains("emil-pass-123"));
        // The sessions of the account ended, the link to the entry is gone and the rights stay.
        assertFalse(emil.get("/api/v1/session").json().get("authenticated").asBoolean());
        assertEquals(0, jdbc.queryForObject("select count(*) from identity_account where id = ? and external_id is not null", Integer.class, emilId));
        assertEquals(1, jdbc.queryForObject("select count(*) from permissions_membership where user_id = ?", Integer.class, emilId));
        assertTrue(admin.get("/api/v1/accounts/audit?limit=50").body().contains("account.converted_to_local"));

        // While the directory is down the person signs in with the new one time password and chooses a password.
        ApiClient again = browser();
        Response first = login(again, uid, oneTime);
        assertEquals(200, first.status(), first.body());
        assertEquals("password_change_required", first.json().get("level").asString());
        assertEquals(200, again.post("/api/v1/session/password", Map.of("currentPassword", oneTime, "newPassword", STRONG)).status());
        assertEquals("local", again.get("/api/v1/session").json().get("authKind").asString());

        // Once the directory is back its password no longer opens the account: a local account of the name decides alone.
        configure(true);
        assertEquals(401, login(browser(), uid, "emil-pass-123").status());
        assertEquals(200, login(browser(), uid, STRONG).status());

        Response twice = admin.post("/api/v1/accounts/" + emilId + "/convert-to-local", Map.of());
        assertEquals(409, twice.status());
        assertEquals("account.already_local", twice.code());
    }

    @Test
    void aConvertedAccountCountsAsLocalAdministrationAndOnlyTheRightHoldersConvert() throws Exception {
        String uid = person("fred", "fred-pass-123", "Fred Verzeichnis");
        ApiClient fred = browser();
        assertEquals(200, login(fred, uid, "fred-pass-123").status());
        UUID fredId = UUID.fromString(accountOf(uid).id());
        AdministrationFixture.grantAdministration(jdbc, companies, transactions, fredId);
        isolate(adminId, fredId);
        // A person without the right to manage accounts cannot convert.
        Issued plain = accounts.create("test", name("plain"), null);
        ApiClient nobody = browser();
        assertEquals(200, login(nobody, plain.account().username(), plain.oneTimePassword()).status());
        assertEquals(200, nobody.post("/api/v1/session/password", Map.of("currentPassword", plain.oneTimePassword(), "newPassword", STRONG)).status());
        assertEquals(403, nobody.post("/api/v1/accounts/" + fredId + "/convert-to-local", Map.of()).status());
        assertEquals("ldap", accountOf(uid).authKind());

        // The converted account is a second local administration; now the first may be deactivated.
        assertEquals(409, fred.post("/api/v1/accounts/" + adminId + "/deactivate", Map.of()).status());
        assertEquals(200, admin.post("/api/v1/accounts/" + fredId + "/convert-to-local", Map.of()).status());
        assertEquals(200, admin.post("/api/v1/accounts/" + adminId + "/deactivate", Map.of()).status());
    }

    // ---------------------------------------------------------------- findings of the review of TASK-046 (TASK-048)

    private String binaryPerson(String prefix, String password, byte[] guid) throws Exception {
        String uid = name(prefix);
        DIRECTORY.add(new com.unboundid.ldap.sdk.Entry("uid=" + uid + "," + PEOPLE,
            new com.unboundid.ldap.sdk.Attribute("objectClass", "top", "inetOrgPerson"), new com.unboundid.ldap.sdk.Attribute("uid", uid),
            new com.unboundid.ldap.sdk.Attribute("cn", "Binary " + uid), new com.unboundid.ldap.sdk.Attribute("sn", "B"),
            new com.unboundid.ldap.sdk.Attribute("userPassword", password), new com.unboundid.ldap.sdk.Attribute("objectGUID", guid)));
        return uid;
    }

    private static byte[] guid(int fill) {
        byte[] bytes = new byte[16];
        java.util.Arrays.fill(bytes, (byte) fill);
        bytes[6] = 0x40;
        return bytes;
    }

    @Test
    void personsWithDifferentBinaryIdentifiersReachTheirOwnAccounts() throws Exception {
        Map<String, Object> binary = settings(directoryUrl(), true);
        binary.put("idAttribute", "objectGUID");
        assertEquals(200, admin.put("/api/v1/settings/ldap", binary).status());
        String first = binaryPerson("bin-a", "bin-a-pass-1", guid(0x80));
        String second = binaryPerson("bin-b", "bin-b-pass-1", guid(0x81));

        assertEquals(200, login(browser(), first, "bin-a-pass-1").status());
        UUID firstId = UUID.fromString(accountOf(first).id());
        AdministrationFixture.grant(jdbc, companies, transactions, firstId, AdministrationRight.ACCOUNTS_MANAGE);

        // The second person gets an account of their own, without the rights of the first.
        ApiClient other = browser();
        Response login = login(other, second, "bin-b-pass-1");
        assertEquals(200, login.status(), login.body());
        assertEquals(second, login.json().get("username").asString());
        assertEquals(403, other.get("/api/v1/accounts").status());
        assertEquals(2, jdbc.queryForObject("select count(distinct external_id) from identity_account where username in (?, ?)", Integer.class, first, second));
        assertEquals("hex:80808080808040808080808080808080",
            jdbc.queryForObject("select external_id from identity_account where username = ?", String.class, first));
        // Each person still reaches their own account again, and not with the other one's password.
        assertEquals(200, login(browser(), first, "bin-a-pass-1").status());
        assertEquals(401, login(browser(), second, "bin-a-pass-1").status());
    }

    @Test
    void aPlainTextIdentifierKeepsItsForm() throws Exception {
        Map<String, Object> text = settings(directoryUrl(), true);
        text.put("idAttribute", "employeeNumber");
        assertEquals(200, admin.put("/api/v1/settings/ldap", text).status());
        String uid = name("emp");
        DIRECTORY.add("dn: uid=" + uid + "," + PEOPLE, "objectClass: top", "objectClass: inetOrgPerson", "uid: " + uid, "cn: Emp", "sn: E",
            "employeeNumber: E-" + uid, "userPassword: emp-pass-123");
        assertEquals(200, login(browser(), uid, "emp-pass-123").status());
        assertEquals("E-" + uid, jdbc.queryForObject("select external_id from identity_account where username = ?", String.class, uid));
    }

    @Test
    void aKnownEntryThatTookTheNameOfAnotherAccountIsRefused() throws Exception {
        String a = person("coll-a", "coll-a-pass-1", "Coll A");
        String b = person("coll-b", "coll-b-pass-1", "Coll B");
        assertEquals(200, login(browser(), a, "coll-a-pass-1").status());
        assertEquals(200, login(browser(), b, "coll-b-pass-1").status());
        String idOfA = accountOf(a).id();
        DIRECTORY.delete("uid=" + b + "," + PEOPLE);
        try (com.unboundid.ldap.sdk.LDAPConnection connection = DIRECTORY.getConnection()) {
            connection.modifyDN("uid=" + a + "," + PEOPLE, "uid=" + b, true);
        }
        // The entry of A now carries the login name of the account of B: it must not sign in under that name.
        Response refused = login(browser(), b, "coll-a-pass-1");
        assertEquals(401, refused.status(), refused.body());
        assertEquals("auth.invalid_credentials", refused.code());
        assertEquals(idOfA, accountOf(a).id());
    }

    @Test
    void anIncompleteEncryptionSettingIsRefusedWithoutAnInternalError() {
        for (String variant : List.of("missing", "null", "blank")) {
            Map<String, Object> body = settings(directoryUrl(), true);
            switch (variant) {
                case "missing" -> body.remove("security");
                case "null" -> body.put("security", null);
                default -> body.put("security", " ");
            }
            Response saved = admin.put("/api/v1/settings/ldap", body);
            assertEquals(400, saved.status(), variant + " " + saved.body());
            assertTrue(saved.body().contains("ldap.security.invalid"), variant + " " + saved.body());
            Response tested = admin.post("/api/v1/settings/ldap/test", Map.of("settings", body));
            assertEquals(400, tested.status(), variant + " " + tested.body());
        }
    }

    @Test
    void aServerThatDoesNotTakeStartTlsIsAFailureOfTheEncryption() {
        Map<String, Object> starttls = settings(directoryUrl(), true);
        starttls.put("security", "starttls");
        Response tested = admin.post("/api/v1/settings/ldap/test", Map.of("settings", starttls));
        assertEquals(200, tested.status(), tested.body());
        assertFalse(tested.json().get("ok").asBoolean());
        assertEquals("directory.tls_failed", tested.json().get("reason").asString());
        // A person cannot sign in through it either, and nothing falls back to a plain connection.
        assertEquals(200, admin.put("/api/v1/settings/ldap", starttls).status());
        assertEquals(503, login(browser(), "nobody-here", "whatever-pass-1").status());
    }

    @Test
    void theRepairMigrationDetachesUnreliableIdentifiersAndLeavesTheOthers() throws Exception {
        String sound = "repair-sound";
        UUID soundId = insertDirectoryAccount(sound, "0b7a6a1e-6f2c-4e0b-9c53-2f9a6a1d3c11");
        UUID lost = insertDirectoryAccount("repair-lost", "\uFFFD\uFFFD\uFFFD@\uFFFD\uFFFD");
        UUID control = insertDirectoryAccount("repair-control", "ab\u0001cd");
        jdbc.update("insert into identity_session (id, account_id, token_hash, csrf_hash, started_at, expires_at, restricted, created_at) values (?, ?, ?, ?, now(), now() + interval '1 hour', false, now())",
            UUID.randomUUID(), lost, new byte[32], new byte[32]);

        String sql;
        try (var in = LdapLoginTest.class.getResourceAsStream("/db/migration/V0022__identity_directory_identifier_repair.sql")) {
            sql = new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
        }
        jdbc.execute(sql);

        assertEquals("ldap", jdbc.queryForObject("select auth_kind from identity_account where id = ?", String.class, soundId));
        assertTrue(jdbc.queryForObject("select active from identity_account where id = ?", Boolean.class, soundId));
        for (UUID id : List.of(lost, control)) {
            assertEquals("local", jdbc.queryForObject("select auth_kind from identity_account where id = ?", String.class, id));
            assertFalse(jdbc.queryForObject("select active from identity_account where id = ?", Boolean.class, id));
            assertEquals(null, jdbc.queryForObject("select external_id from identity_account where id = ?", String.class, id));
            assertEquals(1, jdbc.queryForObject("select count(*) from identity_audit_event where account_id = ? and event = 'account.directory_identifier_unreliable'", Integer.class, id));
        }
        assertEquals(0, jdbc.queryForObject("select count(*) from identity_session where account_id = ? and revoked_at is null", Integer.class, lost));
        // Running it again changes nothing.
        jdbc.execute(sql);
        assertEquals(1, jdbc.queryForObject("select count(*) from identity_audit_event where account_id = ? and event = 'account.directory_identifier_unreliable'", Integer.class, lost));
    }

    private UUID insertDirectoryAccount(String username, String externalId) {
        UUID id = UUID.randomUUID();
        jdbc.update("insert into identity_account (id, username, password_hash, password_change_required, active, created_at, updated_at, auth_kind, external_id) values (?, ?, 'x', false, true, now(), now(), 'ldap', ?)",
            id, username, externalId);
        return id;
    }

    // ---------------------------------------------------------------- findings of the follow up reviews (TASK-049)

    private String migration(String file) throws Exception {
        try (var in = LdapLoginTest.class.getResourceAsStream("/db/migration/" + file)) {
            return new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
        }
    }

    @Test
    void theLinkResetDetachesEveryEarlierDirectoryAccountSoNoOldKeyCanMeetAnotherEntry() throws Exception {
        // An old key that equals the key of another entry in the new form: the text hex:80 and a trimmed text.
        UUID prefixed = insertDirectoryAccount("legacy-prefix", "hex:80");
        UUID trimmed = insertDirectoryAccount("legacy-trim", "trim-id");
        UUID plain = insertDirectoryAccount("legacy-plain", "5d3a7c92-0a41-4c2e-8a55-6b1f3c9e2d70");
        AdministrationFixture.grant(jdbc, companies, transactions, prefixed, AdministrationRight.ACCOUNTS_MANAGE);
        AdministrationFixture.grant(jdbc, companies, transactions, trimmed, AdministrationRight.ACCOUNTS_MANAGE);
        Issued local = accounts.create("test", name("local-stays"), null);
        jdbc.update("insert into identity_session (id, account_id, token_hash, csrf_hash, started_at, expires_at, restricted, created_at) values (?, ?, ?, ?, now(), now() + interval '1 hour', false, now())",
            UUID.randomUUID(), prefixed, java.security.MessageDigest.getInstance("SHA-256").digest(UUID.randomUUID().toString().getBytes()), new byte[32]);

        jdbc.execute(migration("V0023__identity_directory_link_reset.sql"));

        for (UUID id : List.of(prefixed, trimmed, plain)) {
            assertEquals("local", jdbc.queryForObject("select auth_kind from identity_account where id = ?", String.class, id));
            assertFalse(jdbc.queryForObject("select active from identity_account where id = ?", Boolean.class, id));
            assertEquals(null, jdbc.queryForObject("select external_id from identity_account where id = ?", String.class, id));
            assertEquals(1, jdbc.queryForObject("select count(*) from identity_audit_event where account_id = ? and event = 'account.directory_link_reset'", Integer.class, id));
        }
        assertEquals(0, jdbc.queryForObject("select count(*) from identity_session where account_id = ? and revoked_at is null", Integer.class, prefixed));
        assertTrue(jdbc.queryForObject("select active from identity_account where id = ?", Boolean.class, local.account().id()), "local accounts are not touched");
        jdbc.execute(migration("V0023__identity_directory_link_reset.sql"));
        assertEquals(1, jdbc.queryForObject("select count(*) from identity_audit_event where account_id = ? and event = 'account.directory_link_reset'", Integer.class, prefixed));

        // The entries that now carry the same key in the new form get accounts of their own and none of the rights of the old ones.
        Map<String, Object> binary = settings(directoryUrl(), true);
        binary.put("idAttribute", "objectGUID");
        assertEquals(200, admin.put("/api/v1/settings/ldap", binary).status());
        String fresh = binaryPerson("prefix-new", "prefix-new-pass-1", new byte[] { (byte) 0x80 });
        ApiClient other = browser();
        Response login = login(other, fresh, "prefix-new-pass-1");
        assertEquals(200, login.status(), login.body());
        assertEquals(fresh, login.json().get("username").asString());
        assertEquals(403, other.get("/api/v1/accounts").status());
        assertEquals("hex:80", jdbc.queryForObject("select external_id from identity_account where username = ?", String.class, fresh));

        Map<String, Object> text = settings(directoryUrl(), true);
        text.put("idAttribute", "employeeNumber");
        assertEquals(200, admin.put("/api/v1/settings/ldap", text).status());
        String padded = name("trim-new");
        DIRECTORY.add("dn: uid=" + padded + "," + PEOPLE, "objectClass: top", "objectClass: inetOrgPerson", "uid: " + padded, "cn: Trim", "sn: T",
            "employeeNumber: trim-id", "userPassword: trim-new-pass-1");
        ApiClient another = browser();
        assertEquals(200, login(another, padded, "trim-new-pass-1").status());
        assertEquals(403, another.get("/api/v1/accounts").status());
    }

    @Test
    void theDisplayNameArrivesWhenTheNameAttributeIsTheIdentifierAttributeInAnotherSpelling() throws Exception {
        Map<String, Object> same = settings(directoryUrl(), true);
        same.put("idAttribute", "uid");
        same.put("nameAttribute", "UID");
        assertEquals(200, admin.put("/api/v1/settings/ldap", same).status());
        String uid = person("same", "same-pass-1234", "Ignored Name");
        assertEquals(200, login(browser(), uid, "same-pass-1234").status());
        assertEquals(uid, accountOf(uid).displayName());
    }

    @Test
    void aDirectoryLoginThatIsOverhauledByTheConversionIsRefusedAndKeepsTheOneTimePassword() throws Exception {
        String uid = person("overtaken", "over-pass-1234", "Overtaken");
        assertEquals(200, login(browser(), uid, "over-pass-1234").status());
        UUID id = UUID.fromString(accountOf(uid).id());

        // The account row is held by the conversion, which waits for the login to have read the old entry.
        java.util.concurrent.CountDownLatch locked = new java.util.concurrent.CountDownLatch(1);
        java.util.concurrent.CountDownLatch release = new java.util.concurrent.CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            Future<AccountService.Issued> conversion = pool.submit(() -> new org.springframework.transaction.support.TransactionTemplate(transactions).execute(status -> {
                jdbc.queryForList("select id from identity_account where id = ? for update", id);
                locked.countDown();
                try {
                    release.await(20, java.util.concurrent.TimeUnit.SECONDS);
                } catch (InterruptedException e) {
                    throw new IllegalStateException(e);
                }
                return accounts.convertToLocal("test", id, () -> { });
            }));
            assertTrue(locked.await(10, java.util.concurrent.TimeUnit.SECONDS));
            Future<Response> overtaken = pool.submit(() -> login(browser(), uid, "over-pass-1234"));
            // The login has authenticated against the directory and now waits for the account row.
            long until = System.nanoTime() + java.util.concurrent.TimeUnit.SECONDS.toNanos(15);
            while (jdbc.queryForObject("select count(*) from pg_stat_activity where wait_event_type = 'Lock' and query like '%identity_account%for update%'", Integer.class) == 0) {
                assertTrue(System.nanoTime() < until, "the login did not wait for the account row");
                Thread.sleep(50);
            }
            release.countDown();
            AccountService.Issued issued = conversion.get(20, java.util.concurrent.TimeUnit.SECONDS);
            Response refused = overtaken.get(20, java.util.concurrent.TimeUnit.SECONDS);
            assertEquals(401, refused.status(), refused.body());
            assertEquals("auth.invalid_credentials", refused.code());
            assertEquals(0, jdbc.queryForObject("select count(*) from identity_session where account_id = ? and revoked_at is null", Integer.class, id));
            // The one time password is still unused: the person it was issued to can sign in with it.
            assertEquals(null, jdbc.queryForObject("select one_time_used_at from identity_account where id = ?", java.time.OffsetDateTime.class, id));
            Response first = login(browser(), uid, issued.oneTimePassword());
            assertEquals(200, first.status(), first.body());
            assertEquals("password_change_required", first.json().get("level").asString());
        } finally {
            release.countDown();
            pool.shutdownNow();
        }
    }

    @Test
    void aDirectoryLoginThatIsOverhauledByTheConversionAndTheLocalPasswordChangeIsRefused() throws Exception {
        String uid = person("overhauled", "over2-pass-1234", "Overhauled");
        assertEquals(200, login(browser(), uid, "over2-pass-1234").status());
        String id = accountOf(uid).id();

        // The login has found the account by the identifier of its entry and waits there.
        var pause = taskmanager.identity.account.PausableAccountRepository.arm();
        ExecutorService pool = Executors.newSingleThreadExecutor();
        try {
            Future<Response> overhauled = pool.submit(() -> login(browser(), uid, "over2-pass-1234"));
            assertTrue(pause.awaitReached(20), "the login did not reach the lookup");

            // Meanwhile the account is converted, and its person signs in with the one time password and chooses a password.
            Response converted = admin.post("/api/v1/accounts/" + id + "/convert-to-local", Map.of());
            assertEquals(200, converted.status(), converted.body());
            String oneTime = converted.json().get("oneTimePassword").asString();
            ApiClient owner = browser();
            assertEquals(200, login(owner, uid, oneTime).status());
            assertEquals(200, owner.post("/api/v1/session/password", Map.of("currentPassword", oneTime, "newPassword", STRONG)).status());
            int sessionsBefore = jdbc.queryForObject("select count(*) from identity_session where account_id = ?::uuid", Integer.class, id);

            pause.proceed();
            Response refused = overhauled.get(30, java.util.concurrent.TimeUnit.SECONDS);
            // The login that only knew the old password of the directory gets no session of the local account.
            assertEquals(401, refused.status(), refused.body());
            assertEquals("auth.invalid_credentials", refused.code());
            assertEquals(sessionsBefore, jdbc.queryForObject("select count(*) from identity_session where account_id = ?::uuid", Integer.class, id));
            // A login that begins now with the directory password is refused as well, and the chosen password works.
            assertEquals(401, login(browser(), uid, "over2-pass-1234").status());
            assertEquals(200, login(browser(), uid, STRONG).status());
        } finally {
            pause.proceed();
            pool.shutdownNow();
        }
    }

    // ---------------------------------------------------------------- secrets

    @Test
    void noSecretIsStoredOrLogged(CapturedOutput output) throws Exception {
        String uid = person("mira", "mira-pass-123", "Mira");
        assertEquals(200, login(browser(), uid, "mira-pass-123").status());
        assertEquals(401, login(browser(), uid, "mira-wrong-pass").status());
        admin.post("/api/v1/settings/ldap/test", Map.of("username", uid));
        StringBuilder stored = new StringBuilder();
        for (String table : List.of("identity_account", "identity_audit_event", "identity_ldap_setting", "identity_setting", "identity_login_throttle")) {
            jdbc.queryForList("select t::text from " + table + " t", String.class).forEach(stored::append);
        }
        for (String secret : List.of(SEARCH_SECRET, "mira-pass-123", "mira-wrong-pass")) {
            assertFalse(stored.toString().contains(secret), secret);
            assertFalse(output.getAll().contains(secret), secret);
        }
        UUID.fromString(accountOf(uid).id());
    }
}
