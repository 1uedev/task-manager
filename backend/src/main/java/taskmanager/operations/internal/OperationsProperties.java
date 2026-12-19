package taskmanager.operations.internal;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * What the operation sets for the operations view and the monitoring endpoint (TASK-133, DEC-163).
 *
 * @param version the version the image names; "dev" for every build that is no release
 * @param revision the commit the image was built from, empty when unknown
 * @param monitoringKey the key of the monitoring endpoint ({@code TASK_MANAGER_MONITORING_KEY}); empty switches the endpoint
 *        off, a value must have at least 32 characters without blanks or control characters
 * @param backupWarning from this age of the newest complete backup point on the state is "warning" (rule 7 of TASK-131: 30 minutes)
 * @param backupCritical from this age on it is "critical" (45 minutes; from 60 minutes the target of DEC-038 is violated)
 * @param mailboxStale how long an enabled mailbox may go without a successful fetch before it counts as stale
 */
@ConfigurationProperties(prefix = "taskmanager.operations")
public record OperationsProperties(
        @DefaultValue("dev") String version,
        @DefaultValue("") String revision,
        @DefaultValue("") String monitoringKey,
        @DefaultValue("30m") Duration backupWarning,
        @DefaultValue("45m") Duration backupCritical,
        @DefaultValue("15m") Duration mailboxStale) {
    /** The shortest key the endpoint accepts. */
    public static final int KEY_MIN = 32;

    public OperationsProperties {
        if (!monitoringKey.isEmpty()) {
            if (monitoringKey.length() < KEY_MIN || monitoringKey.length() > 256 || !monitoringKey.chars().allMatch(c -> c > 0x20 && c < 0x7f)) {
                // The value itself never appears in a message.
                throw new IllegalArgumentException("taskmanager.operations.monitoring-key (TASK_MANAGER_MONITORING_KEY) must have "
                    + KEY_MIN + " to 256 printable characters without blanks");
            }
        }
        if (backupWarning.isNegative() || backupWarning.isZero() || backupCritical.compareTo(backupWarning) <= 0) {
            throw new IllegalArgumentException("taskmanager.operations.backup-critical must be longer than backup-warning, which must be positive");
        }
        if (mailboxStale.isNegative() || mailboxStale.isZero()) {
            throw new IllegalArgumentException("taskmanager.operations.mailbox-stale must be positive");
        }
    }

    /** The key never appears in a text form of the settings, so no log line or error message can carry it. */
    @Override
    public String toString() {
        return "OperationsProperties[version=" + version + ", revision=" + revision + ", monitoringKey=" + (monitoringKey.isEmpty() ? "none" : "set")
            + ", backupWarning=" + backupWarning + ", backupCritical=" + backupCritical + ", mailboxStale=" + mailboxStale + "]";
    }
}
