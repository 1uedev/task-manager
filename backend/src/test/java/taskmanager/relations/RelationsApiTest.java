package taskmanager.relations;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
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
import taskmanager.identity.account.AccountService;
import taskmanager.platform.AdministrationRight;
import taskmanager.platform.CompanyContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * TASK-193: relations of tickets and their links with wiki pages through the real HTTP interface with the real permissions,
 * projects, tickets and wiki modules and a real PostgreSQL: both sides and both histories without a change of the version, the
 * rights of both sides (a ticket the person may not read is neither shown nor counted nor told in the history), cycles, the one
 * original of a duplicate, the limit, the wiki links with their archive behavior and the locks under concurrency.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class RelationsApiTest {
    private static final String DATABASE = freshDatabase();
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

    @DynamicPropertySource
    static void settings(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> DATABASE);
        registry.add("spring.datasource.username", TestDatabase::username);
        registry.add("spring.datasource.password", TestDatabase::password);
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
        var issued = accounts.create("test", "rel-" + COUNTER.incrementAndGet(), null);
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

    /** Grants actions and field rules ("ticket:READ:title") in a group of its own for one project; returns the group. */
    private UUID grant(UUID account, UUID project, String... rules) {
        UUID group = UUID.randomUUID();
        new TransactionTemplate(transactions).executeWithoutResult(status -> {
            UUID companyId = companies.find().orElseGet(companies::create);
            jdbc.update("insert into permissions_revision(company_id) values (?) on conflict do nothing", companyId);
            jdbc.update("insert into permissions_group(company_id, id, name) values (?, ?, ?)", companyId, group, "fixture-" + group);
            for (String rule : rules) {
                if (!rule.contains(":")) {
                    jdbc.update("insert into permissions_action(company_id, group_id, project_id, action_key) values (?, ?, ?, ?)",
                        companyId, group, project, rule);
                    continue;
                }
                String[] parts = rule.split(":");
                jdbc.update("""
                        insert into permissions_field(company_id, group_id, project_id, resource_type, field_key, operation, effect)
                        values (?, ?, ?, ?, ?, ?, 'ALLOW')
                        """, companyId, group, project, parts[0], parts[2], parts[1]);
            }
            jdbc.update("insert into permissions_membership(company_id, group_id, user_id) values (?, ?, ?)", companyId, group, account);
            jdbc.update("update permissions_revision set revision = revision + 1 where company_id = ?", companyId);
        });
        return group;
    }

    // ---------------------------------------------------------------- fixtures

    private record Setup(UUID project, String key, Browser admin) {
    }

    private Setup project() {
        int n = COUNTER.incrementAndGet();
        Browser admin = person(AdministrationRight.PROJECTS_MANAGE);
        Response created = admin.send("POST", "/api/v1/projects", Map.of("key", "RL" + n, "name", "Beziehungen " + n), null);
        assertEquals(201, created.status(), created.body());
        return new Setup(UUID.fromString(created.json().get("id").asString()), "RL" + n, admin);
    }

    private void add(Setup setup, UUID account) {
        Response current = setup.admin().get("/api/v1/projects/" + setup.project());
        assertEquals(200, current.status(), current.body());
        Response added = setup.admin().send("PUT", "/api/v1/projects/" + setup.project() + "/members/" + account, null, current.etag());
        assertEquals(200, added.status(), added.body());
    }

    private static final String[] READ = { "ticket.read", "ticket:READ:title", "ticket:READ:status", "ticket:READ:type", "ticket:READ:relations" };
    private static final String[] EDIT = { "ticket.create", "ticket.edit", "ticket:WRITE:title", "ticket:WRITE:type", "ticket:WRITE:status",
        "ticket:WRITE:relations", "wiki.read", "wiki.edit", "wiki.publish" };

    private static String[] join(String[]... lists) {
        List<String> all = new ArrayList<>();
        for (String[] list : lists) {
            all.addAll(List.of(list));
        }
        return all.toArray(String[]::new);
    }

    private Browser member(Setup setup, String... rules) {
        Browser browser = person();
        add(setup, browser.id);
        grant(browser.id, setup.project(), rules);
        return browser;
    }

    /** Joins an existing person to another project with rules. */
    private void join(Setup setup, Browser browser, String... rules) {
        add(setup, browser.id);
        grant(browser.id, setup.project(), rules);
    }

    private Browser editor(Setup setup) {
        return member(setup, join(READ, EDIT));
    }

    private record Ticket(UUID id, long number, String key, Setup setup) {
    }

    private Ticket ticket(Browser who, Setup setup, String title) {
        Response created = who.send("POST", "/api/v1/projects/" + setup.project() + "/tickets", Map.of("type", "task", "title", title), null);
        assertEquals(201, created.status(), created.body());
        return new Ticket(UUID.fromString(created.json().get("id").asString()), created.json().get("number").asLong(),
            created.json().get("key").asString(), setup);
    }

    private static String path(Ticket ticket) {
        return "/api/v1/relations/projects/" + ticket.setup().project() + "/tickets/" + ticket.number();
    }

    private Response relate(Browser who, Ticket on, String kind, Ticket other) {
        return who.send("POST", path(on), Map.of("kind", kind, "ticketId", other.id().toString()), null);
    }

    private static JsonNode view(Browser who, Ticket ticket) {
        Response response = who.get(path(ticket));
        assertEquals(200, response.status(), response.body());
        return response.json();
    }

    private static List<String> directions(JsonNode view) {
        List<String> keys = new ArrayList<>();
        view.get("relations").forEach(r -> keys.add(r.get("direction").asString() + " " + r.get("ticket").get("key").asString()));
        return keys;
    }

    private static List<String> history(Browser who, Ticket ticket) {
        Response history = who.get("/api/v1/projects/" + ticket.setup().project() + "/tickets/" + ticket.number() + "/history");
        assertEquals(200, history.status(), history.body());
        List<String> values = new ArrayList<>();
        history.json().forEach(entry -> entry.get("changes").forEach(change -> {
            if ("relations".equals(change.get("field").asString())) {
                String from = change.get("from").asString(null);
                String to = change.get("to").asString(null);
                values.add((from == null ? "" : "-" + from) + (to == null ? "" : "+" + to));
            }
        }));
        return values;
    }

    private static long version(Browser who, Ticket ticket) {
        Response response = who.get("/api/v1/projects/" + ticket.setup().project() + "/tickets/" + ticket.number());
        assertEquals(200, response.status(), response.body());
        return response.json().get("version").asLong();
    }

    private UUID page(Browser who, Setup setup, String title, boolean publish) {
        Response created = who.send("POST", "/api/v1/wiki/projects/" + setup.project() + "/pages", Map.of("title", title, "content",
            Map.of("type", "doc", "content", List.of(Map.of("type", "paragraph", "content", List.of(Map.of("type", "text", "text", "Inhalt")))))), null);
        assertEquals(201, created.status(), created.body());
        UUID page = UUID.fromString(created.json().get("id").asString());
        if (publish) {
            Response published = who.send("POST", "/api/v1/wiki/pages/" + page + "/publish", Map.of("revision", 1), created.etag());
            assertEquals(200, published.status(), published.body());
        }
        return page;
    }

    private static void assertInvalid(Response response, String violation) {
        assertEquals(400, response.status(), response.body());
        List<String> violations = new ArrayList<>();
        response.json().get("violations").forEach(v -> violations.add(v.asString()));
        assertTrue(violations.contains(violation), response.body());
    }

    // ---------------------------------------------------------------- tests

    /** Acceptance 1: DEV-1 blocks DEV-2, shown on both with their own wording, in both histories, versions unchanged, removable from either side. */
    @Test
    void aRelationIsShownOnBothTicketsWithBothHistoriesAndNoChangeOfVersion() {
        Setup setup = project();
        Browser editor = editor(setup);
        Ticket blocker = ticket(editor, setup, "Blockierend");
        Ticket blocked = ticket(editor, setup, "Blockiert");
        long blockerVersion = version(editor, blocker);
        long blockedVersion = version(editor, blocked);

        Response added = relate(editor, blocker, "blocks", blocked);
        assertEquals(200, added.status(), added.body());
        assertEquals(List.of("blocks " + blocked.key()), directions(added.json()));
        assertEquals(List.of("blocked_by " + blocker.key()), directions(view(editor, blocked)));
        assertEquals(1, view(editor, blocked).get("blocked").asInt());
        assertEquals(0, view(editor, blocker).get("blocked").asInt());
        assertEquals("Blockiert", added.json().get("relations").get(0).get("ticket").get("title").asString());
        assertEquals("Neu", added.json().get("relations").get(0).get("ticket").get("statusName").asString());
        assertFalse(added.json().get("relations").get(0).get("ticket").get("done").asBoolean());

        assertEquals(blockerVersion, version(editor, blocker));
        assertEquals(blockedVersion, version(editor, blocked));
        assertEquals(List.of("+blocks:" + blocked.id() + ":" + blocked.key()), history(editor, blocker));
        assertEquals(List.of("+blocked_by:" + blocker.id() + ":" + blocker.key()), history(editor, blocked));

        // The list names the open blocker; with the blocker done, nothing blocks any more.
        Response list = editor.get("/api/v1/projects/" + setup.project() + "/tickets");
        assertEquals(200, list.status(), list.body());
        for (JsonNode item : list.json()) {
            assertEquals(item.get("number").asLong() == blocked.number() ? 1 : 0, item.get("blocked").asInt(), item.toString());
        }
        long v = version(editor, blocker);
        Response started = editor.send("PATCH", "/api/v1/projects/" + setup.project() + "/tickets/" + blocker.number(), Map.of("status", "in_progress"), "\"" + v + "\"");
        assertEquals(200, started.status(), started.body());
        Response finished = editor.send("PATCH", "/api/v1/projects/" + setup.project() + "/tickets/" + blocker.number(), Map.of("status", "done"), started.etag());
        assertEquals(200, finished.status(), finished.body());
        JsonNode after = view(editor, blocked);
        assertEquals(0, after.get("blocked").asInt());
        assertTrue(after.get("relations").get(0).get("ticket").get("done").asBoolean());
        assertEquals("done", after.get("relations").get(0).get("ticket").get("status").asString());

        // Removed from the other side; both histories carry the removal and the versions stay.
        long beforeRemoval = version(editor, blocked);
        String relationId = after.get("relations").get(0).get("id").asString();
        Response removed = editor.send("DELETE", path(blocked) + "/" + relationId, null, null);
        assertEquals(200, removed.status(), removed.body());
        assertEquals(0, removed.json().get("relations").size());
        assertEquals(0, view(editor, blocker).get("relations").size());
        assertEquals(beforeRemoval, version(editor, blocked));
        assertEquals(List.of("+blocks:" + blocked.id() + ":" + blocked.key(), "-blocks:" + blocked.id() + ":" + blocked.key()), history(editor, blocker));
        assertEquals(List.of("+blocked_by:" + blocker.id() + ":" + blocker.key(), "-blocked_by:" + blocker.id() + ":" + blocker.key()), history(editor, blocked));
        assertEquals(404, editor.send("DELETE", path(blocked) + "/" + relationId, null, null).status());
    }

    /** The five directions are stored once and read back from both sides; "related" exists once for a pair whichever side asks. */
    @Test
    void everyKindIsStoredOnceAndReadFromBothSides() {
        Setup setup = project();
        Browser editor = editor(setup);
        Ticket a = ticket(editor, setup, "A");
        Ticket b = ticket(editor, setup, "B");
        Ticket c = ticket(editor, setup, "C");
        Ticket d = ticket(editor, setup, "D");
        assertEquals(200, relate(editor, a, "related", b).status());
        assertEquals(409, relate(editor, b, "related", a).status());
        assertEquals("relation.exists", relate(editor, a, "related", b).code());
        assertEquals(List.of("related " + b.key()), directions(view(editor, a)));
        assertEquals(List.of("related " + a.key()), directions(view(editor, b)));
        assertEquals(200, relate(editor, c, "has_duplicate", a).status());
        // c is the original of a: a is its duplicate.
        assertEquals(List.of("related " + b.key(), "duplicate_of " + c.key()), directions(view(editor, a)));
        assertEquals(List.of("has_duplicate " + a.key()), directions(view(editor, c)));
        assertEquals(200, relate(editor, d, "blocked_by", a).status());
        assertEquals(List.of("blocked_by " + a.key()), directions(view(editor, d)));
        assertTrue(directions(view(editor, a)).contains("blocks " + d.key()));
        // The same pair may carry another kind; a kind in one direction exists once.
        assertEquals(200, relate(editor, a, "blocks", b).status());
        assertEquals("relation.exists", relate(editor, a, "blocks", b).code());
        assertEquals("relation.exists", relate(editor, b, "blocked_by", a).code());
    }

    /** Acceptance 3: no cycles of "blocks" and "duplicate of" also over chains, one original per duplicate, never itself, input errors. */
    @Test
    void cyclesDuplicatesAndInputErrors() {
        Setup setup = project();
        Browser editor = editor(setup);
        Ticket a = ticket(editor, setup, "A");
        Ticket b = ticket(editor, setup, "B");
        Ticket c = ticket(editor, setup, "C");
        assertEquals(200, relate(editor, a, "blocks", b).status());
        assertEquals(200, relate(editor, b, "blocks", c).status());
        assertEquals("relation.cycle", relate(editor, c, "blocks", a).code(), "over a chain");
        assertEquals("relation.cycle", relate(editor, a, "blocked_by", c).code(), "the same edge read from the other side");
        assertEquals("relation.cycle", relate(editor, b, "blocks", a).code(), "directly back");
        assertEquals(200, relate(editor, a, "blocks", c).status(), "a second way is no cycle");
        assertEquals(200, relate(editor, a, "related", c).status(), "related has no direction");
        assertEquals(200, relate(editor, c, "related", b).status());

        Ticket x = ticket(editor, setup, "X");
        Ticket y = ticket(editor, setup, "Y");
        Ticket z = ticket(editor, setup, "Z");
        assertEquals(200, relate(editor, x, "duplicate_of", y).status());
        assertEquals("relation.has_original", relate(editor, x, "duplicate_of", z).code(), "one original per duplicate");
        assertEquals("relation.has_original", relate(editor, z, "has_duplicate", x).code());
        assertEquals("relation.cycle", relate(editor, y, "duplicate_of", x).code());
        assertEquals(200, relate(editor, y, "duplicate_of", z).status(), "a chain of duplicates is allowed");
        assertEquals("relation.cycle", relate(editor, z, "duplicate_of", x).code(), "over the chain of duplicates");
        assertEquals(200, relate(editor, z, "blocks", x).status(), "another kind has its own graph");

        assertInvalid(relate(editor, a, "blocks", a), "ticketId.self");
        assertInvalid(editor.send("POST", path(a), Map.of("kind", "friend", "ticketId", b.id().toString()), null), "kind.invalid");
        assertInvalid(editor.send("POST", path(a), Map.of("ticketId", b.id().toString()), null), "kind.invalid");
        assertInvalid(editor.send("POST", path(a), Map.of("kind", "related"), null), "ticketId.invalid");
        assertInvalid(editor.send("POST", path(a), Map.of("kind", "related", "ticketId", UUID.randomUUID().toString()), null), "ticketId.unknown");
        assertInvalid(editor.send("GET", path(a) + "?language=fr", null, null), "language.invalid");
        assertEquals(404, editor.get("/api/v1/relations/projects/" + setup.project() + "/tickets/9999").status());
        assertEquals(404, editor.get("/api/v1/relations/projects/" + UUID.randomUUID() + "/tickets/1").status());
        assertEquals(404, editor.send("DELETE", path(a) + "/" + UUID.randomUUID(), null, null).status());
        // A relation cannot be removed through a ticket it does not join.
        Response ab = editor.get(path(a));
        String relationOfA = ab.json().get("relations").get(0).get("id").asString();
        assertEquals(404, editor.send("DELETE", path(z) + "/" + relationOfA, null, null).status());
    }

    /** Acceptance 5: at most 50 relations per ticket, counted on both tickets, also the ones the caller does not see. */
    @Test
    void aTicketCarriesAtMostFiftyRelations() {
        Setup setup = project();
        Browser editor = editor(setup);
        Ticket hub = ticket(editor, setup, "Hub");
        UUID company = jdbc.queryForObject("select company_id from ticket where id = ?", UUID.class, hub.id());
        for (int i = 0; i < 50; i++) {
            jdbc.update("insert into ticket_relation (id, company_id, kind, from_ticket, to_ticket, created_at, created_by) values (?, ?, 'blocks', ?, ?, now(), ?)",
                UUID.randomUUID(), company, hub.id(), UUID.randomUUID(), editor.id);
        }
        Ticket other = ticket(editor, setup, "Other");
        Response refused = relate(editor, hub, "related", other);
        assertEquals(409, refused.status(), refused.body());
        assertEquals("relation.too_many", refused.code());
        assertEquals("relation.too_many", relate(editor, other, "blocks", hub).code(), "the limit holds on either side");
        Ticket third = ticket(editor, setup, "Third");
        assertEquals(200, relate(editor, other, "related", third).status());
    }

    /** Acceptance 2: the rights of both sides; a ticket the person may not read is neither shown nor counted nor told in the history. */
    @Test
    void aRelationIsVisibleOnlyToAPersonWhoMayReadBothSides() {
        Setup open = project();
        Setup closed = project();
        Browser both = person();
        join(open, both, join(READ, EDIT));
        join(closed, both, join(READ, EDIT));
        Ticket visible = ticket(both, open, "Offen");
        Ticket hidden = ticket(both, closed, "Verborgen");
        Ticket second = ticket(both, open, "Zweites");
        // Across projects of one company, with the rights of both.
        assertEquals(200, relate(both, visible, "blocked_by", hidden).status());
        assertEquals(200, relate(both, visible, "related", second).status());
        assertEquals(List.of("blocked_by " + hidden.key(), "related " + second.key()), directions(view(both, visible)));
        assertEquals(1, view(both, visible).get("blocked").asInt());
        assertEquals(2, history(both, visible).size());

        Browser narrow = member(open, join(READ, EDIT));
        JsonNode seen = view(narrow, visible);
        assertEquals(List.of("related " + second.key()), directions(seen));
        assertEquals(0, seen.get("blocked").asInt(), "an unreadable blocker is not counted");
        assertEquals(1, history(narrow, visible).size(), "the entry about the hidden ticket is left out");
        assertTrue(history(narrow, visible).getFirst().startsWith("+related:"));
        JsonNode listed = narrow.get("/api/v1/projects/" + open.project() + "/tickets").json();
        for (JsonNode item : listed) {
            assertEquals(0, item.get("blocked").asInt(), item.toString());
        }
        // An unreadable ticket is as good as unknown when linking, and a relation to it cannot be removed.
        assertInvalid(relate(narrow, second, "related", hidden), "ticketId.unknown");
        String hiddenRelation = view(both, visible).get("relations").get(0).get("id").asString();
        assertEquals(404, narrow.send("DELETE", path(visible) + "/" + hiddenRelation, null, null).status());
        assertEquals(200, both.send("DELETE", path(visible) + "/" + hiddenRelation, null, null).status());

        // The same status of the answer for an unreadable and an unknown ticket.
        Response unknown = narrow.send("POST", path(second), Map.of("kind", "related", "ticketId", UUID.randomUUID().toString()), null);
        Response unreadable = narrow.send("POST", path(second), Map.of("kind", "related", "ticketId", hidden.id().toString()), null);
        assertEquals(unknown.status(), unreadable.status());
        assertEquals(unknown.json().get("violations").toString(), unreadable.json().get("violations").toString());

        // Without the read rule of the field the lists are empty and nothing is counted; without the write rule or ticket.edit nothing changes.
        Browser noField = member(open, "ticket.read", "ticket:READ:title", "ticket:READ:status");
        JsonNode empty = view(noField, visible);
        assertFalse(empty.get("read").asBoolean());
        assertEquals(0, empty.get("relations").size());
        assertEquals(0, history(noField, visible).size());
        for (JsonNode item : noField.get("/api/v1/projects/" + open.project() + "/tickets").json()) {
            assertFalse(item.has("blocked"), item.toString());
        }
        assertEquals(403, relate(noField, visible, "related", second).status());
        Browser readOnly = member(open, READ);
        assertTrue(view(readOnly, visible).get("read").asBoolean());
        assertFalse(view(readOnly, visible).get("edit").asBoolean());
        assertEquals(403, relate(readOnly, visible, "blocks", second).status());
        Browser noRule = member(open, join(READ, new String[] { "ticket.edit", "ticket:WRITE:title" }));
        assertEquals(403, relate(noRule, visible, "blocks", second).status(), "ticket.edit without the write rule of relations");
        Browser outsider = person();
        assertEquals(404, outsider.get(path(visible)).status());
        assertEquals(404, outsider.send("POST", path(visible), Map.of("kind", "related", "ticketId", second.id().toString()), null).status());
    }

    /** A person who may read the ticket but not the other one still sees the title only with the read rule of title and the status only with its rule. */
    @Test
    void titleAndStatusOfTheOtherTicketFollowTheirReadRules() {
        Setup setup = project();
        Browser editor = editor(setup);
        Ticket a = ticket(editor, setup, "Eins");
        Ticket b = ticket(editor, setup, "Zwei");
        assertEquals(200, relate(editor, b, "blocks", a).status());
        Browser plain = member(setup, "ticket.read", "ticket:READ:relations");
        JsonNode other = view(plain, a).get("relations").get(0).get("ticket");
        assertTrue(other.get("title").isNull());
        assertTrue(other.get("status").isNull());
        assertFalse(other.get("done").asBoolean());
        assertEquals(1, view(plain, a).get("blocked").asInt(), "a blocker with an unreadable status counts as not done");
        assertEquals(b.key(), other.get("key").asString());
    }

    /** A portal account has no access to the relations of tickets, whatever the customer organization may see (refused before any ticket lookup). */
    @Test
    void portalAccountsAreRefused() {
        Setup setup = project();
        Browser editor = editor(setup);
        Ticket ticket = ticket(editor, setup, "Kundenanfrage");
        UUID page = page(editor, setup, "Handbuch", true);
        Browser admin = person(AdministrationRight.ACCOUNTS_MANAGE, AdministrationRight.PROJECTS_MANAGE, AdministrationRight.HELPDESK_MANAGE);
        Response customer = admin.send("POST", "/api/v1/helpdesk/customers", Map.of("name", "Kunde " + COUNTER.incrementAndGet(), "projects", List.of(setup.project())), null);
        assertEquals(201, customer.status(), customer.body());
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("username", "kunde-" + COUNTER.incrementAndGet());
        body.put("displayName", "Kunde");
        body.put("organizationId", customer.json().get("id").asString());
        body.put("projectIds", List.of(setup.project()));
        Response created = admin.send("POST", "/api/v1/portal-accounts", body, null);
        assertEquals(201, created.status(), created.body());
        String username = created.json().get("account").get("username").asString();
        String password = created.json().get("oneTimePassword").asString();
        Browser portal = new Browser();
        assertEquals(200, portal.get("/api/v1/session").status());
        assertEquals(200, portal.send("POST", "/api/v1/session", Map.of("username", username, "password", password), null).status());
        assertEquals(200, portal.send("POST", "/api/v1/session/password", Map.of("currentPassword", password, "newPassword", STRONG), null).status());
        assertEquals(403, portal.get(path(ticket)).status());
        assertEquals(403, portal.send("POST", path(ticket), Map.of("kind", "related", "ticketId", UUID.randomUUID().toString()), null).status());
        assertEquals(403, portal.send("POST", path(ticket) + "/pages", Map.of("pageId", page.toString()), null).status());
        assertEquals(403, portal.get("/api/v1/relations/pages/" + page + "/tickets").status());
    }

    /** Wiki links: the same project, a published page the person may read; the page shows the readable tickets; an archived page keeps the link with a mark. */
    @Test
    void wikiLinksFollowTheRightsOfTicketAndPage() {
        Setup setup = project();
        Setup foreign = project();
        Browser editor = editor(setup);
        join(foreign, editor, join(READ, EDIT));
        Ticket ticket = ticket(editor, setup, "Mit Seite");
        UUID published = page(editor, setup, "Handbuch", true);
        UUID draft = page(editor, setup, "Entwurf", false);
        UUID elsewhere = page(editor, foreign, "Fremd", true);
        String pages = path(ticket) + "/pages";
        assertInvalid(editor.send("POST", pages, Map.of("pageId", draft.toString()), null), "pageId.unknown");
        assertInvalid(editor.send("POST", pages, Map.of("pageId", elsewhere.toString()), null), "pageId.unknown");
        assertInvalid(editor.send("POST", pages, Map.of("pageId", UUID.randomUUID().toString()), null), "pageId.unknown");
        assertInvalid(editor.send("POST", pages, Map.of(), null), "pageId.invalid");
        long before = version(editor, ticket);
        Response linked = editor.send("POST", pages, Map.of("pageId", published.toString()), null);
        assertEquals(200, linked.status(), linked.body());
        assertEquals("Handbuch", linked.json().get("pages").get(0).get("title").asString());
        assertTrue(linked.json().get("pages").get(0).get("available").asBoolean());
        assertEquals("relation.exists", editor.send("POST", pages, Map.of("pageId", published.toString()), null).code());
        assertEquals(before, version(editor, ticket));
        assertEquals(List.of("+wiki:" + published + ":Handbuch"), history(editor, ticket));

        // The page shows the readable tickets, not the others.
        JsonNode onPage = editor.get("/api/v1/relations/pages/" + published + "/tickets").json();
        assertEquals(1, onPage.get("tickets").size());
        assertEquals(ticket.key(), onPage.get("tickets").get(0).get("ticket").get("key").asString());
        Browser wikiOnly = member(setup, "wiki.read");
        assertEquals(0, wikiOnly.get("/api/v1/relations/pages/" + published + "/tickets").json().get("tickets").size());
        Browser noWriteRule = member(setup, "ticket.read", "ticket:READ:title", "wiki.read");
        assertEquals(0, noWriteRule.get("/api/v1/relations/pages/" + published + "/tickets").json().get("tickets").size(), "needs the read rule of relations");
        Browser ticketOnly = member(setup, READ);
        assertEquals(404, ticketOnly.get("/api/v1/relations/pages/" + published + "/tickets").status(), "no wiki.read: the page is unknown");
        assertEquals(404, editor.get("/api/v1/relations/pages/" + UUID.randomUUID() + "/tickets").status());

        // Without wiki.read the link is shown as not available without a title; the history keeps the entry without the title.
        JsonNode blind = view(ticketOnly, ticket);
        assertEquals(1, blind.get("pages").size());
        assertTrue(blind.get("pages").get(0).get("title").isNull());
        assertFalse(blind.get("pages").get(0).get("available").asBoolean());
        assertEquals(List.of("+wiki:" + published + ":"), history(ticketOnly, ticket));
        assertEquals(403, ticketOnly.send("POST", pages, Map.of("pageId", published.toString()), null).status());

        // An archived page keeps the link, with a mark; its title only for people who may see archived pages (TASK-200, DEC-210).
        Browser reader = member(setup, join(READ, new String[] { "wiki.read" }));
        Browser publisher = member(setup, join(READ, new String[] { "wiki.read", "wiki.publish" }));
        assertEquals("Handbuch", view(reader, ticket).get("pages").get(0).get("title").asString(), "a published page shows its title to readers");
        assertEquals(1, reader.get("/api/v1/relations/pages/" + published + "/tickets").json().get("tickets").size());
        Response archived = editor.send("POST", "/api/v1/wiki/pages/" + published + "/archive",
            Map.of("version", editor.get("/api/v1/wiki/pages/" + published).json().get("version").asLong()), null);
        assertEquals(200, archived.status(), archived.body());
        JsonNode marked = view(editor, ticket).get("pages").get(0);
        assertTrue(marked.get("archived").asBoolean());
        assertEquals("Handbuch", marked.get("title").asString());
        assertEquals("Handbuch", view(publisher, ticket).get("pages").get(0).get("title").asString());
        assertTrue(view(publisher, ticket).get("pages").get(0).get("available").asBoolean());
        assertEquals(List.of("+wiki:" + published + ":Handbuch"), history(publisher, ticket));
        assertEquals(1, publisher.get("/api/v1/relations/pages/" + published + "/tickets").json().get("tickets").size());
        assertEquals(1, editor.get("/api/v1/relations/pages/" + published + "/tickets").json().get("tickets").size());
        // A reader keeps the link and the mark but learns neither title nor tickets of the archived page.
        JsonNode hidden = view(reader, ticket).get("pages").get(0);
        assertTrue(hidden.get("archived").asBoolean());
        assertTrue(hidden.get("title").isNull());
        assertFalse(hidden.get("available").asBoolean());
        assertEquals(List.of("+wiki:" + published + ":"), history(reader, ticket));
        assertEquals(404, reader.get("/api/v1/relations/pages/" + published + "/tickets").status());
        Browser editOnly = member(setup, join(READ, new String[] { "ticket.edit", "ticket:WRITE:relations" }));
        Response removed = editOnly.send("DELETE", pages + "/" + published, null, null);
        assertEquals(200, removed.status(), removed.body());
        assertEquals(0, removed.json().get("pages").size());
        assertEquals(404, editOnly.send("DELETE", pages + "/" + published, null, null).status());
        assertEquals(2, history(editor, ticket).size());
        assertInvalid(editor.send("POST", pages, Map.of("pageId", published.toString()), null), "pageId.unknown");
    }

    /** Acceptance 5: two changes at once never end in a cycle or a failure; a lock that cannot be taken answers 503. */
    @Test
    void concurrentChangesLockInOrderAndNeverFormACycle() throws Exception {
        Setup setup = project();
        Browser editor = editor(setup);
        for (int round = 0; round < 5; round++) {
            Ticket a = ticket(editor, setup, "A" + round);
            Ticket b = ticket(editor, setup, "B" + round);
            Browser other = person();
            join(setup, other, join(READ, EDIT));
            CountDownLatch start = new CountDownLatch(1);
            CompletableFuture<Response> first = CompletableFuture.supplyAsync(() -> {
                await(start);
                return relate(editor, a, "blocks", b);
            });
            CompletableFuture<Response> second = CompletableFuture.supplyAsync(() -> {
                await(start);
                return relate(other, b, "blocks", a);
            });
            start.countDown();
            List<Integer> statuses = List.of(first.get(30, TimeUnit.SECONDS).status(), second.get(30, TimeUnit.SECONDS).status());
            assertEquals(1, statuses.stream().filter(status -> status == 200).count(), statuses.toString());
            assertEquals(1, statuses.stream().filter(status -> status == 409).count(), statuses.toString());
            assertEquals(1, view(editor, a).get("relations").size());
        }
    }

    @Test
    void aHeldTicketRowAnswersBusyAndNothingIsWritten() throws Exception {
        Setup setup = project();
        Browser editor = editor(setup);
        Ticket a = ticket(editor, setup, "Gehalten");
        Ticket b = ticket(editor, setup, "Frei");
        CountDownLatch held = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        CompletableFuture<Void> holder = CompletableFuture.runAsync(() -> new TransactionTemplate(transactions).executeWithoutResult(status -> {
            jdbc.queryForObject("select id from ticket where id = ? for update", UUID.class, b.id());
            held.countDown();
            await(release);
        }));
        assertTrue(held.await(10, TimeUnit.SECONDS));
        Response busy = relate(editor, a, "related", b);
        release.countDown();
        holder.get(30, TimeUnit.SECONDS);
        assertEquals(503, busy.status(), busy.body());
        assertEquals("relation.busy", busy.code());
        assertEquals(0, view(editor, a).get("relations").size());
        assertEquals(List.of(), history(editor, a));
        assertEquals(200, relate(editor, a, "related", b).status(), "the same request can be repeated");
        assertNotNull(jdbc.queryForObject("select count(*) from ticket_relation", Long.class));
    }

    private static void await(CountDownLatch latch) {
        try {
            assertTrue(latch.await(30, TimeUnit.SECONDS));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }
}
