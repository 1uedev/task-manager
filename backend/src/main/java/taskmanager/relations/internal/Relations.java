package taskmanager.relations.internal;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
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
import taskmanager.projects.ProjectConfiguration;
import taskmanager.tickets.TicketAccess;
import taskmanager.tickets.TicketRelationViews;
import taskmanager.wiki.WikiPages;

/**
 * Relations between tickets and links of tickets with wiki pages (TASK-193, DEC-207).
 *
 * <p>Three kinds join two tickets of one company, which may lie in different projects: "related to" (symmetric), "blocks" and
 * "duplicate of". Each is stored once and shown on both tickets, from the side of each with its own wording: {@code related},
 * {@code blocks}, {@code blocked_by}, {@code duplicate_of} and {@code has_duplicate}. A ticket carries at most {@link #LIMIT}
 * relations to tickets and, separately, {@link #LIMIT} links with wiki pages. "blocks" and "duplicate of" never form a cycle,
 * a ticket is the duplicate of at most one ticket, and nothing ever changes the status of a ticket or blocks a transition: a
 * relation is information.
 *
 * <p>Rules, in the order the code applies them:
 * <ol>
 *   <li>Only internal accounts act; a portal account is refused.</li>
 *   <li>Seeing and changing the relations of a ticket needs {@code ticket.read} there and the read or write rule of the field
 *       {@code relations}; a change needs {@code ticket.edit}. The other ticket must be readable with {@code ticket.read}
 *       in its project; one that is not is treated like an unknown one when linking, and is neither shown nor counted in any
 *       view, and its history entries are left out. So a relation is visible only to a person who may read both sides.</li>
 *   <li>A page is linked only when it belongs to the project of the ticket, the person may read it ({@code wiki.read}), it is
 *       not archived and has a published version. The link of a page the person may no longer read is shown without a title,
 *       an archived page with a mark and its title only for people with {@code wiki.publish} like the wiki module itself
 *       (TASK-200, DEC-210); removing a link needs no right on the page.</li>
 * </ol>
 *
 * <p>Locks, in this order: the rights of the edited ticket and of the other ticket (held until the commit), the company wide
 * advisory lock of relation changes (so the check for cycles and the limits cannot be passed by two changes at once), then the
 * ticket rows {@code FOR SHARE} in the order of their identifiers, so two changes of the same pair never wait for each other
 * crosswise. The history entries on both tickets leave their versions as they are.
 */
@Service
public class Relations implements TicketRelationViews {
    public static final int LIMIT = 50;
    static final String READ = "ticket.read";
    static final String EDIT = "ticket.edit";
    static final String WIKI_KIND = "wiki";

    /** The five ways a relation is read from one ticket. */
    static final Set<String> DIRECTIONS = Set.of("related", "blocks", "blocked_by", "duplicate_of", "has_duplicate");

    private final RelationRepository repository;
    private final ProjectAccess projects;
    private final Permissions permissions;
    private final TicketAccess tickets;
    private final WikiPages wiki;
    private final Clock clock;

    Relations(RelationRepository repository, ProjectAccess projects, Permissions permissions, TicketAccess tickets, WikiPages wiki, Clock clock) {
        this.repository = repository;
        this.projects = projects;
        this.permissions = permissions;
        this.tickets = tickets;
        this.wiki = wiki;
        this.clock = clock;
    }

    // ------------------------------------------------------------------------------------------------ views

    /** A ticket on the other end of a relation, as the caller may see it: title and status only with their read rules. */
    public record Counterpart(UUID ticketId, UUID projectId, long number, String key, String title, String status, String statusName, boolean done) {
    }

    /** One relation of a ticket seen from that ticket. */
    public record RelationView(UUID id, String direction, Counterpart ticket, Instant linkedAt, UUID linkedBy) {
    }

    /** A linked page; {@code title} is {@code null} when the page is not available to the caller or has no published version. */
    public record PageView(UUID pageId, String title, boolean archived, boolean available, Instant linkedAt, UUID linkedBy) {
    }

