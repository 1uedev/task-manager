package taskmanager;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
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
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.StreamSupport;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import taskmanager.identity.account.AccountService;
import taskmanager.platform.AdministrationRight;
import taskmanager.platform.CompanyContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * TASK-076 (DEC-106): the conversation of the customer portal through the real HTTP interface with the real identity,
 * permissions, projects, tickets, files and helpdesk modules and a real PostgreSQL: creating a request with an offered type,
 * the conversation that shows only what the customer may see, posts with attachments, answers of the support through the
 * portal, the visibility of attachments (case 8 of docs/PERMISSIONS.md), the filters and the marker of new answers, and the
 * events through which posts and answers act on the service deadlines like the mail paths.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class PortalConversationApiTest {
    private static final String DATABASE = freshDatabase();
    private static final Path STORE = newStore();
    private static final String KEY = Base64.getEncoder().encodeToString("0123456789abcdef0123456789abcdef".getBytes(StandardCharsets.US_ASCII));
    private static final String STRONG = "Correct-Horse-Battery-9";
    private static final AtomicInteger COUNTER = new AtomicInteger();
    private static final JsonMapper JSON = JsonMapper.builder().build();

    private static String freshDatabase() {
        try {
            return TestDatabase.createEmptyDatabase();
        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }

    private static Path newStore() {
        try {
            return Files.createTempDirectory("taskmanager-portal-conversation");
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    @DynamicPropertySource
    static void settings(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> DATABASE);
        registry.add("spring.datasource.username", TestDatabase::username);
        registry.add("spring.datasource.password", TestDatabase::password);
        registry.add("taskmanager.files.directory", STORE::toString);
        registry.add("taskmanager.helpdesk.secret-key", () -> KEY);
    }

    @Value("${local.server.port}") int port;
    @Autowired AccountService accounts;
    @Autowired JdbcTemplate jdbc;
    @Autowired CompanyContext companies;
    @Autowired PlatformTransactionManager transactions;

    // ---------------------------------------------------------------- a minimal browser

    record Response(int status, String body, String etag) {
        JsonNode json() {
            return JSON.readTree(body);
        }

        String code() {
            return json().get("code").asString();
        }

        List<String> violations() {
            JsonNode list = json().get("violations");
            return list == null ? List.of() : StreamSupport.stream(list.spliterator(), false).map(JsonNode::asString).toList();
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

        Response upload(String path, String name, byte[] content) {
            try {
                HttpRequest.Builder request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path + "?name="
                        + java.net.URLEncoder.encode(name, StandardCharsets.UTF_8)))
                    .header("Content-Type", "application/octet-stream").POST(HttpRequest.BodyPublishers.ofByteArray(content));
                List<String> pairs = new ArrayList<>();
                cookies.forEach((key, value) -> pairs.add(key + "=" + value));
                request.header("Cookie", String.join("; ", pairs));
                request.header("X-CSRF-Token", cookies.get("__Host-tm-csrf"));
                HttpResponse<String> response = http.send(request.build(), HttpResponse.BodyHandlers.ofString());
                return new Response(response.statusCode(), response.body(), null);
            } catch (IOException | InterruptedException e) {
                throw new IllegalStateException(e);
            }
        }
    }

    private Browser login(UUID id, String username, String oneTimePassword, boolean change) {
        Browser browser = new Browser();
        assertEquals(200, browser.get("/api/v1/session").status());
        Response login = browser.send("POST", "/api/v1/session", Map.of("username", username, "password", oneTimePassword), null);
        assertEquals(200, login.status(), login.body());
        if (change) {
            Response changed = browser.send("POST", "/api/v1/session/password",
                Map.of("currentPassword", oneTimePassword, "newPassword", STRONG), null);
            assertEquals(200, changed.status(), changed.body());
        }
        browser.id = id;
        return browser;
    }

    private Browser person(AdministrationRight... rights) {
        var issued = accounts.create("test", "intern-" + COUNTER.incrementAndGet(), null);
        if (rights.length > 0) {
            AdministrationFixture.grant(jdbc, companies, transactions, issued.account().id(), rights);
        }
        return login(issued.account().id(), issued.account().username(), issued.oneTimePassword(), true);
    }

    /** Grants project actions and ticket field rules in a group of its own. */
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

    // ---------------------------------------------------------------- the setting

    /**
     * Two projects released to Nordwerk (one of them also to Südtechnik), one project of nobody, a contact of each organization
     * and an agent who creates requests and sets their customer.
     */
    private record Setup(Browser admin, Browser agent, UUID shared, UUID second, UUID internal, UUID nordwerk, UUID nordwerkContact,
            UUID suedtechnik, UUID suedtechnikContact) {
    }

    private Setup setup() {
        int n = COUNTER.incrementAndGet();
        Browser admin = person(AdministrationRight.ACCOUNTS_MANAGE, AdministrationRight.PROJECTS_MANAGE, AdministrationRight.HELPDESK_MANAGE);
        Browser agent = person();
        UUID shared = project(admin, "PA" + n, agent);
        UUID second = project(admin, "PB" + n, agent);
        UUID internal = project(admin, "PI" + n, agent);
        for (UUID project : List.of(shared, second, internal)) {
            grant(agent.id, project, "ticket.read", "ticket.create", "ticket.edit", "READ:*", "WRITE:*");
        }
        UUID nordwerk = customer(admin, "Nordwerk " + n, List.of(shared, second));
        UUID suedtechnik = customer(admin, "Südtechnik " + n, List.of(shared));
        return new Setup(admin, agent, shared, second, internal, nordwerk, contact(admin, nordwerk, "lea" + n + "@nordwerk.example"),
            suedtechnik, contact(admin, suedtechnik, "tom" + n + "@suedtechnik.example"));
    }

    private UUID project(Browser admin, String key, Browser... members) {
        Response created = admin.send("POST", "/api/v1/projects", Map.of("key", key, "name", "Projekt " + key), null);
        assertEquals(201, created.status(), created.body());
        UUID project = UUID.fromString(created.json().get("id").asString());
        String version = created.etag();
        for (Browser member : members) {
            Response added = admin.send("PUT", "/api/v1/projects/" + project + "/members/" + member.id, null, version);
            assertEquals(200, added.status(), added.body());
            version = added.etag();
        }
        return project;
    }

    private static UUID customer(Browser admin, String name, List<UUID> projects) {
        Response customer = admin.send("POST", "/api/v1/helpdesk/customers", Map.of("name", name, "projects", projects), null);
        assertEquals(201, customer.status(), customer.body());
        return UUID.fromString(customer.json().get("id").asString());
    }

    private static UUID contact(Browser admin, UUID customer, String address) {
        Response contact = admin.send("POST", "/api/v1/helpdesk/contacts",
            Map.of("customerId", customer, "name", "Kontakt " + address, "addresses", List.of(address)), null);
        assertEquals(201, contact.status(), contact.body());
        return UUID.fromString(contact.json().get("id").asString());
    }

    /** A request of the agent with the given customer (or none), as the mail intake or the agent would set it. */
    private long request(Setup setup, UUID project, String title, UUID customer) {
        Response created = setup.agent().send("POST", "/api/v1/projects/" + project + "/tickets", Map.of("type", "task", "title", title), null);
        assertEquals(201, created.status(), created.body());
        UUID ticket = UUID.fromString(created.json().get("id").asString());
        if (customer != null) {
            jdbc.update("""
                    insert into helpdesk_ticket_customer(ticket_id, company_id, project_id, customer_id)
                    select id, company_id, project_id, ? from ticket where id = ?
                    """, customer, ticket);
        }
        return created.json().get("number").asLong();
    }

    private record Portal(UUID id, String username, String oneTimePassword) {
    }

    private Portal createPortal(Setup setup, UUID organization, UUID contact, List<UUID> projects) {
        Map<String, Object> body = new HashMap<>();
        body.put("username", "kunde-" + COUNTER.incrementAndGet());
        body.put("displayName", "Kunde");
        body.put("organizationId", organization);
        body.put("contactId", contact);
        body.put("projectIds", projects);
        Response created = setup.admin().send("POST", "/api/v1/portal-accounts", body, null);
        assertEquals(201, created.status(), created.body());
        JsonNode account = created.json().get("account");
        assertEquals(organization.toString(), account.get("organizationId").asString());
        assertNotNull(created.json().get("oneTimePassword").asString());
        return new Portal(UUID.fromString(account.get("id").asString()), account.get("username").asString(),
            created.json().get("oneTimePassword").asString());
    }

    private Browser portalSession(Portal portal) {
        return login(portal.id(), portal.username(), portal.oneTimePassword(), true);
    }

    private static List<Long> numbers(Response list) {
        assertEquals(200, list.status(), list.body());
        return StreamSupport.stream(list.json().spliterator(), false).map(node -> node.get("number").asLong()).sorted().toList();
    }

    // ---------------------------------------------------------------- the events of the service deadlines

    /** Collects the helpdesk events the SLA module listens to, so a test sees that the portal paths publish them like the mail paths. */
    @org.springframework.boot.test.context.TestConfiguration
    static class Events {
        static final List<Object> SEEN = new java.util.concurrent.CopyOnWriteArrayList<>();

        @org.springframework.context.event.EventListener
        void customerAnswered(taskmanager.helpdesk.CustomerAnswered event) {
            SEEN.add(event);
        }

        @org.springframework.context.event.EventListener
        void replySent(taskmanager.helpdesk.ReplySent event) {
            SEEN.add(event);
        }

        @org.springframework.context.event.EventListener
        void customerChanged(taskmanager.helpdesk.TicketCustomerChanged event) {
            SEEN.add(event);
        }

        static <T> List<T> of(Class<T> type, UUID ticket) {
            return SEEN.stream().filter(type::isInstance).map(type::cast).filter(event -> switch (event) {
                case taskmanager.helpdesk.CustomerAnswered e -> e.ticketId().equals(ticket);
                case taskmanager.helpdesk.ReplySent e -> e.ticketId().equals(ticket);
                case taskmanager.helpdesk.TicketCustomerChanged e -> e.ticketId().equals(ticket);
                default -> false;
            }).toList();
        }
    }

    // ---------------------------------------------------------------- helpers of the conversation

    private String offerFirstType(UUID project) {
        String type = jdbc.queryForObject("""
                select c.document -> 'ticketTypes' -> 0 ->> 'key' from project_configuration c join project p
                on p.id = c.project_id and p.configuration_version = c.version where p.id = ?
                """, String.class, project);
        jdbc.update("""
                update project_configuration c set document = jsonb_set(document, '{ticketTypes,0,portal}', 'true')
                from project p where p.id = c.project_id and p.configuration_version = c.version and p.id = ?
                """, project);
        return type;
    }

    private UUID ticketId(UUID project, long number) {
        return jdbc.queryForObject("select id from ticket where project_id = ? and number = ?", UUID.class, project, number);
    }

    private static String base(UUID project, long number) {
        return "/api/v1/portal/projects/" + project + "/tickets/" + number;
    }

    private static List<String> kinds(Response conversation) {
        assertEquals(200, conversation.status(), conversation.body());
        return StreamSupport.stream(conversation.json().spliterator(), false)
            .map(entry -> entry.get("kind").asString() + ":" + entry.get("author").asString()).toList();
    }

    private UUID mailbox(Setup setup, UUID project) {
        UUID id = UUID.randomUUID();
        UUID company = companies.find().orElseThrow();
        jdbc.update("""
                insert into helpdesk_mailbox (id, company_id, name, enabled, project_id, ticket_type, imap_host, imap_port, imap_security,
                    username, folder, smtp_host, smtp_port, smtp_security, address, max_bytes, version, created_at, created_by, updated_at, updated_by)
                values (?, ?, ?, false, ?, 'task', 'imap.example', 993, 'tls', 'support', 'INBOX', 'smtp.example', 465, 'tls',
                    'support@firma.example', 1000000, 1, now(), ?, now(), ?)
                """, id, company, "Postfach " + id, project, setup.agent().id, setup.agent().id);
        return id;
    }

    private void mail(UUID mailbox, UUID project, UUID ticket, UUID customer, String subject, int uid) {
        jdbc.update("""
                insert into helpdesk_message (id, company_id, mailbox_id, project_id, uid_validity, uid, received_at, from_address, subject, body,
                    size_bytes, state, ticket_id, customer_id, version)
                values (?, ?, ?, ?, 1, ?, now() - interval '1 hour', 'lea@nordwerk.example', ?, 'Text der Mail', 10, 'ticket', ?, ?, 1)
                """, UUID.randomUUID(), companies.find().orElseThrow(), mailbox, project, uid, subject, ticket, customer);
    }

    private void reply(UUID mailbox, UUID project, UUID ticket, UUID contact, String subject, String state, UUID by) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                insert into helpdesk_reply (id, company_id, project_id, ticket_id, mailbox_id, contact_id, from_address, to_address, subject, body,
                    message_id, state, job_id, sends, sent_at, created_at, created_by, updated_at, updated_by, version, customer_id)
                values (?, ?, ?, ?, ?, ?, 'support@firma.example', 'lea@nordwerk.example', ?, 'Antwort', ?, ?, ?, 1,
                    case when ? = 'sent' then now() - interval '30 minutes' end, now() - interval '40 minutes', ?, now(), ?, 1,
                    (select customer_id from helpdesk_contact where id = ?))
                """, id, companies.find().orElseThrow(), project, ticket, mailbox, contact, subject, "<" + id + "@firma.example>", state,
                UUID.randomUUID(), state, by, by, contact);
        if (state.equals("sent")) {
            // As the sender does it: the next position of the ticket (TASK-080).
            jdbc.update("""
                    with next as (insert into helpdesk_portal_position (ticket_id, position) values (?, 1)
                                  on conflict (ticket_id) do update set position = helpdesk_portal_position.position + 1 returning position)
                    update helpdesk_reply set portal_position = (select position from next) where id = ?
                    """, ticket, id);
        }
    }

    // ---------------------------------------------------------------- tests

    /** Rule 1: a request needs a type the project offers; customer and contact come from the account, not the form. */
    @Test
    void aPortalAccountCreatesRequestsOnlyWithOfferedTypes() {
        Setup setup = setup();
        Portal lea = createPortal(setup, setup.nordwerk(), setup.nordwerkContact(), List.of(setup.shared()));
        Browser portal = portalSession(lea);
        String create = "/api/v1/portal/projects/" + setup.shared() + "/tickets";
        Response refused = portal.send("POST", create, Map.of("type", "task", "title", "Drucker defekt"), null);
        assertEquals(400, refused.status(), refused.body());
        assertTrue(refused.violations().contains("type.not_offered"), refused.body());

        String type = offerFirstType(setup.shared());
        Response projects = portal.get("/api/v1/portal/projects");
        assertEquals(200, projects.status(), projects.body());
        JsonNode project = projects.json().get(0);
        assertEquals(type, project.get("ticketTypes").get(0).get("key").asString());
        assertEquals(1, project.get("ticketTypes").size());
        assertTrue(StreamSupport.stream(project.get("statuses").spliterator(), false)
            .anyMatch(status -> status.get("category").asString().equals("done")), projects.body());

        Map<String, Object> body = new HashMap<>();
        body.put("type", type);
        body.put("title", "Drucker defekt");
        body.put("description", "Seit heute Morgen");
        body.put("customerId", setup.suedtechnik());
        Response created = portal.send("POST", create, body, null);
        assertEquals(201, created.status(), created.body());
        long number = created.json().get("number").asLong();
        UUID ticket = ticketId(setup.shared(), number);
        Map<String, Object> link = jdbc.queryForMap("select customer_id, contact_id from helpdesk_ticket_customer where ticket_id = ?", ticket);
        assertEquals(setup.nordwerk(), link.get("customer_id"), "the organization of the account, whatever the form says");
        assertEquals(setup.nordwerkContact(), link.get("contact_id"));
        assertEquals(1, Events.of(taskmanager.helpdesk.TicketCustomerChanged.class, ticket).size(), "the deadlines start");
        assertEquals(List.of(number), numbers(portal.get("/api/v1/portal/projects/" + setup.shared() + "/tickets")));

        // Invalid input, the staff and another organization.
        Response empty = portal.send("POST", create, Map.of("type", type, "title", " "), null);
        assertEquals(400, empty.status(), empty.body());
        assertTrue(empty.violations().contains("title.invalid"), empty.body());
        assertEquals(404, setup.agent().send("POST", create, Map.of("type", type, "title", "Intern"), null).status());
        Portal tom = createPortal(setup, setup.suedtechnik(), null, List.of(setup.shared()));
        Browser other = portalSession(tom);
        assertEquals(404, other.get(base(setup.shared(), number) + "/conversation").status());
        assertEquals(404, other.send("POST", base(setup.shared(), number) + "/conversation", Map.of("body", "Hallo"), null).status());
        assertEquals(404, other.send("POST", "/api/v1/portal/projects/" + setup.second() + "/tickets", Map.of("type", type, "title", "x"), null).status(),
            "a project the account is not a member of");
    }

    /** Rule 2 and case 8: the conversation shows mails of the organization, sent mail answers and posts, nothing internal. */
    @Test
    void theConversationShowsOnlyWhatTheCustomerMaySee() {
        Setup setup = setup();
        grant(setup.agent().id, setup.shared(), "helpdesk.reply");
        Portal lea = createPortal(setup, setup.nordwerk(), setup.nordwerkContact(), List.of(setup.shared()));
        Browser portal = portalSession(lea);
        long number = request(setup, setup.shared(), "Anmeldung prüfen", setup.nordwerk());
        UUID ticket = ticketId(setup.shared(), number);
        UUID mailbox = mailbox(setup, setup.shared());
        mail(mailbox, setup.shared(), ticket, setup.nordwerk(), "Erste Mail", 1);
        mail(mailbox, setup.shared(), ticket, setup.suedtechnik(), "Mail einer anderen Organisation", 2);
        reply(mailbox, setup.shared(), ticket, setup.nordwerkContact(), "Gesendet", "sent", setup.agent().id);
        reply(mailbox, setup.shared(), ticket, setup.nordwerkContact(), "Gescheitert", "failed", setup.agent().id);
        reply(mailbox, setup.shared(), ticket, setup.nordwerkContact(), "Wartet", "pending", setup.agent().id);

        String internal = "/api/v1/projects/" + setup.shared() + "/tickets/" + number + "/helpdesk/portal-posts";
        Response answer = setup.agent().send("POST", internal, Map.of("body", "Wir prüfen das."), null);
        assertEquals(201, answer.status(), answer.body());
        UUID post = UUID.fromString(answer.json().get("id").asString());
        List<taskmanager.helpdesk.ReplySent> sent = Events.of(taskmanager.helpdesk.ReplySent.class, ticket);
        assertEquals(1, sent.size(), "a portal answer counts as first response");
        assertEquals(post, sent.get(0).replyId());

        Response conversation = portal.get(base(setup.shared(), number) + "/conversation");
        assertEquals(List.of("mail:customer", "reply:support", "post:support"), kinds(conversation));
        assertFalse(conversation.body().contains("Gescheitert"), conversation.body());
        assertFalse(conversation.body().contains("Wartet"), conversation.body());
        assertFalse(conversation.body().contains("anderen Organisation"), conversation.body());
        assertFalse(conversation.body().contains(setup.agent().id.toString()), "no account of the staff");
        // The internal routes stay closed to the portal account, the portal routes to the staff.
        assertEquals(404, portal.get(internal).status());
        assertEquals(404, setup.agent().get(base(setup.shared(), number) + "/conversation").status());
        Response posts = setup.agent().get(internal);
        assertEquals(200, posts.status(), posts.body());
        assertEquals("support", posts.json().get(0).get("authorKind").asString());

        // No portal answer without customer or without helpdesk.reply.
        long without = request(setup, setup.shared(), "Ohne Kunde", null);
        Response noCustomer = setup.agent().send("POST", "/api/v1/projects/" + setup.shared() + "/tickets/" + without + "/helpdesk/portal-posts",
            Map.of("body", "Hallo"), null);
        assertEquals(409, noCustomer.status(), noCustomer.body());
        assertEquals("helpdesk.portal_no_customer", noCustomer.code());
        Browser colleague = person();
        jdbc.update("insert into project_member (project_id, account_id, added_at, added_by) values (?, ?, now(), ?)", setup.shared(), colleague.id, colleague.id);
        grant(colleague.id, setup.shared(), "ticket.read", "READ:*");
        assertEquals(403, colleague.send("POST", internal, Map.of("body", "Hallo"), null).status());
    }

    /** Rules 3 and 7: posts carry own customer visible uploads; an internal attachment answers 404 in the portal until it is switched. */
    @Test
    void postsCarryOwnUploadsAndInternalAttachmentsStayHidden() {
        Setup setup = setup();
        Portal lea = createPortal(setup, setup.nordwerk(), setup.nordwerkContact(), List.of(setup.shared()));
        Portal ben = createPortal(setup, setup.nordwerk(), null, List.of(setup.shared()));
        Browser portal = portalSession(lea);
        Browser colleague = portalSession(ben);
        long number = request(setup, setup.shared(), "Rechnung fehlt", setup.nordwerk());
        UUID ticket = ticketId(setup.shared(), number);
        String files = base(setup.shared(), number) + "/attachments";

        Response own = portal.upload(files, "rechnung.pdf", "%PDF-1.4 Rechnung".getBytes(StandardCharsets.UTF_8));
        assertEquals(201, own.status(), own.body());
        UUID ownId = UUID.fromString(own.json().get("id").asString());
        String internalFiles = "/api/v1/projects/" + setup.shared() + "/tickets/" + number + "/attachments";
        Response hidden = setup.agent().upload(internalFiles, "notiz.txt", "intern".getBytes(StandardCharsets.UTF_8));
        assertEquals(201, hidden.status(), hidden.body());
        assertEquals("internal", hidden.json().get("visibility").asString());
        UUID hiddenId = UUID.fromString(hidden.json().get("id").asString());

        Response listed = portal.get(files);
        assertEquals(200, listed.status(), listed.body());
        assertEquals(1, listed.json().size());
        assertEquals(ownId.toString(), listed.json().get(0).get("id").asString());
        assertEquals(404, portal.get(files + "/" + hiddenId).status(), "an internal attachment does not exist in the portal");
        assertEquals(200, portal.get(files + "/" + ownId).status());

        String conversation = base(setup.shared(), number) + "/conversation";
        Response foreign = portal.send("POST", conversation, Map.of("body", "Anbei", "attachmentIds", List.of(hiddenId)), null);
        assertEquals(400, foreign.status(), foreign.body());
        assertTrue(foreign.violations().contains("attachmentIds.invalid"));
        Response notHers = colleague.send("POST", conversation, Map.of("body", "Anbei", "attachmentIds", List.of(ownId)), null);
        assertEquals(400, notHers.status(), "only the files the account uploaded itself");
        Response posted = portal.send("POST", conversation, Map.of("body", "Anbei die Rechnung", "attachmentIds", List.of(ownId)), null);
        assertEquals(201, posted.status(), posted.body());
        assertEquals("rechnung.pdf", posted.json().get("attachments").get(0).get("name").asString());
        assertEquals(1, Events.of(taskmanager.helpdesk.CustomerAnswered.class, ticket).size(), "a post counts as answer of the customer");
        assertEquals(posted.json().get("id").asString(), Events.of(taskmanager.helpdesk.CustomerAnswered.class, ticket).get(0).entryId().toString(),
            "the event names the post as its entry, which is the dedup key of the notification (TASK-194)");
        Response again = portal.send("POST", conversation, Map.of("body", "Nochmal", "attachmentIds", List.of(ownId)), null);
        assertEquals(400, again.status(), "a file belongs to one post");
        Response tooLong = portal.send("POST", conversation, Map.of("body", "x".repeat(100_001)), null);
        assertEquals(400, tooLong.status());

        // The colleague of the same organization sees the post, not as its own.
        Response seen = colleague.get(conversation);
        assertEquals(List.of("post:customer"), kinds(seen));
        assertFalse(seen.json().get(0).get("own").asBoolean());
        assertTrue(portal.get(conversation).json().get(0).get("own").asBoolean());

        // Switching the internal attachment makes it reachable; a wrong value is refused.
        Response wrong = setup.agent().send("PATCH", internalFiles + "/" + hiddenId, Map.of("visibility", "public"), null);
        assertEquals(400, wrong.status(), wrong.body());
        Response switched = setup.agent().send("PATCH", internalFiles + "/" + hiddenId, Map.of("visibility", "customer"), null);
        assertEquals(200, switched.status(), switched.body());
        assertEquals("customer", switched.json().get("visibility").asString());
        assertEquals(200, portal.get(files + "/" + hiddenId).status());
        assertEquals(2, portal.get(files).json().size());
        assertEquals(404, portal.send("PATCH", internalFiles + "/" + hiddenId, Map.of("visibility", "internal"), null).status());
    }

    /** Rule 6: filters by status, open or done and text, and the marker of new answers of the support until the request is opened. */
    @Test
    void theListFiltersAndMarksNewAnswers() {
        Setup setup = setup();
        grant(setup.agent().id, setup.shared(), "helpdesk.reply");
        Portal lea = createPortal(setup, setup.nordwerk(), setup.nordwerkContact(), List.of(setup.shared()));
        Browser portal = portalSession(lea);
        long open = request(setup, setup.shared(), "Drucker defekt", setup.nordwerk());
        long done = request(setup, setup.shared(), "Zugang gesperrt", setup.nordwerk());
        jdbc.update("update ticket set status = 'done' where id = ?", ticketId(setup.shared(), done));
        String list = "/api/v1/portal/projects/" + setup.shared() + "/tickets";
        assertEquals(List.of(done), numbers(portal.get(list + "?state=done")));
        assertEquals(List.of(open), numbers(portal.get(list + "?state=open")));
        assertEquals(List.of(open), numbers(portal.get(list + "?status=new")));
        assertEquals(List.of(done), numbers(portal.get(list + "?q=ZUGANG")));
        assertEquals(400, portal.get(list + "?state=closed").status());

        String activity = "/api/v1/portal/projects/" + setup.shared() + "/activity";
        assertTrue(StreamSupport.stream(portal.get(activity).json().spliterator(), false).noneMatch(row -> row.get("unread").asBoolean()));
        assertEquals(201, setup.agent().send("POST", "/api/v1/projects/" + setup.shared() + "/tickets/" + open + "/helpdesk/portal-posts",
            Map.of("body", "Techniker kommt morgen."), null).status());
        JsonNode rows = portal.get(activity).json();
        JsonNode row = StreamSupport.stream(rows.spliterator(), false).filter(r -> r.get("number").asLong() == open).findFirst().orElseThrow();
        assertTrue(row.get("unread").asBoolean(), rows.toString());
        assertNotNull(row.get("lastActivityAt").asString());
        assertEquals(400, portal.send("PUT", base(setup.shared(), open) + "/seen", null, null).status(), "the mark names what was shown");
        assertEquals(204, portal.send("PUT", base(setup.shared(), open) + "/seen", Map.of("position", shown(portal, setup.shared(), open)), null).status());
        row = StreamSupport.stream(portal.get(activity).json().spliterator(), false).filter(r -> r.get("number").asLong() == open).findFirst().orElseThrow();
        assertFalse(row.get("unread").asBoolean());
    }

    /** The highest position of an answer of the support the conversation shows, as the portal acknowledges it (TASK-080). */
    private long shown(Browser portal, UUID project, long number) {
        Response conversation = portal.get(base(project, number) + "/conversation");
        assertEquals(200, conversation.status(), conversation.body());
        long highest = 0;
        for (JsonNode entry : conversation.json()) {
            if (entry.hasNonNull("position")) {
                highest = Math.max(highest, entry.get("position").asLong());
            }
        }
        return highest;
    }

    private boolean unread(Browser portal, UUID project, long number) {
        Response rows = portal.get("/api/v1/portal/projects/" + project + "/activity");
        assertEquals(200, rows.status(), rows.body());
        return StreamSupport.stream(rows.json().spliterator(), false).filter(r -> r.get("number").asLong() == number).findFirst()
            .orElseThrow().get("unread").asBoolean();
    }

    /**
     * Finding F2 of docs/REVIEW_TASK-076-078_A11.md and docs/REVIEW_TASK-079_PR-239.md: the mark names the highest position of an
     * answer of the support the portal showed; an answer that arrives between reading the conversation and marking it stays new.
     */
    @Test
    void anAnswerAfterTheConversationWasReadStaysNew() {
        Setup setup = setup();
        grant(setup.agent().id, setup.shared(), "helpdesk.reply");
        Portal lea = createPortal(setup, setup.nordwerk(), setup.nordwerkContact(), List.of(setup.shared()));
        Browser portal = portalSession(lea);
        long number = request(setup, setup.shared(), "Gelesen", setup.nordwerk());
        String internal = "/api/v1/projects/" + setup.shared() + "/tickets/" + number + "/helpdesk/portal-posts";
        String seen = base(setup.shared(), number) + "/seen";
        assertEquals(201, setup.agent().send("POST", internal, Map.of("body", "Erste Antwort"), null).status());
        long shown = shown(portal, setup.shared(), number);
        assertEquals(1, shown);
        assertEquals(201, setup.agent().send("POST", internal, Map.of("body", "Zweite Antwort"), null).status());
        assertEquals(204, portal.send("PUT", seen, Map.of("position", shown), null).status());
        assertTrue(unread(portal, setup.shared(), number), "the second answer was not shown yet");
        // A lower mark changes nothing, a negative or missing one is refused.
        assertEquals(204, portal.send("PUT", seen, Map.of("position", 0), null).status());
        assertTrue(unread(portal, setup.shared(), number));
        assertEquals(400, portal.send("PUT", seen, Map.of("position", -1), null).status());
        assertEquals(400, portal.send("PUT", seen, Map.of("until", "2026-11-02T18:00:00Z"), null).status());
        assertEquals(204, portal.send("PUT", seen, Map.of("position", shown(portal, setup.shared(), number)), null).status());
        assertFalse(unread(portal, setup.shared(), number));
        // A mark beyond the answers counts as the last of them and does not hide later ones.
        assertEquals(204, portal.send("PUT", seen, Map.of("position", 999), null).status());
        assertEquals(201, setup.agent().send("POST", internal, Map.of("body", "Dritte Antwort"), null).status());
        assertTrue(unread(portal, setup.shared(), number), "a mark beyond the answers does not hide later answers");
    }

    /**
     * Finding F2 of docs/REVIEW_TASK-079_PR-239.md: an answer of the support that took its time before a post of the customer but
     * commits only after the portal read and acknowledged the conversation stays new. The answer is held inside its insert by a
     * trigger that waits for a lock of the test.
     */
    @Test
    void anAnswerStillBeingWrittenStaysNewThoughItsTimeIsEarlier() throws Exception {
        Setup setup = setup();
        grant(setup.agent().id, setup.shared(), "helpdesk.reply");
        Portal lea = createPortal(setup, setup.nordwerk(), setup.nordwerkContact(), List.of(setup.shared()));
        Browser portal = portalSession(lea);
        long number = request(setup, setup.shared(), "Überholt", setup.nordwerk());
        String internal = "/api/v1/projects/" + setup.shared() + "/tickets/" + number + "/helpdesk/portal-posts";
        assertEquals(201, setup.agent().send("POST", internal, Map.of("body", "Erste Antwort"), null).status());
        jdbc.execute("""
                create or replace function test_hold_portal_answer() returns trigger language plpgsql as $$
                begin
                    if new.body = 'Gehaltene Antwort' then
                        perform pg_advisory_xact_lock(80080);
                    end if;
                    return new;
                end $$
                """);
        jdbc.execute("create trigger test_hold_portal_answer before insert on helpdesk_portal_post for each row execute function test_hold_portal_answer()");
        var pool = java.util.concurrent.Executors.newSingleThreadExecutor();
        try (java.sql.Connection holder = java.sql.DriverManager.getConnection(DATABASE, TestDatabase.username(), TestDatabase.password())) {
            try (var statement = holder.createStatement()) {
                statement.execute("select pg_advisory_lock(80080)");
            }
            java.util.concurrent.Future<Integer> held = pool.submit(() ->
                setup.agent().send("POST", internal, Map.of("body", "Gehaltene Antwort"), null).status());
            long deadline = System.nanoTime() + java.util.concurrent.TimeUnit.SECONDS.toNanos(20);
            while (jdbc.queryForObject("select count(*) from pg_locks where locktype = 'advisory' and objid = 80080 and not granted and database = (select oid from pg_database where datname = current_database())", Integer.class) == 0) {
                assertTrue(System.nanoTime() < deadline, "the answer did not reach its insert");
                Thread.sleep(20);
            }
            Thread.sleep(50);
            assertEquals(201, portal.send("POST", base(setup.shared(), number) + "/conversation", Map.of("body", "Noch offen?"), null).status());
            Response before = portal.get(base(setup.shared(), number) + "/conversation");
            assertEquals(2, before.json().size(), before.body());
            assertEquals(204, portal.send("PUT", base(setup.shared(), number) + "/seen", Map.of("position", shown(portal, setup.shared(), number)), null).status());
            assertFalse(unread(portal, setup.shared(), number));
            try (var statement = holder.createStatement()) {
                statement.execute("select pg_advisory_unlock(80080)");
            }
            assertEquals(201, held.get(20, java.util.concurrent.TimeUnit.SECONDS));
        } finally {
            pool.shutdownNow();
            jdbc.execute("drop trigger if exists test_hold_portal_answer on helpdesk_portal_post");
            jdbc.execute("drop function if exists test_hold_portal_answer()");
        }
        UUID ticket = ticketId(setup.shared(), number);
        assertTrue(jdbc.queryForObject("""
                select a.created_at < c.created_at from helpdesk_portal_post a, helpdesk_portal_post c
                where a.ticket_id = ? and a.body = 'Gehaltene Antwort' and c.ticket_id = ? and c.body = 'Noch offen?'
                """, Boolean.class, ticket, ticket), "the held answer carries the earlier time");
        assertTrue(unread(portal, setup.shared(), number), "the answer was not shown, so it stays new");
        assertEquals(204, portal.send("PUT", base(setup.shared(), number) + "/seen", Map.of("position", shown(portal, setup.shared(), number)), null).status());
        assertFalse(unread(portal, setup.shared(), number));
    }

    /**
     * Finding F1 of docs/REVIEW_TASK-076-078_A11.md with Holger's rule "Nur neue Einträge" (DEC-109): after a change of the customer
     * the entries and files written for the former organization stay with it; the new one sees what is written for it from then
     * on. A file released again by the support reaches the new organization.
     */
    @Test
    void aChangeOfTheCustomerShowsTheNewOrganizationOnlyNewEntries() {
        Setup setup = setup();
        grant(setup.agent().id, setup.shared(), "helpdesk.reply");
        Portal lea = createPortal(setup, setup.nordwerk(), setup.nordwerkContact(), List.of(setup.shared()));
        Portal tom = createPortal(setup, setup.suedtechnik(), setup.suedtechnikContact(), List.of(setup.shared()));
        Browser nordwerk = portalSession(lea);
        Browser suedtechnik = portalSession(tom);
        long number = request(setup, setup.shared(), "Kundenwechsel", setup.nordwerk());
        jdbc.update("update helpdesk_ticket_customer set contact_id = ? where ticket_id = ?", setup.nordwerkContact(), ticketId(setup.shared(), number));
        UUID ticket = ticketId(setup.shared(), number);
        String conversation = base(setup.shared(), number) + "/conversation";
        String files = base(setup.shared(), number) + "/attachments";
        String internalFiles = "/api/v1/projects/" + setup.shared() + "/tickets/" + number + "/attachments";
        String internalPosts = "/api/v1/projects/" + setup.shared() + "/tickets/" + number + "/helpdesk/portal-posts";

        // Everything a customer can see, written while Nordwerk is the customer.
        Response upload = nordwerk.upload(files, "plan.pdf", "%PDF-1.4 Plan".getBytes(StandardCharsets.UTF_8));
        assertEquals(201, upload.status(), upload.body());
        UUID file = UUID.fromString(upload.json().get("id").asString());
        assertEquals(201, nordwerk.send("POST", conversation, Map.of("body", "Plan von Nordwerk", "attachmentIds", List.of(file)), null).status());
        assertEquals(201, setup.agent().send("POST", internalPosts, Map.of("body", "Antwort an Nordwerk"), null).status());
        UUID mailbox = mailbox(setup, setup.shared());
        mail(mailbox, setup.shared(), ticket, setup.nordwerk(), "Mail von Nordwerk", 1);
        reply(mailbox, setup.shared(), ticket, setup.nordwerkContact(), "Mailantwort an Nordwerk", "sent", setup.agent().id);
        Response note = setup.agent().upload(internalFiles, "notiz.txt", "Notiz".getBytes(StandardCharsets.UTF_8));
        UUID noteId = UUID.fromString(note.json().get("id").asString());
        assertEquals(200, setup.agent().send("PATCH", internalFiles + "/" + noteId, Map.of("visibility", "customer"), null).status());
        assertEquals(List.of("mail:customer", "reply:support", "post:customer", "post:support"), kinds(nordwerk.get(conversation)));
        assertEquals(2, nordwerk.get(files).json().size());
        assertEquals(404, suedtechnik.get(conversation).status());

        Response changed = setup.agent().send("PUT", "/api/v1/projects/" + setup.shared() + "/tickets/" + number + "/helpdesk/customer",
            Map.of("customerId", setup.suedtechnik()), null);
        assertEquals(200, changed.status(), changed.body());

        // The former customer loses the request, the new one sees nothing of the former one.
        assertEquals(404, nordwerk.get(conversation).status());
        Response empty = suedtechnik.get(conversation);
        assertEquals(List.of(), kinds(empty));
        Response noFiles = suedtechnik.get(files);
        assertEquals(200, noFiles.status(), noFiles.body());
        assertEquals(0, noFiles.json().size());
        assertEquals(404, suedtechnik.get(files + "/" + file).status());
        assertEquals(404, suedtechnik.get(files + "/" + noteId).status());
        assertFalse(unread(suedtechnik, setup.shared(), number), "an answer to the former customer is no new answer");
        Response refused = suedtechnik.send("POST", conversation, Map.of("body", "Alter Plan", "attachmentIds", List.of(file)), null);
        assertEquals(400, refused.status(), "a file of the former customer is not usable");

        // What is written from now on reaches the new organization.
        assertEquals(201, setup.agent().send("POST", internalPosts, Map.of("body", "Antwort an Südtechnik"), null).status());
        assertEquals(201, suedtechnik.send("POST", conversation, Map.of("body", "Danke"), null).status());
        Response fresh = suedtechnik.get(conversation);
        assertEquals(List.of("post:support", "post:customer"), kinds(fresh));
        assertFalse(fresh.body().contains("Nordwerk"), fresh.body());
        assertTrue(unread(suedtechnik, setup.shared(), number));
        // The internal view keeps every post.
        assertEquals(4, setup.agent().get(internalPosts).json().size());

        // The internal list shows that the new customer does not see the file yet; releasing it again is the deliberate release.
        JsonNode before = StreamSupport.stream(setup.agent().get(internalFiles).json().spliterator(), false)
            .filter(f -> f.get("id").asString().equals(noteId.toString())).findFirst().orElseThrow();
        assertEquals("customer", before.get("visibility").asString());
        assertFalse(before.get("customerCurrent").asBoolean());
        Response released = setup.agent().send("PATCH", internalFiles + "/" + noteId, Map.of("visibility", "customer"), null);
        assertEquals(200, released.status(), released.body());
        assertTrue(released.json().get("customerCurrent").asBoolean());
        assertEquals(200, suedtechnik.get(files + "/" + noteId).status());
        assertEquals(1, suedtechnik.get(files).json().size());
        assertEquals(1, jdbc.queryForObject("select count(*) from file_audit_event where attachment_id = ? and operation = 'attachment.audience' and detail = ?",
            Integer.class, noteId, setup.suedtechnik().toString()));
    }

    /** Two posts with the same file at the same time: exactly one carries it. */
    @Test
    void concurrentPostsWithTheSameFileLinkItOnce() throws Exception {
        Setup setup = setup();
        Portal lea = createPortal(setup, setup.nordwerk(), setup.nordwerkContact(), List.of(setup.shared()));
        Browser portal = portalSession(lea);
        long number = request(setup, setup.shared(), "Gleichzeitig", setup.nordwerk());
        Response own = portal.upload(base(setup.shared(), number) + "/attachments", "bild.png", new byte[] { (byte) 0x89, 'P', 'N', 'G', 1, 2, 3 });
        assertEquals(201, own.status(), own.body());
        UUID file = UUID.fromString(own.json().get("id").asString());
        var pool = java.util.concurrent.Executors.newFixedThreadPool(4);
        try {
            List<java.util.concurrent.Future<Integer>> results = new ArrayList<>();
            for (int i = 0; i < 4; i++) {
                results.add(pool.submit(() -> portal.send("POST", base(setup.shared(), number) + "/conversation",
                    Map.of("body", "Bild", "attachmentIds", List.of(file)), null).status()));
            }
            List<Integer> statuses = new ArrayList<>();
            for (var result : results) {
                statuses.add(result.get());
            }
            assertEquals(1, statuses.stream().filter(status -> status == 201).count(), statuses.toString());
            assertTrue(statuses.stream().allMatch(status -> status == 201 || status == 400 || status == 503), statuses.toString());
        } finally {
            pool.shutdownNow();
        }
        assertEquals(1, jdbc.queryForObject("select count(*) from helpdesk_portal_post_attachment where attachment_id = ?", Integer.class, file));
    }

    // ---------------------------------------------------------------- TASK-197: posts as new customer answers

    private static final String ANSWERS = "/api/v1/helpdesk/answers";

    private static String internalPosts(UUID project, long number) {
        return "/api/v1/projects/" + project + "/tickets/" + number + "/helpdesk/portal-posts";
    }

    private UUID customerPost(Browser portal, UUID project, long number, String text) {
        Response posted = portal.send("POST", base(project, number) + "/conversation", Map.of("body", text), null);
        assertEquals(201, posted.status(), posted.body());
        return jdbc.queryForObject("select id from helpdesk_portal_post where ticket_id = ? and body = ?", UUID.class, ticketId(project, number), text);
    }

    private long postVersion(UUID post) {
        return jdbc.queryForObject("select version from helpdesk_portal_post where id = ?", Long.class, post);
    }

    private static String match(long version) {
        return "\"" + version + "\"";
    }

    private List<String> answerOperations(UUID target) {
        return jdbc.queryForList("select operation from helpdesk_audit_event where target_id = ? order by id", String.class, target);
    }

    private static List<String> listedIds(Response list) {
        assertEquals(200, list.status(), list.body());
        return StreamSupport.stream(list.json().spliterator(), false).map(node -> node.get("id").asString()).toList();
    }

    /** A person who is a member of the project with the rights of a reply, the way an agent of the support works. */
    private Browser replier(Setup setup, UUID project) {
        Browser replier = person();
        jdbc.update("insert into project_member (project_id, account_id, added_at, added_by) values (?, ?, now(), ?)", project, replier.id, replier.id);
        grant(replier.id, project, "helpdesk.reply", "ticket.read", "READ:*");
        return replier;
    }

    /**
     * TASK-197 (DEC-211): a post of a portal account is a new customer answer like a mail until a person with the rights of a
     * reply marks it as seen for everybody, whether the ticket has an assignee or not; posts of the support never are.
     */
    @Test
    void aPortalPostIsANewAnswerUntilSomeoneMarksItAsSeen() {
        Setup setup = setup();
        Browser replier = replier(setup, setup.shared());
        Portal lea = createPortal(setup, setup.nordwerk(), setup.nordwerkContact(), List.of(setup.shared()));
        Browser portal = portalSession(lea);
        long number = request(setup, setup.shared(), "Ohne Zuständigkeit", setup.nordwerk());
        UUID ticket = ticketId(setup.shared(), number);
        long assigned = request(setup, setup.shared(), "Mit Zuständigkeit", setup.nordwerk());
        jdbc.update("update ticket set assignee = ? where id = ?", setup.agent().id, ticketId(setup.shared(), assigned));
        grant(setup.agent().id, setup.shared(), "helpdesk.reply");

        // An answer of the support is no new answer, neither in the list nor in the flags.
        Response support = setup.agent().send("POST", internalPosts(setup.shared(), number), Map.of("body", "Wir prüfen das."), null);
        assertEquals(201, support.status(), support.body());
        UUID supportPost = UUID.fromString(support.json().get("id").asString());
        assertFalse(support.json().get("newAnswer").asBoolean());
        assertEquals(List.of(), listedIds(replier.get(ANSWERS)));

        UUID post = customerPost(portal, setup.shared(), number, "Es geht noch nicht.");
        UUID other = customerPost(portal, setup.shared(), assigned, "Auch hier nicht.");
        long ticketVersion = jdbc.queryForObject("select version from ticket where id = ?", Long.class, ticket);
        Response list = replier.get(ANSWERS);
        assertEquals(List.of(other.toString(), post.toString()), listedIds(list), "newest first");
        JsonNode entry = list.json().get(1);
        assertEquals("post", entry.get("kind").asString());
        assertEquals(setup.shared().toString(), entry.get("projectId").asString());
        assertEquals(number, entry.get("number").asLong());
        assertTrue(entry.get("fromAddress").isNull() && entry.get("fromName").isNull() && entry.get("subject").isNull(), entry.toString());
        assertEquals(postVersion(post), entry.get("version").asLong());
        assertFalse(entry.get("receivedAt").asString().isBlank());
        assertFalse(list.body().contains("Es geht noch nicht"), "the text of the post is not in the list");

        // The flags of the ticket: the customer post is new and carries its version, the support post is not.
        Response posts = replier.get(internalPosts(setup.shared(), number));
        assertEquals(200, posts.status(), posts.body());
        assertEquals(List.of(supportPost.toString(), post.toString()), listedIds(posts));
        assertFalse(posts.json().get(0).get("newAnswer").asBoolean());
        assertTrue(posts.json().get(1).get("newAnswer").asBoolean());
        assertEquals(postVersion(post), posts.json().get(1).get("version").asLong());

        // Without the rights of a reply there is neither list nor marking; the rules of mail and contact apply as to a mail.
        Browser reader = person();
        jdbc.update("insert into project_member (project_id, account_id, added_at, added_by) values (?, ?, now(), ?)", setup.shared(), reader.id, reader.id);
        grant(reader.id, setup.shared(), "ticket.read", "READ:*");
        assertEquals(List.of(), listedIds(reader.get(ANSWERS)));
        assertEquals(403, reader.send("POST", ANSWERS + "/" + post + "/seen", null, match(postVersion(post))).status());
        Browser blind = person();
        jdbc.update("insert into project_member (project_id, account_id, added_at, added_by) values (?, ?, now(), ?)", setup.shared(), blind.id, blind.id);
        grant(blind.id, setup.shared(), "helpdesk.reply", "ticket.read", "READ:title", "READ:contact");
        assertEquals(List.of(), listedIds(blind.get(ANSWERS)));
        assertEquals(403, blind.send("POST", ANSWERS + "/" + post + "/seen", null, match(postVersion(post))).status());
        Browser unreadable = person();
        jdbc.update("insert into project_member (project_id, account_id, added_at, added_by) values (?, ?, now(), ?)", setup.shared(), unreadable.id, unreadable.id);
        grant(unreadable.id, setup.shared(), "helpdesk.reply", "READ:*");
        assertEquals(List.of(), listedIds(unreadable.get(ANSWERS)), "without ticket.read");
        assertEquals(404, unreadable.send("POST", ANSWERS + "/" + post + "/seen", null, match(postVersion(post))).status());
        // The portal account that wrote the post has no way to the internal list or marking.
        Response portalList = portal.get(ANSWERS);
        assertTrue(portalList.status() >= 400 || portalList.json().isEmpty(), "no internal list for a portal account: " + portalList.body());
        assertTrue(portal.send("POST", ANSWERS + "/" + post + "/seen", null, match(postVersion(post))).status() >= 400);
        assertTrue(postVersion(post) == 1 && answerOperations(post).isEmpty(), "nothing marked by any of them");
        Browser outside = person();
        Response unknown = outside.send("POST", ANSWERS + "/" + post + "/seen", null, match(postVersion(post)));
        assertEquals(404, unknown.status(), unknown.body());
        assertEquals("helpdesk.message_not_found", unknown.code());
        assertEquals(404, replier.send("POST", ANSWERS + "/" + UUID.randomUUID() + "/seen", null, "\"1\"").status());
        assertEquals(List.of(), answerOperations(post));

        // A marking needs the current version; a post of the support cannot be marked.
        long version = postVersion(post);
        assertEquals(428, replier.send("POST", ANSWERS + "/" + post + "/seen", null, null).status());
        assertEquals(412, replier.send("POST", ANSWERS + "/" + post + "/seen", null, match(version + 1)).status());
        Response refused = replier.send("POST", ANSWERS + "/" + supportPost + "/seen", null, match(postVersion(supportPost)));
        assertEquals(409, refused.status(), refused.body());
        assertEquals("helpdesk.answer_not_new", refused.code());
        Browser colleague = replier(setup, setup.shared());
        assertEquals(2, listedIds(colleague.get(ANSWERS)).size());
        Response seen = replier.send("POST", ANSWERS + "/" + post + "/seen", null, match(version));
        assertEquals(200, seen.status(), seen.body());
        assertEquals(post.toString(), seen.json().get("id").asString());
        assertEquals(version + 1, seen.json().get("version").asLong());
        assertEquals(match(version + 1), seen.etag());

        // It holds for everybody, a second marking is a conflict, the other post stays new, nothing else changed.
        assertEquals(List.of(other.toString()), listedIds(colleague.get(ANSWERS)));
        assertFalse(colleague.get(internalPosts(setup.shared(), number)).json().get(1).get("newAnswer").asBoolean());
        Response again = colleague.send("POST", ANSWERS + "/" + post + "/seen", null, seen.etag());
        assertEquals(409, again.status(), again.body());
        assertEquals("helpdesk.answer_not_new", again.code());
        assertEquals(List.of("answer.seen"), answerOperations(post));
        assertEquals("post", jdbc.queryForObject("select target_type from helpdesk_audit_event where target_id = ?", String.class, post));
        assertEquals(replier.id, jdbc.queryForObject("select seen_by from helpdesk_portal_post where id = ?", UUID.class, post));
        assertEquals(replier.id, jdbc.queryForObject("select actor_account_id from helpdesk_audit_event where target_id = ?", UUID.class, post));
        assertEquals(ticketVersion, jdbc.queryForObject("select version from ticket where id = ?", Long.class, ticket), "the ticket is not changed");
        assertEquals(1, jdbc.queryForObject("select count(*) from helpdesk_portal_post where ticket_id = ?", Integer.class, ticket) - 1,
            "one post of the customer besides the support answer");
        assertEquals(1, jdbc.queryForObject("select count(*) from helpdesk_portal_post where ticket_id = ? and seen_at is not null", Integer.class, ticket));
    }

    /** A customer post and a mail of the same ticket are listed together, newest first, and each is marked on its own. */
    @Test
    void mailsAndPostsShareOneListInTheOrderOfTheirArrival() {
        Setup setup = setup();
        Browser replier = replier(setup, setup.shared());
        Portal lea = createPortal(setup, setup.nordwerk(), setup.nordwerkContact(), List.of(setup.shared()));
        Browser portal = portalSession(lea);
        long number = request(setup, setup.shared(), "Gemischt", setup.nordwerk());
        UUID ticket = ticketId(setup.shared(), number);
        UUID mailbox = mailbox(setup, setup.shared());
        UUID first = customerPost(portal, setup.shared(), number, "Erster Beitrag");
        UUID mail = UUID.randomUUID();
        jdbc.update("""
                insert into helpdesk_message (id, company_id, mailbox_id, project_id, uid_validity, uid, received_at, from_address, subject, body,
                    size_bytes, state, ticket_id, customer_id, version, joined_at)
                values (?, ?, ?, ?, 1, 77, now(), 'lea@nordwerk.example', 'Mail dazwischen', 'Text', 10, 'ticket', ?, ?, 1, now())
                """, mail, companies.find().orElseThrow(), mailbox, setup.shared(), ticket, setup.nordwerk());
        UUID last = customerPost(portal, setup.shared(), number, "Letzter Beitrag");
        Response list = replier.get(ANSWERS);
        assertEquals(List.of(last.toString(), mail.toString(), first.toString()), listedIds(list));
        assertEquals(List.of("post", "mail", "post"), StreamSupport.stream(list.json().spliterator(), false).map(e -> e.get("kind").asString()).toList());
        assertEquals("Mail dazwischen", list.json().get(1).get("subject").asString());
        assertEquals(200, replier.send("POST", ANSWERS + "/" + mail + "/seen", null, match(1)).status());
        assertEquals(List.of(last.toString(), first.toString()), listedIds(replier.get(ANSWERS)));
        assertEquals(200, replier.send("POST", ANSWERS + "/" + first + "/seen", null, match(postVersion(first))).status());
        assertEquals(List.of(last.toString()), listedIds(replier.get(ANSWERS)));
        assertEquals(List.of("answer.seen"), answerOperations(mail));
        assertEquals(List.of("answer.seen"), answerOperations(first));
        assertEquals(List.of(), answerOperations(last));
    }

    /** Only the newest 100 of mails and posts together are listed, the oldest fall out. */
    @Test
    void theListOfNewAnswersStopsAtOneHundredEntriesInAllKinds() {
        Setup setup = setup();
        Browser replier = replier(setup, setup.shared());
        Portal lea = createPortal(setup, setup.nordwerk(), setup.nordwerkContact(), List.of(setup.shared()));
        Browser portal = portalSession(lea);
        long number = request(setup, setup.shared(), "Viele", setup.nordwerk());
        UUID ticket = ticketId(setup.shared(), number);
        UUID mailbox = mailbox(setup, setup.shared());
        for (int i = 0; i < 60; i++) {
            jdbc.update("""
                    insert into helpdesk_portal_post (id, company_id, project_id, ticket_id, author_kind, author_id, body, created_at, organization_id,
                        joined_at, version)
                    select gen_random_uuid(), company_id, project_id, id, 'customer', ?, ?, now() - (? || ' minutes')::interval,
                        ?, now() - (? || ' minutes')::interval, 1 from ticket where id = ?
                    """, lea.id(), "Beitrag " + i, 200 - 2 * i, setup.nordwerk(), 200 - 2 * i, ticket);
            jdbc.update("""
                    insert into helpdesk_message (id, company_id, mailbox_id, project_id, uid_validity, uid, received_at, from_address, subject, body,
                        size_bytes, state, ticket_id, customer_id, version, joined_at)
                    values (?, ?, ?, ?, 1, ?, now() - (? || ' minutes')::interval, 'lea@nordwerk.example', ?, 'Text', 10, 'ticket', ?, ?, 1,
                        now() - (? || ' minutes')::interval)
                    """, UUID.randomUUID(), companies.find().orElseThrow(), mailbox, setup.shared(), 1000 + i, 199 - 2 * i, "Mail " + i, ticket,
                setup.nordwerk(), 199 - 2 * i);
        }
        Response list = replier.get(ANSWERS);
        assertEquals(100, list.json().size(), "a cut of the merged list, not of each kind");
        List<Instant> times = StreamSupport.stream(list.json().spliterator(), false).map(e -> Instant.parse(e.get("receivedAt").asString())).toList();
        for (int i = 1; i < times.size(); i++) {
            assertFalse(times.get(i).isAfter(times.get(i - 1)), "newest first at " + i);
        }
        assertEquals(50, StreamSupport.stream(list.json().spliterator(), false).filter(e -> e.get("kind").asString().equals("post")).count());
    }

    /** A ticket that left its project takes the post out of reach like a mail: unknown, not marked, not audited. */
    @Test
    void aPostWhoseTicketLeftTheProjectIsUnknown() {
        Setup setup = setup();
        Browser replier = replier(setup, setup.shared());
        grant(replier.id, setup.internal(), "helpdesk.reply", "ticket.read", "READ:*");
        jdbc.update("insert into project_member (project_id, account_id, added_at, added_by) values (?, ?, now(), ?)", setup.internal(), replier.id, replier.id);
        Portal lea = createPortal(setup, setup.nordwerk(), setup.nordwerkContact(), List.of(setup.shared()));
        Browser portal = portalSession(lea);
        long number = request(setup, setup.shared(), "Umzug", setup.nordwerk());
        UUID ticket = ticketId(setup.shared(), number);
        UUID post = customerPost(portal, setup.shared(), number, "Ich bin noch hier.");
        long version = postVersion(post);
        jdbc.update("update ticket set project_id = ?, number = 999 where id = ?", setup.internal(), ticket);
        assertEquals(List.of(), listedIds(replier.get(ANSWERS)), "the list already leaves it out");
        Response seen = replier.send("POST", ANSWERS + "/" + post + "/seen", null, match(version));
        assertEquals(404, seen.status(), seen.body());
        assertEquals("helpdesk.message_not_found", seen.code());
        assertEquals(List.of(), answerOperations(post));
        assertEquals(version, postVersion(post));
        jdbc.update("update ticket set project_id = ?, number = ? where id = ?", setup.shared(), number, ticket);
        assertEquals(200, replier.send("POST", ANSWERS + "/" + post + "/seen", null, match(version)).status());
    }

    /** Two people mark the same post at once: one marking counts, the other gets the conflict of the old version. */
    @Test
    void twoPeopleWhoMarkAPostAtOnceLeaveOneMarking() throws Exception {
        Setup setup = setup();
        Browser first = replier(setup, setup.shared());
        Browser second = replier(setup, setup.shared());
        Portal lea = createPortal(setup, setup.nordwerk(), setup.nordwerkContact(), List.of(setup.shared()));
        Browser portal = portalSession(lea);
        long number = request(setup, setup.shared(), "Gleichzeitig markiert", setup.nordwerk());
        UUID post = customerPost(portal, setup.shared(), number, "Zweimal gesehen?");
        long before = postVersion(post);
        var pool = java.util.concurrent.Executors.newFixedThreadPool(2);
        try (java.sql.Connection holder = java.sql.DriverManager.getConnection(DATABASE, TestDatabase.username(), TestDatabase.password())) {
            holder.setAutoCommit(false);
            try (var lock = holder.prepareStatement("select 1 from helpdesk_portal_post where id = ? for update")) {
                lock.setObject(1, post);
                lock.executeQuery();
            }
            var a = pool.submit(() -> first.send("POST", ANSWERS + "/" + post + "/seen", null, match(before)));
            var b = pool.submit(() -> second.send("POST", ANSWERS + "/" + post + "/seen", null, match(before)));
            long deadline = System.nanoTime() + java.util.concurrent.TimeUnit.SECONDS.toNanos(20);
            while (jdbc.queryForObject("select count(*) from pg_stat_activity where wait_event_type = 'Lock' and datname = current_database()", Integer.class) < 2) {
                assertTrue(System.nanoTime() < deadline, "both markings wait for the post");
                Thread.sleep(20);
            }
            holder.rollback();
            List<Integer> statuses = new ArrayList<>(List.of(a.get(20, java.util.concurrent.TimeUnit.SECONDS).status(),
                b.get(20, java.util.concurrent.TimeUnit.SECONDS).status()));
            statuses.sort(null);
            assertEquals(List.of(200, 412), statuses);
        } finally {
            pool.shutdownNow();
        }
        assertEquals(before + 1, postVersion(post), "one step of the version");
        assertEquals(List.of("answer.seen"), answerOperations(post));
    }

    /** A lock that cannot be taken in time answers 503 `helpdesk.busy` with nothing changed; afterwards the marking works. */
    @Test
    void aHeldPostAnswersBusyAndIsNotMarked() throws Exception {
        Setup setup = setup();
        Browser replier = replier(setup, setup.shared());
        Portal lea = createPortal(setup, setup.nordwerk(), setup.nordwerkContact(), List.of(setup.shared()));
        Browser portal = portalSession(lea);
        long number = request(setup, setup.shared(), "Gehalten", setup.nordwerk());
        UUID post = customerPost(portal, setup.shared(), number, "Bitte lesen.");
        long version = postVersion(post);
        try (java.sql.Connection holder = java.sql.DriverManager.getConnection(DATABASE, TestDatabase.username(), TestDatabase.password())) {
            holder.setAutoCommit(false);
            try (var lock = holder.prepareStatement("select 1 from helpdesk_portal_post where id = ? for update")) {
                lock.setObject(1, post);
                lock.executeQuery();
            }
            Response busy = replier.send("POST", ANSWERS + "/" + post + "/seen", null, match(version));
            assertEquals(503, busy.status(), busy.body());
            assertEquals("helpdesk.busy", busy.code());
            holder.rollback();
        }
        assertEquals(version, postVersion(post));
        assertEquals(List.of(), answerOperations(post));
        assertEquals(200, replier.send("POST", ANSWERS + "/" + post + "/seen", null, match(version)).status());
    }

    /** A post a customer writes after a customer change is new for the new organization; support answers stay as they are. */
    @Test
    void postsOfAnEarlierCustomerStayNewAndPostsOfTheSupportNeverAre() {
        Setup setup = setup();
        Browser replier = replier(setup, setup.shared());
        grant(setup.agent().id, setup.shared(), "helpdesk.reply");
        Portal lea = createPortal(setup, setup.nordwerk(), setup.nordwerkContact(), List.of(setup.shared()));
        Browser portal = portalSession(lea);
        long number = request(setup, setup.shared(), "Kundenwechsel", setup.nordwerk());
        UUID ticket = ticketId(setup.shared(), number);
        UUID post = customerPost(portal, setup.shared(), number, "Vor dem Wechsel");
        assertEquals(201, setup.agent().send("POST", internalPosts(setup.shared(), number), Map.of("body", "Antwort"), null).status());
        jdbc.update("update helpdesk_ticket_customer set customer_id = ? where ticket_id = ?", setup.suedtechnik(), ticket);
        assertEquals(List.of(post.toString()), listedIds(replier.get(ANSWERS)), "the post stays new whatever the customer is now");
        assertEquals(0, jdbc.queryForObject("select count(*) from helpdesk_portal_post where author_kind = 'support' and joined_at is not null", Integer.class));
    }
}
