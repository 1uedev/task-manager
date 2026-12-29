package taskmanager.comments.internal;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** The tables of the comments module. Nobody else reads them. */
@Repository
class CommentRepository {
    private static final String COLUMNS = "id, company_id, project_id, ticket_id, author_id, body, created_at, updated_at, retracted_at, "
        + "retracted_by, version";

    private final JdbcClient jdbc;

    CommentRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    private static Comment map(ResultSet rs, int row) throws SQLException {
        Timestamp retracted = rs.getTimestamp("retracted_at");
        return new Comment(rs.getObject("id", UUID.class), rs.getObject("company_id", UUID.class), rs.getObject("project_id", UUID.class),
            rs.getObject("ticket_id", UUID.class), rs.getObject("author_id", UUID.class), rs.getString("body"),
            rs.getTimestamp("created_at").toInstant(), rs.getTimestamp("updated_at").toInstant(),
            retracted == null ? null : retracted.toInstant(), rs.getObject("retracted_by", UUID.class), rs.getLong("version"));
    }

    private static Timestamp ts(Instant value) {
        return value == null ? null : Timestamp.from(value);
    }

    /** The notes of a ticket, oldest first. */
    List<Comment> ofTicket(UUID ticketId) {
        return jdbc.sql("select " + COLUMNS + " from ticket_comment where ticket_id = ? order by created_at, id").param(ticketId)
            .query(CommentRepository::map).list();
    }

    /** The number of revisions of kind {@code edited} per note of a ticket. */
    java.util.Map<UUID, Integer> editCounts(UUID ticketId) {
        java.util.Map<UUID, Integer> counts = new java.util.HashMap<>();
        jdbc.sql("""
                select r.comment_id, count(*) from ticket_comment_revision r join ticket_comment c on c.id = r.comment_id
                where c.ticket_id = ? and r.kind = 'edited' group by r.comment_id
                """).param(ticketId).query((rs, row) -> {
            counts.put(rs.getObject(1, UUID.class), rs.getInt(2));
            return null;
        }).list();
        return counts;
    }

    /** Locks the note {@code FOR UPDATE} until the commit, so changes of one note run one after the other. */
    Optional<Comment> lock(UUID ticketId, UUID id) {
        return jdbc.sql("select " + COLUMNS + " from ticket_comment where ticket_id = ? and id = ? for update").params(ticketId, id)
            .query(CommentRepository::map).optional();
    }

    Optional<Comment> find(UUID ticketId, UUID id) {
        return jdbc.sql("select " + COLUMNS + " from ticket_comment where ticket_id = ? and id = ?").params(ticketId, id)
            .query(CommentRepository::map).optional();
    }

    void insert(Comment comment) {
        jdbc.sql("insert into ticket_comment (" + COLUMNS + ") values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)")
            .params(comment.id(), comment.companyId(), comment.projectId(), comment.ticketId(), comment.authorId(), comment.body(),
                ts(comment.createdAt()), ts(comment.updatedAt()), ts(comment.retractedAt()), comment.retractedBy(), comment.version())
            .update();
    }

    void update(Comment comment) {
        jdbc.sql("update ticket_comment set body = ?, updated_at = ?, retracted_at = ?, retracted_by = ?, version = ? where id = ?")
            .params(comment.body(), ts(comment.updatedAt()), ts(comment.retractedAt()), comment.retractedBy(), comment.version(), comment.id())
            .update();
    }

    void revision(UUID commentId, CommentRevision revision) {
        jdbc.sql("insert into ticket_comment_revision (comment_id, revision, kind, occurred_at, actor_id, body) values (?, ?, ?, ?, ?, ?)")
            .params(commentId, revision.revision(), revision.kind(), ts(revision.occurredAt()), revision.actorId(), revision.body()).update();
    }

    int lastRevision(UUID commentId) {
        return jdbc.sql("select coalesce(max(revision), 0) from ticket_comment_revision where comment_id = ?").param(commentId)
            .query(Integer.class).single();
    }

    List<CommentRevision> revisions(UUID commentId) {
        return jdbc.sql("select revision, kind, occurred_at, actor_id, body from ticket_comment_revision where comment_id = ? order by revision")
            .param(commentId).query((rs, row) -> new CommentRevision(rs.getInt("revision"), rs.getString("kind"),
                rs.getTimestamp("occurred_at").toInstant(), rs.getObject("actor_id", UUID.class), rs.getString("body"))).list();
    }
}
