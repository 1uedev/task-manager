package taskmanager.tickets;

import java.util.UUID;

/**
 * Published inside the transaction that gave a ticket a new assignee (TASK-194): at its creation with an assignee, or when a
 * change set another one. Nothing is published when the assignee is removed or the same person is set again. {@code version}
 * is the version of the ticket the change wrote and, with the ticket, names the event once. Listeners run synchronously in that
 * transaction and carry only what they need; they show nothing of the ticket without the read rules of the reader.
 */
public record TicketAssigned(UUID companyId, UUID projectId, UUID ticketId, long number, long version, UUID previous, UUID assignee,
        UUID actor) {
}
