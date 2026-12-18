package taskmanager.operations.internal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.PlatformTransactionManager;
import taskmanager.AdministrationFixture;
import taskmanager.TestDatabase;
import taskmanager.files.FileStoreStatus;
import taskmanager.helpdesk.HelpdeskStatus;
import taskmanager.identity.account.AccountService;
import taskmanager.jobs.JobStatus;
import taskmanager.platform.AdministrationRight;
import taskmanager.platform.AdministrationRights;
import taskmanager.platform.CompanyContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * TASK-133 (DEC-163): the operating state through the real HTTP interface against a real PostgreSQL, and the levels of the
 * report with the other modules replaced by fixed answers. The monitoring endpoint belongs to no account; the page needs the
 * company right {@code operations.read}.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class OperationsStatusApiTest {
    private static final String DATABASE = freshDatabase();
    private static final String STRONG = "Correct-Horse-Battery-9";
    private static final String KEY = "monitoring-key-for-the-tests-0123456789-abcdef";
    private static final AtomicInteger COUNTER = new AtomicInteger();
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final Path STORE = store();
    private static final Instant NOW = Instant.parse("2026-12-18T10:00:00Z");

    private static String freshDatabase() {
        try {
            return TestDatabase.createEmptyDatabase();
        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }

    private static Path store() {
        try {
            return Files.createTempDirectory("taskmanager-operations-api");
        } catch (java.io.IOException e) {
            throw new IllegalStateException(e);
        }
    }

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> DATABASE);
        registry.add("spring.datasource.username", TestDatabase::username);
        registry.add("spring.datasource.password", TestDatabase::password);
        registry.add("taskmanager.files.directory", STORE::toString);
        registry.add("taskmanager.operations.monitoring-key", () -> KEY);
        registry.add("taskmanager.operations.version", () -> "1.2.3");
        registry.add("taskmanager.operations.revision", () -> "abc1234");
        registry.add("taskmanager.jobs.worker-enabled", () -> "false");
    }

    @Value("${local.server.port}") int port;
    @Autowired AccountService accounts;
    @Autowired JdbcTemplate jdbc;
    @Autowired JdbcClient jdbcClient;
    @Autowired CompanyContext companies;
    @Autowired PlatformTransactionManager transactions;
    @Autowired OperationsProperties properties;
    @Autowired MonitoringKey monitoringKey;
    @Autowired ObjectProvider<AdministrationRights> rights;

    @BeforeEach
    void clean() {
        jdbc.update("delete from operations_backup_report");
        jdbc.update("delete from job");
        jdbc.update("delete from job_worker");
    }

    // ---------------------------------------------------------------- a minimal browser

    record Response(int status, byte[] raw, Map<String, List<String>> headers) {
        String header(String name) {
            return headers.entrySet().stream().filter(e -> e.getKey().equalsIgnoreCase(name)).flatMap(e -> e.getValue().stream()).findFirst().orElse(null);
        }

        JsonNode json() {
            return JSON.readTree(new String(raw, StandardCharsets.UTF_8));
        }

        String code() {
            return json().get("code").asString();
        }

        String body() {
            return new String(raw, StandardCharsets.UTF_8);
        }
    }

    final class Browser {
        private final HttpClient http = HttpClient.newHttpClient();
        final Map<String, String> cookies = new LinkedHashMap<>();

        Response send(String method, String path, String authorization, byte[] body) {
            try {
                HttpRequest.Builder request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path));
                request.method(method, body == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofByteArray(body));
                if (body != null) {
                    request.header("Content-Type", "application/json");
                }
                if (authorization != null) {
                    request.header("Authorization", authorization);
                }
                if (!cookies.isEmpty()) {
                    List<String> pairs = new ArrayList<>();
                    cookies.forEach((name, value) -> pairs.add(name + "=" + value));
                    request.header("Cookie", String.join("; ", pairs));
                }
                String csrf = cookies.get("__Host-tm-csrf");
                if (csrf != null) {
                    request.header("X-CSRF-Token", csrf);
                }
                HttpResponse<byte[]> response = http.send(request.build(), HttpResponse.BodyHandlers.ofByteArray());
                for (String cookie : response.headers().allValues("set-cookie")) {
                    String pair = cookie.substring(0, cookie.indexOf(';') < 0 ? cookie.length() : cookie.indexOf(';'));
                    String name = pair.substring(0, pair.indexOf('='));
                    if (cookie.toLowerCase().contains("max-age=0")) {
                        cookies.remove(name);
                    } else {
                        cookies.put(name, pair.substring(pair.indexOf('=') + 1));
                    }
                }
                return new Response(response.statusCode(), response.body(), response.headers().map());
            } catch (java.io.IOException | InterruptedException e) {
                throw new IllegalStateException(e);
            }
        }

        Response get(String path) {
            return send("GET", path, null, null);
        }

        Response getWith(String path, String authorization) {
            return send("GET", path, authorization, null);
        }
    }

    private Browser anonymous() {
        Browser browser = new Browser();
        assertEquals(200, browser.get("/api/v1/session").status());
        return browser;
    }

    private Browser person(AdministrationRight... held) {
        var issued = accounts.create("test", "person-" + COUNTER.incrementAndGet(), null);
        AdministrationFixture.grant(jdbc, companies, transactions, issued.account().id(), held);
        Browser browser = anonymous();
        Response login = browser.send("POST", "/api/v1/session", null,
            JSON.writeValueAsBytes(Map.of("username", issued.account().username(), "password", issued.oneTimePassword())));
        assertEquals(200, login.status(), login.body());
        Response changed = browser.send("POST", "/api/v1/session/password", null,
            JSON.writeValueAsBytes(Map.of("currentPassword", issued.oneTimePassword(), "newPassword", STRONG)));
        assertEquals(200, changed.status(), changed.body());
        return browser;
    }

    private static void assertProblem(Response response, int status, String code) {
        assertEquals(status, response.status(), response.body());
        assertEquals("application/problem+json", response.header("Content-Type"));
        assertEquals(code, response.code());
    }

    private void backupAge(String point, long ageSeconds) {
        jdbc.update("delete from operations_backup_report");
        jdbc.update("insert into operations_backup_report (id, point, database_time, reported_at) values (1, ?, now() - make_interval(secs => ?), now())",
            point, (double) ageSeconds);
    }

    // ---------------------------------------------------------------- the page

    @Test
    void thePageNeedsALoginAndTheRightOperationsRead() {
        assertProblem(anonymous().get("/api/v1/operations/overview"), 401, "auth.required");
        for (AdministrationRight other : new AdministrationRight[] { AdministrationRight.JOBS_MANAGE, AdministrationRight.HELPDESK_MANAGE,
                AdministrationRight.ACCOUNTS_MANAGE, AdministrationRight.PERMISSIONS_MANAGE }) {
            assertProblem(person(other).get("/api/v1/operations/overview"), 403, "auth.forbidden");
        }
        assertProblem(person().get("/api/v1/operations/overview"), 403, "auth.forbidden");
        Response allowed = person(AdministrationRight.OPERATIONS_READ).get("/api/v1/operations/overview");
        assertEquals(200, allowed.status(), allowed.body());
        assertEquals("no-store", allowed.header("Cache-Control"));
    }

    @Test
    void theRightIsTheOnlyThingTheMonitoringKeyAndTheSessionDoNotShare() {
        Browser operator = person(AdministrationRight.OPERATIONS_READ);
        // A session with the right does not open the monitoring endpoint, and the key does not open the page.
        assertProblem(operator.get("/api/v1/operations/status"), 401, "operations.monitoring_key_invalid");
        assertProblem(anonymous().getWith("/api/v1/operations/overview", "Bearer " + KEY), 401, "auth.required");
    }

    @Test
    void thePageShowsVersionSchemaAndEverySectionWithTheMailboxesAndTheKeyHint() {
        Response response = person(AdministrationRight.OPERATIONS_READ).get("/api/v1/operations/overview");
        JsonNode body = response.json();
        assertEquals("1.2.3", body.get("version").asString());
        assertEquals("abc1234", body.get("revision").asString());
        assertEquals(jdbc.queryForObject("select version from flyway_schema_history where success order by installed_rank desc limit 1", String.class),
            body.get("schemaVersion").asString());
        assertEquals("ok", body.get("database").get("status").asString());
        assertEquals(90, body.get("fileStore").get("refuseFromPercent").asInt());
        assertEquals(70, body.get("fileStore").get("warningFromPercent").asInt());
        assertEquals(85, body.get("fileStore").get("criticalFromPercent").asInt());
        assertTrue(body.get("fileStore").get("readable").asBoolean());
        assertEquals("ok", body.get("jobs").get("status").asString());
        assertEquals("ok", body.get("mailReplies").get("status").asString());
        assertTrue(body.get("mailboxes").get("items").isArray(), "the page names the mailboxes");
        assertTrue(body.get("monitoringConfigured").asBoolean());
        // No backup point was reported yet: a warning, because such an installation is not protected.
        assertFalse(body.get("backup").get("reported").asBoolean());
        assertEquals("warning", body.get("backup").get("status").asString());
        assertEquals("warning", body.get("status").asString());
        assertFalse(response.body().contains(KEY), "the key never appears");
    }

    // ---------------------------------------------------------------- the monitoring endpoint

    @Test
    void theEndpointAnswersOnlyToTheKeyAndNeedsNoSessionAndNoAccount() {
        Browser nobody = anonymous();
        assertProblem(nobody.get("/api/v1/operations/status"), 401, "operations.monitoring_key_invalid");
        for (String wrong : new String[] { "Bearer ", "Bearer", "Bearer wrong", "Bearer " + KEY + "x", "Bearer " + KEY.substring(1), "Basic " + KEY,
                KEY, "Token " + KEY, "Bearer  ", "bearer" + KEY }) {
            assertProblem(nobody.getWith("/api/v1/operations/status", wrong), 401, "operations.monitoring_key_invalid");
        }
        for (String right : new String[] { "Bearer " + KEY, "bearer " + KEY, "BEARER " + KEY, "Bearer " + KEY + " " }) {
            Response answer = new Browser().getWith("/api/v1/operations/status", right);
            assertNotEquals(401, answer.status(), right);
            assertTrue(answer.status() == 200 || answer.status() == 503, answer.body());
        }
    }

    @Test
    void theEndpointShowsLevelsAndNumbersWithoutBusinessContentOrKeysAndAnswers503OnlyWhenCritical() {
        backupAge("20261218T094500Z", 600);
        Response ok = new Browser().getWith("/api/v1/operations/status", "Bearer " + KEY);
        JsonNode body = ok.json();
        // The backup point of this test is young, so the state follows the other sections only: nothing is critical here.
        assertEquals(200, ok.status(), ok.body());
        assertEquals("ok", body.get("status").asString());
        assertEquals("no-store", ok.header("Cache-Control"));
        assertEquals("20261218T094500Z", body.get("backup").get("point").asString());
        assertTrue(body.get("backup").get("ageSeconds").asLong() >= 600);
        assertNull(body.get("mailboxes").get("items"), "no label of a mailbox leaves the installation");
        assertNull(body.get("monitoringConfigured"));
        assertFalse(ok.body().contains(KEY));
        assertFalse(ok.body().contains(STORE.toString()), "no path");

        // From 45 minutes the state is critical and the answer is 503 with the same report.
        backupAge("20261218T090000Z", 46 * 60);
        Response critical = new Browser().getWith("/api/v1/operations/status", "Bearer " + KEY);
        assertEquals(503, critical.status(), critical.body());
        assertEquals("critical", critical.json().get("status").asString());
        assertEquals("critical", critical.json().get("backup").get("status").asString());
        // Between 30 and 45 minutes it is a warning and still 200.
        backupAge("20261218T092000Z", 35 * 60);
        Response warning = new Browser().getWith("/api/v1/operations/status", "Bearer " + KEY);
        assertEquals(200, warning.status(), warning.body());
        assertEquals("warning", warning.json().get("status").asString());
    }

    @Test
    void anythingButAReadOfExactlyThisPathStillNeedsASession() {
        Browser nobody = anonymous();
        // The filter lets exactly this path pass for GET and HEAD, never another path of the module and never a write.
        assertProblem(nobody.getWith("/api/v1/operations/overview", "Bearer " + KEY), 401, "auth.required");
        // A trailing slash reads like the path itself for the filter (it collapses empty segments), but no handler is mapped to it.
        assertProblem(nobody.getWith("/api/v1/operations/status/", "Bearer " + KEY), 404, "resource.not_found");
        for (String path : new String[] { "/api/v1/operations", "/api/v1/operations/statusx", "/api/v1/operations/status/x", "/api/v1/operations/jobs" }) {
            assertTrue(List.of(401, 404).contains(nobody.getWith(path, "Bearer " + KEY).status()), path);
        }
        for (String method : new String[] { "POST", "PUT", "DELETE", "PATCH" }) {
            Response written = nobody.send(method, "/api/v1/operations/status", "Bearer " + KEY, method.equals("DELETE") ? null : "{}".getBytes(StandardCharsets.UTF_8));
            assertTrue(written.status() == 401 || written.status() == 403, method + " " + written.status() + " " + written.body());
        }
        // An unrelated path is not opened by the key either.
        assertProblem(nobody.getWith("/api/v1/jobs/summary", "Bearer " + KEY), 401, "auth.required");
        assertProblem(nobody.getWith("/api/v1/session/x", "Bearer " + KEY), 401, "auth.required");
    }

    @Test
    void theKeyIsKeptOutOfEveryTextFormOfTheSettings() {
        assertTrue(monitoringKey.configured());
        assertFalse(properties.toString().contains(KEY), properties.toString());
        assertTrue(properties.toString().contains("monitoringKey=set"));
        assertFalse(new OperationsProperties("dev", "", "", java.time.Duration.ofMinutes(30), java.time.Duration.ofMinutes(45), java.time.Duration.ofMinutes(15))
            .toString().contains("set"));
        // A key that is too short, has a blank or a control character is refused at the start, and the message names no value.
        for (String bad : new String[] { "short", "x".repeat(31), "x".repeat(257), "x".repeat(20) + " " + "y".repeat(20), "x".repeat(40) + "\n", "x".repeat(40) + "ä" }) {
            var refused = assertThrows(IllegalArgumentException.class, () -> new OperationsProperties("dev", "", bad,
                java.time.Duration.ofMinutes(30), java.time.Duration.ofMinutes(45), java.time.Duration.ofMinutes(15)));
            assertFalse(refused.getMessage().contains(bad.strip()), refused.getMessage());
        }
        assertTrue(!new MonitoringKey(new OperationsProperties("dev", "", "", java.time.Duration.ofMinutes(30), java.time.Duration.ofMinutes(45),
            java.time.Duration.ofMinutes(15))).accepts("Bearer anything"), "without a key nothing is accepted");
    }

    // ---------------------------------------------------------------- the levels

    private FileStoreStatus files(boolean readable, int percent) {
        return () -> new FileStoreStatus.Capacity(readable, percent, percent * 10L, (100 - percent) * 10L, FileStoreStatus.REFUSE_FROM_PERCENT);
    }

    private JobStatus jobs(boolean backlog, long failedRecently) {
        return new JobStatus() {
            @Override
            public Snapshot snapshot() {
                return new Snapshot(2, 1, failedRecently, failedRecently, backlog ? 1200L : null, 1, backlog, NOW);
            }

            @Override
            public List<Failure> recentFailures(int limit) {
                return List.of();
            }
        };
    }

    private HelpdeskStatus helpdesk(long pending, long failed, long uncertain, List<HelpdeskStatus.Mailbox> mailboxes) {
        return new HelpdeskStatus() {
            @Override
            public Replies replies() {
                return new Replies(pending, failed, uncertain, null);
            }

            @Override
            public List<Mailbox> mailboxes() {
                return mailboxes;
            }
        };
    }

    private StatusService service(FileStoreStatus files, JobStatus jobs, HelpdeskStatus helpdesk, JdbcClient client) {
        return new StatusService(client, properties, monitoringKey, files, jobs, helpdesk, Clock.fixed(Instant.now(), ZoneOffset.UTC), rights);
    }

    private StatusService service(FileStoreStatus files, JobStatus jobs, HelpdeskStatus helpdesk) {
        return service(files, jobs, helpdesk, jdbcClient);
    }

    private HelpdeskStatus quiet() {
        return helpdesk(0, 0, 0, List.of());
    }

    @Test
    void theFileStoreIsWarningFrom70AndCriticalFrom85PercentOrWhenItCannotBeRead() {
        backupAge("20261218T094500Z", 60);
        for (int percent : new int[] { 0, 69 }) {
            assertEquals("ok", service(files(true, percent), jobs(false, 0), quiet()).diagnostics().fileStore().status(), "percent " + percent);
        }
        for (int percent : new int[] { 70, 84 }) {
            assertEquals("warning", service(files(true, percent), jobs(false, 0), quiet()).diagnostics().fileStore().status(), "percent " + percent);
        }
        for (int percent : new int[] { 85, 89, 90, 100 }) {
            assertEquals("critical", service(files(true, percent), jobs(false, 0), quiet()).diagnostics().fileStore().status(), "percent " + percent);
        }
        var unreadable = service(files(false, 100), jobs(false, 0), quiet()).diagnostics();
        assertEquals("critical", unreadable.fileStore().status());
        assertFalse(unreadable.fileStore().readable());
        // The overall level is the worst of all sections.
        assertEquals("critical", unreadable.status());
        assertEquals("warning", service(files(true, 75), jobs(false, 0), quiet()).diagnostics().status());
        assertEquals("ok", service(files(true, 10), jobs(false, 0), quiet()).diagnostics().status());
    }

    @Test
    void jobsRepliesAndMailboxesFollowTheirOwnRulesAndNeverTheOthers() {
        backupAge("20261218T094500Z", 60);
        assertEquals("critical", service(files(true, 10), jobs(true, 0), quiet()).diagnostics().jobs().status());
        assertEquals("warning", service(files(true, 10), jobs(false, 3), quiet()).diagnostics().jobs().status());
        assertEquals("ok", service(files(true, 10), jobs(false, 0), quiet()).diagnostics().jobs().status());
        // Failed jobs older than 24 hours are no news: the snapshot counts only the recent ones.
        assertEquals("ok", service(files(true, 10), jobs(false, 0), helpdesk(5, 0, 0, List.of())).diagnostics().mailReplies().status());
        assertEquals("warning", service(files(true, 10), jobs(false, 0), helpdesk(0, 1, 0, List.of())).diagnostics().mailReplies().status());
        assertEquals("warning", service(files(true, 10), jobs(false, 0), helpdesk(0, 0, 1, List.of())).diagnostics().mailReplies().status());

        Instant recent = Instant.now().minusSeconds(300);
        Instant old = Instant.now().minusSeconds(20 * 60);
        var fine = new HelpdeskStatus.Mailbox("Support", true, recent, recent, null);
        var late = new HelpdeskStatus.Mailbox("Spät", true, old, old, null);
        var never = new HelpdeskStatus.Mailbox("Neu", true, null, null, null);
        var failing = new HelpdeskStatus.Mailbox("Defekt", true, recent, recent, "helpdesk.imap_login_failed");
        var off = new HelpdeskStatus.Mailbox("Aus", false, null, null, null);
        assertEquals("ok", mailboxes(fine, off).status());
        for (var broken : List.of(late, never, failing)) {
            assertEquals("warning", mailboxes(fine, broken).status(), broken.name());
            assertEquals(1, mailboxes(fine, broken).stale());
        }
        assertEquals(3, mailboxes(fine, late, off).total());
        assertEquals(2, mailboxes(fine, late, off).enabled());
    }

    private StatusReport.MailboxesSection mailboxes(HelpdeskStatus.Mailbox... items) {
        return service(files(true, 10), jobs(false, 0), helpdesk(0, 0, 0, List.of(items))).named().mailboxes();
    }

    @Test
    void theBackupIsOkUpTo30WarningUpTo45AndCriticalAboveMinutesAndWarnsWithoutAReport() {
        var status = service(files(true, 10), jobs(false, 0), quiet());
        assertEquals("warning", status.diagnostics().backup().status());
        assertFalse(status.diagnostics().backup().reported());
        assertNull(status.diagnostics().backup().ageSeconds());
        for (long[] case_ : new long[][] { { 0, 0 }, { 1790, 0 }, { 1805, 1 }, { 2690, 1 }, { 2710, 2 }, { 7200, 2 } }) {
            backupAge("20261218T094500Z", case_[0]);
            String expected = new String[] { "ok", "warning", "critical" }[(int) case_[1]];
            var report = status.diagnostics();
            assertEquals(expected, report.backup().status(), "age " + case_[0]);
            assertTrue(report.backup().reported());
            assertEquals(1800, report.backup().warningAfterSeconds());
            assertEquals(2700, report.backup().criticalAfterSeconds());
            // Only the backup differs, so the overall level equals it.
            assertEquals(expected, report.status(), "overall at age " + case_[0]);
        }
    }

    @Test
    void theMonitoringAndDiagnosticsReportsNeverCarryALabelOfAMailboxAndThePageDoes() throws Exception {
        backupAge("20261218T094500Z", 60);
        var box = new HelpdeskStatus.Mailbox("Geheimes Postfach", true, Instant.now(), Instant.now(), null);
        var status = service(files(true, 10), jobs(false, 0), helpdesk(0, 0, 0, List.of(box)));
        String monitoring = JSON.writeValueAsString(status.monitoring());
        assertFalse(monitoring.contains("Geheimes Postfach"));
        assertFalse(monitoring.contains("items"));
        assertFalse(JSON.writeValueAsString(status.diagnostics()).contains("Geheimes Postfach"));
        assertFalse(JSON.writeValueAsString(status.diagnostics()).contains("items"));
        assertTrue(JSON.writeValueAsString(status.named()).contains("Geheimes Postfach"));
        assertEquals(1, status.monitoring().mailboxes().total());
    }

    @Test
    void anUnreachableDatabaseIsACriticalReportNotAnErrorAndNeitherAiNorGitCanLowerTheState() {
        var dead = JdbcClient.create(new DriverManagerDataSource("jdbc:postgresql://127.0.0.1:1/none", "x", "x"));
        var report = service(files(true, 10), jobs(false, 0), quiet(), dead).monitoring();
        assertEquals("critical", report.status());
        assertEquals("critical", report.database().status());
        assertNull(report.jobs());
        assertNull(report.backup());
        assertNull(report.schemaVersion());
        assertNotNull(report.fileStore(), "the volume does not need the database");
        assertEquals("1.2.3", report.version());
        // The sections of the report are exactly the ones named; none of them belongs to AI or Git.
        var names = new java.util.TreeSet<String>();
        JSON.valueToTree(service(files(true, 10), jobs(false, 0), quiet()).monitoring()).propertyNames().forEach(names::add);
        assertEquals(java.util.Set.of("backup", "checkedAt", "database", "fileStore", "jobs", "mailReplies", "mailboxes", "revision", "schemaVersion", "status", "version"), names);
    }

    // ---------------------------------------------------------------- the report of the backup service

    @Test
    void theBackupServiceReportsThroughTheFunctionAndNeverMovesTheReportBack() {
        jdbc.queryForList("select operations_backup_report('20261218T100000Z', now() - interval '10 minutes')");
        assertEquals("20261218T100000Z", jdbc.queryForObject("select point from operations_backup_report", String.class));
        // An older report does not replace a newer one, whatever its name says.
        jdbc.queryForList("select operations_backup_report('20261218T090000Z', now() - interval '2 hours')");
        assertEquals("20261218T100000Z", jdbc.queryForObject("select point from operations_backup_report", String.class));
        // A newer one does.
        jdbc.queryForList("select operations_backup_report('20261218T101500Z', now() - interval '1 minute')");
        assertEquals("20261218T101500Z", jdbc.queryForObject("select point from operations_backup_report", String.class));
        assertEquals(1, jdbc.queryForObject("select count(*) from operations_backup_report", Integer.class));
        // Refused: a name of another form and a time in the future (a wrong clock must not make an old point look young).
        for (String refused : List.of("select operations_backup_report('point', now())", "select operations_backup_report('20261218T10000Z', now())",
                "select operations_backup_report('20261218T100000Z; drop table job', now())", "select operations_backup_report(null, now())",
                "select operations_backup_report('20261218T120000Z', null)", "select operations_backup_report('20261218T120000Z', now() + interval '1 hour')")) {
            assertThrows(org.springframework.dao.DataAccessException.class, () -> jdbc.queryForList(refused), refused);
        }
        assertEquals("20261218T101500Z", jdbc.queryForObject("select point from operations_backup_report", String.class));
        // The table accepts only its one row and only names of that form.
        assertThrows(org.springframework.dao.DataAccessException.class,
            () -> jdbc.update("insert into operations_backup_report (id, point, database_time, reported_at) values (2, '20261218T101500Z', now(), now())"));
        assertThrows(org.springframework.dao.DataAccessException.class,
            () -> jdbc.update("update operations_backup_report set point = 'x'"));
    }

    @Test
    void theMigrationFunctionIsASecurityDefinerThatPinsItsSearchPath() {
        assertEquals(List.of("true|{\"search_path=pg_catalog, public\"}"), jdbc.queryForList(
            "select prosecdef || '|' || proconfig::text from pg_proc where proname = 'operations_backup_report'", String.class));
    }
}
