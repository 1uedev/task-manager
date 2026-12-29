package taskmanager.tickets;

import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import taskmanager.permissions.AccessContext;

/**
 * What the ticket module learns about relations (TASK-193, DEC-207). The relations module owns them and implements this port;
 * the ticket module asks only for an internal caller and only after its own check of {@code ticket.read} and of the read rule of
 * the field {@link TicketAccess#RELATIONS_FIELD}.
 */
public interface TicketRelationViews {
    /**
     * The value of one history entry of the field {@code relations} as the caller may see it, or empty when the entry must not be
     * shown: a relation is visible only to a person who may read the other ticket too. The entry of a wiki link is always shown,
     * without the title when the caller may not read the page.
     */
    Optional<String> historyValue(AccessContext actor, String value);

    /**
     * For each given ticket of the project the number of tickets that block it and that the caller may read and that are not
     * done; a ticket without such a blocker is missing from the answer. A blocker whose status the caller may not read counts as
     * not done.
     */
    Map<UUID, Integer> openBlockers(AccessContext actor, UUID projectId, Collection<UUID> ticketIds);
}
