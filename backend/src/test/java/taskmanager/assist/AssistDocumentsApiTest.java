package taskmanager.assist;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.StreamSupport;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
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
import taskmanager.wiki.internal.WikiDocument;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * TASK-127 (DEC-173): the review of a requirement and the revision of a wiki draft through the real HTTP interface with the real
 * identity, permissions, projects, requirements, wiki and AI modules and a real PostgreSQL. The model is a small HTTP server of this
 * test that answers like Ollama; it records what it was sent, so a test sees exactly which context left the application. No
 * call leaves the machine.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@org.springframework.context.annotation.Import({HeldStatements.class, AssistDocumentsApiTest.Clocks.class})
class AssistDocumentsApiTest {
    /** TASK-150, F4: the clock of the application, the real time unless a test moves it. */
    @org.springframework.boot.test.context.TestConfiguration
    static class Clocks {
        @org.springframework.context.annotation.Bean
        @org.springframework.context.annotation.Primary
        OffsetClock offsetClock() {
            return CLOCK;
        }
    }

    static final OffsetClock CLOCK = new OffsetClock();
    private static final String DATABASE = freshDatabase();
    private static final String STRONG = "Correct-Horse-Battery-9";
    private static final String KEY = Base64.getEncoder().encodeToString("0123456789abcdef0123456789abcdef".getBytes(StandardCharsets.US_ASCII));
    private static final AtomicInteger COUNTER = new AtomicInteger();
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final Model MODEL = new Model();
    private static final String REVIEW = "{\"findings\": [{\"kind\": \"not_measurable\", \"location\": \"zeitnah\", "
        + "\"reason\": \"Nicht messbar\", \"suggestion\": \"innerhalb von 5 Minuten\", \"sources\": [\"S1\"]}]}";
    private static final byte[] PNG = { (byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 13, 0x49, 0x48, 0x44, 0x52, 1, 2, 3 };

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
        registry.add("taskmanager.ai.secret-key", () -> KEY);
        registry.add("taskmanager.helpdesk.secret-key", () -> KEY);
        registry.add("taskmanager.ai.plain-http-hosts", () -> "localhost,127.0.0.1");
        registry.add("taskmanager.ai.timeout", () -> "5s");
    }

    @AfterAll
    static void stop() {
        MODEL.server.stop(0);
    }

    @BeforeEach
    void reset() {
        CLOCK.reset();
        MODEL.seen.clear();
        MODEL.answer = REVIEW;
        MODEL.echo = false;
        MODEL.gate.countDown();
        MODEL.gate = new CountDownLatch(0);
    }

    @Value("${local.server.port}") int port;
    @Autowired AccountService accounts;
    @Autowired JdbcTemplate jdbc;
    @Autowired CompanyContext companies;
    @Autowired PlatformTransactionManager transactions;
    @Autowired taskmanager.ai.internal.RunService runService;

    // ---------------------------------------------------------------- the model of this test

    /** Answers {@code /api/chat} like Ollama with {@link #answer} and keeps every request body. */
    static final class Model {
        final HttpServer server;
        final List<JsonNode> seen = new CopyOnWriteArrayList<>();
        volatile String answer = REVIEW;
        /** Answers with exactly the text of the source S1 it was given, an unchanged revision (TASK-147, F5). */
        volatile boolean echo;
        /** A held answer: {@code entered} opens when the request arrived, the answer waits for {@code gate} (TASK-147, F7). */
        volatile CountDownLatch entered = new CountDownLatch(1);
        volatile CountDownLatch gate = new CountDownLatch(0);

        Model() {
            try {
                server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            } catch (IOException e) {
                throw new IllegalStateException(e);
            }
            server.createContext("/", exchange -> {
                try {
                    handle(exchange);
                } finally {
                    exchange.close();
                }
            });
            server.setExecutor(java.util.concurrent.Executors.newCachedThreadPool());
            server.start();
        }

        String url() {
            return "http://localhost:" + server.getAddress().getPort();
        }

        private void handle(HttpExchange exchange) throws IOException {
            String path = exchange.getRequestURI().getRawPath();
            byte[] raw = exchange.getRequestBody().readAllBytes();
            if (path.equals("/api/tags")) {
                answer(exchange, Map.of("models", List.of(Map.of("name", "llama3.2:latest"))));
                return;
            }
            JsonNode request = JSON.readTree(raw);
            seen.add(request);
            entered.countDown();
            try {
                if (!gate.await(15, TimeUnit.SECONDS)) {
                    return;
                }
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                return;
            }
            String content = echo ? JSON.writeValueAsString(Map.of("text", source(request), "notes", List.of())) : answer;
            answer(exchange, Map.of("message", Map.of("role", "assistant", "content", content), "done", true, "done_reason", "stop",
                "prompt_eval_count", 100, "eval_count", 20));
        }

        private static void answer(HttpExchange exchange, Object body) throws IOException {
            byte[] bytes = JSON.writeValueAsBytes(body);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, bytes.length);
            exchange.getResponseBody().write(bytes);
        }

        /** The text of the source S1 as the frame of the AI foundation put it into the request. */
        static String source(JsonNode request) {
            for (JsonNode message : request.get("messages")) {
                String text = message.get("content").asString();
                int open = text.indexOf("<source id=\"S1\"");
                if ("user".equals(message.get("role").asString()) && open >= 0) {
                    int from = text.indexOf(">\n", open) + 2;
                    return text.substring(from, text.indexOf("\n</source marker=", from));
                }
            }
            throw new AssertionError("no source S1");
        }

        /** Label and text of every source the frame put into the request, by its identifier. */
        static Map<String, List<String>> sources(JsonNode request) {
            Map<String, List<String>> found = new LinkedHashMap<>();
            for (JsonNode message : request.get("messages")) {
                if (!"user".equals(message.get("role").asString())) {
                    continue;
                }
                java.util.regex.Matcher source = java.util.regex.Pattern.compile(
                    "<source id=\"(S[0-9]+)\" label=\"([^\"]*)\" marker=\"[^\"]*\">\n(.*?)\n</source marker=", java.util.regex.Pattern.DOTALL)
                    .matcher(message.get("content").asString());
                while (source.find()) {
                    found.put(source.group(1), List.of(source.group(2), source.group(3)));
                }
            }
            return found;
        }

