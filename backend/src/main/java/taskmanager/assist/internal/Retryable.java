package taskmanager.assist.internal;

import java.sql.SQLException;
import java.util.Set;
import org.springframework.dao.PessimisticLockingFailureException;

/**
 * Whether a failure is only a lock or serialization conflict of the moment (TASK-149, F2): the lock wait expired (55P03), a
 * deadlock was resolved (40P01) or a snapshot met a row changed since (40001). The routes of the module answer it as 503 with a
 * hint to repeat; the guards of the suggestions pass it on instead of reading it as a changed source.
 */
final class Retryable {
    private static final Set<String> STATES = Set.of("55P03", "40P01", "40001");

    private Retryable() {
    }

    static boolean is(Throwable failure) {
        for (Throwable cause = failure; cause != null; cause = cause.getCause()) {
            if (cause instanceof PessimisticLockingFailureException || cause instanceof SQLException sql && STATES.contains(sql.getSQLState())) {
                return true;
            }
        }
        return false;
    }
}
