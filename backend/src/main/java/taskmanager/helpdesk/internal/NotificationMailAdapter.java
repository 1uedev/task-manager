package taskmanager.helpdesk.internal;

import java.time.Clock;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import taskmanager.helpdesk.NotificationMail;

/**
 * The port {@link NotificationMail} on top of the mailboxes and the SMTP sender of the replies (TASK-194). The password is opened
 * only here, for the one call. A mail goes out as plain text with an own Message-ID from the domain of the mailbox address and
 * without References, because a notification belongs to no thread of a customer.
 */
@Component
class NotificationMailAdapter implements NotificationMail {
    private static final Logger LOG = LoggerFactory.getLogger(NotificationMailAdapter.class);

    private final HelpdeskRepository repository;
    private final MailSender sender;
    private final SecretBox secrets;
    private final Clock clock;

    NotificationMailAdapter(HelpdeskRepository repository, MailSender sender, SecretBox secrets, Clock clock) {
        this.repository = repository;
        this.sender = sender;
        this.secrets = secrets;
        this.clock = clock;
    }

    /** Enabled, with an SMTP server and a plain address: the mailbox may be the sender of notifications. */
    static boolean sends(Mailbox mailbox) {
        return mailbox.enabled() && mailbox.smtpHost() != null && mailbox.address() != null
            && mailbox.address().equals(DirectoryService.normalizedAddress(mailbox.address()));
    }

    @Override
    public List<Sender> senders(UUID companyId) {
        return repository.mailboxes(companyId).stream().filter(NotificationMailAdapter::sends)
            .sorted(Comparator.comparing(Mailbox::name, String.CASE_INSENSITIVE_ORDER).thenComparing(Mailbox::id))
            .map(mailbox -> new Sender(mailbox.id(), mailbox.name(), mailbox.address())).toList();
    }

    @Override
    public Optional<Sender> sender(UUID companyId, UUID mailboxId) {
        return repository.mailbox(companyId, mailboxId).filter(NotificationMailAdapter::sends)
            .map(mailbox -> new Sender(mailbox.id(), mailbox.name(), mailbox.address()));
    }

    @Override
    public void send(UUID companyId, UUID mailboxId, Mail mail) throws Failure {
        Mailbox mailbox = repository.mailbox(companyId, mailboxId).filter(NotificationMailAdapter::sends)
            .orElseThrow(() -> new Failure("notifications.sender_unavailable", true, true));
        if (mail.toAddress() == null || !mail.toAddress().equals(DirectoryService.normalizedAddress(mail.toAddress()))
                || mail.subject() == null || mail.subject().chars().anyMatch(c -> c == '\r' || c == '\n')) {
            throw new Failure("notifications.mail_invalid", true, true);
        }
        String password;
        try {
            password = mailbox.passwordCipher() == null ? "" : secrets.open(mailbox.id(), mailbox.passwordCipher());
        } catch (SecretBox.KeyMissing missing) {
            throw new Failure("helpdesk.secret_key_missing", true, true);
        } catch (SecretBox.Unreadable unreadable) {
            throw new Failure("helpdesk.password_unreadable", true, true);
        }
        MailSender.Outgoing outgoing = new MailSender.Outgoing("<" + UUID.randomUUID() + "@" + ParsedMail.domain(mailbox.address()) + ">",
            mailbox.address(), mailbox.name(), mail.toAddress(), mail.toName(), mail.subject(), mail.text(), null, null, clock.instant());
        try {
            sender.send(mailbox, password, outgoing);
        } catch (MailSender.SendFailure failure) {
            LOG.info("A notification was not sent through mailbox {}: {} ({})", mailbox.id(), failure.code(), MailClient.kinds(failure.getCause()));
            throw new Failure(failure.code(), failure.certain(), failure.permanent());
        }
    }
}
