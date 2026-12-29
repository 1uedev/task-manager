package taskmanager.identity;

import java.util.Optional;
import java.util.UUID;

/**
 * Where a notification to a person goes (TASK-194, DEC-208): the shown name and the mail address of an active internal
 * account. Nothing else of the account leaves the module this way. A portal account, a deactivated account, one without an
 * address and an unknown identifier all answer empty, so a caller never sends to them.
 */
public interface AccountMails {
    /** The shown name, or the login name, and the plain address of an active internal account that has one. */
    record Recipient(String name, String address) {
    }

    /** The recipient, or empty when the account cannot be written to. Needs no lock: the caller checks the rights at its own commit. */
    Optional<Recipient> recipient(UUID accountId);

    /**
     * The shown names of the accounts, for the list of notifications in the administration. Only the name, never the address;
     * an unknown identifier has no entry.
     */
    java.util.Map<UUID, String> names(java.util.Collection<UUID> accountIds);
}
