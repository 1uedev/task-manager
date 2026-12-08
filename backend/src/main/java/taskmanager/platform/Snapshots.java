package taskmanager.platform;

import java.util.function.Consumer;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.SimpleTransactionStatus;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * The transaction of a decision that is taken over several statements (TASK-150, F2; TASK-153, F2): everything inside reads
 * exactly one committed state of the database ({@code REPEATABLE READ}). Inside a transaction that already is such a snapshot the
 * work joins it, so the nested parts of one decision (the run, its suggestion, the check of the sources, the rights, the object
 * with its version) never read different states; in any other case, including an outer transaction of a weaker isolation, which
 * would silently be joined with its own isolation, it opens a new transaction with a snapshot.
 *
 * <p>The rights core admits the snapshot because each of its locks lies on a row every revocation changes and PostgreSQL refuses
 * to lock a row changed after the snapshot with SQLSTATE 40001 (backend/PERMISSIONS.md); the routes answer that like every lock
 * conflict with 503 and a hint to repeat.
 */
public final class Snapshots {
    private final TransactionTemplate fresh;

    private Snapshots(PlatformTransactionManager transactions) {
        fresh = new TransactionTemplate(transactions);
        fresh.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        fresh.setIsolationLevel(TransactionDefinition.ISOLATION_REPEATABLE_READ);
    }

    public static Snapshots of(PlatformTransactionManager transactions) {
        return new Snapshots(transactions);
    }

    /** Whether the calling thread is inside a transaction with a snapshot, so that work done now joins it. */
    public static boolean active() {
        return TransactionSynchronizationManager.isActualTransactionActive()
            && Integer.valueOf(TransactionDefinition.ISOLATION_REPEATABLE_READ).equals(TransactionSynchronizationManager.getCurrentTransactionIsolationLevel());
    }

    /**
     * Runs the body in the snapshot of the caller or in a new one. A snapshot only reads: everything it decides is written, where it
     * is written at all, in a transaction of its own (the record of a start, the refusal records). It therefore ends in a rollback
     * when something inside it marked it rollback-only and the body still returned (TASK-155, H2). A port that is a transaction of
     * its own joins the snapshot and marks it so when it throws, also for a refusal the body expects and catches (the check of a
     * suggestion whose contact, customer, requirement or page is gone); the commit would then fail with a technical error
     * ({@code UnexpectedRollbackException}) instead of returning the answer. A body that throws is rolled back as before.
     */
    public <T> T execute(TransactionCallback<T> body) {
        if (active()) {
            return body.doInTransaction(new SimpleTransactionStatus(false));
        }
        return fresh.execute(status -> {
            T result = body.doInTransaction(status);
            if (status.isRollbackOnly()) {
                status.setRollbackOnly();
            }
            return result;
        });
    }

    public void executeWithoutResult(Consumer<TransactionStatus> body) {
        execute(status -> {
            body.accept(status);
            return null;
        });
    }
}
