package taskmanager.operations.internal;

import java.io.PrintStream;
import java.net.URI;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.ExitCodeGenerator;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;
import tools.jackson.databind.SerializationFeature;
import tools.jackson.databind.json.JsonMapper;
import taskmanager.helpdesk.HelpdeskStatus;
import taskmanager.jobs.JobStatus;

/**
 * The container command that writes the diagnostics package ({@code java -jar app.jar diagnostics}, TASK-133, DEC-163,
 * O16). It runs instead of the web server, once, and prints one JSON object to standard output, so the operator can attach
 * it to a request for help:
 *
 * <ul>
 *   <li>the version, revision and schema version;</li>
 *   <li>the settings of the process <b>without secrets</b>: a secret is only shown as configured or not, the database
 *       address is reduced to host, port, database name and user, nothing else is taken from the environment;</li>
 *   <li>the state that the page "Betrieb" shows, without labels of mailboxes;</li>
 *   <li>the newest failed jobs with kind, stable error code and the reference under which the log holds the details, and
 *       the error codes of the mailboxes that currently fail.</li>
 * </ul>
 *
 * It contains no text of a ticket, mail or comment, no address of a person, no payload of a job and no key. Exit codes: 0
 * written, 1 unexpected error.
 */
@Component
@ConditionalOnContainerCommand(DiagnosticsCommandRunner.DIAGNOSTICS)
class DiagnosticsCommandRunner implements ApplicationRunner, ExitCodeGenerator {
    static final String DIAGNOSTICS = "diagnostics";
    /** How many failed jobs the package names. */
    static final int FAILED_JOBS = 20;
    /** Settings that hold a secret or its trust: only whether they are set is shown. */
    static final List<String> SECRETS = List.of("spring.datasource.password", "taskmanager.helpdesk.secret-key", "taskmanager.git.secret-key",
        "taskmanager.ai.secret-key", "taskmanager.operations.monitoring-key", "taskmanager.identity.ldap.bind-password",
        "taskmanager.identity.ldap.trust-store", "taskmanager.identity.ldap.trust-store-password");
    /** Settings that are no secret and no content: shown as they are. */
    static final List<String> PLAIN = List.of("taskmanager.schema.mode", "taskmanager.files.directory", "taskmanager.jobs.worker-enabled",
        "taskmanager.ai.plain-http-hosts", "taskmanager.operations.backup-warning", "taskmanager.operations.backup-critical",
        "taskmanager.operations.mailbox-stale", "server.port");

    private static final JsonMapper JSON = JsonMapper.builder().enable(SerializationFeature.INDENT_OUTPUT).build();

    private final StatusService status;
    private final JobStatus jobs;
    private final HelpdeskStatus helpdesk;
    private final Environment environment;
    private final OperationsProperties properties;
    private int exitCode;

    DiagnosticsCommandRunner(StatusService status, JobStatus jobs, HelpdeskStatus helpdesk, Environment environment, OperationsProperties properties) {
        this.status = status;
        this.jobs = jobs;
        this.helpdesk = helpdesk;
        this.environment = environment;
        this.properties = properties;
    }

    @Override
    public void run(ApplicationArguments arguments) throws Exception {
        PrintStream out = System.out;
        out.println(JSON.writeValueAsString(build()));
        out.flush();
    }

    Map<String, Object> build() {
        Map<String, Object> pack = new LinkedHashMap<>();
        pack.put("generatedAt", Instant.now());
        pack.put("version", properties.version());
        pack.put("revision", properties.revision());
        pack.put("configuration", configuration());
        StatusReport report = status.diagnostics();
        pack.put("state", report);
        pack.put("latestErrors", latestErrors(report));
        return pack;
    }

    private Map<String, Object> configuration() {
        Map<String, Object> settings = new LinkedHashMap<>();
        settings.put("database", database(environment.getProperty("spring.datasource.url", ""), environment.getProperty("spring.datasource.username", "")));
        for (String name : PLAIN) {
            String value = environment.getProperty(name);
            settings.put(name, value == null || value.isBlank() ? null : value);
        }
        Map<String, Object> secrets = new LinkedHashMap<>();
        for (String name : SECRETS) {
            String value = environment.getProperty(name);
            secrets.put(name, value != null && !value.isBlank() ? "configured" : "not configured");
        }
        settings.put("secrets", secrets);
        return settings;
    }

    /** The address of the database reduced to what names it: the scheme, host, port and name, never a query or credentials in it. */
    static Map<String, Object> database(String url, String user) {
        Map<String, Object> database = new LinkedHashMap<>();
        database.put("user", user.isBlank() ? null : user);
        try {
            String rest = url.startsWith("jdbc:") ? url.substring("jdbc:".length()) : url;
            URI uri = URI.create(rest);
            database.put("host", uri.getHost());
            database.put("port", uri.getPort() < 0 ? null : uri.getPort());
            String path = uri.getPath();
            database.put("name", path == null || path.length() < 2 ? null : path.substring(1));
        } catch (IllegalArgumentException unreadable) {
            database.put("address", "not readable");
        }
        return database;
    }

    private Map<String, Object> latestErrors(StatusReport report) {
        Map<String, Object> errors = new LinkedHashMap<>();
        if (report.database() != null && StatusReport.CRITICAL.equals(report.database().status())) {
            errors.put("database", "unreachable");
            return errors;
        }
        errors.put("failedJobs", jobs.recentFailures(FAILED_JOBS));
        // Only the codes, never the label of a mailbox.
        errors.put("mailboxErrorCodes", helpdesk.mailboxes().stream().map(HelpdeskStatus.Mailbox::errorCode).filter(code -> code != null).sorted().toList());
        return errors;
    }

    @Override
    public int getExitCode() {
        return exitCode;
    }
}
