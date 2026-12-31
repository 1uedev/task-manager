package taskmanager.notifications.internal;

import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Component;
import taskmanager.permissions.Decision;
import taskmanager.permissions.Permissions;
import taskmanager.projects.ProjectAccess;
import taskmanager.tickets.TicketAccess;

/**
 * The rights a person needs to be mailed about an event (TASK-196, findings F1 of the Codex and F2 of the Claude review of
 * TASK-194): exactly the rights with which the application shows the person that information itself. A mail never tells more
 * than the application tells the person who gets it.
 *
 * <ul>
 *   <li>{@code assignment}: the action {@code ticket.read} with the read rule of {@code assignee}; the title in the mail needs the read rule of {@code title}.</li>
 *   <li>{@code answer} by mail: as for the list of new customer answers and the reply, the action {@code helpdesk.reply} and
 *       {@code ticket.read} with the read rules of {@code mail} and {@code contact}.</li>
 *   <li>{@code answer} of the customer portal: as for the conversation in the ticket, {@code ticket.read} with the read rule
 *       of {@code mail}.</li>
 *   <li>{@code escalation}: as for the list "SLA Eskalationen" and the hint at the ticket, {@code ticket.read} with the read
 *       rules of {@code customer} and {@code priority}.</li>
 * </ul>
 *
 * The check is the locking {@link Permissions#inspectAccount}: it needs a transaction and holds its locks until the commit, so
 * everything the caller reads afterwards is read under the same locks.
 */
@Component
class RecipientRights {
    private static final String READ = "ticket.read";
    private static final String REPLY = "helpdesk.reply";
    static final String TITLE = "title";
    /** The field a mail about an assignment tells: the application shows who is responsible only to a reader of it. */
    static final String ASSIGNEE = "assignee";
    /** The kind of answer in {@link Item#detail()}: a mail or a post of the portal. */
    static final String PORTAL = "portal";
    static final String MAIL = "mail";

    /** The answer: whether the person may be mailed, the reason when not, and whether the mail may name the title. */
    record Verdict(boolean allowed, String reason, boolean title) {
        static Verdict no(String reason) {
            return new Verdict(false, reason, false);
        }
    }

    private final Permissions permissions;
    private final ProjectAccess projects;

    RecipientRights(Permissions permissions, ProjectAccess projects) {
        this.permissions = permissions;
        this.projects = projects;
    }

    Verdict check(UUID companyId, UUID projectId, UUID person, String kind, String detail) {
        return switch (kind) {
            case Item.ASSIGNMENT -> {
                Decision read = read(companyId, projectId, person, Set.of(TITLE, ASSIGNEE));
                yield read.allowed() && read.readableFields().contains(ASSIGNEE)
                    ? new Verdict(true, null, read.readableFields().contains(TITLE)) : Verdict.no("no_read_right");
            }
            case Item.ESCALATION -> {
                Decision read = read(companyId, projectId, person, Set.of(TITLE, TicketAccess.CUSTOMER_FIELD, TicketAccess.PRIORITY_FIELD));
                if (!read.allowed()) {
                    yield Verdict.no("no_read_right");
                }
                yield read.readableFields().containsAll(Set.of(TicketAccess.CUSTOMER_FIELD, TicketAccess.PRIORITY_FIELD))
                    ? new Verdict(true, null, read.readableFields().contains(TITLE)) : Verdict.no("no_deadline_right");
            }
            case Item.ANSWER -> PORTAL.equals(detail) ? portalAnswer(companyId, projectId, person) : mailAnswer(companyId, projectId, person);
            default -> Verdict.no("kind_unknown");
        };
    }

    private Verdict mailAnswer(UUID companyId, UUID projectId, UUID person) {
        Set<String> fields = Set.of(TITLE, TicketAccess.MAIL_FIELD, TicketAccess.CONTACT_FIELD);
        Decision read = read(companyId, projectId, person, fields);
        if (!read.allowed()) {
            return Verdict.no("no_read_right");
        }
        if (!read.readableFields().containsAll(Set.of(TicketAccess.MAIL_FIELD, TicketAccess.CONTACT_FIELD))) {
            return Verdict.no("no_answer_right");
        }
        Decision reply = permissions.inspectAccount(companyId, person, resource(companyId, projectId, person), REPLY, Set.of());
        return reply.allowed() ? new Verdict(true, null, read.readableFields().contains(TITLE)) : Verdict.no("no_answer_right");
    }

    private Verdict portalAnswer(UUID companyId, UUID projectId, UUID person) {
        Decision read = read(companyId, projectId, person, Set.of(TITLE, TicketAccess.MAIL_FIELD));
        if (!read.allowed()) {
            return Verdict.no("no_read_right");
        }
        return read.readableFields().contains(TicketAccess.MAIL_FIELD) ? new Verdict(true, null, read.readableFields().contains(TITLE))
            : Verdict.no("no_answer_right");
    }

    private Decision read(UUID companyId, UUID projectId, UUID person, Set<String> fields) {
        return permissions.inspectAccount(companyId, person, resource(companyId, projectId, person), READ, fields);
    }

    private java.util.function.Supplier<taskmanager.permissions.ResourceContext> resource(UUID companyId, UUID projectId, UUID person) {
        return projects.resource(companyId, projectId, person, TicketAccess.RESOURCE_TYPE, false);
    }
}
