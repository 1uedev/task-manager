package taskmanager.notifications.web;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import taskmanager.identity.AccessContext;
import taskmanager.identity.AccessContexts;
import taskmanager.identity.AuthenticationLevel;
import taskmanager.notifications.internal.Item;
import taskmanager.notifications.internal.NotificationService;
import taskmanager.notifications.internal.Setting;
import taskmanager.platform.AdministrationRight;
import taskmanager.platform.AdministrationRights;
import taskmanager.platform.ApiProblemException;
import taskmanager.platform.RetryableFailures;

/**
 * The administration of the mail notifications (TASK-194, DEC-208). Every endpoint needs a complete login and the right
 * {@code notifications.manage}; the service checks it authoritatively. The ETag of the settings is their version and a change needs
 * it as If-Match. A lock that could not be taken in time or a deadlock answers 503 {@code notifications.busy} with
 * {@code Retry-After}. The list shows state, reason and the shown name of the person, never an address or a ticket.
 */
@RestController
@RequestMapping("/api/v1/notifications")
class NotificationController {
    private static final int DEFAULT_LIMIT = 50;

    private final NotificationService notifications;
    private final AccessContexts contexts;
    private final ObjectProvider<AdministrationRights> rights;

    NotificationController(NotificationService notifications, AccessContexts contexts, ObjectProvider<AdministrationRights> rights) {
        this.notifications = notifications;
        this.contexts = contexts;
        this.rights = rights;
    }

    record SenderBody(UUID id, String name, String address) {
    }

    record SettingsBody(UUID mailboxId, boolean senderUsable, String language, boolean assignment, boolean answer, boolean escalation,
            List<SenderBody> senders, long version, Instant updatedAt) {
    }

    record ChangeRequest(UUID mailboxId, String language, Boolean assignment, Boolean answer, Boolean escalation) {
    }

    record ItemBody(UUID id, long position, String kind, String state, String reason, String recipient, int attempts, Instant createdAt,
            Instant sentAt, Instant clearedAt) {
        static ItemBody of(NotificationService.Entry entry) {
            Item item = entry.item();
            return new ItemBody(item.id(), item.seq(), item.kind(), item.state(), item.reason(), entry.recipientName(), item.attempts(),
                item.createdAt(), item.sentAt(), item.clearedAt());
        }
    }

    @GetMapping("/settings")
    ResponseEntity<SettingsBody> read() {
        administrator();
        return body(busy(notifications::settings));
    }

    @PutMapping("/settings")
    ResponseEntity<SettingsBody> change(@RequestHeader(value = HttpHeaders.IF_MATCH, required = false) String ifMatch,
            @RequestBody(required = false) ChangeRequest request) {
        AccessContext actor = administrator();
        long version = expectedVersion(ifMatch);
        if (request == null) {
            throw ApiProblemException.of(400, "notifications.switch_missing");
        }
        return body(busy(() -> notifications.change(actor, version, request.mailboxId(), request.language(), request.assignment(),
            request.answer(), request.escalation())));
    }

    /** Newest first; the next page starts below the smallest position of the last. */
    @GetMapping("/items")
    List<ItemBody> items(@RequestParam(required = false) Long before, @RequestParam(required = false) Integer limit) {
        administrator();
        int size = limit == null ? DEFAULT_LIMIT : limit;
        return busy(() -> notifications.list(before, size)).stream().map(ItemBody::of).toList();
    }

    /**
     * Marks an uncertain notification as cleared without sending it (TASK-196). Nothing else changes: the state stays
     * {@code uncertain}. 404 for an unknown notification, 409 {@code notifications.not_uncertain} for any other state.
     */
    @PostMapping("/items/{id}/clear")
    ItemBody clear(@PathVariable UUID id) {
        AccessContext actor = administrator();
        return ItemBody.of(busy(() -> notifications.clear(actor, id)));
    }

    private static ResponseEntity<SettingsBody> body(NotificationService.Settings settings) {
        Setting s = settings.setting();
        return ResponseEntity.ok().eTag("\"" + s.version() + "\"").body(new SettingsBody(s.mailboxId(), settings.senderUsable(), s.language(),
            s.assignment(), s.answer(), s.escalation(), settings.senders().stream().map(x -> new SenderBody(x.id(), x.name(), x.address())).toList(),
            s.version(), s.updatedAt()));
    }

    private static <T> T busy(Supplier<T> call) {
        try {
            return call.get();
        } catch (DataAccessException failure) {
            if (RetryableFailures.isRetryable(failure)) {
                throw ApiProblemException.retryAfter(503, "notifications.busy", 1);
            }
            throw failure;
        }
    }

    /** A snapshot of the right: it spares an unauthorized request the work, the service decides. */
    private AccessContext administrator() {
        AccessContext context = contexts.require();
        if (context.level() != AuthenticationLevel.FULL) {
            throw ApiProblemException.of(403, "auth.password_change_required");
        }
        var port = AdministrationRights.unique(rights);
        // The check waits for the rights row like every other read of it; a held row is the same retryable answer as later on (TASK-196, F3).
        if (port == null || !busy(port::held).contains(AdministrationRight.NOTIFICATIONS_MANAGE)) {
            throw ApiProblemException.of(403, "auth.forbidden");
        }
        return context;
    }

    private static long expectedVersion(String ifMatch) {
        if (ifMatch == null || ifMatch.isBlank()) {
            throw ApiProblemException.of(428, "notifications.precondition_required");
        }
        String value = ifMatch.trim();
        if (value.length() < 3 || value.charAt(0) != '"' || value.charAt(value.length() - 1) != '"') {
            throw ApiProblemException.of(412, "notifications.version_conflict");
        }
        try {
            return Long.parseLong(value.substring(1, value.length() - 1));
        } catch (NumberFormatException e) {
            throw ApiProblemException.of(412, "notifications.version_conflict");
        }
    }
}