    /** The field "Beziehungen" of one ticket. Without the read rule of {@code relations} the lists are empty. */
    public record TicketRelations(UUID ticketId, boolean read, boolean edit, int blocked, List<RelationView> relations, List<PageView> pages) {
    }

    /** A ticket linked with a wiki page, as the caller may see it. */
    public record PageTicket(Counterpart ticket, Instant linkedAt) {
    }

    public record PageTickets(UUID pageId, List<PageTicket> tickets) {
    }

    // ------------------------------------------------------------------------------------------------ reading

    @Transactional
    public TicketRelations ofTicket(AccessContext actor, UUID projectId, long number, String language) {
        Subject subject = subject(actor, projectId, number, false);
        return view(actor, subject, language);
    }

    /** The tickets linked with a wiki page that the caller may read, for the section "Tickets" of the page. */
    @Transactional
    public PageTickets ofPage(AccessContext actor, UUID pageId) {
        internal(actor);
        UUID projectId = wiki.readableProject(actor, pageId).orElseThrow(Relations::pageNotFound);
        Readers readers = new Readers(actor);
        List<PageTicket> shown = new ArrayList<>();
        for (RelationRepository.WikiLink link : repository.ticketsOfPage(actor.companyId(), pageId)) {
            Optional<Counterpart> ticket = readers.counterpart(link.ticketId(), true, true);
            // The page belongs to the project of the ticket; a link across projects cannot exist.
            if (ticket.isPresent() && ticket.get().projectId().equals(projectId)) {
                shown.add(new PageTicket(ticket.get(), link.linkedAt()));
            }
        }
        shown.sort(Comparator.comparing((PageTicket item) -> item.ticket().key()).thenComparingLong(item -> item.ticket().number()));
        return new PageTickets(pageId, List.copyOf(shown));
    }

    // ------------------------------------------------------------------------------------------------ changes

    /** Relates the ticket with this number to another ticket; {@code direction} says how the edited ticket stands to it. */
    @Transactional
    public TicketRelations add(AccessContext actor, UUID projectId, long number, String direction, UUID otherId, String language) {
        List<String> violations = new ArrayList<>();
        if (direction == null || !DIRECTIONS.contains(direction)) {
            violations.add("kind.invalid");
        }
        if (otherId == null) {
            violations.add("ticketId.invalid");
        }
        if (!violations.isEmpty()) {
            throw ApiProblemException.withViolations(400, "request.invalid", violations);
        }
        Subject subject = subject(actor, projectId, number, true);
        if (otherId.equals(subject.id())) {
            throw invalid("ticketId.self");
        }
        Optional<TicketAccess.Location> location = tickets.locate(otherId).filter(found -> found.companyId().equals(actor.companyId()));
        // A ticket the caller may not read is as good as unknown: neither its existence nor a limit or cycle is told.
        if (location.isEmpty() || !readable(actor, location.get().projectId())) {
            throw invalid("ticketId.unknown");
        }
        try {
            permissions.require(actor, resource(actor, subject.projectId()), EDIT, Set.of(), Set.of(TicketAccess.RELATIONS_FIELD));
            permissions.require(actor, resource(actor, location.get().projectId()), READ, Set.of(), Set.of());
        } catch (PermissionDenied denied) {
            throw forbidden();
        }
        String kind = kindOf(direction);
        boolean forward = !"blocked_by".equals(direction) && !"has_duplicate".equals(direction);
        UUID from = forward ? subject.id() : otherId;
        UUID to = forward ? otherId : subject.id();
        if ("related".equals(kind) && compare(from, to) > 0) {
            UUID swapped = from;
            from = to;
            to = swapped;
        }
        lock(actor, subject.id(), otherId);
        if (repository.exists(kind, from, to)) {
            throw ApiProblemException.of(409, "relation.exists");
        }
        if (repository.count(subject.id()) >= LIMIT || repository.count(otherId) >= LIMIT) {
            throw ApiProblemException.of(409, "relation.too_many");
        }
        if ("duplicate_of".equals(kind) && repository.hasOriginal(from)) {
            throw ApiProblemException.of(409, "relation.has_original");
        }
        if (!"related".equals(kind) && repository.reaches(kind, to, from)) {
            throw ApiProblemException.of(409, "relation.cycle");
        }
        Instant now = clock.instant();
        RelationRepository.Relation relation = new RelationRepository.Relation(UUID.randomUUID(), actor.companyId(), kind, from, to, now, actor.userId());
        repository.insert(relation);
        record(subject.id(), otherId, relation, now, actor, false);
        return view(actor, subject, language);
    }

