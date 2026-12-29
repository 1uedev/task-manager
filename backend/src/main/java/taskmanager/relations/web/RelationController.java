package taskmanager.relations.web;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import taskmanager.permissions.AccessContext;
import taskmanager.platform.ApiProblemException;
import taskmanager.relations.internal.Relations;

/** The relations of tickets and their links with wiki pages (TASK-193, DEC-207). */
@RestController
@RequestMapping("/api/v1/relations")
class RelationController {
    private final Relations relations;
    private final RelationRequests requests;

    RelationController(Relations relations, RelationRequests requests) {
        this.relations = relations;
        this.requests = requests;
    }

    record TicketBody(UUID ticketId, UUID projectId, long number, String key, String title, String status, String statusName, boolean done) {
        static TicketBody of(Relations.Counterpart ticket) {
            return new TicketBody(ticket.ticketId(), ticket.projectId(), ticket.number(), ticket.key(), ticket.title(), ticket.status(),
                ticket.statusName(), ticket.done());
        }
    }

    record RelationBody(UUID id, String direction, TicketBody ticket, Instant linkedAt, UUID linkedBy) {
    }

    record PageBody(UUID pageId, String title, boolean archived, boolean available, Instant linkedAt, UUID linkedBy) {
    }

    record TicketRelationsBody(UUID ticketId, boolean read, boolean edit, int blocked, List<RelationBody> relations, List<PageBody> pages) {
        static TicketRelationsBody of(Relations.TicketRelations value) {
            return new TicketRelationsBody(value.ticketId(), value.read(), value.edit(), value.blocked(),
                value.relations().stream().map(item -> new RelationBody(item.id(), item.direction(), TicketBody.of(item.ticket()), item.linkedAt(),
                    item.linkedBy())).toList(),
                value.pages().stream().map(item -> new PageBody(item.pageId(), item.title(), item.archived(), item.available(), item.linkedAt(),
                    item.linkedBy())).toList());
        }
    }

    record PageTicketBody(TicketBody ticket, Instant linkedAt) {
    }

    record PageTicketsBody(UUID pageId, List<PageTicketBody> tickets) {
    }

    record AddRequest(String kind, UUID ticketId) {
    }

    record PageRequest(UUID pageId) {
    }

    @GetMapping("/projects/{projectId}/tickets/{number}")
    TicketRelationsBody ofTicket(@PathVariable UUID projectId, @PathVariable long number, @RequestParam(required = false) String language) {
        AccessContext actor = requests.actor();
        String lang = language(language);
        return TicketRelationsBody.of(RelationRequests.retrying(() -> relations.ofTicket(actor, projectId, number, lang)));
    }

    @PostMapping("/projects/{projectId}/tickets/{number}")
    TicketRelationsBody add(@PathVariable UUID projectId, @PathVariable long number, @RequestParam(required = false) String language,
            @RequestBody(required = false) AddRequest body) {
        AccessContext actor = requests.actor();
        String lang = language(language);
        String kind = body == null ? null : body.kind();
        UUID ticketId = body == null ? null : body.ticketId();
        return TicketRelationsBody.of(RelationRequests.retrying(() -> relations.add(actor, projectId, number, kind, ticketId, lang)));
    }

    @DeleteMapping("/projects/{projectId}/tickets/{number}/{relationId}")
    TicketRelationsBody remove(@PathVariable UUID projectId, @PathVariable long number, @PathVariable UUID relationId,
            @RequestParam(required = false) String language) {
        AccessContext actor = requests.actor();
        String lang = language(language);
        return TicketRelationsBody.of(RelationRequests.retrying(() -> relations.remove(actor, projectId, number, relationId, lang)));
    }

    @PostMapping("/projects/{projectId}/tickets/{number}/pages")
    TicketRelationsBody linkPage(@PathVariable UUID projectId, @PathVariable long number, @RequestParam(required = false) String language,
            @RequestBody(required = false) PageRequest body) {
        AccessContext actor = requests.actor();
        String lang = language(language);
        UUID pageId = body == null ? null : body.pageId();
        return TicketRelationsBody.of(RelationRequests.retrying(() -> relations.linkPage(actor, projectId, number, pageId, lang)));
    }

    @DeleteMapping("/projects/{projectId}/tickets/{number}/pages/{pageId}")
    TicketRelationsBody unlinkPage(@PathVariable UUID projectId, @PathVariable long number, @PathVariable UUID pageId,
            @RequestParam(required = false) String language) {
        AccessContext actor = requests.actor();
        String lang = language(language);
        return TicketRelationsBody.of(RelationRequests.retrying(() -> relations.unlinkPage(actor, projectId, number, pageId, lang)));
    }

    /** The tickets linked with a wiki page that the caller may read. */
    @GetMapping("/pages/{pageId}/tickets")
    PageTicketsBody ofPage(@PathVariable UUID pageId) {
        AccessContext actor = requests.actor();
        Relations.PageTickets value = RelationRequests.retrying(() -> relations.ofPage(actor, pageId));
        return new PageTicketsBody(value.pageId(), value.tickets().stream().map(item -> new PageTicketBody(TicketBody.of(item.ticket()), item.linkedAt()))
            .toList());
    }

    /** The language of titles: {@code de} or {@code en}; missing means the source language of each page. */
    private static String language(String language) {
        if (language == null) {
            return null;
        }
        if (!List.of("de", "en").contains(language)) {
            throw ApiProblemException.withViolations(400, "request.invalid", List.of("language.invalid"));
        }
        return language;
    }
}