        /** Everything the last request carried as text. */
        String lastPrompt() {
            assertFalse(seen.isEmpty(), "the model saw a request");
            return seen.get(seen.size() - 1).toString();
        }
    }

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

        /** TASK-150 (F6): a raw request of the input catalog with its header lines and body bytes, with cookie and CSRF header. */
        AssistCatalog.RawAnswer raw(String method, String path, JsonNode headers, byte[] body) {
            try {
                HttpRequest.Builder request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path));
                request.method(method, body == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofByteArray(body));
                if (headers != null) {
                    headers.properties().forEach(header -> request.header(header.getKey(), header.getValue().asString()));
                }
                List<String> pairs = new ArrayList<>();
                cookies.forEach((name, value) -> pairs.add(name + "=" + value));
                request.header("Cookie", String.join("; ", pairs));
                // TASK-153, H2: a case that names the header itself (also empty) is sent without the token of the session.
                if (headers == null || !headers.has("X-CSRF-Token")) {
                    request.header("X-CSRF-Token", cookies.get("__Host-tm-csrf"));
                }
                HttpResponse<byte[]> response = http.send(request.build(), HttpResponse.BodyHandlers.ofByteArray());
                String text = new String(response.body(), java.nio.charset.StandardCharsets.UTF_8);
                AssistCatalog.Answer read = AssistCatalog.answer(response.statusCode(), text);
                return new AssistCatalog.RawAnswer(response.statusCode(), read.code(), AssistCatalog.allow(response.headers().firstValue("Allow").orElse(null)),
                    response.body().length == 0, text, AssistCatalog.RawAnswer.mediaOf(response.headers().firstValue("Content-Type").orElse(null)));
            } catch (IOException e) {
                throw new IllegalStateException(e);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException(e);
            }
        }

        Response get(String path) {
            return send("GET", path, null, null);
        }

        Response upload(String path, byte[] content) {
            try {
                HttpRequest.Builder request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                    .header("Content-Type", "application/octet-stream").POST(HttpRequest.BodyPublishers.ofByteArray(content));
                List<String> pairs = new ArrayList<>();
                cookies.forEach((name, value) -> pairs.add(name + "=" + value));
                request.header("Cookie", String.join("; ", pairs));
                request.header("X-CSRF-Token", cookies.get("__Host-tm-csrf"));
                HttpResponse<String> response = http.send(request.build(), HttpResponse.BodyHandlers.ofString());
                return new Response(response.statusCode(), response.body(), response.headers().firstValue("ETag").orElse(null));
            } catch (IOException | InterruptedException e) {
                throw new IllegalStateException(e);
            }
        }
    }

    private Browser login(UUID id, String username, String oneTimePassword) {
        Browser browser = new Browser();
        assertEquals(200, browser.get("/api/v1/session").status());
        Response login = browser.send("POST", "/api/v1/session", Map.of("username", username, "password", oneTimePassword), null);
        assertEquals(200, login.status(), login.body());
        Response changed = browser.send("POST", "/api/v1/session/password", Map.of("currentPassword", oneTimePassword, "newPassword", STRONG), null);
        assertEquals(200, changed.status(), changed.body());
        browser.id = id;
        return browser;
    }

    private Browser person(AdministrationRight... rights) {
        var issued = accounts.create("test", "assistdoc-" + COUNTER.incrementAndGet(), null);
        if (rights.length > 0) {
            AdministrationFixture.grant(jdbc, companies, transactions, issued.account().id(), rights);
        }
        return login(issued.account().id(), issued.account().username(), issued.oneTimePassword());
    }

    /**
     * Grants project actions and field rules in a group of its own: {@code READ:title} is a rule of requirements, {@code READ:*}
     * every field of a requirement.
     */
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
                List<String> fields = parts[1].equals("*") ? List.of("title", "description", "criteria", "priority", "owner") : List.of(parts[1]);
                for (String field : fields) {
                    jdbc.update("""
                            insert into permissions_field(company_id, group_id, project_id, resource_type, field_key, operation, effect)
                            values (?, ?, ?, 'requirement', ?, ?, 'ALLOW')
                            """, companyId, group, project, field, parts[0]);
                }
            }
            jdbc.update("insert into permissions_membership(company_id, group_id, user_id) values (?, ?, ?)", companyId, group, account);
            jdbc.update("update permissions_revision set revision = revision + 1 where company_id = ?", companyId);
        });
        return group;
    }

    /** Takes the person out of a group again, as the administration of rights does. */
    private void leave(UUID account, UUID group) {
        new TransactionTemplate(transactions).executeWithoutResult(status -> {
            UUID companyId = companies.find().orElseThrow();
            jdbc.update("delete from permissions_membership where group_id = ? and user_id = ?", group, account);
            jdbc.update("update permissions_revision set revision = revision + 1 where company_id = ?", companyId);
        });
    }

    // ---------------------------------------------------------------- the setting

    /** A project with an editor of requirements and wiki pages who may use AI, and the local model for both use cases. */
    private record Setup(Browser admin, UUID project, Browser editor) {
    }

    private Setup setup() {
        int n = COUNTER.incrementAndGet();
        Browser admin = person(AdministrationRight.AI_MANAGE, AdministrationRight.PROJECTS_MANAGE, AdministrationRight.HELPDESK_MANAGE);
        Response created = admin.send("POST", "/api/v1/projects", Map.of("key", "AD" + n, "name", "Dokumente " + n), null);
        assertEquals(201, created.status(), created.body());
        UUID project = UUID.fromString(created.json().get("id").asString());
        Setup setup = new Setup(admin, project, null);
        Browser editor = member(setup, "requirement.read", "requirement.edit", "wiki.read", "wiki.edit", "wiki.publish", "ai.use", "READ:*", "WRITE:*");
        model(admin);
        return new Setup(admin, project, editor);
    }

    private Browser member(Setup setup, String... rules) {
        Browser person = person();
        Response project = setup.admin().get("/api/v1/projects/" + setup.project());
        assertEquals(200, project.status(), project.body());
        Response added = setup.admin().send("PUT", "/api/v1/projects/" + setup.project() + "/members/" + person.id, null, project.etag());
        assertEquals(200, added.status(), added.body());
        if (rules.length > 0) {
            grant(person.id, setup.project(), rules);
        }
        return person;
    }

    /** The local model of this test for both use cases, once per installation. */
    private void model(Browser admin) {
        Response providers = admin.get("/api/v1/ai/admin/providers");
        if (providers.json().size() > 0) {
            return;
        }
        Map<String, Object> access = new LinkedHashMap<>();
        access.put("kind", "ollama");
        access.put("name", "Lokal");
        access.put("baseUrl", MODEL.url());
        access.put("apiKey", null);
        access.put("dataPath", "local");
        Response provider = admin.send("POST", "/api/v1/ai/admin/providers", access, null);
        assertEquals(201, provider.status(), provider.body());
        Response model = admin.send("POST", "/api/v1/ai/admin/models", Map.of("providerId", provider.json().get("id").asString(), "name", "Lokal",
            "modelKey", "llama3.2", "contextTokens", 120000, "outputTokens", 2000), null);
        assertEquals(201, model.status(), model.body());
        for (String useCase : List.of("requirement_review", "wiki_revision")) {
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("modelId", model.json().get("id").asString());
            body.put("enabled", true);
            Response saved = admin.send("PUT", "/api/v1/ai/admin/assignments/" + useCase, body, "\"0\"");
            assertEquals(200, saved.status(), saved.body());
        }
    }

    private static UUID runId(Response started) {
        assertEquals(202, started.status(), started.body());
        return UUID.fromString(started.json().get("runId").asString());
    }

    /** Reads the execution until it ended. */
    private static JsonNode finished(Browser browser, UUID run) throws InterruptedException {
        long until = System.nanoTime() + TimeUnit.SECONDS.toNanos(15);
        while (System.nanoTime() < until) {
            Response read = browser.get("/api/v1/ai/runs/" + run);
            assertEquals(200, read.status(), read.body());
            String state = read.json().get("state").asString();
            if (!state.equals("queued") && !state.equals("running")) {
                return read.json();
            }
            Thread.sleep(50);
        }
        throw new AssertionError("the execution did not end");
    }

    // ---------------------------------------------------------------- requirements

    private static Map<String, Object> paragraphDoc(String value) {
        return Map.of("type", "doc", "content", List.of(Map.of("type", "paragraph", "content", List.of(Map.of("type", "text", "text", value)))));
    }

    private static Map<String, Object> criterion(String text) {
        Map<String, Object> criterion = new LinkedHashMap<>();
        criterion.put("id", null);
        criterion.put("text", text);
        return criterion;
    }

    /** A requirement with a description and two criteria, one of them not measurable. */
    private static Response requirement(Browser who, Setup setup) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("title", "Kunden erhalten zeitnah eine Antwort");
        body.put("description", paragraphDoc("Der Support antwortet auf neue Anfragen."));
        body.put("criteria", List.of(criterion("Die erste Antwort kommt zeitnah."), criterion("Die Kundschaft sieht den Status im Portal.")));
        Response created = who.send("POST", "/api/v1/requirements/projects/" + setup.project() + "/requirements", body, null);
        assertEquals(201, created.status(), created.body());
        return created;
    }

    private static String path(Response requirement) {
        return "/api/v1/requirements/" + requirement.json().get("id").asString();
    }

    private static List<String> parts(Response started) {
        List<String> parts = new ArrayList<>();
        started.json().get("sources").forEach(s -> parts.add(s.get("id").asString() + ":" + s.get("part").asString()
            + (s.get("criterion").isNull() ? "" : ":" + s.get("criterion").asInt())));
        return parts;
    }

    /** Starts the review of the revision with the version of the given answer, as the interface does for what it shows. */
    private static Response review(Browser who, Response requirement, int revision) {
        return reviewWith(who, requirement, revision, requirement.json().get("version").asLong());
    }

    private static Response reviewWith(Browser who, Response requirement, int revision, Long version) {
        Map<String, Object> body = new HashMap<>();
        body.put("revision", revision);
        body.put("version", version);
        body.put("language", "de");
        return who.send("POST", path(requirement) + "/ai/review", body, null);
    }

    private static Response takeover(Browser who, Response requirement, UUID run, String field) {
        return who.get(path(requirement) + "/ai/review/" + run + "?field=" + field);
    }

    private static void refused(Response response, int status, String code) {
        assertEquals(status, response.status(), response.body());
        assertEquals(code, response.code(), response.body());
    }

    /**
     * TASK-147, F2: the start of the current revision names the version the person sees. Two states of the same draft revision
     * are told apart; an older revision needs no version, and its review counts until a newer revision opens.
     */
    @Test
    void theStartOfTheCurrentRevisionNamesTheShownVersion() throws InterruptedException {
        Setup setup = setup();
        Browser approver = member(setup, "requirement.read", "requirement.approve", "READ:*");
        Response created = requirement(setup.editor(), setup);
        long shown = created.json().get("version").asLong();
        refused(reviewWith(setup.editor(), created, 1, null), 428, "requirement.precondition_required");

        Response saved = setup.editor().send("PATCH", path(created), Map.of("title", "Kunden erhalten zeitnah eine Rückmeldung"), created.etag());
        assertEquals(200, saved.status(), saved.body());
        assertEquals(1, saved.json().get("revision").asInt(), "the same draft revision with a new content");
        int calls = MODEL.seen.size();
        refused(reviewWith(setup.editor(), created, 1, shown), 412, "requirement.version_conflict");
        refused(reviewWith(setup.editor(), created, 1, shown + 7), 412, "requirement.version_conflict");
        assertEquals(calls, MODEL.seen.size(), "no review of a state the person does not see");
        Response started = review(setup.editor(), saved, 1);
        assertEquals(saved.json().get("version").asLong(), started.json().get("version").asLong());
        assertEquals("succeeded", finished(setup.editor(), runId(started)).get("state").asString());
        assertTrue(MODEL.lastPrompt().contains("Kunden erhalten zeitnah eine Rückmeldung"));

        Response submitted = setup.editor().send("POST", path(created) + "/submit", null, saved.etag());
        Response approved = approver.send("POST", path(created) + "/approve", Map.of("revision", 1), submitted.etag());
        assertEquals(200, approved.status(), approved.body());
        Response second = setup.editor().send("PATCH", path(created), Map.of("title", "Kunden erhalten schnell eine Rückmeldung"), approved.etag());
        assertEquals(2, second.json().get("revision").asInt());
        Response older = reviewWith(setup.editor(), second, 1, null);
        assertTrue(older.json().get("version").isNull(), "an older revision is bound to no version");
        UUID olderRun = runId(older);
        assertEquals(202, reviewWith(setup.editor(), second, 1, 999L).status(), "a version of an older revision is not evaluated");
        assertFalse(finished(setup.editor(), olderRun).get("content").isNull());
        assertTrue(MODEL.lastPrompt().contains("Kunden erhalten zeitnah eine Rückmeldung"), "the content of revision 1");

        // A further save of revision 2 leaves revision 1 as it was; a new revision 3 makes its review invalid.
        Response again = setup.editor().send("PATCH", path(created), Map.of("title", "Kunden erhalten sofort eine Rückmeldung"), second.etag());
        assertEquals(2, again.json().get("revision").asInt());
        assertFalse(setup.editor().get("/api/v1/ai/runs/" + olderRun).json().get("content").isNull());
        Response submittedAgain = setup.editor().send("POST", path(created) + "/submit", null, again.etag());
        Response approvedAgain = approver.send("POST", path(created) + "/approve", Map.of("revision", 2), submittedAgain.etag());
        Response third = setup.editor().send("PATCH", path(created), Map.of("title", "Kunden erhalten bald eine Rückmeldung"), approvedAgain.etag());
        assertEquals(3, third.json().get("revision").asInt());
        assertEquals("ai.source_changed", setup.editor().get("/api/v1/ai/runs/" + olderRun).json().get("invalid").asString());
    }

    /**
     * TASK-147, F2 and F3: the take over reads the suggestion once more and checks on the server, in this order, that the person may
     * read the requirement, that its revision is the current one, that the version did not change, that the person has requirement.edit, that the requirement is not
     * discarded and that the target field is writable for the person. Each right is withdrawn on its own after the preview.
     */
    @Test
    void aTakeOverChecksTheCurrentStateAndTheRightsOnTheServer() throws InterruptedException {
        Setup setup = setup();
        Response created = requirement(setup.editor(), setup);
        Browser writer = member(setup, "requirement.read", "ai.use", "READ:*");
        UUID edit = grant(writer.id, setup.project(), "requirement.edit");
        UUID title = grant(writer.id, setup.project(), "WRITE:title");
        grant(writer.id, setup.project(), "WRITE:criteria");
        UUID run = runId(review(writer, created, 1));
        finished(writer, run);

        Response taken = takeover(writer, created, run, "title");
        assertEquals(200, taken.status(), taken.body());
        assertEquals(1, taken.json().get("revision").asInt());
        assertEquals(created.json().get("version").asLong(), taken.json().get("version").asLong());
        assertEquals("title", taken.json().get("field").asString());
        assertEquals("innerhalb von 5 Minuten", taken.json().get("content").get("findings").get(0).get("suggestion").asString());
        refused(takeover(writer, created, run, "description"), 403, "auth.forbidden");
        refused(takeover(writer, created, run, "owner"), 400, "request.invalid");
        assertTrue(writer.get(path(created) + "/ai/review/" + run).violations().contains("field.invalid"));
        refused(takeover(setup.editor(), created, run, "title"), 404, "ai.run_not_found");
        Response other = requirement(setup.editor(), setup);
        refused(takeover(writer, other, run, "title"), 404, "ai.run_not_found");
        // The requirement before anything of the execution (as the result route of the wiki, F7): a person who may not read it
        // learns nothing of the run, the field is checked first.
        Browser outsider = person();
        refused(takeover(outsider, created, run, "title"), 404, "requirement.not_found");
        refused(takeover(outsider, created, run, "owner"), 400, "request.invalid");
        Browser lost = member(setup);
        UUID reading = grant(lost.id, setup.project(), "requirement.read", "requirement.edit", "ai.use", "READ:*", "WRITE:title");
        UUID own = runId(review(lost, created, 1));
        finished(lost, own);
        assertEquals(200, takeover(lost, created, own, "title").status());
        leave(lost.id, reading);
        refused(takeover(lost, created, own, "title"), 404, "requirement.not_found");

        leave(writer.id, title);
        refused(takeover(writer, created, run, "title"), 403, "auth.forbidden");
        assertEquals(200, takeover(writer, created, run, "criteria").status(), "only the withdrawn field is refused");
        leave(writer.id, edit);
        refused(takeover(writer, created, run, "criteria"), 403, "auth.forbidden");
        Response read = writer.get("/api/v1/ai/runs/" + run);
        assertFalse(read.json().get("content").isNull(), "reading and copying stay possible");

        // Any later save makes the suggestion invalid, also one outside its sources (F2); the take over answers 412.
        UUID second = runId(review(setup.editor(), created, 1));
        finished(setup.editor(), second);
        Response priority = setup.editor().send("PATCH", path(created), Map.of("priority", "high"), created.etag());
        assertEquals(200, priority.status(), priority.body());
        // TASK-148, F3: a changed version is told before the general invalidation, so the interface reads the requirement again.
        refused(takeover(setup.editor(), created, second, "title"), 412, "requirement.version_conflict");
        assertEquals("ai.source_changed", setup.editor().get("/api/v1/ai/runs/" + second).json().get("invalid").asString(),
            "the general reading keeps its reason");

        // A review of an older revision is read only.
        Browser approver = member(setup, "requirement.read", "requirement.approve", "READ:*");
        Response submitted = setup.editor().send("POST", path(created) + "/submit", null, priority.etag());
        Response approved = approver.send("POST", path(created) + "/approve", Map.of("revision", 1), submitted.etag());
        Response next = setup.editor().send("PATCH", path(created), Map.of("title", "Kunden erhalten schnell eine Antwort"), approved.etag());
        assertEquals(2, next.json().get("revision").asInt());
        UUID older = runId(reviewWith(setup.editor(), next, 1, null));
        finished(setup.editor(), older);
        refused(takeover(setup.editor(), next, older, "title"), 409, "assist.review_not_current");
    }

    /**
     * Rule 1: the review gets exactly the shown revision, every readable part as a required source with what it refers to, and
     * answers with findings that name the passage, the reason and a proposal. Nothing is written at the requirement.
     */
    @Test
    void theReviewPassesTheShownRevisionAndWritesNothing() throws InterruptedException {
        Setup setup = setup();
        Response created = requirement(setup.editor(), setup);
        Response options = setup.editor().get(path(created) + "/ai?revision=1");
        assertEquals(200, options.status(), options.body());
        assertTrue(options.json().get("review").asBoolean());

        Response started = review(setup.editor(), created, 1);
        UUID run = runId(started);
        assertEquals(List.of("S1:title", "S2:description", "S3:criterion:1", "S4:criterion:2"), parts(started));
        // TASK-148, F4: each source with exactly the text the model receives.
        List<String> texts = new ArrayList<>();
        started.json().get("sources").forEach(source -> texts.add(source.get("text").asString()));
        assertEquals(List.of("Kunden erhalten zeitnah eine Antwort", "Der Support antwortet auf neue Anfragen.", "Die erste Antwort kommt zeitnah.",
            "Die Kundschaft sieht den Status im Portal."), texts);
        assertEquals(1, started.json().get("revision").asInt());
        JsonNode result = finished(setup.editor(), run);
        assertEquals("succeeded", result.get("state").asString(), result.toString());
        Map<String, List<String>> sent = Model.sources(MODEL.seen.get(MODEL.seen.size() - 1));
        for (int i = 0; i < texts.size(); i++) {
            assertEquals(texts.get(i), sent.get("S" + (i + 1)).get(1), "the text of S" + (i + 1) + " as the model received it");
        }
        JsonNode finding = result.get("content").get("findings").get(0);
        assertEquals("not_measurable", finding.get("kind").asString());
        assertEquals("innerhalb von 5 Minuten", finding.get("suggestion").asString());

        String prompt = MODEL.lastPrompt();
        for (String expected : List.of("Kunden erhalten zeitnah eine Antwort", "Der Support antwortet auf neue Anfragen.", "Abnahmekriterium K1",
                "Die erste Antwort kommt zeitnah.", "Abnahmekriterium K2")) {
            assertTrue(prompt.contains(expected), expected);
        }
        Response after = setup.editor().get(path(created));
        assertEquals(created.etag(), after.etag(), "the review writes nothing at the requirement");
        assertEquals("draft", after.json().get("status").asString());
        assertEquals(1, after.json().get("revision").asInt());

        Response unknown = review(setup.editor(), created, 7);
        assertEquals(404, unknown.status(), unknown.body());
        assertEquals("requirement.revision_not_found", unknown.code());
        Response missing = setup.editor().send("POST", path(created) + "/ai/review", Map.of("language", "de"), null);
        assertEquals(400, missing.status(), missing.body());
        assertTrue(missing.violations().contains("revision.invalid"));
    }

    /**
     * Prüffall A04: the review of an approved requirement changes nothing; the proposal taken over and saved with the normal save
     * opens the next revision, and the review of the approved revision then no longer counts.
     */
    @Test
    void aTakeOverIntoAnApprovedRequirementOpensANewRevisionOnSave() throws InterruptedException {
        Setup setup = setup();
        Browser approver = member(setup, "requirement.read", "requirement.approve", "READ:*");
        Response created = requirement(setup.editor(), setup);
        Response submitted = setup.editor().send("POST", path(created) + "/submit", null, created.etag());
        assertEquals(200, submitted.status(), submitted.body());
        Response approved = approver.send("POST", path(created) + "/approve", Map.of("revision", 1), submitted.etag());
        assertEquals(200, approved.status(), approved.body());

        UUID run = runId(review(setup.editor(), approved, 1));
        assertEquals("succeeded", finished(setup.editor(), run).get("state").asString());
        Response unchanged = setup.editor().get(path(created));
        assertEquals("approved", unchanged.json().get("status").asString(), "the AI never changes the status");
        assertEquals(approved.etag(), unchanged.etag());

        List<Map<String, Object>> criteria = new ArrayList<>();
        unchanged.json().get("content").get("criteria").forEach(c -> {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", c.get("id").asInt());
            item.put("text", c.get("id").asInt() == 1 ? "Die erste Antwort kommt innerhalb von 5 Minuten." : c.get("text").asString());
            criteria.add(item);
        });
        Response saved = setup.editor().send("PATCH", path(created), Map.of("criteria", criteria), unchanged.etag());
        assertEquals(200, saved.status(), saved.body());
        assertEquals(2, saved.json().get("revision").asInt(), "the save of the taken over proposal opens the next revision");
        assertEquals("draft", saved.json().get("status").asString());

        JsonNode read = setup.editor().get("/api/v1/ai/runs/" + run).json();
        assertTrue(read.get("content").isNull());
        assertEquals("ai.source_changed", read.get("invalid").asString());
    }

    /** The field rules hold for the context, and the review needs the requirement, its revision and {@code ai.use}. */
    @Test
    void theReviewFollowsTheFieldRulesAndItsRights() throws InterruptedException {
        Setup setup = setup();
        Response created = requirement(setup.editor(), setup);
        Browser partial = member(setup, "requirement.read", "ai.use", "READ:title", "READ:criteria");
        Response started = review(partial, created, 1);
        assertEquals(List.of("S1:title", "S2:criterion:1", "S3:criterion:2"), parts(started));
        assertEquals("succeeded", finished(partial, runId(started)).get("state").asString());
        assertFalse(MODEL.lastPrompt().contains("Der Support antwortet"), "an unreadable description never leaves");

        Browser withoutAi = member(setup, "requirement.read", "READ:*");
        assertFalse(withoutAi.get(path(created) + "/ai?revision=1").json().get("review").asBoolean());
        assertEquals(403, review(withoutAi, created, 1).status());
        Browser outsider = person();
        assertEquals(404, review(outsider, created, 1).status());
        assertEquals(404, outsider.get(path(created) + "/ai?revision=1").status());
        Browser nothingReadable = member(setup, "requirement.read", "ai.use", "READ:priority");
        Response empty = review(nothingReadable, created, 1);
        assertEquals(409, empty.status(), empty.body());
        assertEquals("assist.no_sources", empty.code());
    }

    /**
     * TASK-147, H1: the sources of a review in one case the stand in of the browser tests repeats with the same expected texts
     * (ai-documents.test.mjs, "H1: the stand in names sources like the server"): no criteria give the hint text, custom fields go
     * with their shown name and their shown value, a select with the name of its option, a truth value as "ja", a text on one line.
     */
    @Test
    void theSourcesNameCustomFieldsAndMissingCriteriaAsShown() throws InterruptedException {
        Setup setup = setup();
        Response current = setup.admin().get("/api/v1/projects/" + setup.project());
        Map<String, Object> configuration = JSON.convertValue(current.json().get("configuration"),
            new tools.jackson.core.type.TypeReference<Map<String, Object>>() { });
        configuration.put("requirementFields", List.of(
            Map.of("key", "area", "name", "Bereich", "type", "select", "required", false, "options", List.of(Map.of("key", "portal", "name", "Portal"))),
            Map.of("key", "urgent", "name", "Dringend", "type", "boolean", "required", false),
            Map.of("key", "note", "name", "Notiz", "type", "text", "required", false)));
        Response configured = setup.admin().send("PUT", "/api/v1/projects/" + setup.project() + "/configuration", configuration, current.etag());
        assertEquals(200, configured.status(), configured.body());
        Browser editor = member(setup, "requirement.read", "requirement.edit", "ai.use", "READ:*", "WRITE:*", "READ:custom.area", "WRITE:custom.area",
            "READ:custom.urgent", "WRITE:custom.urgent", "READ:custom.note", "WRITE:custom.note");
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("title", "Kunden erhalten zeitnah eine Antwort");
        body.put("criteria", List.of());
        body.put("customFields", Map.of("area", "portal", "urgent", true, "note", "Zeile eins\nZeile zwei"));
        Response created = editor.send("POST", "/api/v1/requirements/projects/" + setup.project() + "/requirements", body, null);
        assertEquals(201, created.status(), created.body());
        Response started = review(editor, created, 1);
        assertEquals("succeeded", finished(editor, runId(started)).get("state").asString());
        Map<String, List<String>> sources = Model.sources(MODEL.seen.get(MODEL.seen.size() - 1));
        assertEquals(List.of("Abnahmekriterien", "Es sind keine Abnahmekriterien erfasst."), sources.get("S2"));
        assertEquals(List.of("Eigene Felder", "Bereich: Portal\nDringend: ja\nNotiz: Zeile eins Zeile zwei"), sources.get("S3"));
    }

    /**
     * Prüffall A09: every reading assembles the revision again for the reader. A save that changes the current revision, or the
     * loss of the read rule of a part it used, makes the review invalid.
     */
    @Test
    void aChangedRevisionOrALostRightMakesTheReviewInvalid() throws InterruptedException {
        Setup setup = setup();
        Response created = requirement(setup.editor(), setup);
        UUID run = runId(review(setup.editor(), created, 1));
        assertEquals("succeeded", finished(setup.editor(), run).get("state").asString());
        assertFalse(setup.editor().get("/api/v1/ai/runs/" + run).json().get("content").isNull());
        Response saved = setup.editor().send("PATCH", path(created), Map.of("description", paragraphDoc("Neue Beschreibung.")), created.etag());
        assertEquals(200, saved.status(), saved.body());
        assertEquals(1, saved.json().get("revision").asInt(), "a draft keeps its revision while its content changes");
        assertEquals("ai.source_changed", setup.editor().get("/api/v1/ai/runs/" + run).json().get("invalid").asString());

        Browser reader = member(setup, "requirement.read", "ai.use", "READ:title", "READ:criteria");
        UUID description = grant(reader.id, setup.project(), "READ:description");
        UUID second = runId(review(reader, saved, 1));
        assertEquals("succeeded", finished(reader, second).get("state").asString());
        assertFalse(reader.get("/api/v1/ai/runs/" + second).json().get("content").isNull());
        leave(reader.id, description);
        JsonNode lost = reader.get("/api/v1/ai/runs/" + second).json();
        assertTrue(lost.get("content").isNull());
        assertEquals("ai.source_changed", lost.get("invalid").asString());
    }

    /**
     * TASK-155, H2: a refusal of the rules at the check makes the suggestion invalid and nothing else. The person keeps the right to
     * use the AI assistance but loses the object (the requirement they could read): the port refuses with its own 404 inside the
     * check, and the route answers the suggestion as invalid (200), never as a technical error of a snapshot the refusal poisoned.
     */
    @Test
    void aRequirementThePersonCanNoLongerSeeMakesItsReviewInvalidAndNeverATechnicalError() throws InterruptedException {
        Setup setup = setup();
        Response created = requirement(setup.editor(), setup);
        Browser reader = member(setup);
        grant(reader.id, setup.project(), "ai.use");
        UUID seeing = grant(reader.id, setup.project(), "requirement.read", "READ:*");
        UUID run = runId(review(reader, created, 1));
        assertEquals("succeeded", finished(reader, run).get("state").asString());
        assertTrue(reader.get("/api/v1/ai/runs/" + run).json().get("invalid").isNull());
        leave(reader.id, seeing);
        Response read = reader.get("/api/v1/ai/runs/" + run);
        assertEquals(200, read.status(), read.body());
        assertTrue(read.json().get("content").isNull(), read.body());
        assertEquals("ai.source_changed", read.json().get("invalid").asString());
    }

    // ---------------------------------------------------------------- wiki

    private static Map<String, Object> node(String type, Object... content) {
        Map<String, Object> node = new LinkedHashMap<>();
        node.put("type", type);
        if (content.length > 0) {
            node.put("content", List.of(content));
        }
        return node;
    }

    private static Map<String, Object> text(String value, Map<String, Object> mark) {
        Map<String, Object> node = new LinkedHashMap<>();
        node.put("type", "text");
        node.put("text", value);
        if (mark != null) {
            node.put("marks", List.of(mark));
        }
        return node;
    }

    private static Map<String, Object> heading(String value) {
        Map<String, Object> heading = node("heading", text(value, null));
        heading.put("attrs", Map.of("level", 2));
        return heading;
    }

    private static Map<String, Object> paragraph(Object... content) {
        return node("paragraph", content);
    }

    private static Map<String, Object> image(String id) {
        Map<String, Object> image = node("image");
        image.put("attrs", Map.of("src", "/api/v1/wiki/images/" + id, "alt", "Formular"));
        return image;
    }

    private static Map<String, Object> wikiLink(UUID target) {
        return text("Anleitung", Map.of("type", "link", "attrs", Map.of("href", "wiki:" + target)));
    }

    /** A page in three sections with an image and a link to another page in the second; its draft is at revision 2. */
    private record Page(UUID id, UUID target, String image) {
    }

    private Page page(Setup setup) {
        Browser editor = setup.editor();
        Response target = editor.send("POST", "/api/v1/wiki/projects/" + setup.project() + "/pages", Map.of("title", "Ziel", "content",
            paragraphDoc("Ziel")), null);
        assertEquals(201, target.status(), target.body());
        UUID targetId = UUID.fromString(target.json().get("id").asString());
        Response created = editor.send("POST", "/api/v1/wiki/projects/" + setup.project() + "/pages", Map.of("title", "Ablauf", "content",
            paragraphDoc("Start")), null);
        assertEquals(201, created.status(), created.body());
        UUID page = UUID.fromString(created.json().get("id").asString());
        Response image = editor.upload("/api/v1/wiki/pages/" + page + "/images", PNG);
        assertEquals(201, image.status(), image.body());
        String imageId = image.json().get("id").asString();
        Response saved = editor.send("PUT", "/api/v1/wiki/pages/" + page + "/draft", Map.of("title", "Ablauf", "content", document(
            "Dieser Text ist eine sehr lange und ausführliche Einleitung.", targetId, imageId, "Schluss")), created.etag());
        assertEquals(200, saved.status(), saved.body());
        assertEquals(2, saved.json().get("draft").get("revision").asInt());
        return new Page(page, targetId, imageId);
    }

    private static Map<String, Object> document(String introduction, UUID target, String imageId, String end) {
        return node("doc", heading("Einleitung"), paragraph(text(introduction, null)), heading("Ablauf"),
            paragraph(text("Erst die Anfrage öffnen, dann alles prüfen, siehe ", null), wikiLink(target)), image(imageId), heading("Ende"),
            paragraph(text(end, null)));
    }

    private static Response revise(Browser who, Page page, Integer revision, Integer section, String goal, String own) {
        Map<String, Object> body = new HashMap<>();
        body.put("revision", revision);
        body.put("section", section);
        body.put("goal", goal);
        body.put("text", own);
        return who.send("POST", "/api/v1/wiki/pages/" + page.id() + "/ai/revision", body, null);
    }

    /** The tables whose rows are sources of the document use cases, wiki_page for the state and project of a page (TASK-155, F2). */
    private static final java.util.Set<String> DOCUMENT_SOURCES = java.util.Set.of("requirement", "requirement_revision", "wiki_page",
        "wiki_variant", "wiki_revision", "wiki_image");

    private static String answer(String text) {
        return JSON.writeValueAsString(Map.of("text", text, "notes", List.of("gekürzt")));
    }

    /**
     * TASK-149 and TASK-150, F2 (report): the reads of content of requirement review and wiki revision for start, check of the
     * suggestion, take over and result, counted from the SQL that ran, with the isolation and the transactions the connection
     * reported (since TASK-150 one REPEATABLE READ transaction for the rights and the content of each path). Number, current state and content of the named version come from one
     * statement each (TASK-148), so the version a start names always belongs to the content it sends; the table lists every path.
     */
    @Test
    void everyPathOfTheDocumentUseCasesReadsItsContentInOneStatement() throws Exception {
        Setup setup = setup();
        Response requirement = requirement(setup.editor(), setup);
        Page page = page(setup);
        java.util.Set<String> tables = ReadsReport.decision(DOCUMENT_SOURCES);
        List<String> rows = new ArrayList<>();
        List<String> failures = new ArrayList<>();

        MODEL.answer = REVIEW;
        HeldStatements.record();
        Response review = review(setup.editor(), requirement, 1);
        List<HeldStatements.Read> reviewStartReads = HeldStatements.recordedReads();
        List<String> reviewStart = reviewStartReads.stream().map(HeldStatements.Read::sql).toList();
        UUID reviewRun = runId(review);
        assertEquals("succeeded", finished(setup.editor(), reviewRun).get("state").asString());
        rows.add(ReadsReport.row("Anforderungsprüfung, Start", reviewStartReads, tables));
        snapshot("Anforderungsprüfung, Start", reviewStartReads, true, failures);
        assertEquals(1, ReadsReport.reading(reviewStart, "requirement").size(), "the requirement is read once by the start of the review");
        assertEquals(ReadsReport.reading(reviewStart, "requirement"), ReadsReport.reading(reviewStart, "requirement_revision"),
            "and its revision in the same statement: state and content of one reading");
        HeldStatements.record();
        Response reviewCheck = setup.editor().get("/api/v1/ai/runs/" + reviewRun);
        List<HeldStatements.Read> reviewCheckedReads = HeldStatements.recordedReads();
        List<String> reviewChecked = reviewCheckedReads.stream().map(HeldStatements.Read::sql).toList();
        rows.add(ReadsReport.row("Anforderungsprüfung, Prüfung des Vorschlags", reviewCheckedReads, tables));
        snapshot("Anforderungsprüfung, Prüfung des Vorschlags", reviewCheckedReads, false, failures);
        assertEquals(1, ReadsReport.reading(reviewChecked, "requirement_revision").size(), "the check reads the revision once");
        assertEquals(200, reviewCheck.status(), reviewCheck.body());
        HeldStatements.record();
        Response takeover = takeover(setup.editor(), requirement, reviewRun, "title");
        List<HeldStatements.Read> later = HeldStatements.recordedReads();
        rows.add(ReadsReport.row("Anforderungsprüfung, Übernahme", later, tables));
        snapshot("Anforderungsprüfung, Übernahme", later, false, failures);
        assertTrue(takeover.status() == 200 || takeover.status() == 409, takeover.body());

        MODEL.answer = answer("## Ablauf\n\nAnfrage öffnen und prüfen, siehe [[LINK-1]].\n\n[[IMAGE-1]]\n");
        HeldStatements.record();
        Response revision = revise(setup.editor(), page, 2, 2, "shorter", null);
        List<HeldStatements.Read> revisionStartReads = HeldStatements.recordedReads();
        List<String> revisionStart = revisionStartReads.stream().map(HeldStatements.Read::sql).toList();
        UUID revisionRun = runId(revision);
        assertEquals("succeeded", finished(setup.editor(), revisionRun).get("state").asString());
        rows.add(ReadsReport.row("Wiki Überarbeitung, Start", revisionStartReads, tables));
        snapshot("Wiki Überarbeitung, Start", revisionStartReads, true, failures);
        assertEquals(1, ReadsReport.reading(revisionStart, "wiki_variant").size(), "the language version is read once by the start of the revision");
        assertEquals(ReadsReport.reading(revisionStart, "wiki_variant"), ReadsReport.reading(revisionStart, "wiki_revision"),
            "and its draft revision in the same statement: this is the demand of one query; the binding to the named revision is proved apart, "
                + "by aSaveOfTheDraftBetweenTheReadingsOfAStartNeverPairsTheBaseRevisionWithNewerContent");
        HeldStatements.record();
        Response revisionCheck = setup.editor().get("/api/v1/ai/runs/" + revisionRun);
        List<HeldStatements.Read> revisionCheckedReads = HeldStatements.recordedReads();
        List<String> revisionChecked = revisionCheckedReads.stream().map(HeldStatements.Read::sql).toList();
        rows.add(ReadsReport.row("Wiki Überarbeitung, Prüfung des Vorschlags", revisionCheckedReads, tables));
        snapshot("Wiki Überarbeitung, Prüfung des Vorschlags", revisionCheckedReads, false, failures);
        assertEquals(1, ReadsReport.reading(revisionChecked, "wiki_revision").size(), "the check reads the draft revision once");
        assertEquals(200, revisionCheck.status(), revisionCheck.body());
        HeldStatements.record();
        Response result = setup.editor().get("/api/v1/wiki/pages/" + page.id() + "/ai/revision/" + revisionRun);
        List<HeldStatements.Read> resultReads = HeldStatements.recordedReads();
        rows.add(ReadsReport.row("Wiki Überarbeitung, Ergebnis", resultReads, tables));
        snapshot("Wiki Überarbeitung, Ergebnis", resultReads, false, failures);
        assertEquals(200, result.status(), result.body());
        ReadsReport.write("assist-reads-documents.md", rows);
        assertEquals(List.of(), failures);
    }

    /**
     * Every reading of the content of the path is one transaction that the connection reports as repeatable read, and the path has
     * exactly as many of them as it needs: one for start and check; at the take over of a review the reading for the 404 before
     * anything of the execution is told, the check of the suggestion and the one reading that version, current revision, rights,
     * status and field rule of the answer come from; at the result of a revision the check of the suggestion and the one reading of
     * right, state and draft the result is checked against (TASK-150, F2).
     */
    /**
     * One snapshot for the whole decision of a path (TASK-153, F2): sources, rights, configuration, the record of the execution and
     * its suggestion come from the one transaction the connection reports as repeatable read; see {@link ReadsReport#decided}.
     */
    private void snapshot(String path, List<HeldStatements.Read> reads, boolean start, List<String> failures) {
        failures.addAll(ReadsReport.decided(path, reads, DOCUMENT_SOURCES, start));
        failures.addAll(ReadsReport.againstThePlanner(path, reads, jdbc));
    }

    /**
     * Rule 2, prüffall A05: the section goes to the model as simple Markdown with placeholders instead of the image and the link,
     * and comes back with both in place. The result shows the section before and after and the whole draft with it; the page
     * itself is changed only by the normal save, which makes the suggestion invalid.
     */
    @Test
    void theRevisionOfASectionKeepsImagesAndLinksAndWritesNothing() throws InterruptedException {
        Setup setup = setup();
        Page page = page(setup);
        String base = "/api/v1/wiki/pages/" + page.id();
        assertTrue(setup.editor().get(base + "/ai").json().get("revision").asBoolean());
        MODEL.answer = answer("## Ablauf\n\nAnfrage öffnen und prüfen, siehe [[LINK-1]].\n\n[[IMAGE-1]]\n");
        Response started = revise(setup.editor(), page, 2, 2, "shorter", null);
        UUID run = runId(started);
        assertEquals(2, started.json().get("section").asInt());
        assertEquals("Ablauf", started.json().get("heading").asString());
        assertEquals("succeeded", finished(setup.editor(), run).get("state").asString());

        String prompt = MODEL.lastPrompt();
        assertTrue(prompt.contains("## Ablauf"), prompt);
        assertTrue(prompt.contains("[[LINK-1]]") && prompt.contains("[[IMAGE-1]]"), prompt);
        assertTrue(prompt.contains("Fasse den Text kürzer."), prompt);
        assertFalse(prompt.contains("ausführliche Einleitung"), "only the chosen section leaves");
        assertFalse(prompt.contains(page.target().toString()) || prompt.contains(page.image()), "no identifier of a link or image leaves");

        Response result = setup.editor().get(base + "/ai/revision/" + run);
        assertEquals(200, result.status(), result.body());
        JsonNode body = result.json();
        assertEquals(2, body.get("revision").asInt());
        assertTrue(body.get("original").toString().contains("Erst die Anfrage öffnen"));
        assertTrue(body.get("revised").toString().contains("Anfrage öffnen und prüfen"));
        String document = body.get("document").toString();
        for (String expected : List.of("ausführliche Einleitung", "Anfrage öffnen und prüfen", "wiki:" + page.target(), "/api/v1/wiki/images/" + page.image(),
                "Schluss")) {
            assertTrue(document.contains(expected), expected);
        }
        assertFalse(document.contains("Erst die Anfrage öffnen"));
        assertEquals("gekürzt", body.get("notes").get(0).asString());
        assertEquals(2, setup.editor().get(base).json().get("draft").get("revision").asInt(), "the revision writes nothing at the page");

        Response saved = setup.editor().send("PUT", base + "/draft", Map.of("title", "Ablauf", "content", body.get("document")), "\"2\"");
        assertEquals(200, saved.status(), saved.body());
        assertEquals(3, saved.json().get("draft").get("revision").asInt());
        assertTrue(saved.json().get("draft").get("content").toString().contains("wiki:" + page.target()));
        assertTrue(saved.json().get("published").isNull(), "publishing stays a separate action");
        assertEquals("ai.source_changed", setup.editor().get("/api/v1/ai/runs/" + run).json().get("invalid").asString());
        Response stale = setup.editor().get(base + "/ai/revision/" + run);
        assertEquals(409, stale.status(), stale.body());
        assertEquals("ai.source_changed", stale.code());
    }

    /** Prüffall A05: an answer that loses a placeholder or adds a link to a wiki page is refused as a whole. */
    @Test
    void aRevisionThatLosesAPlaceholderIsRefused() throws InterruptedException {
        Setup setup = setup();
        Page page = page(setup);
        MODEL.answer = answer("## Einleitung\n\nKurz.\n\n## Ablauf\n\nAnfrage öffnen, siehe [[LINK-1]].\n\n## Ende\n\nSchluss\n");
        UUID lost = runId(revise(setup.editor(), page, 2, null, "custom", "Bitte straffen"));
        JsonNode failed = finished(setup.editor(), lost);
        assertEquals("failed", failed.get("state").asString(), failed.toString());
        assertEquals("ai.placeholders_changed", failed.get("code").asString());
        assertTrue(failed.get("content").isNull());
        Response result = setup.editor().get("/api/v1/wiki/pages/" + page.id() + "/ai/revision/" + lost);
        assertEquals(409, result.status(), result.body());
        assertEquals("ai.placeholders_changed", result.code());

        MODEL.answer = answer("## Ablauf\n\nSiehe [[LINK-1]] und [neu](wiki:" + page.target() + ").\n\n[[IMAGE-1]]\n");
        UUID added = runId(revise(setup.editor(), page, 2, 2, "clearer", null));
        JsonNode refused = finished(setup.editor(), added);
        assertEquals("failed", refused.get("state").asString(), refused.toString());
        assertEquals("ai.invalid_output", refused.get("code").asString());
    }

    private static Map<String, Object> orderedList(int start, String item) {
        Map<String, Object> list = node("orderedList", node("listItem", paragraph(text(item, null))));
        list.put("attrs", Map.of("start", start));
        return list;
    }

    /**
     * TASK-147, F5: every case of the report in one section. A model that gives back exactly the text it got gives exactly the
     * section: the empty paragraph, two hard breaks with white space at the edge of a line, a heading that ends with "#" and two
     * neighbouring lists numbered from 3 and 8 come back as they were, at the fetch and in the whole draft.
     */
    @Test
    void anUnchangedAnswerGivesExactlyTheSection() throws InterruptedException {
        Setup setup = setup();
        Page page = page(setup);
        String base = "/api/v1/wiki/pages/" + page.id();
        Map<String, Object> content = node("doc", heading("Einleitung"), paragraph(text("Kurz.", null)), heading("Kapitel #"),
            paragraph(text("Erste Zeile ", null), node("hardBreak"), node("hardBreak"), text("Dritte Zeile", null)), node("paragraph"),
            orderedList(3, "drei"), orderedList(8, "acht"), paragraph(text("Siehe ", null), wikiLink(page.target())), image(page.image()),
            heading("Ende"), paragraph(text("Schluss", null)));
        Response saved = setup.editor().send("PUT", base + "/draft", Map.of("title", "Ablauf", "content", content), "\"2\"");
        assertEquals(200, saved.status(), saved.body());
        MODEL.echo = true;
        UUID run = runId(revise(setup.editor(), page, 3, 2, "shorter", null));
        assertEquals("succeeded", finished(setup.editor(), run).get("state").asString());
        String source = Model.source(MODEL.seen.get(MODEL.seen.size() - 1));
        assertTrue(source.startsWith("## Kapitel \\#\n\nErste Zeile \\\n\\\nDritte Zeile\n\n[[BLOCK-1]]\n\n3. drei\n\n[[BLOCK-2]]"), source);

        Response result = setup.editor().get(base + "/ai/revision/" + run);
        assertEquals(200, result.status(), result.body());
        assertEquals(result.json().get("original"), result.json().get("revised"), "the unchanged answer is exactly the section");
        assertEquals(saved.json().get("draft").get("content"), result.json().get("document"), "and the whole draft stays as it is");
    }

    /**
     * TASK-147, F5 and prüffall A09: a change only the blocks of the section show, here an empty paragraph inserted into it, makes
     * the suggestion invalid, at the reading of the execution and at the fetch.
     */
    @Test
    void anEmptyParagraphInsertedIntoTheSectionMakesTheRevisionInvalid() throws InterruptedException {
        Setup setup = setup();
        Page page = page(setup);
        String base = "/api/v1/wiki/pages/" + page.id();
        MODEL.answer = answer("## Ablauf\n\nKurz, siehe [[LINK-1]].\n\n[[IMAGE-1]]\n");
        UUID run = runId(revise(setup.editor(), page, 2, 2, "shorter", null));
        assertEquals("succeeded", finished(setup.editor(), run).get("state").asString());
        Map<String, Object> content = node("doc", heading("Einleitung"), paragraph(text("Dieser Text ist eine sehr lange und ausführliche Einleitung.", null)),
            heading("Ablauf"), paragraph(text("Erst die Anfrage öffnen, dann alles prüfen, siehe ", null), wikiLink(page.target())),
            node("paragraph"), image(page.image()), heading("Ende"), paragraph(text("Schluss", null)));
        Response saved = setup.editor().send("PUT", base + "/draft", Map.of("title", "Ablauf", "content", content), "\"2\"");
        assertEquals(200, saved.status(), saved.body());
        assertEquals("ai.source_changed", setup.editor().get("/api/v1/ai/runs/" + run).json().get("invalid").asString());
        Response stale = setup.editor().get(base + "/ai/revision/" + run);
        assertEquals(409, stale.status(), stale.body());
        assertEquals("ai.source_changed", stale.code());
    }

    /**
     * A section with nothing but paragraphs without text is no source (409 {@code assist.no_sources}), as before the lossless
     * writer turned an empty paragraph into a placeholder; a section of only an image is one (TASK-147, F5 and H1).
     */
    @Test
    void aSectionWithoutTextIsNoSourceButAnImageIs() throws InterruptedException {
        Setup setup = setup();
        Page page = page(setup);
        String base = "/api/v1/wiki/pages/" + page.id();
        Map<String, Object> content = node("doc", heading("Leer"), node("paragraph"), paragraph(text("  ", null), node("hardBreak")),
            heading("Bild"), image(page.image()));
        Response saved = setup.editor().send("PUT", base + "/draft", Map.of("title", "Ablauf", "content", content), "\"2\"");
        assertEquals(200, saved.status(), saved.body());
        Response whole = revise(setup.editor(), page, 3, null, "shorter", null);
        assertEquals(202, whole.status(), "the headings are text");
        Response blank = setup.editor().send("PUT", base + "/draft", Map.of("title", "Ablauf", "content", node("doc", node("paragraph"),
            paragraph(text(" ", null)))), "\"3\"");
        assertEquals(200, blank.status(), blank.body());
        Response empty = revise(setup.editor(), page, 4, null, "shorter", null);
        assertEquals(409, empty.status(), empty.body());
        assertEquals("assist.no_sources", empty.code());
        Response onlyImage = setup.editor().send("PUT", base + "/draft", Map.of("title", "Ablauf", "content", node("doc", image(page.image()))),
            "\"4\"");
        assertEquals(200, onlyImage.status(), onlyImage.body());
        MODEL.echo = true;
        UUID run = runId(revise(setup.editor(), page, 5, null, "shorter", null));
        assertEquals("succeeded", finished(setup.editor(), run).get("state").asString());
        assertEquals("[[IMAGE-1]]", Model.source(MODEL.seen.get(MODEL.seen.size() - 1)));
    }

    /**
     * TASK-147, F8: the end of the execution checks the document of the answer with the schema of the wiki and its addresses, so a
     * link the wiki refuses ends it as failed; the fetch checks the merged draft like a save, with the images of the page and the
     * links to pages of the project, here with references made invalid in the stored draft itself.
     */
    @Test
    void theEndChecksTheSchemaAndTheFetchChecksLikeASave() throws InterruptedException {
        Setup setup = setup();
        Page page = page(setup);
        String base = "/api/v1/wiki/pages/" + page.id();
        MODEL.answer = answer("## Ablauf\n\nSiehe [[LINK-1]] und [Datei](ftp://example.org/datei).\n\n[[IMAGE-1]]\n");
        UUID ftp = runId(revise(setup.editor(), page, 2, 2, "shorter", null));
        JsonNode failed = finished(setup.editor(), ftp);
        assertEquals("failed", failed.get("state").asString(), failed.toString());
        assertEquals("ai.invalid_output", failed.get("code").asString());
        Response refused = setup.editor().get(base + "/ai/revision/" + ftp);
        assertEquals(409, refused.status(), refused.body());
        assertEquals("ai.invalid_output", refused.code());

        Response foreign = setup.editor().upload("/api/v1/wiki/pages/" + page.target() + "/images", PNG);
        assertEquals(201, foreign.status(), foreign.body());
        String unknownPage = UUID.randomUUID().toString();
        MODEL.answer = answer("## Ablauf\n\nKurz, siehe [[LINK-1]].\n\n[[IMAGE-1]]\n");
        for (String[] change : List.of(new String[] {page.image(), foreign.json().get("id").asString()},
                new String[] {page.target().toString(), unknownPage})) {
            jdbc.update("update wiki_revision set content = replace(content, ?, ?) where page_id = ? and revision = 2", change[0], change[1], page.id());
            UUID run = runId(revise(setup.editor(), page, 2, 2, "shorter", null));
            assertEquals("succeeded", finished(setup.editor(), run).get("state").asString(), "the end has no originals at hand");
            Response fetched = setup.editor().get(base + "/ai/revision/" + run);
            assertEquals(409, fetched.status(), fetched.body());
            assertEquals("ai.invalid_output", fetched.code(), "the save would refuse the draft with " + change[1]);
            jdbc.update("update wiki_revision set content = replace(content, ?, ?) where page_id = ? and revision = 2", change[1], change[0], page.id());
        }
        UUID valid = runId(revise(setup.editor(), page, 2, 2, "shorter", null));
        assertEquals("succeeded", finished(setup.editor(), valid).get("state").asString());
        assertEquals(200, setup.editor().get(base + "/ai/revision/" + valid).status(), "the same answer with valid references");
    }

    /**
     * TASK-148, H1: the end of the execution checks the revised section alone; the fetch puts it into the whole draft, which can
     * then exceed the size limit of the wiki although the section passed. The fetch answers 409 {@code ai.invalid_output}, a
     * revision that keeps the whole draft just under the limit is shown. The sizes are measured with the checker of the wiki.
     */
    @Test
    void theMergedVersionCanExceedTheSizeLimitAtTheFetchOnly() throws InterruptedException {
        Setup setup = setup();
        Page page = page(setup);
        String base = "/api/v1/wiki/pages/" + page.id();
        String introduction = "Dieser Text ist eine sehr lange und ausführliche Einleitung.";
        int small = size(document(introduction, page.target(), page.image(), "Schluss"));
        String filler = "x".repeat(WikiDocument.MAX_BYTES - small - 50);
        Map<String, Object> full = document(introduction, page.target(), page.image(), "Schluss" + filler);
        assertEquals(WikiDocument.MAX_BYTES - 50, size(full), "the draft is 50 bytes under the limit");
        // The filler is ASCII text in a text node of its own paragraph: each of its characters is one byte of the document.
        Response saved = setup.editor().send("PUT", base + "/draft", Map.of("title", "Ablauf", "content", full), "\"2\"");
        assertEquals(200, saved.status(), "the draft itself is valid");

        String longer = introduction + " Mit sechzig weiteren Zeichen wird die ganze Fassung zu groß!";
        assertTrue(size(document(longer, page.target(), page.image(), "Schluss")) + filler.length() > WikiDocument.MAX_BYTES);
        MODEL.answer = answer("## Einleitung\n\n" + longer + "\n");
        UUID over = runId(revise(setup.editor(), page, 3, 1, "clearer", null));
        assertEquals("succeeded", finished(setup.editor(), over).get("state").asString(), "the section alone passes the end");
        Response refused = setup.editor().get(base + "/ai/revision/" + over);
        assertEquals(409, refused.status(), refused.body());
        assertEquals("ai.invalid_output", refused.code());

        String fits = introduction + " Kurz ergänzt.";
        assertTrue(size(document(fits, page.target(), page.image(), "Schluss" + filler)) <= WikiDocument.MAX_BYTES);
        assertEquals(size(document(fits, page.target(), page.image(), "Schluss")) + filler.length(),
            size(document(fits, page.target(), page.image(), "Schluss" + filler)), "the filler counts one byte per character");
        MODEL.answer = answer("## Einleitung\n\n" + fits + "\n");
        UUID under = runId(revise(setup.editor(), page, 3, 1, "clearer", null));
        assertEquals("succeeded", finished(setup.editor(), under).get("state").asString());
        Response shown = setup.editor().get(base + "/ai/revision/" + under);
        assertEquals(200, shown.status(), "a revision that keeps the draft under the limit is shown");
        assertTrue(shown.json().get("document").toString().contains("Kurz ergänzt."));
        // TASK-149, H1: the size of the document the route returned, in UTF-8 bytes as the wiki counts it, against the limit and
        // against the expected merged version, not against a size computed from the expected version alone.
        int returned = bytesOf(shown.json().get("document"));
        assertTrue(returned <= WikiDocument.MAX_BYTES, "the returned document is within the limit: " + returned);
        assertEquals(size(document(fits, page.target(), page.image(), "Schluss" + filler)), returned, "and it is the expected merged version");
    }

    /** The size of a document as the wiki counts it. */
    private static int size(Map<String, Object> document) {
        JsonNode tree = JSON.valueToTree(document);
        return bytesOf(tree);
    }

    private static int bytesOf(JsonNode document) {
        return WikiDocument.check(document).json().getBytes(StandardCharsets.UTF_8).length;
    }

    /**
     * TASK-149, F6 and H1: the cases of {@code sizes} in contracts/cases/assist-routes.json. The draft is 100 bytes under the limit
     * of 1 MiB in UTF-8, built from ASCII or from a letter of two bytes (the é; Greek capital sigmas would send the search projection of the saved draft into the quadratic lower casing of String.toLowerCase, see the report), the revised section grows it by {@code 100 + over} bytes, and
     * the fetch answers 200 up to exactly the limit and 409 {@code ai.invalid_output} one byte above it. With an answer of 200 the
     * returned document has exactly the size the case names.
     */
    @Test
    void theMergedVersionAnswersEverySizeCaseOfTheSharedCatalog() throws InterruptedException {
        JsonNode catalog = catalog();
        long limit = catalog.get("limits").get("documentBytes").asLong();
        assertEquals(WikiDocument.MAX_BYTES, limit, "the limit of the catalog is the limit of the wiki");
        List<String> failures = new ArrayList<>();
        int run = 0;
        for (JsonNode expected : catalog.get("sizes")) {
            run++;
            String name = expected.get("case").asString();
            reset();
            Setup setup = setup();
            Page page = page(setup);
            String base = "/api/v1/wiki/pages/" + page.id();
            String introduction = "Dieser Text ist eine sehr lange und ausführliche Einleitung.";
            int needed = (int) limit - 100 - size(document(introduction, page.target(), page.image(), "Schluss"));
            String filler = "two_byte".equals(expected.get("filler").asString())
                ? "\u00E9".repeat(needed / 2) + (needed % 2 == 1 ? "x" : "") : "x".repeat(needed);
            Map<String, Object> full = document(introduction, page.target(), page.image(), "Schluss" + filler);
            assertEquals(limit - 100, size(full), name + ": the draft is 100 bytes under the limit");
            assertEquals(200, setup.editor().send("PUT", base + "/draft", Map.of("title", "Ablauf", "content", full), "\"2\"").status(), name);
            int grow = 100 + expected.get("over").asInt();
            MODEL.answer = answer("## Einleitung\n\n" + introduction + " " + "y".repeat(grow - 1) + "\n");
            UUID started = runId(revise(setup.editor(), page, 3, 1, "clearer", null));
            assertEquals("succeeded", finished(setup.editor(), started).get("state").asString(), name + ": the section alone passes the end");
            Response fetched = setup.editor().get(base + "/ai/revision/" + started);
            String disagreement = disagreement(name, expected, fetched);
            if (disagreement != null) {
                failures.add(disagreement);
            } else if (fetched.status() == 200) {
                int returned = bytesOf(fetched.json().get("document"));
                if (returned != limit + expected.get("over").asInt()) {
                    failures.add(name + ": the returned document has " + returned + " bytes instead of " + (limit + expected.get("over").asInt()));
                }
            }
        }
        assertEquals(List.of(), failures);
        assertEquals(catalog.get("sizes").size(), run);
    }

    /** The answer of the result route for a language: the status and, for a problem, its code or first violation. */
    private static String outcome(Browser who, Page page, UUID run, String language) {
        Response response = who.get("/api/v1/wiki/pages/" + page.id() + "/ai/revision/" + run + (language == null ? "" : "?language=" + language));
        if (response.status() == 200) {
            return "200";
        }
        return response.status() + " " + (response.code().equals("request.invalid") ? response.violations().get(0) : response.code());
    }

    /** The outcomes for the language of the execution, no language, the other language and an unknown code, in this order. */
    private static List<String> outcomes(Browser who, Page page, UUID run, String own, String other) {
        return List.of(outcome(who, page, run, own), outcome(who, page, run, null), outcome(who, page, run, other), outcome(who, page, run, "fr"));
    }

    /**
     * TASK-147, F7: the result route checks the language like the other routes of the wiki and matches page, language version and
     * use case against the record of the execution before it looks at the state. Another language version is 404
     * {@code ai.run_not_found} in every state, an unknown code 400, and without a code the route means the source language.
     */
    @Test
    void theResultRouteMatchesTheLanguageVersionBeforeTheState() throws InterruptedException {
        Setup setup = setup();
        Page page = page(setup);
        Browser editor = setup.editor();
        String base = "/api/v1/wiki/pages/" + page.id();
        Response english = editor.send("POST", base + "/languages", Map.of("language", "en"), null);
        assertEquals(201, english.status(), english.body());
        String unknown = "404 ai.run_not_found";
        String invalid = "400 language.invalid";

        // Running, then cancelled.
        MODEL.entered = new CountDownLatch(1);
        MODEL.gate = new CountDownLatch(1);
        UUID held = runId(revise(editor, page, 2, 2, "shorter", null));
        assertTrue(MODEL.entered.await(10, TimeUnit.SECONDS), "the model saw the held request");
        assertEquals(List.of("409 assist.not_ready", "409 assist.not_ready", unknown, invalid), outcomes(editor, page, held, "de", "en"));
        assertEquals(200, editor.send("DELETE", "/api/v1/ai/runs/" + held, null, null).status());
        assertEquals("cancelled", finished(editor, held).get("state").asString());
        MODEL.gate.countDown();
        assertEquals(List.of("409 ai.cancelled", "409 ai.cancelled", unknown, invalid), outcomes(editor, page, held, "de", "en"));

        // Failed.
        MODEL.answer = answer("## Ablauf\n\nOhne Platzhalter.\n");
        UUID failed = runId(revise(editor, page, 2, 2, "shorter", null));
        assertEquals("failed", finished(editor, failed).get("state").asString());
        assertEquals(List.of("409 ai.placeholders_changed", "409 ai.placeholders_changed", unknown, invalid),
            outcomes(editor, page, failed, "de", "en"));

        // Succeeded and valid, for the German and the English version.
        MODEL.answer = answer("## Ablauf\n\nKurz, siehe [[LINK-1]].\n\n[[IMAGE-1]]\n");
        UUID valid = runId(revise(editor, page, 2, 2, "shorter", null));
        assertEquals("succeeded", finished(editor, valid).get("state").asString());
        assertEquals(List.of("200", "200", unknown, invalid), outcomes(editor, page, valid, "de", "en"));
        MODEL.echo = true;
        Response startedEnglish = editor.send("POST", base + "/ai/revision?language=en", Map.of("revision", 1, "goal", "shorter"), null);
        UUID inEnglish = runId(startedEnglish);
        assertEquals("en", startedEnglish.json().get("language").asString());
        assertEquals("succeeded", finished(editor, inEnglish).get("state").asString());
        assertEquals(List.of("200", unknown, unknown, invalid), outcomes(editor, page, inEnglish, "en", "de"),
            "without a code the route means the source language, German");
        MODEL.echo = false;

        // Succeeded and invalid after a save.
        Response saved = editor.send("PUT", base + "/draft", Map.of("title", "Ablauf", "content", node("doc", heading("Einleitung"),
            paragraph(text("Einleitung.", null)), heading("Ablauf"), paragraph(text("Neu, siehe ", null), wikiLink(page.target())),
            image(page.image()), heading("Ende"), paragraph(text("Schluss", null)))), "\"2\"");
        assertEquals(200, saved.status(), saved.body());
        assertEquals(List.of("409 ai.source_changed", "409 ai.source_changed", unknown, invalid), outcomes(editor, page, valid, "de", "en"));

        // Succeeded, then ai.use lost while the page stays visible and writable: the reason of the reading (H1).
        Browser second = member(setup);
        UUID group = grant(second.id, setup.project(), "wiki.read", "wiki.edit", "ai.use");
        MODEL.echo = true;
        UUID withoutAi = runId(revise(second, page, 3, 1, "shorter", null));
        assertEquals("succeeded", finished(second, withoutAi).get("state").asString());
        MODEL.echo = false;
        leave(second.id, group);
        UUID withoutUse = grant(second.id, setup.project(), "wiki.read", "wiki.edit");
        assertEquals(List.of("409 ai.rights_changed", "409 ai.rights_changed", unknown, invalid), outcomes(second, page, withoutAi, "de", "en"));
        // The owner of the run who may no longer see the page learns nothing of it either.
        leave(second.id, withoutUse);
        assertEquals("404 wiki.page_not_found", outcome(second, page, withoutAi, "de"));

        // Another page and a page the person may not see.
        assertEquals("404 ai.run_not_found", outcome(editor, new Page(page.target(), page.target(), page.image()), valid, "de"));
        Browser outsider = person();
        assertEquals("404 wiki.page_not_found", outcome(outsider, page, valid, "de"));
        assertEquals(invalid, outcome(outsider, page, valid, "fr"), "the code first, like the other routes of the wiki");
    }

    /**
     * The revision needs {@code wiki.edit} and the draft the person sees; a change in another section keeps it valid and the result
     * carries both changes.
     */
    @Test
    void theRevisionNeedsWikiEditAndTheShownDraft() throws InterruptedException {
        Setup setup = setup();
        Page page = page(setup);
        String base = "/api/v1/wiki/pages/" + page.id();
        Response published = setup.editor().send("POST", base + "/publish", Map.of("revision", 2), "\"2\"");
        assertEquals(200, published.status(), published.body());
        Browser reader = member(setup, "wiki.read", "ai.use");
        assertFalse(reader.get(base + "/ai").json().get("revision").asBoolean());
        assertEquals(403, revise(reader, page, 2, 1, "shorter", null).status());

        Response stale = revise(setup.editor(), page, 1, 1, "shorter", null);
        assertEquals(412, stale.status(), stale.body());
        assertEquals("wiki.version_conflict", stale.code());
        assertTrue(revise(setup.editor(), page, 2, 9, "shorter", null).violations().contains("section.invalid"));
        assertTrue(revise(setup.editor(), page, 2, 1, "custom", " ").violations().contains("goal.invalid"));
        assertTrue(revise(setup.editor(), page, 2, 1, "poetry", null).violations().contains("goal.invalid"));
        assertTrue(revise(setup.editor(), page, null, 1, "shorter", null).violations().contains("revision.invalid"));

        MODEL.answer = answer("## Einleitung\n\nEine kurze Einleitung.\n");
        UUID run = runId(revise(setup.editor(), page, 2, 1, "shorter", null));
        assertEquals("succeeded", finished(setup.editor(), run).get("state").asString());
        Response saved = setup.editor().send("PUT", base + "/draft", Map.of("title", "Ablauf", "content",
            document("Dieser Text ist eine sehr lange und ausführliche Einleitung.", page.target(), page.image(), "Schluss neu")), "\"2\"");
        assertEquals(200, saved.status(), saved.body());
        assertFalse(setup.editor().get("/api/v1/ai/runs/" + run).json().get("content").isNull(), "another section changed");
        JsonNode result = setup.editor().get(base + "/ai/revision/" + run).json();
        assertEquals(3, result.get("revision").asInt());
        assertTrue(result.get("document").toString().contains("Eine kurze Einleitung."));
        assertTrue(result.get("document").toString().contains("Schluss neu"));

        Response other = setup.editor().get("/api/v1/wiki/pages/" + page.target() + "/ai/revision/" + run);
        assertEquals(404, other.status(), "a result answers only at its page");
        assertEquals("ai.run_not_found", other.code());
    }

    /** A portal account reaches none of the new routes, before any object is read. */
    @Test
    void aPortalAccountCannotStartTheReviewOrTheRevision() {
        Setup setup = setup();
        Response requirement = requirement(setup.editor(), setup);
        Page page = page(setup);
        Browser portal = portalAccount(setup);
        List<Response> refused = List.of(portal.get(path(requirement) + "/ai?revision=1"), review(portal, requirement, 1),
            portal.get("/api/v1/wiki/pages/" + page.id() + "/ai"), revise(portal, page, 2, 1, "shorter", null),
            portal.get("/api/v1/wiki/pages/" + page.id() + "/ai/revision/" + UUID.randomUUID()));
        for (Response response : refused) {
            assertEquals(403, response.status(), response.body());
            assertEquals("auth.forbidden", response.code());
        }
    }

    // ---------------------------------------------------------------- TASK-148: shared catalog and concurrent reads

    private static JsonNode catalog() {
        return AssistCatalog.read();
    }

    /** The status and code of an answer next to what the catalog expects; null when they agree. */
    private static String disagreement(String name, JsonNode expected, Response answer) {
        return AssistCatalog.disagreement(name, expected, answer.status(), answer.status() >= 400 ? answer.code() : null,
            expected.has("violations") ? answer.violations() : List.of(), answer.body());
    }

    private static Response current(Browser who, Response requirement) {
        Response read = who.get(path(requirement));
        assertEquals(200, read.status(), read.body());
        return read;
    }

    private static Response saveTitle(Browser who, Response requirement, String title) {
        Response saved = who.send("PATCH", path(requirement), Map.of("title", title), current(who, requirement).etag());
        assertEquals(200, saved.status(), saved.body());
        return saved;
    }

    private Response approveAndOpenRevision2(Setup setup, Response requirement) {
        Browser approver = member(setup, "requirement.read", "requirement.approve", "READ:*");
        Response submitted = setup.editor().send("POST", path(requirement) + "/submit", null, current(setup.editor(), requirement).etag());
        assertEquals(200, submitted.status(), submitted.body());
        Response approved = approver.send("POST", path(requirement) + "/approve", Map.of("revision", 1), submitted.etag());
        assertEquals(200, approved.status(), approved.body());
        Response next = saveTitle(setup.editor(), requirement, "Kunden erhalten schnell eine Antwort");
        assertEquals(2, next.json().get("revision").asInt());
        return next;
    }

    /** How an expired suggestion is stored while a case runs (TASK-149, F3): "kept" with a past expiry or "deleted" like the clean up. */
    private String rows = "kept";

    /**
     * TASK-159, H4 of the separate review: a change of the stored references ({@link StoredReferencesSql#change}) that the case
     * runners apply to the suggestion row of the run right before the request, or {@code null} for none.
     */
    private String breakWith = null;

    /** Whether the case runners change the configuration of the use cases right before the request (the guard of the run is then skipped). */
    private boolean configurationChanges = false;

    private void breakTheRecord(UUID run) {
        if (breakWith != null) {
            jdbc.update("update ai_suggestion set sources = " + StoredReferencesSql.change(breakWith) + " where run_id = ?", run);
        }
        if (configurationChanges) {
            jdbc.update("update ai_assignment set version = version + 1 where use_case in ('requirement_review', 'wiki_revision')");
        }
    }

    private void expire(UUID run) {
        jdbc.update("update ai_suggestion set expires_at = now() - interval '1 minute' where run_id = ?", run);
        if ("deleted".equals(rows)) {
            assertEquals(1, jdbc.update("delete from ai_suggestion where run_id = ?", run), "the clean up removed the suggestion");
        }
    }

    /** The row states a case runs with: both for a case about an expired suggestion, else the stored one only. */
    private static List<String> rowStates(String name) {
        if (!name.startsWith("expired")) {
            return List.of("kept");
        }
        List<String> states = new ArrayList<>();
        catalog().get("expiredRows").forEach(state -> states.add(state.asString()));
        assertEquals(List.of("kept", "deleted"), states, "the catalog names both row states");
        return states;
    }

    /**
     * TASK-148, F3 and F6: every case of the take over route of the requirement in contracts/cases/assist-routes.json, each from a
     * fresh requirement and a person P whose rights stand in groups of their own, so each can be withdrawn alone. Revision and version
     * are told before the general invalidation, rights, status and field rule after it.
     */
    @Test
    void theTakeOverOfTheRequirementAnswersEveryCaseOfTheSharedCatalog() throws InterruptedException {
        List<String> failures = new ArrayList<>();
        int ran = 0;
        for (JsonNode expected : catalog().get("takeover").get("requirement")) {
            String name = expected.get("case").asString();
            for (String state : rowStates(name)) {
                reset();
                rows = state;
                ran++;
                try {
                    String disagreement = disagreement(name + " (" + state + ")", expected, requirementTakeover(name));
                    if (disagreement != null) {
                        failures.add(disagreement);
                    }
                } finally {
                    MODEL.gate.countDown();
                    rows = "kept";
                }
            }
        }
        assertEquals(List.of(), failures);
        assertTrue(ran > catalog().get("takeover").get("requirement").size(), "the cases of an expired suggestion ran for both row states");
    }

    /**
     * TASK-167: a case about a run that is still running starts only when the run really is: the request of the run stands at the
     * model and the gate holds it. Before that the worker has not yet made the comparison of the configuration right before the
     * send, which ends a run whose configuration changed meanwhile with {@code ai.configuration_changed} (RunService.execute); a
     * change made right after the start then answered that reason instead of {@code assist.not_ready} on a slow runner.
     */
    private static void awaitHeldRequest() throws InterruptedException {
        assertTrue(MODEL.entered.await(15, TimeUnit.SECONDS), "the request of the running execution stands at the model");
    }

    private Response requirementTakeover(String name) throws InterruptedException {
        Setup setup = setup();
        Response created = requirement(setup.editor(), setup);
        Browser p = member(setup);
        UUID read = grant(p.id, setup.project(), "requirement.read", "READ:description", "READ:criteria", "READ:priority", "READ:owner");
        UUID titleRead = grant(p.id, setup.project(), "READ:title");
        UUID edit = grant(p.id, setup.project(), "requirement.edit");
        UUID write = grant(p.id, setup.project(), "WRITE:title");
        UUID ai = grant(p.id, setup.project(), "ai.use");
        Response shown = created;
        int revision = 1;
        switch (name) {
            case "started_on_older_revision", "started_on_older_revision_and_saved", "expired_started_on_older_revision" -> shown = approveAndOpenRevision2(setup, created);
            case "started_on_discarded" -> {
                Response discarded = setup.editor().send("POST", path(created) + "/discard", null, created.etag());
                assertEquals(200, discarded.status(), discarded.body());
                shown = discarded;
            }
            case "running" -> {
                MODEL.entered = new CountDownLatch(1);
                MODEL.gate = new CountDownLatch(1);
            }
            case "failed" -> MODEL.answer = "kein JSON";
            default -> {
            }
        }
        boolean current = revision == shown.json().get("revision").asInt();
        UUID run = runId(reviewWith(p, shown, revision, current ? shown.json().get("version").asLong() : null));
        if ("running".equals(name)) {
            awaitHeldRequest();
        } else {
            finished(p, run);
        }
        switch (name) {
            case "read_lost", "read_lost_and_unknown_field" -> leave(p.id, read);
            case "title_saved", "started_on_older_revision_and_saved" -> saveTitle(setup.editor(), created, "Kunden erhalten bald eine Antwort");
            case "priority_saved" -> {
                Response saved = setup.editor().send("PATCH", path(created), Map.of("priority", "high"), current(setup.editor(), created).etag());
                assertEquals(200, saved.status(), saved.body());
            }
            case "submitted" -> assertEquals(200, setup.editor().send("POST", path(created) + "/submit", null,
                current(setup.editor(), created).etag()).status());
            case "new_revision" -> approveAndOpenRevision2(setup, created);
            case "discarded" -> assertEquals(200, setup.editor().send("POST", path(created) + "/discard", null,
                current(setup.editor(), created).etag()).status());
            case "title_read_rule_lost" -> leave(p.id, titleRead);
            case "ai_use_lost" -> leave(p.id, ai);
            case "expired" -> expire(run);
            case "expired_and_saved" -> {
                expire(run);
                saveTitle(setup.editor(), created, "Kunden erhalten bald eine Antwort");
            }
            case "expired_started_on_older_revision" -> expire(run);
            case "expired_and_new_revision" -> {
                expire(run);
                approveAndOpenRevision2(setup, created);
            }
            case "expired_and_discarded" -> {
                expire(run);
                assertEquals(200, setup.editor().send("POST", path(created) + "/discard", null, current(setup.editor(), created).etag()).status());
            }
            case "expired_and_edit_lost" -> {
                expire(run);
                leave(p.id, edit);
            }
            case "ai_use_lost_and_saved" -> {
                leave(p.id, ai);
                saveTitle(setup.editor(), created, "Kunden erhalten bald eine Antwort");
            }
            case "title_read_rule_lost_and_saved" -> {
                leave(p.id, titleRead);
                saveTitle(setup.editor(), created, "Kunden erhalten bald eine Antwort");
            }
            case "edit_lost" -> leave(p.id, edit);
            case "write_rule_lost" -> leave(p.id, write);
            case "edit_lost_and_title_read_rule_lost" -> {
                leave(p.id, edit);
                leave(p.id, titleRead);
            }
            case "edit_lost_and_saved" -> {
                leave(p.id, edit);
                saveTitle(setup.editor(), created, "Kunden erhalten bald eine Antwort");
            }
            case "unchanged", "unknown_field", "run_of_another_person", "run_of_another_requirement", "running", "failed",
                "started_on_older_revision", "started_on_discarded" -> {
            }
            default -> throw new AssertionError("the server side does not know the case " + name);
        }
        breakTheRecord(run);
        Browser who = "run_of_another_person".equals(name) ? setup.editor() : p;
        Response target = "run_of_another_requirement".equals(name) ? requirement(setup.editor(), setup) : created;
        return takeover(who, target, run, name.endsWith("unknown_field") ? "owner" : "title");
    }

    /**
     * TASK-148, F3 and F6: every case of the result route of the wiki revision in contracts/cases/assist-routes.json. The right to
     * edit and the state of the page are read after the execution and told before the general invalidation.
     */
    @Test
    void theResultRouteOfTheWikiAnswersEveryCaseOfTheSharedCatalog() throws InterruptedException {
        List<String> failures = new ArrayList<>();
        int ran = 0;
        for (JsonNode expected : catalog().get("takeover").get("wiki")) {
            String name = expected.get("case").asString();
            for (String state : rowStates(name)) {
                reset();
                rows = state;
                ran++;
                try {
                    String disagreement = disagreement(name + " (" + state + ")", expected, wikiResult(name));
                    if (disagreement != null) {
                        failures.add(disagreement);
                    }
                } finally {
                    MODEL.gate.countDown();
                    rows = "kept";
                }
            }
        }
        assertEquals(List.of(), failures);
        assertTrue(ran > catalog().get("takeover").get("wiki").size(), "the cases of an expired suggestion ran for both row states");
    }

    private Response saveDraft(Browser who, Page page, Map<String, Object> document) {
        String base = "/api/v1/wiki/pages/" + page.id();
        Response read = who.get(base);
        assertEquals(200, read.status(), read.body());
        Response saved = who.send("PUT", base + "/draft", Map.of("title", "Ablauf", "content", document),
            "\"" + read.json().get("draft").get("revision").asInt() + "\"");
        assertEquals(200, saved.status(), saved.body());
        return saved;
    }

    private Response wikiResult(String name) throws InterruptedException {
        Setup setup = setup();
        Page page = page(setup);
        String base = "/api/v1/wiki/pages/" + page.id();
        Browser p = member(setup);
        UUID read = grant(p.id, setup.project(), "wiki.read");
        UUID edit = grant(p.id, setup.project(), "wiki.edit");
        UUID publish = grant(p.id, setup.project(), "wiki.publish");
        UUID ai = grant(p.id, setup.project(), "ai.use");
        if ((name.startsWith("edit_lost") || name.equals("expired_and_edit_lost")) && !name.endsWith("unpublished")) {
            // A reader without wiki.edit sees only a published page.
            assertEquals(200, setup.editor().send("POST", base + "/publish", Map.of("revision", 2), "\"2\"").status());
        }
        MODEL.answer = answer("## Einleitung\n\nEine kurze Einleitung.\n");
        if ("running".equals(name)) {
            MODEL.entered = new CountDownLatch(1);
            MODEL.gate = new CountDownLatch(1);
        } else if ("failed".equals(name)) {
            MODEL.answer = "kein JSON";
        }
        UUID run = runId(revise(p, page, 2, 1, "shorter", null));
        if ("running".equals(name)) {
            awaitHeldRequest();
        }
        if (!"running".equals(name)) {
            finished(p, run);
        }
        Map<String, Object> sectionSaved = document("Eine andere Einleitung.", page.target(), page.image(), "Schluss");
        switch (name) {
            case "other_section_saved" -> saveDraft(setup.editor(), page,
                document("Dieser Text ist eine sehr lange und ausführliche Einleitung.", page.target(), page.image(), "Schluss neu"));
            case "published" -> assertEquals(200, setup.editor().send("POST", base + "/publish", Map.of("revision", 2), "\"2\"").status());
            case "section_saved" -> saveDraft(setup.editor(), page, sectionSaved);
            case "heading_inserted_before" -> saveDraft(setup.editor(), page, node("doc", heading("Vorwort"), paragraph(text("Neu.", null)),
                heading("Einleitung"), paragraph(text("Dieser Text ist eine sehr lange und ausführliche Einleitung.", null)), heading("Ende"),
                paragraph(text("Schluss", null))));
            case "all_wiki_rights_lost" -> {
                leave(p.id, read);
                leave(p.id, edit);
                leave(p.id, publish);
            }
            case "read_lost_edit_kept" -> leave(p.id, read);
            case "edit_lost" -> leave(p.id, edit);
            case "edit_lost_unpublished" -> {
                // wiki.publish alone still opens the drafts.
                leave(p.id, edit);
                leave(p.id, publish);
            }
            case "archived" -> archive(setup, page);
            case "archived_without_publish" -> {
                leave(p.id, publish);
                archive(setup, page);
            }
            case "ai_use_lost" -> leave(p.id, ai);
            case "expired" -> expire(run);
            case "expired_and_section_saved" -> {
                expire(run);
                saveDraft(setup.editor(), page, sectionSaved);
            }
            case "expired_and_edit_lost" -> {
                expire(run);
                leave(p.id, edit);
            }
            case "expired_and_archived" -> {
                expire(run);
                archive(setup, page);
            }
            case "edit_lost_and_section_saved" -> {
                leave(p.id, edit);
                saveDraft(setup.editor(), page, sectionSaved);
            }
            case "archived_and_section_saved" -> {
                saveDraft(setup.editor(), page, sectionSaved);
                archive(setup, page);
            }
            case "ai_use_lost_and_section_saved" -> {
                leave(p.id, ai);
                saveDraft(setup.editor(), page, sectionSaved);
            }
            case "unchanged", "unknown_language", "other_language", "run_of_another_person", "running", "failed" -> {
            }
            default -> throw new AssertionError("the server side does not know the case " + name);
        }
        breakTheRecord(run);
        Browser who = "run_of_another_person".equals(name) ? setup.editor() : p;
        String language = switch (name) {
            case "unknown_language" -> "?language=fr";
            case "other_language" -> "?language=en";
            default -> "";
        };
        return who.get(base + "/ai/revision/" + run + language);
    }

    /**
     * TASK-155, H2: the same for a wiki revision: a page archived after the revision was written and a page the person can no
     * longer see are refusals of the rules at the check, answered as an invalid suggestion and never as a technical error.
     */
    @Test
    void anArchivedOrHiddenPageMakesItsRevisionInvalidAndNeverATechnicalError() throws InterruptedException {
        Setup setup = setup();
        Page page = page(setup);
        Browser reader = member(setup);
        grant(reader.id, setup.project(), "ai.use");
        UUID seeing = grant(reader.id, setup.project(), "wiki.read", "wiki.edit");
        MODEL.answer = answer("## Ablauf\n\nAnfrage öffnen und prüfen, siehe [[LINK-1]].\n\n[[IMAGE-1]]\n");
        UUID hidden = runId(revise(reader, page, 2, 2, "shorter", null));
        assertEquals("succeeded", finished(reader, hidden).get("state").asString());
        UUID archived = runId(revise(reader, page, 2, 2, "clearer", null));
        assertEquals("succeeded", finished(reader, archived).get("state").asString());
        assertTrue(reader.get("/api/v1/ai/runs/" + archived).json().get("invalid").isNull());
        archive(setup, page);
        Response afterArchive = reader.get("/api/v1/ai/runs/" + archived);
        assertEquals(200, afterArchive.status(), afterArchive.body());
        assertEquals("ai.source_changed", afterArchive.json().get("invalid").asString());
        leave(reader.id, seeing);
        Response afterLeaving = reader.get("/api/v1/ai/runs/" + hidden);
        assertEquals(200, afterLeaving.status(), afterLeaving.body());
        assertEquals("ai.source_changed", afterLeaving.json().get("invalid").asString());
    }

    private void archive(Setup setup, Page page) {
        String base = "/api/v1/wiki/pages/" + page.id();
        Response archived = setup.editor().send("POST", base + "/archive", Map.of("version", setup.editor().get(base).json().get("version").asLong()), null);
        assertEquals(200, archived.status(), archived.body());
    }

    /**
     * TASK-149, F6: every case of the option routes of requirement and wiki page in contracts/cases/assist-routes.json: the required
     * query parameter {@code revision} as Spring reads it (missing, empty, no number and a number beyond an int are 400 before
     * anything of the requirement is looked up), the order of the checks and what the person may use.
     */
    @Test
    void theOptionRoutesAnswerEveryCaseOfTheSharedCatalog() {
        List<String> failures = new ArrayList<>();
        JsonNode options = catalog().get("options");
        for (JsonNode expected : options.get("requirement")) {
            String name = "requirement " + expected.get("case").asString();
            reset();
            Response answer = requirementOptions(expected);
            String disagreement = disagreement(name, expected, answer);
            if (disagreement == null && answer.status() == 200 && expected.get("review").asBoolean() != answer.json().get("review").asBoolean()) {
                disagreement = name + ": review " + answer.json().get("review");
            }
            if (disagreement != null) {
                failures.add(disagreement);
            }
        }
        for (JsonNode expected : options.get("wiki")) {
            String name = "wiki " + expected.get("case").asString();
            reset();
            Response answer = wikiOptions(expected);
            String disagreement = disagreement(name, expected, answer);
            if (disagreement == null && answer.status() == 200 && expected.get("revision").asBoolean() != answer.json().get("revision").asBoolean()) {
                disagreement = name + ": revision " + answer.json().get("revision");
            }
            if (disagreement != null) {
                failures.add(disagreement);
            }
        }
        assertEquals(List.of(), failures);
    }

    /** Raises the daily limits so that the many cases of a test of inputs do not meet them. */
    private static void raiseLimits(Browser admin) {
        Response limits = admin.get("/api/v1/ai/admin/limits");
        assertEquals(200, limits.status(), limits.body());
        Response saved = admin.send("PUT", "/api/v1/ai/admin/limits", Map.of("personDaily", 100000, "companyDaily", 100000), limits.etag());
        assertEquals(200, saved.status(), saved.body());
    }

    /**
     * TASK-149 (F6): every input class of the routes of requirement and wiki page, from contracts/cases/assist-inputs.json: a path
     * variable that is no UUID, unknown, in upper case or after a space, query parameters empty, in other case, after a space,
     * repeated or with a comma, bodies that are no object, with an unknown property or with a value of every other JSON type and
     * beyond its range. Every case starts from a state in which the route would otherwise succeed, so the answer is the one of the
     * input alone. The stand in of the browser tests answers the same cases the same way.
     */
    @Test
    void everyInputClassOfTheDocumentRoutesIsAnsweredAsTheSharedCatalogSays() throws InterruptedException {
        Setup setup = setup();
        raiseLimits(setup.admin());
        Browser editor = setup.editor();
        Response requirement = requirement(editor, setup);
        Page page = page(setup);
        MODEL.answer = REVIEW;
        UUID reviewRun = runId(review(editor, requirement, 1));
        assertEquals("succeeded", finished(editor, reviewRun).get("state").asString());
        MODEL.answer = answer("## Einleitung\n\nKurz.\n");
        UUID revisionRun = runId(revise(editor, page, 2, 1, "shorter", null));
        assertEquals("succeeded", finished(editor, revisionRun).get("state").asString());
        assertEquals(1, requirement.json().get("version").asLong(), "the cases of the catalog name version 1 of the requirement");
        Map<String, String> values = Map.of("requirement", requirement.json().get("id").asString(), "page", page.id().toString(),
            "reviewRun", reviewRun.toString(), "revisionRun", revisionRun.toString(),
            "version", String.valueOf(requirement.json().get("version").asLong()), "draftRevision", "2");
        Browser portal = portalAccount(setup);
        List<String> failures = AssistCatalog.inputFailures("documents", expected -> {
            String[] line = expected.get("request").asString().split(" ", 2);
            Object body = expected.has("body") ? AssistCatalog.body(expected.get("body"), values) : null;
            Response answer = (expected.has("who") ? portal : editor).send(line[0], AssistCatalog.fill(line[1], values), body, null);
            if (answer.status() == 202) {
                finished(editor, UUID.fromString(answer.json().get("runId").asString()));
            }
            return AssistCatalog.answer(answer.status(), answer.body());
        });
        // TASK-150 (F6): the raw requests of the catalog (HEAD, OPTIONS, other methods, broken JSON, media types, revision[], hex minima).
        failures.addAll(AssistCatalog.rawFailures("documents", expected -> {
            AssistCatalog.RawAnswer answer = editor.raw(expected.get("method").asString(), AssistCatalog.fill(expected.get("path").asString(), values),
                expected.get("headers"), AssistCatalog.rawBody(expected));
            if (answer.status() == 202) {
                finished(editor, UUID.fromString(JSON.readTree(answer.body()).get("runId").asString()));
            }
            return answer;
        }));
        assertEquals(List.of(), failures);
    }

    /** A portal account of a customer organization that has the project released, signed in with its one time password. */
    private Browser portalAccount(Setup setup) {
        Response customer = setup.admin().send("POST", "/api/v1/helpdesk/customers", Map.of("name", "Nordwerk " + COUNTER.incrementAndGet(),
            "projects", List.of(setup.project())), null);
        assertEquals(201, customer.status(), customer.body());
        Map<String, Object> body = new HashMap<>();
        body.put("username", "kunde-" + COUNTER.incrementAndGet());
        body.put("displayName", "Kunde");
        body.put("organizationId", customer.json().get("id").asString());
        body.put("contactId", null);
        body.put("projectIds", List.of(setup.project()));
        Browser accountsAdmin = person(AdministrationRight.ACCOUNTS_MANAGE);
        Response created = accountsAdmin.send("POST", "/api/v1/portal-accounts", body, null);
        assertEquals(201, created.status(), created.body());
        return login(UUID.fromString(created.json().get("account").get("id").asString()),
            created.json().get("account").get("username").asString(), created.json().get("oneTimePassword").asString());
    }

    private Response requirementOptions(JsonNode expected) {
        Setup setup = setup();
        Response created = requirement(setup.editor(), setup);
        String who = expected.has("who") ? expected.get("who").asString() : "editor";
        Browser asking = switch (who) {
            case "outsider" -> person();
            case "without_ai_use" -> member(setup, "requirement.read", "READ:*");
            case "portal" -> portalAccount(setup);
            default -> setup.editor();
        };
        String query = expected.get("query").asString();
        return asking.get(path(created) + "/ai" + (query.isEmpty() ? "" : "?" + query));
    }

    private Response wikiOptions(JsonNode expected) {
        Setup setup = setup();
        Page page = page(setup);
        String base = "/api/v1/wiki/pages/" + (expected.has("unknownPage") ? UUID.randomUUID() : page.id());
        String who = expected.has("who") ? expected.get("who").asString() : "editor";
        Browser asking = setup.editor();
        switch (who) {
            case "without_ai_use" -> asking = member(setup, "wiki.read", "wiki.edit");
            case "portal" -> asking = portalAccount(setup);
            case "reader_without_edit" -> {
                assertEquals(200, setup.editor().send("POST", "/api/v1/wiki/pages/" + page.id() + "/publish", Map.of("revision", 2), "\"2\"").status());
                asking = member(setup, "wiki.read", "ai.use");
            }
            default -> {
            }
        }
        if (expected.has("archived")) {
            archive(setup, page);
        }
        String query = expected.get("query").asString();
        return asking.get(base + "/ai" + (query.isEmpty() ? "" : "?" + query));
    }

    /**
     * TASK-148, F6: every case of the start routes in contracts/cases/assist-routes.json: the form of the request before the
     * object, the language before the page, the version before the section, and the labels of the sources in the language of
     * the review or of the language version.
     */
    @Test
    void theStartRoutesAnswerEveryCaseOfTheSharedCatalog() throws InterruptedException {
        List<String> failures = new ArrayList<>();
        JsonNode requests = catalog().get("requests");
        for (JsonNode expected : requests.get("requirement")) {
            String name = expected.get("case").asString();
            reset();
            String disagreement = disagreement(name, expected, requirementStart(name, expected));
            if (disagreement != null) {
                failures.add(disagreement);
            }
        }
        for (JsonNode expected : requests.get("wiki")) {
            String name = expected.get("case").asString();
            reset();
            String disagreement = disagreement(name, expected, wikiStart(name, expected));
            if (disagreement != null) {
                failures.add(disagreement);
            }
        }
        assertEquals(List.of(), failures);
    }

    private static String spec(JsonNode text) {
        return AssistCatalog.spec(text);
    }

    private static List<String> labels(JsonNode expected) {
        List<String> labels = new ArrayList<>();
        expected.get("labels").forEach(label -> labels.add(label.asString()));
        return labels;
    }

    private static List<String> sentLabels() {
        List<String> labels = new ArrayList<>();
        Model.sources(MODEL.seen.get(MODEL.seen.size() - 1)).values().forEach(source -> labels.add(source.get(0)
            .replace("&quot;", "\"").replace("&amp;", "&")));
        return labels;
    }

    private Response requirementStart(String name, JsonNode expected) throws InterruptedException {
        Setup setup = setup();
        Response created = requirement(setup.editor(), setup);
        Browser outsider = person();
        Map<String, Object> body = new HashMap<>();
        body.put("revision", 1);
        body.put("version", created.json().get("version").asLong());
        body.put("language", "de");
        Browser who = setup.editor();
        switch (name) {
            case "empty_body_hidden_requirement" -> {
                return outsider.send("POST", path(created) + "/ai/review", null, null);
            }
            case "unknown_language_hidden_requirement" -> {
                body.put("language", "fr");
                who = outsider;
            }
            case "hidden_requirement" -> who = outsider;
            case "unknown_revision" -> body.put("revision", 7);
            case "current_without_version" -> body.put("version", null);
            case "current_with_older_version" -> {
                saveTitle(setup.editor(), created, "Kunden erhalten bald eine Antwort");
            }
            case "without_ai_use" -> who = member(setup, "requirement.read", "READ:*");
            case "english" -> body.put("language", "en");
            case "german" -> {
            }
            default -> throw new AssertionError("the server side does not know the case " + name);
        }
        Response started = who.send("POST", path(created) + "/ai/review", body, null);
        if (started.status() == 202 && expected.has("labels")) {
            finished(who, runId(started));
            if (!labels(expected).equals(sentLabels())) {
                return new Response(599, JSON.writeValueAsString(Map.of("code", "labels " + sentLabels())), null);
            }
        }
        return started;
    }

    private Response wikiStart(String name, JsonNode expected) throws InterruptedException {
        Setup setup = setup();
        Page page = page(setup);
        String base = "/api/v1/wiki/pages/" + page.id();
        String unknown = "/api/v1/wiki/pages/" + UUID.randomUUID();
        Map<String, Object> body = new HashMap<>();
        body.put("revision", 2);
        body.put("section", 1);
        body.put("goal", "shorter");
        Browser who = setup.editor();
        String route = base + "/ai/revision";
        MODEL.echo = true;
        try {
            switch (name) {
                case "empty_body_unknown_page" -> {
                    return who.send("POST", unknown + "/ai/revision", null, null);
                }
                case "empty_own_goal_unknown_language_unknown_page" -> {
                    body.put("goal", "custom");
                    body.put("text", " ");
                    route = unknown + "/ai/revision?language=fr";
                }
                case "own_goal_of_no_break_space_unknown_page", "own_goal_of_information_separator_unknown_page",
                    "own_goal_of_ideographic_space_unknown_page", "own_goal_of_500_after_strip_unknown_page", "own_goal_of_501_unknown_page",
                    "own_goal_of_500_with_no_break_spaces_unknown_page" -> {
                    body.put("goal", "custom");
                    body.put("text", spec(expected.get("goalText")));
                    route = unknown + "/ai/revision";
                }
                case "page_of_no_break_space", "page_of_ideographic_space", "page_of_information_separator", "page_of_spaces_and_tabs" -> {
                    // TASK-149, F6: the whole page holds one paragraph of white space only; the server counts it as blank like isBlank
                    // (a section always holds its heading, so only the whole page can be empty).
                    Response saved = setup.editor().send("PUT", base + "/draft", Map.of("title", "Ablauf", "content", node("doc",
                        paragraph(text(spec(expected.get("pageText")), null)))), "\"2\"");
                    assertEquals(200, saved.status(), saved.body());
                    body.put("revision", saved.json().get("draft").get("revision").asInt());
                    body.put("section", null);
                }
                case "unknown_language_unknown_page" -> route = unknown + "/ai/revision?language=fr";
                case "unknown_page" -> route = unknown + "/ai/revision";
                case "reader_without_edit" -> {
                    // A reader sees only a published page.
                    assertEquals(200, setup.editor().send("POST", base + "/publish", Map.of("revision", 2), "\"2\"").status());
                    who = member(setup, "wiki.read", "ai.use");
                }
                case "archived" -> archive(setup, page);
                case "missing_language_version" -> route = base + "/ai/revision?language=en";
                case "older_revision" -> body.put("revision", 1);
                case "older_revision_and_unknown_section" -> {
                    body.put("revision", 1);
                    body.put("section", 9);
                }
                case "unknown_section" -> body.put("section", 9);
                case "without_ai_use" -> who = member(setup, "wiki.read", "wiki.edit");
                case "german_section" -> {
                }
                case "english_section", "english_whole_page" -> {
                    Response english = setup.editor().send("POST", base + "/languages", Map.of("language", "en"), null);
                    assertEquals(201, english.status(), english.body());
                    Response saved = setup.editor().send("PUT", base + "/draft?language=en", Map.of("title", "Process", "content",
                        node("doc", heading("Introduction"), paragraph(text("A long introduction.", null)))), english.etag());
                    assertEquals(200, saved.status(), saved.body());
                    route = base + "/ai/revision?language=en";
                    body.put("revision", saved.json().get("draft").get("revision").asInt());
                    body.put("section", "english_section".equals(name) ? 1 : null);
                }
                default -> throw new AssertionError("the server side does not know the case " + name);
            }
            Response started = who.send("POST", route, body, null);
            if (started.status() == 202 && expected.has("labels")) {
                finished(who, runId(started));
                if (!labels(expected).equals(sentLabels())) {
                    return new Response(599, JSON.writeValueAsString(Map.of("code", "labels " + sentLabels())), null);
                }
            }
            return started;
        } finally {
            MODEL.echo = false;
        }
    }

    /**
     * TASK-153, F2; TASK-155, F2: the withdrawal of session, account and group in both orders at every path of the two document use
     * cases: start, check of the suggestion and take over of the requirement review, start, check and result of the wiki revision.
     * {@code early}: committed after the authentication of the request and before the decision takes its lock; it does not wait,
     * and the call is refused or shows only the reason. {@code late}: started right after the decision took the lock it needs inside
     * its REPEATABLE READ snapshot; it waits for the end of the call, and the call answers from the one state it began with.
     * After the call the person is out in every case. The expected answers are pinned per path.
     */
    @Test
    void aWithdrawalBeforeTheLockRefusesTheCallAndAWithdrawalBehindTheLockWaitsForIt() throws Exception {
        List<String> failures = new ArrayList<>();
        int cases = 0;
        for (String path : List.of("review start", "review check", "review takeover", "wiki start", "wiki check", "wiki result")) {
            for (String kind : List.of("session", "account", "group")) {
                for (String phase : List.of("early", "middle", "late")) {
                    boolean early = phase.equals("early");
                    boolean middle = phase.equals("middle");
                    cases++;
                    String name = path + " " + kind + " " + phase;
                    Setup setup = setup();
                    Browser who = person();
                    Response project = setup.admin().get("/api/v1/projects/" + setup.project());
                    assertEquals(200, setup.admin().send("PUT", "/api/v1/projects/" + setup.project() + "/members/" + who.id, null, project.etag()).status());
                    UUID group = grant(who.id, setup.project(), "requirement.read", "requirement.edit", "wiki.read", "wiki.edit", "ai.use", "READ:*", "WRITE:*");
                    Setup own = new Setup(setup.admin(), setup.project(), who);
                    Response requirement = requirement(who, own);
                    Page page = page(own);
                    java.util.function.Supplier<Response> call;
                    if (path.startsWith("review")) {
                        MODEL.answer = REVIEW;
                        UUID run = path.equals("review start") ? null : runId(review(who, requirement, 1));
                        if (run != null) {
                            finished(who, run);
                        }
                        call = switch (path) {
                            case "review start" -> () -> review(who, requirement, 1);
                            case "review check" -> () -> who.get("/api/v1/ai/runs/" + run);
                            default -> () -> takeover(who, requirement, run, "title");
                        };
                    } else {
                        MODEL.answer = answer("## Ablauf\n\nAnfrage öffnen und prüfen, siehe [[LINK-1]].\n\n[[IMAGE-1]]\n");
                        UUID run = path.equals("wiki start") ? null : runId(revise(who, page, 2, 2, "shorter", null));
                        if (run != null) {
                            finished(who, run);
                        }
                        call = switch (path) {
                            case "wiki start" -> () -> revise(who, page, 2, 2, "shorter", null);
                            case "wiki check" -> () -> who.get("/api/v1/ai/runs/" + run);
                            default -> () -> who.get("/api/v1/wiki/pages/" + page.id() + "/ai/revision/" + run);
                        };
                    }
                    Runnable withdraw = switch (kind) {
                        case "session" -> () -> jdbc.update("update identity_session set revoked_at = now(), revoke_reason = 'test' where account_id = ? and revoked_at is null", who.id);
                        case "account" -> () -> jdbc.update("update identity_account set active = false where id = ?", who.id);
                        default -> () -> leave(who.id, group);
                    };
                    java.util.function.Predicate<String> lock = switch (kind) {
                        case "session" -> sql -> sql.contains("from identity_session");
                        case "account" -> sql -> sql.contains("from identity_account");
                        default -> sql -> sql.contains("from permissions_revision");
                    };
                    // TASK-158, F2.2: what the call answers when nothing is withdrawn, the concrete content its late answer must equal.
                    Response undisturbed = path.endsWith("start") ? null : call.get();
                    java.util.concurrent.ExecutorService other = java.util.concurrent.Executors.newSingleThreadExecutor();
                    try {
                        java.util.concurrent.atomic.AtomicReference<java.util.concurrent.Future<?>> started = new java.util.concurrent.atomic.AtomicReference<>();
                        java.util.concurrent.atomic.AtomicBoolean blocked = new java.util.concurrent.atomic.AtomicBoolean();
                        java.util.concurrent.atomic.AtomicBoolean done = new java.util.concurrent.atomic.AtomicBoolean();
                        Runnable change = () -> {
                            if (!done.compareAndSet(false, true)) {
                                return;
                            }
                            // The backend of the withdrawal carries a label of its own, so the lock graph names exactly this action (TASK-158, F2.2).
                            String label = "withdrawal-" + UUID.randomUUID();
                            var future = other.submit(HeldStatements.labelled(transactions, jdbc, label, withdraw));
                            started.set(future);
                            try {
                                // The lock graph of PostgreSQL decides, no time window (TASK-157, F2).
                                blocked.set(HeldStatements.waitsForALockOrFinishes(future, jdbc, label));
                            } catch (Exception failed) {
                                throw new IllegalStateException(failed);
                            }
                        };
                        if (early) {
                            HeldStatements.disturbEveryIn("read committed", sql -> sql.contains("from permissions_revision"), change);
                        } else if (middle) {
                            // The snapshot exists, the withdrawal commits, only then the lock is taken (TASK-155, P2).
                            HeldStatements.disturbEveryIn("repeatable read", sql -> true, change);
                        } else {
                            HeldStatements.disturbEveryIn("repeatable read", lock, change);
                        }
                        UUID object = path.startsWith("review") ? UUID.fromString(requirement.json().get("id").asString()) : page.id();
                        int runsBefore = jdbc.queryForObject("select count(*) from ai_run where object_id = ?", Integer.class, object);
                        Response answer;
                        try {
                            answer = call.get();
                        } finally {
                            HeldStatements.stopDisturbing();
                        }
                        if (started.get() != null) {
                            started.get().get(30, TimeUnit.SECONDS);
                        }
                        // TASK-157, F2: a refused start leaves no execution, an answered one exactly one; the other paths never start one.
                        int runsAfter = jdbc.queryForObject("select count(*) from ai_run where object_id = ?", Integer.class, object);
                        int newRuns = path.endsWith("start") && answer.status() == 202 ? 1 : 0;
                        if (runsAfter - runsBefore != newRuns) {
                            failures.add(name + ": " + (runsAfter - runsBefore) + " new executions, expected " + newRuns + " after " + answer.status());
                        }
                        String seen = name + ": " + answer.status() + " " + (answer.status() >= 400 ? answer.code() : "") + " blocked=" + blocked.get() + " ran=" + done.get();
                        if (!done.get()) {
                            failures.add(name + ": the withdrawal did not start");
                        }
                        if (blocked.get() != phase.equals("late")) {
                            failures.add(name + ": " + (early || middle ? "a withdrawal before the lock waited" : "a withdrawal behind the lock did not wait") + " " + seen);
                        }
                        boolean check = path.endsWith("check");
                        int expected = middle ? 503 : early ? (check ? 200 : 404) : (path.endsWith("start") ? 202 : 200);
                        if (answer.status() != expected) {
                            failures.add(name + ": expected " + expected + " but " + seen);
                        }
                        if (middle) {
                            // The status route of a run answers ai.db_busy, every other route of the assistance assist.busy.
                            String code = path.endsWith("check") ? "ai.db_busy" : "assist.busy";
                            if (!code.equals(answer.code())) {
                                failures.add(name + ": the retryable refusal names " + answer.code() + " instead of " + code);
                            }
                        }
                        if (early && !check) {
                            String code = path.startsWith("wiki") ? "wiki.page_not_found" : "requirement.not_found";
                            if (answer.status() == 404 && !code.equals(answer.code())) {
                                failures.add(name + ": the refusal names " + answer.code() + " instead of " + code);
                            }
                        }
                        if (!early && !middle && answer.status() == 200 && !path.endsWith("start")) {
                            // TASK-158, F2.2: the late check, take over and result are the concrete content of their one state, the very
                            // content the same call gives when nothing is withdrawn (the proposed title, the revised section), not only something.
                            try {
                                String expectedContent = concrete(path, undisturbed.json());
                                if (!expectedContent.equals(concrete(path, answer.json()))) {
                                    failures.add(name + ": the content of its one state differs from the undisturbed answer: " + answer.body() + " against " + undisturbed.body());
                                }
                                // The undisturbed answer comes from the same code, so a wrong content would equal itself: the late content is
                                // also compared with the text the model was asked for, written down here and nowhere in the code under test.
                                String wrong = knownContent(path, answer.json());
                                if (wrong != null) {
                                    failures.add(name + ": the late content is not the one of the answer of the model: " + wrong + " in " + answer.body());
                                }
                            } catch (IllegalStateException missing) {
                                failures.add(name + ": " + missing.getMessage());
                            }
                        }
                        if (check && !middle && answer.status() == 200) {
                            boolean shown = answer.json().get("invalid").isNull() && !answer.json().get("content").isNull();
                            boolean reason = !answer.json().get("invalid").isNull() && answer.json().get("content").isNull()
                                && "ai.rights_changed".equals(answer.json().get("invalid").asString());
                            if (early ? !reason : !shown) {
                                failures.add(name + ": " + (early ? "only the reason, no content" : "the content of its one state") + " expected: " + answer.body());
                            }
                        }
                        Response next = call.get();
                        boolean refusedRecord = check && next.status() == 200 && !next.json().get("invalid").isNull() && next.json().get("content").isNull();
                        int door = kind.equals("group") ? 404 : 401;
                        if (!(check && kind.equals("group") ? refusedRecord : next.status() == door)) {
                            failures.add(name + ": the next call is not refused: " + next.status() + " " + next.body());
                        }
                    } finally {
                        other.shutdownNow();
                    }
                }
            }
        }
        assertEquals(54, cases);
        assertEquals(List.of(), failures);
    }

    /**
     * What the answer of the model of this test says, as every late answer that carries content must show it (TASK-158, F2.2; separate
     * review C4): the finding of the review as the check of the run and the take over show it (kind and proposed text, field
     * {@code title}), the revised text and note of the wiki as the check shows them, the original and the revised section of the wiki
     * result on their own sides. The result is null when the content is the expected one, else the difference.
     */
    private static String knownContent(String path, JsonNode body) {
        if (path.equals("review takeover")) {
            JsonNode findings = body.path("content").path("findings");
            if (!"title".equals(body.path("field").asString())) {
                return "field " + body.path("field");
            }
            if (!findings.isArray() || findings.size() != 1 || !"innerhalb von 5 Minuten".equals(findings.get(0).path("suggestion").asString())) {
                return "findings " + findings;
            }
            return null;
        }
        if (path.equals("review check")) {
            // The check of the run shows the answer of the model as it was stored: one finding with the proposed text.
            JsonNode findings = body.path("content").path("findings");
            if (!findings.isArray() || findings.size() != 1 || !"innerhalb von 5 Minuten".equals(findings.get(0).path("suggestion").asString())
                    || !"not_measurable".equals(findings.get(0).path("kind").asString())) {
                return "findings " + findings;
            }
            return null;
        }
        if (path.equals("wiki check")) {
            JsonNode content = body.path("content");
            if (!content.path("text").asString().contains("Anfrage öffnen und prüfen") || !"gekürzt".equals(content.path("notes").path(0).asString())) {
                return "content " + content;
            }
            return null;
        }
        if (path.equals("wiki result")) {
            String original = body.path("original").toString();
            String revised = body.path("revised").toString();
            if (!original.contains("Erst die Anfrage öffnen") || original.contains("Anfrage öffnen und prüfen")) {
                return "original " + original;
            }
            if (!revised.contains("Anfrage öffnen und prüfen") || revised.contains("Erst die Anfrage öffnen")) {
                return "revised " + revised;
            }
            return null;
        }
        return null;
    }

    /**
     * The content a path answers with, as one text: what a late answer must equal when nothing was withdrawn (TASK-158, F2.2).
     * A part that is missing or null is no content and fails.
     */
    private static String concrete(String path, JsonNode body) {
        List<String> keys = switch (path) {
            case "review takeover" -> List.of("field", "content");
            case "wiki result" -> List.of("original", "revised", "document");
            default -> List.of("content");
        };
        StringBuilder text = new StringBuilder();
        for (String key : keys) {
            JsonNode part = body.get(key);
            if (part == null || part.isNull()) {
                throw new IllegalStateException(key + " is missing in " + body);
            }
            text.append(key).append('=').append(part).append('|');
        }
        return text.toString();
    }

    /**
     * TASK-157, F2; TASK-158, F2.1: the boundary of the configuration at the starts of the requirement review and the wiki revision,
     * the same matrix as at the ticket routes ({@link ConfigurationChanges}: five kinds of change at six positions, for both
     * routes, so 60 cases). The plan comes from the snapshot, and the record compares the configuration in a transaction of its
     * own; a change that commits right after any read of that comparison refuses the start with 409
     * {@code ai.configuration_changed}, no execution is left (the count of the executions of the object does not grow beyond the
     * record of the refusal), no suggestion exists and the model sees nothing. Only a change after the last read, the single
     * statement over the whole configuration, lets the start through (202), and the execution then ends as failed with the same
     * code before anything is sent, again without a suggestion. The span the claim covers is the one up to the check of the
     * worker; what commits later is no case of this test.
     */
    @Test
    void aConfigurationChangeDuringTheRecordRefusesADocumentStartAtItsBoundary() throws Exception {
        Map<String, java.util.function.Predicate<String>> positions = ConfigurationChanges.positions();
        Map<String, String> changes = ConfigurationChanges.changes();
        for (String route : List.of("review", "wiki")) {
            String useCase = route.equals("review") ? "requirement_review" : "wiki_revision";
            for (var position : positions.entrySet()) {
                boolean last = position.getKey().equals("vector");
                for (var change : changes.entrySet()) {
                    Setup setup = setup();
                    Response requirement = requirement(setup.editor(), setup);
                    Page page = page(setup);
                    MODEL.answer = route.equals("review") ? REVIEW : answer("## Ablauf\n\nAnfrage öffnen und prüfen, siehe [[LINK-1]].\n\n[[IMAGE-1]]\n");
                    MODEL.seen.clear();
                    UUID object = route.equals("review") ? UUID.fromString(requirement.json().get("id").asString()) : page.id();
                    String name = route + " after the read of " + position.getKey() + ": " + change.getKey();
                    java.util.concurrent.atomic.AtomicBoolean done = new java.util.concurrent.atomic.AtomicBoolean();
                    int runsBefore = jdbc.queryForObject("select count(*) from ai_run where object_id = ?", Integer.class, object);
                    HeldStatements.disturbEveryIn("read committed", position.getValue(), () -> {
                        if (done.compareAndSet(false, true)) {
                            assertTrue(jdbc.update(change.getValue().formatted(useCase)) > 0, name);
                        }
                    });
                    Response answer;
                    try {
                        answer = route.equals("review") ? review(setup.editor(), requirement, 1) : revise(setup.editor(), page, 2, 2, "shorter", null);
                    } finally {
                        HeldStatements.stopDisturbing();
                        // The model is set up once per installation: what this case switched off must not leak into the other tests.
                        jdbc.update("update ai_assignment set enabled = true where use_case = ?", useCase);
                    }
                    assertTrue(done.get(), "the change ran: " + name);
                    if (!last) {
                        assertEquals(409, answer.status(), name + " " + answer.body());
                        assertEquals("ai.configuration_changed", answer.code(), name + " " + answer.body());
                        assertTrue(MODEL.seen.isEmpty(), "the model saw nothing: " + name);
                        assertEquals(0, jdbc.queryForObject("select count(*) from ai_run where object_id = ? and state <> 'refused'", Integer.class,
                            object), "no execution: " + name);
                        // TASK-158, H4 of the separate review: the refusal leaves exactly one record, counted over all rows of the object.
                        assertEquals(runsBefore + 1, jdbc.queryForObject("select count(*) from ai_run where object_id = ?", Integer.class, object),
                            "exactly one record of the refusal: " + name);
                    } else {
                        assertEquals(202, answer.status(), name + " " + answer.body());
                        JsonNode result = finished(setup.editor(), runId(answer));
                        assertEquals("failed", result.get("state").asString(), name + " " + result);
                        assertEquals("ai.configuration_changed", result.get("code").asString(), name + " " + result);
                        assertTrue(MODEL.seen.isEmpty(), "the model saw nothing: " + name);
                        assertEquals(1, jdbc.queryForObject("select count(*) from ai_run where object_id = ? and state <> 'refused'", Integer.class,
                            object), "exactly the one failed execution: " + name);
                        assertEquals(runsBefore + 1, jdbc.queryForObject("select count(*) from ai_run where object_id = ?", Integer.class, object),
                            "one record in all: " + name);
                    }
                    assertEquals(0, jdbc.queryForObject("select count(*) from ai_suggestion s join ai_run r on r.id = s.run_id where r.object_id = ?",
                        Integer.class, object), "no suggestion: " + name);
                }
            }
        }
    }

    /**
     * TASK-148, F2: a save committed after the start read the requirement and before it could read the content of the revision.
     * The start reads version, current revision and content in one statement: it is held right after that statement, the save
     * commits, and the start goes on. It names the version it read and sends only the content of exactly that version; the
     * suggestion is then invalid because the requirement changed. Before the fix the start held after reading the requirement
     * alone and then read the saved title for the old version.
     */
    @Test
    void aSaveBetweenTheReadingsOfAStartNeverPairsTheNamedVersionWithNewerContent() throws Exception {
        Setup setup = setup();
        Response created = requirement(setup.editor(), setup);
        HeldStatements.arm(sql -> sql.contains("from requirement r") && sql.contains("r.id = ?") && !sql.contains("for update")
            && !sql.contains("for share"));
        java.util.concurrent.CompletableFuture<Response> start = java.util.concurrent.CompletableFuture.supplyAsync(() -> review(setup.editor(), created, 1));
        try {
            HeldStatements.awaitHeld();
            Response saved = setup.editor().send("PATCH", path(created), Map.of("title", "Kunden erhalten sofort eine Antwort"), created.etag());
            assertEquals(200, saved.status(), saved.body());
        } finally {
            HeldStatements.release();
        }
        Response started = start.get(20, TimeUnit.SECONDS);
        if (started.status() == 412) {
            assertEquals("requirement.version_conflict", started.code());
            return;
        }
        UUID run = runId(started);
        assertEquals(created.json().get("version").asLong(), started.json().get("version").asLong());
        assertEquals("succeeded", finished(setup.editor(), run).get("state").asString());
        String prompt = MODEL.lastPrompt();
        assertTrue(prompt.contains("Kunden erhalten zeitnah eine Antwort"), "the title of the named version");
        assertFalse(prompt.contains("sofort"), "nothing of the save after the named version");
        assertEquals("ai.source_changed", setup.editor().get("/api/v1/ai/runs/" + run).json().get("invalid").asString());
    }

    /**
     * TASK-149, F2, the other separation: the person names an older revision (1) while the requirement moves on. The start reads
     * the requirement and then the content of the named revision; a save and a further approved revision that commit between the
     * two readings change nothing of what is sent: the content is that of revision 1, bound to no version.
     */
    @Test
    void aNewerRevisionBetweenTheReadingsOfAStartNeverChangesTheContentOfTheNamedRevision() throws Exception {
        Setup setup = setup();
        Response created = requirement(setup.editor(), setup);
        Response second = approveAndOpenRevision2(setup, created);
        // The person who approves is set up before the start: a change of the rights in between is another case.
        Browser approver = member(setup, "requirement.read", "requirement.approve", "READ:*");
        HeldStatements.arm(sql -> sql.contains("from requirement r") && sql.contains("r.id = ?") && !sql.contains("for update")
            && !sql.contains("for share"));
        java.util.concurrent.CompletableFuture<Response> start = java.util.concurrent.CompletableFuture.supplyAsync(
            () -> reviewWith(setup.editor(), second, 1, null));
        try {
            HeldStatements.awaitHeld();
            Response saved = saveTitle(setup.editor(), created, "Kunden erhalten sofort eine Antwort");
            Response submitted = setup.editor().send("POST", path(created) + "/submit", null, saved.etag());
            assertEquals(200, submitted.status(), submitted.body());
            assertEquals(200, approver.send("POST", path(created) + "/approve", Map.of("revision", 2), submitted.etag()).status());
            assertEquals(3, saveTitle(setup.editor(), created, "Kunden erhalten bald eine Antwort").json().get("revision").asInt());
        } finally {
            HeldStatements.release();
        }
        Response started = start.get(20, TimeUnit.SECONDS);
        assertEquals(202, started.status(), started.body());
        assertTrue(started.json().get("version").isNull(), "an older revision is bound to no version");
        assertEquals(1, started.json().get("revision").asInt());
        UUID run = runId(started);
        assertEquals("succeeded", finished(setup.editor(), run).get("state").asString());
        String prompt = MODEL.lastPrompt();
        assertTrue(prompt.contains("Kunden erhalten zeitnah eine Antwort"), "the title of revision 1");
        assertFalse(prompt.contains("sofort") || prompt.contains("bald") || prompt.contains("schnell"), "nothing of a later revision");
    }

    /**
     * TASK-148, F2: the same for the wiki revision. The number of the draft revision and its content come from one statement; a
     * save of the draft committed right after it leaves the start at the revision it named with exactly its content.
     */
    @Test
    void aSaveOfTheDraftBetweenTheReadingsOfAStartNeverPairsTheBaseRevisionWithNewerContent() throws Exception {
        Setup setup = setup();
        Page page = page(setup);
        MODEL.echo = true;
        HeldStatements.arm(sql -> sql.contains("from wiki_variant v"));
        java.util.concurrent.CompletableFuture<Response> start = java.util.concurrent.CompletableFuture.supplyAsync(() -> revise(setup.editor(), page, 2, 1,
            "shorter", null));
        try {
            HeldStatements.awaitHeld();
            saveDraft(setup.editor(), page, document("Eine andere Einleitung.", page.target(), page.image(), "Schluss"));
        } finally {
            HeldStatements.release();
        }
        Response started = start.get(20, TimeUnit.SECONDS);
        if (started.status() == 412) {
            assertEquals("wiki.version_conflict", started.code());
            return;
        }
        UUID run = runId(started);
        assertEquals(2, started.json().get("revision").asInt());
        finished(setup.editor(), run);
        String prompt = MODEL.lastPrompt();
        assertTrue(prompt.contains("sehr lange und ausführliche Einleitung"), "the content of revision 2");
        assertFalse(prompt.contains("Eine andere Einleitung"), "nothing of revision 3");
    }

    /**
     * TASK-149, F2, class: a lock wait, a deadlock or a serialization failure of the moment while a suggestion of the requirement
     * review or of the wiki revision is checked is no statement about its sources. The reading answers 503 {@code ai.db_busy} and
     * the suggestion stays valid for the next reading. A failure of another kind (an internal error of the database) is a technical
     * error since TASK-150 (F3): 500, and the suggestion stays valid as well. The ticket runs have the same test in
     * {@code AssistApiTest}.
     */
    @Test
    void aLockConflictWhileASuggestionOfADocumentIsCheckedAnswers503AndNeverReadsItAsAChangedSource() throws Exception {
        Setup setup = setup();
        Response created = requirement(setup.editor(), setup);
        UUID reviewRun = runId(review(setup.editor(), created, 1));
        assertEquals("succeeded", finished(setup.editor(), reviewRun).get("state").asString());
        Page page = page(setup);
        MODEL.echo = true;
        try {
            UUID revisionRun = runId(revise(setup.editor(), page, 2, 1, "shorter", null));
            assertEquals("succeeded", finished(setup.editor(), revisionRun).get("state").asString());
            record Check(String name, UUID run, String route, java.util.function.Predicate<String> read) {
            }
            String requirementId = created.json().get("id").asString();
            for (Check check : List.of(
                new Check("requirement", reviewRun, "/api/v1/requirements/" + requirementId + "/ai/review/" + reviewRun + "?field=title",
                    sql -> sql.contains("from requirement r") && sql.contains("r.id = ?") && !sql.contains("for update") && !sql.contains("for share")),
                new Check("wiki", revisionRun, "/api/v1/wiki/pages/" + page.id() + "/ai/revision/" + revisionRun, sql -> sql.contains("from wiki_variant v")))) {
                for (String state : List.of("55P03", "40P01", "40001")) {
                    HeldStatements.failNext(check.read(), state);
                    Response busy = setup.editor().get("/api/v1/ai/runs/" + check.run());
                    assertTrue(HeldStatements.failed(), check.name() + " " + state + ": the failure was injected into the check");
                    assertEquals(503, busy.status(), check.name() + " " + state + " " + busy.body());
                    assertEquals("ai.db_busy", busy.code());
                    assertTrue(setup.editor().get("/api/v1/ai/runs/" + check.run()).json().get("invalid").isNull(),
                        check.name() + " " + state + ": still valid");
                }
                // TASK-150, F3: a technical failure of another kind is a technical error (500) and never a changed source.
                HeldStatements.failNext(check.read(), "XX000");
                Response other = setup.editor().get("/api/v1/ai/runs/" + check.run());
                assertTrue(HeldStatements.failed(), check.name());
                assertEquals(500, other.status(), check.name() + " " + other.body());
                assertTrue(setup.editor().get("/api/v1/ai/runs/" + check.run()).json().get("invalid").isNull(),
                    "the suggestion stays valid after a technical error: " + check.name());
                // The same at the take over of the requirement and the result of the wiki revision, which read the suggestion
                // through the same check and then the sources of their own.
                for (String state : List.of("55P03", "40P01", "40001", "XX000")) {
                    HeldStatements.failNext(check.read(), state);
                    Response failed = setup.editor().get(check.route());
                    assertTrue(HeldStatements.failed(), check.name() + " route " + state);
                    assertEquals(state.equals("XX000") ? 500 : 503, failed.status(), check.name() + " route " + state + " " + failed.body());
                    Response again = setup.editor().get(check.route());
                    assertEquals(200, again.status(), check.name() + " route after " + state + ": " + again.body());
                    assertTrue(setup.editor().get("/api/v1/ai/runs/" + check.run()).json().get("invalid").isNull(),
                        check.name() + " route " + state + ": still valid");
                }
            }
        } finally {
            MODEL.echo = false;
        }
    }

    /**
     * TASK-150, F3, the stored references of requirement review and wiki revision: a record that cannot be read is a technical error
     * (500) at the run route, never a changed source, and the suggestion is valid again once the record is whole.
     */
    @Test
    void storedReferencesOfADocumentThatCannotBeReadAreATechnicalError() throws Exception {
        Setup setup = setup();
        Response created = requirement(setup.editor(), setup);
        UUID reviewRun = runId(review(setup.editor(), created, 1));
        assertEquals("succeeded", finished(setup.editor(), reviewRun).get("state").asString());
        Page page = page(setup);
        MODEL.echo = true;
        try {
            UUID revisionRun = runId(revise(setup.editor(), page, 2, 1, "shorter", null));
            assertEquals("succeeded", finished(setup.editor(), revisionRun).get("state").asString());
            // TASK-155, F3: a revision of the whole version has an explicit null section and heading; both must stay in the record.
            UUID wholeRun = runId(revise(setup.editor(), page, 2, null, "shorter", null));
            assertEquals("succeeded", finished(setup.editor(), wholeRun).get("state").asString());
            Map<UUID, List<String>> perKey = Map.of(
                wholeRun, List.of("remove:section", "remove:heading", "'{references,heading}', '\"x\"'", "'{references,section}', '1'",
                    "'{references,heading}', '5'", "'{references,fingerprint}', 'null'",
                    // TASK-157, F3: every key of the record set to an explicit null, none of them is an older revision.
                    "'{references,purpose}', 'null'", "'{references,language}', 'null'", "'{references,placeholders}', 'null'"),
                // TASK-153, F3: every kind of break of a stored value: a type, a range, a form; a revision that is a whole number
                // but does not exist is an unexpected answer of the port and technical too, never a changed source.
                reviewRun, List.of("'{references,purpose}', '\"other\"'", "'{references,purpose}', 'null'", "'{references,revision}', 'null'",
                    "'{references,revision}', '\"1\"'", "'{references,digest}', 'null'",
                    "'{references,revision}', '0'", "'{references,revision}', '-1'", "'{references,revision}', '1.5'", "'{references,revision}', '3000000000'",
                    "'{references,revision}', '999'", "'{references,language}', '\"fr\"'", "'{references,language}', 'null'",
                    "'{references,digest}', '\"abc\"'", "'{references,digest}', '\"%s\"'".formatted("A".repeat(64)),
                    "'{references,version}', '\"1\"'", "'{references,version}', '-1'",
                    // TASK-157, F3: an explicit null names an older revision; this one is the current revision, so the null is a
                    // broken record at the run route and at the take over alike (never valid at one and 409 at the other).
                    "'{references,version}', 'null'",
                    // TASK-155, F3: every key of the record is written by the start; a missing one is broken, only `version` may be
                    // an explicit null (an older revision), so removing it is no older revision.
                    "remove:purpose", "remove:revision", "remove:version", "remove:language", "remove:digest", "'{references,extra}', 'true'"),
                revisionRun, List.of("'{references,purpose}', '\"other\"'", "'{references,purpose}', 'null'", "'{references,fingerprint}', '7'", "'{references,fingerprint}', '\"\"'",
                    "'{references,fingerprint}', '\"%s\"'".formatted("g".repeat(64)), "'{references,language}', '\"fr\"'", "'{references,language}', 'null'",
                    "'{references,section}', '0'", "'{references,section}', '\"1\"'", "'{references,section}', '1.5'", "'{references,heading}', '5'",
                    "'{references,placeholders}', '\"x\"'",
                    // TASK-155, F3: no key is optional; `section` and `heading` are null together for a whole version and both set
                    // for a section, so a missing `section` is no whole version, and either one alone is broken.
                    "remove:purpose", "remove:language", "remove:section", "remove:heading", "remove:fingerprint", "remove:placeholders",
                    "'{references,extra}', 'true'", "'{references,heading}', 'null'", "'{references,section}', 'null'"));
            // TASK-159, F1: the same loops with every state of the whole record, which the per key breaks above never reach: the key
            // `references` missing, set to a value of every JSON type, or the whole `sources` value that is no object. Nothing of the
            // record is left there, and it is a broken record like any other: the take over and the result answer 500 in every
            // invalidation, not the reason of the invalidation (which the readers gave for a record they took for nothing stored).
            Map<UUID, List<String>> broken = new LinkedHashMap<>();
            perKey.forEach((run, changes) -> {
                List<String> all = new ArrayList<>(changes);
                all.addAll(StoredReferencesSql.WHOLE_STATES);
                broken.put(run, List.copyOf(all));
            });
            for (var entry : broken.entrySet()) {
                UUID run = entry.getKey();
                String whole = jdbc.queryForObject("select sources::text from ai_suggestion where run_id = ?", String.class, run);
                for (String change : entry.getValue()) {
                    jdbc.update("update ai_suggestion set sources = " + StoredReferencesSql.change(change) + " where run_id = ?", run);
                    Response read = setup.editor().get("/api/v1/ai/runs/" + run);
                    assertEquals(500, read.status(), change + " " + read.body());
                    // TASK-155, F3; TASK-157, F3; TASK-158, F3: the take over route of the review and the result route of the wiki
                    // read the same record and answer a broken one as the run route does, whatever the break is, also a revision that
                    // is a whole number but does not exist: the guard of the run is reached before the classification of revision and
                    // version, so it is the same technical error (500). A 412 for such a revision exists only where the guard is not
                    // reached (see the combined cases below).
                    if (run.equals(reviewRun)) {
                        Response taken = takeover(setup.editor(), current(setup.editor(), created), reviewRun, "title");
                        assertEquals(500, taken.status(), "take over " + change + " " + taken.body());
                    } else {
                        Response result = setup.editor().get("/api/v1/wiki/pages/" + page.id() + "/ai/revision/" + run);
                        assertEquals(500, result.status(), "result " + change + " " + result.body());
                    }
                    jdbc.update("update ai_suggestion set sources = ?::jsonb where run_id = ?", whole, run);
                    assertTrue(setup.editor().get("/api/v1/ai/runs/" + run).json().get("invalid").isNull(), change + ": whole again");
                }
            }
            // TASK-158, C1 (separate review): the same breaks with an invalidation decided before the guard of the run. The run route
            // answers 200 with that reason for every break, and the second route reads the record strictly: the take over of the
            // review and the result of the wiki answer 500 for every break, except a well formed stored revision above the current one at
            // the take over: the guard that makes it 500 at the run route is skipped here, so the take over classifies it (412). The
            // loop covers the wiki (whole version and section) and the review, for a changed configuration and a lost ai.use alike.
            jdbc.update("update ai_assignment set version = version + 1 where use_case in ('requirement_review', 'wiki_revision')");
            for (var entry : broken.entrySet()) {
                brokenAfterEarlierInvalidation(setup.editor(), created, page, entry.getKey(), entry.getKey().equals(reviewRun), entry.getValue(),
                    "ai.configuration_changed");
            }
            Browser without = member(setup);
            grant(without.id, setup.project(), "requirement.read", "requirement.edit", "wiki.read", "wiki.edit", "READ:*", "WRITE:title");
            UUID useRight = grant(without.id, setup.project(), "ai.use");
            MODEL.echo = false;
            MODEL.answer = REVIEW;
            UUID withoutReview = runId(review(without, current(without, created), 1));
            assertEquals("succeeded", finished(without, withoutReview).get("state").asString());
            MODEL.echo = true;
            UUID withoutSection = runId(revise(without, page, 2, 1, "shorter", null));
            assertEquals("succeeded", finished(without, withoutSection).get("state").asString());
            UUID withoutWhole = runId(revise(without, page, 2, null, "shorter", null));
            assertEquals("succeeded", finished(without, withoutWhole).get("state").asString());
            MODEL.echo = false;
            leave(without.id, useRight);
            brokenAfterEarlierInvalidation(without, created, page, withoutWhole, false, broken.get(wholeRun), "ai.rights_changed");
            brokenAfterEarlierInvalidation(without, created, page, withoutReview, true, broken.get(reviewRun), "ai.rights_changed");
            brokenAfterEarlierInvalidation(without, created, page, withoutSection, false, broken.get(revisionRun), "ai.rights_changed");
            // TASK-157, F3: the take over reads the record strictly whatever else made the suggestion invalid first. A review whose
            // version is an explicit null at the current revision AND whose configuration changed meanwhile is a broken record at
            // the take over (500), not an older revision (409): the run route answers its invalid reason, the take over the break.
            MODEL.echo = false;
            MODEL.answer = REVIEW;
            UUID changed = runId(review(setup.editor(), current(setup.editor(), created), 1));
            assertEquals("succeeded", finished(setup.editor(), changed).get("state").asString());
            jdbc.update("update ai_suggestion set sources = " + StoredReferencesSql.change("'{references,version}', 'null'") + " where run_id = ?", changed);
            jdbc.update("update ai_assignment set version = version + 1 where use_case = 'requirement_review'");
            JsonNode invalid = setup.editor().get("/api/v1/ai/runs/" + changed).json();
            assertEquals("ai.configuration_changed", invalid.get("invalid").asString(), invalid.toString());
            Response taken = takeover(setup.editor(), current(setup.editor(), created), changed, "title");
            assertEquals(500, taken.status(), "take over of a null version at the current revision after a configuration change " + taken.body());
            // The same holds for every other invalidation that is decided before the guard (review H1): a person who lost ai.use but
            // still reads and edits the requirement gets the reason at the run route and the break at the take over.
            Browser lost = member(setup);
            grant(lost.id, setup.project(), "requirement.read", "requirement.edit", "READ:*", "WRITE:title");
            UUID aiRight = grant(lost.id, setup.project(), "ai.use");
            UUID lostRun = runId(review(lost, current(lost, created), 1));
            assertEquals("succeeded", finished(lost, lostRun).get("state").asString());
            jdbc.update("update ai_suggestion set sources = " + StoredReferencesSql.change("'{references,version}', 'null'") + " where run_id = ?", lostRun);
            leave(lost.id, aiRight);
            JsonNode withdrawn = lost.get("/api/v1/ai/runs/" + lostRun).json();
            assertEquals("ai.rights_changed", withdrawn.get("invalid").asString(), withdrawn.toString());
            Response brokenAfterRights = takeover(lost, current(lost, created), lostRun, "title");
            assertEquals(500, brokenAfterRights.status(), "take over of a null version at the current revision after the right was withdrawn " + brokenAfterRights.body());
            // TASK-158, F3: a stored revision above the current one is no older revision (revisions only grow) and is named apart.
            // Where the guard of the run is reached it is a broken record, 500 at the run route and at the take over (the loop above).
            // Where an earlier invalidation skips the guard (configuration changed, ai.use lost) the run route answers 200 with that
            // reason, and the take over classifies revision and version first: the stored version of a valid record does not match
            // the requirement at a revision that does not exist, so 412 requirement.version_conflict.
            MODEL.answer = REVIEW;
            UUID high = runId(review(setup.editor(), current(setup.editor(), created), 1));
            assertEquals("succeeded", finished(setup.editor(), high).get("state").asString());
            jdbc.update("update ai_suggestion set sources = " + StoredReferencesSql.change("'{references,revision}', '999'") + " where run_id = ?", high);
            assertEquals(500, setup.editor().get("/api/v1/ai/runs/" + high).status(), "run route, guard reached");
            assertEquals(500, takeover(setup.editor(), current(setup.editor(), created), high, "title").status(), "take over, guard reached");
            jdbc.update("update ai_assignment set version = version + 1 where use_case = 'requirement_review'");
            JsonNode skipped = setup.editor().get("/api/v1/ai/runs/" + high).json();
            assertEquals("ai.configuration_changed", skipped.get("invalid").asString(), "run route, guard skipped " + skipped);
            Response classified = takeover(setup.editor(), current(setup.editor(), created), high, "title");
            assertEquals(412, classified.status(), "take over, guard skipped " + classified.body());
            assertEquals("requirement.version_conflict", classified.code(), classified.body());
            UUID aiRightAgain = grant(lost.id, setup.project(), "ai.use");
            UUID highLost = runId(review(lost, current(lost, created), 1));
            assertEquals("succeeded", finished(lost, highLost).get("state").asString());
            jdbc.update("update ai_suggestion set sources = " + StoredReferencesSql.change("'{references,revision}', '999'") + " where run_id = ?", highLost);
            leave(lost.id, aiRightAgain);
            JsonNode skippedByRights = lost.get("/api/v1/ai/runs/" + highLost).json();
            assertEquals("ai.rights_changed", skippedByRights.get("invalid").asString(), "run route, ai.use lost " + skippedByRights);
            Response classifiedByRights = takeover(lost, current(lost, created), highLost, "title");
            assertEquals(412, classifiedByRights.status(), "take over, ai.use lost " + classifiedByRights.body());
            assertEquals("requirement.version_conflict", classifiedByRights.code(), classifiedByRights.body());
        } finally {
            MODEL.echo = false;
        }
    }

    /**
     * TASK-159, F1: a suggestion that is gone is no record without references. An execution whose suggestion expired answers
     * {@code ai.suggestion_expired} at the run route (200 with the reason) and at the take over and the result of the wiki (409),
     * whether the clean up deleted the row or not, and whatever else is wrong with the row: a record whose whole content is broken
     * but which expired by the clock is read as gone before anything of it is read, with a changed configuration too. The four states
     * run for the review, the revision of a section and the revision of the whole version.
     */
    @Test
    void aSuggestionThatIsGoneAnswersExpiredWhateverElseIsWrongWithItsRecord() throws Exception {
        Setup setup = setup();
        Response created = requirement(setup.editor(), setup);
        UUID review = runId(review(setup.editor(), created, 1));
        assertEquals("succeeded", finished(setup.editor(), review).get("state").asString());
        Page page = page(setup);
        MODEL.echo = true;
        try {
            UUID section = runId(revise(setup.editor(), page, 2, 1, "shorter", null));
            assertEquals("succeeded", finished(setup.editor(), section).get("state").asString());
            UUID whole = runId(revise(setup.editor(), page, 2, null, "shorter", null));
            assertEquals("succeeded", finished(setup.editor(), whole).get("state").asString());
            List<UUID> runs = List.of(review, section, whole);
            for (UUID run : runs) {
                suggestions.put(run, jdbc.queryForMap("select * from ai_suggestion where run_id = ?", run));
            }
            CLOCK.reset();
            Map<String, java.util.function.Consumer<UUID>> states = new LinkedHashMap<>();
            states.put("the row is deleted", run -> jdbc.update("delete from ai_suggestion where run_id = ?", run));
            states.put("expired by the clock, record without references", run -> jdbc.update(
                "update ai_suggestion set sources = '{}'::jsonb, expires_at = ? where run_id = ?", java.sql.Timestamp.from(CLOCK.instant().minusSeconds(60)), run));
            states.put("expired by the clock, whole sources null", run -> jdbc.update(
                "update ai_suggestion set sources = 'null'::jsonb, expires_at = ? where run_id = ?", java.sql.Timestamp.from(CLOCK.instant().minusSeconds(60)), run));
            for (boolean changed : List.of(false, true)) {
                if (changed) {
                    jdbc.update("update ai_assignment set version = version + 1 where use_case in ('requirement_review', 'wiki_revision')");
                }
                for (var state : states.entrySet()) {
                    for (UUID run : runs) {
                        state.getValue().accept(run);
                        String name = state.getKey() + (changed ? ", configuration changed" : "") + ", " + (run.equals(review) ? "review"
                            : run.equals(section) ? "section" : "whole version");
                        Response read = setup.editor().get("/api/v1/ai/runs/" + run);
                        assertEquals(200, read.status(), name + " run route " + read.body());
                        assertEquals("ai.suggestion_expired", read.json().get("invalid").asString(), name + " run route");
                        assertTrue(read.json().get("content").isNull(), name + " run route: no content");
                        Response second = run.equals(review) ? takeover(setup.editor(), current(setup.editor(), created), run, "title")
                            : setup.editor().get("/api/v1/wiki/pages/" + page.id() + "/ai/revision/" + run);
                        assertEquals(409, second.status(), name + " second route " + second.body());
                        assertEquals("ai.suggestion_expired", second.code(), name + " second route " + second.body());
                        restoreSuggestion(run);
                    }
                }
            }
        } finally {
            MODEL.echo = false;
        }
    }

    /**
     * TASK-159, H4 of the separate review: where the technical error of a record that cannot be read stands in the order of the
     * checks of the take over of the requirement and the result of the wiki, proven with every case of the shared catalog. The
     * record of the run is broken right before the request (the whole key {@code references} missing). The checks that stand before
     * it keep their answer (the field, the visibility of the object, the language, the run of another person, a run that did not
     * finish), and so does an expired suggestion, which reads as gone before the record is read; every other case, whatever
     * revision, version, right, page state or field rule it names, is the technical error (500), also where the catalog expects
     * the reason of an invalidation or a rule. Where nothing invalidated the suggestion earlier, a run of another requirement or
     * another language version is a 500 too (the record is read while the run is read, before it is compared with the object);
     * where a changed configuration skipped that reading, the 404 of the comparison comes first.
     */
    @Test
    void aBrokenRecordStandsAtItsPositionInTheChecksOfBothRoutes() throws InterruptedException {
        List<String> failures = new ArrayList<>();
        int atItsPosition = 0;
        int before = 0;
        int gone = 0;
        // Two orders. Where nothing invalidated the suggestion earlier, the guard of the run reads the record while the run is read
        // (RunService.load): after the field, the view of the object, the language and page of the wiki and the run of the person,
        // and before the comparison of the run with the object and the language version, which therefore answers 500 and not 404 for
        // a run of another requirement or another language version. Where a changed configuration skipped the guard, the route
        // compares the run with the object first (404) and reads the record after it and after the 409 of a run that did not finish.
        for (boolean guardSkipped : List.of(false, true)) {
            java.util.Set<String> beforeRequirement = new java.util.HashSet<>(List.of("unknown_field", "read_lost_and_unknown_field", "read_lost",
                "run_of_another_person", "running", "failed"));
            java.util.Set<String> beforeWiki = new java.util.HashSet<>(List.of("unknown_language", "run_of_another_person", "running", "failed",
                "all_wiki_rights_lost", "edit_lost_unpublished", "archived_without_publish"));
            if (guardSkipped) {
                beforeRequirement.add("run_of_another_requirement");
                beforeWiki.add("other_language");
            }
            for (String route : List.of("requirement", "wiki")) {
                java.util.Set<String> early = route.equals("requirement") ? beforeRequirement : beforeWiki;
                for (JsonNode expected : catalog().get("takeover").get(route)) {
                    String name = expected.get("case").asString();
                    for (String state : rowStates(name)) {
                        reset();
                        rows = state;
                        breakWith = "whole:remove";
                        configurationChanges = guardSkipped;
                        try {
                            Response answer = route.equals("requirement") ? requirementTakeover(name) : wikiResult(name);
                            String label = route + " " + name + " (" + state + (guardSkipped ? ", configuration changed" : "") + ")";
                            if (name.startsWith("expired") || early.contains(name)) {
                                String disagreement = disagreement(label, expected, answer);
                                if (disagreement != null) {
                                    failures.add(disagreement);
                                }
                                if (name.startsWith("expired")) {
                                    gone++;
                                } else {
                                    before++;
                                }
                            } else {
                                if (answer.status() != 500) {
                                    failures.add(label + ": " + answer.status() + " " + answer.body() + " instead of the technical error");
                                }
                                atItsPosition++;
                            }
                        } finally {
                            MODEL.gate.countDown();
                            rows = "kept";
                            breakWith = null;
                            configurationChanges = false;
                        }
                    }
                }
            }
        }
        assertEquals(List.of(), failures);
        // Guard reached: 18 + 13 cases at the position, 6 + 7 before it; guard skipped: 17 + 12 and 7 + 8; 6 + 4 expired cases in
        // two row states each, in both orders.
        assertEquals(31 + 29, atItsPosition);
        assertEquals(13 + 15, before);
        assertEquals(40, gone);
    }

    /**
     * TASK-160, H1: a run that did not succeed answers its own reason only at the object it belongs to. At another requirement,
     * another page or another language version it is 404 {@code ai.run_not_found} in every state, also with a record that cannot be
     * read: such a run never reads its references, and the object comparison comes before the state.
     */
    @Test
    void aRunOfAnotherObjectAnswersNotFoundInEveryStateAlsoWithABrokenRecord() throws Exception {
        Setup setup = setup();
        Response created = requirement(setup.editor(), setup);
        Response another = requirement(setup.editor(), setup);
        UUID review = runId(review(setup.editor(), created, 1));
        assertEquals("succeeded", finished(setup.editor(), review).get("state").asString());
        Page page = page(setup);
        Page otherPage = new Page(page.target(), page.target(), page.image());
        MODEL.echo = true;
        try {
            UUID section = runId(revise(setup.editor(), page, 2, 1, "shorter", null));
            assertEquals("succeeded", finished(setup.editor(), section).get("state").asString());
            // the run of the whole version of a page goes through the same route as the run of a section (separate review H2)
            UUID whole = runId(revise(setup.editor(), page, 2, null, "shorter", null));
            assertEquals("succeeded", finished(setup.editor(), whole).get("state").asString());
            Response english = setup.editor().send("POST", "/api/v1/wiki/pages/" + page.id() + "/languages", Map.of("language", "en"), null);
            assertEquals(201, english.status(), english.body());
            List<Object[]> states = List.of(new Object[] { "failed", "ai.invalid_output" }, new Object[] { "failed", "ai.provider_unavailable" },
                new Object[] { "refused", "ai.limit_reached" }, new Object[] { "cancelled", null }, new Object[] { "running", null },
                new Object[] { "queued", null });
            for (UUID run : List.of(review, section, whole)) {
                String kind = run.equals(review) ? "review" : run.equals(section) ? "section" : "whole version";
                String sources = jdbc.queryForObject("select sources::text from ai_suggestion where run_id = ?", String.class, run);
                for (String change : List.of("whole:remove", "'{references,purpose}', 'null'")) {
                    jdbc.update("update ai_suggestion set sources = " + StoredReferencesSql.change(change) + " where run_id = ?", run);
                    for (Object[] state : states) {
                        jdbc.update("update ai_run set state = ?, code = ?, finished_at = case when ? in ('queued', 'running') then null else now() end where id = ?",
                            state[0], state[1], state[0], run);
                        String name = kind + " " + state[0] + " " + state[1] + " " + change;
                        if (run.equals(review)) {
                            Response foreign = takeover(setup.editor(), current(setup.editor(), another), run, "title");
                            assertEquals(404, foreign.status(), name + " " + foreign.body());
                            assertEquals("ai.run_not_found", foreign.code(), name + " " + foreign.body());
                        } else {
                            assertEquals("404 ai.run_not_found", outcome(setup.editor(), otherPage, run, "de"), name + " another page");
                            assertEquals("404 ai.run_not_found", outcome(setup.editor(), page, run, "en"), name + " another language version");
                        }
                    }
                    jdbc.update("update ai_run set state = 'succeeded', code = null, finished_at = now() where id = ?", run);
                    // An expired suggestion of a run of another object is 404 too, before the expiry is told.
                    java.sql.Timestamp expires = jdbc.queryForObject("select expires_at from ai_suggestion where run_id = ?", java.sql.Timestamp.class, run);
                    CLOCK.reset();
                    jdbc.update("update ai_suggestion set expires_at = ? where run_id = ?", java.sql.Timestamp.from(CLOCK.instant().minusSeconds(60)), run);
                    String expired = kind + " expired " + change;
                    if (run.equals(review)) {
                        Response foreign = takeover(setup.editor(), current(setup.editor(), another), run, "title");
                        assertEquals(404, foreign.status(), expired + " " + foreign.body());
                        assertEquals("ai.run_not_found", foreign.code(), expired + " " + foreign.body());
                    } else {
                        assertEquals("404 ai.run_not_found", outcome(setup.editor(), otherPage, run, "de"), expired + " another page");
                        assertEquals("404 ai.run_not_found", outcome(setup.editor(), page, run, "en"), expired + " another language version");
                    }
                    jdbc.update("update ai_suggestion set expires_at = ? where run_id = ?", expires, run);
                    jdbc.update("update ai_suggestion set sources = ?::jsonb where run_id = ?", sources, run);
                }
            }
        } finally {
            MODEL.echo = false;
        }
    }

    /**
     * TASK-159, H4: a run that did not succeed answers its own 409 whatever its record looks like: the state is checked before the
     * record is read. The record of a run that succeeded is broken and the run is then turned into each of the states by SQL.
     */
    @Test
    void aRunThatDidNotSucceedAnswersItsOwnReasonBeforeABrokenRecord() throws Exception {
        Setup setup = setup();
        Response created = requirement(setup.editor(), setup);
        UUID review = runId(review(setup.editor(), created, 1));
        assertEquals("succeeded", finished(setup.editor(), review).get("state").asString());
        Page page = page(setup);
        MODEL.echo = true;
        try {
            UUID section = runId(revise(setup.editor(), page, 2, 1, "shorter", null));
            assertEquals("succeeded", finished(setup.editor(), section).get("state").asString());
            UUID whole = runId(revise(setup.editor(), page, 2, null, "shorter", null));
            assertEquals("succeeded", finished(setup.editor(), whole).get("state").asString());
            List<Object[]> states = List.of(new Object[] { "failed", "ai.invalid_output", "ai.invalid_output" },
                new Object[] { "failed", "ai.provider_unavailable", "ai.provider_unavailable" },
                new Object[] { "refused", "ai.limit_reached", "ai.limit_reached" }, new Object[] { "cancelled", null, "ai.cancelled" },
                new Object[] { "running", null, "assist.not_ready" }, new Object[] { "queued", null, "assist.not_ready" });
            for (UUID run : List.of(review, section, whole)) {
                String sources = jdbc.queryForObject("select sources::text from ai_suggestion where run_id = ?", String.class, run);
                for (String change : List.of("whole:remove", "'{references,purpose}', 'null'")) {
                    jdbc.update("update ai_suggestion set sources = " + StoredReferencesSql.change(change) + " where run_id = ?", run);
                    for (Object[] state : states) {
                        jdbc.update("update ai_run set state = ?, code = ?, finished_at = case when ? in ('queued', 'running') then null else now() end where id = ?",
                            state[0], state[1], state[0], run);
                        Response second = run.equals(review) ? takeover(setup.editor(), current(setup.editor(), created), run, "title")
                            : setup.editor().get("/api/v1/wiki/pages/" + page.id() + "/ai/revision/" + run);
                        String name = (run.equals(review) ? "review" : run.equals(section) ? "section" : "whole version") + " " + state[0] + " " + change;
                        assertEquals(409, second.status(), name + " " + second.body());
                        assertEquals(state[2], second.code(), name + " " + second.body());
                    }
                    jdbc.update("update ai_run set state = 'succeeded', code = null, finished_at = now() where id = ?", run);
                    jdbc.update("update ai_suggestion set sources = ?::jsonb where run_id = ?", sources, run);
                }
            }
        } finally {
            MODEL.echo = false;
        }
    }

    /**
     * TASK-159, H5 of the separate review: an expired suggestion answers {@code ai.suggestion_expired} also for a person who lost
     * {@code ai.use} meanwhile (the run route as 200 with the reason, the take over and the result as 409), whether the row was
     * deleted or expired by the clock with a record that cannot be read.
     */
    @Test
    void anExpiredSuggestionAnswersExpiredAlsoWhenAiUseWasLost() throws Exception {
        Setup setup = setup();
        Response created = requirement(setup.editor(), setup);
        Page page = page(setup);
        Browser lost = member(setup);
        grant(lost.id, setup.project(), "requirement.read", "requirement.edit", "wiki.read", "wiki.edit", "READ:*", "WRITE:title");
        UUID aiRight = grant(lost.id, setup.project(), "ai.use");
        MODEL.answer = REVIEW;
        UUID review = runId(review(lost, current(lost, created), 1));
        assertEquals("succeeded", finished(lost, review).get("state").asString());
        MODEL.echo = true;
        try {
            UUID section = runId(revise(lost, page, 2, 1, "shorter", null));
            assertEquals("succeeded", finished(lost, section).get("state").asString());
            UUID whole = runId(revise(lost, page, 2, null, "shorter", null));
            assertEquals("succeeded", finished(lost, whole).get("state").asString());
            List<UUID> runs = List.of(review, section, whole);
            for (UUID run : runs) {
                suggestions.put(run, jdbc.queryForMap("select * from ai_suggestion where run_id = ?", run));
            }
            CLOCK.reset();
            leave(lost.id, aiRight);
            for (UUID run : runs) {
                JsonNode before = lost.get("/api/v1/ai/runs/" + run).json();
                assertEquals("ai.rights_changed", before.get("invalid").asString(), "the right is gone: " + before);
            }
            Map<String, java.util.function.Consumer<UUID>> states = new LinkedHashMap<>();
            states.put("the row is deleted", run -> jdbc.update("delete from ai_suggestion where run_id = ?", run));
            states.put("expired by the clock, record without references", run -> jdbc.update(
                "update ai_suggestion set sources = '{}'::jsonb, expires_at = ? where run_id = ?", java.sql.Timestamp.from(CLOCK.instant().minusSeconds(60)), run));
            states.put("expired by the clock, whole sources null", run -> jdbc.update(
                "update ai_suggestion set sources = 'null'::jsonb, expires_at = ? where run_id = ?", java.sql.Timestamp.from(CLOCK.instant().minusSeconds(60)), run));
            for (var state : states.entrySet()) {
                for (UUID run : runs) {
                    state.getValue().accept(run);
                    String name = state.getKey() + ", ai.use lost, " + (run.equals(review) ? "review" : run.equals(section) ? "section" : "whole version");
                    Response read = lost.get("/api/v1/ai/runs/" + run);
                    assertEquals(200, read.status(), name + " run route " + read.body());
                    assertEquals("ai.suggestion_expired", read.json().get("invalid").asString(), name + " run route");
                    Response second = run.equals(review) ? takeover(lost, current(lost, created), run, "title")
                        : lost.get("/api/v1/wiki/pages/" + page.id() + "/ai/revision/" + run);
                    assertEquals(409, second.status(), name + " second route " + second.body());
                    assertEquals("ai.suggestion_expired", second.code(), name + " second route " + second.body());
                    restoreSuggestion(run);
                }
            }
        } finally {
            MODEL.echo = false;
        }
    }

    /**
     * TASK-158, C1: every break of the stored references of a run whose suggestion an earlier invalidation (changed configuration, lost
     * {@code ai.use}) already marked invalid. The run route skips its guard and answers 200 with that reason; the take over of the
     * review and the result of the wiki read the record strictly and answer 500, only a well formed revision above the current
     * one is a 412 at the take over, because the guard that refuses it as a broken record is skipped. The suggestion is the same as before once the record is whole again.
     */
    private void brokenAfterEarlierInvalidation(Browser who, Response created, Page page, UUID run, boolean review, List<String> changes, String reason) {
        String whole = jdbc.queryForObject("select sources::text from ai_suggestion where run_id = ?", String.class, run);
        for (String change : changes) {
            jdbc.update("update ai_suggestion set sources = " + StoredReferencesSql.change(change) + " where run_id = ?", run);
            Response read = who.get("/api/v1/ai/runs/" + run);
            assertEquals(200, read.status(), reason + " run route " + change + " " + read.body());
            assertEquals(reason, read.json().get("invalid").asString(), reason + " run route " + change + " " + read.body());
            Response second = review ? takeover(who, current(who, created), run, "title")
                : who.get("/api/v1/wiki/pages/" + page.id() + "/ai/revision/" + run);
            boolean above = review && change.equals("'{references,revision}', '999'");
            assertEquals(above ? 412 : 500, second.status(), reason + " second route " + change + " " + second.body());
            if (above) {
                assertEquals("requirement.version_conflict", second.code(), second.body());
            }
            jdbc.update("update ai_suggestion set sources = ?::jsonb where run_id = ?", whole, run);
            assertEquals(reason, who.get("/api/v1/ai/runs/" + run).json().get("invalid").asString(), reason + " " + change + ": whole again");
        }
    }

    // ---------------------------------------------------------------- TASK-150, F4

    /**
     * TASK-150, F4: the answer at the expiry of a suggestion never depends on when the clean up runs. Each route reads the row of the
     * suggestion, is held right after that statement, the clock passes the expiry and the grace of the clean up, the clean up deletes
     * the row, and the route goes on: it answers expired like a route that ran after the clean up and like one that found the row
     * expired by its clock. Before the fix the clock was read before the row, and the held route handed out the content. A row
     * expired by less than the grace stays in the table and still answers expired.
     */
    @Test
    void theAnswerAtTheExpiryDoesNotDependOnWhenTheCleanUpRuns() throws Exception {
        Setup setup = setup();
        Response created = requirement(setup.editor(), setup);
        UUID review = runId(review(setup.editor(), created, 1));
        finished(setup.editor(), review);
        Page page = page(setup);
        MODEL.answer = answer("## Einleitung\n\nEine kurze Einleitung.\n");
        UUID revision = runId(revise(setup.editor(), page, 2, 1, "shorter", null));
        finished(setup.editor(), revision);
        for (UUID run : List.of(review, revision)) {
            suggestions.put(run, jdbc.queryForMap("select * from ai_suggestion where run_id = ?", run));
        }
        Map<String, java.util.function.Supplier<String>> routes = new LinkedHashMap<>();
        routes.put("run of the review", () -> {
            Response read = setup.editor().get("/api/v1/ai/runs/" + review);
            return read.status() + " " + (read.json().get("content").isNull() ? read.json().get("invalid").asString() : "content");
        });
        routes.put("take over of the requirement", () -> {
            Response read = takeover(setup.editor(), current(setup.editor(), created), review, "title");
            return read.status() + " " + (read.status() == 200 ? "content" : read.code());
        });
        routes.put("run of the wiki revision", () -> {
            Response read = setup.editor().get("/api/v1/ai/runs/" + revision);
            return read.status() + " " + (read.json().get("content").isNull() ? read.json().get("invalid").asString() : "content");
        });
        routes.put("result of the wiki revision", () -> {
            Response read = setup.editor().get("/api/v1/wiki/pages/" + page.id() + "/ai/revision/" + revision);
            return read.status() + " " + (read.status() == 200 ? "content" : read.code());
        });
        Map<String, String> expired = Map.of("run of the review", "200 ai.suggestion_expired", "take over of the requirement",
            "409 ai.suggestion_expired", "run of the wiki revision", "200 ai.suggestion_expired", "result of the wiki revision",
            "409 ai.suggestion_expired");
        for (var route : routes.entrySet()) {
            UUID run = route.getKey().contains("review") || route.getKey().contains("requirement") ? review : revision;
            CLOCK.reset();
            assertTrue(route.getValue().get().endsWith(" content"), route.getKey() + " before the expiry: " + route.getValue().get());
            // The suggestion expires 30 seconds from now.
            jdbc.update("update ai_suggestion set expires_at = ? where run_id = ?", java.sql.Timestamp.from(CLOCK.instant().plusSeconds(30)), run);
            // Order 1: the clean up runs after the route read the row.
            HeldStatements.arm(sql -> sql.contains("from ai_suggestion where run_id"));
            java.util.concurrent.CompletableFuture<String> held = java.util.concurrent.CompletableFuture.supplyAsync(route.getValue());
            try {
                HeldStatements.awaitHeld();
                CLOCK.advance(java.time.Duration.ofSeconds(120));
                runService.cleanUp();
                assertEquals(0, jdbc.queryForObject("select count(*) from ai_suggestion where run_id = ?", Integer.class, run),
                    "the clean up deleted the expired row while the route was held");
            } finally {
                HeldStatements.release();
            }
            assertEquals(expired.get(route.getKey()), held.get(20, TimeUnit.SECONDS), route.getKey() + ", clean up after the row was read");
            // Order 2: the clean up ran before the route.
            assertEquals(expired.get(route.getKey()), route.getValue().get(), route.getKey() + ", clean up before the route");
            // Restore the row for the next route from the stored run: put it back expiring in 30 seconds of the moved clock.
            restoreSuggestion(run);
            jdbc.update("update ai_suggestion set expires_at = ? where run_id = ?", java.sql.Timestamp.from(CLOCK.instant().plusSeconds(30)), run);
            assertTrue(route.getValue().get().endsWith(" content"), route.getKey() + " with the restored row");
            // Within the grace: expired by the clock, the clean up keeps the row, the answer is the same.
            CLOCK.advance(java.time.Duration.ofSeconds(31));
            runService.cleanUp();
            assertEquals(1, jdbc.queryForObject("select count(*) from ai_suggestion where run_id = ?", Integer.class, run),
                "a row expired by less than the grace stays");
            assertEquals(expired.get(route.getKey()), route.getValue().get(), route.getKey() + ", expired within the grace");
            restoreSuggestion(run);
        }
    }

    private final Map<UUID, Map<String, Object>> suggestions = new HashMap<>();

    /** Puts the suggestion row of the execution back as it was first seen (the clean up of the test deletes it). */
    private void restoreSuggestion(UUID run) {
        Map<String, Object> row = suggestions.get(run);
        jdbc.update("delete from ai_suggestion where run_id = ?", run);
        jdbc.update("insert into ai_suggestion (run_id, company_id, account_id, sources, content, created_at, expires_at) "
            + "values (?, ?, ?, ?::jsonb, ?::jsonb, ?, ?)", row.get("run_id"), row.get("company_id"), row.get("account_id"),
            row.get("sources").toString(), row.get("content").toString(), row.get("created_at"),
            java.sql.Timestamp.from(CLOCK.instant().plus(java.time.Duration.ofHours(1))));
    }

}
