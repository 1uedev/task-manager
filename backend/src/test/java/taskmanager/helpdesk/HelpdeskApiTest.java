package taskmanager.helpdesk;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.icegreen.greenmail.user.GreenMailUser;
import com.icegreen.greenmail.util.GreenMail;
import com.icegreen.greenmail.util.GreenMailUtil;
import com.icegreen.greenmail.util.ServerSetupTest;
import jakarta.mail.Flags;
import jakarta.mail.Folder;
import jakarta.mail.Session;
import jakarta.mail.Store;
import jakarta.mail.search.FlagTerm;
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
import java.util.ArrayList;
import java.time.Instant;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.StreamSupport;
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
import taskmanager.helpdesk.internal.MailIntake;
import taskmanager.helpdesk.internal.ScriptedMailbox;
import taskmanager.identity.account.AccountService;
import taskmanager.jobs.JobExecution;
import taskmanager.jobs.JobFailure;
import taskmanager.jobs.JobHandler;
import taskmanager.platform.AdministrationRight;
import taskmanager.platform.CompanyContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * TASK-057: the helpdesk intake through the real HTTP interface, a real IMAP server in the test process (GreenMail), the
 * real permissions, projects, tickets and files modules and a real PostgreSQL. A fetch is started directly instead of by
 * the job executor, so each test decides when mails arrive. Business actions and field rules are granted in the tables.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class HelpdeskApiTest {
    private static final String DATABASE = freshDatabase();
    private static final Path STORE = newStore();
    private static final String KEY = Base64.getEncoder().encodeToString("0123456789abcdef0123456789abcdef".getBytes(StandardCharsets.US_ASCII));
    private static final String STRONG = "Correct-Horse-Battery-9";
    private static final String MAIL_PASSWORD = "Mailbox-Secret-4711";
    private static final String AUTHSERV = "mx.firma.example";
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
            return Files.createTempDirectory("taskmanager-helpdesk-api");
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private static GreenMail startMailServer() {
        GreenMail server = new GreenMail(new com.icegreen.greenmail.util.ServerSetup[] {ServerSetupTest.IMAP.dynamicPort(),
            ServerSetupTest.SMTP.dynamicPort()});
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
        // Each answer of an SMTP server may take longer than opening the connection (TASK-062, C-F4). A held server waits
        // while the test runs whole jobs and the watch; sixty seconds leave room for a slow machine (TASK-064, H2).
        registry.add("taskmanager.helpdesk.smtp-timeout", () -> "60s");
        // Small batches, so that the tests see what lasts from one fetch to the next (TASK-059, F2).
        registry.add("taskmanager.helpdesk.batch", () -> "5");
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
    @Autowired MailIntake intake;

    /** Collects the answers of customers the notifications module listens to (TASK-194): its dedup key is the entry the event names. */
    @org.springframework.boot.test.context.TestConfiguration
    static class Answers {
        static final List<CustomerAnswered> SEEN = new java.util.concurrent.CopyOnWriteArrayList<>();

        @org.springframework.context.event.EventListener
        void customerAnswered(CustomerAnswered event) {
            SEEN.add(event);
        }
    }
    @Autowired org.springframework.context.ApplicationContext context;

    // ---------------------------------------------------------------- a minimal browser

    record Response(int status, String body, String etag) {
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
                return new Response(response.statusCode(), response.body(), response.headers().firstValue("ETag").orElse(null));
            } catch (IOException | InterruptedException e) {
                throw new IllegalStateException(e);
            }
        }

        Response get(String path) {
            return send("GET", path, null, null);
        }
    }

    private Browser person(AdministrationRight... rights) {
        var issued = accounts.create("test", "helpdesk-" + COUNTER.incrementAndGet(), null);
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
                    ? List.of("title", "description", "type", "status", "assignee", "attachments", "customer", "contact", "mail")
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

    /** A project with the given members, a mailbox account on the mail server and an administrator of the helpdesk. */
    private record Setup(UUID project, Browser admin, GreenMailUser account, String address, UUID mailbox, UUID customer, UUID contact,
            String contactAddress) {
    }

    private Setup setup(Browser... members) {
        int n = COUNTER.incrementAndGet();
        Browser admin = person(AdministrationRight.HELPDESK_MANAGE, AdministrationRight.PROJECTS_MANAGE);
        Response created = admin.send("POST", "/api/v1/projects", Map.of("key", "HD" + n, "name", "Support " + n), null);
        assertEquals(201, created.status(), created.body());
        UUID project = UUID.fromString(created.json().get("id").asString());
        String version = created.etag();
        for (Browser member : members) {
            Response added = admin.send("PUT", "/api/v1/projects/" + project + "/members/" + member.id, null, version);
            assertEquals(200, added.status(), added.body());
            version = added.etag();
        }
        String address = "support" + n + "@firma.example";
        GreenMailUser account = MAIL.setUser(address, "support" + n, MAIL_PASSWORD);
        Response customer = admin.send("POST", "/api/v1/helpdesk/customers", Map.of("name", "Nordwerk " + n, "projects", List.of(project)), null);
        assertEquals(201, customer.status(), customer.body());
        UUID customerId = UUID.fromString(customer.json().get("id").asString());
        String contactAddress = "lea" + n + "@nordwerk.example";
        Response contact = admin.send("POST", "/api/v1/helpdesk/contacts",
            Map.of("customerId", customerId, "name", "Lea Lang", "addresses", List.of(contactAddress.toUpperCase())), null);
        assertEquals(201, contact.status(), contact.body());
        assertEquals(contactAddress, contact.json().get("addresses").get(0).asString(), "addresses are stored in lower case");
        Response mailbox = admin.send("POST", "/api/v1/helpdesk/mailboxes", mailboxRequest("Support " + n, project, "support" + n,
            MAIL_PASSWORD, MAIL.getImap().getPort(), AUTHSERV), null);
        assertEquals(201, mailbox.status(), mailbox.body());
        return new Setup(project, admin, account, address, UUID.fromString(mailbox.json().get("id").asString()), customerId,
            UUID.fromString(contact.json().get("id").asString()), contactAddress);
    }

    private static Map<String, Object> mailboxRequest(String name, UUID project, String username, String password, int imapPort, String authserv) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("name", name);
        body.put("projectId", project);
        body.put("ticketType", "task");
        body.put("imapHost", "127.0.0.1");
        body.put("imapPort", imapPort);
        body.put("imapSecurity", "none");
        body.put("username", username);
        if (password != null) {
            body.put("password", password);
        }
        body.put("folder", "INBOX");
        if (authserv != null) {
            body.put("authservId", authserv);
        }
        return body;
    }

    // ---------------------------------------------------------------- mails

    private static String confirmed(String fromDomain) {
        return "Authentication-Results: " + AUTHSERV + "; spf=pass smtp.mailfrom=" + fromDomain + "; dkim=pass header.d=" + fromDomain
            + "; dmarc=pass (p=reject) header.from=" + fromDomain + "\r\n";
    }

    private static void deliver(Setup setup, String headers, String subject, String body) {
        String raw = headers + "From: Lea Lang <" + setup.contactAddress() + ">\r\nTo: " + setup.address() + "\r\nSubject: " + subject
            + "\r\nMessage-ID: <" + UUID.randomUUID() + "@nordwerk.example>\r\nDate: Wed, 28 Oct 2026 10:00:00 +0100\r\n"
            + "MIME-Version: 1.0\r\nContent-Type: text/plain; charset=UTF-8\r\n\r\n" + body + "\r\n";
        setup.account().deliver(GreenMailUtil.newMimeMessage(raw));
    }

    private static void deliverRaw(Setup setup, String raw) {
        setup.account().deliver(GreenMailUtil.newMimeMessage(raw));
    }

    private static String withFiles(String headers, String from, String to, String subject) {
        String pdf = Base64.getMimeEncoder().encodeToString("%PDF-1.4 Angebot".getBytes(StandardCharsets.US_ASCII));
        String exe = Base64.getMimeEncoder().encodeToString(new byte[] {'M', 'Z', 1, 2, 3});
        return headers + "From: " + from + "\r\nTo: " + to + "\r\nSubject: " + subject + "\r\nMessage-ID: <" + UUID.randomUUID()
            + "@nordwerk.example>\r\nMIME-Version: 1.0\r\nContent-Type: multipart/mixed; boundary=\"b1\"\r\n\r\n"
            + "--b1\r\nContent-Type: text/html; charset=UTF-8\r\n\r\n<p>Hallo <b>Support</b>,</p><script>alert(1)</script><p>bitte pr&uuml;fen.</p>\r\n"
            + "--b1\r\nContent-Type: application/pdf\r\nContent-Disposition: attachment; filename=\"angebot.pdf\"\r\nContent-Transfer-Encoding: base64\r\n\r\n" + pdf + "\r\n"
            + "--b1\r\nContent-Type: application/octet-stream\r\nContent-Disposition: attachment; filename=\"tool.exe\"\r\nContent-Transfer-Encoding: base64\r\n\r\n" + exe + "\r\n"
            + "--b1--\r\n";
    }

    private List<Map<String, Object>> messages(Setup setup) {
        return jdbc.queryForList("select * from helpdesk_message where mailbox_id = ? order by uid", setup.mailbox());
    }

    private long tickets(Setup setup) {
        return jdbc.queryForObject("select count(*) from ticket where project_id = ?", Long.class, setup.project());
    }

    private int unseen(Setup setup) throws Exception {
        Properties settings = new Properties();
        Store store = Session.getInstance(settings).getStore("imap");
        store.connect("127.0.0.1", MAIL.getImap().getPort(), setup.account().getLogin(), MAIL_PASSWORD);
        try {
            Folder folder = store.getFolder("INBOX");
            folder.open(Folder.READ_ONLY);
            int count = folder.search(new FlagTerm(new Flags(Flags.Flag.SEEN), false)).length;
            folder.close(false);
            return count;
        } finally {
            store.close();
        }
    }

    private Browser reviewer(Setup setup) {
        Browser reviewer = person();
        Response added = setup.admin().send("PUT", "/api/v1/projects/" + setup.project() + "/members/" + reviewer.id, null,
            setup.admin().get("/api/v1/projects/" + setup.project()).etag());
        assertEquals(200, added.status(), added.body());
        grant(reviewer.id, setup.project(), "helpdesk.review", "ticket.read", "ticket.edit", "READ:*", "WRITE:customer", "WRITE:contact");
        return reviewer;
    }

    // ---------------------------------------------------------------- the intake

    @Test
    void aConfirmedContactGetsExactlyOneTicketWithCustomerTextAndAttachments() throws Exception {
        Setup setup = setup();
        deliverRaw(setup, withFiles(confirmed("nordwerk.example"), "Lea Lang <" + setup.contactAddress() + ">", setup.address(), "Drucker defekt"));
        intake.fetch(setup.mailbox());

        List<Map<String, Object>> stored = messages(setup);
        assertEquals(1, stored.size());
        assertEquals("ticket", stored.get(0).get("state"));
        assertNull(stored.get(0).get("raw"), "the raw mail is dropped once it became a ticket");
        assertEquals(1, tickets(setup));
        Map<String, Object> ticket = jdbc.queryForMap("select * from ticket where project_id = ?", setup.project());
        assertEquals("Drucker defekt", ticket.get("title"));
        String description = (String) ticket.get("description");
        assertTrue(description.contains("Hallo Support,") && description.contains("bitte prüfen."), description);
        assertFalse(description.contains("alert") || description.contains("<"), "no markup and no script: " + description);
        assertEquals(new UUID(0, 0x4d41494cL), ticket.get("created_by"), "the intake is the actor");
        assertEquals(List.of("angebot.pdf"), jdbc.queryForList("select name from file_attachment where ticket_id = ?", String.class, ticket.get("id")));
        String notes = jdbc.queryForObject("select attachments::text from helpdesk_message where id = ?", String.class, stored.get(0).get("id"));
        assertTrue(notes.contains("attachment.type_blocked") && notes.contains("tool.exe"), notes);
        assertEquals(0, unseen(setup), "the mail is marked as seen");

        // A second fetch and a fetch that lost its position add nothing.
        intake.fetch(setup.mailbox());
        jdbc.update("update helpdesk_mailbox set last_uid = 0 where id = ?", setup.mailbox());
        intake.fetch(setup.mailbox());
        assertEquals(1, messages(setup).size());
        assertEquals(1, tickets(setup));

        // Customer, contact and mail are in the ticket and its history for a reader of these fields.
        Browser reader = reviewer(setup);
        long number = (Long) ticket.get("number");
        Response view = reader.get("/api/v1/projects/" + setup.project() + "/tickets/" + number + "/helpdesk");
        assertEquals(200, view.status(), view.body());
        assertEquals(setup.customer().toString(), view.json().get("customer").get("id").asString());
        assertEquals("Lea Lang", view.json().get("contact").get("name").asString());
        assertEquals("Drucker defekt", view.json().get("mails").get(0).get("subject").asString());
        Response history = reader.get("/api/v1/projects/" + setup.project() + "/tickets/" + number + "/history");
        List<String> fields = new ArrayList<>();
        history.json().forEach(entry -> entry.get("changes").forEach(change -> fields.add(change.get("field").asString())));
        assertTrue(fields.containsAll(List.of("customer", "contact", "mail", "attachments")), fields.toString());
    }

    @Test
    void twoFetchesAtTheSameTimeCreateOneTicketPerMail() throws Exception {
        Setup setup = setup();
        for (int i = 0; i < 3; i++) {
            deliver(setup, confirmed("nordwerk.example"), "Anfrage " + i, "Text " + i);
        }
        List<Future<Object>> runs = new ArrayList<>();
        for (int i = 0; i < 2; i++) {
            runs.add(POOL.submit((Callable<Object>) () -> {
                intake.fetch(setup.mailbox());
                return null;
            }));
        }
        for (Future<Object> run : runs) {
            run.get();
        }
        assertEquals(3, messages(setup).size());
        assertEquals(3, tickets(setup));
    }

    @Test
    void whatIsNotAConfirmedKnownContactWaitsForAPerson() {
        Setup setup = setup();
        // unknown sender
        deliverRaw(setup, confirmed("fremd.example") + "From: Max <max@fremd.example>\r\nTo: " + setup.address()
            + "\r\nSubject: Unbekannt\r\nMessage-ID: <u1@fremd.example>\r\n\r\nHallo\r\n");
        // known address, no confirmation at all: a forged From
        deliver(setup, "", "Gefälscht", "Bitte überweisen");
        // the own server says fail on top, a forged pass with the same id below
        deliver(setup, "Authentication-Results: " + AUTHSERV + "; dmarc=fail header.from=nordwerk.example\r\n" + confirmed("nordwerk.example"),
            "Doppelt", "Text");
        // pass for another domain than the From address
        deliver(setup, confirmed("andere.example"), "Andere Domain", "Text");
        // a contact of another customer in copy
        Response other = setup.admin().send("POST", "/api/v1/helpdesk/customers", Map.of("name", "Südtechnik " + COUNTER.incrementAndGet()), null);
        String mia = "mia" + COUNTER.incrementAndGet() + "@suedtechnik.example";
        assertEquals(201, setup.admin().send("POST", "/api/v1/helpdesk/contacts",
            Map.of("customerId", other.json().get("id").asString(), "name", "Mia", "addresses", List.of(mia)), null).status());
        deliver(setup, confirmed("nordwerk.example") + "Cc: " + mia + "\r\n", "Mit Kopie", "Text");
        intake.fetch(setup.mailbox());

        List<Map<String, Object>> stored = messages(setup);
        assertEquals(List.of("sender_unknown", "sender_unconfirmed", "sender_unconfirmed", "sender_unconfirmed", "foreign_customer"),
            stored.stream().map(row -> row.get("reason")).toList());
        assertTrue(stored.stream().allMatch(row -> row.get("state").equals("review") && row.get("raw") != null));
        assertEquals(0, tickets(setup));
    }

    @Test
    void automaticMailsGetNoTicketAndALargeMailWaitsWithoutContent() {
        Setup setup = setup();
        deliver(setup, confirmed("nordwerk.example") + "Auto-Submitted: auto-replied\r\n", "Abwesend", "Ich bin im Urlaub");
        deliver(setup, confirmed("nordwerk.example") + "Precedence: bulk\r\n", "Newsletter", "Angebote");
        jdbc.update("update helpdesk_mailbox set max_bytes = 600 where id = ?", setup.mailbox());
        deliver(setup, confirmed("nordwerk.example"), "=?UTF-8?Q?Gro=C3=9F?=", "x".repeat(2000));
        intake.fetch(setup.mailbox());

        List<Map<String, Object>> stored = messages(setup);
        assertEquals(List.of("automatic", "automatic", "review"), stored.stream().map(row -> row.get("state")).toList());
        assertEquals("too_large", stored.get(2).get("reason"));
        assertNull(stored.get(2).get("raw"));
        assertNull(stored.get(2).get("body"));
        assertEquals("Groß", stored.get(2).get("subject"));
        assertEquals(0, tickets(setup));
    }

    @Test
    void aNewUidValidityAddsNoDuplicatesAndLeavesANotice() throws Exception {
        Setup setup = setup();
        deliver(setup, confirmed("nordwerk.example"), "Erste", "Text");
        intake.fetch(setup.mailbox());
        assertEquals(1, tickets(setup));
        // The server reports another UIDVALIDITY than the stored one; the same mail must not arrive again.
        jdbc.update("update helpdesk_mailbox set uid_validity = uid_validity + 1 where id = ?", setup.mailbox());
        jdbc.update("update helpdesk_message set uid_validity = uid_validity + 1 where mailbox_id = ?", setup.mailbox());
        // The mail counts as unread again, as after a rebuild of the folder on the server.
        Store store = Session.getInstance(new Properties()).getStore("imap");
        store.connect("127.0.0.1", MAIL.getImap().getPort(), setup.account().getLogin(), MAIL_PASSWORD);
        Folder folder = store.getFolder("INBOX");
        folder.open(Folder.READ_WRITE);
        folder.setFlags(1, folder.getMessageCount(), new Flags(Flags.Flag.SEEN), false);
        folder.close(false);
        store.close();
        deliver(setup, confirmed("nordwerk.example"), "Zweite", "Text");
        intake.fetch(setup.mailbox());
        assertEquals(2, tickets(setup), "only the new mail became a ticket");
        Response list = setup.admin().get("/api/v1/helpdesk/mailboxes");
        JsonNode mailbox = find(list.json(), setup.mailbox());
        assertEquals("helpdesk.uidvalidity_changed", mailbox.get("status").get("notice").asString());
    }

    // ---------------------------------------------------------------- mailboxes and secrets

    @Test
    void thePasswordNeverLeavesTheServerAndFailuresShowInTheList() throws Exception {
        Setup setup = setup();
        Response list = setup.admin().get("/api/v1/helpdesk/mailboxes");
        assertEquals(200, list.status(), list.body());
        assertFalse(list.body().contains(MAIL_PASSWORD));
        assertFalse(list.body().contains("\"password\""), list.body());
        assertTrue(find(list.json(), setup.mailbox()).get("passwordSet").asBoolean());
        byte[] cipher = jdbc.queryForObject("select password_cipher from helpdesk_mailbox where id = ?", byte[].class, setup.mailbox());
        assertFalse(new String(cipher, StandardCharsets.ISO_8859_1).contains(MAIL_PASSWORD), "stored encrypted");
        String audit = String.join(" ", jdbc.queryForList("select coalesce(detail, '') from helpdesk_audit_event where target_id = ?", String.class, setup.mailbox()));
        assertFalse(audit.contains(MAIL_PASSWORD), audit);

        Response test = setup.admin().send("POST", "/api/v1/helpdesk/mailboxes/" + setup.mailbox() + "/test", null, null);
        assertEquals(200, test.status(), test.body());
        assertTrue(test.json().get("ok").asBoolean(), test.body());

        // A wrong password and an unreachable server are visible with their code.
        Map<String, Object> wrong = mailboxRequest("Falsch " + COUNTER.incrementAndGet(), setup.project(), setup.account().getLogin(), "nicht-richtig",
            MAIL.getImap().getPort(), AUTHSERV);
        UUID wrongId = UUID.fromString(setup.admin().send("POST", "/api/v1/helpdesk/mailboxes", wrong, null).json().get("id").asString());
        intake.fetch(wrongId);
        Map<String, Object> closed = mailboxRequest("Geschlossen " + COUNTER.incrementAndGet(), setup.project(), "x", "y", freePort(), null);
        UUID closedId = UUID.fromString(setup.admin().send("POST", "/api/v1/helpdesk/mailboxes", closed, null).json().get("id").asString());
        intake.fetch(closedId);
        JsonNode mailboxes = setup.admin().get("/api/v1/helpdesk/mailboxes").json();
        assertEquals("helpdesk.authentication_failed", find(mailboxes, wrongId).get("status").get("errorCode").asString());
        assertEquals("helpdesk.connection_failed", find(mailboxes, closedId).get("status").get("errorCode").asString());
        Response failed = setup.admin().send("POST", "/api/v1/helpdesk/mailboxes/" + wrongId + "/test", null, null);
        assertEquals("helpdesk.authentication_failed", failed.json().get("code").asString());
    }

    @Test
    void theAdministrationNeedsItsRightAndChecksItsInput() {
        Setup setup = setup();
        Browser stranger = person(AdministrationRight.PROJECTS_MANAGE);
        for (String path : List.of("/api/v1/helpdesk/customers", "/api/v1/helpdesk/contacts", "/api/v1/helpdesk/mailboxes", "/api/v1/helpdesk/status")) {
            Response refused = stranger.get(path);
            assertEquals(403, refused.status(), path);
            assertEquals("auth.forbidden", refused.code());
        }
        assertEquals(403, stranger.send("POST", "/api/v1/helpdesk/customers", Map.of("name", "X"), null).status());
        // An address belongs to one contact only.
        Response taken = setup.admin().send("POST", "/api/v1/helpdesk/contacts",
            Map.of("customerId", setup.customer(), "name", "Zweite Lea", "addresses", List.of(setup.contactAddress())), null);
        assertEquals(409, taken.status(), taken.body());
        assertEquals("contact.address_taken", taken.code());
        Response invalid = setup.admin().send("POST", "/api/v1/helpdesk/contacts",
            Map.of("customerId", setup.customer(), "name", "Ohne", "addresses", List.of("keine adresse")), null);
        assertEquals(400, invalid.status());
        Response type = setup.admin().send("POST", "/api/v1/helpdesk/mailboxes",
            Map.of("name", "Typ", "projectId", setup.project(), "ticketType", "unbekannt", "imapHost", "imap.example", "imapPort", 993,
                "imapSecurity", "tls", "username", "u"), null);
        assertEquals(400, type.status());
        assertTrue(type.body().contains("ticketType.unknown"), type.body());
        // A stale version is refused.
        Response customers = setup.admin().get("/api/v1/helpdesk/customers");
        Response stale = setup.admin().send("PUT", "/api/v1/helpdesk/customers/" + setup.customer(), Map.of("name", "Neu", "projects", List.of()), "\"99\"");
        assertEquals(412, stale.status(), customers.body());
    }

    // ---------------------------------------------------------------- the review queue

    @Test
    void theReviewQueueBelongsToTheReviewersOfTheProject() {
        Browser outsider = person();
        Setup setup = setup(outsider);
        grant(outsider.id, setup.project(), "ticket.read", "READ:*");
        Browser reviewer = reviewer(setup);
        deliverRaw(setup, withFiles("", "Max <max@unbekannt.example>", setup.address(), "Bitte helfen"));
        deliver(setup, "", "Zweite", "Text");
        intake.fetch(setup.mailbox());
        List<Map<String, Object>> stored = messages(setup);
        UUID first = (UUID) stored.get(0).get("id");
        UUID second = (UUID) stored.get(1).get("id");

        assertEquals(0, outsider.get("/api/v1/helpdesk/inbox").json().size(), "a member without helpdesk.review sees nothing");
        assertEquals(404, outsider.get("/api/v1/helpdesk/inbox/" + first).status());
        assertEquals(404, outsider.send("POST", "/api/v1/helpdesk/inbox/" + first + "/discard", Map.of("reason", "x"), "\"1\"").status());

        Response list = reviewer.get("/api/v1/helpdesk/inbox");
        assertEquals(2, list.json().size(), list.body());
        assertTrue(list.json().get(0).get("body").isNull(), "the list carries no text");
        assertEquals(2, reviewer.get("/api/v1/helpdesk/inbox/summary").json().get("review").asLong());
        Response detail = reviewer.get("/api/v1/helpdesk/inbox/" + first);
        assertEquals("sender_unknown", detail.json().get("reason").asString());
        assertTrue(detail.json().get("body").asString().contains("Hallo Support"));
        Response candidates = reviewer.get("/api/v1/helpdesk/inbox/" + first + "/candidates");
        assertEquals(setup.contact().toString(), candidates.json().get(0).get("contactId").asString());

        // A ticket with the contact; the second attempt and a stale version create nothing.
        Response ticket = reviewer.send("POST", "/api/v1/helpdesk/inbox/" + first + "/ticket", Map.of("contactId", setup.contact()), detail.etag());
        assertEquals(200, ticket.status(), ticket.body());
        long number = ticket.json().get("number").asLong();
        assertEquals(1, StreamSupport.stream(ticket.json().get("attachments").spliterator(), false).filter(a -> !a.get("attachmentId").isNull()).count());
        Response again = reviewer.send("POST", "/api/v1/helpdesk/inbox/" + first + "/ticket", Map.of(), detail.etag());
        assertEquals(409, again.status());
        assertEquals("helpdesk.message_processed", again.code());
        assertEquals(1, tickets(setup));
        Response view = reviewer.get("/api/v1/projects/" + setup.project() + "/tickets/" + number + "/helpdesk");
        assertEquals("Lea Lang", view.json().get("contact").get("name").asString());
        Map<String, Object> created = jdbc.queryForMap("select created_by from ticket where project_id = ? and number = ?", setup.project(), number);
        assertEquals(reviewer.id, created.get("created_by"), "the person who processed the mail is the actor");

        Response stale = reviewer.send("POST", "/api/v1/helpdesk/inbox/" + second + "/discard", Map.of("reason", "Spam"), "\"7\"");
        assertEquals(412, stale.status());
        Response noReason = reviewer.send("POST", "/api/v1/helpdesk/inbox/" + second + "/discard", Map.of("reason", " "), "\"1\"");
        assertEquals(400, noReason.status());
        Response discarded = reviewer.send("POST", "/api/v1/helpdesk/inbox/" + second + "/discard", Map.of("reason", "Spam"), "\"1\"");
        assertEquals(200, discarded.status(), discarded.body());
        assertEquals("discarded", discarded.json().get("state").asString());
        assertEquals(0, reviewer.get("/api/v1/helpdesk/inbox").json().size());
        assertEquals(1, reviewer.get("/api/v1/helpdesk/inbox?state=discarded").json().size());
        assertNull(jdbc.queryForObject("select raw from helpdesk_message where id = ?", byte[].class, second));
        assertEquals(List.of("message.ticket_created", "message.discarded"),
            jdbc.queryForList("select operation from helpdesk_audit_event where target_id in (?, ?) order by id", String.class, first, second));
    }

    @Test
    void customerContactAndMailFollowTheFieldRules() {
        Setup setup = setup();
        deliver(setup, confirmed("nordwerk.example"), "Feldrechte", "Text");
        intake.fetch(setup.mailbox());
        long number = jdbc.queryForObject("select number from ticket where project_id = ?", Long.class, setup.project());
        Browser limited = person();
        assertEquals(200, setup.admin().send("PUT", "/api/v1/projects/" + setup.project() + "/members/" + limited.id, null,
            setup.admin().get("/api/v1/projects/" + setup.project()).etag()).status());
        grant(limited.id, setup.project(), "ticket.read", "ticket.edit", "READ:title", "READ:customer");
        String base = "/api/v1/projects/" + setup.project() + "/tickets/" + number;
        Response view = limited.get(base + "/helpdesk");
        assertEquals(200, view.status(), view.body());
        assertEquals("Nordwerk", view.json().get("customer").get("name").asString().substring(0, 8));
        assertTrue(view.json().get("contact").isNull());
        assertTrue(view.json().get("mails").isNull());
        assertEquals(List.of("customer"), StreamSupport.stream(view.json().get("readable").spliterator(), false).map(JsonNode::asString).toList());
        Response history = limited.get(base + "/history");
        assertFalse(history.body().contains("\"contact\"") || history.body().contains("\"mail\""), history.body());
        assertTrue(history.body().contains("\"customer\""), history.body());
        // Without a write rule nothing changes.
        Response change = limited.send("PUT", base + "/helpdesk/customer", Map.of(), null);
        assertEquals(403, change.status());
        // Someone outside the project does not see the ticket at all.
        assertEquals(404, person().get(base + "/helpdesk").status());

        // An editor clears the contact and gets an entry in the history.
        Browser editor = reviewer(setup);
        Response cleared = editor.send("PUT", base + "/helpdesk/customer", Map.of("customerId", setup.customer()), null);
        assertEquals(200, cleared.status(), cleared.body());
        assertTrue(cleared.json().get("contact").isNull());
        Response foreign = editor.send("PUT", base + "/helpdesk/customer", Map.of("customerId", setup.customer(), "contactId", UUID.randomUUID()), null);
        assertEquals(400, foreign.status());
        assertNotNull(jdbc.queryForObject("select count(*) from ticket_change where field = 'contact' and old_value is not null and new_value is null",
            Long.class));
    }

    // ---------------------------------------------------------------- corrections after the review (TASK-059)

    /** F2: the comparison after a new UIDVALIDITY lasts across batches; with batches of five, the sixth mail is compared too. */
    @Test
    void theComparisonAfterANewUidValidityLastsAcrossBatches() throws Exception {
        Setup setup = setup();
        for (int i = 0; i < 6; i++) {
            deliver(setup, confirmed("nordwerk.example"), "Mail " + i, "Text");
        }
        intake.fetch(setup.mailbox());
        intake.fetch(setup.mailbox());
        assertEquals(6, tickets(setup));
        jdbc.update("update helpdesk_mailbox set uid_validity = uid_validity + 1 where id = ?", setup.mailbox());
        jdbc.update("update helpdesk_message set uid_validity = uid_validity + 1 where mailbox_id = ?", setup.mailbox());
        markAllUnseen(setup);
        intake.fetch(setup.mailbox());
        assertEquals(6, tickets(setup));
        // The second batch is still compared, also after a restart of the process in between.
        intake.fetch(setup.mailbox());
        assertEquals(6, tickets(setup), "no mail became a ticket twice");
        deliver(setup, confirmed("nordwerk.example"), "Neu", "Text");
        intake.fetch(setup.mailbox());
        assertEquals(7, tickets(setup), "a new mail after the comparison becomes a ticket");
        assertNull(jdbc.queryForObject("select compare_until from helpdesk_mailbox where id = ?", Long.class, setup.mailbox()));
    }

    /** F3: after a change of the account, a mail with the same UIDVALIDITY and UID as an old one is still taken. */
    @Test
    void aChangedAccountIsANewSourceWhoseMailsAreNotTakenForOldOnes() throws Exception {
        Setup setup = setup();
        Setup other = setup();
        deliver(setup, confirmed("nordwerk.example"), "Altes Konto", "Text");
        intake.fetch(setup.mailbox());
        // The new account holds a mail of the contact of the first setup.
        deliver(other, confirmed("nordwerk.example"), "Neues Konto", "Text");
        long[] origin = firstOrigin(other);
        // Two accounts may report the same UIDVALIDITY and UID; the fixture makes it certain.
        jdbc.update("update helpdesk_message set uid_validity = ?, uid = ? where mailbox_id = ?", origin[0], origin[1], setup.mailbox());
        Response change = setup.admin().send("PUT", "/api/v1/helpdesk/mailboxes/" + setup.mailbox(), mailboxRequest("Gewechselt "
            + COUNTER.incrementAndGet(), setup.project(), other.account().getLogin(), MAIL_PASSWORD, MAIL.getImap().getPort(), AUTHSERV), "\"1\"");
        assertEquals(200, change.status(), change.body());
        intake.fetch(setup.mailbox());
        List<Map<String, Object>> messages = messages(setup);
        assertEquals(2, messages.size(), "the mail of the new account arrived");
        assertEquals(List.of(1, 2), messages.stream().map(row -> (Integer) row.get("source")).sorted().toList());
        // The sender of the new mail is a contact of a customer not released for this project; it waits for a person.
        assertEquals("customer_not_released", messages.stream().filter(row -> row.get("source").equals(2)).findFirst().orElseThrow().get("reason"));
    }

    /** F1: a mail server that repeats the login in its answer does not bring the password into the log. */
    @Test
    void aMailServerThatRepeatsThePasswordDoesNotBringItIntoTheLog() throws Exception {
        Setup setup = setup();
        var capture = new ch.qos.logback.core.read.ListAppender<ch.qos.logback.classic.spi.ILoggingEvent>();
        capture.start();
        var log = (ch.qos.logback.classic.Logger) org.slf4j.LoggerFactory.getLogger("taskmanager.helpdesk");
        log.addAppender(capture);
        try (ServerSocket server = new ServerSocket(0)) {
            server.setSoTimeout(15_000);
            Future<Object> peer = POOL.submit((Callable<Object>) () -> {
                for (int n = 0; n < 2; n++) {
                    try (var socket = server.accept()) {
                        socket.setSoTimeout(10_000);
                        var reader = new java.io.BufferedReader(new java.io.InputStreamReader(socket.getInputStream(), StandardCharsets.US_ASCII));
                        var writer = new java.io.PrintWriter(new java.io.OutputStreamWriter(socket.getOutputStream(), StandardCharsets.US_ASCII), true);
                        writer.print("* OK synthetic IMAP\r\n");
                        writer.flush();
                        for (String line; (line = reader.readLine()) != null;) {
                            String tag = line.split(" ")[0];
                            if (line.toUpperCase(java.util.Locale.ROOT).contains("CAPABILITY")) {
                                writer.print("* CAPABILITY IMAP4rev1\r\n" + tag + " OK done\r\n");
                            } else if (line.toUpperCase(java.util.Locale.ROOT).contains("LOGIN")) {
                                writer.print(tag + " NO rejected " + line + "\r\n");
                                writer.flush();
                                break;
                            } else {
                                writer.print(tag + " OK\r\n");
                            }
                            writer.flush();
                        }
                    }
                }
                return null;
            });
            jdbc.update("update helpdesk_mailbox set imap_port = ? where id = ?", server.getLocalPort(), setup.mailbox());
            Response test = setup.admin().send("POST", "/api/v1/helpdesk/mailboxes/" + setup.mailbox() + "/test", null, null);
            assertEquals("helpdesk.authentication_failed", test.json().get("code").asString(), test.body());
            intake.fetch(setup.mailbox());
            peer.get(20, java.util.concurrent.TimeUnit.SECONDS);
            List<String> lines = capture.list.stream().map(event -> event.getFormattedMessage()
                + (event.getThrowableProxy() == null ? "" : event.getThrowableProxy().getMessage())).toList();
            assertTrue(lines.stream().filter(line -> line.contains("helpdesk.authentication_failed")).count() >= 2, lines.toString());
            assertTrue(lines.stream().noneMatch(line -> line.contains(MAIL_PASSWORD)), lines.toString());
        } finally {
            log.detachAppender(capture);
            capture.stop();
        }
    }

    /** F4: the choice of customers carries contacts only for whoever may read and write the contact. */
    @Test
    void theChoiceOfCustomersShowsContactsOnlyWithTheirRules() {
        Setup setup = setup();
        deliver(setup, confirmed("nordwerk.example"), "Auswahl", "Text");
        intake.fetch(setup.mailbox());
        long number = jdbc.queryForObject("select number from ticket where project_id = ?", Long.class, setup.project());
        String base = "/api/v1/projects/" + setup.project() + "/tickets/" + number + "/helpdesk";
        Browser limited = member(setup);
        grant(limited.id, setup.project(), "ticket.read", "ticket.edit", "READ:title", "READ:customer", "WRITE:customer");
        assertTrue(limited.get(base).json().get("contact").isNull());
        Response options = limited.get(base + "/options");
        assertEquals(200, options.status(), options.body());
        assertFalse(options.body().contains(setup.contactAddress()), options.body());
        assertEquals(0, options.json().get(0).get("contacts").size());
        // Reading without writing the contact does not list them either.
        Browser reader = member(setup);
        grant(reader.id, setup.project(), "ticket.read", "ticket.edit", "READ:title", "READ:customer", "READ:contact", "WRITE:customer");
        assertFalse(reader.get(base + "/options").body().contains(setup.contactAddress()));
        // Writing the customer without reading it is refused.
        Browser blind = member(setup);
        grant(blind.id, setup.project(), "ticket.read", "ticket.edit", "READ:title", "WRITE:customer");
        assertEquals(403, blind.get(base + "/options").status());
        // With both rules for the contact the contacts are there.
        Response full = reviewer(setup).get(base + "/options");
        assertTrue(full.body().contains(setup.contactAddress()), full.body());
    }

    /** F5: a contact of another customer counts at any position among the recipients, and too many recipients wait for a person. */
    @Test
    void everyRecipientCountsForTheCheckOfOtherCustomers() {
        Setup setup = setup();
        Setup other = setup();
        String fifty = java.util.stream.IntStream.range(0, 50).mapToObj(i -> "n" + i + "@unbekannt.example")
            .collect(java.util.stream.Collectors.joining(", "));
        deliver(setup, confirmed("nordwerk.example") + "Cc: " + fifty + ", " + other.contactAddress() + "\r\n", "Empfaenger 51", "Text");
        String thousand = java.util.stream.IntStream.range(0, 1_001).mapToObj(i -> "m" + i + "@unbekannt.example")
            .collect(java.util.stream.Collectors.joining(", "));
        deliver(setup, confirmed("nordwerk.example") + "Cc: " + thousand + "\r\n", "Zu viele", "Text");
        intake.fetch(setup.mailbox());
        List<Map<String, Object>> messages = messages(setup);
        assertEquals(List.of("foreign_customer", "recipients_incomplete"), messages.stream().map(row -> row.get("reason")).toList());
        assertTrue(messages.get(0).get("cc_addresses").toString().contains(other.contactAddress()));
        assertEquals(0, tickets(setup));
    }

    /**
     * R1 of the review of TASK-059: a fetch that still reads the old UIDVALIDITY when another fetch starts the folder over, and
     * its release after a third fetch moved on, leave the position of the new UIDVALIDITY where it is; the next mail is taken.
     */
    @Test
    void aFetchOfTheOldUidValidityDoesNotMoveThePositionOfTheNewOne() throws Exception {
        Setup setup = setup();
        jdbc.update("update helpdesk_mailbox set uid_validity = 100, last_uid = 0 where id = ?", setup.mailbox());
        var oldRead = new java.util.concurrent.CountDownLatch(1);
        var oldGo = new java.util.concurrent.CountDownLatch(1);
        ScriptedMailbox old = new ScriptedMailbox(100).put(100, scripted(setup, "alt-100", ""))
            .beforeFetch(uid -> { oldRead.countDown(); hold(oldGo); });
        var newRead = new java.util.concurrent.CountDownLatch(1);
        var newGo = new java.util.concurrent.CountDownLatch(1);
        ScriptedMailbox current = new ScriptedMailbox(200).put(1, scripted(setup, "neu-1", "")).put(2, scripted(setup, "neu-2", ""));
        Future<?> first = POOL.submit(() -> old.intake(context, 1).fetch(setup.mailbox()));
        Future<?> third = null;
        try {
            hold(oldRead);
            current.intake(context, 1).fetch(setup.mailbox());
            current.beforeFetch(uid -> { newRead.countDown(); hold(newGo); });
            third = POOL.submit(() -> current.intake(context, 1).fetch(setup.mailbox()));
            hold(newRead);
            oldGo.countDown();
            first.get(20, java.util.concurrent.TimeUnit.SECONDS);
            newGo.countDown();
            third.get(20, java.util.concurrent.TimeUnit.SECONDS);
        } finally {
            oldGo.countDown();
            newGo.countDown();
        }
        Map<String, Object> state = jdbc.queryForMap("select uid_validity, last_uid from helpdesk_mailbox where id = ?", setup.mailbox());
        assertEquals(200L, state.get("uid_validity"));
        assertEquals(2L, state.get("last_uid"), "the old fetch did not move the position of the new UIDVALIDITY");
        current.beforeFetch(uid -> { }).put(3, scripted(setup, "neu-3", ""));
        current.intake(context, 5).fetch(setup.mailbox());
        assertTrue(current.seen(3), "the next mail is taken");
        // The overtaken fetch of the old UIDVALIDITY recorded nothing (TASK-061, S1); the folder holds the mail again under the new one.
        assertEquals(3, messages(setup).size());
        assertFalse(old.seen(100));
        assertEquals(3L, jdbc.queryForObject("select last_uid from helpdesk_mailbox where id = ?", Long.class, setup.mailbox()));
    }

    /** R1: two fetches that see the same new UIDVALIDITY start the folder over once; the second ends without writing. */
    @Test
    void twoFetchesThatSeeTheSameNewUidValidityStartTheFolderOverOnce() throws Exception {
        Setup setup = setup();
        jdbc.update("update helpdesk_mailbox set uid_validity = 100, last_uid = 5 where id = ?", setup.mailbox());
        // Both fetches read the old state before either starts the folder over.
        var both = new java.util.concurrent.CountDownLatch(2);
        ScriptedMailbox current = new ScriptedMailbox(200).put(1, scripted(setup, "gleich-1", "")).put(2, scripted(setup, "gleich-2", ""))
            .beforeOpen(() -> { both.countDown(); hold(both); });
        Future<?> a = POOL.submit(() -> current.intake(context, 5).fetch(setup.mailbox()));
        Future<?> b = POOL.submit(() -> current.intake(context, 5).fetch(setup.mailbox()));
        a.get(20, java.util.concurrent.TimeUnit.SECONDS);
        b.get(20, java.util.concurrent.TimeUnit.SECONDS);
        assertEquals(2, messages(setup).size());
        assertEquals(2, tickets(setup));
        Map<String, Object> state = jdbc.queryForMap("select source, uid_validity, last_uid from helpdesk_mailbox where id = ?", setup.mailbox());
        assertEquals(2, state.get("source"), "one start over, one new source");
        assertEquals(200L, state.get("uid_validity"));
        assertEquals(2L, state.get("last_uid"));
        assertEquals(1L, jdbc.queryForObject("select count(*) from helpdesk_audit_event where target_id = ? and operation = 'mailbox.uidvalidity_changed'",
            Long.class, setup.mailbox()));
    }

    /**
     * S1 of the review of TASK-060: the same mail, read by a fetch of the old UIDVALIDITY that is overtaken by a start over of
     * the folder, becomes one ticket. The overtaken fetch writes neither mail nor ticket; in the other order the new fetch
     * recognizes the mail by its Message-ID.
     */
    @Test
    void theSameMailInTheOldAndTheNewUidValidityBecomesOneTicket() throws Exception {
        Setup setup = setup();
        jdbc.update("update helpdesk_mailbox set uid_validity = 100, last_uid = 0 where id = ?", setup.mailbox());
        byte[] mail = scripted(setup, "dieselbe", "");
        var oldRead = new java.util.concurrent.CountDownLatch(1);
        var oldGo = new java.util.concurrent.CountDownLatch(1);
        ScriptedMailbox old = new ScriptedMailbox(100).put(100, mail).beforeFetch(uid -> { oldRead.countDown(); hold(oldGo); });
        Future<?> overtaken = POOL.submit(() -> old.intake(context, 5).fetch(setup.mailbox()));
        try {
            hold(oldRead);
            new ScriptedMailbox(200).put(1, mail).intake(context, 5).fetch(setup.mailbox());
            assertEquals(1, tickets(setup));
        } finally {
            oldGo.countDown();
        }
        overtaken.get(20, java.util.concurrent.TimeUnit.SECONDS);
        assertEquals(1, tickets(setup), "the overtaken fetch wrote no second ticket");
        assertEquals(1, messages(setup).size(), "nor a second mail");
        assertFalse(old.seen(100), "and did not mark the mail as seen");

        // The other order: the old fetch records first, the new one recognizes the mail.
        Setup other = setup();
        jdbc.update("update helpdesk_mailbox set uid_validity = 100, last_uid = 0 where id = ?", other.mailbox());
        byte[] again = scripted(other, "zuerst-alt", "");
        new ScriptedMailbox(100).put(100, again).intake(context, 5).fetch(other.mailbox());
        new ScriptedMailbox(200).put(1, again).intake(context, 5).fetch(other.mailbox());
        assertEquals(1, tickets(other));
        assertEquals(1, messages(other).size());
    }

    /** H1 of the review of TASK-060: a mail too large to fetch is read only by its header and waits with its reason. */
    @Test
    void aMailTooLargeToFetchIsReadByItsHeader() {
        Setup setup = setup();
        Setup other = setup();
        jdbc.update("update helpdesk_mailbox set max_bytes = 600 where id = ?", setup.mailbox());
        String text = "x".repeat(1_000);
        byte[] large = (new String(scripted(setup, "gross", "Cc: Outer: Inner: " + other.contactAddress() + ";;\r\n"), StandardCharsets.UTF_8)
            + text).getBytes(StandardCharsets.UTF_8);
        ScriptedMailbox folder = new ScriptedMailbox(100).put(1, large);
        folder.intake(context, 5).fetch(setup.mailbox());
        List<Map<String, Object>> messages = messages(setup);
        assertEquals(1, messages.size());
        assertEquals("too_large", messages.get(0).get("reason"));
        assertNull(messages.get(0).get("body"), "only the header was read");
        assertTrue(folder.seen(1));
        assertEquals(0, tickets(setup));
    }

    /** S2 of the review of TASK-060: a broken group that could hide a contact of another customer keeps the mail in the queue. */
    @Test
    void aBrokenGroupKeepsTheMailInTheQueue() {
        Setup setup = setup();
        Setup other = setup();
        ScriptedMailbox folder = new ScriptedMailbox(100)
            .put(1, scripted(setup, "verschachtelt", "Cc: Outer: Inner: " + other.contactAddress() + ";;\r\n"))
            .put(2, scripted(setup, "ohne-ende", "Cc: MissingEnd: " + other.contactAddress() + "\r\n"))
            .put(3, scripted(setup, "offener-name", "To: Broken: \"unterminated <" + other.contactAddress() + ">;\r\n"));
        folder.intake(context, 5).fetch(setup.mailbox());
        assertEquals(List.of("recipients_incomplete", "recipients_incomplete", "recipients_incomplete"),
            messages(setup).stream().map(row -> row.get("reason")).toList());
        assertEquals(0, tickets(setup));
    }

    /** R2 of the review of TASK-059: a contact of another customer inside a group of To or Cc keeps the mail in the queue. */
    @Test
    void aContactOfAnotherCustomerInsideAGroupCounts() {
        Setup setup = setup();
        Setup other = setup();
        ScriptedMailbox folder = new ScriptedMailbox(100)
            .put(1, scripted(setup, "gruppe-cc", "Cc: Support-Team: " + other.contactAddress() + ";\r\n"))
            .put(2, scripted(setup, "gruppe-to", "To: Alle: kollege@unbekannt.example, Lea <" + other.contactAddress().toUpperCase() + ">;\r\n"))
            .put(3, scripted(setup, "leere-gruppe", "Cc: Niemand:;, kollege@unbekannt.example\r\n"));
        folder.intake(context, 5).fetch(setup.mailbox());
        List<Map<String, Object>> messages = messages(setup);
        assertEquals(java.util.Arrays.asList("foreign_customer", "foreign_customer", null), messages.stream().map(row -> row.get("reason")).toList());
        assertEquals(other.contactAddress(), messages.get(0).get("cc_addresses"), "the members of a group are its addresses");
        assertEquals(1, tickets(setup), "only the mail without a foreign contact gets a ticket");
    }

    /** R3 of the review of TASK-059: the limit of recipients holds for To and Cc of a mail together. */
    @Test
    void theLimitOfRecipientsHoldsForToAndCcTogether() {
        Setup setup = setup();
        // The fixture writes one To address of its own.
        deliver(setup, confirmed("nordwerk.example") + "Cc: " + unknown("a", 1_000) + "\r\n", "1001 gesamt", "Text");
        deliver(setup, confirmed("nordwerk.example") + "Cc: " + unknown("b", 999) + "\r\n", "1000 gesamt", "Text");
        deliver(setup, confirmed("nordwerk.example") + "To: " + unknown("c", 500) + "\r\nCc: " + unknown("d", 500) + "\r\n", "Geteilt", "Text");
        intake.fetch(setup.mailbox());
        List<Map<String, Object>> messages = messages(setup);
        assertEquals(java.util.Arrays.asList("recipients_incomplete", null, "recipients_incomplete"),
            messages.stream().map(row -> row.get("reason")).toList());
        assertEquals(1, tickets(setup));
    }

    // ---------------------------------------------------------------- replies (TASK-058)

    /** A member who may send replies in the project of the setup: helpdesk.reply and the read rules of every field. */
    private Browser replier(Setup setup) {
        Browser replier = member(setup);
        grant(replier.id, setup.project(), "helpdesk.reply", "ticket.read", "READ:*");
        return replier;
    }

    /** Gives the mailbox of the setup an SMTP server, here GreenMail or a scripted one, and its address. */
    private void smtp(Setup setup, int port) {
        jdbc.update("update helpdesk_mailbox set smtp_host = '127.0.0.1', smtp_port = ?, smtp_security = 'none', address = ? where id = ?",
            port, setup.address(), setup.mailbox());
    }

    /** A ticket from a mail of the confirmed contact; returns its number and the Message-ID of the mail. */
    private Object[] ticketFromMail(Setup setup, String subject) {
        String messageId = "<" + UUID.randomUUID() + "@nordwerk.example>";
        deliverRaw(setup, confirmed("nordwerk.example") + "From: Lea Lang <" + setup.contactAddress() + ">\r\nTo: " + setup.address()
            + "\r\nSubject: " + subject + "\r\nMessage-ID: " + messageId + "\r\nDate: Wed, 28 Oct 2026 10:00:00 +0100\r\n"
            + "MIME-Version: 1.0\r\nContent-Type: text/plain; charset=UTF-8\r\n\r\nBitte helfen.\r\n");
        intake.fetch(setup.mailbox());
        long number = jdbc.queryForObject("select number from ticket where project_id = ? order by number desc limit 1", Long.class, setup.project());
        return new Object[] {number, messageId};
    }

    private String ticketPath(Setup setup, long number) {
        return "/api/v1/projects/" + setup.project() + "/tickets/" + number + "/helpdesk";
    }

    private Response reply(Browser browser, Setup setup, long number, String body) {
        return browser.send("POST", ticketPath(setup, number) + "/replies",
            Map.of("mailboxId", setup.mailbox(), "subject", "Re: Anfrage", "body", body), null);
    }

    private JobHandler replyHandler() {
        return context.getBeansOfType(JobHandler.class).values().stream().filter(h -> h.kind().equals("helpdesk.reply")).findFirst().orElseThrow();
    }

    /** Runs the current job of the reply as the executor would, in the given attempt, with the payload the job carries. */
    private RuntimeException runReplyJob(UUID reply, int attempt) {
        Map<String, Object> job = jdbc.queryForMap("select j.id, j.company_id, j.max_attempts, j.payload::text as payload from job j"
            + " join helpdesk_reply r on r.job_id = j.id where r.id = ?", reply);
        Map<String, String> payload = new LinkedHashMap<>();
        JSON.readTree((String) job.get("payload")).properties().forEach(entry -> payload.put(entry.getKey(), entry.getValue().asString()));
        try {
            replyHandler().handle(new JobExecution((UUID) job.get("id"), (UUID) job.get("company_id"), "helpdesk.reply",
                payload, attempt, (Integer) job.get("max_attempts"), attempt > 1));
            return null;
        } catch (RuntimeException failure) {
            return failure;
        } catch (Exception unexpected) {
            throw new AssertionError(unexpected);
        }
    }

    /** A sent reply takes the next position of its ticket in the portal conversation (TASK-080, F2). */
    private void assertPortalPosition(UUID reply) {
        assertEquals(Boolean.TRUE, jdbc.queryForObject("""
                select r.portal_position is not null and r.portal_position <= p.position
                from helpdesk_reply r join helpdesk_portal_position p on p.ticket_id = r.ticket_id where r.id = ?
                """, Boolean.class, reply));
    }

    private String replyState(UUID reply) {
        return jdbc.queryForObject("select state from helpdesk_reply where id = ?", String.class, reply);
    }

    private List<jakarta.mail.internet.MimeMessage> receivedBy(String address) {
        List<jakarta.mail.internet.MimeMessage> result = new ArrayList<>();
        for (jakarta.mail.internet.MimeMessage message : MAIL.getReceivedMessages()) {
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

    @Test
    void aConfirmedReplyIsSentOnceWithTheHeadersOfItsThread() throws Exception {
        Setup setup = setup();
        smtp(setup, MAIL.getSmtp().getPort());
        Object[] ticket = ticketFromMail(setup, "Drucker defekt");
        long number = (Long) ticket[0];
        Browser replier = replier(setup);

        Response view = replier.get(ticketPath(setup, number));
        assertTrue(view.json().get("replyAllowed").asBoolean(), view.body());
        Response form = replier.get(ticketPath(setup, number) + "/reply");
        assertEquals(200, form.status(), form.body());
        assertEquals("Re: Drucker defekt", form.json().get("subject").asString());
        assertEquals(setup.mailbox().toString(), form.json().get("suggestedMailbox").asString());
        assertEquals(setup.contactAddress(), form.json().get("recipients").get(0).asString());

        Response sent = reply(replier, setup, number, "Wir kümmern uns darum.");
        assertEquals(201, sent.status(), sent.body());
        assertEquals("pending", sent.json().get("state").asString());
        UUID reply = UUID.fromString(sent.json().get("id").asString());
        assertEquals(1, jdbc.queryForObject("select count(*) from job where kind = 'helpdesk.reply' and payload->>'reply' = ?", Long.class,
            reply.toString()), "exactly one send job, written with the reply");
        assertEquals(0, receivedBy(setup.contactAddress()).size(), "nothing is sent before the job runs");

        assertNull(runReplyJob(reply, 1));
        assertEquals("sent", replyState(reply));
        assertPortalPosition(reply);
        List<jakarta.mail.internet.MimeMessage> received = receivedBy(setup.contactAddress());
        assertEquals(1, received.size());
        jakarta.mail.internet.MimeMessage mail = received.get(0);
        assertEquals("Re: Anfrage", mail.getSubject());
        assertEquals(setup.address(), ((jakarta.mail.internet.InternetAddress) mail.getFrom()[0]).getAddress());
        assertEquals(ticket[1], mail.getHeader("In-Reply-To")[0]);
        assertEquals("<" + reply + "@firma.example>", mail.getMessageID());
        assertNull(mail.getHeader("Auto-Submitted"), "a reply of a person is no automatic mail");
        assertTrue(GreenMailUtil.getBody(mail).contains("Wir k"), GreenMailUtil.getBody(mail));

        // The job running again, after a lost outcome or a retry by the administration, sends nothing.
        assertNull(runReplyJob(reply, 2));
        assertEquals(1, receivedBy(setup.contactAddress()).size());

        // The reply is in the ticket and in its history.
        Response after = replier.get(ticketPath(setup, number));
        assertEquals("sent", after.json().get("replies").get(0).get("state").asString());
        Response history = replier.get("/api/v1/projects/" + setup.project() + "/tickets/" + number + "/history");
        assertTrue(history.body().contains(reply.toString()), history.body());
        assertEquals(List.of("reply.confirmed"), jdbc.queryForList("select operation from helpdesk_audit_event where target_id = ?", String.class, reply));
    }

    // ---------------------------------------------------------------- mail template (TASK-082)

    /** The parts of a sent mail: the plain text, the HTML and the embedded logo, if any. */
    private record MailParts(String text, String html, jakarta.mail.BodyPart logo) {
    }

    private static MailParts parts(jakarta.mail.internet.MimeMessage mail) throws Exception {
        assertTrue(mail.isMimeType("multipart/alternative"), mail.getContentType());
        jakarta.mail.Multipart alternative = (jakarta.mail.Multipart) mail.getContent();
        assertEquals(2, alternative.getCount());
        jakarta.mail.BodyPart text = alternative.getBodyPart(0);
        assertTrue(text.isMimeType("text/plain"), text.getContentType());
        jakarta.mail.BodyPart second = alternative.getBodyPart(1);
        if (second.isMimeType("text/html")) {
            return new MailParts((String) text.getContent(), (String) second.getContent(), null);
        }
        assertTrue(second.isMimeType("multipart/related"), second.getContentType());
        jakarta.mail.Multipart related = (jakarta.mail.Multipart) second.getContent();
        assertEquals(2, related.getCount());
        assertTrue(related.getBodyPart(0).isMimeType("text/html"));
        return new MailParts((String) text.getContent(), (String) related.getBodyPart(0).getContent(), related.getBodyPart(1));
    }

    private static final byte[] PNG = java.util.Base64.getDecoder().decode(
        "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mP8z8BQDwAEhQGAhKmMIQAAAABJRU5ErkJggg==");

    private void restoreAppearance() {
        jdbc.update("update appearance_setting set name = 'Task Manager', accent_color = '#f97316', logo = null, logo_type = null where id = 1");
        jdbc.update("""
                update appearance_mail_template set application_url = null, greeting_de = null, signature_de = null, footer_de = null,
                    greeting_en = null, signature_en = null, footer_en = null where id = 1
                """);
    }

    @Test
    void aReplyGoesAsHtmlAndTextInTheTemplateAndLanguageOfTheContactAndKeepsTheMailOfItsConfirmation() throws Exception {
        Setup setup = setup();
        smtp(setup, MAIL.getSmtp().getPort());
        long number = (Long) ticketFromMail(setup, "Drucker <Halle 2>")[0];
        String key = jdbc.queryForObject("select key from project where id = ?", String.class, setup.project());
        Browser replier = replier(setup);
        try {
            jdbc.update("update appearance_setting set name = 'Nordlicht <GmbH>', accent_color = '#123abc', logo = ?, logo_type = 'image/png' where id = 1", PNG);
            jdbc.update("""
                    update appearance_mail_template set application_url = 'https://support.example.com/', greeting_de = 'Hallo {{contact.name}},',
                        signature_de = 'Gruß\n{{sender.name}}', footer_de = '{{company.name}} · {{ticket.number}} · {{ticket.title}}\nPortal: {{portal.url}}'
                    where id = 1
                    """);

            // The check before the confirmation shows the finished mail; nothing is written.
            Response preview = replier.send("POST", ticketPath(setup, number) + "/reply/preview",
                Map.of("mailboxId", setup.mailbox(), "subject", "Re: Anfrage", "body", "Zeile 1\n<b>fett</b>"), null);
            assertEquals(200, preview.status(), preview.body());
            assertEquals("de", preview.json().get("language").asString());
            String previewText = preview.json().get("text").asString();
            assertTrue(previewText.startsWith("Hallo Lea Lang,\n\nZeile 1\n<b>fett</b>\n\nGruß\n"), previewText);
            assertTrue(previewText.contains("-- \nNordlicht <GmbH> · " + key + "-" + number + " · Drucker <Halle 2>\nPortal: https://support.example.com/"), previewText);
            String previewHtml = preview.json().get("html").asString();
            assertTrue(previewHtml.contains("&lt;b&gt;fett&lt;/b&gt;") && !previewHtml.contains("<b>fett"), previewHtml);
            assertTrue(previewHtml.contains("Nordlicht &lt;GmbH&gt;") && previewHtml.contains("Drucker &lt;Halle 2&gt;"), previewHtml);
            assertTrue(previewHtml.contains("<a href=\"https://support.example.com/\""), previewHtml);
            assertTrue(previewHtml.contains("cid:logo") && previewHtml.contains("#123abc"), previewHtml);
            assertTrue(preview.json().get("parts").get("logo").asBoolean());
            assertEquals("Hallo Lea Lang,", preview.json().get("parts").get("greeting").asString());
            assertEquals(0, jdbc.queryForObject("select count(*) from helpdesk_reply where ticket_id = (select id from ticket where project_id = ? and number = ?)",
                Long.class, setup.project(), number));
            Response invalid = replier.send("POST", ticketPath(setup, number) + "/reply/preview",
                Map.of("mailboxId", setup.mailbox(), "subject", "Re: Anfrage", "body", " "), null);
            assertEquals(400, invalid.status(), invalid.body());

            UUID german = replyId(replier, setup, number, "Zeile 1\n<b>fett</b>");
            // Template and appearance change after the confirmation: the waiting send keeps its mail.
            jdbc.update("update appearance_mail_template set greeting_de = 'Geändert', application_url = null where id = 1");
            jdbc.update("update appearance_setting set name = 'Anders', logo = null, logo_type = null where id = 1");
            assertNull(runReplyJob(german, 1));
            List<jakarta.mail.internet.MimeMessage> received = receivedBy(setup.contactAddress());
            assertEquals(1, received.size());
            MailParts sent = parts(received.get(0));
            assertEquals(previewText, sent.text().replace("\r\n", "\n"));
            assertTrue(sent.html().replace("\r\n", "\n").contains("Zeile 1<br>\n&lt;b&gt;fett&lt;/b&gt;</p>"), sent.html());
            assertTrue(sent.html().contains("Nordlicht &lt;GmbH&gt;") && !sent.html().contains("Geändert"), sent.html());
            assertNotNull(sent.logo(), "the logo goes with the mail");
            assertEquals("<logo>", ((jakarta.mail.internet.MimeBodyPart) sent.logo()).getContentID());
            assertTrue(sent.logo().isMimeType("image/png"));
            assertArrayEquals(PNG, sent.logo().getInputStream().readAllBytes());

            // A send repeated by a person keeps the mail of the confirmation as well.
            jdbc.update("update helpdesk_reply set state = 'failed', sent_at = null, portal_position = null where id = ?", german);
            Response view = replier.get(ticketPath(setup, number));
            Response again = replier.send("POST", ticketPath(setup, number) + "/replies/" + german + "/send", Map.of(),
                "\"" + find(view.json().get("replies"), german).get("version").asLong() + "\"");
            assertEquals(200, again.status(), again.body());
            assertNull(runReplyJob(german, 1));
            assertEquals(previewText, parts(receivedBy(setup.contactAddress()).get(1)).text().replace("\r\n", "\n"));

            // An English contact gets the built-in English template; without logo the head shows the name alone.
            jdbc.update("update helpdesk_contact set language = 'en' where id = ?", setup.contact());
            UUID english = replyId(replier, setup, number, "We are on it.");
            assertNull(runReplyJob(english, 1));
            MailParts en = parts(receivedBy(setup.contactAddress()).get(2));
            String text = en.text().replace("\r\n", "\n");
            assertTrue(text.startsWith("Hello Lea Lang,\n\nWe are on it.\n\nKind regards\n"), text);
            assertTrue(text.contains("\nAnders\n") && text.contains("Ticket " + key + "-" + number + ": Drucker <Halle 2>"), text);
            assertFalse(text.contains("portal"), "without an address the line with the link is left out: " + text);
            assertFalse(text.contains("{{"), text);
            assertNull(en.logo());
            assertTrue(en.html().contains("<html lang=\"en\">") && !en.html().contains("cid:logo"), en.html());
            assertEquals("en", jdbc.queryForObject("select language from helpdesk_reply_mail where reply_id = ?", String.class, english));
        } finally {
            restoreAppearance();
        }
    }

    @Test
    void theLanguageOfAContactIsGermanByDefaultAndChangesOnlyToGermanOrEnglish() {
        Setup setup = setup();
        Browser admin = setup.admin();
        Response created = admin.send("POST", "/api/v1/helpdesk/contacts",
            Map.of("customerId", setup.customer(), "name", "Ana", "addresses", List.of("ana" + COUNTER.incrementAndGet() + "@nordwerk.example")), null);
        assertEquals(201, created.status(), created.body());
        assertEquals("de", created.json().get("language").asString());
        String id = created.json().get("id").asString();
        Response english = admin.send("PUT", "/api/v1/helpdesk/contacts/" + id, Map.of("customerId", setup.customer(), "name", "Ana",
            "addresses", List.of(created.json().get("addresses").get(0).asString()), "language", "en"), created.etag());
        assertEquals(200, english.status(), english.body());
        assertEquals("en", english.json().get("language").asString());
        // Without a language the contact keeps its own.
        Response kept = admin.send("PUT", "/api/v1/helpdesk/contacts/" + id, Map.of("customerId", setup.customer(), "name", "Ana B",
            "addresses", List.of(created.json().get("addresses").get(0).asString())), english.etag());
        assertEquals(200, kept.status(), kept.body());
        assertEquals("en", kept.json().get("language").asString());
        Response invalid = admin.send("PUT", "/api/v1/helpdesk/contacts/" + id, Map.of("customerId", setup.customer(), "name", "Ana",
            "addresses", List.of(created.json().get("addresses").get(0).asString()), "language", "fr"), kept.etag());
        assertEquals(400, invalid.status(), invalid.body());
        assertTrue(invalid.body().contains("language.invalid"), invalid.body());
    }

    @Test
    void anAnswerThatJoinsATicketIsNewUntilSomeoneMarksItAsSeen() throws Exception {
        Setup setup = setup();
        smtp(setup, MAIL.getSmtp().getPort());
        long number = (Long) ticketFromMail(setup, "Neu")[0];
        Browser replier = replier(setup);
        UUID reply = UUID.fromString(reply(replier, setup, number, "Bitte prüfen.").json().get("id").asString());
        assertNull(runReplyJob(reply, 1));
        String replyId = "<" + reply + "@firma.example>";
        assertEquals(0, replier.get("/api/v1/helpdesk/answers").json().size(), "a mail that opens a ticket is no new answer");

        // A confirmed answer of the contact joins the ticket and is new.
        deliver(setup, confirmed("nordwerk.example") + "In-Reply-To: " + replyId + "\r\n", "Re: Neu", "Geht wieder.");
        intake.fetch(setup.mailbox());
        UUID answer = jdbc.queryForObject("select id from helpdesk_message where mailbox_id = ? order by uid desc limit 1", UUID.class,
            setup.mailbox());
        assertEquals(List.of(answer), Answers.SEEN.stream().filter(event -> event.projectId().equals(setup.project()))
            .filter(event -> event.entryId().equals(answer)).map(CustomerAnswered::entryId).toList(),
            "the event of the joined mail names the stored mail as its entry, once");
        Response list = replier.get("/api/v1/helpdesk/answers");
        assertEquals(200, list.status(), list.body());
        assertEquals(1, list.json().size(), list.body());
        assertEquals(answer.toString(), list.json().get(0).get("id").asString());
        assertEquals(number, list.json().get(0).get("number").asLong());
        assertEquals(setup.project().toString(), list.json().get(0).get("projectId").asString());
        var mails = replier.get(ticketPath(setup, number)).json().get("mails");
        assertFalse(mails.get(0).get("newAnswer").asBoolean());
        assertTrue(mails.get(1).get("newAnswer").asBoolean());
        long version = mails.get(1).get("version").asLong();

        // Without the rights of a reply there is neither list nor marking; outside the project the mail does not exist.
        Browser reader = member(setup);
        grant(reader.id, setup.project(), "ticket.read", "READ:*");
        assertEquals(0, reader.get("/api/v1/helpdesk/answers").json().size());
        assertEquals(403, reader.send("POST", "/api/v1/helpdesk/answers/" + answer + "/seen", null, "\"" + version + "\"").status());
        Browser blind = member(setup);
        grant(blind.id, setup.project(), "helpdesk.reply", "ticket.read", "READ:title", "READ:contact");
        assertEquals(0, blind.get("/api/v1/helpdesk/answers").json().size());
        assertEquals(403, blind.send("POST", "/api/v1/helpdesk/answers/" + answer + "/seen", null, "\"" + version + "\"").status());
        Response outside = person().send("POST", "/api/v1/helpdesk/answers/" + answer + "/seen", null, "\"" + version + "\"");
        assertEquals(404, outside.status());
        assertEquals("helpdesk.message_not_found", outside.code());

        // Marking needs the current version and holds for everybody.
        assertEquals(428, replier.send("POST", "/api/v1/helpdesk/answers/" + answer + "/seen", null, null).status());
        assertEquals(412, replier.send("POST", "/api/v1/helpdesk/answers/" + answer + "/seen", null, "\"" + (version + 1) + "\"").status());
        Browser colleague = replier(setup);
        assertEquals(1, colleague.get("/api/v1/helpdesk/answers").json().size());
        Response seen = replier.send("POST", "/api/v1/helpdesk/answers/" + answer + "/seen", null, "\"" + version + "\"");
        assertEquals(200, seen.status(), seen.body());
        assertEquals(version + 1, seen.json().get("version").asLong());
        assertEquals(0, colleague.get("/api/v1/helpdesk/answers").json().size());
        assertFalse(colleague.get(ticketPath(setup, number)).json().get("mails").get(1).get("newAnswer").asBoolean());
        Response again = colleague.send("POST", "/api/v1/helpdesk/answers/" + answer + "/seen", null, seen.etag());
        assertEquals(409, again.status());
        assertEquals("helpdesk.answer_not_new", again.code());
        assertEquals(List.of("answer.seen"), jdbc.queryForList("select operation from helpdesk_audit_event where target_id = ?", String.class, answer));
        assertEquals(replier.id, jdbc.queryForObject("select seen_by from helpdesk_message where id = ?", UUID.class, answer));

        // A mail that a reviewer adds to the ticket is new as well.
        deliver(setup, "In-Reply-To: " + replyId + "\r\n", "Re: Neu", "Noch etwas.");
        intake.fetch(setup.mailbox());
        UUID waiting = jdbc.queryForObject("select id from helpdesk_message where mailbox_id = ? order by uid desc limit 1", UUID.class,
            setup.mailbox());
        assertEquals(0, replier.get("/api/v1/helpdesk/answers").json().size(), "a mail in the review queue is no answer yet");
        Browser reviewer = reviewer(setup);
        Response shown = reviewer.get("/api/v1/helpdesk/inbox/" + waiting);
        assertEquals(200, reviewer.send("POST", "/api/v1/helpdesk/inbox/" + waiting + "/attach", null, shown.etag()).status());
        list = replier.get("/api/v1/helpdesk/answers");
        assertEquals(1, list.json().size(), list.body());
        assertEquals(waiting.toString(), list.json().get(0).get("id").asString());
    }

    /** A new answer of the setup: a confirmed answer of the contact to a sent reply, with the number of its ticket. */
    private record Answer(UUID id, long number, String replyId) {
    }

    private Answer newAnswer(Setup setup, Browser replier, String subject) throws Exception {
        long number = (Long) ticketFromMail(setup, subject)[0];
        UUID reply = UUID.fromString(reply(replier, setup, number, "Bitte prüfen.").json().get("id").asString());
        assertNull(runReplyJob(reply, 1));
        String replyId = "<" + reply + "@firma.example>";
        deliver(setup, confirmed("nordwerk.example") + "In-Reply-To: " + replyId + "\r\n", "Re: " + subject, "Geht wieder.");
        intake.fetch(setup.mailbox());
        UUID answer = jdbc.queryForObject("select id from helpdesk_message where mailbox_id = ? order by uid desc limit 1", UUID.class,
            setup.mailbox());
        assertNotNull(jdbc.queryForObject("select joined_at from helpdesk_message where id = ?", Instant.class, answer));
        return new Answer(answer, number, replyId);
    }

    private long messageVersion(UUID id) {
        return jdbc.queryForObject("select version from helpdesk_message where id = ?", Long.class, id);
    }

    private List<String> answerAudit(UUID id) {
        return jdbc.queryForList("select operation from helpdesk_audit_event where target_id = ?", String.class, id);
    }

    /**
     * F1 of the review of TASK-067: the rights of a marking are those of the project of the mail, so a ticket that left that
     * project takes its answer out of reach. The mail answers like an unknown one and stays new.
     */
    @Test
    void anAnswerWhoseTicketLeftTheProjectIsUnknown() throws Exception {
        Setup setup = setup();
        smtp(setup, MAIL.getSmtp().getPort());
        Browser replier = replier(setup);
        Answer answer = newAnswer(setup, replier, "Umzug");
        long version = messageVersion(answer.id());
        Setup other = setup();
        UUID ticket = jdbc.queryForObject("select ticket_id from helpdesk_message where id = ?", UUID.class, answer.id());
        jdbc.update("update ticket set project_id = ?, number = 999 where id = ?", other.project(), ticket);

        assertEquals(0, replier.get("/api/v1/helpdesk/answers").json().size(), "the list already leaves it out");
        Response seen = replier.send("POST", "/api/v1/helpdesk/answers/" + answer.id() + "/seen", null, "\"" + version + "\"");
        assertEquals(404, seen.status(), seen.body());
        assertEquals("helpdesk.message_not_found", seen.code());
        assertEquals(List.of(), answerAudit(answer.id()));
        assertNull(jdbc.queryForObject("select seen_at from helpdesk_message where id = ?", Instant.class, answer.id()));
        assertEquals(version, messageVersion(answer.id()));

        // Back in its project the answer is new and can be marked again.
        jdbc.update("update ticket set project_id = ?, number = ? where id = ?", setup.project(), answer.number(), ticket);
        assertEquals(200, replier.send("POST", "/api/v1/helpdesk/answers/" + answer.id() + "/seen", null, "\"" + version + "\"").status());
    }

    /** H2 of the review of TASK-067: marking needs the rights of a reply, but no contact at the ticket. */
    @Test
    void anAnswerCanBeMarkedAtATicketWithoutContact() throws Exception {
        Setup setup = setup();
        smtp(setup, MAIL.getSmtp().getPort());
        Browser replier = replier(setup);
        Answer answer = newAnswer(setup, replier, "Ohne Kontakt");
        UUID ticket = jdbc.queryForObject("select ticket_id from helpdesk_message where id = ?", UUID.class, answer.id());
        jdbc.update("update helpdesk_ticket_customer set contact_id = null where ticket_id = ?", ticket);

        Response view = replier.get(ticketPath(setup, answer.number()));
        assertFalse(view.json().get("replyAllowed").asBoolean(), view.body());
        assertTrue(view.json().get("answerSeenAllowed").asBoolean(), view.body());
        assertTrue(view.json().get("mails").get(1).get("newAnswer").asBoolean());
        Browser reader = member(setup);
        grant(reader.id, setup.project(), "ticket.read", "READ:*");
        assertFalse(reader.get(ticketPath(setup, answer.number())).json().get("answerSeenAllowed").asBoolean());
        Response seen = replier.send("POST", "/api/v1/helpdesk/answers/" + answer.id() + "/seen", null,
            "\"" + messageVersion(answer.id()) + "\"");
        assertEquals(200, seen.status(), seen.body());
    }

    /**
     * H4 of the review of TASK-067 and R2 of the review of TASK-088: two people mark the same answer while a third transaction
     * holds the mail. Both wait for it, then one marking counts: 200 and 412, one step of the version, one audit of the winner.
     */
    @Test
    void twoPeopleWhoMarkAnAnswerAtOnceLeaveOneMarking() throws Exception {
        Setup setup = setup();
        smtp(setup, MAIL.getSmtp().getPort());
        Browser first = replier(setup);
        Browser second = replier(setup);
        Answer answer = newAnswer(setup, first, "Gleichzeitig");
        long before = messageVersion(answer.id());
        String version = "\"" + before + "\"";
        Future<Response> a;
        Future<Response> b;
        try (java.sql.Connection holder = holdMessage(answer.id())) {
            a = POOL.submit(() -> first.send("POST", "/api/v1/helpdesk/answers/" + answer.id() + "/seen", null, version));
            awaitTrue(() -> lockWaiters() == 1, "the first marking waits for the mail");
            b = POOL.submit(() -> second.send("POST", "/api/v1/helpdesk/answers/" + answer.id() + "/seen", null, version));
            awaitTrue(() -> lockWaiters() == 2, "the second marking waits as well");
            holder.rollback();
        }
        Response ra = a.get(20, java.util.concurrent.TimeUnit.SECONDS);
        Response rb = b.get(20, java.util.concurrent.TimeUnit.SECONDS);
        List<Integer> statuses = new ArrayList<>(List.of(ra.status(), rb.status()));
        statuses.sort(null);
        assertEquals(List.of(200, 412), statuses, ra.body() + " " + rb.body());
        assertEquals(before + 1, messageVersion(answer.id()), "one step of the version");
        assertEquals(List.of("answer.seen"), answerAudit(answer.id()));
        UUID winner = ra.status() == 200 ? first.id : second.id;
        assertEquals(winner, jdbc.queryForObject("select seen_by from helpdesk_message where id = ?", UUID.class, answer.id()));
        assertEquals(winner, jdbc.queryForObject("select actor_account_id from helpdesk_audit_event where target_id = ? and operation = 'answer.seen'",
            UUID.class, answer.id()));
    }

    /**
     * R2 of the review of TASK-088: the ticket leaves the project of the mail while the marking already passed the first check
     * and waits for the ticket. The check under the lock of the ticket sees the move: 404, nothing changed, no audit.
     */
    @Test
    void aTicketThatLeavesTheProjectWhileTheMarkingWaitsMakesTheAnswerUnknown() throws Exception {
        Setup setup = setup();
        smtp(setup, MAIL.getSmtp().getPort());
        Browser replier = replier(setup);
        Answer answer = newAnswer(setup, replier, "Umzug unterwegs");
        long version = messageVersion(answer.id());
        Setup other = setup();
        UUID ticket = jdbc.queryForObject("select ticket_id from helpdesk_message where id = ?", UUID.class, answer.id());
        javax.sql.DataSource source = context.getBean(javax.sql.DataSource.class);
        Future<Response> seen;
        try (java.sql.Connection move = source.getConnection()) {
            move.setAutoCommit(false);
            try (var update = move.prepareStatement("update ticket set project_id = ?, number = 999 where id = ?")) {
                update.setObject(1, other.project());
                update.setObject(2, ticket);
                assertEquals(1, update.executeUpdate());
            }
            long moving = pid(move);
            seen = POOL.submit(() -> replier.send("POST", "/api/v1/helpdesk/answers/" + answer.id() + "/seen", null, "\"" + version + "\""));
            awaitTrue(() -> !blockedBy(moving).isEmpty(), "the marking passed the first check and waits for the ticket");
            move.commit();
        }
        Response response = seen.get(20, java.util.concurrent.TimeUnit.SECONDS);
        assertEquals(404, response.status(), response.body());
        assertEquals("helpdesk.message_not_found", response.code());
        assertEquals(version, messageVersion(answer.id()));
        assertNull(jdbc.queryForObject("select seen_at from helpdesk_message where id = ?", Instant.class, answer.id()));
        assertEquals(List.of(), answerAudit(answer.id()));
    }

    /**
     * H4 of the review of TASK-067: a mail in the review queue is no answer yet; marking it before the reviewer adds it to the
     * ticket is refused, and a marking with the version from before the attach is a conflict.
     */
    @Test
    void anAnswerCanBeMarkedOnlyAfterItJoinedItsTicket() throws Exception {
        Setup setup = setup();
        smtp(setup, MAIL.getSmtp().getPort());
        Browser replier = replier(setup);
        Answer first = newAnswer(setup, replier, "Warteschlange");
        deliver(setup, "In-Reply-To: " + first.replyId() + "\r\n", "Re: Warteschlange", "Noch etwas.");
        intake.fetch(setup.mailbox());
        UUID waiting = jdbc.queryForObject("select id from helpdesk_message where mailbox_id = ? order by uid desc limit 1", UUID.class,
            setup.mailbox());
        String before = "\"" + messageVersion(waiting) + "\"";
        Response early = replier.send("POST", "/api/v1/helpdesk/answers/" + waiting + "/seen", null, before);
        assertEquals(409, early.status(), early.body());
        assertEquals("helpdesk.answer_not_new", early.code());

        Browser reviewer = reviewer(setup);
        Response shown = reviewer.get("/api/v1/helpdesk/inbox/" + waiting);
        assertEquals(200, reviewer.send("POST", "/api/v1/helpdesk/inbox/" + waiting + "/attach", null, shown.etag()).status());
        assertEquals(412, replier.send("POST", "/api/v1/helpdesk/answers/" + waiting + "/seen", null, before).status());
        assertFalse(answerAudit(waiting).contains("answer.seen"));
        String after = "\"" + messageVersion(waiting) + "\"";
        assertEquals(200, replier.send("POST", "/api/v1/helpdesk/answers/" + waiting + "/seen", null, after).status());
        assertEquals(1, answerAudit(waiting).stream().filter("answer.seen"::equals).count());
    }

    /**
     * R2 of the review of TASK-088: attaching from the review queue and marking wait for the same mail in both orders. The attach
     * first: it joins, the marking with the version from before ends with 412. The marking first: 409, the attach joins anyway.
     */
    @Test
    void attachingAndMarkingThatWaitForTheSameMailEndInEitherOrder() throws Exception {
        Setup setup = setup();
        smtp(setup, MAIL.getSmtp().getPort());
        Browser replier = replier(setup);
        Browser reviewer = reviewer(setup);
        Answer first = newAnswer(setup, replier, "Reihenfolge");
        for (boolean attachFirst : new boolean[] { true, false }) {
            deliver(setup, "In-Reply-To: " + first.replyId() + "\r\n", "Re: Reihenfolge", attachFirst ? "Erst nehmen." : "Erst markieren.");
            intake.fetch(setup.mailbox());
            UUID waiting = jdbc.queryForObject("select id from helpdesk_message where mailbox_id = ? order by uid desc limit 1", UUID.class,
                setup.mailbox());
            String etag = reviewer.get("/api/v1/helpdesk/inbox/" + waiting).etag();
            String version = "\"" + messageVersion(waiting) + "\"";
            Callable<Response> attach = () -> reviewer.send("POST", "/api/v1/helpdesk/inbox/" + waiting + "/attach", null, etag);
            Callable<Response> mark = () -> replier.send("POST", "/api/v1/helpdesk/answers/" + waiting + "/seen", null, version);
            Future<Response> earlier;
            Future<Response> later;
            try (java.sql.Connection holder = holdMessage(waiting)) {
                earlier = POOL.submit(attachFirst ? attach : mark);
                awaitTrue(() -> lockWaiters() == 1, "the first request waits for the mail");
                later = POOL.submit(attachFirst ? mark : attach);
                awaitTrue(() -> lockWaiters() == 2, "the second request waits as well");
                holder.rollback();
            }
            Response attached = (attachFirst ? earlier : later).get(20, java.util.concurrent.TimeUnit.SECONDS);
            Response marked = (attachFirst ? later : earlier).get(20, java.util.concurrent.TimeUnit.SECONDS);
            assertEquals(200, attached.status(), attached.body());
            assertEquals(attachFirst ? 412 : 409, marked.status(), marked.body());
            Map<String, Object> row = jdbc.queryForMap("select joined_at, seen_at, seen_by from helpdesk_message where id = ?", waiting);
            assertNotNull(row.get("joined_at"), "the mail joined its ticket");
            assertNull(row.get("seen_at"));
            assertNull(row.get("seen_by"));
            assertFalse(answerAudit(waiting).contains("answer.seen"));
            assertTrue(replier.get("/api/v1/helpdesk/answers").json().toString().contains(waiting.toString()), "the mail is a new answer");
        }
    }

    /** Opens a transaction that holds the row of the mail until the caller rolls it back or closes the connection. */
    private java.sql.Connection holdMessage(UUID id) throws SQLException {
        java.sql.Connection holder = context.getBean(javax.sql.DataSource.class).getConnection();
        holder.setAutoCommit(false);
        try (var lock = holder.prepareStatement("select id from helpdesk_message where id = ? for update")) {
            lock.setObject(1, id);
            lock.executeQuery().close();
        }
        return holder;
    }

    /** How many processes of the test database wait for a lock. */
    private long lockWaiters() {
        return jdbc.queryForObject("select count(*) from pg_stat_activity where datname = current_database() and cardinality(pg_blocking_pids(pid)) > 0",
            Long.class);
    }

    /**
     * H4 of the review of TASK-067: mails that joined their ticket before V0052 carry no time of joining and are never new;
     * the database refuses a marking without it.
     */
    @Test
    void anAnswerFromBeforeTheMigrationIsNeverNew() throws Exception {
        Setup setup = setup();
        smtp(setup, MAIL.getSmtp().getPort());
        Browser replier = replier(setup);
        Answer answer = newAnswer(setup, replier, "Altbestand");
        jdbc.update("update helpdesk_message set joined_at = null where id = ?", answer.id());

        assertEquals(0, replier.get("/api/v1/helpdesk/answers").json().size());
        assertFalse(replier.get(ticketPath(setup, answer.number())).json().get("mails").get(1).get("newAnswer").asBoolean());
        Response seen = replier.send("POST", "/api/v1/helpdesk/answers/" + answer.id() + "/seen", null,
            "\"" + messageVersion(answer.id()) + "\"");
        assertEquals(409, seen.status(), seen.body());
        assertEquals("helpdesk.answer_not_new", seen.code());
        org.junit.jupiter.api.Assertions.assertThrows(org.springframework.dao.DataIntegrityViolationException.class,
            () -> jdbc.update("update helpdesk_message set seen_at = now(), seen_by = ? where id = ?", replier.id, answer.id()));
    }

    @Test
    void theAnswerOfTheCustomerJoinsTheTicketOfTheReply() throws Exception {
        Setup setup = setup();
        smtp(setup, MAIL.getSmtp().getPort());
        long number = (Long) ticketFromMail(setup, "Netzwerk")[0];
        Browser replier = replier(setup);
        UUID reply = UUID.fromString(reply(replier, setup, number, "Bitte neu starten.").json().get("id").asString());
        assertNull(runReplyJob(reply, 1));
        String replyId = "<" + reply + "@firma.example>";
        long ticketsBefore = tickets(setup);

        // A confirmed answer of the contact joins the ticket.
        deliver(setup, confirmed("nordwerk.example") + "In-Reply-To: " + replyId + "\r\nReferences: <alt@nordwerk.example> " + replyId + "\r\n",
            "Re: Re: Netzwerk", "Hat geholfen.");
        intake.fetch(setup.mailbox());
        assertEquals(ticketsBefore, tickets(setup), "no new ticket");
        Map<String, Object> answer = jdbc.queryForMap("select * from helpdesk_message where mailbox_id = ? order by uid desc limit 1", setup.mailbox());
        assertEquals("ticket", answer.get("state"));
        UUID ticketId = jdbc.queryForObject("select id from ticket where project_id = ? and number = ?", UUID.class, setup.project(), number);
        assertEquals(ticketId, answer.get("ticket_id"));
        assertEquals(2, replier.get(ticketPath(setup, number)).json().get("mails").size());

        // Unconfirmed, it waits with the ticket as a hint, and a reviewer adds it there.
        deliver(setup, "In-Reply-To: " + replyId + "\r\n", "Re: Netzwerk", "Noch eine Frage.");
        intake.fetch(setup.mailbox());
        Map<String, Object> waiting = jdbc.queryForMap("select * from helpdesk_message where mailbox_id = ? order by uid desc limit 1", setup.mailbox());
        assertEquals("review", waiting.get("state"));
        assertEquals("sender_unconfirmed", waiting.get("reason"));
        assertEquals(ticketId, waiting.get("related_ticket_id"));
        Browser reviewer = reviewer(setup);
        UUID waitingId = (UUID) waiting.get("id");
        Response shown = reviewer.get("/api/v1/helpdesk/inbox/" + waitingId);
        assertEquals(number, shown.json().get("relatedTicket").get("number").asLong());
        Response attached = reviewer.send("POST", "/api/v1/helpdesk/inbox/" + waitingId + "/attach", null, shown.etag());
        assertEquals(200, attached.status(), attached.body());
        assertEquals(number, attached.json().get("number").asLong());
        assertEquals(ticketsBefore, tickets(setup));
        assertEquals(3, replier.get(ticketPath(setup, number)).json().get("mails").size());
        assertEquals(409, reviewer.send("POST", "/api/v1/helpdesk/inbox/" + waitingId + "/attach", null, "\"2\"").status());

        // A confirmed contact of another customer answering the reply does not join the ticket.
        Response other = setup.admin().send("POST", "/api/v1/helpdesk/customers", Map.of("name", "Südtechnik " + COUNTER.incrementAndGet(),
            "projects", List.of(setup.project())), null);
        String foreign = "mia" + COUNTER.incrementAndGet() + "@suedtechnik.example";
        assertEquals(201, setup.admin().send("POST", "/api/v1/helpdesk/contacts", Map.of("customerId", other.json().get("id").asString(),
            "name", "Mia", "addresses", List.of(foreign)), null).status());
        deliverRaw(setup, confirmed("suedtechnik.example") + "In-Reply-To: " + replyId + "\r\nFrom: Mia <" + foreign + ">\r\nTo: "
            + setup.address() + "\r\nSubject: Re: Netzwerk\r\nMessage-ID: <" + UUID.randomUUID() + "@suedtechnik.example>\r\n\r\nHallo\r\n");
        intake.fetch(setup.mailbox());
        Map<String, Object> mismatch = jdbc.queryForMap("select * from helpdesk_message where mailbox_id = ? order by uid desc limit 1", setup.mailbox());
        assertEquals("reply_customer_mismatch", mismatch.get("reason"));
        assertEquals(ticketsBefore, tickets(setup));

        // An auto responder answering the reply and the reply itself coming back get no ticket and no answer.
        long replies = jdbc.queryForObject("select count(*) from helpdesk_reply", Long.class);
        deliver(setup, confirmed("nordwerk.example") + "Auto-Submitted: auto-replied\r\nIn-Reply-To: " + replyId + "\r\n", "Abwesend", "Bin weg.");
        deliverRaw(setup, "From: Support <" + setup.address() + ">\r\nTo: " + setup.contactAddress() + "\r\nSubject: Re: Anfrage\r\nMessage-ID: "
            + replyId + "\r\n\r\nKopie\r\n");
        intake.fetch(setup.mailbox());
        List<Map<String, Object>> last = jdbc.queryForList("select state, reason from helpdesk_message where mailbox_id = ? order by uid desc limit 2",
            setup.mailbox());
        assertEquals("own_reply", last.get(0).get("reason"));
        assertEquals("automatic", last.get(1).get("reason"));
        assertTrue(last.stream().allMatch(m -> m.get("state").equals("automatic")));
        assertEquals(ticketsBefore, tickets(setup));
        assertEquals(replies, jdbc.queryForObject("select count(*) from helpdesk_reply", Long.class), "nothing answers by itself");
    }

    /** The service deadlines on the real mail path (TASK-068): the cycle starts at the mail, the sent reply meets the first response. */
    @Test
    void aTicketFromMailGetsItsDeadlinesAndTheSentReplyMeetsTheFirstResponse() throws Exception {
        Setup setup = setup();
        smtp(setup, MAIL.getSmtp().getPort());
        Browser sla = person(AdministrationRight.SLA_MANAGE);
        List<Map<String, Object>> week = new ArrayList<>();
        for (int day = 1; day <= 7; day++) {
            week.add(Map.of("day", day, "hours", List.of(Map.of("from", "00:00", "to", "24:00"))));
        }
        Response calendar = sla.send("POST", "/api/v1/sla/calendars", Map.of("name", "Immer " + COUNTER.incrementAndGet(),
            "timeZone", "Europe/Berlin", "week", week, "exceptions", List.of()), null);
        assertEquals(201, calendar.status(), calendar.body());
        Map<String, Object> minutes = Map.of("firstResponse", 60, "resolution", 480);
        Response rule = sla.send("POST", "/api/v1/sla/rules", Map.of("name", "Standard", "projectId", setup.project(),
            "calendarId", calendar.json().get("id").asString(), "budgets", Map.of("low", minutes, "normal", minutes, "high", minutes,
            "critical", minutes)), null);
        assertEquals(201, rule.status(), rule.body());

        long number = (Long) ticketFromMail(setup, "Server steht")[0];
        Browser replier = replier(setup);
        grant(replier.id, setup.project(), "READ:priority");
        String path = "/api/v1/projects/" + setup.project() + "/tickets/" + number + "/sla";
        Instant received = jdbc.queryForObject("select received_at from helpdesk_message where mailbox_id = ? order by uid desc limit 1",
            java.sql.Timestamp.class, setup.mailbox()).toInstant().truncatedTo(java.time.temporal.ChronoUnit.SECONDS);
        Response view = replier.get(path);
        assertEquals(200, view.status(), view.body());
        assertEquals("active", view.json().get("state").asString(), view.body());
        JsonNode cycle = view.json().get("cycles").get(0);
        assertEquals(received, Instant.parse(cycle.get("startedAt").asString()), "the cycle starts when the mail came in");
        assertEquals(received.plusSeconds(3600), Instant.parse(cycle.get("firstResponse").get("dueAt").asString()));
        assertEquals("running", cycle.get("firstResponse").get("state").asString());

        UUID reply = UUID.fromString(reply(replier, setup, number, "Wir starten ihn neu.").json().get("id").asString());
        assertEquals("running", replier.get(path).json().get("cycles").get(0).get("firstResponse").get("state").asString(),
            "a confirmed reply that is not sent yet meets nothing");
        assertNull(runReplyJob(reply, 1));
        assertEquals("sent", replyState(reply));
        JsonNode met = replier.get(path).json().get("cycles").get(0);
        assertEquals("met", met.get("firstResponse").get("state").asString(), met.toString());
        assertEquals("running", met.get("resolution").get("state").asString());
        assertFalse(met.get("firstResponse").get("breached").asBoolean());
    }

    @Test
    void repliesNeedTheirRightAndTheContactOfTheTicket() throws Exception {
        Setup setup = setup();
        smtp(setup, MAIL.getSmtp().getPort());
        long number = (Long) ticketFromMail(setup, "Rechte")[0];
        String path = ticketPath(setup, number);

        // Reading every field is not enough without helpdesk.reply.
        Browser reader = member(setup);
        grant(reader.id, setup.project(), "ticket.read", "READ:*");
        assertFalse(reader.get(path).json().get("replyAllowed").asBoolean());
        assertEquals(403, reader.get(path + "/reply").status());
        assertEquals(403, reply(reader, setup, number, "Text").status());
        // helpdesk.reply without the read rule for the mails is not enough either.
        Browser blind = member(setup);
        grant(blind.id, setup.project(), "helpdesk.reply", "ticket.read", "READ:title", "READ:contact");
        assertEquals(403, reply(blind, setup, number, "Text").status());
        // Someone outside the project does not see the ticket.
        assertEquals(404, reply(person(), setup, number, "Text").status());

        Browser replier = replier(setup);
        Response foreign = replier.send("POST", path + "/replies", Map.of("mailboxId", setup.mailbox(), "to", "jemand@fremd.example",
            "subject", "Re", "body", "Text"), null);
        assertEquals(400, foreign.status());
        assertTrue(foreign.body().contains("to.not_of_contact"), foreign.body());
        Response empty = replier.send("POST", path + "/replies", Map.of("mailboxId", setup.mailbox(), "subject", "Zwei\nZeilen", "body", " "), null);
        assertTrue(empty.body().contains("subject.invalid") && empty.body().contains("body.invalid"), empty.body());
        jdbc.update("update helpdesk_mailbox set smtp_host = null where id = ?", setup.mailbox());
        Response unavailable = reply(replier, setup, number, "Text");
        assertTrue(unavailable.body().contains("mailboxId.unavailable"), unavailable.body());
        smtp(setup, MAIL.getSmtp().getPort());

        // Without a contact on the ticket there is nobody to answer.
        Browser editor = reviewer(setup);
        assertEquals(200, editor.send("PUT", path + "/customer", Map.of("customerId", setup.customer()), null).status());
        assertEquals(409, reply(replier, setup, number, "Text").status());
        assertEquals(0, jdbc.queryForObject("select count(*) from helpdesk_reply where project_id = ?", Long.class, setup.project()));
    }

    @Test
    void aMissingAnswerOfTheServerLeavesTheReplyUncertainAndNothingRepeatsIt() throws Exception {
        Setup setup = setup();
        try (ScriptedSmtp server = new ScriptedSmtp(ScriptedSmtp.Mode.DROP_AFTER_DATA)) {
            smtp(setup, server.port());
            long number = (Long) ticketFromMail(setup, "Unklar")[0];
            Browser replier = replier(setup);
            UUID reply = UUID.fromString(reply(replier, setup, number, "Antwort").json().get("id").asString());

            RuntimeException failure = runReplyJob(reply, 1);
            assertTrue(failure instanceof JobFailure known && known.permanent() && known.code().equals("helpdesk.send_uncertain"), String.valueOf(failure));
            assertEquals("uncertain", replyState(reply));
            assertEquals(1, server.handedOver().size());
            // A later run of the same job does not send again.
            assertNull(runReplyJob(reply, 2));
            assertEquals(1, server.connections());

            // The open sends show it to whoever may reply.
            Response open = replier.get("/api/v1/helpdesk/replies");
            assertEquals("uncertain", find(open.json(), reply).get("state").asString());
            assertEquals(0, person().get("/api/v1/helpdesk/replies").json().size());

            // A person sends again only with the risk of a duplicate confirmed.
            Response view = replier.get(ticketPath(setup, number));
            String etag = "\"" + view.json().get("replies").get(0).get("version").asLong() + "\"";
            Response refused = replier.send("POST", ticketPath(setup, number) + "/replies/" + reply + "/send", Map.of(), etag);
            assertEquals(409, refused.status());
            assertEquals("helpdesk.reply_uncertain", refused.code());
            server.mode(ScriptedSmtp.Mode.ACCEPT);
            Response again = replier.send("POST", ticketPath(setup, number) + "/replies/" + reply + "/send", Map.of("duplicateAccepted", true), etag);
            assertEquals(200, again.status(), again.body());
            assertEquals(2, again.json().get("sends").asInt());
            assertNull(runReplyJob(reply, 1));
            assertEquals("sent", replyState(reply));
            assertEquals(2, server.handedOver().size());
        }
    }

    @Test
    void aRefusalFailsTheReplyAndATemporaryOneWaitsForTheNextAttempt() throws Exception {
        Setup setup = setup();
        try (ScriptedSmtp server = new ScriptedSmtp(ScriptedSmtp.Mode.REFUSE_RECIPIENT)) {
            smtp(setup, server.port());
            long number = (Long) ticketFromMail(setup, "Abgelehnt")[0];
            Browser replier = replier(setup);
            UUID refused = UUID.fromString(reply(replier, setup, number, "Eins").json().get("id").asString());
            RuntimeException failure = runReplyJob(refused, 1);
            assertTrue(failure instanceof JobFailure known && known.permanent(), String.valueOf(failure));
            assertEquals("failed", replyState(refused));
            assertEquals("helpdesk.recipient_refused", jdbc.queryForObject("select error_code from helpdesk_reply where id = ?", String.class, refused));

            server.mode(ScriptedSmtp.Mode.DEFER_RECIPIENT);
            UUID deferred = UUID.fromString(reply(replier, setup, number, "Zwei").json().get("id").asString());
            failure = runReplyJob(deferred, 1);
            assertTrue(failure instanceof JobFailure known && !known.permanent(), String.valueOf(failure));
            assertEquals("pending", replyState(deferred));
            failure = runReplyJob(deferred, 5);
            assertTrue(failure instanceof JobFailure known && known.permanent(), String.valueOf(failure));
            assertEquals("failed", replyState(deferred));
            assertEquals(0, server.handedOver().size(), "the server never took a mail");
        }
        // A server that is not reachable sent nothing for sure: the reply waits for the next attempt.
        UUID unreachable;
        try (ServerSocket closed = new ServerSocket(0)) {
            smtp(setup, closed.getLocalPort());
        }
        long number = jdbc.queryForObject("select number from ticket where project_id = ?", Long.class, setup.project());
        unreachable = UUID.fromString(reply(replier(setup), setup, number, "Drei").json().get("id").asString());
        RuntimeException failure = runReplyJob(unreachable, 1);
        assertTrue(failure instanceof JobFailure known && !known.permanent() && known.code().equals("helpdesk.connection_failed"), String.valueOf(failure));
        assertEquals("pending", replyState(unreachable));
    }

    @Test
    void anAttemptWhoseOutcomeWasLostIsNotRepeatedAndAChangedRecipientIsNotWritten() throws Exception {
        Setup setup = setup();
        try (ScriptedSmtp server = new ScriptedSmtp(ScriptedSmtp.Mode.ACCEPT)) {
            smtp(setup, server.port());
            long number = (Long) ticketFromMail(setup, "Abbruch")[0];
            Browser replier = replier(setup);
            // The process ended after the attempt began: the reply is still marked as being sent.
            UUID lost = UUID.fromString(reply(replier, setup, number, "Eins").json().get("id").asString());
            jdbc.update("update helpdesk_reply set state = 'sending' where id = ?", lost);
            assertNull(runReplyJob(lost, 2));
            assertEquals("uncertain", replyState(lost));
            assertEquals("helpdesk.send_interrupted", jdbc.queryForObject("select error_code from helpdesk_reply where id = ?", String.class, lost));
            assertEquals(0, server.connections());

            // A person who learned that it arrived records it as sent.
            Response view = replier.get(ticketPath(setup, number));
            String etag = "\"" + find(view.json().get("replies"), lost).get("version").asLong() + "\"";
            Response settled = replier.send("POST", ticketPath(setup, number) + "/replies/" + lost + "/settle", null, etag);
            assertEquals(200, settled.status(), settled.body());
            assertEquals("sent", settled.json().get("state").asString());
            assertPortalPosition(lost);
            assertEquals(0, server.connections());

            // The contact lost the address between the confirmation and the send: nothing is sent.
            UUID changed = UUID.fromString(reply(replier, setup, number, "Zwei").json().get("id").asString());
            jdbc.update("delete from helpdesk_contact_address where contact_id = ?", setup.contact());
            RuntimeException ignored = runReplyJob(changed, 1);
            assertNull(ignored);
            assertEquals("failed", replyState(changed));
            assertEquals("helpdesk.recipient_changed", jdbc.queryForObject("select error_code from helpdesk_reply where id = ?", String.class, changed));
            assertEquals(0, server.connections());
        }
    }

    // ---------------------------------------------------------------- fixes of the replies (TASK-062)

    private UUID replyId(Browser browser, Setup setup, long number, String body) {
        Response created = reply(browser, setup, number, body);
        assertEquals(201, created.status(), created.body());
        return UUID.fromString(created.json().get("id").asString());
    }

    private UUID jobOf(UUID reply) {
        return jdbc.queryForObject("select job_id from helpdesk_reply where id = ?", UUID.class, reply);
    }

    private String errorOf(UUID reply) {
        return jdbc.queryForObject("select error_code from helpdesk_reply where id = ?", String.class, reply);
    }

    /** The job of the reply runs its last attempt, whose executor ended: its lease is over. */
    private void lastAttemptLost(UUID reply) {
        jdbc.update("update job set state = 'running', attempts = max_attempts, lease_owner = 'ended', lease_until = now() - interval '1 minute'"
            + " where id = ?", jobOf(reply));
    }

    /** What the executor does with jobs whose lease ended. */
    private void releaseExpiredJobs() {
        Object repository = org.springframework.test.util.AopTestUtils.getUltimateTargetObject(
            context.getBean(taskmanager.jobs.internal.JobRepository.class));
        org.springframework.test.util.ReflectionTestUtils.invokeMethod(repository, "releaseExpired", java.time.Instant.now());
    }

    /** One run of the recurring task that settles replies whose job ended. */
    private void watchReplies() throws Exception {
        context.getBeansOfType(taskmanager.jobs.RecurringTask.class).values().stream().filter(task -> task.name().equals("helpdesk.replies"))
            .findFirst().orElseThrow().run();
    }

    private String replyVersion(Browser browser, Setup setup, long number, UUID reply) {
        return "\"" + find(browser.get(ticketPath(setup, number)).json().get("replies"), reply).get("version").asLong() + "\"";
    }

    private Response sendAgain(Browser browser, Setup setup, long number, UUID reply, boolean duplicateAccepted) {
        return browser.send("POST", ticketPath(setup, number) + "/replies/" + reply + "/send",
            duplicateAccepted ? Map.of("duplicateAccepted", true) : Map.of(), replyVersion(browser, setup, number, reply));
    }

    private void awaitTrue(java.util.function.BooleanSupplier condition, String what) {
        long end = System.nanoTime() + java.time.Duration.ofSeconds(20).toNanos();
        while (!condition.getAsBoolean()) {
            if (System.nanoTime() > end) {
                throw new AssertionError("waited in vain: " + what);
            }
            Thread.onSpinWait();
            try {
                Thread.sleep(20);
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                throw new AssertionError(interrupted);
            }
        }
    }

    @Test
    void aReplyWhoseJobEndedWithoutAnOutcomeIsSettledAndCanBeSentAgain() throws Exception {
        Setup setup = setup();
        try (ScriptedSmtp server = new ScriptedSmtp(ScriptedSmtp.Mode.ACCEPT)) {
            smtp(setup, server.port());
            long number = (Long) ticketFromMail(setup, "Verwaist")[0];
            Browser replier = replier(setup);
            Browser jobs = person(AdministrationRight.JOBS_MANAGE);

            // The last attempt was handed to the mail server and its executor ended; the same for one that ended before.
            UUID handedOver = replyId(replier, setup, number, "Eins");
            jdbc.update("update helpdesk_reply set state = 'sending' where id = ?", handedOver);
            lastAttemptLost(handedOver);
            UUID waiting = replyId(replier, setup, number, "Zwei");
            lastAttemptLost(waiting);
            // The administration cancels the job of a reply that waits.
            UUID cancelled = replyId(replier, setup, number, "Drei");
            Response cancel = jobs.send("POST", "/api/v1/jobs/" + jobOf(cancelled) + "/cancel", null, null);
            assertEquals(200, cancel.status(), cancel.body());

            // Before the expired leases are given back, the jobs count as running: nothing is settled.
            watchReplies();
            assertEquals("sending", replyState(handedOver));
            assertEquals("pending", replyState(waiting));
            assertEquals("failed", replyState(cancelled));
            assertEquals("helpdesk.job_ended", errorOf(cancelled));

            releaseExpiredJobs();
            assertEquals("failed", jdbc.queryForObject("select state from job where id = ?", String.class, jobOf(handedOver)));
            watchReplies();
            assertEquals("uncertain", replyState(handedOver));
            assertEquals("helpdesk.send_interrupted", errorOf(handedOver));
            assertEquals("failed", replyState(waiting));
            assertEquals("helpdesk.job_ended", errorOf(waiting));
            assertEquals(0, server.connections(), "settling sends nothing");

            // Each can be sent again or recorded like any failed or uncertain reply.
            Response again = sendAgain(replier, setup, number, waiting, false);
            assertEquals(200, again.status(), again.body());
            assertNull(runReplyJob(waiting, 1));
            assertEquals("sent", replyState(waiting));
            Response settled = replier.send("POST", ticketPath(setup, number) + "/replies/" + handedOver + "/settle", null,
                replyVersion(replier, setup, number, handedOver));
            assertEquals(200, settled.status(), settled.body());
            assertEquals(1, server.handedOver().size());
        }
    }

    @Test
    void aReplyIsSettledWhenAPersonActsBeforeTheWatch() throws Exception {
        Setup setup = setup();
        try (ScriptedSmtp server = new ScriptedSmtp(ScriptedSmtp.Mode.ACCEPT)) {
            smtp(setup, server.port());
            long number = (Long) ticketFromMail(setup, "Sofort")[0];
            Browser replier = replier(setup);
            UUID reply = replyId(replier, setup, number, "Eins");
            String version = replyVersion(replier, setup, number, reply);
            lastAttemptLost(reply);
            releaseExpiredJobs();
            // Still shown as waiting, but a send again finds the job ended and sends with a new one.
            Response again = replier.send("POST", ticketPath(setup, number) + "/replies/" + reply + "/send", Map.of(), version);
            assertEquals(200, again.status(), again.body());
            assertEquals(2, again.json().get("sends").asInt());
            assertNull(runReplyJob(reply, 1));
            assertEquals("sent", replyState(reply));
            assertEquals(1, server.handedOver().size());
        }
    }

    @Test
    void anOldAttemptNeverChangesALaterSend() throws Exception {
        Setup setup = setup();
        try (ScriptedSmtp first = new ScriptedSmtp(ScriptedSmtp.Mode.HELD); ScriptedSmtp second = new ScriptedSmtp(ScriptedSmtp.Mode.HELD);
                ScriptedSmtp third = new ScriptedSmtp(ScriptedSmtp.Mode.HELD); ScriptedSmtp fourth = new ScriptedSmtp(ScriptedSmtp.Mode.HELD)) {
            long number = (Long) ticketFromMail(setup, "Runden")[0];
            Browser replier = replier(setup);

            // First order: the old attempt is accepted while the new send is under way, which then loses its answer.
            smtp(setup, first.port());
            UUID reply = replyId(replier, setup, number, "Eins");
            Future<RuntimeException> old = POOL.submit(() -> runReplyJob(reply, 1));
            awaitTrue(() -> first.handedOver().size() == 1, "the old attempt handed the mail over");
            lastAttemptLost(reply);
            releaseExpiredJobs();
            watchReplies();
            assertEquals("uncertain", replyState(reply));
            assertEquals(200, sendAgain(replier, setup, number, reply, true).status());
            smtp(setup, second.port());
            Future<RuntimeException> current = POOL.submit(() -> runReplyJob(reply, 1));
            awaitTrue(() -> second.handedOver().size() == 1, "the new send handed the mail over");
            first.release();
            assertNull(old.get(30, java.util.concurrent.TimeUnit.SECONDS));
            assertEquals("sending", replyState(reply), "the acceptance of the old attempt is not the outcome of the new send");
            second.mode(ScriptedSmtp.Mode.DROP_AFTER_DATA);
            second.release();
            RuntimeException missing = current.get(30, java.util.concurrent.TimeUnit.SECONDS);
            assertTrue(missing instanceof JobFailure known && known.code().equals("helpdesk.send_uncertain"), String.valueOf(missing));
            assertEquals("uncertain", replyState(reply));

            // Second order: the new send is accepted first, the old attempt loses its answer afterwards.
            smtp(setup, third.port());
            UUID other = replyId(replier, setup, number, "Zwei");
            Future<RuntimeException> late = POOL.submit(() -> runReplyJob(other, 1));
            awaitTrue(() -> third.handedOver().size() == 1, "the old attempt handed the mail over");
            lastAttemptLost(other);
            releaseExpiredJobs();
            watchReplies();
            assertEquals(200, sendAgain(replier, setup, number, other, true).status());
            smtp(setup, fourth.port());
            Future<RuntimeException> newer = POOL.submit(() -> runReplyJob(other, 1));
            awaitTrue(() -> fourth.handedOver().size() == 1, "the new send handed the mail over");
            fourth.release();
            assertNull(newer.get(30, java.util.concurrent.TimeUnit.SECONDS));
            assertEquals("sent", replyState(other));
            Object sentAt = jdbc.queryForObject("select sent_at from helpdesk_reply where id = ?", Object.class, other);
            third.mode(ScriptedSmtp.Mode.DROP_AFTER_DATA);
            third.release();
            RuntimeException lost = late.get(30, java.util.concurrent.TimeUnit.SECONDS);
            assertTrue(lost instanceof JobFailure known && known.code().equals("helpdesk.send_uncertain"), String.valueOf(lost));
            assertEquals("sent", replyState(other), "the missing answer of the old attempt does not make the sent reply uncertain");
            assertEquals(sentAt, jdbc.queryForObject("select sent_at from helpdesk_reply where id = ?", Object.class, other));
        }
    }

    @Test
    void aColleagueSendsAgainAfterTheAuthorLeftTheProject() throws Exception {
        Setup setup = setup();
        try (ScriptedSmtp server = new ScriptedSmtp(ScriptedSmtp.Mode.REFUSE_RECIPIENT)) {
            smtp(setup, server.port());
            long number = (Long) ticketFromMail(setup, "Vertretung")[0];
            Browser author = replier(setup);
            Browser colleague = replier(setup);
            UUID reply = replyId(author, setup, number, "Eins");
            runReplyJob(reply, 1);
            assertEquals("failed", replyState(reply));
            Response removed = setup.admin().send("DELETE", "/api/v1/projects/" + setup.project() + "/members/" + author.id, null,
                setup.admin().get("/api/v1/projects/" + setup.project()).etag());
            assertTrue(removed.status() == 200 || removed.status() == 204, removed.body());

            server.mode(ScriptedSmtp.Mode.ACCEPT);
            assertEquals(200, sendAgain(colleague, setup, number, reply, false).status());
            assertNull(runReplyJob(reply, 1));
            assertEquals("sent", replyState(reply), "the job checks the person who confirmed this send");
            assertEquals(colleague.id, jdbc.queryForObject("select updated_by from helpdesk_reply where id = ?", UUID.class, reply));

            // The one who confirmed leaving before the job runs stops the send.
            UUID second = replyId(colleague, setup, number, "Zwei");
            Response gone = setup.admin().send("DELETE", "/api/v1/projects/" + setup.project() + "/members/" + colleague.id, null,
                setup.admin().get("/api/v1/projects/" + setup.project()).etag());
            assertTrue(gone.status() == 200 || gone.status() == 204, gone.body());
            assertNull(runReplyJob(second, 1));
            assertEquals("failed", replyState(second));
            assertEquals("helpdesk.author_inactive", errorOf(second));
            assertEquals(1, server.handedOver().size());
        }
    }

    @Test
    void onlyPlainAddressesAreStoredForContactsAndMailboxes() {
        Setup setup = setup();
        for (String invalid : List.of("Lea <lea@nordwerk.example>", "lea@nordwerk.example (Lea)", "lea@nordwerk.example\r\nBcc: mia@suedtechnik.example",
                "Gruppe: lea@nordwerk.example;", "lea@nord\u0001werk.example")) {
            Response contact = setup.admin().send("POST", "/api/v1/helpdesk/contacts",
                Map.of("customerId", setup.customer(), "name", "Lea", "addresses", List.of(invalid)), null);
            assertEquals(400, contact.status(), invalid);
            assertTrue(contact.body().contains("addresses.invalid"), contact.body());
            Map<String, Object> request = mailboxRequest("Postfach " + COUNTER.incrementAndGet(), setup.project(), "support", MAIL_PASSWORD,
                MAIL.getImap().getPort(), AUTHSERV);
            request.put("address", invalid);
            Response mailbox = setup.admin().send("POST", "/api/v1/helpdesk/mailboxes", request, null);
            assertEquals(400, mailbox.status(), invalid);
            assertTrue(mailbox.body().contains("address.invalid"), mailbox.body());
        }
    }

    @Test
    void anAddressStoredBeforeThatIsNotPlainIsNotSentTo() throws Exception {
        Setup setup = setup();
        try (ScriptedSmtp server = new ScriptedSmtp(ScriptedSmtp.Mode.ACCEPT)) {
            smtp(setup, server.port());
            long number = (Long) ticketFromMail(setup, "Alt")[0];
            Browser replier = replier(setup);
            UUID reply = replyId(replier, setup, number, "Eins");
            // An address written before the strict check, with a second recipient hidden in a comment.
            jdbc.update("update helpdesk_contact_address set address = ? where contact_id = ?", setup.contactAddress() + " (x)", setup.contact());
            jdbc.update("update helpdesk_reply set to_address = ? where id = ?", setup.contactAddress() + " (x)", reply);
            assertNull(runReplyJob(reply, 1));
            assertEquals("failed", replyState(reply));
            assertEquals("helpdesk.recipient_changed", errorOf(reply));
            assertEquals(0, server.connections());
            Response form = reply(replier, setup, number, "Zwei");
            assertEquals(400, form.status(), form.body());
        }
    }

    @Test
    void aBrokenConnectionBeforeTheEndOfTheMailSentNothing() throws Exception {
        Setup setup = setup();
        try (ScriptedSmtp server = new ScriptedSmtp(ScriptedSmtp.Mode.DROP_AT_DATA)) {
            smtp(setup, server.port());
            long number = (Long) ticketFromMail(setup, "Abbruch vorher")[0];
            UUID reply = replyId(replier(setup), setup, number, "Eins");
            RuntimeException failure = runReplyJob(reply, 1);
            assertTrue(failure instanceof JobFailure known && !known.permanent(), String.valueOf(failure));
            assertEquals("pending", replyState(reply), "certainly not sent: the next attempt sends");
            assertEquals(0, server.handedOver().size());
            server.mode(ScriptedSmtp.Mode.ACCEPT);
            assertNull(runReplyJob(reply, 2));
            assertEquals("sent", replyState(reply));
        }
    }

    @Test
    void aServerThatChecksTheMailLongerThanTheConnectionTimeoutStillDelivers() throws Exception {
        Setup setup = setup();
        try (ScriptedSmtp server = new ScriptedSmtp(ScriptedSmtp.Mode.SLOW_ACCEPT)) {
            smtp(setup, server.port());
            long number = (Long) ticketFromMail(setup, "Langsam")[0];
            UUID reply = replyId(replier(setup), setup, number, "Eins");
            // The check takes six seconds, longer than the five of the connection and well within the sixty of an SMTP answer.
            assertNull(runReplyJob(reply, 1));
            assertEquals("sent", replyState(reply));
        }
    }

    /** The process of a connection the test holds open. */
    private static long pid(java.sql.Connection connection) throws SQLException {
        try (var statement = connection.createStatement(); var result = statement.executeQuery("select pg_backend_pid()")) {
            result.next();
            return result.getLong(1);
        }
    }

    /** The processes that wait for a lock the given process holds (TASK-063, H4: only this test's own waits count). */
    private List<Long> blockedBy(long pid) {
        return jdbc.queryForList("select pid::bigint from pg_stat_activity where ?::int = any(pg_blocking_pids(pid))", Long.class, pid);
    }

    private void deliverAnswer(Setup setup, String replyMessageId, String text) {
        deliverRaw(setup, confirmed("nordwerk.example") + "In-Reply-To: " + replyMessageId + "\r\nFrom: Lea Lang <" + setup.contactAddress()
            + ">\r\nTo: " + setup.address() + "\r\nSubject: Re: Anfrage\r\nMessage-ID: <" + UUID.randomUUID() + "@nordwerk.example>\r\n\r\n"
            + text + "\r\n");
    }

    @Test
    void aChangeOfTheCustomerDuringTheComparisonSendsTheAnswerToReview() throws Exception {
        Setup setup = setup();
        smtp(setup, MAIL.getSmtp().getPort());
        long number = (Long) ticketFromMail(setup, "Wechsel")[0];
        UUID ticket = jdbc.queryForObject("select id from ticket where project_id = ? and number = ?", UUID.class, setup.project(), number);
        Browser replier = replier(setup);
        UUID reply = replyId(replier, setup, number, "Eins");
        assertNull(runReplyJob(reply, 1));
        String replyMessageId = jdbc.queryForObject("select message_id from helpdesk_reply where id = ?", String.class, reply);
        Response other = setup.admin().send("POST", "/api/v1/helpdesk/customers", Map.of("name", "Südtechnik " + COUNTER.incrementAndGet(),
            "projects", List.of(setup.project())), null);
        UUID otherCustomer = UUID.fromString(other.json().get("id").asString());
        int mails = replier.get(ticketPath(setup, number)).json().get("mails").size();
        String lockKey = "helpdesk.ticket_customer:" + ticket;
        javax.sql.DataSource source = context.getBean(javax.sql.DataSource.class);

        // First order: the change holds the lock of the ticket when the answer is compared again, and commits first.
        deliverAnswer(setup, replyMessageId, "Danke");
        try (java.sql.Connection change = source.getConnection()) {
            change.setAutoCommit(false);
            try (var lock = change.prepareStatement("select pg_advisory_xact_lock(hashtextextended(?, 0))")) {
                lock.setString(1, lockKey);
                lock.executeQuery().close();
            }
            long changing = pid(change);
            Future<?> fetch = POOL.submit(() -> intake.fetch(setup.mailbox()));
            awaitTrue(() -> !blockedBy(changing).isEmpty(), "the answer waits for the lock of the ticket");
            try (var update = change.prepareStatement("update helpdesk_ticket_customer set customer_id = ?, contact_id = null where ticket_id = ?")) {
                update.setObject(1, otherCustomer);
                update.setObject(2, ticket);
                assertEquals(1, update.executeUpdate());
            }
            change.commit();
            fetch.get(30, java.util.concurrent.TimeUnit.SECONDS);
        }
        Map<String, Object> answer = jdbc.queryForMap("select state, reason, related_ticket_id from helpdesk_message where mailbox_id = ? order by uid desc limit 1",
            setup.mailbox());
        assertEquals("review", answer.get("state"));
        assertEquals("reply_customer_mismatch", answer.get("reason"));
        assertEquals(ticket, answer.get("related_ticket_id"));
        assertEquals(mails, jdbc.queryForObject("select count(*) from helpdesk_message where ticket_id = ?", Long.class, ticket).intValue());

        // Second order: the answer is compared and being added when the change starts; the answer commits first, the change waits.
        jdbc.update("update helpdesk_ticket_customer set customer_id = ?, contact_id = ? where ticket_id = ?", setup.customer(), setup.contact(), ticket);
        deliverAnswer(setup, replyMessageId, "Nochmals danke");
        Browser editor = reviewer(setup);
        try (java.sql.Connection held = source.getConnection()) {
            held.setAutoCommit(false);
            // Holding the ticket row stops the answer while it adds itself, after its comparison under the lock of the ticket.
            try (var lock = held.prepareStatement("select id from ticket where id = ? for update")) {
                lock.setObject(1, ticket);
                lock.executeQuery().close();
            }
            long holding = pid(held);
            Future<?> fetch = POOL.submit(() -> intake.fetch(setup.mailbox()));
            awaitTrue(() -> !blockedBy(holding).isEmpty(), "the answer is being added");
            long adding = blockedBy(holding).get(0);
            Future<Response> put = POOL.submit(() -> editor.send("PUT", ticketPath(setup, number) + "/customer",
                Map.of("customerId", otherCustomer), null));
            awaitTrue(() -> !blockedBy(adding).isEmpty(), "the change waits for the answer");
            assertFalse(put.isDone());
            held.commit();
            fetch.get(30, java.util.concurrent.TimeUnit.SECONDS);
            assertEquals(200, put.get(30, java.util.concurrent.TimeUnit.SECONDS).status());
        }
        Map<String, Object> joined = jdbc.queryForMap("select state, ticket_id from helpdesk_message where mailbox_id = ? order by uid desc limit 1",
            setup.mailbox());
        assertEquals("ticket", joined.get("state"), "compared before the change, the answer joins the ticket");
        assertEquals(ticket, joined.get("ticket_id"));
        assertEquals(mails + 1, jdbc.queryForObject("select count(*) from helpdesk_message where ticket_id = ?", Long.class, ticket).intValue());
        assertEquals(otherCustomer, jdbc.queryForObject("select customer_id from helpdesk_ticket_customer where ticket_id = ?", UUID.class, ticket),
            "the change follows afterwards");
    }

    @Test
    void aRetryOfTheAdministrationAndTheSettlingExcludeEachOther() throws Exception {
        Setup setup = setup();
        try (ScriptedSmtp server = new ScriptedSmtp(ScriptedSmtp.Mode.ACCEPT)) {
            smtp(setup, server.port());
            long number = (Long) ticketFromMail(setup, "Wiederholung")[0];
            Browser replier = replier(setup);
            UUID reply = replyId(replier, setup, number, "Eins");
            lastAttemptLost(reply);
            releaseExpiredJobs();
            UUID job = jobOf(reply);
            assertEquals("failed", jdbc.queryForObject("select state from job where id = ?", String.class, job));

            // The administration retries the ended job while the watch settles: the watch waits and then leaves the reply alone.
            javax.sql.DataSource source = context.getBean(javax.sql.DataSource.class);
            try (java.sql.Connection retry = source.getConnection()) {
                retry.setAutoCommit(false);
                try (var lock = retry.prepareStatement("select id from job where id = ? for update")) {
                    lock.setObject(1, job);
                    lock.executeQuery().close();
                }
                try (var update = retry.prepareStatement("update job set state = 'queued', attempts = 0, finished_at = null, run_at = now() where id = ?")) {
                    update.setObject(1, job);
                    assertEquals(1, update.executeUpdate());
                }
                long retrying = pid(retry);
                Future<?> watch = POOL.submit(() -> {
                    watchReplies();
                    return null;
                });
                awaitTrue(() -> !blockedBy(retrying).isEmpty(), "the watch waits for the retry");
                retry.commit();
                watch.get(30, java.util.concurrent.TimeUnit.SECONDS);
            }
            assertEquals("pending", replyState(reply), "a job that waits again is not settled");
            assertNull(runReplyJob(reply, 1));
            assertEquals("sent", replyState(reply));
            assertEquals(1, server.handedOver().size());

            // The other order: settled first, a later retry of the administration finds the reply settled and sends nothing.
            UUID second = replyId(replier, setup, number, "Zwei");
            lastAttemptLost(second);
            releaseExpiredJobs();
            watchReplies();
            assertEquals("failed", replyState(second));
            Response retried = person(AdministrationRight.JOBS_MANAGE).send("POST", "/api/v1/jobs/" + jobOf(second) + "/retry", null, null);
            assertEquals(200, retried.status(), retried.body());
            assertNull(runReplyJob(second, 1));
            assertEquals("failed", replyState(second));
            assertEquals(1, server.handedOver().size());
        }
    }

    @Test
    void aJobWithAnInvalidConfirmingPersonSendsNothing() throws Exception {
        Setup setup = setup();
        try (ScriptedSmtp server = new ScriptedSmtp(ScriptedSmtp.Mode.ACCEPT)) {
            smtp(setup, server.port());
            long number = (Long) ticketFromMail(setup, "Nutzlast")[0];
            UUID reply = replyId(replier(setup), setup, number, "Eins");
            jdbc.update("update job set payload = jsonb_set(payload, '{by}', '\"kein-konto\"') where id = ?", jobOf(reply));
            assertNull(runReplyJob(reply, 1));
            assertEquals("failed", replyState(reply));
            assertEquals("helpdesk.job_invalid", errorOf(reply));
            assertEquals(0, server.connections());
        }
    }

    @Test
    void manyRepliesWhoseJobsStillRunDoNotHideAnOrphan() throws Exception {
        Setup setup = setup();
        smtp(setup, MAIL.getSmtp().getPort());
        long number = (Long) ticketFromMail(setup, "Viele")[0];
        Browser replier = replier(setup);
        UUID active = replyId(replier, setup, number, "Aktiv");
        // 250 copies whose job still waits, all sorted before the orphan and older than it.
        jdbc.update("""
                insert into helpdesk_reply (id, company_id, project_id, ticket_id, mailbox_id, contact_id, from_address, to_address, subject, body,
                    message_id, in_reply_to, references_header, state, error_code, job_id, sends, attempted_at, sent_at, created_at, created_by,
                    updated_at, updated_by, version)
                select ('00000000-0000-4000-8000-' || lpad(n::text, 12, '0'))::uuid, company_id, project_id, ticket_id, mailbox_id, contact_id,
                    from_address, to_address, subject, body, '<copy-' || n || '-' || message_id || '>', in_reply_to, references_header, state,
                    error_code, job_id, sends, attempted_at, sent_at, created_at, created_by, updated_at - interval '1 hour', updated_by, version
                from helpdesk_reply, generate_series(1, 250) n where id = ?""", active);
        try {
            UUID orphan = replyId(replier, setup, number, "Verwaist");
            lastAttemptLost(orphan);
            releaseExpiredJobs();
            watchReplies();
            assertEquals("failed", replyState(orphan), "one run of the watch reaches every waiting reply");
            assertEquals("pending", replyState(active));
        } finally {
            jdbc.update("delete from helpdesk_reply where id::text like '00000000-0000-4000-8000-%'");
        }
    }

    @Test
    void aConnectionThatEndsInsideTheMailIsUncertainAndTheServerHoldsNothing() throws Exception {
        Setup setup = setup();
        try (ScriptedSmtp server = new ScriptedSmtp(ScriptedSmtp.Mode.DROP_IN_DATA)) {
            smtp(setup, server.port());
            long number = (Long) ticketFromMail(setup, "Abbruch mittendrin")[0];
            UUID reply = replyId(replier(setup), setup, number, "Eins\r\nZwei\r\nDrei");
            RuntimeException failure = runReplyJob(reply, 1);
            // The server waits for the end line before it drops the connection, so the sender has always written the whole mail
            // and cannot tell this from a lost answer (TASK-064, H2).
            assertTrue(failure instanceof JobFailure known && known.code().equals("helpdesk.send_uncertain"), String.valueOf(failure));
            assertEquals("uncertain", replyState(reply));
            assertEquals(0, server.handedOver().size());
            assertEquals(1, server.broken().size());
        }
    }

    private static String unknown(String prefix, int count) {
        return java.util.stream.IntStream.range(0, count).mapToObj(i -> prefix + i + "@unbekannt.example")
            .collect(java.util.stream.Collectors.joining(", "));
    }

    /** A confirmed mail of the contact of the setup for a scripted folder; {@code headers} may add recipients. */
    private static byte[] scripted(Setup setup, String id, String headers) {
        return (confirmed("nordwerk.example") + "From: Lea Lang <" + setup.contactAddress() + ">\r\nTo: " + setup.address() + "\r\n" + headers
            + "Subject: " + id + "\r\nMessage-ID: <" + id + "-" + UUID.randomUUID() + "@nordwerk.example>\r\nMIME-Version: 1.0\r\n"
            + "Content-Type: text/plain; charset=UTF-8\r\n\r\nText\r\n").getBytes(StandardCharsets.UTF_8);
    }

    private static void hold(java.util.concurrent.CountDownLatch gate) {
        try {
            assertTrue(gate.await(20, java.util.concurrent.TimeUnit.SECONDS), "the fetch did not arrive");
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new AssertionError(interrupted);
        }
    }

    private Browser member(Setup setup) {
        Browser member = person();
        Response added = setup.admin().send("PUT", "/api/v1/projects/" + setup.project() + "/members/" + member.id, null,
            setup.admin().get("/api/v1/projects/" + setup.project()).etag());
        assertEquals(200, added.status(), added.body());
        return member;
    }

    private void markAllUnseen(Setup setup) throws Exception {
        Store store = Session.getInstance(new Properties()).getStore("imap");
        store.connect("127.0.0.1", MAIL.getImap().getPort(), setup.account().getLogin(), MAIL_PASSWORD);
        try {
            Folder folder = store.getFolder("INBOX");
            folder.open(Folder.READ_WRITE);
            folder.setFlags(1, folder.getMessageCount(), new Flags(Flags.Flag.SEEN), false);
            folder.close(false);
        } finally {
            store.close();
        }
    }

    /** UIDVALIDITY and UID of the first mail in the folder of the setup. */
    private long[] firstOrigin(Setup setup) throws Exception {
        Store store = Session.getInstance(new Properties()).getStore("imap");
        store.connect("127.0.0.1", MAIL.getImap().getPort(), setup.account().getLogin(), MAIL_PASSWORD);
        try {
            Folder folder = store.getFolder("INBOX");
            folder.open(Folder.READ_ONLY);
            jakarta.mail.UIDFolder uids = (jakarta.mail.UIDFolder) folder;
            long[] origin = {uids.getUIDValidity(), uids.getUID(folder.getMessage(1))};
            folder.close(false);
            return origin;
        } finally {
            store.close();
        }
    }

    // ---------------------------------------------------------------- helpers

    private static JsonNode find(JsonNode list, UUID id) {
        for (JsonNode item : list) {
            if (item.get("id").asString().equals(id.toString())) {
                return item;
            }
        }
        throw new AssertionError("not in the list: " + id);
    }

    private static int freePort() throws IOException {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        }
    }
}
