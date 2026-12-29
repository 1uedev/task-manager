package taskmanager.helpdesk;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * The mail connection of the notifications to persons (TASK-194, DEC-208). The notifications module sends through the SMTP
 * access of one chosen mailbox of the helpdesk and never sees its password or its other settings. Only a mailbox that can send
 * counts: enabled, with an SMTP server and a plain address.
 */
public interface NotificationMail {
    /** A mailbox that can send; {@code name} is the name of the mailbox as the administration gave it. */
    record Sender(UUID id, String name, String address) {
    }

    /** The mailboxes of the company that can send, by name. */
    List<Sender> senders(UUID companyId);

    /** The mailbox if it exists in the company and can send now. */
    Optional<Sender> sender(UUID companyId, UUID mailboxId);

    /** One plain text mail; the subject must be one line, the address plain. */
    record Mail(String toAddress, String toName, String subject, String text) {
    }

    /**
     * Sends the mail through the mailbox: the call returns when the server accepted it. {@code certain} says that the server did
     * not accept it (it may then work later unless {@code permanent}); without it the mail may have been accepted anyway and
     * nobody repeats it by itself. The code is stable and holds no text of the server.
     */
    final class Failure extends Exception {
        private static final long serialVersionUID = 1L;
        private final String code;
        private final boolean certain;
        private final boolean permanent;

        public Failure(String code, boolean certain, boolean permanent) {
            super(code);
            this.code = code;
            this.certain = certain;
            this.permanent = permanent;
        }

        public String code() {
            return code;
        }

        public boolean certain() {
            return certain;
        }

        public boolean permanent() {
            return permanent;
        }
    }

    void send(UUID companyId, UUID mailboxId, Mail mail) throws Failure;
}
