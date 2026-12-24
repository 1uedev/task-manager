package taskmanager.platform;

import java.sql.SQLException;
import java.util.IdentityHashMap;
import java.util.Set;
import org.springframework.dao.PessimisticLockingFailureException;

/**
 * Tells whether a failure of the database is one the caller may repeat: a lock that was not granted in time (SQLSTATE 55P03), a
 * deadlock (40P01) or a serialization failure (40001). This is the one place that decides it for every module, so that no copy
 * can differ in the details (TASK-174).
 *
 * <p>The state is looked for in the whole chain of causes, because the driver, the translation of Spring and a failed commit
 * wrap it differently. Spring translates only some lock failures into {@link PessimisticLockingFailureException}.
 * {@link SQLException#getSQLState()} is {@code null} for some driver errors; such an error is no lock failure and is never an
 * error of the check itself ({@code Set.of(...).contains(null)} throws a {@link NullPointerException}, which would replace the
 * original failure in a handler). A chain that leads back to an earlier cause ends the search.
 */
public final class RetryableFailures {
    private static final Set<String> STATES = Set.of("55P03", "40P01", "40001");

    private RetryableFailures() {
    }

    /** True when the failure or any of its causes is a lock failure that the caller may repeat. */
    public static boolean isRetryable(Throwable failure) {
        IdentityHashMap<Throwable, Boolean> seen = new IdentityHashMap<>();
        for (Throwable cause = failure; cause != null && seen.put(cause, Boolean.TRUE) == null; cause = cause.getCause()) {
            if (cause instanceof PessimisticLockingFailureException) {
                return true;
            }
            if (cause instanceof SQLException sql && sql.getSQLState() != null && STATES.contains(sql.getSQLState())) {
                return true;
            }
        }
        return false;
    }
}
