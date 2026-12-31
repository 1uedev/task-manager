package taskmanager.notifications.internal;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import taskmanager.appearance.MailTemplates;
import taskmanager.helpdesk.NotificationMail;
import taskmanager.identity.AccountMails;
import taskmanager.jobs.JobExecution;
import taskmanager.jobs.JobFailure;
import taskmanager.jobs.JobHandler;
import taskmanager.permissions.GroupDirectory;
import taskmanager.projects.ProjectAccess;
import taskmanager.tickets.TicketAccess;

/**
 * Sends a stored notification (TASK-194, DEC-208) as the job {@code notifications.send}.
 *
 * <p>The first transaction of an attempt locks the notification and decides whether a mail goes out now. It checks again
 * everything that may have changed since the event: the switch of the kind, the chosen sender, that the person can still be
 * written to, that the ticket is still theirs (assignment and answer) or the group still theirs (escalation), and above all the
 * read right for the ticket with the rights valid now, for the person themselves and not for whoever caused the event. A
 * condition that no longer holds ends the notification as {@code skipped} with its reason. The title of the ticket goes into the
 * mail only when the person may read the field {@code title}. Then the notification is marked {@code sending}, the mail goes out
 * and a third step records the outcome, exactly like a reply of the helpdesk:
 * <ul>
 *   <li>accepted: {@code sent};</li>
 *   <li>certainly not accepted and worth another try: back to {@code pending}, the job runs again after its delay, after the
 *       last attempt {@code failed};</li>
 *   <li>certainly not accepted for good: {@code failed};</li>
 *   <li>handed over without an answer: {@code uncertain}.</li>
 * </ul>
 * An attempt that finds the notification still {@code sending} comes after one whose outcome was lost and records
 * {@code uncertain} without sending: nothing is ever sent twice by itself. An outcome is recorded only while the notification
 * still belongs to the job of the attempt. The log names the notification and the code, never an address or the text of the mail
 * server.
 */
@Component
class NotificationSender implements JobHandler {
    private static final Logger LOG = LoggerFactory.getLogger(NotificationSender.class);

    private final NotificationRepository repository;
    private final NotificationMail mail;
    private final AccountMails accounts;
    private final RecipientRights rights;
    private final ProjectAccess projects;
    private final TicketAccess tickets;
    private final GroupDirectory groups;
    private final MailTemplates templates;
    private final Clock clock;
    private final TransactionTemplate transaction;

    NotificationSender(NotificationRepository repository, NotificationMail mail, AccountMails accounts, RecipientRights rights,
            ProjectAccess projects, TicketAccess tickets, GroupDirectory groups, MailTemplates templates, Clock clock,
            PlatformTransactionManager transactions) {
        this.repository = repository;
        this.mail = mail;
        this.accounts = accounts;
        this.rights = rights;
        this.projects = projects;
        this.tickets = tickets;
        this.groups = groups;
        this.templates = templates;
        this.clock = clock;
        this.transaction = new TransactionTemplate(transactions);
    }

    @Override
    public String kind() {
        return NotificationEvents.JOB_KIND;
    }

    /** Longer than one answer of the SMTP server may take; the attempt records its outcome itself in any case. */
    @Override
    public Duration timeout() {
        return Duration.ofMinutes(10);
    }

    /** Both senders share one group: together they never occupy every worker thread of an executor (TASK-196). */
    @Override
    public String concurrencyGroup() {
        return "mail.send";
    }

    /** What an attempt does after the first transaction: send this mail through this mailbox, or nothing. */
    private record Prepared(UUID companyId, UUID mailboxId, NotificationMail.Mail mail) {
    }

    @Override
    public void handle(JobExecution execution) {
        UUID itemId;
        try {
            itemId = UUID.fromString(execution.payload().getOrDefault("item", ""));
        } catch (IllegalArgumentException invalid) {
            throw JobFailure.permanent("notifications.item_unknown", "The job names no notification", invalid);
        }
        Optional<Prepared> prepared = transaction.execute(status -> prepare(execution, itemId));
        if (prepared.isEmpty()) {
            return;
        }
        Prepared work = prepared.get();
        try {
            mail.send(work.companyId(), work.mailboxId(), work.mail());
        } catch (NotificationMail.Failure failure) {
            LOG.info("Notification {} was not sent in attempt {} of {}: {}", itemId, execution.attempt(), execution.maxAttempts(), failure.code());
            if (!failure.certain()) {
                finish(itemId, execution.id(), Item.UNCERTAIN, failure.code(), null);
                throw JobFailure.permanent(failure.code(), "The mail server may have accepted the notification", null);
            }
            if (failure.permanent() || execution.attempt() >= execution.maxAttempts()) {
                finish(itemId, execution.id(), Item.FAILED, failure.code(), null);
                throw JobFailure.permanent(failure.code(), "The notification was not sent", null);
            }
            finish(itemId, execution.id(), Item.PENDING, failure.code(), null);
            throw JobFailure.retryable(failure.code(), "The notification was not sent yet", null);
        }
        finish(itemId, execution.id(), Item.SENT, null, clock.instant());
    }

