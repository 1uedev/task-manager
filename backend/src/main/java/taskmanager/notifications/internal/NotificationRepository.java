package taskmanager.notifications.internal;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** The tables of the notifications. Every method runs in the transaction of its caller. */
@Repository
class NotificationRepository {
    private static final String ITEM_COLUMNS = "id, seq, company_id, project_id, ticket_id, kind, event_key, recipient_id, group_id, detail, state, "
        + "reason, job_id, attempts, created_at, updated_at, sent_at, cleared_at, cleared_by";

    private final JdbcClient jdbc;

    NotificationRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    private static Instant instant(java.sql.ResultSet rs, String column) throws java.sql.SQLException {
        Timestamp value = rs.getTimestamp(column);
        return value == null ? null : value.toInstant();
    }

    private static Setting setting(java.sql.ResultSet rs, int row) throws java.sql.SQLException {
        return new Setting(rs.getObject("company_id", UUID.class), rs.getObject("mailbox_id", UUID.class), rs.getString("language"),
            rs.getBoolean("assignment_enabled"), rs.getBoolean("answer_enabled"), rs.getBoolean("escalation_enabled"), rs.getLong("version"),
            instant(rs, "updated_at"), rs.getObject("updated_by", UUID.class));
    }

    private static Item item(java.sql.ResultSet rs, int row) throws java.sql.SQLException {
        return new Item(rs.getObject("id", UUID.class), rs.getLong("seq"), rs.getObject("company_id", UUID.class),
            rs.getObject("project_id", UUID.class), rs.getObject("ticket_id", UUID.class), rs.getString("kind"), rs.getString("event_key"),
            rs.getObject("recipient_id", UUID.class), rs.getObject("group_id", UUID.class), rs.getString("detail"), rs.getString("state"), rs.getString("reason"),
            rs.getObject("job_id", UUID.class), rs.getInt("attempts"), instant(rs, "created_at"), instant(rs, "updated_at"), instant(rs, "sent_at"), instant(rs, "cleared_at"),
            rs.getObject("cleared_by", UUID.class));
    }

    /** The stored settings, or the defaults. Without a lock. */
    Setting setting(UUID companyId) {
        return jdbc.sql("select company_id, mailbox_id, language, assignment_enabled, answer_enabled, escalation_enabled, version, updated_at, "
            + "updated_by from notifications_setting where company_id = ?").param(companyId).query(NotificationRepository::setting).optional()
            .orElseGet(() -> Setting.defaults(companyId));
    }

    /** The settings row locked {@code FOR UPDATE}, created with the defaults when it does not exist yet. */
    Setting lockSetting(UUID companyId, Instant now) {
        jdbc.sql("insert into notifications_setting (company_id, version, updated_at) values (?, 0, ?) on conflict (company_id) do nothing")
            .params(companyId, Timestamp.from(now)).update();
        return jdbc.sql("select company_id, mailbox_id, language, assignment_enabled, answer_enabled, escalation_enabled, version, updated_at, "
            + "updated_by from notifications_setting where company_id = ? for update").param(companyId).query(NotificationRepository::setting).single();
    }

    void saveSetting(Setting next, Instant now, UUID actor) {
        jdbc.sql("update notifications_setting set mailbox_id = ?, language = ?, assignment_enabled = ?, answer_enabled = ?, "
            + "escalation_enabled = ?, version = version + 1, updated_at = ?, updated_by = ? where company_id = ?")
            .params(next.mailboxId(), next.language(), next.assignment(), next.answer(), next.escalation(), Timestamp.from(now), actor,
                next.companyId()).update();
    }

    /** Stores the notification once; false when the same event was stored for the same person before. */
    boolean insert(Item item) {
        return jdbc.sql("insert into notifications_item (id, company_id, project_id, ticket_id, kind, event_key, recipient_id, group_id, detail, state, "
            + "reason, job_id, attempts, created_at, updated_at) values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 0, ?, ?) "
            + "on conflict (kind, event_key, recipient_id) do nothing")
            .params(item.id(), item.companyId(), item.projectId(), item.ticketId(), item.kind(), item.eventKey(), item.recipientId(),
                item.groupId(), item.detail(), item.state(), item.reason(), item.jobId(), Timestamp.from(item.createdAt()), Timestamp.from(item.updatedAt()))
            .update() == 1;
    }

    void attachJob(UUID id, UUID jobId) {
        jdbc.sql("update notifications_item set job_id = ? where id = ?").params(jobId, id).update();
    }

    Optional<Item> lock(UUID id) {
        return jdbc.sql("select " + ITEM_COLUMNS + " from notifications_item where id = ? for update").param(id).query(NotificationRepository::item)
            .optional();
    }

    /** Sets the state; {@code attempt} counts the hand over to the mail server, {@code sentAt} is set only for sent. */
    void state(UUID id, String state, String reason, boolean attempt, Instant sentAt, Instant now) {
        jdbc.sql("update notifications_item set state = ?, reason = ?, attempts = attempts + ?, sent_at = coalesce(?, sent_at), updated_at = ? "
            + "where id = ?").params(state, reason, attempt ? 1 : 0, sentAt == null ? null : Timestamp.from(sentAt), Timestamp.from(now), id)
            .update();
    }

    /** Newest first; the next page starts below the smallest position of the last. */
    List<Item> list(UUID companyId, Long before, int limit) {
        return jdbc.sql("select " + ITEM_COLUMNS + " from notifications_item where company_id = ? and (?::bigint is null or seq < ?) "
            + "order by seq desc limit ?").params(companyId, before, before, limit).query(NotificationRepository::item).list();
    }

    /** Notifications that still wait or are being sent and did not change since {@code before}, by identifier after {@code after}. */
    List<UUID> unsettled(Instant before, UUID after, int limit) {
        return jdbc.sql("select id from notifications_item where state in ('pending', 'sending') and updated_at < ? and (?::uuid is null or id > ?) "
            + "order by id limit ?").params(Timestamp.from(before), after, after, limit).query(UUID.class).list();
    }

    /**
     * Sets every notification that waits or is being sent to uncertain with the code, whatever the state of its job is, and
     * returns the company of each (TASK-196).
     */
    List<UUID> holdOpen(String code, Instant now) {
        return jdbc.sql("update notifications_item set state = 'uncertain', reason = ?, updated_at = ? where state in ('pending', 'sending') "
            + "returning company_id").params(code, Timestamp.from(now)).query(UUID.class).list();
    }

    /** Marks an uncertain notification as cleared; the row must be locked and uncertain. */
    void clear(UUID id, UUID by, Instant now) {
        jdbc.sql("update notifications_item set cleared_at = ?, cleared_by = ?, updated_at = ? where id = ? and state = 'uncertain' and cleared_at is null")
            .params(Timestamp.from(now), by, Timestamp.from(now), id).update();
    }

    void audit(UUID companyId, UUID actorId, String actor, String event, String detail, Instant now) {
        jdbc.sql("insert into notifications_audit_event (occurred_at, company_id, actor_account_id, actor, event, detail) values (?, ?, ?, ?, ?, ?)")
            .params(Timestamp.from(now), companyId, actorId, actor, event, detail).update();
    }
}
