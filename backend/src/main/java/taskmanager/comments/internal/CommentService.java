package taskmanager.comments.internal;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import taskmanager.permissions.AccessContext;
import taskmanager.permissions.Decision;
import taskmanager.permissions.PermissionDenied;
import taskmanager.permissions.Permissions;
import taskmanager.permissions.ResourceContext;
import taskmanager.platform.ApiProblemException;
import taskmanager.projects.ProjectAccess;
import taskmanager.tickets.TicketAccess;

/**
 * Internal notes at tickets (TASK-192, DEC-206). The rules:
 * <ul>
 *   <li>Reading needs {@code ticket.read} and the read rule of the field {@code comments}. Without either the caller gets
 *   the answer of an unknown ticket, so nobody learns that notes exist. Portal accounts never see a note.</li>
 *   <li>Writing needs {@code ticket.comment} and the write rule of the field {@code comments} (which includes the read rule).</li>
 *   <li>Only the author changes or retracts a note. Every text stays as a revision; a retracted note shows no text in the list
 *   and keeps its revisions for the readers of the field.</li>
 *   <li>The ticket history gets one entry per added, changed or retracted note with the kind and the identifier, never the text.
 *   The version of the ticket stays.</li>
 * </ul>
 * A change checks its action with {@code Permissions.require}, which holds the rights lock until the commit, locks the ticket row
 * {@code FOR SHARE} before it takes the time and the note {@code FOR UPDATE}, so a revocation or a second change in between is seen.
 */
@Service
public class CommentService {
    public static final String COMMENT = "ticket.comment";
    public static final int MAX_BODY = 20_000;
    private static final String READ = "ticket.read";
    private static final String FIELD = TicketAccess.COMMENTS_FIELD;

    private final CommentRepository repository;
    private final ProjectAccess projects;
    private final TicketAccess tickets;
    private final Permissions permissions;
    private final Clock clock;

    CommentService(CommentRepository repository, ProjectAccess projects, TicketAccess tickets, Permissions permissions, Clock clock) {
        this.repository = repository;
        this.projects = projects;
        this.tickets = tickets;
        this.permissions = permissions;
        this.clock = clock;
    }

    /** A note as the caller sees it; {@code body} is {@code null} for a retracted note, {@code changeable} says the caller may change it. */
    public record View(Comment comment, boolean edited, boolean own, boolean changeable) {
        public String body() {
            return comment.retracted() ? null : comment.body();
        }
    }

    public record Listing(List<View> comments, boolean writable) {
    }

    // ------------------------------------------------------------------------------------------------ reading

    @Transactional
    public Listing list(AccessContext actor, UUID projectId, long number) {
        Supplier<ResourceContext> resource = resource(actor, projectId);
        Gate gate = gate(actor, resource);
        UUID ticket = ticket(actor, projectId, number);
        Map<UUID, Integer> edits = repository.editCounts(ticket);
        List<View> views = repository.ofTicket(ticket).stream().map(c -> view(actor, c, gate.writable(), edits.getOrDefault(c.id(), 0))).toList();
        return new Listing(views, gate.writable());
    }

    /** Every text a note had, oldest first, for the readers of the field. */
    @Transactional
    public List<CommentRevision> revisions(AccessContext actor, UUID projectId, long number, UUID id) {
        Supplier<ResourceContext> resource = resource(actor, projectId);
        gate(actor, resource);
        UUID ticket = ticket(actor, projectId, number);
        repository.find(ticket, id).orElseThrow(CommentService::commentNotFound);
        return repository.revisions(id);
    }

    // ------------------------------------------------------------------------------------------------ changing

    @Transactional
    public View add(AccessContext actor, UUID projectId, long number, String rawBody) {
        Supplier<ResourceContext> resource = resource(actor, projectId);
        gate(actor, resource);
        UUID ticket = ticket(actor, projectId, number);
        require(actor, resource);
        String body = body(rawBody);
        // The ticket row before the clock, so a change that waited for a field change carries a time after it.
        tickets.lockForCommentChange(ticket);
        Instant now = clock.instant();
        Comment comment = new Comment(UUID.randomUUID(), actor.companyId(), projectId, ticket, actor.userId(), body, now, now, null, null, 1);
        repository.insert(comment);
        repository.revision(comment.id(), new CommentRevision(1, CommentRevision.CREATED, now, actor.userId(), body));
        tickets.recordCommentChange(ticket, now, actor.userId(), "added:" + comment.id());
        return view(actor, comment, true, 0);
    }

    @Transactional
    public View edit(AccessContext actor, UUID projectId, long number, UUID id, long expectedVersion, String rawBody) {
        Supplier<ResourceContext> resource = resource(actor, projectId);
        gate(actor, resource);
        UUID ticket = ticket(actor, projectId, number);
        require(actor, resource);
        tickets.lockForCommentChange(ticket);
        Comment comment = changeable(actor, ticket, id, expectedVersion);
        String body = body(rawBody);
        if (body.equals(comment.body())) {
            return view(actor, comment, true, edits(ticket, id));
        }
        Instant now = clock.instant();
        Comment changed = new Comment(id, comment.companyId(), comment.projectId(), ticket, comment.authorId(), body, comment.createdAt(), now, null,
            null, comment.version() + 1);
        repository.update(changed);
        repository.revision(id, new CommentRevision(repository.lastRevision(id) + 1, CommentRevision.EDITED, now, actor.userId(), body));
        tickets.recordCommentChange(ticket, now, actor.userId(), "edited:" + id);
        return view(actor, changed, true, 1);
    }

