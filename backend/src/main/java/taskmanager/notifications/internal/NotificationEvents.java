package taskmanager.notifications.internal;

import java.time.Clock;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import taskmanager.helpdesk.CustomerAnswered;
import taskmanager.identity.AccessContext;
import taskmanager.identity.AccessContexts;
import taskmanager.identity.AccountMails;
import taskmanager.jobs.Jobs;
import taskmanager.jobs.NewJob;
import taskmanager.permissions.GroupDirectory;
import taskmanager.sla.EscalationReached;
import taskmanager.tickets.TicketAccess;
import taskmanager.tickets.TicketAssigned;

/**
 * Stores the notifications of an event and hands each one to the background (TASK-194, DEC-208). The listeners run in the
 * transaction of the change that published the event, so a notification exists exactly when the change committed: nothing for a
 * rolled back change, nothing lost for a committed one. They only write rows and a job; they never talk to a mail server, so a
 * mail server that is down cannot block a change of a ticket, the mail intake or the SLA watch.
 *
 * <p>A kind that is switched off, or a company without a chosen sender, stores nothing. A person who cannot be written to (no
 * address, deactivated, portal account, unknown) is stored as {@code skipped} so the administration sees why nobody was
 * mailed. The person who caused the event is never mailed about it, for every kind (TASK-196): whoever the event names as its
 * actor and whoever makes the request that publishes it, which also covers a stage of a deadline that a change of that person
 * reached. The key of the event (ticket and version, the entry of the answer, the stored stage) with the person is unique, so a
 * repeated processing stores nothing twice.
 *
 * <p>An escalation addresses at most {@value #MAX_RECIPIENTS} persons. When the group has more reachable members than that, the
 * limit applies after the check of the rights of the profile of the kind (TASK-196, F6): a member without the rights does not
 * take the place of one who has them. Members beyond the limit and rows of persons who cannot be mailed beyond
 * {@value #MAX_SKIPPED} are not stored; the log counts them.
 */
@Component
class NotificationEvents {
    private static final Logger LOG = LoggerFactory.getLogger(NotificationEvents.class);
    static final String JOB_KIND = "notifications.send";
    /** At most this many persons of one event are notified. */
    static final int MAX_RECIPIENTS = 200;
    /** At most this many rows of persons who cannot be mailed are stored for one event, so the administration sees why. */
    static final int MAX_SKIPPED = 200;

    private final NotificationRepository repository;
    private final TicketAccess tickets;
    private final GroupDirectory groups;
    private final AccountMails accounts;
    private final RecipientRights rights;
    private final AccessContexts contexts;
    private final Jobs jobs;
    private final Clock clock;

    NotificationEvents(NotificationRepository repository, TicketAccess tickets, GroupDirectory groups, AccountMails accounts,
            RecipientRights rights, AccessContexts contexts, Jobs jobs, Clock clock) {
        this.repository = repository;
        this.tickets = tickets;
        this.groups = groups;
        this.accounts = accounts;
        this.rights = rights;
        this.contexts = contexts;
        this.jobs = jobs;
        this.clock = clock;
    }

    @EventListener
    @Transactional(propagation = Propagation.REQUIRED)
    void assigned(TicketAssigned event) {
        if (event.assignee() == null) {
            return;
        }
        store(event.companyId(), event.projectId(), event.ticketId(), Item.ASSIGNMENT, event.ticketId() + ":" + event.version(),
            List.of(event.assignee()), null, null, event.actor());
    }

    @EventListener
    @Transactional(propagation = Propagation.REQUIRED)
    void answered(CustomerAnswered event) {
        UUID assignee = tickets.assignee(event.ticketId()).orElse(null);
        if (assignee == null) {
            return;
        }
        store(event.companyId(), event.projectId(), event.ticketId(), Item.ANSWER, event.entryId().toString(), List.of(assignee), null,
            event.portal() ? RecipientRights.PORTAL : RecipientRights.MAIL, event.actor());
    }

    @EventListener
    @Transactional(propagation = Propagation.REQUIRED)
    void escalated(EscalationReached event) {
        store(event.companyId(), event.projectId(), event.ticketId(), Item.ESCALATION, event.escalationId().toString(),
            groups.membersOf(event.companyId(), event.groupId()), event.groupId(), event.kind() + ":" + event.percent(), null);
    }

    /** Who caused the event: the one it names and the one whose request publishes it. */
    private Set<UUID> acting(UUID named) {
        Set<UUID> acting = new HashSet<>();
        if (named != null) {
            acting.add(named);
        }
        contexts.current().map(AccessContext::accountId).ifPresent(acting::add);
        return acting;
    }

    private void store(UUID companyId, UUID projectId, UUID ticketId, String kind, String eventKey, Collection<UUID> candidates, UUID groupId,
            String detail, UUID actor) {
        Setting setting = repository.setting(companyId);
        if (!setting.enabled(kind) || setting.mailboxId() == null) {
            return;
        }
        Set<UUID> acting = acting(actor);
        List<UUID> people = candidates.stream().filter(person -> !acting.contains(person)).distinct().sorted().toList();
        Map<UUID, Boolean> reachable = new LinkedHashMap<>();
        for (UUID person : people) {
            reachable.put(person, accounts.recipient(person).isPresent());
        }
        // The limit counts the persons who may be mailed, so the rights are checked first, and only where the limit can matter.
        boolean checkFirst = reachable.values().stream().filter(Boolean::booleanValue).count() > MAX_RECIPIENTS;
        var now = clock.instant();
        int stored = 0;
        int skipped = 0;
        int dropped = 0;
        for (UUID person : people) {
            String reason = reachable.get(person) ? null : "recipient_unavailable";
            if (reason == null && checkFirst) {
                RecipientRights.Verdict verdict = rights.check(companyId, projectId, person, kind, detail);
                reason = verdict.allowed() ? null : verdict.reason();
            }
            if (reason == null ? stored >= MAX_RECIPIENTS : skipped >= MAX_SKIPPED) {
                dropped++;
                continue;
            }
            UUID id = UUID.randomUUID();
            Item item = new Item(id, 0, companyId, projectId, ticketId, kind, eventKey, person, groupId, detail,
                reason == null ? Item.PENDING : Item.SKIPPED, reason, null, 0, now, now, null, null, null);
            if (!repository.insert(item)) {
                continue;
            }
            if (reason == null) {
                stored++;
                UUID job = jobs.enqueue(new NewJob(companyId, JOB_KIND, Map.of("item", id.toString()), id.toString(), null, null));
                repository.attachJob(id, job);
            } else {
                skipped++;
            }
        }
        if (dropped > 0) {
            LOG.info("Event {} of kind {} addressed {} persons; {} were not stored beyond the limits of {} mails and {} skipped rows",
                eventKey, kind, people.size(), dropped, MAX_RECIPIENTS, MAX_SKIPPED);
        }
    }
}
