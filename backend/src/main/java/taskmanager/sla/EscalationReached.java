package taskmanager.sla;

import java.util.UUID;

/**
 * Published inside the transaction that stored an escalation stage a clock really reached (TASK-194): not for a stage passed over
 * by a higher one and not for one that is stored already. {@code escalationId} names the stored stage once, {@code groupId} is
 * the group of the rights administration the stage addresses, {@code kind} the clock ({@code first_response} or
 * {@code resolution}) and {@code percent} the share of the clock. Listeners run synchronously in that transaction and show
 * nothing of the ticket without the read rules of the reader.
 */
public record EscalationReached(UUID companyId, UUID projectId, UUID ticketId, UUID escalationId, UUID groupId, String kind, int percent) {
}
