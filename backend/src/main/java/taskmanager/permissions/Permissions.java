package taskmanager.permissions;

import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;

public interface Permissions {
    /** Internal context assembly only. Unknown companies fail closed; not an HTTP endpoint. */
    long currentVersion(UUID companyId);

    /** Read snapshot only. Read/project/serialize content within this transaction when consistency
     * with revocation matters; never use this result as a later write capability. A refusal is a denied decision, but a
     * lock timeout or deadlock still ends in a database error, like {@link #require}. */
    Decision inspect(AccessContext actor, Supplier<ResourceContext> resource, String action, Set<String> fields);

    /** Existing READ COMMITTED transaction required; hold the shared rights lock until its commit.
     * IdentityAccess and the resource supplier must also hold their documented locks until commit.
     * Invoke before business reads/writes. One DataSource/transaction manager; no REQUIRES_NEW.
     * The check waits at most five seconds for each lock; the lock timeout of the transaction is restored afterwards.
     * Under load it can therefore end with a lock timeout or deadlock error instead of PermissionDenied; that error aborts
     * the transaction, and the caller answers it as retryable and repeats the whole transaction, never only this call.
     * Right before the commit the end of the checked session is compared with the clock again; a session that ended in
     * between makes the commit throw PermissionDenied and roll back (TASK-043). */
    void require(AccessContext actor, Supplier<ResourceContext> resource, String action,
        Set<String> readFields, Set<String> writeFields);

    /**
     * The checks of {@link #require} without an action (TASK-078): takes the shared rights lock and the locking identity check
     * and holds both until the commit, so a deactivation or end of session that finished while the caller waited is seen.
     * False when the context is no longer current; lock timeouts and deadlocks end in a database error like {@link #require}.
     * For lists whose entries need no action of their own, such as the projects of a portal account.
     */
    boolean current(AccessContext actor);

    /**
     * The decision for another person who has no session in this request, such as the recipient of a notification (TASK-194,
     * DEC-208). The same rules as {@link #inspect}: the shared rights lock, the locking identity check of the account and the
     * resource supplier, which must be built for {@code accountId}, all held until the commit of the caller's transaction. Instead of
     * a session the account must be an active internal account of the company; a portal account, a deactivated one and an unknown
     * one are denied. The answer is a read snapshot and never a capability for a later write. Needs an existing transaction.
     */
    Decision inspectAccount(UUID companyId, UUID accountId, Supplier<ResourceContext> resource, String action, Set<String> fields);
}
