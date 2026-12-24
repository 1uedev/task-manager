package taskmanager;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * The command {@code diagnostics} against a real database, exactly as {@code java -jar app.jar diagnostics} runs it (TASK-133,
 * DEC-163, O16): one JSON object on standard output with version, settings without secrets, the state and the newest error
 * identifiers, and nothing of the business content or a key.
 */
@ExtendWith(RestoresLogging.class)
class DiagnosticsCommandTest {
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final String LDAP_SECRET = "ldap-bind-secret-9f2c71d4";
    private static final String TRUST_SECRET = "trust-store-secret-5b8e03aa";
    private static final String MONITORING_SECRET = "monitoring-secret-0123456789-abcdefghijklmnop";
    private static final String MAIL_KEY = java.util.Base64.getEncoder().encodeToString(new byte[32]);
    private static final String TICKET_TEXT = "Vertraulicher Ticketinhalt Nummer 4711";
    private static final String MAILBOX_NAME = "Postfach Geheimname";
    private static final String QUERY_SECRET = "query-secret-77aa";

    @TempDir Path store;

    private record Result(int exitCode, String out, String err) {
    }

    private Result run(String[] args, String... settings) {
        PrintStream originalOut = System.out;
        PrintStream originalErr = System.err;
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ByteArrayOutputStream err = new ByteArrayOutputStream();
        System.setOut(new PrintStream(out, true, StandardCharsets.UTF_8));
        System.setErr(new PrintStream(err, true, StandardCharsets.UTF_8));
        try {
            int exit = TaskManagerApplication.runDiagnosticsCommand(args, settings);
            return new Result(exit, out.toString(StandardCharsets.UTF_8), err.toString(StandardCharsets.UTF_8));
        } finally {
            System.setOut(originalOut);
            System.setErr(originalErr);
        }
    }

    private String[] settings(String database, String... more) {
        List<String> all = new ArrayList<>(List.of("spring.datasource.url=" + database, "spring.datasource.username=" + TestDatabase.username(),
            "spring.datasource.password=" + TestDatabase.password(), "taskmanager.files.directory=" + store,
            "taskmanager.identity.ldap.bind-password=" + LDAP_SECRET, "taskmanager.identity.ldap.trust-store-password=" + TRUST_SECRET,
            "taskmanager.operations.monitoring-key=" + MONITORING_SECRET, "taskmanager.helpdesk.secret-key=" + MAIL_KEY,
            "taskmanager.git.secret-key=" + MAIL_KEY, "taskmanager.ai.secret-key=" + MAIL_KEY,
            "taskmanager.operations.version=1.2.3", "taskmanager.operations.revision=abc1234"));
        all.addAll(List.of(more));
        return all.toArray(String[]::new);
    }

    private static void update(String database, String... statements) throws SQLException {
        try (Connection connection = DriverManager.getConnection(database, TestDatabase.username(), TestDatabase.password());
             Statement statement = connection.createStatement()) {
            for (String sql : statements) {
                statement.executeUpdate(sql);
            }
        }
    }

    private static String value(String database, String sql) throws SQLException {
        try (Connection connection = DriverManager.getConnection(database, TestDatabase.username(), TestDatabase.password());
             Statement statement = connection.createStatement(); var rows = statement.executeQuery(sql)) {
            rows.next();
            return rows.getString(1);
        }
    }

    private String database() throws SQLException {
        String database = TestDatabase.createEmptyDatabase();
        PrintStream originalOut = System.out;
        System.setOut(new PrintStream(new ByteArrayOutputStream(), true, StandardCharsets.UTF_8));
        try {
            assertEquals(0, TaskManagerApplication.runAdminCommand(new String[] { "bootstrap-admin", "chef" },
                "spring.datasource.url=" + database, "spring.datasource.username=" + TestDatabase.username(),
                "spring.datasource.password=" + TestDatabase.password()));
        } finally {
            System.setOut(originalOut);
        }
        return database;
    }

    /** A failed job with a payload that holds business text, a failing mailbox with a label, and a customer. */
    private void businessContent(String database) throws SQLException {
        UUID company = UUID.fromString(value(database, "select id from platform_company limit 1"));
        UUID account = UUID.fromString(value(database, "select id from identity_account limit 1"));
        update(database,
            "insert into job (id, company_id, kind, payload, state, attempts, max_attempts, run_at, created_at, finished_at, error_code, error_reference) "
                + "values (gen_random_uuid(), '" + company + "', 'helpdesk.reply', jsonb_build_object('text', '" + TICKET_TEXT + "'), 'failed', 5, 5, "
                + "now(), now(), now(), 'job.timeout', '11111111-2222-4333-8444-555555555555')",
            "insert into helpdesk_mailbox (id, company_id, name, enabled, project_id, ticket_type, imap_host, imap_port, imap_security, username, folder, "
                + "max_bytes, error_code, error_at, version, created_at, created_by, updated_at, updated_by) values (gen_random_uuid(), '" + company + "', '"
                + MAILBOX_NAME + "', true, gen_random_uuid(), 'support', 'imap.example.invalid', 993, 'tls', 'eingang', 'INBOX', 41943040, "
                + "'helpdesk.imap_login_failed', now(), 1, now(), '" + account + "', now(), '" + account + "')");
    }

