package taskmanager.helpdesk;

import java.time.Instant;
import java.util.List;

/**
 * What the operation may see of the mail side of the helpdesk without {@code helpdesk.manage} (TASK-133, DEC-163): counts of
 * replies that need a person and the state of each mailbox. No address, no subject, no text and no recipient; the name of a
 * mailbox is the label the administration gave it.
 */
public interface HelpdeskStatus {
    /** Replies to customers that are not known to be sent: {@code failed} and {@code uncertain} wait for a person. */
    record Replies(long pending, long failed, long uncertain, Instant oldestOpenAt) {
    }

    /**
     * One mailbox of the intake.
     *
     * @param succeededAt the last successful fetch, null when there was none yet
     * @param polledAt the last attempt
     * @param errorCode the code of the last failure while it is the newer one, else null; never a text of the server
     */
    record Mailbox(String name, boolean enabled, Instant succeededAt, Instant polledAt, String errorCode) {
    }

    Replies replies();

    /** Every mailbox by name. */
    List<Mailbox> mailboxes();
}