    /** Removes a relation of the ticket; it can be removed from either of its two tickets. */
    @Transactional
    public TicketRelations remove(AccessContext actor, UUID projectId, long number, UUID relationId, String language) {
        Subject subject = subject(actor, projectId, number, true);
        RelationRepository.Relation relation = repository.find(actor.companyId(), relationId).filter(found -> involves(found, subject.id()))
            .orElseThrow(Relations::relationNotFound);
        UUID otherId = other(relation, subject.id());
        Optional<TicketAccess.Location> location = tickets.locate(otherId);
        // A relation whose other ticket the caller may not read is not shown, so it does not exist for the caller either.
        if (location.isEmpty() || !readable(actor, location.get().projectId())) {
            throw relationNotFound();
        }
        try {
            permissions.require(actor, resource(actor, subject.projectId()), EDIT, Set.of(), Set.of(TicketAccess.RELATIONS_FIELD));
            permissions.require(actor, resource(actor, location.get().projectId()), READ, Set.of(), Set.of());
        } catch (PermissionDenied denied) {
            throw forbidden();
        }
        lock(actor, subject.id(), otherId);
        RelationRepository.Relation current = repository.find(actor.companyId(), relationId).orElseThrow(Relations::relationNotFound);
        repository.delete(current.id());
        record(subject.id(), otherId, current, clock.instant(), actor, true);
        return view(actor, subject, language);
    }

    /** Links the ticket with a wiki page of its project. */
    @Transactional
    public TicketRelations linkPage(AccessContext actor, UUID projectId, long number, UUID pageId, String language) {
        if (pageId == null) {
            throw invalid("pageId.invalid");
        }
        Subject subject = subject(actor, projectId, number, true);
        WikiPages.PageInfo page = wiki.pages(actor, subject.projectId(), List.of(pageId), language).get(pageId);
        if (page == null || page.archived() || page.title() == null) {
            throw invalid("pageId.unknown");
        }
        try {
            permissions.require(actor, resource(actor, subject.projectId()), EDIT, Set.of(), Set.of(TicketAccess.RELATIONS_FIELD));
        } catch (PermissionDenied denied) {
            throw forbidden();
        }
        repository.lockCompany(actor.companyId());
        tickets.lockForRelationChange(subject.id());
        if (repository.wikiLinked(subject.id(), pageId)) {
            throw ApiProblemException.of(409, "relation.exists");
        }
        if (repository.wikiCount(subject.id()) >= LIMIT) {
            throw ApiProblemException.of(409, "relation.too_many");
        }
        Instant now = clock.instant();
        repository.insert(new RelationRepository.WikiLink(subject.id(), pageId, actor.companyId(), now, actor.userId()));
        tickets.recordRelationChange(subject.id(), now, actor.userId(), null, pageValue(pageId, page.title()));
        return view(actor, subject, language);
    }

    /** Removes the link of a page; it needs no right on the page, so the link of an archived or hidden page can be removed. */
    @Transactional
    public TicketRelations unlinkPage(AccessContext actor, UUID projectId, long number, UUID pageId, String language) {
        Subject subject = subject(actor, projectId, number, true);
        if (!repository.wikiLinked(subject.id(), pageId)) {
            throw relationNotFound();
        }
        try {
            permissions.require(actor, resource(actor, subject.projectId()), EDIT, Set.of(), Set.of(TicketAccess.RELATIONS_FIELD));
        } catch (PermissionDenied denied) {
            throw forbidden();
        }
        repository.lockCompany(actor.companyId());
        tickets.lockForRelationChange(subject.id());
        if (!repository.wikiLinked(subject.id(), pageId)) {
            throw relationNotFound();
        }
        WikiPages.PageInfo page = wiki.pages(actor, subject.projectId(), List.of(pageId), language).get(pageId);
        repository.deleteWiki(subject.id(), pageId);
        tickets.recordRelationChange(subject.id(), clock.instant(), actor.userId(), pageValue(pageId, page == null || page.title() == null ? "" : page.title()),
            null);
        return view(actor, subject, language);
    }

