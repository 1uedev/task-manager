package taskmanager.notifications;

import java.time.Instant;

/**
 * What the notifications do after a restore from a backup point (TASK-196, finding F1 of the Claude review of TASK-194). A
 * notification that waited or was being sent at the backup point may have reached its recipient after it; the restored job
 * must not send it a second time, as with the replies of the helpdesk ({@code HelpdeskRestore}).
 */
public interface NotificationsRestore {
    /**
     * Sets every notification that waits or is being sent to uncertain with the code {@code notifications.restored}, whatever
     * the state of its job is: queued, running or waiting for a retry. The job finds the notification no longer pending and
     * sends nothing; the administration marks it as cleared. Returns how many.
     */
    int holdOpenNotifications(Instant at);
}
