package taskmanager.sla.internal;

import java.time.Clock;
import java.util.Collection;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import taskmanager.tickets.TicketListPlanning;

/** Priority and deadlines of tickets for the ticket list (TASK-181). */
@Service
class TicketListPlanningAdapter implements TicketListPlanning {
    private final SlaRepository repository;
    private final Clock clock;

    TicketListPlanningAdapter(SlaRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    @Override
    public Map<UUID, String> priorities(UUID companyId, UUID projectId, Collection<UUID> ticketIds) {
        Map<UUID, String> stored = repository.priorities(companyId, projectId, ticketIds);
        Map<UUID, String> result = new HashMap<>();
        ticketIds.forEach(id -> result.put(id, stored.getOrDefault(id, Rule.DEFAULT_PRIORITY)));
        return result;
    }

    @Override
    public List<UUID> projectsDueBefore(UUID companyId, Instant until) {
        return repository.projectsDueBefore(companyId, until);
    }

    @Override
    public Map<UUID, Deadline> deadlines(UUID companyId, UUID projectId, Collection<UUID> ticketIds) {
        var now = clock.instant();
        Map<UUID, Deadline> open = new HashMap<>();
        for (SlaRepository.OpenClock c : repository.openClocks(companyId, projectId, ticketIds)) {
            boolean running = SlaClock.RUNNING.equals(c.state());
            boolean overdue = c.breachedAt() != null || (running && c.dueAt().isBefore(now));
            open.merge(c.ticketId(), new Deadline(running ? c.dueAt() : null, overdue), (a, b) -> new Deadline(
                a.due() == null ? b.due() : b.due() == null || a.due().isBefore(b.due()) ? a.due() : b.due(), a.overdue() || b.overdue()));
        }
        Map<UUID, Deadline> result = new HashMap<>();
        ticketIds.forEach(id -> {
            Deadline found = open.get(id);
            if (found != null) {
                result.put(id, found);
            }
        });
        return result;
    }
}