    // ------------------------------------------------------------------------------------------------ ports of the tickets module

    @Override
    @Transactional
    public Optional<String> historyValue(AccessContext actor, String value) {
        Parsed parsed = parse(value);
        if (parsed == null || actor.external()) {
            return Optional.empty();
        }
        if (WIKI_KIND.equals(parsed.kind())) {
            // The entry stays, the title only for a reader of the page.
            return Optional.of(wiki.readableProject(actor, parsed.id()).isPresent() ? value : pageValue(parsed.id(), ""));
        }
        Optional<Counterpart> ticket = new Readers(actor).counterpart(parsed.id(), false, false);
        return ticket.isPresent() ? Optional.of(value) : Optional.empty();
    }

    @Override
    @Transactional
    public Map<UUID, Integer> openBlockers(AccessContext actor, UUID projectId, Collection<UUID> ticketIds) {
        Map<UUID, Integer> open = new HashMap<>();
        if (actor.external() || ticketIds.isEmpty()) {
            return open;
        }
        Readers readers = new Readers(actor);
        for (RelationRepository.Relation relation : repository.blockersOf(actor.companyId(), ticketIds)) {
            Optional<Counterpart> blocker = readers.counterpart(relation.from(), true, false);
            if (blocker.isPresent() && !blocker.get().done()) {
                open.merge(relation.to(), 1, Integer::sum);
            }
        }
        return open;
    }

    // ------------------------------------------------------------------------------------------------ helpers

    /** The edited or read ticket with the rules of the caller for the field {@code relations}. */
    private record Subject(UUID id, UUID projectId, long number, boolean readable, boolean writable) {
    }

    private Subject subject(AccessContext actor, UUID projectId, long number, boolean change) {
        internal(actor);
        Supplier<ResourceContext> resource = resource(actor, projectId);
        Decision read = permissions.inspect(actor, resource, READ, Set.of(TicketAccess.RELATIONS_FIELD));
        if (!read.allowed()) {
            throw ApiProblemException.of(404, "project.not_found");
        }
        UUID id = tickets.find(actor.companyId(), projectId, number).orElseThrow(() -> ApiProblemException.of(404, "ticket.not_found"));
        Decision edit = permissions.inspect(actor, resource, EDIT, Set.of(TicketAccess.RELATIONS_FIELD));
        boolean writable = edit.allowed() && edit.writableFields().contains(TicketAccess.RELATIONS_FIELD);
        if (change && !writable) {
            throw forbidden();
        }
        return new Subject(id, projectId, number, read.readableFields().contains(TicketAccess.RELATIONS_FIELD), writable);
    }

    private TicketRelations view(AccessContext actor, Subject subject, String language) {
        if (!subject.readable()) {
            return new TicketRelations(subject.id(), false, false, 0, List.of(), List.of());
        }
        Readers readers = new Readers(actor);
        List<RelationView> relations = new ArrayList<>();
        int blocked = 0;
        for (RelationRepository.Relation relation : repository.relationsOf(actor.companyId(), subject.id())) {
            Optional<Counterpart> ticket = readers.counterpart(other(relation, subject.id()), true, false);
            if (ticket.isEmpty()) {
                continue;
            }
            String direction = direction(relation, subject.id());
            if ("blocked_by".equals(direction) && !ticket.get().done()) {
                blocked++;
            }
            relations.add(new RelationView(relation.id(), direction, ticket.get(), relation.createdAt(), relation.createdBy()));
        }
        List<RelationRepository.WikiLink> links = repository.wikiLinks(actor.companyId(), subject.id());
        Map<UUID, WikiPages.PageInfo> infos = wiki.pages(actor, subject.projectId(), links.stream().map(RelationRepository.WikiLink::pageId).toList(),
            language);
        List<PageView> pages = new ArrayList<>();
        for (RelationRepository.WikiLink link : links) {
            WikiPages.PageInfo info = infos.get(link.pageId());
            pages.add(new PageView(link.pageId(), info == null ? null : info.title(), info != null && info.archived(), info != null && info.title() != null,
                link.linkedAt(), link.linkedBy()));
        }
        return new TicketRelations(subject.id(), true, subject.writable(), blocked, List.copyOf(relations), List.copyOf(pages));
    }

