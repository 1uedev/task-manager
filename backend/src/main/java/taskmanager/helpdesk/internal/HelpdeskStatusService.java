package taskmanager.helpdesk.internal;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import taskmanager.helpdesk.HelpdeskStatus;
import taskmanager.platform.CompanyContext;

/**
 * The mail side of the operations view (TASK-133, DEC-163). Reads counts and times only; no right is checked here, the
 * operations module decides who may see them. The columns it reads hold no text of a mail.
 */
@Service
class HelpdeskStatusService implements HelpdeskStatus {
    private final JdbcClient jdbc;
    private final CompanyContext company;

    HelpdeskStatusService(JdbcClient jdbc, CompanyContext company) {
        this.jdbc = jdbc;
        this.company = company;
    }

    @Override
    @Transactional(readOnly = true)
    public Replies replies() {
        UUID companyId = company.find().orElse(new UUID(0, 0));
        return jdbc.sql("""
                select count(*) filter (where state in ('pending', 'sending')) as pending,
                       count(*) filter (where state = 'failed') as failed,
                       count(*) filter (where state = 'uncertain') as uncertain,
                       min(created_at) filter (where state in ('failed', 'uncertain')) as oldest
                from helpdesk_reply where company_id = ? and state <> 'sent'""")
            .param(companyId)
            .query((rs, n) -> new Replies(rs.getLong("pending"), rs.getLong("failed"), rs.getLong("uncertain"), instant(rs.getTimestamp("oldest"))))
            .single();
    }

    @Override
    @Transactional(readOnly = true)
    public List<Mailbox> mailboxes() {
        UUID companyId = company.find().orElse(new UUID(0, 0));
        return jdbc.sql("""
                select name, enabled, succeeded_at, polled_at, error_code, error_at
                from helpdesk_mailbox where company_id = ? order by lower(name), id""")
            .param(companyId)
            .query((rs, n) -> {
                Instant succeeded = instant(rs.getTimestamp("succeeded_at"));
                Instant failedAt = instant(rs.getTimestamp("error_at"));
                // The code of the last failure counts only while no fetch succeeded after it.
                String code = rs.getString("error_code");
                boolean current = code != null && (succeeded == null || (failedAt != null && failedAt.isAfter(succeeded)));
                return new Mailbox(rs.getString("name"), rs.getBoolean("enabled"), succeeded, instant(rs.getTimestamp("polled_at")),
                    current ? code : null);
            })
            .list();
    }

    private static Instant instant(Timestamp value) {
        return value == null ? null : value.toInstant();
    }
}
