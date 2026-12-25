package taskmanager.tags.internal;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import taskmanager.tickets.TicketListTags;

/** The tags of tickets for the ticket list (TASK-181). */
@Service
class TicketListTagsAdapter implements TicketListTags {
    private final TagRepository repository;

    TicketListTagsAdapter(TagRepository repository) {
        this.repository = repository;
    }

    @Override
    public Map<UUID, List<ListTag>> tags(UUID companyId, UUID projectId, Collection<UUID> ticketIds) {
        return repository.listTags(companyId, projectId, ticketIds);
    }
}
