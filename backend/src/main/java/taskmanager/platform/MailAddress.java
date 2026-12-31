package taskmanager.platform;

import jakarta.mail.internet.AddressException;
import jakarta.mail.internet.InternetAddress;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * The one rule for a plain mail address (TASK-196, hint H2 of the Codex review and finding F3 of the Claude review of TASK-194):
 * what the account administration accepts, what the database stores and what the senders put in a header or hand to SMTP is
 * the same form, so an address the application accepted is never refused later at the sending.
 *
 * <p>One address in lower case, without name part, group, comment or quoted part: a dot-atom before the {@code @} (every atom at
 * most 64 characters, the whole local part at most 64) and host name labels after it (every label at most 63 characters, the
 * whole address at most 254). The text is also parsed strictly by the mail library. The database check of
 * {@code identity_account.email} (migration V0079) states the same form as a regular expression, {@link #DATABASE_PATTERN}.
 */
public final class MailAddress {
    /** The longest address in characters. */
    public static final int MAX_LENGTH = 254;
    private static final int LOCAL_MAX = 64;
    private static final String ATOM = "[a-z0-9!#$%&'*+/=?^_`{|}~-]{1,64}";
    private static final String LABEL = "[a-z0-9]([a-z0-9-]{0,61}[a-z0-9])?";
    /** The form as a POSIX expression, for the database check; the length of the whole local part is checked beside it. */
    public static final String DATABASE_PATTERN = "^" + ATOM + "(\\." + ATOM + ")*@" + LABEL + "(\\." + LABEL + ")*$";
    private static final Pattern PLAIN = Pattern.compile(ATOM + "(\\." + ATOM + ")*@" + LABEL + "(\\." + LABEL + ")*");

    private MailAddress() {
    }

    /**
     * The address in lower case, or {@code null} when it is not a plain address. Surrounding blanks are removed; blank input and
     * {@code null} give {@code null}.
     */
    public static String normalize(String value) {
        if (value == null) {
            return null;
        }
        String address = value.strip().toLowerCase(Locale.ROOT);
        if (address.length() < 3 || address.length() > MAX_LENGTH || address.indexOf('@') > LOCAL_MAX || !PLAIN.matcher(address).matches()) {
            return null;
        }
        try {
            InternetAddress parsed = new InternetAddress(address, true);
            parsed.validate();
            return address.equals(parsed.getAddress()) && !parsed.isGroup() ? address : null;
        } catch (AddressException invalid) {
            return null;
        }
    }
}
