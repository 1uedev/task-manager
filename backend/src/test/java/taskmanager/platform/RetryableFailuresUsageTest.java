package taskmanager.platform;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * TASK-174: no module decides on its own which failure of the database is a lock failure the caller may repeat. Seventeen
 * copies of that check existed, and sixteen of them threw a {@link NullPointerException} for an error without a state. The
 * class of the finding is closed by having one implementation, {@link RetryableFailures}; this test keeps it one. A new reason
 * to read an SQLSTATE in the code of the application belongs into that class or needs its own entry here.
 */
class RetryableFailuresUsageTest {
    private static final Path SOURCES = Path.of("src/main/java");
    private static final Path SHARED = SOURCES.resolve("taskmanager/platform/RetryableFailures.java");

    private static List<Path> sources() throws IOException {
        try (Stream<Path> files = Files.walk(SOURCES)) {
            return files.filter(path -> path.toString().endsWith(".java")).sorted().toList();
        }
    }

    @Test
    void theSourceTreeIsFound() throws IOException {
        assertTrue(Files.isRegularFile(SHARED), "run the test from the backend directory: " + SHARED.toAbsolutePath());
        assertTrue(sources().size() > 300, "the walk must see the application sources");
    }

    @Test
    void onlyTheSharedClassReadsAnSqlStateOrNamesTheLockStates() throws IOException {
        List<String> found = new ArrayList<>();
        for (Path path : sources()) {
            if (path.equals(SHARED)) {
                continue;
            }
            String text = Files.readString(path);
            for (String forbidden : new String[] { "getSQLState", "RETRYABLE_STATES", "\"55P03\"", "\"40P01\"", "\"40001\"",
                "PessimisticLockingFailureException" }) {
                if (text.contains(forbidden)) {
                    found.add(path + " uses " + forbidden);
                }
            }
        }
        assertEquals(List.of(), found, "decide through RetryableFailures.isRetryable(Throwable)");
    }

    @Test
    void theSixteenWebClassesAndTheAdviceOfTheIdentityModuleAskTheSharedClass() throws IOException {
        int callers = 0;
        for (Path path : sources()) {
            String text = Files.readString(path);
            if (path.equals(SHARED) || !text.contains("RetryableFailures.isRetryable(")) {
                continue;
            }
            callers++;
            assertTrue(text.contains("import taskmanager.platform.RetryableFailures;"), path.toString());
        }
        assertTrue(callers >= 17, "17 callers existed when the copies were replaced, found " + callers);
    }
}