    @Transactional
    public View retract(AccessContext actor, UUID projectId, long number, UUID id, long expectedVersion) {
        Supplier<ResourceContext> resource = resource(actor, projectId);
        gate(actor, resource);
        UUID ticket = ticket(actor, projectId, number);
        require(actor, resource);
        tickets.lockForCommentChange(ticket);
        Comment comment = changeable(actor, ticket, id, expectedVersion);
        Instant now = clock.instant();
        Comment retracted = new Comment(id, comment.companyId(), comment.projectId(), ticket, comment.authorId(), comment.body(), comment.createdAt(),
            now, now, actor.userId(), comment.version() + 1);
        repository.update(retracted);
        repository.revision(id, new CommentRevision(repository.lastRevision(id) + 1, CommentRevision.RETRACTED, now, actor.userId(), comment.body()));
        tickets.recordCommentChange(ticket, now, actor.userId(), "retracted:" + id);
        return view(actor, retracted, true, edits(ticket, id));
    }

    // ------------------------------------------------------------------------------------------------ rules

    /** What the caller may do with the notes of the project's tickets. */
    private record Gate(boolean writable) {
    }

    private Supplier<ResourceContext> resource(AccessContext actor, UUID projectId) {
        return projects.resource(actor.companyId(), projectId, actor.userId(), TicketAccess.RESOURCE_TYPE, false);
    }

    /**
     * The caller reads the notes of the project: not a portal account, {@code ticket.read} and the read rule of the field. Anything
     * else answers like a project or ticket that does not exist.
     */
    private Gate gate(AccessContext actor, Supplier<ResourceContext> resource) {
        if (actor.external()) {
            throw ticketNotFound();
        }
        Decision read = permissions.inspect(actor, resource, READ, Set.of(FIELD));
        if (!read.allowed()) {
            throw ApiProblemException.of(404, "project.not_found");
        }
        if (!read.readableFields().contains(FIELD)) {
            throw ticketNotFound();
        }
        Decision write = permissions.inspect(actor, resource, COMMENT, Set.of(FIELD));
        return new Gate(write.allowed() && write.writableFields().contains(FIELD));
    }

    /** The authoritative check of the write right, held until the commit. */
    private void require(AccessContext actor, Supplier<ResourceContext> resource) {
        try {
            permissions.require(actor, resource, COMMENT, Set.of(FIELD), Set.of(FIELD));
        } catch (PermissionDenied denied) {
            throw ApiProblemException.of(403, "auth.forbidden");
        }
    }

    private UUID ticket(AccessContext actor, UUID projectId, long number) {
        return tickets.find(actor.companyId(), projectId, number).orElseThrow(CommentService::ticketNotFound);
    }

    /** The locked note of its author, still standing and at the version the caller saw. */
    private Comment changeable(AccessContext actor, UUID ticket, UUID id, long expectedVersion) {
        Comment comment = repository.lock(ticket, id).orElseThrow(CommentService::commentNotFound);
        if (!comment.authorId().equals(actor.userId())) {
            throw ApiProblemException.of(403, "comments.not_author");
        }
        if (comment.version() != expectedVersion) {
            throw ApiProblemException.of(412, "comments.version_conflict");
        }
        if (comment.retracted()) {
            throw ApiProblemException.of(409, "comments.retracted");
        }
        return comment;
    }

    private int edits(UUID ticket, UUID id) {
        return repository.editCounts(ticket).getOrDefault(id, 0);
    }

    private View view(AccessContext actor, Comment comment, boolean writable, int edits) {
        boolean own = comment.authorId().equals(actor.userId());
        return new View(comment, edits > 0, own, own && writable && !comment.retracted());
    }

    /**
     * The text of a note: line breaks as {@code \n}, no leading or trailing blank space, 1 to {@link #MAX_BODY} characters, and no
     * control character other than the line break and the tab.
     */
    static String body(String raw) {
        List<String> violations = new ArrayList<>();
        String text = raw == null ? "" : raw.replace("\r\n", "\n").replace('\r', '\n').strip();
        if (text.isEmpty() || text.codePointCount(0, text.length()) > MAX_BODY) {
            violations.add("body.invalid");
        } else if (text.codePoints().anyMatch(c -> (c < 0x20 && c != '\n' && c != '\t') || c == 0x7F || (c >= 0x80 && c < 0xA0))) {
            violations.add("body.invalid");
        }
        if (!violations.isEmpty()) {
            throw ApiProblemException.withViolations(400, "request.invalid", violations);
        }
        return text;
    }

    private static ApiProblemException ticketNotFound() {
        return ApiProblemException.of(404, "ticket.not_found");
    }

    private static ApiProblemException commentNotFound() {
        return ApiProblemException.of(404, "comments.not_found");
    }
}
