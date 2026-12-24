package taskmanager;

import org.junit.jupiter.api.extension.AfterEachCallback;
import org.junit.jupiter.api.extension.BeforeEachCallback;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.springframework.boot.logging.LoggingInitializationContext;
import org.springframework.boot.logging.LoggingSystem;
import org.springframework.core.env.StandardEnvironment;

/**
 * For tests that run a command of the application inside the test JVM. A command sets up the logging of the whole JVM for
 * itself (level WARN; {@code diagnostics} also switches the console off, which Spring Boot keeps as a system property), so
 * later tests that read the log would see nothing: assertions on a log line fail and assertions that a secret is missing
 * pass without proving anything. This puts the logging back after each test.
 */
final class RestoresLogging implements BeforeEachCallback, AfterEachCallback {
    /** Set to OFF by {@code logging.console.enabled=false}; no later start of the application takes it back. */
    private static final String CONSOLE_THRESHOLD = "CONSOLE_LOG_THRESHOLD";

    private String consoleThreshold;

    @Override
    public void beforeEach(ExtensionContext context) {
        consoleThreshold = System.getProperty(CONSOLE_THRESHOLD);
    }

    @Override
    public void afterEach(ExtensionContext context) {
        if (consoleThreshold == null) {
            System.clearProperty(CONSOLE_THRESHOLD);
        } else {
            System.setProperty(CONSOLE_THRESHOLD, consoleThreshold);
        }
        LoggingSystem logging = LoggingSystem.get(RestoresLogging.class.getClassLoader());
        logging.cleanUp();
        logging.beforeInitialize();
        logging.initialize(new LoggingInitializationContext(new StandardEnvironment()), null, null);
        // Leaves the system uninitialized, so that the next start of the application sets it up as usual.
        logging.cleanUp();
    }
}
