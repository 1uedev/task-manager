package taskmanager.identity.account;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * The plain mail address of an account (TASK-194): one address, without name part, group or comment, in lower case, as the
 * application sends to it. The form is the same as the database check of the column. Internationalised domains and quoted local
 * parts are not accepted; the address is stored the way the mail server gets it.
 */
final class MailAddresses {
    static final int MAX_LENGTH = 254;
    private static final Pattern PLAIN = Pattern.compile(
        "[a-z0-9!#$%&'*+/=?^_`{|}~-]+(\\.[a-z0-9!#$%&'*+/=?^_`{|}~-]+)*@[a-z0-9]([a-z0-9-]*[a-z0-9])?(\\.[a-z0-9]([a-z0-9-]*[a-z0-9])?)+");

    private MailAddresses() {
    }

    /** The normalized address, or {@code null} when it is not a plain address; blank input is a missing address and gives {@code null} too. */
    static String normalize(String raw) {
        if (raw == null) {
            return null;
        }
        String address = raw.strip().toLowerCase(Locale.ROOT);
        return address.length() <= MAX_LENGTH && PLAIN.matcher(address).matches() && address.indexOf('@') <= 64 ? address : null;
    }
}
