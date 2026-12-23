package taskmanager.identity.web;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.dao.CannotAcquireLockException;
import org.springframework.dao.CannotSerializeTransactionException;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DeadlockLoserDataAccessException;
import org.springframework.jdbc.UncategorizedSQLException;
import org.springframework.transaction.CannotCreateTransactionException;
import org.springframework.transaction.TransactionSystemException;
import taskmanager.platform.ApiProblemException;

/**
 * TASK-170 (DEC-200): which failures of the database {@link BusyResponses} answers as busy. The three states of a lock that was
 * not granted in time are retryable wherever in the chain of causes they sit and however they are wrapped; every other
 * failure is no reason to ask for a repetition.
 */
class BusyResponsesTest {
    private static SQLException state(String sqlState) {
        return new SQLException("synthetic", sqlState);
    }

    @Test
    void theThreeStatesOfALockThatWasNotGrantedAreRetryableInEveryWrapping() {
        Map<String, Throwable> retryable = new LinkedHashMap<>();
        retryable.put("translated lock timeout", new CannotAcquireLockException("x", state("55P03")));
        retryable.put("translated deadlock", new DeadlockLoserDataAccessException("x", state("40P01")));
        retryable.put("translated serialization failure", new CannotSerializeTransactionException("x", state("40001")));
        retryable.put("lock timeout without translation", new UncategorizedSQLException("task", "select 1", state("55P03")));
        retryable.put("deadlock without translation", new UncategorizedSQLException("task", "select 1", state("40P01")));
        retryable.put("serialization failure without translation", new UncategorizedSQLException("task", "select 1", state("40001")));
        retryable.put("failed commit", new TransactionSystemException("commit failed", state("40001")));
        retryable.put("wrapped twice", new IllegalStateException("outer", new RuntimeException("middle", state("55P03"))));
        retryable.put("wrapped by the commit and the translation", new TransactionSystemException("commit failed",
            new CannotAcquireLockException("x", state("55P03"))));
        retryable.forEach((name, failure) -> assertTrue(BusyResponses.retryable(failure), name));
    }

    @Test
    void everyOtherFailureIsNotRetryable() {
        Map<String, Throwable> others = new LinkedHashMap<>();
        others.put("unique violation", new DataIntegrityViolationException("x", state("23505")));
        others.put("foreign key violation", new DataIntegrityViolationException("x", state("23503")));
        others.put("connection lost", new DataAccessResourceFailureException("x", state("08006")));
        others.put("no connection", new CannotCreateTransactionException("x", state("53300")));
        others.put("query cancelled by the statement timeout", new UncategorizedSQLException("task", "select 1", state("57014")));
        others.put("no state at all", new UncategorizedSQLException("task", "select 1", new SQLException("synthetic")));
        others.put("no cause", new TransactionSystemException("x"));
        others.forEach((name, failure) -> assertFalse(BusyResponses.retryable(failure), name));
    }

    @Test
    void aCauseThatPointsAtItselfEndsTheSearch() {
        Throwable loop = new RuntimeException("loop") {
            @Override
            public synchronized Throwable getCause() {
                return this;
            }
        };
        assertFalse(BusyResponses.retryable(loop));
    }

    /** The answer written for a failure: status, code and the seconds of Retry-After. */
    private record Answer(int status, String code, Integer retryAfter) {
    }

    private static Answer answer(Throwable failure) throws Exception {
        List<Answer> written = new ArrayList<>();
        BusyResponses advice = new BusyResponses((request, response, problem) ->
            written.add(new Answer(problem.status(), problem.code(), problem.retryAfterSeconds())));
        advice.failed((RuntimeException) failure, null, null);
        assertEquals(1, written.size());
        return written.get(0);
    }

    @Test
    void aRetryableFailureIsAnswered503BusyWithRetryAfterAndAnythingElseStaysAnInternalError() throws Exception {
        Answer busy = answer(new CannotAcquireLockException("x", state("55P03")));
        assertEquals(new Answer(503, "auth.busy", 1), busy);
        assertEquals(new Answer(503, "auth.busy", 1), answer(new TransactionSystemException("commit failed", state("40P01"))));
        Answer internal = answer(new DataIntegrityViolationException("x", state("23505")));
        assertEquals(500, internal.status());
        assertEquals("server.internal_error", internal.code());
        assertNull(internal.retryAfter());
    }
}
