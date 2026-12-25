package taskmanager.tickets;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The tags of tickets for the ticket list (TASK-181). The tags module owns them and implements this port; the ticket module
 * asks only after it has checked the read rule of the field {@code tags} for an internal caller.
 */
public interface TicketListTags {
    /** The tags of each given ticket in the order of their names; a ticket without tags is missing. */
    Map<UUID, List<ListTag>> tags(UUID companyId, UUID projectId, Collection<UUID> ticketIds);

    record ListTag(UUID id, String name, String color, boolean archived) {
    }
}
