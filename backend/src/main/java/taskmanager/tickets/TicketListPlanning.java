package taskmanager.tickets;

import java.time.Instant;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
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

    /**
     * The projects of the company with an open deadline that is missed or runs out before {@code until} (TASK-183). The answer
     * only narrows down which projects to read; what a person sees of them is decided by the ticket list itself.
     */
    List<UUID> projectsDueBefore(UUID companyId, Instant until);

    /** The next running deadline, {@code null} while only paused ones are left, and whether a deadline is already missed. */
    record Deadline(Instant due, boolean overdue) {
    }
}
