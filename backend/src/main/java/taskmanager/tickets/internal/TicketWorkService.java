package taskmanager.tickets.internal;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import taskmanager.permissions.AccessContext;
import taskmanager.platform.ApiProblemException;
import taskmanager.projects.ProjectConfiguration;
import taskmanager.tickets.TicketListPlanning;

/**
 * The tickets of the start page (TASK-183): the open ones assigned to the person and the ones whose deadline is missed or
 * close, across projects. Each project is read with the ticket list and therefore with exactly its rights: a project the
 * person may not read, or where a needed field is hidden, adds nothing. Each project is a transaction of its own.
 */
@Service
public class TicketWorkService {
    /** How many tickets a card shows. */
    public static final int SHOWN = 10;
    /** A deadline that runs out within this time counts as at risk. */
    public static final long RISK_HOURS = 24;

    private final TicketService tickets;
    private final TicketRepository repository;
    private final ObjectProvider<TicketListPlanning> planning;
    private final Clock clock;

    TicketWorkService(TicketService tickets, TicketRepository repository, ObjectProvider<TicketListPlanning> planning, Clock clock) {
        this.tickets = tickets;
        this.repository = repository;
        this.planning = planning;
        this.clock = clock;
    }

    /** One ticket of a card; {@code null} for a title, status or priority the person may not read or that is not there. */
    public record WorkItem(UUID projectId, String key, long number, String title, String status, String priority, Instant due,
            Boolean overdue) {
    }

    public record Work(List<WorkItem> assigned, List<WorkItem> atRisk) {
    }

    private static final Comparator<WorkItem> URGENT = Comparator
        .comparing((WorkItem item) -> !Boolean.TRUE.equals(item.overdue()))
        .thenComparing(WorkItem::due, Comparator.nullsLast(Comparator.naturalOrder()))
        .thenComparing(WorkItem::key)
        .thenComparing(WorkItem::number, Comparator.reverseOrder());

    public Work work(AccessContext actor) {
        if (actor.external()) {
            throw ApiProblemException.of(403, "auth.forbidden");
        }
        List<WorkItem> assigned = new ArrayList<>();
        for (UUID project : repository.projectsAssignedTo(actor.companyId(), actor.userId())) {
            List<WorkItem> found = listed(actor, project, Set.of(TicketListQuery.ME), TicketListQuery.DUE);
            // Without the read rule of priority and customer the list cannot be ordered by deadline; the newest then lead.
            assigned.addAll(found != null ? found : orEmpty(listed(actor, project, Set.of(TicketListQuery.ME), TicketListQuery.NUMBER)));
        }
        Instant soon = clock.instant().plus(RISK_HOURS, ChronoUnit.HOURS);
        List<WorkItem> atRisk = new ArrayList<>();
        TicketListPlanning deadlines = planning.getIfUnique();
        if (deadlines != null) {
            for (UUID project : deadlines.projectsDueBefore(actor.companyId(), soon)) {
                orEmpty(listed(actor, project, Set.of(), TicketListQuery.DUE)).stream()
                    .filter(item -> Boolean.TRUE.equals(item.overdue()) || item.due() != null && !item.due().isAfter(soon))
                    .forEach(atRisk::add);
            }
        }
        return new Work(assigned.stream().sorted(URGENT).limit(SHOWN).toList(), atRisk.stream().sorted(URGENT).limit(SHOWN).toList());
    }

    private static List<WorkItem> orEmpty(List<WorkItem> items) {
        return items == null ? List.of() : items;
    }

    // Null when the person may not read the project or a field the question needs.
    private List<WorkItem> listed(AccessContext actor, UUID project, Set<String> assignees, String sort) {
        boolean descending = TicketListQuery.NUMBER.equals(sort);
        TicketListQuery query = new TicketListQuery(SHOWN, null, 0, Set.of(), Set.of(), assignees, Set.of(), List.of(),
            TicketListQuery.ALL, null, "open", false, sort, descending);
        try {
            return tickets.list(actor, project, query).stream().map(TicketWorkService::item).toList();
        } catch (ApiProblemException refused) {
            if (refused.status() == 400 || refused.status() == 403 || refused.status() == 404) {
                return null;
            }
            throw refused;
        }
    }

    private static WorkItem item(TicketService.ListedTicket listed) {
        var view = listed.view();
        Ticket ticket = view.ticket();
        ProjectConfiguration configuration = view.configuration();
        String status = view.readable().contains("status") ? configuration.statuses().stream()
            .filter(candidate -> candidate.key().equals(ticket.status())).findFirst().map(ProjectConfiguration.Status::name)
            .orElse(ticket.status()) : null;
        return new WorkItem(ticket.projectId(), view.projectKey() + "-" + ticket.number(), ticket.number(),
            view.readable().contains("title") ? ticket.title() : null, status, listed.priority(), listed.due(), listed.overdue());
    }
}