    /** Takes the locks of a change of the pair in their fixed order, see the class comment. */
    private void lock(AccessContext actor, UUID first, UUID second) {
        repository.lockCompany(actor.companyId());
        if (compare(first, second) <= 0) {
            tickets.lockForRelationChange(first);
            tickets.lockForRelationChange(second);
        } else {
            tickets.lockForRelationChange(second);
            tickets.lockForRelationChange(first);
        }
    }

    /** Records the change in the history of both tickets, each with the wording of its own side. */
    private void record(UUID edited, UUID other, RelationRepository.Relation relation, Instant at, AccessContext actor, boolean removed) {
        String editedValue = ticketValue(direction(relation, edited), other);
        String otherValue = ticketValue(direction(relation, other), edited);
        // The ticket with the smaller identifier first, as the locks were taken.
        if (compare(edited, other) <= 0) {
            history(edited, at, actor, editedValue, removed);
            history(other, at, actor, otherValue, removed);
        } else {
            history(other, at, actor, otherValue, removed);
            history(edited, at, actor, editedValue, removed);
        }
    }

    private void history(UUID ticketId, Instant at, AccessContext actor, String value, boolean removed) {
        tickets.recordRelationChange(ticketId, at, actor.userId(), removed ? value : null, removed ? null : value);
    }

    private String ticketValue(String direction, UUID counterpart) {
        TicketAccess.Location location = tickets.locate(counterpart).orElseThrow();
        return direction + ":" + counterpart + ":" + key(location);
    }

    private String key(TicketAccess.Location location) {
        return projects.key(location.projectId()).orElse("") + "-" + location.number();
    }

    static String pageValue(UUID pageId, String title) {
        return WIKI_KIND + ":" + pageId + ":" + title;
    }

    private record Parsed(String kind, UUID id) {
    }

    /** {@code kind:identifier:label}; the label is the key of a ticket or the title of a page and may contain colons. */
    private static Parsed parse(String value) {
        if (value == null) {
            return null;
        }
        String[] parts = value.split(":", 3);
        if (parts.length != 3 || !(WIKI_KIND.equals(parts[0]) || DIRECTIONS.contains(parts[0]))) {
            return null;
        }
        try {
            return new Parsed(parts[0], UUID.fromString(parts[1]));
        } catch (IllegalArgumentException invalid) {
            return null;
        }
    }

    /**
     * The order of identifiers as PostgreSQL compares them, byte by byte unsigned, which is the order of their text form;
     * {@link UUID#compareTo} compares signed numbers and differs. The check constraint of the table and the lock order use it.
     */
    static int compare(UUID first, UUID second) {
        return first.toString().compareTo(second.toString());
    }

    private static String kindOf(String direction) {
        return switch (direction) {
            case "related" -> "related";
            case "blocks", "blocked_by" -> "blocks";
            default -> "duplicate_of";
        };
    }

    private static String direction(RelationRepository.Relation relation, UUID ticketId) {
        boolean from = relation.from().equals(ticketId);
        return switch (relation.kind()) {
            case "related" -> "related";
            case "blocks" -> from ? "blocks" : "blocked_by";
            default -> from ? "duplicate_of" : "has_duplicate";
        };
    }

