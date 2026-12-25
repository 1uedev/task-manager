package taskmanager.tickets;

import java.time.Instant;
import java.util.Collection;
import java.util.Map;
import java.util.UUID;

/**
 * Priority and deadlines of tickets for the ticket list (TASK-181, DEC-203). The SLA module owns them and implements this
 * port; the ticket module asks only after it has checked the read rules of the fields {@code priority} (and {@code customer}
 * for deadlines) for the caller, so the answer is never passed on without them.
 */
public interface TicketListPlanning {
    /** The priority of each given ticket, the default one when none was set. */
    Map<UUID, String> priorities(UUID companyId, UUID projectId, Collection<UUID> ticketIds);

    /** The tickets of those given that have an open deadline; a ticket without one is missing. */
    Map<UUID, Deadline> deadlines(UUID companyId, UUID projectId, Collection<UUID> ticketIds);

    /** The next running deadline, {@code null} while only paused ones are left, and whether a deadline is already missed. */
    record Deadline(Instant due, boolean overdue) {
    }
}
