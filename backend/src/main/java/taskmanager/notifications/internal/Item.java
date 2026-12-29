package taskmanager.notifications.internal;

import java.time.Instant;
import java.util.UUID;

/**
 * One notification: one mail to one person about one event. {@code eventKey} names the event once, so the same event never
 * creates a second row for the same person. {@code clearedAt} and {@code clearedBy} mark an uncertain notification that the
 * administration looked at (TASK-196): it stays uncertain and is never sent.
 */
public record Item(UUID id, long seq, UUID companyId, UUID projectId, UUID ticketId, String kind, String eventKey, UUID recipientId,
        UUID groupId, String detail, String state, String reason, UUID jobId, int attempts, Instant createdAt, Instant updatedAt, Instant sentAt, Instant clearedAt, UUID clearedBy) {
    static final String ASSIGNMENT = "assignment";
    static final String ANSWER = "answer";
    static final String ESCALATION = "escalation";

    static final String PENDING = "pending";
    static final String SENDING = "sending";
    static final String SENT = "sent";
    static final String SKIPPED = "skipped";
    static final String FAILED = "failed";
    static final String UNCERTAIN = "uncertain";
}