    private static boolean involves(RelationRepository.Relation relation, UUID ticketId) {
        return relation.from().equals(ticketId) || relation.to().equals(ticketId);
    }

    private static UUID other(RelationRepository.Relation relation, UUID ticketId) {
        return relation.from().equals(ticketId) ? relation.to() : relation.from();
    }

    private boolean readable(AccessContext actor, UUID projectId) {
        return permissions.inspect(actor, resource(actor, projectId), READ, Set.of()).allowed();
    }

    private Supplier<ResourceContext> resource(AccessContext actor, UUID projectId) {
        return projects.resource(actor.companyId(), projectId, actor.userId(), TicketAccess.RESOURCE_TYPE, false);
    }

    private static void internal(AccessContext actor) {
        if (actor.external()) {
            throw forbidden();
        }
    }

    /**
     * The rights of the caller for the tickets on the other end, asked once per project. {@code details}: title and status are
     * added where the read rules allow; a ticket is {@code done} only with a readable status of the category done.
     * {@code relationsRule}: the read rule of the field {@code relations} is needed too, as for the tickets of a wiki page.
     */
    private final class Readers {
        private final AccessContext actor;
        private final Map<UUID, Decision> decisions = new HashMap<>();
        private final Map<UUID, ProjectConfiguration> configurations = new HashMap<>();
        private final Set<UUID> missing = new HashSet<>();

        Readers(AccessContext actor) {
            this.actor = actor;
        }

        Optional<Counterpart> counterpart(UUID ticketId, boolean details, boolean relationsRule) {
            Optional<TicketAccess.Location> location = tickets.locate(ticketId).filter(found -> found.companyId().equals(actor.companyId()));
            if (location.isEmpty()) {
                return Optional.empty();
            }
            UUID projectId = location.get().projectId();
            Decision read = decisions.computeIfAbsent(projectId,
                id -> permissions.inspect(actor, resource(actor, id), READ, Set.of("title", "status", TicketAccess.RELATIONS_FIELD)));
            if (!read.allowed() || (relationsRule && !read.readableFields().contains(TicketAccess.RELATIONS_FIELD))) {
                return Optional.empty();
            }
            String title = null;
            String status = null;
            String statusName = null;
            boolean done = false;
            if (details) {
                if (read.readableFields().contains("title")) {
                    title = tickets.title(ticketId).orElse(null);
                }
                if (read.readableFields().contains("status")) {
                    status = tickets.state(ticketId).map(TicketAccess.State::status).orElse(null);
                    String current = status;
                    ProjectConfiguration.Status known = current == null ? null : configuration(projectId).flatMap(configuration ->
                        configuration.statuses().stream().filter(candidate -> candidate.key().equals(current)).findFirst()).orElse(null);
                    statusName = known == null ? null : known.name();
                    done = known != null && ProjectConfiguration.CATEGORY_DONE.equals(known.category());
                }
            }
            return Optional.of(new Counterpart(ticketId, projectId, location.get().number(), key(location.get()), title, status, statusName, done));
        }

        private Optional<ProjectConfiguration> configuration(UUID projectId) {
            if (configurations.containsKey(projectId)) {
                return Optional.of(configurations.get(projectId));
            }
            if (missing.contains(projectId)) {
                return Optional.empty();
            }
            Optional<ProjectConfiguration> found = projects.currentConfigurationVersion(projectId).flatMap(version -> projects.configuration(projectId, version));
            found.ifPresentOrElse(configuration -> configurations.put(projectId, configuration), () -> missing.add(projectId));
            return found;
        }
    }

    private static ApiProblemException invalid(String violation) {
        return ApiProblemException.withViolations(400, "request.invalid", List.of(violation));
    }

    private static ApiProblemException forbidden() {
        return ApiProblemException.of(403, "auth.forbidden");
    }

    private static ApiProblemException relationNotFound() {
        return ApiProblemException.of(404, "relation.not_found");
    }

    private static ApiProblemException pageNotFound() {
        return ApiProblemException.of(404, "relation.page_not_found");
    }
}
