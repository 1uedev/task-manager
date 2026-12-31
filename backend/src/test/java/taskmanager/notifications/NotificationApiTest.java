package taskmanager.notifications;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.icegreen.greenmail.util.GreenMail;
import com.icegreen.greenmail.util.ServerSetupTest;
import jakarta.mail.internet.MimeMessage;
import java.io.IOException;
import java.net.ServerSocket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import taskmanager.AdministrationFixture;
import taskmanager.TestDatabase;
import taskmanager.helpdesk.CustomerAnswered;
import taskmanager.helpdesk.ScriptedSmtp;
import taskmanager.identity.account.AccountService;
import taskmanager.jobs.JobExecution;
import taskmanager.jobs.JobFailure;
import taskmanager.jobs.JobHandler;
import taskmanager.jobs.RecurringTask;
import taskmanager.platform.AdministrationRight;
import taskmanager.platform.CompanyContext;
import taskmanager.sla.internal.SlaWatch;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * TASK-194 and DEC-208: the mail notifications of stage 1 through the real HTTP interface, the real permissions, projects, tickets,
 * helpdesk, SLA and jobs modules, a real PostgreSQL and a real SMTP server in the test process (GreenMail, or a scripted one for the
 * failures). The send jobs are run directly instead of by the executor, so each test decides when and how often a job runs. Business
 * rights are granted in the tables; the mail addresses of the persons are set there too, except in the test of the account endpoint.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class NotificationApiTest {
    private static final String DATABASE = freshDatabase();
    private static final Path STORE = newStore();
    private static final String KEY = Base64.getEncoder().encodeToString("0123456789abcdef0123456789abcdef".getBytes(StandardCharsets.US_ASCII));
    private static final String STRONG = "Correct-Horse-Battery-9";
    private static final AtomicInteger COUNTER = new AtomicInteger();
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final GreenMail MAIL = startMailServer();
    private static final ExecutorService POOL = Executors.newCachedThreadPool();

    private static String freshDatabase() {
        try {
            return TestDatabase.createEmptyDatabase();
        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }

    private static Path newStore() {
        try {
            return Files.createTempDirectory("taskmanager-notifications-api");
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private static GreenMail startMailServer() {
        GreenMail server = new GreenMail(new com.icegreen.greenmail.util.ServerSetup[] {ServerSetupTest.SMTP.dynamicPort()});
        server.start();
        return server;
    }

    @DynamicPropertySource
    static void settings(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> DATABASE);
        registry.add("spring.datasource.username", TestDatabase::username);
        registry.add("spring.datasource.password", TestDatabase::password);
        registry.add("taskmanager.files.directory", STORE::toString);
        registry.add("taskmanager.helpdesk.secret-key", () -> KEY);
        registry.add("taskmanager.helpdesk.timeout", () -> "5s");
        registry.add("taskmanager.helpdesk.smtp-timeout", () -> "20s");
    }

    @AfterAll
    static void stop() {
        MAIL.stop();
        POOL.shutdownNow();
    }

    @Value("${local.server.port}") int port;
    @Autowired AccountService accounts;
    @Autowired JdbcTemplate jdbc;
    @Autowired CompanyContext companies;
    @Autowired PlatformTransactionManager transactions;
    @Autowired ApplicationEventPublisher events;
    @Autowired taskmanager.permissions.Permissions permissions;
    @Autowired taskmanager.projects.ProjectAccess projects;
    @Autowired taskmanager.identity.AccountMails accountMails;
    @Autowired org.springframework.context.ApplicationContext context;

    // ---------------------------------------------------------------- a minimal browser

    record Response(int status, String body, String etag, String retryAfter) {
        JsonNode json() {
            return JSON.readTree(body);
        }

        String code() {
            return json().get("code").asString();
        }
    }

    final class Browser {
        private final HttpClient http = HttpClient.newHttpClient();
        final Map<String, String> cookies = new LinkedHashMap<>();
        UUID id;
        String username;

        Response send(String method, String path, Object body, String ifMatch) {
            try {
                HttpRequest.Builder request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path));
                if (body != null) {
                    request.header("Content-Type", "application/json");
                }
                request.method(method, body == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofByteArray(JSON.writeValueAsBytes(body)));
                if (ifMatch != null) {
                    request.header("If-Match", ifMatch);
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
                HttpResponse<String> response = http.send(request.build(), HttpResponse.BodyHandlers.ofString());
                for (String cookie : response.headers().allValues("set-cookie")) {
                    String pair = cookie.substring(0, cookie.indexOf(';') < 0 ? cookie.length() : cookie.indexOf(';'));
                    String name = pair.substring(0, pair.indexOf('='));
                    if (cookie.toLowerCase().contains("max-age=0")) {
                        cookies.remove(name);
                    } else {
                        cookies.put(name, pair.substring(pair.indexOf('=') + 1));
                    }
                }
                return new Response(response.statusCode(), response.body(), response.headers().firstValue("ETag").orElse(null),
                    response.headers().firstValue("Retry-After").orElse(null));
            } catch (IOException | InterruptedException e) {
                throw new IllegalStateException(e);
            }
        }

        Response get(String path) {
            return send("GET", path, null, null);
        }
    }

    private Browser person(AdministrationRight... rights) {
        var issued = accounts.create("test", "notify-" + COUNTER.incrementAndGet(), null);
        if (rights.length > 0) {
            AdministrationFixture.grant(jdbc, companies, transactions, issued.account().id(), rights);
        }
        Browser browser = new Browser();
        assertEquals(200, browser.get("/api/v1/session").status());
        Response login = browser.send("POST", "/api/v1/session",
            Map.of("username", issued.account().username(), "password", issued.oneTimePassword()), null);
        assertEquals(200, login.status(), login.body());
        Response changed = browser.send("POST", "/api/v1/session/password",
            Map.of("currentPassword", issued.oneTimePassword(), "newPassword", STRONG), null);
        assertEquals(200, changed.status(), changed.body());
        browser.id = issued.account().id();
        browser.username = issued.account().username();
        return browser;
    }

    /** Grants actions and field rules of the resource type {@code ticket} in a group of its own, for one project. */
    private void grant(UUID account, UUID project, String... rules) {
        new TransactionTemplate(transactions).executeWithoutResult(status -> {
            UUID companyId = companies.find().orElseGet(companies::create);
            jdbc.update("insert into permissions_revision(company_id) values (?) on conflict do nothing", companyId);
            UUID group = UUID.randomUUID();
            jdbc.update("insert into permissions_group(company_id, id, name) values (?, ?, ?)", companyId, group, "fixture-" + group);
            for (String rule : rules) {
                if (!rule.contains(":")) {
                    jdbc.update("insert into permissions_action(company_id, group_id, project_id, action_key) values (?, ?, ?, ?)",
                        companyId, group, project, rule);
                    continue;
                }
                String[] parts = rule.split(":");
                List<String> fields = parts[1].equals("*")
                    ? List.of("title", "description", "type", "status", "assignee", "customer", "contact", "mail", "priority")
                    : List.of(parts[1]);
                for (String field : fields) {
                    jdbc.update("""
                            insert into permissions_field(company_id, group_id, project_id, resource_type, field_key, operation, effect)
                            values (?, ?, ?, 'ticket', ?, ?, 'ALLOW')
                            """, companyId, group, project, field, parts[0]);
                }
            }
            jdbc.update("insert into permissions_membership(company_id, group_id, user_id) values (?, ?, ?)", companyId, group, account);
            jdbc.update("update permissions_revision set revision = revision + 1 where company_id = ?", companyId);
        });
    }

    /** Takes every group of the account away, so it holds no right any more. */
    private void revoke(UUID account) {
        new TransactionTemplate(transactions).executeWithoutResult(status -> {
            jdbc.update("delete from permissions_membership where user_id = ?", account);
            jdbc.update("update permissions_revision set revision = revision + 1");
        });
    }

    /** A group of the rights administration without rights, with the given members. */
    private UUID group(UUID... members) {
        UUID group = UUID.randomUUID();
        new TransactionTemplate(transactions).executeWithoutResult(status -> {
            UUID companyId = companies.find().orElseGet(companies::create);
            jdbc.update("insert into permissions_revision(company_id) values (?) on conflict do nothing", companyId);
            jdbc.update("insert into permissions_group(company_id, id, name) values (?, ?, ?)", companyId, group, "Leitstand " + COUNTER.incrementAndGet());
            for (UUID member : members) {
                jdbc.update("insert into permissions_membership(company_id, group_id, user_id) values (?, ?, ?)", companyId, group, member);
            }
            jdbc.update("update permissions_revision set revision = revision + 1 where company_id = ?", companyId);
        });
        return group;
    }

    // ---------------------------------------------------------------- fixtures

    /** A project with an administration, an agent who creates and changes tickets, a customer, a calendar and a mailbox that can send. */
    private record Setup(UUID project, Browser admin, Browser agent, UUID customer, UUID calendar, UUID mailbox, String key) {
    }

    private static Map<String, Object> statuses() {
        Map<String, Object> configuration = new LinkedHashMap<>();
        configuration.put("ticketTypes", List.of(Map.of("key", "task", "name", "Aufgabe")));
        configuration.put("statuses", List.of(Map.of("key", "new", "name", "Neu", "category", "open"),
            Map.of("key", "done", "name", "Gelöst", "category", "done", "sla", "resolved")));
        configuration.put("initialStatus", "new");
        configuration.put("transitions", List.of(Map.of("from", "new", "to", "done"), Map.of("from", "done", "to", "new")));
        configuration.put("fields", List.of(Map.of("key", "title", "required", true), Map.of("key", "description", "required", false),
            Map.of("key", "type", "required", true), Map.of("key", "status", "required", true), Map.of("key", "assignee", "required", false)));
        return configuration;
    }

    private static Map<String, Object> aroundTheClock(String name) {
        List<Map<String, Object>> week = new ArrayList<>();
        for (int day = 1; day <= 7; day++) {
            week.add(Map.of("day", day, "hours", List.of(Map.of("from", "00:00", "to", "24:00"))));
        }
        return Map.of("name", name, "timeZone", "Europe/Berlin", "week", week, "exceptions", List.of());
    }

    private Setup setup() {
        int n = COUNTER.incrementAndGet();
        // The settings belong to the company, and all tests share one: each test starts from the defaults.
        jdbc.update("delete from notifications_setting");
        jdbc.update("delete from notifications_audit_event");
        Browser admin = person(AdministrationRight.NOTIFICATIONS_MANAGE, AdministrationRight.HELPDESK_MANAGE, AdministrationRight.PROJECTS_MANAGE,
            AdministrationRight.SLA_MANAGE, AdministrationRight.ACCOUNTS_MANAGE, AdministrationRight.APPEARANCE_MANAGE);
        Browser agent = person();
        Response created = admin.send("POST", "/api/v1/projects", Map.of("key", "NT" + n, "name", "Benachrichtigung " + n), null);
        assertEquals(201, created.status(), created.body());
        UUID project = UUID.fromString(created.json().get("id").asString());
        Response added = admin.send("PUT", "/api/v1/projects/" + project + "/members/" + agent.id, null, created.etag());
        assertEquals(200, added.status(), added.body());
        Response configured = admin.send("PUT", "/api/v1/projects/" + project + "/configuration", statuses(), added.etag());
        assertEquals(200, configured.status(), configured.body());
        grant(agent.id, project, "ticket.read", "ticket.create", "ticket.edit", "READ:*", "WRITE:*");
        Response customer = admin.send("POST", "/api/v1/helpdesk/customers", Map.of("name", "Nordwerk " + n, "projects", List.of(project)), null);
        assertEquals(201, customer.status(), customer.body());
        Response calendar = admin.send("POST", "/api/v1/sla/calendars", aroundTheClock("Rund um die Uhr " + n), null);
        assertEquals(201, calendar.status(), calendar.body());
        Map<String, Object> mailbox = new LinkedHashMap<>();
        mailbox.put("name", "Benachrichtigung " + n);
        mailbox.put("projectId", project);
        mailbox.put("ticketType", "task");
        mailbox.put("imapHost", "127.0.0.1");
        mailbox.put("imapPort", 143);
        mailbox.put("imapSecurity", "none");
        mailbox.put("username", "nt" + n);
        mailbox.put("password", "Mailbox-Secret-4711");
        mailbox.put("folder", "INBOX");
        Response box = admin.send("POST", "/api/v1/helpdesk/mailboxes", mailbox, null);
        assertEquals(201, box.status(), box.body());
        UUID mailboxId = UUID.fromString(box.json().get("id").asString());
        MAIL.setUser("nt" + n + "@firma.example", "nt" + n, "Mailbox-Secret-4711");
        smtp(mailboxId, "nt" + n + "@firma.example", MAIL.getSmtp().getPort());
        return new Setup(project, admin, agent, UUID.fromString(customer.json().get("id").asString()),
            UUID.fromString(calendar.json().get("id").asString()), mailboxId, "NT" + n);
    }

    private void smtp(UUID mailbox, String address, int smtpPort) {
        jdbc.update("update helpdesk_mailbox set smtp_host = '127.0.0.1', smtp_port = ?, smtp_security = 'none', address = ? where id = ?",
            smtpPort, address, mailbox);
    }

    /** A project member who can read tickets (all fields unless {@code fields} names others) and has a mail address. */
    private Browser reader(Setup setup, String... rules) {
        Browser reader = person();
        Response project = setup.admin().get("/api/v1/projects/" + setup.project());
        Response added = setup.admin().send("PUT", "/api/v1/projects/" + setup.project() + "/members/" + reader.id, null, project.etag());
        assertEquals(200, added.status(), added.body());
        grant(reader.id, setup.project(), rules.length == 0 ? new String[] {"ticket.read", "READ:*"} : rules);
        address(reader);
        return reader;
    }

    private String address(Browser person) {
        String address = person.username + "@firma.example";
        jdbc.update("update identity_account set email = ? where id = ?", address, person.id);
        return address;
    }

    /** Switches the kinds on and chooses the mailbox of the setup as sender. */
    private void enable(Setup setup, boolean assignment, boolean answer, boolean escalation, String language) {
        Response current = setup.admin().get("/api/v1/notifications/settings");
        assertEquals(200, current.status(), current.body());
        Response saved = setup.admin().send("PUT", "/api/v1/notifications/settings", Map.of("mailboxId", setup.mailbox(), "language", language,
            "assignment", assignment, "answer", answer, "escalation", escalation), current.etag());
        assertEquals(200, saved.status(), saved.body());
    }

    private long ticket(Setup setup, UUID assignee) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("type", "task");
        body.put("title", "Drucker im Lager defekt");
        if (assignee != null) {
            body.put("assignee", assignee);
        }
        Response created = setup.agent().send("POST", "/api/v1/projects/" + setup.project() + "/tickets", body, null);
        assertEquals(201, created.status(), created.body());
        return created.json().get("number").asLong();
    }

    private Response assign(Setup setup, long number, UUID assignee) {
        String path = "/api/v1/projects/" + setup.project() + "/tickets/" + number;
        Response current = setup.agent().get(path);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("assignee", assignee);
        return setup.agent().send("PATCH", path, body, current.etag());
    }

    private UUID ticketId(Setup setup, long number) {
        return jdbc.queryForObject("select id from ticket where project_id = ? and number = ?", UUID.class, setup.project(), number);
    }

    private List<Map<String, Object>> items(UUID ticket) {
        return jdbc.queryForList("select * from notifications_item where ticket_id = ? order by seq", ticket);
    }

    private Map<String, Object> itemFor(UUID ticket, UUID recipient) {
        List<Map<String, Object>> found = items(ticket).stream().filter(row -> row.get("recipient_id").equals(recipient)).toList();
        assertEquals(1, found.size(), found.toString());
        return found.get(0);
    }

    private JobHandler handler() {
        return context.getBeansOfType(JobHandler.class).values().stream().filter(h -> h.kind().equals("notifications.send")).findFirst().orElseThrow();
    }

    /** Runs the job of the notification as the executor would, in the given attempt of the last four. */
    private RuntimeException run(Object item, int attempt) {
        UUID id = (UUID) item;
        Map<String, Object> job = jdbc.queryForMap("select j.id, j.company_id, j.max_attempts from job j join notifications_item i on i.job_id = j.id where i.id = ?", id);
        try {
            handler().handle(new JobExecution((UUID) job.get("id"), (UUID) job.get("company_id"), "notifications.send", Map.of("item", id.toString()),
                attempt, (Integer) job.get("max_attempts"), attempt > 1));
            return null;
        } catch (RuntimeException failure) {
            return failure;
        } catch (Exception unexpected) {
            throw new AssertionError(unexpected);
        }
    }

    private String state(Object item) {
        return jdbc.queryForObject("select state from notifications_item where id = ?", String.class, item);
    }

    private String reason(Object item) {
        return jdbc.queryForObject("select reason from notifications_item where id = ?", String.class, item);
    }

    private List<MimeMessage> receivedBy(String address) {
        List<MimeMessage> result = new ArrayList<>();
        for (MimeMessage message : MAIL.getReceivedMessages()) {
            try {
                if (message.getAllRecipients() != null && java.util.Arrays.stream(message.getAllRecipients())
                        .anyMatch(a -> ((jakarta.mail.internet.InternetAddress) a).getAddress().equalsIgnoreCase(address))) {
                    result.add(message);
                }
            } catch (jakarta.mail.MessagingException unreadable) {
                throw new AssertionError(unreadable);
            }
        }
        return result;
    }

    private static String subject(MimeMessage message) {
        try {
            return message.getSubject();
        } catch (jakarta.mail.MessagingException unreadable) {
            throw new AssertionError(unreadable);
        }
    }

    /** The decoded text of the mail. */
    private static String body(MimeMessage message) {
        try {
            return String.valueOf(message.getContent());
        } catch (IOException | jakarta.mail.MessagingException unreadable) {
            throw new AssertionError(unreadable);
        }
    }

    private void publish(Object event) {
        new TransactionTemplate(transactions).executeWithoutResult(status -> events.publishEvent(event));
    }

    private UUID company() {
        return companies.find().orElseThrow();
    }

    // ---------------------------------------------------------------- settings and the list

    @Test
    void theSettingsNeedTheRightAVersionAndAUsableSender() {
        Setup setup = setup();
        Browser nobody = person();
        assertEquals(403, nobody.get("/api/v1/notifications/settings").status());
        assertEquals(403, nobody.get("/api/v1/notifications/items").status());
        assertEquals(403, nobody.send("PUT", "/api/v1/notifications/settings", Map.of("language", "de", "assignment", false, "answer", false, "escalation", false), "\"0\"").status());

        Response first = setup.admin().get("/api/v1/notifications/settings");
        assertEquals(200, first.status(), first.body());
        assertEquals("\"0\"", first.etag());
        assertTrue(first.json().get("mailboxId").isNull());
        assertEquals("de", first.json().get("language").asString());
        assertFalse(first.json().get("assignment").asBoolean() || first.json().get("answer").asBoolean() || first.json().get("escalation").asBoolean());
        assertTrue(first.body().contains(setup.mailbox().toString()), "the mailbox that can send is offered");

        Map<String, Object> on = Map.of("language", "de", "assignment", true, "answer", false, "escalation", false);
        assertEquals(428, setup.admin().send("PUT", "/api/v1/notifications/settings", on, null).status());
        assertEquals("notifications.precondition_required", setup.admin().send("PUT", "/api/v1/notifications/settings", on, null).code());
        assertEquals("notifications.version_conflict", setup.admin().send("PUT", "/api/v1/notifications/settings", on, "\"7\"").code());
        assertEquals("notifications.version_conflict", setup.admin().send("PUT", "/api/v1/notifications/settings", on, "7").code());
        Response needSender = setup.admin().send("PUT", "/api/v1/notifications/settings", on, first.etag());
        assertEquals(400, needSender.status());
        assertEquals("notifications.sender_required", needSender.code(), "a switch can only be turned on with a sender");
        Map<String, Object> unknown = new LinkedHashMap<>(on);
        unknown.put("mailboxId", UUID.randomUUID());
        assertEquals("notifications.sender_invalid", setup.admin().send("PUT", "/api/v1/notifications/settings", unknown, first.etag()).code());
        Map<String, Object> french = new LinkedHashMap<>(on);
        french.put("mailboxId", setup.mailbox());
        french.put("language", "fr");
        assertEquals("notifications.language_invalid", setup.admin().send("PUT", "/api/v1/notifications/settings", french, first.etag()).code());
        Map<String, Object> missing = new LinkedHashMap<>();
        missing.put("mailboxId", setup.mailbox());
        missing.put("language", "de");
        assertEquals("notifications.switch_missing", setup.admin().send("PUT", "/api/v1/notifications/settings", missing, first.etag()).code());
        assertEquals(0, jdbc.queryForObject("select count(*) from notifications_audit_event", Integer.class), "nothing refused was audited");

        Map<String, Object> good = new LinkedHashMap<>(on);
        good.put("mailboxId", setup.mailbox());
        Response saved = setup.admin().send("PUT", "/api/v1/notifications/settings", good, first.etag());
        assertEquals(200, saved.status(), saved.body());
        assertEquals("\"1\"", saved.etag());
        assertTrue(saved.json().get("senderUsable").asBoolean());
        assertEquals(List.of("notifications.assignment_on", "notifications.sender_chosen"), jdbc.queryForList(
            "select event from notifications_audit_event order by event", String.class));
        // The same settings again change nothing: no new version, no new entry.
        Response same = setup.admin().send("PUT", "/api/v1/notifications/settings", good, saved.etag());
        assertEquals("\"1\"", same.etag());
        assertEquals(2, jdbc.queryForObject("select count(*) from notifications_audit_event", Integer.class));
        // A mailbox that stops sending is no longer usable and cannot be chosen again.
        jdbc.update("update helpdesk_mailbox set smtp_host = null where id = ?", setup.mailbox());
        Response unusable = setup.admin().get("/api/v1/notifications/settings");
        assertFalse(unusable.json().get("senderUsable").asBoolean());
        assertEquals("notifications.sender_invalid", setup.admin().send("PUT", "/api/v1/notifications/settings", good, unusable.etag()).code());
        assertEquals("notifications.limit_invalid", setup.admin().get("/api/v1/notifications/items?limit=0").code());
        assertEquals("notifications.limit_invalid", setup.admin().get("/api/v1/notifications/items?limit=101").code());
        assertEquals(200, setup.admin().get("/api/v1/notifications/items?limit=100").status());
    }

    @Test
    void aSettingsLockNotGrantedInTimeAnswersRetryableBusyAndChangesNothing() throws Exception {
        Setup setup = setup();
        UUID company = company();
        CountDownLatch locked = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        try (ExecutorService pool = Executors.newVirtualThreadPerTaskExecutor()) {
            // Holds the settings row like a long running change; the driver reports the timeout as SQLSTATE 55P03.
            Future<?> holder = pool.submit(() -> new TransactionTemplate(transactions).executeWithoutResult(status -> {
                jdbc.update("insert into notifications_setting (company_id, version, updated_at) values (?, 0, now()) on conflict (company_id) do nothing", company);
                jdbc.queryForList("select version from notifications_setting where company_id = ? for update", Long.class, company);
                locked.countDown();
                try {
                    assertTrue(release.await(30, TimeUnit.SECONDS));
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                }
            }));
            try {
                assertTrue(locked.await(15, TimeUnit.SECONDS));
                Response busy = setup.admin().send("PUT", "/api/v1/notifications/settings",
                    Map.of("language", "en", "assignment", false, "answer", false, "escalation", false), "\"0\"");
                assertEquals(503, busy.status(), busy.body());
                assertEquals("notifications.busy", busy.code());
                assertEquals("1", busy.retryAfter());
            } finally {
                release.countDown();
                holder.get(15, TimeUnit.SECONDS);
            }
        }
        Response after = setup.admin().get("/api/v1/notifications/settings");
        assertEquals("de", after.json().get("language").asString(), "nothing was stored");
        assertEquals("\"0\"", after.etag());
    }

    @Test
    void theAddressOfAnAccountIsCleanedKeptByTheAccountAdministrationAndNeverAudited() {
        Setup setup = setup();
        // Other tests of this class change addresses too: the audit is counted from here.
        int changedBefore = jdbc.queryForObject("select count(*) from identity_audit_event where event = 'account.email_changed'", Integer.class);
        int removedBefore = jdbc.queryForObject("select count(*) from identity_audit_event where event = 'account.email_removed'", Integer.class);
        Browser person = person();
        Browser nobody = person();
        String path = "/api/v1/accounts/" + person.id + "/email";
        assertEquals(403, nobody.send("PUT", path, Map.of("email", "x@firma.example"), null).status());
        Response set = setup.admin().send("PUT", path, Map.of("email", "  Lea.Lang@Firma.Example "), null);
        assertEquals(200, set.status(), set.body());
        assertEquals("lea.lang@firma.example", set.json().get("email").asString());
        assertEquals("lea.lang@firma.example", jdbc.queryForObject("select email from identity_account where id = ?", String.class, person.id));
        for (String bad : List.of("kein-at", "a b@firma.example", "a@@firma.example", "<a@firma.example>", "a@firma.example, b@firma.example",
                "\"a\"@firma.example", "a@firma.example\r\nBcc: x@firma.example")) {
            Response refused = setup.admin().send("PUT", path, Map.of("email", bad), null);
            assertEquals(400, refused.status(), bad);
            assertEquals(List.of("email.invalid"), JSON.convertValue(refused.json().get("violations"), List.class), bad);
        }
        Response tooLong = setup.admin().send("PUT", path, Map.of("email", "a".repeat(60) + "@" + ("b".repeat(60) + ".").repeat(4) + "example"), null);
        assertEquals(400, tooLong.status());
        assertEquals("lea.lang@firma.example", jdbc.queryForObject("select email from identity_account where id = ?", String.class, person.id),
            "a refused address changes nothing");
        // The address list of the accounts shows it; the audit names the change but never the address.
        assertEquals("lea.lang@firma.example", findAccount(setup.admin(), person.id).get("email").asString());
        assertEquals(changedBefore + 1, jdbc.queryForObject("select count(*) from identity_audit_event where event = 'account.email_changed'", Integer.class));
        assertEquals(0, jdbc.queryForObject("select count(*) from identity_audit_event where coalesce(detail, '') like '%firma.example%'", Integer.class));
        // The same address again writes nothing; an empty value removes it.
        assertEquals(200, setup.admin().send("PUT", path, Map.of("email", "lea.lang@firma.example"), null).status());
        assertEquals(changedBefore + 1, jdbc.queryForObject("select count(*) from identity_audit_event where event = 'account.email_changed'", Integer.class));
        Response removed = setup.admin().send("PUT", path, java.util.Collections.singletonMap("email", null), null);
        assertTrue(removed.json().get("email").isNull(), removed.body());
        assertEquals(removedBefore + 1, jdbc.queryForObject("select count(*) from identity_audit_event where event = 'account.email_removed'", Integer.class));
        assertEquals(404, setup.admin().send("PUT", "/api/v1/accounts/" + UUID.randomUUID() + "/email", Map.of("email", "x@firma.example"), null).status());
    }

    private JsonNode findAccount(Browser admin, UUID id) {
        for (JsonNode account : admin.get("/api/v1/accounts").json()) {
            if (account.get("id").asString().equals(id.toString())) {
                return account;
            }
        }
        throw new AssertionError("account not listed");
    }

    // ---------------------------------------------------------------- assignment

    @Test
    void anAssignmentSendsExactlyOneMailToTheNewAssigneeWithTheRightsOfThatPerson() {
        Setup setup = setup();
        Browser lea = reader(setup);
        String address = address(lea);
        enable(setup, true, false, false, "de");

        long number = ticket(setup, lea.id);
        UUID ticket = ticketId(setup, number);
        Map<String, Object> item = itemFor(ticket, lea.id);
        assertEquals("pending", item.get("state"));
        assertEquals("assignment", item.get("kind"));
        assertEquals(1, jdbc.queryForObject("select count(*) from job where kind = 'notifications.send' and payload->>'item' = ?", Integer.class,
            item.get("id").toString()), "one job in the transaction of the change");

        assertNull(run(item.get("id"), 1));
        assertEquals("sent", state(item.get("id")));
        List<MimeMessage> received = receivedBy(address);
        assertEquals(1, received.size());
        String text = body(received.get(0));
        assertTrue(subject(received.get(0)).contains(setup.key() + "-" + number), subject(received.get(0)));
        assertTrue(text.contains("Drucker im Lager defekt"), "the reader of the title gets it: " + text);
        assertFalse(text.contains("http"), "no link without the address of the application");

        // Running the job again, by a retry of the administration or the executor, sends nothing more.
        assertNull(run(item.get("id"), 2));
        assertEquals(1, receivedBy(address).size());
        // Saving the ticket again without a new assignee stores nothing new.
        assertEquals(200, assign(setup, number, lea.id).status());
        assertEquals(1, items(ticket).size());
    }

    @Test
    void theMailNamesTheTitleOnlyForAReaderOfTheTitleAndFollowsTheLanguageAndTheAddress() {
        Setup setup = setup();
        Browser noTitle = reader(setup, "ticket.read", "READ:status", "READ:assignee");
        String address = address(noTitle);
        enable(setup, true, false, false, "en");
        long number = ticket(setup, noTitle.id);
        Map<String, Object> item = itemFor(ticketId(setup, number), noTitle.id);
        assertNull(run(item.get("id"), 1));
        MimeMessage mail = receivedBy(address).get(0);
        String text = body(mail);
        assertFalse(text.contains("Drucker"), "without the read rule for the title it stays out: " + text);
        assertTrue(subject(mail).contains("was assigned to you"), subject(mail));
        assertTrue(text.contains("Hello"), text);
        assertFalse(subject(mail).contains("\n") || subject(mail).contains("\r"));
    }

    @Test
    void theAddressOfTheApplicationMakesTheLinkOfTheTicket() {
        Setup setup = setup();
        Browser lea = reader(setup);
        String address = address(lea);
        enable(setup, true, false, false, "de");
        Response template = setup.admin().get("/api/v1/appearance/mail-template");
        assertEquals(200, template.status(), template.body());
        Map<String, Object> change = new LinkedHashMap<>();
        change.put("applicationUrl", "https://tasks.firma.example/");
        for (String language : List.of("de", "en")) {
            JsonNode stored = template.json().get(language);
            change.put(language, Map.of("greeting", stored.get("greeting").asString(), "signature", stored.get("signature").asString(),
                "footer", stored.get("footer").asString()));
        }
        Response saved = setup.admin().send("PUT", "/api/v1/appearance/mail-template", change, template.etag());
        assertEquals(200, saved.status(), saved.body());
        try {
            long number = ticket(setup, lea.id);
            assertNull(run(items(ticketId(setup, number)).get(0).get("id"), 1));
            String text = body(receivedBy(address).get(0));
            assertTrue(text.contains("https://tasks.firma.example/#/projects/" + setup.project() + "/tickets/" + number), text);
        } finally {
            change.put("applicationUrl", null);
            assertEquals(200, setup.admin().send("PUT", "/api/v1/appearance/mail-template", change, saved.etag()).status());
        }
    }

    @Test
    void anAssignmentThatChangedBeforeTheSendingIsNotSent() {
        Setup setup = setup();
        Browser lea = reader(setup);
        Browser tom = reader(setup);
        enable(setup, true, false, false, "de");
        long number = ticket(setup, lea.id);
        UUID ticket = ticketId(setup, number);
        Object first = itemFor(ticket, lea.id).get("id");
        assertEquals(200, assign(setup, number, tom.id).status());
        Object second = itemFor(ticket, tom.id).get("id");
        assertNull(run(first, 1));
        assertEquals("skipped", state(first));
        assertEquals("no_longer_assigned", reason(first));
        assertEquals(List.of(), receivedBy(lea.username + "@firma.example"));
        assertNull(run(second, 1));
        assertEquals("sent", state(second));
        assertEquals(1, receivedBy(tom.username + "@firma.example").size());
    }

    @Test
    void noMailGoesToTheActorToSomeoneWithoutAnAddressOrWhenTheKindIsOffOrNoSenderIsChosen() {
        Setup setup = setup();
        Browser lea = reader(setup);
        Browser noAddress = reader(setup);
        jdbc.update("update identity_account set email = null where id = ?", noAddress.id);
        // Switched off and no sender: nothing is stored at all.
        long off = ticket(setup, lea.id);
        assertEquals(List.of(), items(ticketId(setup, off)));
        enable(setup, true, false, false, "de");
        // The actor assigns the ticket to themselves: no mail about their own change.
        Response mine = setup.agent().send("POST", "/api/v1/projects/" + setup.project() + "/tickets", Map.of("type", "task", "title", "Eigenes", "assignee", setup.agent().id), null);
        assertEquals(201, mine.status(), mine.body());
        assertEquals(List.of(), items(ticketId(setup, mine.json().get("number").asLong())));
        // A person without an address is recorded as skipped and gets no job; unassigning stores nothing.
        long number = ticket(setup, noAddress.id);
        Map<String, Object> skipped = itemFor(ticketId(setup, number), noAddress.id);
        assertEquals("skipped", skipped.get("state"));
        assertEquals("recipient_unavailable", skipped.get("reason"));
        assertNull(skipped.get("job_id"));
        assertEquals(200, assign(setup, number, null).status());
        assertEquals(1, items(ticketId(setup, number)).size());
        // The switch turned off between the event and the sending skips it.
        long later = ticket(setup, lea.id);
        Object id = itemFor(ticketId(setup, later), lea.id).get("id");
        Response current = setup.admin().get("/api/v1/notifications/settings");
        assertEquals(200, setup.admin().send("PUT", "/api/v1/notifications/settings", Map.of("mailboxId", setup.mailbox(), "language", "de",
            "assignment", false, "answer", false, "escalation", false), current.etag()).status());
        assertNull(run(id, 1));
        assertEquals("switched_off", reason(id));
        // The chosen mailbox stops sending between the event and the sending.
        enable(setup, true, false, false, "de");
        long third = ticket(setup, lea.id);
        Object thirdItem = itemFor(ticketId(setup, third), lea.id).get("id");
        jdbc.update("update helpdesk_mailbox set enabled = false where id = ?", setup.mailbox());
        assertNull(run(thirdItem, 1));
        assertEquals("no_sender", reason(thirdItem));
        assertEquals(List.of(), receivedBy(lea.username + "@firma.example"));
    }

    @Test
    void theRightsOfTheRecipientDecideAtSendingNotAtTheEvent() {
        Setup setup = setup();
        Browser lea = reader(setup);
        Browser gone = reader(setup);
        Browser inactive = reader(setup);
        enable(setup, true, false, false, "de");
        long a = ticket(setup, gone.id);
        long b = ticket(setup, inactive.id);
        long c = ticket(setup, lea.id);
        // The right is withdrawn after the event: no read right at all, so no mail and no title.
        revoke(gone.id);
        Object goneItem = itemFor(ticketId(setup, a), gone.id).get("id");
        assertNull(run(goneItem, 1));
        assertEquals("skipped", state(goneItem));
        assertEquals("no_read_right", reason(goneItem));
        assertEquals(List.of(), receivedBy(gone.username + "@firma.example"));
        // A deactivated account gets nothing either.
        jdbc.update("update identity_account set active = false where id = ?", inactive.id);
        Object inactiveItem = itemFor(ticketId(setup, b), inactive.id).get("id");
        assertNull(run(inactiveItem, 1));
        assertEquals("skipped", state(inactiveItem));
        assertEquals(List.of(), receivedBy(inactive.username + "@firma.example"));
        // A person who still has the right gets the mail.
        Object leaItem = itemFor(ticketId(setup, c), lea.id).get("id");
        assertNull(run(leaItem, 1));
        assertEquals(1, receivedBy(lea.username + "@firma.example").size());
    }

    // ---------------------------------------------------------------- customer answers

    @Test
    void aCustomerAnswerMailsTheAssigneeOnceAndNeverRepeatsForTheSameEntry() {
        Setup setup = setup();
        Browser lea = reader(setup, "ticket.read", "helpdesk.reply", "READ:*");
        String address = address(lea);
        enable(setup, false, true, false, "de");
        long number = ticket(setup, lea.id);
        UUID ticket = ticketId(setup, number);
        assertEquals(List.of(), items(ticket), "the assignment kind is off");
        UUID entry = UUID.randomUUID();
        publish(new CustomerAnswered(company(), setup.project(), ticket, Instant.now(), entry));
        publish(new CustomerAnswered(company(), setup.project(), ticket, Instant.now(), entry));
        assertEquals(1, items(ticket).size(), "the same entry processed twice stores one notification");
        Object id = items(ticket).get(0).get("id");
        assertNull(run(id, 1));
        assertNull(run(id, 2));
        List<MimeMessage> received = receivedBy(address);
        assertEquals(1, received.size());
        String text = body(received.get(0));
        assertTrue(subject(received.get(0)).contains("Kundenantwort"), subject(received.get(0)));
        assertFalse(text.contains("Bitte helfen"), "no text of the customer");
        // A second answer is a second notification.
        publish(new CustomerAnswered(company(), setup.project(), ticket, Instant.now(), UUID.randomUUID()));
        assertEquals(2, items(ticket).size());
        // Without an assignee nobody is mailed; the answer stays in the list of new answers.
        long open = ticket(setup, null);
        publish(new CustomerAnswered(company(), setup.project(), ticketId(setup, open), Instant.now(), UUID.randomUUID()));
        assertEquals(List.of(), items(ticketId(setup, open)));
        // The assignee changed before the sending: the old one gets nothing.
        long moved = ticket(setup, lea.id);
        UUID movedTicket = ticketId(setup, moved);
        publish(new CustomerAnswered(company(), setup.project(), movedTicket, Instant.now(), UUID.randomUUID()));
        Browser tom = reader(setup, "ticket.read", "helpdesk.reply", "READ:*");
        assertEquals(200, assign(setup, moved, tom.id).status());
        Object movedItem = itemFor(movedTicket, lea.id).get("id");
        assertNull(run(movedItem, 1));
        assertEquals("no_longer_assigned", reason(movedItem));
    }

    // ---------------------------------------------------------------- escalation

    @Test
    void anEscalationStageMailsTheReadersOfTheGroupOnceWhateverHowOftenTheWatchRuns() {
        Setup setup = setup();
        Browser lea = reader(setup);
        Browser stranger = person();
        address(stranger);
        Browser noAddress = reader(setup);
        jdbc.update("update identity_account set email = null where id = ?", noAddress.id);
        UUID leads = group(lea.id, stranger.id, noAddress.id);
        enable(setup, false, false, true, "de");
        Map<String, Object> rule = new LinkedHashMap<>();
        rule.put("name", "Stufen " + COUNTER.incrementAndGet());
        rule.put("projectId", setup.project());
        rule.put("customerId", null);
        rule.put("ticketType", null);
        rule.put("calendarId", setup.calendar());
        Map<String, Object> budgets = new LinkedHashMap<>();
        for (String priority : List.of("low", "normal", "high", "critical")) {
            budgets.put(priority, Map.of("firstResponse", 60, "resolution", 240));
        }
        rule.put("budgets", budgets);
        rule.put("escalations", List.of(Map.of("clock", "first_response", "percent", 50, "groupId", leads),
            Map.of("clock", "first_response", "percent", 100, "groupId", leads)));
        assertEquals(201, setup.admin().send("POST", "/api/v1/sla/rules", rule, null).status());
        long number = ticket(setup, null);
        UUID ticket = ticketId(setup, number);
        Map<String, Object> customer = new LinkedHashMap<>();
        customer.put("customerId", setup.customer());
        customer.put("contactId", null);
        assertEquals(200, setup.agent().send("PUT", "/api/v1/projects/" + setup.project() + "/tickets/" + number + "/helpdesk/customer", customer, null).status());
        Instant start = Instant.parse(setup.agent().get("/api/v1/projects/" + setup.project() + "/tickets/" + number + "/sla").json()
            .get("cycles").get(0).get("startedAt").asString());

        context.getBean(SlaWatch.class).watch(start.plusSeconds(29 * 60));
        assertEquals(List.of(), items(ticket), "below the threshold nothing happens");
        context.getBean(SlaWatch.class).watch(start.plusSeconds(30 * 60));
        assertEquals(3, items(ticket).size(), "one notification per member of the group");
        context.getBean(SlaWatch.class).watch(start.plusSeconds(40 * 60));
        context.getBean(SlaWatch.class).watch(start.plusSeconds(45 * 60));
        assertEquals(3, items(ticket).size(), "the watch stores a stage once, so it notifies once");

        Map<String, Object> leaItem = itemFor(ticket, lea.id);
        assertEquals("pending", leaItem.get("state"));
        assertEquals("first_response:50", leaItem.get("detail"));
        assertEquals("skipped", itemFor(ticket, noAddress.id).get("state"));
        assertEquals("recipient_unavailable", itemFor(ticket, noAddress.id).get("reason"));
        Map<String, Object> strangerItem = itemFor(ticket, stranger.id);
        assertNull(run(leaItem.get("id"), 1));
        assertNull(run(strangerItem.get("id"), 1));
        assertEquals("sent", state(leaItem.get("id")));
        String text = body(receivedBy(lea.username + "@firma.example").get(0));
        assertTrue(text.contains("erste Reaktion") && text.contains("50 Prozent"), text);
        assertEquals("skipped", state(strangerItem.get("id")));
        assertEquals("no_read_right", reason(strangerItem.get("id")), "a member of the group who may not read the ticket");
        assertEquals(List.of(), receivedBy(stranger.username + "@firma.example"));
        // The recipient left the group before the sending.
        context.getBean(SlaWatch.class).watch(start.plusSeconds(61 * 60));
        Map<String, Object> second = items(ticket).stream().filter(row -> "first_response:100".equals(row.get("detail")) && row.get("recipient_id").equals(lea.id)).findFirst().orElseThrow();
        jdbc.update("delete from permissions_membership where group_id = ? and user_id = ?", leads, lea.id);
        jdbc.update("update permissions_revision set revision = revision + 1");
        assertNull(run(second.get("id"), 1));
        assertEquals("no_longer_in_group", reason(second.get("id")));

        // After an outage only the highest due stage is stored, and only that one notifies: the passed over stage is skipped.
        long late = ticket(setup, null);
        UUID lateTicket = ticketId(setup, late);
        assertEquals(200, setup.agent().send("PUT", "/api/v1/projects/" + setup.project() + "/tickets/" + late + "/helpdesk/customer", customer, null).status());
        Instant lateStart = Instant.parse(setup.agent().get("/api/v1/projects/" + setup.project() + "/tickets/" + late + "/sla").json()
            .get("cycles").get(0).get("startedAt").asString());
        context.getBean(SlaWatch.class).watch(lateStart.plusSeconds(61 * 60));
        List<Object> details = items(lateTicket).stream().map(row -> row.get("detail")).distinct().toList();
        assertEquals(List.of("first_response:100"), details, "the stage that was passed over notifies nobody");
        context.getBean(SlaWatch.class).watch(lateStart.plusSeconds(90 * 60));
        assertEquals(2, items(lateTicket).size(), "a second watch notifies nobody again (the group lost one member above)");
    }

    @Test
    void theDecisionForAnotherPersonAnswersOnlyForActiveInternalAccountsWithARight() {
        Setup setup = setup();
        Browser lea = reader(setup);
        Browser inactive = reader(setup);
        Map<String, Object> portalBody = new LinkedHashMap<>();
        portalBody.put("username", "kunde-" + COUNTER.incrementAndGet());
        portalBody.put("displayName", "Kunde");
        portalBody.put("organizationId", setup.customer());
        portalBody.put("contactId", null);
        portalBody.put("projectIds", List.of(setup.project()));
        Response createdPortal = setup.admin().send("POST", "/api/v1/portal-accounts", portalBody, null);
        assertEquals(201, createdPortal.status(), createdPortal.body());
        Browser portal = new Browser();
        portal.id = UUID.fromString(createdPortal.json().get("account").get("id").asString());
        assertEquals(400, setup.admin().send("PUT", "/api/v1/accounts/" + portal.id + "/email", Map.of("email", "kunde@firma.example"), null).status(),
            "a portal account gets no address, and the table says so too");
        assertThrows(org.springframework.dao.DataIntegrityViolationException.class,
            () -> jdbc.update("update identity_account set email = 'kunde@firma.example' where id = ?", portal.id));
        jdbc.update("update identity_account set active = false where id = ?", inactive.id);
        assertEquals(true, decision(setup, lea.id).allowed());
        assertTrue(decision(setup, lea.id).readableFields().contains("title"));
        assertEquals(false, decision(setup, portal.id).allowed(), "a portal account is never written to");
        assertEquals(false, decision(setup, inactive.id).allowed());
        assertEquals(false, decision(setup, UUID.randomUUID()).allowed());
        assertEquals(true, accountMails.recipient(lea.id).isPresent());
        assertEquals(false, accountMails.recipient(portal.id).isPresent());
        assertEquals(false, accountMails.recipient(inactive.id).isPresent());
        assertEquals(false, accountMails.recipient(UUID.randomUUID()).isPresent());
        jdbc.update("update identity_account set email = null where id = ?", lea.id);
        assertEquals(false, accountMails.recipient(lea.id).isPresent(), "without an address");
    }

    private taskmanager.permissions.Decision decision(Setup setup, UUID account) {
        return new TransactionTemplate(transactions).execute(status -> permissions.inspectAccount(company(), account,
            projects.resource(company(), setup.project(), account, "ticket", false), "ticket.read", java.util.Set.of("title")));
    }

    @Test
    void theListShowsStateReasonAndNameButNeverAnAddressAndPagesNewestFirst() {
        Setup setup = setup();
        jdbc.update("delete from notifications_item");
        Browser lea = reader(setup);
        Browser noAddress = reader(setup);
        jdbc.update("update identity_account set email = null where id = ?", noAddress.id);
        enable(setup, true, false, false, "de");
        long first = ticket(setup, lea.id);
        long second = ticket(setup, noAddress.id);
        long third = ticket(setup, lea.id);
        assertNull(run(itemFor(ticketId(setup, first), lea.id).get("id"), 1));
        Response all = setup.admin().get("/api/v1/notifications/items");
        assertEquals(200, all.status(), all.body());
        assertEquals(3, all.json().size());
        assertFalse(all.body().contains("@firma.example"), "never an address");
        assertFalse(all.body().contains(setup.key()), "never a ticket");
        JsonNode newest = all.json().get(0);
        assertEquals("pending", newest.get("state").asString());
        assertEquals("assignment", newest.get("kind").asString());
        assertEquals(lea.username, newest.get("recipient").asString());
        assertEquals("skipped", all.json().get(1).get("state").asString());
        assertEquals("recipient_unavailable", all.json().get(1).get("reason").asString());
        assertEquals("sent", all.json().get(2).get("state").asString());
        assertFalse(all.json().get(2).get("sentAt").isNull());
        Response page = setup.admin().get("/api/v1/notifications/items?limit=1");
        assertEquals(1, page.json().size());
        long position = page.json().get(0).get("position").asLong();
        Response next = setup.admin().get("/api/v1/notifications/items?limit=2&before=" + position);
        assertEquals(2, next.json().size());
        assertTrue(next.json().get(0).get("position").asLong() < position);
        assertEquals(second > 0 && third > 0, true);
    }

    // ---------------------------------------------------------------- failures of the mail server

    @Test
    void aMailServerThatIsDownKeepsTheChangeAndRetriesThenFailsForGood() throws Exception {
        Setup setup = setup();
        Browser lea = reader(setup);
        enable(setup, true, false, false, "de");
        int closed;
        try (ServerSocket socket = new ServerSocket(0)) {
            closed = socket.getLocalPort();
        }
        smtp(setup.mailbox(), setup.key().toLowerCase() + "@firma.example", closed);
        long number = ticket(setup, lea.id);
        assertEquals(1, items(ticketId(setup, number)).size(), "the change went through while the mail server is down");
        Object id = items(ticketId(setup, number)).get(0).get("id");
        RuntimeException first = run(id, 1);
        JobFailure failure = assertInstanceOf(JobFailure.class, first);
        assertFalse(failure.permanent(), "a certain failure is tried again");
        assertEquals("pending", state(id));
        assertEquals(1, jdbc.queryForObject("select attempts from notifications_item where id = ?", Integer.class, id));
        // The server comes back: the next attempt sends.
        smtp(setup.mailbox(), setup.key().toLowerCase() + "@firma.example", MAIL.getSmtp().getPort());
        assertNull(run(id, 2));
        assertEquals("sent", state(id));
        // After the last attempt the notification fails for good.
        smtp(setup.mailbox(), setup.key().toLowerCase() + "@firma.example", closed);
        long again = ticket(setup, lea.id);
        Object last = items(ticketId(setup, again)).get(0).get("id");
        RuntimeException ended = run(last, 5);
        assertTrue(assertInstanceOf(JobFailure.class, ended).permanent());
        assertEquals("failed", state(last));
        assertNull(run(last, 6), "a failed notification is never sent by a later run");
        assertEquals(1, receivedBy(lea.username + "@firma.example").size(), "only the one that went out");
    }

    @Test
    void aMailWhoseAcceptanceIsUnknownIsUncertainAndNeverSentAgain() throws Exception {
        Setup setup = setup();
        Browser lea = reader(setup);
        enable(setup, true, false, false, "de");
        try (ScriptedSmtp server = new ScriptedSmtp(ScriptedSmtp.Mode.DROP_AFTER_DATA)) {
            smtp(setup.mailbox(), setup.key().toLowerCase() + "@firma.example", server.port());
            long number = ticket(setup, lea.id);
            Object id = items(ticketId(setup, number)).get(0).get("id");
            RuntimeException outcome = run(id, 1);
            assertTrue(assertInstanceOf(JobFailure.class, outcome).permanent());
            assertEquals("uncertain", state(id));
            assertEquals(1, server.handedOver().size());
            // The server works again: a later run, the retry of the administration included, does not send it a second time.
            server.mode(ScriptedSmtp.Mode.ACCEPT);
            assertNull(run(id, 2));
            assertEquals("uncertain", state(id));
            assertEquals(1, server.handedOver().size());
        }
    }

    @Test
    void anAttemptThatFindsTheNotificationBeingSentDoesNotSendAndTheWatchSettlesOrphans() {
        Setup setup = setup();
        Browser lea = reader(setup);
        enable(setup, true, false, false, "de");
        long number = ticket(setup, lea.id);
        Object id = items(ticketId(setup, number)).get(0).get("id");
        // The process ended after the hand over and before the outcome: the notification still says sending.
        jdbc.update("update notifications_item set state = 'sending', attempts = 1 where id = ?", id);
        assertNull(run(id, 2));
        assertEquals("uncertain", state(id));
        assertEquals("notifications.send_interrupted", reason(id));
        assertEquals(List.of(), receivedBy(lea.username + "@firma.example"));

        // Orphans whose job ended: waiting becomes failed, sending becomes uncertain; a live job keeps its notification.
        long two = ticket(setup, lea.id);
        long three = ticket(setup, lea.id);
        long four = ticket(setup, lea.id);
        Object waiting = items(ticketId(setup, two)).get(0).get("id");
        Object sending = items(ticketId(setup, three)).get(0).get("id");
        Object live = items(ticketId(setup, four)).get(0).get("id");
        jdbc.update("update job set state = 'failed' where id in (select job_id from notifications_item where id in (?, ?))", waiting, sending);
        jdbc.update("update notifications_item set state = 'sending' where id = ?", sending);
        RecurringTask watch = context.getBeansOfType(RecurringTask.class).values().stream().filter(t -> t.name().equals("notifications.watch")).findFirst().orElseThrow();
        runWatch(watch);
        assertEquals("pending", state(waiting), "too young to be an orphan");
        jdbc.update("update notifications_item set updated_at = now() - interval '20 minutes' where id in (?, ?, ?)", waiting, sending, live);
        runWatch(watch);
        assertEquals("failed", state(waiting));
        assertEquals("notifications.job_ended", reason(waiting));
        assertEquals("uncertain", state(sending));
        assertEquals("notifications.send_interrupted", reason(sending));
        assertEquals("pending", state(live), "its job still waits");
    }

    private void runWatch(RecurringTask watch) {
        try {
            watch.run();
        } catch (Exception failure) {
            throw new AssertionError(failure);
        }
    }

    @Test
    void twoRunsOfTheSameJobAtTheSameTimeSendOneMail() throws Exception {
        Setup setup = setup();
        Browser lea = reader(setup);
        enable(setup, true, false, false, "de");
        long number = ticket(setup, lea.id);
        Object id = items(ticketId(setup, number)).get(0).get("id");
        List<Future<RuntimeException>> runs = new ArrayList<>();
        for (int i = 0; i < 2; i++) {
            runs.add(POOL.submit((Callable<RuntimeException>) () -> run(id, 1)));
        }
        for (Future<RuntimeException> run : runs) {
            assertNull(run.get());
        }
        // The second run found the notification being sent and so recorded it as uncertain, or it came after the outcome of the first and
        // found it sent; either way exactly one mail left.
        assertTrue(List.of("sent", "uncertain").contains(state(id)), state(id));
        assertEquals(1, receivedBy(lea.username + "@firma.example").size());
    }

    // ================================================================ TASK-196: fixes after the reviews of TASK-194

    /** Rules of the escalation stages 50 and 100 percent of the first response for the group; the ticket of the customer starts its clock. */
    private void escalationRule(Setup setup, UUID group) {
        Map<String, Object> rule = new LinkedHashMap<>();
        rule.put("name", "Stufen " + COUNTER.incrementAndGet());
        rule.put("projectId", setup.project());
        rule.put("customerId", null);
        rule.put("ticketType", null);
        rule.put("calendarId", setup.calendar());
        Map<String, Object> budgets = new LinkedHashMap<>();
        for (String priority : List.of("low", "normal", "high", "critical")) {
            budgets.put(priority, Map.of("firstResponse", 60, "resolution", 240));
        }
        rule.put("budgets", budgets);
        rule.put("escalations", List.of(Map.of("clock", "first_response", "percent", 50, "groupId", group),
            Map.of("clock", "first_response", "percent", 100, "groupId", group)));
        assertEquals(201, setup.admin().send("POST", "/api/v1/sla/rules", rule, null).status());
    }

    /** A ticket of the customer; its clock started at {@code created_at}, which the test may move into the past before. */
    private long customerTicket(Setup setup, Instant createdAt) {
        long number = ticket(setup, null);
        if (createdAt != null) {
            jdbc.update("update ticket set created_at = ? where id = ?", java.sql.Timestamp.from(createdAt), ticketId(setup, number));
        }
        Map<String, Object> customer = new LinkedHashMap<>();
        customer.put("customerId", setup.customer());
        customer.put("contactId", null);
        assertEquals(200, setup.agent().send("PUT", "/api/v1/projects/" + setup.project() + "/tickets/" + number + "/helpdesk/customer", customer, null).status());
        return number;
    }

    private Instant clockStart(Setup setup, long number) {
        return Instant.parse(setup.agent().get("/api/v1/projects/" + setup.project() + "/tickets/" + number + "/sla").json()
            .get("cycles").get(0).get("startedAt").asString());
    }

    /** Runs the job of the person's notification of the ticket and returns its state and reason as {@code state/reason}. */
    private String outcome(UUID ticket, UUID person) {
        Object id = itemFor(ticket, person).get("id");
        if ("pending".equals(state(id))) {
            assertNull(run(id, 1));
        }
        return state(id) + "/" + (reason(id) == null ? "" : reason(id));
    }

    @Test
    void everyKindMailsOnlyPersonsWhomTheApplicationShowsExactlyThatInformation() {
        Setup setup = setup();
        // --- escalation: the rules of the list "SLA Eskalationen" are the read rules of the customer and the priority
        Browser full = reader(setup, "ticket.read", "READ:*");
        Browser noPriority = reader(setup, "ticket.read", "READ:title", "READ:customer");
        Browser noCustomer = reader(setup, "ticket.read", "READ:title", "READ:priority");
        Browser neither = reader(setup, "ticket.read", "READ:title");
        UUID leads = group(full.id, noPriority.id, noCustomer.id, neither.id);
        enable(setup, false, true, true, "de");
        escalationRule(setup, leads);
        long number = customerTicket(setup, null);
        UUID escalated = ticketId(setup, number);
        context.getBean(SlaWatch.class).watch(clockStart(setup, number).plusSeconds(31 * 60));
        assertEquals("sent/", outcome(escalated, full.id));
        assertEquals("skipped/no_deadline_right", outcome(escalated, noPriority.id));
        assertEquals("skipped/no_deadline_right", outcome(escalated, noCustomer.id));
        assertEquals("skipped/no_deadline_right", outcome(escalated, neither.id));
        assertEquals(1, receivedBy(full.username + "@firma.example").size());
        for (Browser refused : List.of(noPriority, noCustomer, neither)) {
            assertEquals(List.of(), receivedBy(refused.username + "@firma.example"), "no mail without the read rules of the deadlines");
        }

        // --- customer answer by mail: as the list "Neue Kundenantworten" and the reply, helpdesk.reply with mail and contact readable
        Map<String, List<String>> mailCases = new LinkedHashMap<>();
        mailCases.put("sent/", List.of("ticket.read", "helpdesk.reply", "READ:*"));
        mailCases.put("skipped/no_answer_right", List.of("ticket.read", "READ:*"));
        mailCases.put("skipped/no_answer_right#2", List.of("ticket.read", "helpdesk.reply", "READ:title"));
        mailCases.put("skipped/no_answer_right#3", List.of("ticket.read", "helpdesk.reply", "READ:title", "READ:mail"));
        mailCases.put("skipped/no_answer_right#4", List.of("ticket.read", "helpdesk.reply", "READ:title", "READ:contact"));
        mailCases.put("skipped/no_read_right", List.of("helpdesk.reply", "READ:*"));
        for (var entry : mailCases.entrySet()) {
            Browser person = reader(setup, entry.getValue().toArray(String[]::new));
            UUID ticket = ticketId(setup, ticket(setup, person.id));
            publish(new CustomerAnswered(company(), setup.project(), ticket, Instant.now(), UUID.randomUUID()));
            assertEquals(entry.getKey().replaceAll("#\\d", ""), outcome(ticket, person.id), entry.getValue().toString());
            assertEquals(entry.getKey().startsWith("sent") ? 1 : 0, receivedBy(person.username + "@firma.example").size(), entry.getValue().toString());
        }

        // --- customer answer of the portal: as the conversation in the ticket, ticket.read with mail readable, no reply right needed
        Map<String, List<String>> portalCases = new LinkedHashMap<>();
        portalCases.put("sent/", List.of("ticket.read", "READ:*"));
        portalCases.put("skipped/no_answer_right", List.of("ticket.read", "READ:title"));
        portalCases.put("skipped/no_answer_right#2", List.of("ticket.read", "helpdesk.reply", "READ:title", "READ:contact"));
        portalCases.put("skipped/no_read_right", List.of("READ:*"));
        for (var entry : portalCases.entrySet()) {
            Browser person = reader(setup, entry.getValue().toArray(String[]::new));
            UUID ticket = ticketId(setup, ticket(setup, person.id));
            publish(new CustomerAnswered(company(), setup.project(), ticket, Instant.now(), UUID.randomUUID(), null, true));
            assertEquals(entry.getKey().replaceAll("#\\d", ""), outcome(ticket, person.id), entry.getValue().toString());
        }

        // --- assignment: ticket.read with the read rule of the assignee (the mail tells who is responsible), the title only with its rule
        enable(setup, true, false, false, "de");
        Map<String, List<String>> assignmentCases = new LinkedHashMap<>();
        assignmentCases.put("sent/", List.of("ticket.read", "READ:*"));
        assignmentCases.put("sent/#2", List.of("ticket.read", "READ:assignee"));
        assignmentCases.put("skipped/no_read_right", List.of("READ:*"));
        assignmentCases.put("skipped/no_read_right#2", List.of("ticket.read", "READ:title"));
        assignmentCases.put("skipped/no_read_right#3", List.of("ticket.read"));
        for (var entry : assignmentCases.entrySet()) {
            Browser person = reader(setup, entry.getValue().toArray(String[]::new));
            long assigned = ticket(setup, person.id);
            assertEquals(entry.getKey().replaceAll("#\\d", ""), outcome(ticketId(setup, assigned), person.id), entry.getValue().toString());
            assertEquals(entry.getKey().startsWith("sent") ? 1 : 0, receivedBy(person.username + "@firma.example").size(), entry.getValue().toString());
        }
        // The title stays out of a mail to a reader of the assignee who may not read it.
        Browser withoutTitle = reader(setup, "ticket.read", "READ:assignee");
        long untitled = ticket(setup, withoutTitle.id);
        assertEquals("sent/", outcome(ticketId(setup, untitled), withoutTitle.id));
        assertFalse(body(receivedBy(withoutTitle.username + "@firma.example").get(0)).contains("Drucker im Lager"));
    }

    @Test
    void aChangeOfTheAssigneeOrTheSwitchWhilePreparationWaitsForItsLocksDecidesTheSending() throws Exception {
        Setup setup = setup();
        Browser lea = reader(setup);
        Browser other = reader(setup);
        enable(setup, true, false, false, "de");
        UUID moved = ticketId(setup, ticket(setup, lea.id));
        Object changed = itemFor(moved, lea.id).get("id");
        blockedPreparation(changed, "select revision from permissions_revision for update", new Object[] {}, () ->
            jdbc.update("update ticket set assignee = ? where id = ?", other.id, moved));
        assertEquals("skipped", state(changed));
        assertEquals("no_longer_assigned", reason(changed));
        UUID switched = ticketId(setup, ticket(setup, lea.id));
        Object off = itemFor(switched, lea.id).get("id");
        blockedPreparation(off, "select revision from permissions_revision for update", new Object[] {}, () ->
            jdbc.update("update notifications_setting set assignment_enabled = false"));
        assertEquals("skipped", state(off));
        assertEquals("switched_off", reason(off));
        assertEquals(List.of(), receivedBy(lea.username + "@firma.example"), "nothing was sent in either case");
    }

    @Test
    void theActingPersonIsNeverMailedAboutTheirOwnActionForAnyKind() {
        Setup setup = setup();
        Browser lea = reader(setup, "ticket.read", "helpdesk.reply", "READ:*");
        Browser tom = reader(setup, "ticket.read", "helpdesk.reply", "READ:*");
        enable(setup, true, true, true, "de");
        long number = ticket(setup, lea.id);
        UUID ticket = ticketId(setup, number);
        assertEquals(1, items(ticket).size(), "the assignment to Lea");
        // An answer that the assignee made join the ticket (the review queue) does not mail the assignee; one somebody else made does.
        publish(new CustomerAnswered(company(), setup.project(), ticket, Instant.now(), UUID.randomUUID(), lea.id, false));
        assertEquals(1, items(ticket).size(), "the answer attached by Lea");
        publish(new CustomerAnswered(company(), setup.project(), ticket, Instant.now(), UUID.randomUUID(), tom.id, false));
        assertEquals(2, items(ticket).size(), "the answer attached by Tom mails Lea");
        publish(new CustomerAnswered(company(), setup.project(), ticket, Instant.now(), UUID.randomUUID(), lea.id, true));
        assertEquals(2, items(ticket).size(), "a post of the portal made to join by Lea");

        // A stage that a person's own change of the priority reached mails the others of the group, never that person.
        UUID leads = group(lea.id, setup.agent().id);
        escalationRule(setup, leads);
        long late = customerTicket(setup, Instant.now().minusSeconds(2 * 3600));
        UUID lateTicket = ticketId(setup, late);
        assertEquals(List.of(), items(lateTicket), "nothing before the watch or a change");
        Response changed = setup.agent().send("PUT", "/api/v1/projects/" + setup.project() + "/tickets/" + late + "/sla/priority",
            Map.of("priority", "high"), null);
        assertEquals(200, changed.status(), changed.body());
        List<Map<String, Object>> stage = items(lateTicket);
        assertEquals(1, stage.size(), stage.toString());
        assertEquals(lea.id, stage.get(0).get("recipient_id"), "the agent who made the change gets nothing, the other member does");
    }

    @Test
    void aGroupLargerThanTheLimitKeepsTheMembersWhoMayReadWhateverTheOrderOfTheirIdentifiers() {
        Setup setup = setup();
        Browser lea = reader(setup, "ticket.read", "READ:*");
        UUID leads = group(lea.id);
        int offset = COUNTER.incrementAndGet() * 1000;
        String tag = "t" + offset;
        // 230 reachable members without any right whose identifiers sort before every random one, the first 200 of them fill the old limit.
        jdbc.update("""
                insert into identity_account (id, username, password_hash, password_change_required, active, created_at, updated_at, email)
                select ('00000000-0000-0000-0000-' || lpad((n + ?)::text, 12, '0'))::uuid, 'filler' || n || '-' || ?, 'x', false, true, now(), now(),
                    'filler' || n || '-' || ? || '@firma.example' from generate_series(1, 230) n
                """, offset, tag, tag);
        jdbc.update("""
                insert into permissions_membership(company_id, group_id, user_id) select ?, ?, id from identity_account where username like ?
                """, company(), leads, "filler%-" + tag);
        jdbc.update("update permissions_revision set revision = revision + 1");
        enable(setup, false, false, true, "de");
        escalationRule(setup, leads);
        long number = customerTicket(setup, null);
        UUID ticket = ticketId(setup, number);
        context.getBean(SlaWatch.class).watch(clockStart(setup, number).plusSeconds(31 * 60));
        assertEquals("pending", itemFor(ticket, lea.id).get("state"), "the reader behind 230 members without rights is notified");
        assertEquals(200, items(ticket).stream().filter(row -> "skipped".equals(row.get("state")) && "no_read_right".equals(row.get("reason"))).count(),
            "the visible rows of persons without rights are limited too");
        assertEquals(201, items(ticket).size());
        assertNull(run(itemFor(ticket, lea.id).get("id"), 1));
        assertEquals(1, receivedBy(lea.username + "@firma.example").size());
    }

    @Test
    void everythingThePreparationDecidesOnIsReadAfterItsLocksWereTaken() throws Exception {
        Setup setup = setup();
        // The address changes while the preparation waits for the lock of the account: the mail goes to the address valid after it.
        Browser lea = reader(setup);
        enable(setup, true, false, false, "de");
        long number = ticket(setup, lea.id);
        Object id = items(ticketId(setup, number)).get(0).get("id");
        blockedPreparation(id, "select id from identity_account where id = ? for update", new Object[] {lea.id}, () ->
            jdbc.update("update identity_account set email = ? where id = ?", "neu-" + lea.username + "@firma.example", lea.id));
        assertEquals("sent", state(id));
        assertEquals(1, receivedBy("neu-" + lea.username + "@firma.example").size(), "the address read after the lock");
        assertEquals(List.of(), receivedBy(lea.username + "@firma.example"), "never the old address");

        // The address is removed meanwhile: nobody is written to.
        long second = ticket(setup, lea.id);
        Object removed = items(ticketId(setup, second)).get(0).get("id");
        blockedPreparation(removed, "select id from identity_account where id = ? for update", new Object[] {lea.id}, () ->
            jdbc.update("update identity_account set email = null where id = ?", lea.id));
        assertEquals("skipped", state(removed));
        assertEquals("recipient_unavailable", reason(removed));

        // The member leaves the group of an escalation while the preparation waits for the rights lock.
        Browser kim = reader(setup);
        UUID leads = group(kim.id);
        enable(setup, false, false, true, "de");
        escalationRule(setup, leads);
        long stage = customerTicket(setup, null);
        context.getBean(SlaWatch.class).watch(clockStart(setup, stage).plusSeconds(31 * 60));
        Object member = itemFor(ticketId(setup, stage), kim.id).get("id");
        blockedPreparation(member, "select revision from permissions_revision for update", new Object[] {}, () -> {
            jdbc.update("delete from permissions_membership where group_id = ? and user_id = ?", leads, kim.id);
            jdbc.update("update permissions_revision set revision = revision + 1");
        });
        assertEquals("skipped", state(member));
        assertEquals("no_longer_in_group", reason(member));
        assertEquals(List.of(), receivedBy(kim.username + "@firma.example"));
    }

    /**
     * Runs the job of the notification while another transaction holds the lock the preparation needs first, applies the change
     * in that transaction only after the job waits for the lock, and lets the job go on after the commit.
     */
    private void blockedPreparation(Object item, String lockSql, Object[] args, Runnable change) throws Exception {
        CountDownLatch locked = new CountDownLatch(1);
        Future<?> holder = POOL.submit(() -> new TransactionTemplate(transactions).executeWithoutResult(status -> {
            jdbc.queryForList(lockSql, args);
            locked.countDown();
            awaitLockWaiter();
            change.run();
        }));
        assertTrue(locked.await(15, TimeUnit.SECONDS));
        Future<RuntimeException> job = POOL.submit((Callable<RuntimeException>) () -> run(item, 1));
        holder.get(60, TimeUnit.SECONDS);
        assertNull(job.get(60, TimeUnit.SECONDS));
    }

    /** Waits until some session of the database waits for a lock: the job under test is held by the transaction of the test. */
    private void awaitLockWaiter() {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(15);
        while (jdbc.queryForObject("select count(*) from pg_stat_activity where wait_event_type = 'Lock' and datname = current_database()",
                Integer.class) == 0) {
            if (System.nanoTime() > deadline) {
                throw new AssertionError("The job did not wait for the lock");
            }
            try {
                Thread.sleep(25);
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                throw new AssertionError(interrupted);
            }
        }
    }

    @Test
    void bothSendersShareOneConcurrencyGroupSoTheyNeverTakeEveryThread() {
        List<String> groups = context.getBeansOfType(JobHandler.class).values().stream()
            .filter(handler -> handler.kind().equals("notifications.send") || handler.kind().equals("helpdesk.reply"))
            .map(JobHandler::concurrencyGroup).toList();
        assertEquals(List.of("mail.send", "mail.send"), groups);
        assertTrue(context.getBeansOfType(JobHandler.class).values().stream()
            .filter(handler -> !handler.kind().equals("notifications.send") && !handler.kind().equals("helpdesk.reply"))
            .allMatch(handler -> handler.concurrencyGroup() == null), "no other job waits for a mail server");
    }

    // ---------------------------------------------------------------- held locks

    @Test
    void aHeldRightsRowAnswersRetryableBusyAtEveryEndpointOfTheNotifications() throws Exception {
        Setup setup = setup();
        UUID company = company();
        Browser lea = reader(setup);
        enable(setup, true, false, false, "de");
        Object uncertain = items(ticketId(setup, ticket(setup, lea.id))).get(0).get("id");
        jdbc.update("update notifications_item set state = 'uncertain', reason = 'notifications.send_interrupted' where id = ?", uncertain);
        CountDownLatch locked = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        Future<?> holder = POOL.submit(() -> new TransactionTemplate(transactions).executeWithoutResult(status -> {
            // Holds the rights row like a long running change of the rights administration (SQLSTATE 55P03 for the others).
            jdbc.queryForList("select revision from permissions_revision where company_id = ? for update", Long.class, company);
            locked.countDown();
            try {
                assertTrue(release.await(60, TimeUnit.SECONDS));
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
            }
        }));
        try {
            assertTrue(locked.await(15, TimeUnit.SECONDS));
            List<Future<Response>> answers = List.of(
                POOL.submit(() -> setup.admin().get("/api/v1/notifications/settings")),
                POOL.submit(() -> setup.admin().send("PUT", "/api/v1/notifications/settings",
                    Map.of("language", "en", "assignment", false, "answer", false, "escalation", false), "\"1\"")),
                POOL.submit(() -> setup.admin().get("/api/v1/notifications/items")),
                POOL.submit(() -> setup.admin().send("POST", "/api/v1/notifications/items/" + uncertain + "/clear", null, null)));
            for (Future<Response> future : answers) {
                Response busy = future.get(60, TimeUnit.SECONDS);
                assertEquals(503, busy.status(), busy.body());
                assertEquals("notifications.busy", busy.code());
                assertEquals("1", busy.retryAfter());
            }
        } finally {
            release.countDown();
            holder.get(30, TimeUnit.SECONDS);
        }
        assertEquals(200, setup.admin().get("/api/v1/notifications/settings").status(), "the same call after the lock was released");
        assertNull(jdbc.queryForObject("select cleared_at from notifications_item where id = ?", java.sql.Timestamp.class, uncertain));
    }

    /** Holds {@code sql} (a {@code select ... for update}) in an open transaction until the returned runnable is run. */
    private Runnable hold(String sql, Object... args) throws Exception {
        CountDownLatch locked = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        Future<?> holder = POOL.submit(() -> new TransactionTemplate(transactions).executeWithoutResult(status -> {
            jdbc.queryForList(sql, args);
            locked.countDown();
            try {
                assertTrue(release.await(60, TimeUnit.SECONDS));
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
            }
        }));
        assertTrue(locked.await(15, TimeUnit.SECONDS));
        return () -> {
            release.countDown();
            try {
                holder.get(30, TimeUnit.SECONDS);
            } catch (Exception failure) {
                throw new AssertionError(failure);
            }
        };
    }

    @Test
    void aHeldSettingsRowOrItemRowIsBusyWhereTheEndpointLocksItAndTheOtherEndpointsStillAnswer() throws Exception {
        Setup setup = setup();
        Browser lea = reader(setup);
        enable(setup, true, false, false, "de");
        Object uncertain = items(ticketId(setup, ticket(setup, lea.id))).get(0).get("id");
        jdbc.update("update notifications_item set state = 'uncertain', reason = 'notifications.send_interrupted' where id = ?", uncertain);
        long version = jdbc.queryForObject("select version from notifications_setting where company_id = ?", Long.class, company());
        Map<String, Object> change = Map.of("language", "en", "assignment", true, "answer", false, "escalation", false);
        String settings = "/api/v1/notifications/settings";
        String clear = "/api/v1/notifications/items/" + uncertain + "/clear";

        Runnable release = hold("select version from notifications_setting where company_id = ? for update", company());
        try {
            Response busy = setup.admin().send("PUT", settings, change, "\"" + version + "\"");
            assertEquals(503, busy.status(), busy.body());
            assertEquals("notifications.busy", busy.code());
            assertEquals("1", busy.retryAfter());
            // The reads and the mark do not wait for the settings row.
            assertEquals(200, setup.admin().get(settings).status());
            assertEquals(200, setup.admin().get("/api/v1/notifications/items").status());
            assertEquals(200, setup.admin().send("POST", clear, null, null).status());
        } finally {
            release.run();
        }

        jdbc.update("update notifications_item set state = 'uncertain', cleared_at = null, cleared_by = null where id = ?", uncertain);
        release = hold("select id from notifications_item where id = ? for update", uncertain);
        try {
            Response busy = setup.admin().send("POST", clear, null, null);
            assertEquals(503, busy.status(), busy.body());
            assertEquals("notifications.busy", busy.code());
            assertEquals("1", busy.retryAfter());
            assertNull(jdbc.queryForObject("select cleared_at from notifications_item where id = ?", java.sql.Timestamp.class, uncertain));
            assertEquals(200, setup.admin().get(settings).status());
            assertEquals(200, setup.admin().get("/api/v1/notifications/items").status());
        } finally {
            release.run();
        }
        assertEquals(200, setup.admin().send("POST", clear, null, null).status(), "the same call after the lock was released");
    }

    // ---------------------------------------------------------------- the one address rule

    @Test
    void theAccountTheDatabaseAndTheSenderAcceptExactlyTheSameAddresses() {
        Setup setup = setup();
        Browser person = person();
        String path = "/api/v1/accounts/" + person.id + "/email";
        String label63 = "b".repeat(63);
        String local64 = "a".repeat(64);
        String max254 = local64 + "@" + label63 + "." + label63 + "." + "c".repeat(61);
        assertEquals(254, max254.length());
        List<String> accepted = List.of("lea@firma.example", "a.b+c@sub.firma.example", "a@b", local64 + "@firma.example", "lea@x." + label63 + ".example",
            "lea@" + label63 + ".example", max254, "a@b.c", "1@2.3", "a-b@c-d.example", "a" + ".a".repeat(30) + "@firma.example", "!#$%&'*+/=?^_`{|}~-@firma.example");
        List<String> refused = List.of("lea@" + label63 + "b.example", "lea@x." + label63 + "b.example", "a" + local64 + "@firma.example",
            "a".repeat(65) + ".b@firma.example", max254 + "d", "lea@-firma.example", "lea@firma-.example", "lea@firma..example", "lea@.firma.example",
            "lea@firma.example.", ".lea@firma.example", "lea.@firma.example", "le..a@firma.example", "lea@", "@firma.example", "lea", "lea@@firma.example",
            "lea@firma.exämple", "léa@firma.example", "lea@[127.0.0.1]", "\"le a\"@firma.example", "le a@firma.example", "lea@firma.example>",
            "lea@firma_example.example", "", "x@");
        for (String address : accepted) {
            assertEquals(address, taskmanager.platform.MailAddress.normalize(address), "the rule accepts " + address);
            Response put = setup.admin().send("PUT", path, Map.of("email", address), null);
            assertEquals(200, put.status(), "the account accepts " + address + " " + put.body());
            assertEquals(address, jdbc.queryForObject("select email from identity_account where id = ?", String.class, person.id));
        }
        for (String address : refused) {
            if (address.isEmpty()) {
                continue;
            }
            assertEquals(null, taskmanager.platform.MailAddress.normalize(address), "the rule refuses " + address);
            Response put = setup.admin().send("PUT", path, Map.of("email", address), null);
            assertEquals(400, put.status(), "the account refuses " + address);
            assertEquals(List.of(address.length() > 254 ? "email.too_long" : "email.invalid"), JSON.convertValue(put.json().get("violations"), List.class), address);
            // The database refuses the same values, whatever path stores them.
            assertThrows(org.springframework.dao.DataIntegrityViolationException.class,
                () -> jdbc.update("update identity_account set email = ? where id = ?", address.toLowerCase(), person.id), "the database refuses " + address);
        }
        for (String address : accepted) {
            jdbc.update("update identity_account set email = ? where id = ?", address, person.id);
        }
    }

    @Test
    void anAddressTheAccountAcceptsIsSentTo() {
        Setup setup = setup();
        enable(setup, true, false, false, "de");
        String local64 = "a".repeat(64);
        for (String address : List.of(local64 + "@firma.example", "lea@" + "b".repeat(63) + ".example")) {
            Browser lea = reader(setup);
            assertEquals(200, setup.admin().send("PUT", "/api/v1/accounts/" + lea.id + "/email", Map.of("email", address), null).status());
            UUID ticket = ticketId(setup, ticket(setup, lea.id));
            Object id = items(ticket).get(0).get("id");
            assertNull(run(id, 1));
            assertEquals("sent", state(id), address);
            assertEquals(1, receivedBy(address).size(), address);
        }
    }

    // ---------------------------------------------------------------- clearing an uncertain notification

    @Test
    void anUncertainNotificationIsMarkedAsClearedWithoutSendingAndOnlyThen() {
        Setup setup = setup();
        Browser lea = reader(setup);
        enable(setup, true, false, false, "de");
        UUID ticket = ticketId(setup, ticket(setup, lea.id));
        Object id = items(ticket).get(0).get("id");
        String path = "/api/v1/notifications/items/" + id + "/clear";
        // Only an uncertain notification can be cleared; the others answer 409 and stay as they are.
        for (String state : List.of("pending", "sending", "sent", "skipped", "failed")) {
            jdbc.update("update notifications_item set state = ? where id = ?", state, id);
            Response refused = setup.admin().send("POST", path, null, null);
            assertEquals(409, refused.status(), state);
            assertEquals("notifications.not_uncertain", refused.code(), state);
            assertNull(jdbc.queryForObject("select cleared_at from notifications_item where id = ?", java.sql.Timestamp.class, id), state);
        }
        jdbc.update("update notifications_item set state = 'uncertain', reason = 'notifications.send_interrupted' where id = ?", id);
        assertEquals(403, person().send("POST", path, null, null).status(), "without the right");
        assertEquals(404, setup.admin().send("POST", "/api/v1/notifications/items/" + UUID.randomUUID() + "/clear", null, null).status());
        Response cleared = setup.admin().send("POST", path, null, null);
        assertEquals(200, cleared.status(), cleared.body());
        assertEquals("uncertain", cleared.json().get("state").asString(), "it stays uncertain");
        assertEquals("notifications.send_interrupted", cleared.json().get("reason").asString());
        assertFalse(cleared.json().get("clearedAt").isNull());
        assertEquals(setup.admin().id, jdbc.queryForObject("select cleared_by from notifications_item where id = ?", UUID.class, id));
        assertEquals(1, jdbc.queryForObject("select count(*) from notifications_audit_event where event = 'notification.cleared'", Integer.class));
        assertEquals(0, jdbc.queryForObject("select count(*) from notifications_audit_event where coalesce(detail, '') like '%@%'", Integer.class));
        // Clearing again changes nothing and is audited once; the list shows the mark; a run of the job sends nothing.
        assertEquals(200, setup.admin().send("POST", path, null, null).status());
        assertEquals(1, jdbc.queryForObject("select count(*) from notifications_audit_event where event = 'notification.cleared'", Integer.class));
        Response list = setup.admin().get("/api/v1/notifications/items?limit=100");
        JsonNode row = null;
        for (JsonNode item : list.json()) {
            if (item.get("id").asString().equals(id.toString())) {
                row = item;
            }
        }
        assertFalse(row.get("clearedAt").isNull());
        assertNull(run(id, 2));
        assertEquals("uncertain", state(id));
        assertEquals(List.of(), receivedBy(lea.username + "@firma.example"));
        // The database allows the mark on an uncertain notification only.
        assertThrows(org.springframework.dao.DataIntegrityViolationException.class,
            () -> jdbc.update("update notifications_item set state = 'sent' where id = ?", id));
    }

    @Test
    void aRestoreHoldsEveryOpenNotificationAndTheirJobsSendNothingWhileANewEventStillMails() {
        Setup setup = setup();
        Browser lea = reader(setup);
        enable(setup, true, false, false, "de");
        // Waiting with its job queued, waiting after a failed attempt (its job waits to try again) and being sent.
        Object queued = items(ticketId(setup, ticket(setup, lea.id))).get(0).get("id");
        int closed;
        try (ServerSocket socket = new ServerSocket(0)) {
            closed = socket.getLocalPort();
        } catch (IOException unavailable) {
            throw new AssertionError(unavailable);
        }
        smtp(setup.mailbox(), setup.key().toLowerCase() + "@firma.example", closed);
        Object retrying = items(ticketId(setup, ticket(setup, lea.id))).get(0).get("id");
        assertTrue(assertInstanceOf(JobFailure.class, run(retrying, 1)) != null);
        assertEquals("pending", state(retrying));
        smtp(setup.mailbox(), setup.key().toLowerCase() + "@firma.example", MAIL.getSmtp().getPort());
        Object sending = items(ticketId(setup, ticket(setup, lea.id))).get(0).get("id");
        jdbc.update("update notifications_item set state = 'sending', attempts = 1 where id = ?", sending);
        Object sent = items(ticketId(setup, ticket(setup, lea.id))).get(0).get("id");
        assertNull(run(sent, 1));
        assertEquals("sent", state(sent));
        int before = receivedBy(lea.username + "@firma.example").size();

        // Rows of other tests of this class may still be open; the command holds every one of them, ours among them.
        int open = jdbc.queryForObject("select count(*) from notifications_item where state in ('pending', 'sending')", Integer.class);
        assertTrue(open >= 3);
        int held = new TransactionTemplate(transactions).execute(status ->
            context.getBean(taskmanager.notifications.NotificationsRestore.class).holdOpenNotifications(Instant.now()));
        assertEquals(open, held);
        assertEquals(0, jdbc.queryForObject("select count(*) from notifications_item where state in ('pending', 'sending')", Integer.class));
        for (Object id : List.of(queued, retrying, sending)) {
            assertEquals("uncertain", state(id));
            assertEquals("notifications.restored", reason(id));
        }
        assertEquals("sent", state(sent), "a notification that went out stays as it is");
        // The jobs that came back with the restored database run now: they find nothing to send, in every attempt.
        for (Object id : List.of(queued, retrying, sending)) {
            assertNull(run(id, 1));
            assertNull(run(id, 2));
            assertEquals("uncertain", state(id));
        }
        assertEquals(before, receivedBy(lea.username + "@firma.example").size(), "nothing was sent after the restore");
        // A new event after the restore is mailed as usual.
        Object fresh = items(ticketId(setup, ticket(setup, lea.id))).get(0).get("id");
        assertNull(run(fresh, 1));
        assertEquals("sent", state(fresh));
        assertEquals(before + 1, receivedBy(lea.username + "@firma.example").size());
    }
}
