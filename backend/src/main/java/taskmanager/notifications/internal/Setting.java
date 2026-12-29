package taskmanager.notifications.internal;

import java.time.Instant;
import java.util.UUID;

/**
 * The settings of the notifications of a company. A company without a stored row has the defaults: no sender, German, every
 * switch off, version 0.
 */
public record Setting(UUID companyId, UUID mailboxId, String language, boolean assignment, boolean answer, boolean escalation, long version,
        Instant updatedAt, UUID updatedBy) {

    static Setting defaults(UUID companyId) {
        return new Setting(companyId, null, "de", false, false, false, 0, null, null);
    }

    boolean enabled(String kind) {
        return switch (kind) {
            case Item.ASSIGNMENT -> assignment;
            case Item.ANSWER -> answer;
            case Item.ESCALATION -> escalation;
            default -> false;
        };
    }
}