    @Test
    void thePackageIsOneJsonObjectWithVersionSettingsStateAndErrorsAndNothingElseOnStandardOutput() throws Exception {
        String database = database();
        businessContent(database);
        Result result = run(new String[] { "diagnostics" }, settings(database + (database.contains("?") ? "&" : "?") + "ApplicationName=diag"));
        assertEquals(0, result.exitCode(), result.err());
        JsonNode pack = JSON.readTree(result.out());
        assertEquals("1.2.3", pack.get("version").asString());
        assertEquals("abc1234", pack.get("revision").asString());
        assertNotNull(pack.get("generatedAt").asString());

        JsonNode configuration = pack.get("configuration");
        JsonNode db = configuration.get("database");
        assertEquals(TestDatabase.username(), db.get("user").asString());
        assertTrue(db.get("host").asString().length() > 0);
        assertTrue(db.get("name").asString().startsWith("lifecycle_"));
        assertEquals(store.toString(), configuration.get("taskmanager.files.directory").asString());
        JsonNode secrets = configuration.get("secrets");
        for (String name : List.of("spring.datasource.password", "taskmanager.helpdesk.secret-key", "taskmanager.git.secret-key", "taskmanager.ai.secret-key",
                "taskmanager.operations.monitoring-key", "taskmanager.identity.ldap.bind-password", "taskmanager.identity.ldap.trust-store-password")) {
            assertEquals("configured", secrets.get(name).asString(), name);
        }
        assertEquals("not configured", secrets.get("taskmanager.identity.ldap.trust-store").asString());

        JsonNode state = pack.get("state");
        assertEquals("ok", state.get("database").get("status").asString());
        assertEquals(0, state.get("mailReplies").get("failed").asInt());
        assertEquals(1, state.get("jobs").get("failedRetained").asInt());
        assertEquals("warning", state.get("mailboxes").get("status").asString());
        assertEquals(1, state.get("mailboxes").get("total").asInt());
        assertTrue(state.get("mailboxes").get("items") == null, "no label of a mailbox in the package");

        JsonNode errors = pack.get("latestErrors");
        JsonNode failed = errors.get("failedJobs").get(0);
        assertEquals("helpdesk.reply", failed.get("kind").asString());
        assertEquals("job.timeout", failed.get("errorCode").asString());
        assertEquals("11111111-2222-4333-8444-555555555555", failed.get("errorReference").asString());
        assertEquals(List.of("helpdesk.imap_login_failed"), JSON.convertValue(errors.get("mailboxErrorCodes"), List.class));
    }

    @Test
    void noSecretNoBusinessTextAndNoLabelEverReachesTheOutput() throws Exception {
        String database = database();
        businessContent(database);
        // The address of the database may carry the password in its query; the package reduces it to host, port and name.
        String withSecret = database + (database.contains("?") ? "&" : "?") + "ApplicationName=" + QUERY_SECRET;
        Result result = run(new String[] { "diagnostics" }, settings(withSecret));
        assertEquals(0, result.exitCode(), result.err());
        String everything = result.out() + result.err();
        for (String forbidden : List.of(LDAP_SECRET, TRUST_SECRET, MONITORING_SECRET, MAIL_KEY, TICKET_TEXT, MAILBOX_NAME, QUERY_SECRET, "Bearer",
                "imap.example.invalid", "eingang")) {
            assertFalse(everything.contains(forbidden), forbidden);
        }
        if (!TestDatabase.password().isEmpty() && TestDatabase.password().length() >= 6) {
            assertFalse(everything.contains(TestDatabase.password()), "the database password");
        }
        assertEquals("", result.err(), "nothing on standard error when it works");
        assertTrue(result.out().stripTrailing().endsWith("}"), "one JSON object and nothing after it");
    }

    @Test
    void aWrongUsageAndAnUnreachableDatabaseEndWithoutTheTextOfTheFailure() throws Exception {
        assertEquals(2, run(new String[] { "diagnostics", "extra" }).exitCode());
        Result dead = run(new String[] { "diagnostics" }, "spring.datasource.url=jdbc:postgresql://127.0.0.1:1/none",
            "spring.datasource.username=" + TestDatabase.username(), "spring.datasource.password=dead-database-password-77",
            "taskmanager.files.directory=" + store);
        assertEquals(1, dead.exitCode(), dead.err());
        assertTrue(dead.err().startsWith("The diagnostics package could not be written: "), dead.err());
        assertFalse((dead.out() + dead.err()).contains("dead-database-password-77"));
        assertEquals("", dead.out().strip(), "no package without a database");
    }
}
