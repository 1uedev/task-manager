package taskmanager.tickets.internal;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import taskmanager.projects.TicketUsage;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/** The tables of the tickets module. Nobody else reads them. */
@Repository
class TicketRepository {
    private static final String COLUMNS = "id, company_id, project_id, number, title, description, type, status, assignee, "
        + "custom, configuration_version, version, created_at, created_by, updated_at, updated_by";
    /** The same columns for a select: the custom values leave the database as text. */
    private static final String SELECT = COLUMNS.replace("custom,", "custom::text as custom,");
    private static final JsonMapper JSON = JsonMapper.builder().build();

    private final JdbcClient jdbc;

    TicketRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    private static Ticket map(ResultSet rs, int row) throws SQLException {
        return new Ticket(rs.getObject("id", UUID.class), rs.getObject("company_id", UUID.class),
            rs.getObject("project_id", UUID.class), rs.getLong("number"), rs.getString("title"), rs.getString("description"),
            rs.getString("type"), rs.getString("status"), rs.getObject("assignee", UUID.class),
            JSON.readValue(rs.getString("custom"), new TypeReference<Map<String, String>>() { }), rs.getLong("configuration_version"),
            rs.getLong("version"), rs.getTimestamp("created_at").toInstant(), rs.getObject("created_by", UUID.class),
            rs.getTimestamp("updated_at").toInstant(), rs.getObject("updated_by", UUID.class));
    }

    /** One change of one field in the history. */
    record Change(long version, Instant occurredAt, UUID actor, String field, String oldValue, String newValue) {
    }

    /** The tickets of the project, newest first, below {@code before} if given, skipping the first {@code offset}. */
    List<Ticket> page(UUID companyId, UUID projectId, int limit, Long before, int offset) {
        return jdbc.sql("select " + SELECT + " from ticket where company_id = ? and project_id = ? and number < ? order by number desc"
                + " limit ? offset ?")
            .params(companyId, projectId, before == null ? Long.MAX_VALUE : before, limit, offset).query(TicketRepository::map).list();
    }

    /** What the ticket list filters and sorts by (TASK-181); the description only when the search text needs it. */
    record ListRow(UUID id, long number, String title, String description, String type, String status, UUID assignee) {
    }

    List<UUID> projectsAssignedTo(UUID companyId, UUID accountId) {
        return jdbc.sql("select distinct project_id from ticket where company_id = ? and assignee = ? order by project_id")
            .params(companyId, accountId).query(UUID.class).list();
    }

    List<ListRow> rows(UUID companyId, UUID projectId, boolean withDescription) {
        return jdbc.sql("select id, number, title, " + (withDescription ? "description" : "null::text as description")
                + ", type, status, assignee from ticket where company_id = ? and project_id = ?")
            .params(companyId, projectId)
            .query((rs, row) -> new ListRow(rs.getObject("id", UUID.class), rs.getLong("number"), rs.getString("title"),
                rs.getString("description"), rs.getString("type"), rs.getString("status"), rs.getObject("assignee", UUID.class)))
            .list();
    }

    /** The given tickets of the project in the order of the identifiers given (TASK-181). */
    List<Ticket> ordered(UUID companyId, UUID projectId, List<UUID> ids) {
        Map<UUID, Ticket> found = listAmong(companyId, projectId, ids, ids.size(), null).stream()
            .collect(java.util.stream.Collectors.toMap(Ticket::id, ticket -> ticket));
        return ids.stream().map(found::get).filter(java.util.Objects::nonNull).toList();
    }

    /** The given tickets of the project, newest first, below the number {@code before} if given (TASK-075). */
    List<Ticket> listAmong(UUID companyId, UUID projectId, java.util.Collection<UUID> ids, int limit, Long before) {
        if (ids.isEmpty()) {
            return List.of();
        }
        return jdbc.sql("select " + SELECT + " from ticket where company_id = :company and project_id = :project and id in (:ids)"
                + " and number < :before order by number desc limit :limit")
            .param("company", companyId).param("project", projectId).param("ids", ids)
            .param("before", before == null ? Long.MAX_VALUE : before).param("limit", limit)
            .query(TicketRepository::map).list();
    }

    /** Every ticket of the company, for a rebuild of the search projection. */
    List<Ticket> all(UUID companyId) {
        return jdbc.sql("select " + SELECT + " from ticket where company_id = ? order by id").param(companyId)
            .query(TicketRepository::map).list();
    }

