package taskmanager.assist.internal;

import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * The transaction of every reading of the AI assistance over several statements for a start, the check of a suggestion and a take
 * over (TASK-150, F2): always a new transaction with a snapshot ({@code REPEATABLE READ}), so the rights check, the object with its
 * version and every further source come from exactly one committed state of the database. The rights core admits the snapshot
 * because each of its locks lies on a row every revocation changes and PostgreSQL refuses to lock a row changed after the snapshot
 * with SQLSTATE 40001 (backend/PERMISSIONS.md); the routes answer that like every lock conflict with 503 and a hint to repeat.
 * A new transaction is used even inside an outer one, which would otherwise be joined with its own isolation.
 */
final class Snapshot {
    private Snapshot() {
    }

    static TransactionTemplate of(PlatformTransactionManager transactions) {
        TransactionTemplate template = new TransactionTemplate(transactions);
        template.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        template.setIsolationLevel(TransactionDefinition.ISOLATION_REPEATABLE_READ);
        return template;
    }
}
