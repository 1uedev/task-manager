package taskmanager;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.slf4j.LoggerFactory;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

@ExtendWith(OutputCaptureExtension.class)
class RestoresLoggingTest {
    /** The command cannot reach its database and fails; it has set up the logging of the JVM before that. */
    @Test
    void theLogIsReadableAgainAfterACommandThatSwitchedTheConsoleOff(CapturedOutput output) {
        RestoresLogging logging = new RestoresLogging();
        logging.beforeEach(null);
        try {
            assertEquals(1, TaskManagerApplication.runDiagnosticsCommand(new String[] { "diagnostics" },
                "spring.datasource.url=jdbc:postgresql://127.0.0.1:1/none"));
        } finally {
            logging.afterEach(null);
        }
        var log = LoggerFactory.getLogger(RestoresLoggingTest.class);
        log.warn("warning after the command");
        log.info("information after the command");
        assertTrue(output.getAll().contains("warning after the command"), "the console is on again");
        assertTrue(output.getAll().contains("information after the command"), "the level is INFO again");
    }

    /** Every test class that runs a command in this JVM puts the logging back. */
    @Test
    void everyTestThatRunsACommandRestoresTheLogging() throws IOException {
        Pattern command = Pattern.compile("TaskManagerApplication\\s*\\.\\s*(run\\w*(Command|Worker|Web)|main)\\s*\\(");
        try (Stream<Path> files = Files.walk(Path.of("src/test/java"))) {
            List<Path> missing = files.filter(file -> file.toString().endsWith(".java") && !file.endsWith("RestoresLoggingTest.java"))
                .filter(file -> {
                    String source = read(file);
                    return command.matcher(source).find() && !source.contains("@ExtendWith(RestoresLogging.class)");
                }).toList();
            assertEquals(List.of(), missing);
        }
    }

    private static String read(Path file) {
        try {
            return Files.readString(file);
        } catch (IOException failure) {
            throw new java.io.UncheckedIOException(failure);
        }
    }
}
