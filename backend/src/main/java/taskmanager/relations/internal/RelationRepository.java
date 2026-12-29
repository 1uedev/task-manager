package taskmanager.relations.internal;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** The tables of the relations module. Nobody else reads them. */
@Repository
class RelationRepository {
    private static final String RELATION = "id, company_id, kind, from_ticket, to_ticket, created_at, created_by";
    private static final String WIKI = "ticket_id, page_id, company_id, linked_at, linked_by";

    private final JdbcClient jdbc;

    RelationRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** {@code from} relates to {@code to} as {@code kind} says: {@code from} blocks {@code to}, is a duplicate of it, or both are related. */
    record Relation(UUID id, UUID companyId, String kind, UUID from, UUID to, Instant createdAt, UUID createdBy) {
    }

    record WikiLink(UUID ticketId, UUID pageId, UUID companyId, Instant linkedAt, UUID linkedBy) {
    }

    private static Instant instant(Timestamp value) {
        return value.toInstant();
    }

    private static Timestamp ts(Instant value) {
        return Timestamp.from(value);
    }

    private static Relation relation(ResultSet rs) throws SQLException {
        return new Relation(rs.getObject("id", UUID.class), rs.getObject("company_id", UUID.class), rs.getString("kind"),
            rs.getObject("from_ticket", UUID.class), rs.getObject("to_ticket", UUID.class), instant(rs.getTimestamp("created_at")),
            rs.getObject("created_by", UUID.class));
    }

    private static WikiLink wiki(ResultSet rs) throws SQLException {
        return new WikiLink(rs.getObject("ticket_id", UUID.class), rs.getObject("page_id", UUID.class), rs.getObject("company_id", UUID.class),
            instant(rs.getTimestamp("linked_at")), rs.getObject("linked_by", UUID.class));
    }

    /**
     * Serializes every change of relations of the company, so the check for cycles and the limits cannot be passed by two changes
     * at once. Held until the end of the transaction; take it before the ticket rows.
     */
    void lockCompany(UUID companyId) {
        jdbc.sql("select pg_advisory_xact_lock(hashtextextended(?, 0))").param("ticket_relation:" + companyId).query((rs, row) -> 1).single();
    }

    List<Relation> relationsOf(UUID companyId, UUID ticketId) {
        return jdbc.sql("select " + RELATION + " from ticket_relation where company_id = ? and (from_ticket = ? or to_ticket = ?) order by created_at, id")
            .params(companyId, ticketId, ticketId).query((rs, n) -> relation(rs)).list();
    }

    Optional<Relation> find(UUID companyId, UUID id) {
        return jdbc.sql("select " + RELATION + " from ticket_relation where company_id = ? and id = ?").params(companyId, id)
            .query((rs, n) -> relation(rs)).optional();
    }

    int count(UUID ticketId) {
        return jdbc.sql("select count(*) from ticket_relation where from_ticket = ? or to_ticket = ?").params(ticketId, ticketId)
            .query(Integer.class).single();
    }

    boolean exists(String kind, UUID from, UUID to) {
        return jdbc.sql("select exists(select 1 from ticket_relation where kind = ? and from_ticket = ? and to_ticket = ?)")
            .params(kind, from, to).query(Boolean.class).single();
    }

    boolean hasOriginal(UUID ticketId) {
        return jdbc.sql("select exists(select 1 from ticket_relation where kind = 'duplicate_of' and from_ticket = ?)").param(ticketId)
            .query(Boolean.class).single();
    }

    /** Whether {@code to} already reaches {@code from} over relations of this kind, so a new edge from {@code from} to {@code to} would close a cycle. */
    boolean reaches(String kind, UUID to, UUID from) {
        return jdbc.sql("""
                with recursive walk(id) as (
                    select cast(? as uuid)
                    union
                    select r.to_ticket from ticket_relation r join walk w on r.from_ticket = w.id where r.kind = ?
                )
                select exists(select 1 from walk where id = ?)
                """).params(to, kind, from).query(Boolean.class).single();
    }

    void insert(Relation relation) {
        jdbc.sql("insert into ticket_relation (" + RELATION + ") values (?, ?, ?, ?, ?, ?, ?)")
            .params(relation.id(), relation.companyId(), relation.kind(), relation.from(), relation.to(), ts(relation.createdAt()), relation.createdBy())
            .update();
    }

    void delete(UUID id) {
        jdbc.sql("delete from ticket_relation where id = ?").param(id).update();
    }

    /** The relations "blocks" that end at one of the tickets. */
    List<Relation> blockersOf(UUID companyId, Collection<UUID> ticketIds) {
        if (ticketIds.isEmpty()) {
            return List.of();
        }
        return jdbc.sql("select " + RELATION + " from ticket_relation where company_id = :company and kind = 'blocks' and to_ticket in (:ids)")
            .param("company", companyId).param("ids", ticketIds).query((rs, n) -> relation(rs)).list();
    }

    List<WikiLink> wikiLinks(UUID companyId, UUID ticketId) {
        return jdbc.sql("select " + WIKI + " from ticket_wiki_link where company_id = ? and ticket_id = ? order by linked_at, page_id")
            .params(companyId, ticketId).query((rs, n) -> wiki(rs)).list();
    }

    List<WikiLink> ticketsOfPage(UUID companyId, UUID pageId) {
        return jdbc.sql("select " + WIKI + " from ticket_wiki_link where company_id = ? and page_id = ? order by linked_at, ticket_id")
            .params(companyId, pageId).query((rs, n) -> wiki(rs)).list();
    }

    boolean wikiLinked(UUID ticketId, UUID pageId) {
        return jdbc.sql("select exists(select 1 from ticket_wiki_link where ticket_id = ? and page_id = ?)").params(ticketId, pageId)
            .query(Boolean.class).single();
    }

    int wikiCount(UUID ticketId) {
        return jdbc.sql("select count(*) from ticket_wiki_link where ticket_id = ?").param(ticketId).query(Integer.class).single();
    }

    void insert(WikiLink link) {
        jdbc.sql("insert into ticket_wiki_link (" + WIKI + ") values (?, ?, ?, ?, ?)")
            .params(link.ticketId(), link.pageId(), link.companyId(), ts(link.linkedAt()), link.linkedBy()).update();
    }

    void deleteWiki(UUID ticketId, UUID pageId) {
        jdbc.sql("delete from ticket_wiki_link where ticket_id = ? and page_id = ?").params(ticketId, pageId).update();
    }
}
