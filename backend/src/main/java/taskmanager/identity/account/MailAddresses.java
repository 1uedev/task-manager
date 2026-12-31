package taskmanager.identity.account;

import taskmanager.platform.MailAddress;

/**
 * The plain mail address of an account (TASK-194): the one rule of {@link MailAddress} that the senders and the database check
 * use as well (TASK-196), so what an account accepts is what the sending accepts.
 */
final class MailAddresses {
    static final int MAX_LENGTH = MailAddress.MAX_LENGTH;

    private MailAddresses() {
    }

    /** The normalized address, or {@code null} when it is not a plain address; blank input is a missing address and gives {@code null} too. */
    static String normalize(String raw) {
        return MailAddress.normalize(raw);
    }
}
