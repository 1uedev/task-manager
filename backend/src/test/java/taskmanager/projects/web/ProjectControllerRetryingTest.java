package taskmanager.projects.web;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.sql.SQLException;
import org.junit.jupiter.api.Test;
import org.springframework.dao.CannotAcquireLockException;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.UncategorizedSQLException;
import taskmanager.platform.ApiProblemException;

/** TASK-174: a failure of the database without an SQLSTATE reaches the caller as it is, not as a NullPointerException of the check. */
class ProjectControllerRetryingTest {
    @Test
    void aFailureWithoutAStateIsThrownAgainUnchanged() {
        DataAccessException original = new UncategorizedSQLException("task", "select 1", new SQLException("no state"));
        DataAccessException thrown = assertThrows(DataAccessException.class, () -> ProjectController.retrying(() -> {
            throw original;
        }));
        assertSame(original, thrown);
    }

    @Test
    void aLockThatWasNotGrantedIsAnswered503() {
        ApiProblemException busy = assertThrows(ApiProblemException.class, () -> ProjectController.retrying(() -> {
            throw new CannotAcquireLockException("x", new SQLException("synthetic", "55P03"));
        }));
        assertEquals(503, busy.status());
        assertEquals("project.busy", busy.code());
    }
}
