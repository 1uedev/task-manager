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

    public <T> T execute(TransactionCallback<T> body) {
        return active() ? body.doInTransaction(new SimpleTransactionStatus(false)) : fresh.execute(body);
    }

    /**
     * A snapshot of its own, also inside the snapshot of the caller (TASK-155, H2). For a read that may be refused: a port that is
     * a transaction of its own joins the snapshot it runs in and marks it rollback-only when it throws, also for a refusal the
     * caller expects and catches, so that the commit of a joined snapshot would fail with a technical error. Here the refusal
     * ends only this transaction. The read sees the state of its own start, never an older one than the caller's, so it can only
     * refuse more than the caller's rights decision allowed, never less.
     */
    public <T> T isolated(TransactionCallback<T> body) {
        return fresh.execute(body);
    }

    public void executeWithoutResult(Consumer<TransactionStatus> body) {
        execute(status -> {
            body.accept(status);
            return null;
        });
    }
}
