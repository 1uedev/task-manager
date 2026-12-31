package taskmanager.helpdesk;

import java.time.Instant;
import java.util.UUID;

/**
 * Published in the transaction that added an answer of the customer to an existing ticket (TASK-068), by the intake or from
 * the review queue. {@code receivedAt} is when the intake stored the mail. {@code entryId} names the answer once (TASK-194): the identifier
 * of the mail or of the post of the portal conversation, so a repeated processing of the same answer is recognised.
 * {@code actor} is the person who made the answer join the ticket, such as the one who attached a mail from the review queue
 * (TASK-196), or {@code null}; {@code portal} tells a post of the customer portal from a mail. Listeners run synchronously in
 * that transaction.
 */
public record CustomerAnswered(UUID companyId, UUID projectId, UUID ticketId, Instant receivedAt, UUID entryId, UUID actor, boolean portal) {

    /** An answer by mail without a person who made it join the ticket. */
    public CustomerAnswered(UUID companyId, UUID projectId, UUID ticketId, Instant receivedAt, UUID entryId) {
        this(companyId, projectId, ticketId, receivedAt, entryId, null, false);
    }

    /** An answer without a stored entry of its own, for callers that need none; every answer has its own random identifier then. */
    public CustomerAnswered(UUID companyId, UUID projectId, UUID ticketId, Instant receivedAt) {
        this(companyId, projectId, ticketId, receivedAt, UUID.randomUUID());
    }
}
