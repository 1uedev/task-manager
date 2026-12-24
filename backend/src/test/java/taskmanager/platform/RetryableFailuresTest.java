package taskmanager.platform;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.dao.CannotAcquireLockException;
import org.springframework.dao.CannotSerializeTransactionException;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DeadlockLoserDataAccessException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.jdbc.UncategorizedSQLException;
import org.springframework.transaction.CannotCreateTransactionException;
import org.springframework.transaction.TransactionSystemException;

/**
 * TASK-174: the one decision of every module whether a failure of the database may be repeated. The three states of a lock that
 * was not granted in time are retryable in every wrapping. A driver error without a state ({@code getSQLState()} is null) is
 * answered with {@code false} and never with a {@link NullPointerException}, wherever in the chain of causes it sits and whatever
 * wraps it; before, sixteen copies of the check threw it and replaced the original failure.
 */
class RetryableFailuresTest {
    private static SQLException state(String sqlState) {
        return new SQLException("synthetic", sqlState);
    }

    private static SQLException withoutState() {
        return new SQLException("synthetic driver error without a state");
    }

    @Test
    void theThreeStatesAreRetryableInEveryWrapping() {
        Map<String, Throwable> retryable = new LinkedHashMap<>();
        for (String code : new String[] { "55P03", "40P01", "40001" }) {
            retryable.put(code + " bare", state(code));
            retryable.put(code + " untranslated", new UncategorizedSQLException("task", "select 1", state(code)));
            retryable.put(code + " failed commit", new TransactionSystemException("commit failed", state(code)));
            retryable.put(code + " wrapped twice", new IllegalStateException("outer", new RuntimeException("middle", state(code))));
            retryable.put(code + " behind a state of another kind", new RuntimeException("outer",
                new SQLException("inner", "23505", new RuntimeException("deeper", state(code)))));
            retryable.put(code + " behind an error without a state", new RuntimeException("outer",
                new SQLException("no state", (String) null, new RuntimeException("deeper", state(code)))));
        }
        retryable.put("translated lock timeout", new CannotAcquireLockException("x", state("55P03")));
        retryable.put("translated deadlock", new DeadlockLoserDataAccessException("x", state("40P01")));
        retryable.put("translated serialization failure", new CannotSerializeTransactionException("x", state("40001")));
        retryable.put("translation without any state", new CannotAcquireLockException("translated by Spring alone"));
        retryable.put("pessimistic locking failure below an error without a state", new RuntimeException("outer",
            new SQLException("no state", (String) null, new CannotAcquireLockException("x"))));
        retryable.forEach((name, failure) -> assertTrue(RetryableFailures.isRetryable(failure), name));
    }

    @Test
    void aFailureWithoutAStateIsNoLockFailureAndNeverAnErrorOfTheCheck() {
        Map<String, Throwable> others = new LinkedHashMap<>();
        others.put("bare", withoutState());
        others.put("untranslated", new UncategorizedSQLException("task", "select 1", withoutState()));
        others.put("failed commit", new TransactionSystemException("commit failed", withoutState()));
        others.put("translated", new DataIntegrityViolationException("x", withoutState()));
        others.put("wrapped twice", new IllegalStateException("outer", new RuntimeException("middle", withoutState())));
        others.put("empty state", new SQLException("synthetic", ""));
        others.put("state with another case", new SQLException("synthetic", "55p03"));
        others.put("state with spaces", new SQLException("synthetic", " 55P03"));
        others.put("a state that is the null of a constructor", new SQLException("synthetic", (String) null));
        others.put("no message and no state", new SQLException());
        others.put("without state under a failed commit under a translation", new DataAccessResourceFailureException("x",
            new TransactionSystemException("commit failed", withoutState())));
        others.forEach((name, failure) -> assertFalse(RetryableFailures.isRetryable(failure), name));
    }

    @Test
    void everyOtherStateIsNotRetryable() {
        Map<String, Throwable> others = new LinkedHashMap<>();
        others.put("unique violation", new DataIntegrityViolationException("x", state("23505")));
        others.put("foreign key violation", new DataIntegrityViolationException("x", state("23503")));
        others.put("connection lost", new DataAccessResourceFailureException("x", state("08006")));
        others.put("no connection", new CannotCreateTransactionException("x", state("53300")));
        others.put("query cancelled by the statement timeout", new UncategorizedSQLException("task", "select 1", state("57014")));
        others.put("no cause", new TransactionSystemException("x"));
        others.put("no exception at all", null);
        others.forEach((name, failure) -> assertFalse(RetryableFailures.isRetryable(failure), name));
    }

    @Test
    void aChainThatLeadsBackToAnEarlierCauseEndsTheSearch() {
        Throwable self = new RuntimeException("loop") {
            @Override
            public synchronized Throwable getCause() {
                return this;
            }
        };
        assertFalse(RetryableFailures.isRetryable(self));

        RuntimeException first = new RuntimeException("first");
        RuntimeException second = new RuntimeException("second", first);
        first.initCause(second);
        assertFalse(RetryableFailures.isRetryable(first));
        assertFalse(RetryableFailures.isRetryable(second));

        RuntimeException a = new RuntimeException("a");
        SQLException lock = state("40001");
        RuntimeException b = new RuntimeException("b", a);
        a.initCause(lock);
        lock.initCause(b);
        assertTrue(RetryableFailures.isRetryable(b), "the lock failure is found before the chain returns to b");
    }

    @Test
    void aVeryLongChainIsSearchedToItsEnd() {
        Throwable chain = state("55P03");
        for (int i = 0; i < 5000; i++) {
            chain = new RuntimeException("level " + i, chain);
        }
        assertTrue(RetryableFailures.isRetryable(chain));
        assertTrue(PessimisticLockingFailureException.class.isAssignableFrom(CannotAcquireLockException.class));
    }
}