    /**
     * Locks the notification and decides whether this attempt sends: only a pending one that belongs to this job. A notification
     * found in {@code sending} becomes uncertain.
     */
    private Optional<Prepared> prepare(JobExecution execution, UUID itemId) {
        Item item = repository.lock(itemId).orElse(null);
        if (item == null || (item.jobId() != null && !item.jobId().equals(execution.id()))) {
            return Optional.empty();
        }
        Instant now = clock.instant();
        if (item.state().equals(Item.SENDING)) {
            LOG.warn("Notification {} was handed over before without a recorded outcome; it is uncertain and not sent again", itemId);
            repository.state(itemId, Item.UNCERTAIN, "notifications.send_interrupted", false, null, now);
            return Optional.empty();
        }
        if (!item.state().equals(Item.PENDING)) {
            return Optional.empty();
        }
        // The locks come first (TASK-196, F2 of the Codex review): the rights lock and the lock of the account of the recipient are
        // held until the commit, and everything below is read under them: the switch, the sender, the address, the assignee, the
        // membership of the group and the title. A change of one of them waits for this transaction or is seen by it.
        TicketAccess.Location located = tickets.locate(item.ticketId()).orElse(null);
        if (located == null) {
            return skip(item, "ticket_unavailable", now);
        }
        RecipientRights.Verdict verdict = rights.check(item.companyId(), located.projectId(), item.recipientId(), item.kind(), item.detail());
        Setting setting = repository.setting(item.companyId());
        if (!setting.enabled(item.kind())) {
            return skip(item, "switched_off", now);
        }
        NotificationMail.Sender sender = setting.mailboxId() == null ? null : mail.sender(item.companyId(), setting.mailboxId()).orElse(null);
        if (sender == null) {
            return skip(item, "no_sender", now);
        }
        AccountMails.Recipient recipient = accounts.recipient(item.recipientId()).orElse(null);
        if (recipient == null) {
            return skip(item, "recipient_unavailable", now);
        }
        TicketAccess.Location where = tickets.locate(item.ticketId()).orElse(null);
        String projectKey = where == null || !where.projectId().equals(located.projectId()) ? null : projects.key(where.projectId()).orElse(null);
        if (projectKey == null) {
            return skip(item, "ticket_unavailable", now);
        }
        if (!stillTheirs(item)) {
            return skip(item, item.kind().equals(Item.ESCALATION) ? "no_longer_in_group" : "no_longer_assigned", now);
        }
        if (!verdict.allowed()) {
            return skip(item, verdict.reason(), now);
        }
        String title = verdict.title() ? tickets.title(item.ticketId()).orElse(null) : null;
        String ticketKey = projectKey + "-" + where.number();
        String link = templates.applicationUrl().map(url -> url.replaceAll("/+$", "") + "/#/projects/" + where.projectId() + "/tickets/" + where.number())
            .orElse(null);
        NotificationText.Mail text = NotificationText.build(item.kind(), setting.language(), ticketKey, title, item.detail(), link);
        repository.state(itemId, Item.SENDING, null, true, null, now);
        repository.attachJob(itemId, execution.id());
        return Optional.of(new Prepared(item.companyId(), sender.id(),
            new NotificationMail.Mail(recipient.address(), recipient.name(), text.subject(), text.text())));
    }

    private Optional<Prepared> skip(Item item, String reason, Instant now) {
        LOG.info("Notification {} is not sent: {}", item.id(), reason);
        repository.state(item.id(), Item.SKIPPED, reason, false, null, now);
        return Optional.empty();
    }

    /** Whether the event still concerns the person: the assignee now, or a member of the addressed group now. */
    private boolean stillTheirs(Item item) {
        return switch (item.kind()) {
            case Item.ESCALATION -> item.groupId() != null && groups.groupsOf(item.companyId(), item.recipientId()).contains(item.groupId());
            default -> tickets.assignee(item.ticketId()).filter(item.recipientId()::equals).isPresent();
        };
    }

    /** Records the outcome only while the notification is still being sent by this job; otherwise it belongs to a later send. */
    private void finish(UUID itemId, UUID job, String state, String code, Instant sentAt) {
        transaction.executeWithoutResult(status -> repository.lock(itemId).ifPresent(item -> {
            if (item.state().equals(Item.SENDING) && job.equals(item.jobId())) {
                repository.state(itemId, state, code, false, sentAt, clock.instant());
            } else {
                LOG.warn("The outcome {} of notification {} came after the send of its job ended; it is not recorded", state, itemId);
            }
        }));
    }
}
