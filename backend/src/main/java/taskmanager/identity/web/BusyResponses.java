package taskmanager.identity.web;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.sql.SQLException;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.transaction.TransactionException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import taskmanager.platform.ApiProblemException;
import taskmanager.platform.ProblemWriter;

/**
 * The answer of every HTTP path of the identity module to a lock the database does not grant in time (TASK-170, DEC-200):
 * login, password change, accounts, directory, session duration and LDAP settings. These paths lock account rows, the setting
 * row of the session duration, the row of the LDAP settings, the login counters and the administration lock, and the rights
 * check behind them locks the rights version, the session and the account of the requester. A request that waits for one of
 * them longer than the lock timeout of the connection ends with a lock timeout (SQLSTATE 55P03), a deadlock (40P01) or a
 * serialization failure (40001). All three are answered with 503 {@code auth.busy} and {@code Retry-After}: the transaction of the
 * request was rolled back, so nothing of it exists, and the same request may be repeated. Until then the general handler
 * answered 500 {@code server.internal_error}, as the concurrent logins of one account in the runs of TASK-168 showed.
 *
 * <p>Everything else stays with the general handler. The state is looked for in the whole chain of causes, because the driver,
 * the translation of Spring and a failed commit wrap it differently.
 */
@RestControllerAdvice(basePackageClasses = BusyResponses.class)
@Order(Ordered.HIGHEST_PRECEDENCE)
class BusyResponses {
    private static final Logger log = LoggerFactory.getLogger(BusyResponses.class);
    private static final Set<String> RETRYABLE_STATES = Set.of("55P03", "40P01", "40001");

    private final ProblemWriter problems;

    BusyResponses(ProblemWriter problems) {
        this.problems = problems;
    }

    @ExceptionHandler({ DataAccessException.class, TransactionException.class })
    void failed(RuntimeException failure, HttpServletRequest request, HttpServletResponse response) throws IOException {
        if (!retryable(failure)) {
            // Not a lock that timed out: the same internal error the general handler would answer, with its log entry.
            log.error("Unexpected error", failure);
            problems.write(request, response, ApiProblemException.of(500, "server.internal_error"));
            return;
        }
        log.warn("A request of the identity module waited too long for a database lock: {}", failure.getClass().getSimpleName());
        problems.write(request, response, ApiProblemException.retryAfter(503, "auth.busy", 1));
    }

    /** A failure without a state ({@code getSQLState()} is null for some driver errors) is no lock failure; {@code Set.of} refuses null. */
    static boolean retryable(Throwable failure) {
        for (Throwable cause = failure; cause != null; cause = cause.getCause()) {
            if (cause instanceof PessimisticLockingFailureException
                    || (cause instanceof SQLException sql && sql.getSQLState() != null && RETRYABLE_STATES.contains(sql.getSQLState()))) {
                return true;
            }
            if (cause.getCause() == cause) {
                break;
            }
        }
        return false;
    }
}
