package taskmanager.comments;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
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
 * TASK-192 (DEC-206): internal notes at tickets through the real HTTP interface with the real permissions, projects and
 * tickets modules and a real PostgreSQL: the right to read and the right to write with their field rules, the answers that
 * hide the notes from everybody without the read rule, change and retraction by the author with versions and revisions, the
 * ticket history that names a change without its text, and two changes of one note at the same time.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class CommentApiTest {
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
        var issued = accounts.create("test", "time-" + COUNTER.incrementAndGet(), null);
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

    /** Grants actions and ticket field rules in a group of its own for one project; returns the group. */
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
                // A leading "!" is a rule that forbids; it beats every allowance (given in a group of its own, one rule per field and operation).
                boolean deny = rule.startsWith("!");
                String[] parts = (deny ? rule.substring(1) : rule).split(":");
                jdbc.update("""
                        insert into permissions_field(company_id, group_id, project_id, resource_type, field_key, operation, effect)
                        values (?, ?, ?, 'ticket', ?, ?, ?)
                        """, companyId, group, project, parts[1], parts[0], deny ? "DENY" : "ALLOW");
            }
            jdbc.update("insert into permissions_membership(company_id, group_id, user_id) values (?, ?, ?)", companyId, group, account);
            jdbc.update("update permissions_revision set revision = revision + 1 where company_id = ?", companyId);
        });
        return group;
    }

    private void revoke(UUID group) {
        new TransactionTemplate(transactions).executeWithoutResult(status -> {
            jdbc.update("delete from permissions_membership where group_id = ?", group);
            jdbc.update("update permissions_revision set revision = revision + 1");
        });
    }

    // ---------------------------------------------------------------- fixtures

    private record Setup(UUID project, Browser admin) {
    }

    private Setup project() {
        int n = COUNTER.incrementAndGet();
        Browser admin = person(AdministrationRight.PROJECTS_MANAGE);
        Response created = admin.send("POST", "/api/v1/projects", Map.of("key", "TM" + n, "name", "Zeiten " + n), null);
        assertEquals(201, created.status(), created.body());
        return new Setup(UUID.fromString(created.json().get("id").asString()), admin);
    }

    private Browser member(Setup setup, String... rules) {
        Browser browser = person();
        add(setup, browser.id);
        if (rules.length > 0) {
            grant(browser.id, setup.project(), rules);
        }
        return browser;
    }

    private void add(Setup setup, UUID account) {
        Response current = setup.admin().get("/api/v1/projects/" + setup.project());
        assertEquals(200, current.status(), current.body());
        Response added = setup.admin().send("PUT", "/api/v1/projects/" + setup.project() + "/members/" + account, null, current.etag());
        assertEquals(200, added.status(), added.body());
    }

    private long ticket(Setup setup, Browser author, String title) {
        Response created = author.send("POST", "/api/v1/projects/" + setup.project() + "/tickets", Map.of("type", "task", "title", title), null);
        assertEquals(201, created.status(), created.body());
        return created.json().get("number").asLong();
    }

    private static final String[] WRITER = { "ticket.read", "ticket.create", "ticket.comment", "READ:title", "WRITE:title", "READ:type", "WRITE:type",
        "READ:status", "READ:comments", "WRITE:comments" };

    private String notes(Setup setup, long number) {
        return "/api/v1/projects/" + setup.project() + "/tickets/" + number + "/comments";
    }

    private Response add(Setup setup, Browser who, long number, String body) {
        return who.send("POST", notes(setup, number), body == null ? Map.of() : Map.of("body", body), null);
    }

    private Response edit(Setup setup, Browser who, long number, String id, String version, String body) {
        return who.send("PUT", notes(setup, number) + "/" + id, Map.of("body", body), version);
    }

    private Response retract(Setup setup, Browser who, long number, String id, String version) {
        return who.send("POST", notes(setup, number) + "/" + id + "/retract", null, version);
    }

    private static void assertInvalid(Response response, String violation) {
        assertEquals(400, response.status(), response.body());
        List<String> violations = new ArrayList<>();
        response.json().get("violations").forEach(v -> violations.add(v.asString()));
        assertTrue(violations.contains(violation), response.body());
    }

    private List<String> historyOf(Setup setup, Browser who, long number, String field) {
        Response history = who.get("/api/v1/projects/" + setup.project() + "/tickets/" + number + "/history");
        assertEquals(200, history.status(), history.body());
        List<String> values = new ArrayList<>();
        history.json().forEach(entry -> entry.get("changes").forEach(change -> {
            if (change.get("field").asString().equals(field)) {
                values.add(change.get("to").asString());
            }
        }));
        return values;
    }

    // ---------------------------------------------------------------- tests

    /** The whole life of a note: add, list, change, retract, with versions, revisions and the answers of the refused steps. */
    @Test
    void aNoteIsAddedChangedAndRetractedWithVersionsAndRevisions() {
        Setup setup = project();
        Browser lead = member(setup, WRITER);
        long ticket = ticket(setup, lead, "Drucker defekt");
        long ticketVersion = lead.get("/api/v1/projects/" + setup.project() + "/tickets/" + ticket).json().get("version").asLong();

        Response added = add(setup, lead, ticket, "  Erste Notiz\r\nzweite Zeile \n");
        assertEquals(201, added.status(), added.body());
        assertEquals("\"1\"", added.etag());
        assertEquals("Erste Notiz\nzweite Zeile", added.json().get("body").asString());
        assertTrue(added.json().get("own").asBoolean());
        assertTrue(added.json().get("changeable").asBoolean());
        assertFalse(added.json().get("edited").asBoolean());
        String id = added.json().get("id").asString();

        Response listed = lead.get(notes(setup, ticket));
        assertEquals(200, listed.status(), listed.body());
        assertTrue(listed.json().get("writable").asBoolean());
        assertEquals(1, listed.json().get("comments").size());

        assertEquals(428, lead.send("PUT", notes(setup, ticket) + "/" + id, Map.of("body", "x"), null).status());
        Response malformed = edit(setup, lead, ticket, id, "1", "x");
        assertEquals(412, malformed.status(), malformed.body());
        assertEquals("comments.version_conflict", malformed.code());

        Response changed = edit(setup, lead, ticket, id, "\"1\"", "Zweite Fassung");
        assertEquals(200, changed.status(), changed.body());
        assertEquals("\"2\"", changed.etag());
        assertTrue(changed.json().get("edited").asBoolean());
        Response stale = edit(setup, lead, ticket, id, "\"1\"", "Dritte Fassung");
        assertEquals(412, stale.status(), stale.body());
        assertEquals("comments.version_conflict", stale.code());
        // The same text again changes nothing: no new version, no new revision.
        Response same = edit(setup, lead, ticket, id, "\"2\"", "Zweite Fassung");
        assertEquals(200, same.status(), same.body());
        assertEquals("\"2\"", same.etag());

        Response retracted = retract(setup, lead, ticket, id, "\"2\"");
        assertEquals(200, retracted.status(), retracted.body());
        assertEquals("\"3\"", retracted.etag());
        assertTrue(retracted.json().get("retracted").asBoolean());
        assertTrue(retracted.json().get("body").isNull());
        assertFalse(retracted.json().get("changeable").asBoolean());
        assertTrue(lead.get(notes(setup, ticket)).json().get("comments").get(0).get("body").isNull());
        assertEquals(409, edit(setup, lead, ticket, id, "\"3\"", "Nach dem Zurückziehen").status());
        Response again = retract(setup, lead, ticket, id, "\"3\"");
        assertEquals(409, again.status(), again.body());
        assertEquals("comments.retracted", again.code());

        JsonNode revisions = lead.get(notes(setup, ticket) + "/" + id + "/revisions").json();
        assertEquals(3, revisions.size());
        assertEquals("created", revisions.get(0).get("kind").asString());
        assertEquals("Erste Notiz\nzweite Zeile", revisions.get(0).get("body").asString());
        assertEquals("edited", revisions.get(1).get("kind").asString());
        assertEquals("Zweite Fassung", revisions.get(1).get("body").asString());
        assertEquals("retracted", revisions.get(2).get("kind").asString());
        assertEquals("Zweite Fassung", revisions.get(2).get("body").asString());

        // The history names the kind and the identifier, never the text, and the version of the ticket stays.
        assertEquals(List.of("added:" + id, "edited:" + id, "retracted:" + id), historyOf(setup, lead, ticket, "comments"));
        String history = lead.get("/api/v1/projects/" + setup.project() + "/tickets/" + ticket + "/history").body();
        assertFalse(history.contains("Fassung") || history.contains("Erste Notiz"), history);
        assertEquals(ticketVersion, lead.get("/api/v1/projects/" + setup.project() + "/tickets/" + ticket).json().get("version").asLong());
    }

    /** Only the author changes or retracts a note; others read it and see that it is not theirs. */
    @Test
    void onlyTheAuthorChangesANote() {
        Setup setup = project();
        Browser lead = member(setup, WRITER);
        Browser colleague = member(setup, WRITER);
        long ticket = ticket(setup, lead, "Drucker defekt");
        String id = add(setup, lead, ticket, "Meine Notiz").json().get("id").asString();

        JsonNode seen = colleague.get(notes(setup, ticket)).json().get("comments").get(0);
        assertEquals("Meine Notiz", seen.get("body").asString());
        assertFalse(seen.get("own").asBoolean());
        assertFalse(seen.get("changeable").asBoolean());
        Response edited = edit(setup, colleague, ticket, id, "\"1\"", "Fremd");
        assertEquals(403, edited.status(), edited.body());
        assertEquals("comments.not_author", edited.code());
        assertEquals(403, retract(setup, colleague, ticket, id, "\"1\"").status());
        assertEquals("Meine Notiz", lead.get(notes(setup, ticket)).json().get("comments").get(0).get("body").asString());
        // A note of another ticket does not exist at this one.
        long other = ticket(setup, lead, "Zweites Ticket");
        assertEquals(404, edit(setup, lead, other, id, "\"1\"", "x").status());
        assertEquals(404, lead.get(notes(setup, other) + "/" + id + "/revisions").status());
        assertEquals(404, edit(setup, lead, ticket, UUID.randomUUID().toString(), "\"1\"", "x").status());
    }

    /** Reading and writing are separate rights; without the read rule of the field nothing shows, not even that notes exist. */
    @Test
    void theRightsDecideWhoReadsAndWritesNotes() {
        Setup setup = project();
        Browser lead = member(setup, WRITER);
        long ticket = ticket(setup, lead, "Drucker defekt");
        String id = add(setup, lead, ticket, "Nur intern").json().get("id").asString();

        Browser reader = member(setup, "ticket.read", "READ:title", "READ:type", "READ:status", "READ:comments");
        Response seen = reader.get(notes(setup, ticket));
        assertEquals(200, seen.status(), seen.body());
        assertFalse(seen.json().get("writable").asBoolean());
        assertEquals(403, add(setup, reader, ticket, "Ich darf nicht").status());
        assertEquals(List.of("added:" + id), historyOf(setup, reader, ticket, "comments"));

        Browser noField = member(setup, "ticket.read", "ticket.comment", "READ:title", "READ:type", "READ:status", "WRITE:comments");
        Response hidden = noField.get(notes(setup, ticket));
        assertEquals(404, hidden.status(), hidden.body());
        assertEquals("ticket.not_found", hidden.code());
        assertEquals("ticket.not_found", add(setup, noField, ticket, "Verborgen").code());
        assertEquals(404, noField.get(notes(setup, ticket) + "/" + id + "/revisions").status());
        assertEquals(List.of(), historyOf(setup, noField, ticket, "comments"));
        assertFalse(noField.get("/api/v1/projects/" + setup.project() + "/tickets/" + ticket).body().contains("Nur intern"));

        // Without a rule for the field and with a rule that forbids it: the same answer. A forbidding rule beats the grant.
        Browser noRead = member(setup, "ticket.read", "ticket.comment", "READ:title", "READ:type", "READ:status");
        assertEquals(404, noRead.get(notes(setup, ticket)).status());
        Browser deniedRead = member(setup, "ticket.read", "ticket.comment", "READ:title", "READ:comments", "WRITE:comments");
        grant(deniedRead.id, setup.project(), "!READ:comments");
        assertEquals(404, deniedRead.get(notes(setup, ticket)).status());
        assertEquals(404, add(setup, deniedRead, ticket, "Verboten").status());
        assertEquals(List.of(), historyOf(setup, deniedRead, ticket, "comments"));

        // The action alone does not write: the field needs its write rule, and a forbidding write rule beats the grant.
        Browser readOnlyField = member(setup, "ticket.read", "ticket.comment", "READ:title", "READ:comments");
        Response noWrite = readOnlyField.get(notes(setup, ticket));
        assertEquals(200, noWrite.status(), noWrite.body());
        assertFalse(noWrite.json().get("writable").asBoolean());
        assertEquals(403, add(setup, readOnlyField, ticket, "Keine Schreibregel").status());
        assertFalse(noWrite.json().get("comments").get(0).get("changeable").asBoolean());
        Browser deniedWrite = member(setup, "ticket.read", "ticket.comment", "READ:title", "READ:comments", "WRITE:comments");
        grant(deniedWrite.id, setup.project(), "!WRITE:comments");
        assertFalse(deniedWrite.get(notes(setup, ticket)).json().get("writable").asBoolean());
        assertEquals(403, add(setup, deniedWrite, ticket, "Verboten").status());
        assertEquals(403, retract(setup, deniedWrite, ticket, id, "\"1\"").status());
        assertEquals(1, lead.get(notes(setup, ticket)).json().get("comments").size(), "none of the refused writes left a note");

        Browser noTicketRead = member(setup, "ticket.comment", "READ:comments", "WRITE:comments");
        Response closed = noTicketRead.get(notes(setup, ticket));
        assertEquals(404, closed.status(), closed.body());
        assertEquals("project.not_found", closed.code());
        Browser outsider = person();
        assertEquals(404, outsider.get(notes(setup, ticket)).status());
        assertEquals(404, add(setup, outsider, ticket, "x").status());
    }

    /** Text rules: line breaks, blank space, length and control characters. */
    @Test
    void theTextIsCheckedAndNormalized() {
        Setup setup = project();
        Browser lead = member(setup, WRITER);
        long ticket = ticket(setup, lead, "Drucker defekt");
        assertInvalid(add(setup, lead, ticket, null), "body.invalid");
        assertInvalid(add(setup, lead, ticket, ""), "body.invalid");
        assertInvalid(add(setup, lead, ticket, " \n\t "), "body.invalid");
        assertInvalid(add(setup, lead, ticket, "a".repeat(20_001)), "body.invalid");
        assertInvalid(add(setup, lead, ticket, "Klingel\u0007"), "body.invalid");
        assertInvalid(add(setup, lead, ticket, "Null\u0000byte"), "body.invalid");
        Response edge = add(setup, lead, ticket, "ä".repeat(20_000));
        assertEquals(201, edge.status(), edge.body());
        assertInvalid(edit(setup, lead, ticket, edge.json().get("id").asString(), "\"1\"", " "), "body.invalid");
        Response tabs = add(setup, lead, ticket, "Spalte\tzwei\nZeile");
        assertEquals("Spalte\tzwei\nZeile", tabs.json().get("body").asString());
        // A rejected text leaves no note and no history entry.
        assertEquals(2, lead.get(notes(setup, ticket)).json().get("comments").size());
        assertEquals(2, historyOf(setup, lead, ticket, "comments").size());
    }

    /** A revoked right or a lost membership ends access at once; the notes stay for those who keep it. */
    @Test
    void aRevokedRightClosesTheNotes() {
        Setup setup = project();
        Browser lead = member(setup, WRITER);
        long ticket = ticket(setup, lead, "Drucker defekt");
        String id = add(setup, lead, ticket, "Notiz").json().get("id").asString();
        Browser writer = person();
        add(setup, writer.id);
        UUID group = grant(writer.id, setup.project(), WRITER);
        assertEquals(200, writer.get(notes(setup, ticket)).status());
        revoke(group);
        assertEquals(404, writer.get(notes(setup, ticket)).status());
        assertEquals(404, add(setup, writer, ticket, "Zu spät").status());
        assertEquals(404, edit(setup, writer, ticket, id, "\"1\"", "Zu spät").status());
        assertEquals(1, lead.get(notes(setup, ticket)).json().get("comments").size());
    }

    /** Two changes of one note at the same version: one wins, the other gets the conflict and nothing is lost. */
    @Test
    void twoChangesAtTheSameVersionLeaveOneWinner() throws Exception {
        Setup setup = project();
        Browser lead = member(setup, WRITER);
        long ticket = ticket(setup, lead, "Drucker defekt");
        String id = add(setup, lead, ticket, "Start").json().get("id").asString();
        CompletableFuture<Response> first = CompletableFuture.supplyAsync(() -> edit(setup, lead, ticket, id, "\"1\"", "Erste"));
        CompletableFuture<Response> second = CompletableFuture.supplyAsync(() -> edit(setup, lead, ticket, id, "\"1\"", "Zweite"));
        List<Integer> statuses = List.of(first.get(30, TimeUnit.SECONDS).status(), second.get(30, TimeUnit.SECONDS).status());
        assertTrue(statuses.contains(200) && statuses.contains(412), statuses.toString());
        JsonNode note = lead.get(notes(setup, ticket)).json().get("comments").get(0);
        assertEquals(2, note.get("version").asLong());
        assertEquals(2, lead.get(notes(setup, ticket) + "/" + id + "/revisions").json().size());
    }

    /** A deactivated author keeps the notes: they stay readable with the identifier of the author. */
    @Test
    void theNotesOutliveTheirAuthorsAccount() {
        Setup setup = project();
        Browser lead = member(setup, WRITER);
        Browser colleague = member(setup, WRITER);
        long ticket = ticket(setup, lead, "Drucker defekt");
        add(setup, lead, ticket, "Bleibt");
        accounts.deactivate("test", lead.id);
        JsonNode note = colleague.get(notes(setup, ticket)).json().get("comments").get(0);
        assertEquals("Bleibt", note.get("body").asString());
        assertEquals(lead.id.toString(), note.get("authorId").asString());
        assertTrue(note.get("retractedAt").isNull());
    }

    /** An author who lost the write rule keeps seeing the own note but changes nothing any more. */
    @Test
    void anAuthorWhoLostTheWriteRuleChangesNothing() {
        Setup setup = project();
        Browser lead = member(setup, WRITER);
        long ticket = ticket(setup, lead, "Drucker defekt");
        Browser author = person();
        add(setup, author.id);
        UUID group = grant(author.id, setup.project(), WRITER);
        String id = add(setup, author, ticket, "Meine Notiz").json().get("id").asString();
        revoke(group);
        grant(author.id, setup.project(), "ticket.read", "ticket.comment", "READ:title", "READ:comments");
        JsonNode seen = author.get(notes(setup, ticket)).json().get("comments").get(0);
        assertTrue(seen.get("own").asBoolean());
        assertFalse(seen.get("changeable").asBoolean());
        assertEquals(403, edit(setup, author, ticket, id, "\"1\"", "Neu").status());
        assertEquals(403, retract(setup, author, ticket, id, "\"1\"").status());
        assertEquals("Meine Notiz", lead.get(notes(setup, ticket)).json().get("comments").get(0).get("body").asString());
    }

    /**
     * A lock another transaction holds is no 500: adding waits for the ticket row, changing and retracting for the note row, and each
     * answers 503 comments.busy with Retry-After after the lock timeout, leaves nothing behind and works again once the lock is free.
     */
    @Test
    void aHeldLockIsAnsweredBusyNotAnError() throws Exception {
        Setup setup = project();
        Browser lead = member(setup, WRITER);
        long ticket = ticket(setup, lead, "Drucker defekt");
        String id = add(setup, lead, ticket, "Start").json().get("id").asString();
        UUID ticketRow = jdbc.queryForObject("select id from ticket where number = ? and project_id = ?", UUID.class, ticket, setup.project());

        holding("select 1 from ticket where id = '" + ticketRow + "' for update", () -> {
            Response blocked = add(setup, lead, ticket, "Zu früh");
            assertEquals(503, blocked.status(), blocked.body());
            assertEquals("comments.busy", blocked.code());
            assertEquals("1", blocked.retryAfter());
        });
        assertEquals(1, lead.get(notes(setup, ticket)).json().get("comments").size());

        holding("select 1 from ticket_comment where id = '" + id + "' for update", () -> {
            Response edited = edit(setup, lead, ticket, id, "\"1\"", "Zu früh geändert");
            assertEquals(503, edited.status(), edited.body());
            assertEquals("comments.busy", edited.code());
            assertEquals("1", edited.retryAfter());
            Response retracted = retract(setup, lead, ticket, id, "\"1\"");
            assertEquals(503, retracted.status(), retracted.body());
            assertEquals("comments.busy", retracted.code());
        });
        JsonNode note = lead.get(notes(setup, ticket)).json().get("comments").get(0);
        assertEquals("Start", note.get("body").asString());
        assertEquals(1, note.get("version").asLong());
        assertEquals(List.of("added:" + id), historyOf(setup, lead, ticket, "comments"));
        // The same changes work once the lock is gone.
        assertEquals(200, edit(setup, lead, ticket, id, "\"1\"", "Jetzt geändert").status());
        assertEquals(201, add(setup, lead, ticket, "Jetzt neu").status());
    }

    /** Runs the check while another transaction holds the lock of the given statement, then lets it go. */
    private void holding(String lockSql, Runnable whileHeld) throws Exception {
        java.util.concurrent.CountDownLatch locked = new java.util.concurrent.CountDownLatch(1);
        java.util.concurrent.CountDownLatch release = new java.util.concurrent.CountDownLatch(1);
        CompletableFuture<Void> holder = CompletableFuture.runAsync(() -> new TransactionTemplate(transactions).executeWithoutResult(status -> {
            jdbc.queryForList(lockSql);
            locked.countDown();
            try {
                release.await(60, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }));
        try {
            assertTrue(locked.await(30, TimeUnit.SECONDS), "the lock was taken");
            whileHeld.run();
        } finally {
            release.countDown();
            holder.get(30, TimeUnit.SECONDS);
        }
    }

    /** The rights catalog names the action and the field, so a group can be given the right; the portal group does not get it by default. */
    @Test
    void theCatalogNamesTheActionAndTheFieldAndTheRulesAreAccepted() {
        Browser admin = person(AdministrationRight.PERMISSIONS_MANAGE);
        Response catalog = admin.get("/api/v1/permissions/catalog");
        assertEquals(200, catalog.status(), catalog.body());
        List<String> actions = new ArrayList<>();
        catalog.json().get("projectActions").forEach(n -> actions.add(n.asString()));
        assertTrue(actions.contains("ticket.comment"), actions.toString());
        List<String> fields = new ArrayList<>();
        for (JsonNode entry : catalog.json().get("fields")) {
            if ("ticket".equals(entry.get("resourceType").asString())) {
                entry.get("fields").forEach(n -> fields.add(n.asString()));
            }
        }
        assertTrue(fields.contains("comments"), fields.toString());
        String group = admin.send("POST", "/api/v1/permissions/groups", Map.of("name", "Notizen " + COUNTER.incrementAndGet()), null).json().get("id").asString();
        for (String operation : List.of("read", "write")) {
            Response rule = admin.send("PUT", "/api/v1/permissions/groups/" + group + "/fields",
                Map.of("resourceType", "ticket", "field", "comments", "operation", operation, "effect", "allow"), null);
            assertEquals(200, rule.status(), rule.body());
        }
        Setup setup = project();
        Response action = admin.send("PUT", "/api/v1/permissions/groups/" + group + "/actions",
            Map.of("action", "ticket.comment", "enabled", true, "projectId", setup.project().toString()), null);
        assertEquals(200, action.status(), action.body());
    }

    /** The text of a note is found by no search: the ticket search, the project search and the overview know only the ticket. */
    @Test
    void theTextOfANoteIsNotInTheSearch() {
        Setup setup = project();
        Browser lead = member(setup, WRITER);
        long ticket = ticket(setup, lead, "Drucker defekt");
        String token = "Zebrafink" + COUNTER.incrementAndGet() + "x";
        assertEquals(201, add(setup, lead, ticket, "Geheimwort " + token).status());
        Response control = lead.get("/api/v1/search/tickets?q=Drucker");
        assertEquals(200, control.status(), control.body());
        assertTrue(control.json().get("total").asLong() >= 1, "the search itself works: " + control.body());
        for (String path : List.of("/api/v1/search/tickets?q=", "/api/v1/search/projects?q=", "/api/v1/search/all?q=")) {
            Response found = lead.get(path + token);
            assertEquals(200, found.status(), found.body());
            assertFalse(found.body().contains(token), path + " " + found.body());
            if (found.json().has("total")) {
                assertEquals(0, found.json().get("total").asLong(), path + " " + found.body());
            }
        }
    }
}
