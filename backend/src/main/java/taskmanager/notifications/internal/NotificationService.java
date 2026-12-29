package taskmanager.notifications.internal;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import taskmanager.helpdesk.NotificationMail;
import taskmanager.identity.AccessContext;
import taskmanager.identity.AccountMails;
import taskmanager.platform.AdministrationRight;
import taskmanager.platform.AdministrationRights;
import taskmanager.platform.ApiProblemException;
import taskmanager.platform.CompanyContext;

/**
 * The settings and the list of the notifications for the administration (TASK-194, DEC-208). Every method needs the right
 * {@code notifications.manage}, checked first in its transaction. A change needs the version the client last saw and writes
 * the parts that really changed to the audit trail of the notifications, without any address. A switch can only be turned on while
 * a sender is chosen, and only a mailbox that can send now can be chosen.
 */
@Service
public class NotificationService {
    static final int MAX_LIMIT = 100;

    /** The settings with the mailboxes that can send now. */
    public record Settings(Setting setting, List<NotificationMail.Sender> senders, boolean senderUsable) {
    }

    /** One entry of the list with the shown name of the person. */
    public record Entry(Item item, String recipientName) {
    }

    private final NotificationRepository repository;
    private final NotificationMail mail;
    private final AccountMails accounts;
    private final CompanyContext company;
    private final Clock clock;
    private final ObjectProvider<AdministrationRights> rights;

    NotificationService(NotificationRepository repository, NotificationMail mail, AccountMails accounts, CompanyContext company, Clock clock,
            ObjectProvider<AdministrationRights> rights) {
        this.repository = repository;
        this.mail = mail;
        this.accounts = accounts;
        this.company = company;
        this.clock = clock;
        this.rights = rights;
    }

    @Transactional
    public Settings settings() {
        UUID companyId = requireRight();
        return settings(repository.setting(companyId));
    }

    private Settings settings(Setting setting) {
        List<NotificationMail.Sender> senders = mail.senders(setting.companyId());
        boolean usable = setting.mailboxId() != null && senders.stream().anyMatch(s -> s.id().equals(setting.mailboxId()));
        return new Settings(setting, senders, usable);
    }

    @Transactional
    public Settings change(AccessContext actor, long expectedVersion, UUID mailboxId, String language, Boolean assignment, Boolean answer,
            Boolean escalation) {
        UUID companyId = requireRight();
        if (language == null || !(language.equals("de") || language.equals("en"))) {
            throw ApiProblemException.of(400, "notifications.language_invalid");
        }
        if (assignment == null || answer == null || escalation == null) {
            throw ApiProblemException.of(400, "notifications.switch_missing");
        }
        Instant now = clock.instant();
        Setting before = repository.lockSetting(companyId, now);
        if (before.version() != expectedVersion) {
            throw ApiProblemException.of(412, "notifications.version_conflict");
        }
        if (mailboxId != null && mail.sender(companyId, mailboxId).isEmpty()) {
            throw ApiProblemException.of(400, "notifications.sender_invalid");
        }
        if (mailboxId == null && (assignment || answer || escalation)) {
            throw ApiProblemException.of(400, "notifications.sender_required");
        }
        Setting next = new Setting(companyId, mailboxId, language, assignment, answer, escalation, before.version(), now, actor.accountId());
        List<String> events = new ArrayList<>();
        if (!java.util.Objects.equals(before.mailboxId(), mailboxId)) {
            events.add(mailboxId == null ? "notifications.sender_removed" : "notifications.sender_chosen");
        }
        if (!before.language().equals(language)) {
            events.add("notifications.language_changed");
        }
        if (before.assignment() != assignment) {
            events.add(assignment ? "notifications.assignment_on" : "notifications.assignment_off");
        }
        if (before.answer() != answer) {
            events.add(answer ? "notifications.answer_on" : "notifications.answer_off");
        }
        if (before.escalation() != escalation) {
            events.add(escalation ? "notifications.escalation_on" : "notifications.escalation_off");
        }
        if (events.isEmpty()) {
            return settings(before);
        }
        repository.saveSetting(next, now, actor.accountId());
        for (String event : events) {
            repository.audit(companyId, actor.accountId(), actor.username(), event, null, now);
        }
        return settings(repository.setting(companyId));
    }

    @Transactional
    public List<Entry> list(Long before, int limit) {
        UUID companyId = requireRight();
        if (limit < 1 || limit > MAX_LIMIT) {
            throw ApiProblemException.of(400, "notifications.limit_invalid");
        }
        List<Item> items = repository.list(companyId, before, limit);
        Map<UUID, String> names = accounts.names(items.stream().map(Item::recipientId).toList());
        return items.stream().map(item -> new Entry(item, names.get(item.recipientId()))).toList();
    }

    /**
     * Marks an uncertain notification as cleared (TASK-196, F7 of the Codex review of TASK-194): somebody looked at it and
     * decided that nothing is to be done. It stays uncertain and nobody sends it. Only an uncertain notification can be cleared;
     * clearing it again changes nothing. The row is locked, so the mark and a send attempt of the job never overlap.
     */
    @Transactional
    public Entry clear(AccessContext actor, UUID id) {
        UUID companyId = requireRight();
        Item item = repository.lock(id).filter(found -> found.companyId().equals(companyId))
            .orElseThrow(() -> ApiProblemException.of(404, "notifications.item_not_found"));
        if (!item.state().equals(Item.UNCERTAIN)) {
            throw ApiProblemException.of(409, "notifications.not_uncertain");
        }
        if (item.clearedAt() == null) {
            Instant now = clock.instant();
            repository.clear(id, actor.accountId(), now);
            repository.audit(companyId, actor.accountId(), actor.username(), "notification.cleared", "{\"item\":\"" + id + "\"}", now);
        }
        Item cleared = repository.lock(id).orElseThrow();
        return new Entry(cleared, accounts.names(List.of(cleared.recipientId())).get(cleared.recipientId()));
    }

    /** The authoritative check before anything else of the transaction; returns the company. */
    private UUID requireRight() {
        var port = AdministrationRights.unique(rights);
        if (port == null) {
            throw ApiProblemException.of(403, "auth.forbidden");
        }
        port.require(AdministrationRight.NOTIFICATIONS_MANAGE);
        return company.find().orElseThrow(() -> ApiProblemException.of(403, "auth.forbidden"));
    }
}
