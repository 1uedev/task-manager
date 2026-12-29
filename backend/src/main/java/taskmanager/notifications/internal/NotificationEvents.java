package taskmanager.notifications.internal;

import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeSet;
import java.util.UUID;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import taskmanager.helpdesk.CustomerAnswered;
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
 * mailed. The person who made the change is never mailed about it. The key of the event (ticket and version, the entry of the
 * answer, the stored stage) with the person is unique, so a repeated processing stores nothing twice.
 */
@Component
class NotificationEvents {
    static final String JOB_KIND = "notifications.send";
    /** At most this many persons of one escalation group are notified; the identifiers are taken in their order. */
    static final int MAX_GROUP_RECIPIENTS = 200;

    private final NotificationRepository repository;
    private final TicketAccess tickets;
    private final GroupDirectory groups;
    private final AccountMails accounts;
    private final Jobs jobs;
    private final Clock clock;

    NotificationEvents(NotificationRepository repository, TicketAccess tickets, GroupDirectory groups, AccountMails accounts, Jobs jobs,
            Clock clock) {
        this.repository = repository;
        this.tickets = tickets;
        this.groups = groups;
        this.accounts = accounts;
        this.jobs = jobs;
        this.clock = clock;
    }

    @EventListener
    @Transactional(propagation = Propagation.REQUIRED)
    void assigned(TicketAssigned event) {
        if (event.assignee() == null || Objects.equals(event.assignee(), event.actor())) {
            return;
        }
        store(event.companyId(), event.projectId(), event.ticketId(), Item.ASSIGNMENT, event.ticketId() + ":" + event.version(),
            List.of(event.assignee()), null, null);
    }

    @EventListener
    @Transactional(propagation = Propagation.REQUIRED)
    void answered(CustomerAnswered event) {
        UUID assignee = tickets.assignee(event.ticketId()).orElse(null);
        if (assignee == null) {
            return;
        }
        store(event.companyId(), event.projectId(), event.ticketId(), Item.ANSWER, event.entryId().toString(), List.of(assignee), null, null);
    }

    @EventListener
    @Transactional(propagation = Propagation.REQUIRED)
    void escalated(EscalationReached event) {
        TreeSet<UUID> members = new TreeSet<>(groups.membersOf(event.companyId(), event.groupId()));
        List<UUID> recipients = new ArrayList<>(members.stream().limit(MAX_GROUP_RECIPIENTS).toList());
        store(event.companyId(), event.projectId(), event.ticketId(), Item.ESCALATION, event.escalationId().toString(), recipients,
            event.groupId(), event.kind() + ":" + event.percent());
    }

    private void store(UUID companyId, UUID projectId, UUID ticketId, String kind, String eventKey, List<UUID> recipients, UUID groupId,
            String detail) {
        Setting setting = repository.setting(companyId);
        if (!setting.enabled(kind) || setting.mailboxId() == null) {
            return;
        }
        var now = clock.instant();
        for (UUID recipient : recipients) {
            boolean reachable = accounts.recipient(recipient).isPresent();
            UUID id = UUID.randomUUID();
            Item item = new Item(id, 0, companyId, projectId, ticketId, kind, eventKey, recipient, groupId, detail,
                reachable ? Item.PENDING : Item.SKIPPED, reachable ? null : "recipient_unavailable", null, 0, now, now, null);
            if (!repository.insert(item) || !reachable) {
                continue;
            }
            UUID job = jobs.enqueue(new NewJob(companyId, JOB_KIND, Map.of("item", id.toString()), id.toString(), null, null));
            repository.attachJob(id, job);
        }
    }
}