    Optional<Ticket> find(UUID companyId, UUID projectId, long number) {
        return jdbc.sql("select " + SELECT + " from ticket where company_id = ? and project_id = ? and number = ?")
            .params(companyId, projectId, number).query(TicketRepository::map).optional();
    }

    Optional<Ticket> byId(UUID id) {
        return jdbc.sql("select " + SELECT + " from ticket where id = ?").param(id).query(TicketRepository::map).optional();
    }

    /** Reads and locks the ticket row until the end of the transaction. */
    Optional<Ticket> lock(UUID companyId, UUID projectId, long number) {
        return jdbc.sql("select " + SELECT + " from ticket where company_id = ? and project_id = ? and number = ? for update")
            .params(companyId, projectId, number).query(TicketRepository::map).optional();
    }

    /** Locks the ticket row {@code FOR SHARE} until the end of the transaction and returns its version. */
    long lockShared(UUID ticketId) {
        return jdbc.sql("select version from ticket where id = ? for share").param(ticketId).query(Long.class).single();
    }

    /** How many tickets of the project have which type and status. */
    List<TicketUsage.Use> usage(UUID projectId) {
        return jdbc.sql("select type, status, count(*) as count from ticket where project_id = ? group by type, status order by type, status")
            .param(projectId)
            .query((rs, row) -> new TicketUsage.Use(rs.getString("type"), rs.getString("status"), rs.getLong("count"))).list();
    }

    /** Locks the tickets of the project with this type and status {@code FOR UPDATE}, in the order of their identifiers. */
    List<Ticket> lockUsing(UUID projectId, String type, String status) {
        return jdbc.sql("select " + SELECT + " from ticket where project_id = ? and type = ? and status = ? order by id for update")
            .params(projectId, type, status).query(TicketRepository::map).list();
    }

    /** Hands out the next number of the project; the counter row stays locked until the commit. */
    long nextNumber(UUID projectId) {
        return jdbc.sql("""
                insert into ticket_counter (project_id, last_number) values (?, 1)
                on conflict (project_id) do update set last_number = ticket_counter.last_number + 1
                returning last_number
                """).param(projectId).query(Long.class).single();
    }

    void insert(Ticket ticket) {
        jdbc.sql("insert into ticket (" + COLUMNS + ") values (?, ?, ?, ?, ?, ?, ?, ?, ?, cast(? as jsonb), ?, ?, ?, ?, ?, ?)")
            .params(ticket.id(), ticket.companyId(), ticket.projectId(), ticket.number(), ticket.title(), ticket.description(),
                ticket.type(), ticket.status(), ticket.assignee(), JSON.writeValueAsString(ticket.custom()), ticket.configurationVersion(), ticket.version(),
                ts(ticket.createdAt()), ticket.createdBy(), ts(ticket.updatedAt()), ticket.updatedBy())
            .update();
    }

    void update(Ticket ticket) {
        jdbc.sql("""
                update ticket set title = ?, description = ?, type = ?, status = ?, assignee = ?, custom = cast(? as jsonb),
                    configuration_version = ?, version = ?, updated_at = ?, updated_by = ?
                where id = ?
                """)
            .params(ticket.title(), ticket.description(), ticket.type(), ticket.status(), ticket.assignee(),
                JSON.writeValueAsString(ticket.custom()), ticket.configurationVersion(), ticket.version(), ts(ticket.updatedAt()), ticket.updatedBy(), ticket.id())
            .update();
    }

    void change(UUID ticketId, long version, Instant now, UUID actor, String field, String oldValue, String newValue) {
        jdbc.sql("""
                insert into ticket_change (ticket_id, version, occurred_at, actor_account_id, field, old_value, new_value)
                values (?, ?, ?, ?, ?, ?, ?)
                """).params(ticketId, version, ts(now), actor, field, oldValue, newValue).update();
    }

    List<Change> changes(UUID ticketId) {
        return jdbc.sql("select version, occurred_at, actor_account_id, field, old_value, new_value from ticket_change where ticket_id = ? order by id")
            .param(ticketId)
            .query((rs, row) -> new Change(rs.getLong("version"), rs.getTimestamp("occurred_at").toInstant(),
                rs.getObject("actor_account_id", UUID.class), rs.getString("field"), rs.getString("old_value"), rs.getString("new_value")))
            .list();
    }

    private static Timestamp ts(Instant instant) {
        return Timestamp.from(instant);
    }
}
