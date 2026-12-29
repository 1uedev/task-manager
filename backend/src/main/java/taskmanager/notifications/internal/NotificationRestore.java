package taskmanager.notifications.internal;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import taskmanager.notifications.NotificationsRestore;

/** Holds the notifications that were open at the backup point (TASK-196). */
@Component
class NotificationRestore implements NotificationsRestore {
    static final String CODE = "notifications.restored";

    private final NotificationRepository repository;

    NotificationRestore(NotificationRepository repository) {
        this.repository = repository;
    }

    @Override
    @Transactional
    public int holdOpenNotifications(Instant at) {
        Map<UUID, Integer> held = new LinkedHashMap<>();
        repository.holdOpen(CODE, at).forEach(company -> held.merge(company, 1, Integer::sum));
        held.forEach((company, count) -> repository.audit(company, null, "system", "notification.held_after_restore", "{\"held\":" + count + "}", at));
        return held.values().stream().mapToInt(Integer::intValue).sum();
    }
}
