package taskmanager.comments.web;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.sql.SQLException;
import org.junit.jupiter.api.Test;
import org.springframework.dao.CannotAcquireLockException;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.UncategorizedSQLException;
import taskmanager.platform.ApiProblemException;

/** TASK-192: the three retryable database failures answer 503 comments.busy, every other failure reaches the caller unchanged, and If-Match is read strictly. */
class CommentRequestsTest {
    @Test
    void everyRetryableStateIsAnsweredBusy() {
        for (String state : new String[] {"55P03", "40P01", "40001"}) {
            ApiProblemException busy = assertThrows(ApiProblemException.class, () -> CommentRequests.retrying(() -> {
                throw new CannotAcquireLockException("x", new SQLException("synthetic", state));
            }), state);
            assertEquals(503, busy.status(), state);
            assertEquals("comments.busy", busy.code(), state);
        }
    }

    @Test
    void anotherFailureIsThrownAgainUnchanged() {
        for (String state : new String[] {null, "23505", "42P01"}) {
            DataAccessException original = new UncategorizedSQLException("task", "select 1", new SQLException("other", state));
            DataAccessException thrown = assertThrows(DataAccessException.class, () -> CommentRequests.retrying(() -> {
                throw original;
            }));
            assertSame(original, thrown, String.valueOf(state));
        }
    }

    @Test
    void theVersionIsReadStrictly() {
        assertEquals(7L, CommentRequests.expectedVersion("\"7\""));
        assertEquals(428, assertThrows(ApiProblemException.class, () -> CommentRequests.expectedVersion(null)).status());
        assertEquals(428, assertThrows(ApiProblemException.class, () -> CommentRequests.expectedVersion("  ")).status());
        for (String bad : new String[] {"7", "\"\"", "\"x\"", "W/\"7\"", "\"7", "\"1\",\"2\"", "*", "\"9999999999999999999999\""}) {
            ApiProblemException refused = assertThrows(ApiProblemException.class, () -> CommentRequests.expectedVersion(bad), bad);
            assertEquals(412, refused.status(), bad);
            assertEquals("comments.version_conflict", refused.code(), bad);
        }
    }
}
