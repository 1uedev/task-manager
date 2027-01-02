package taskmanager;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.Arrays;
import java.util.Map;
import java.util.UUID;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

/**
 * Migration V0080 (TASK-197, DEC-211): portal posts that existed before the upgrade stay unmarked and are no new answers
 * afterwards, with the version at 1. A fill of {@code joined_at} for old posts would make this test fail. The database
 * refuses a marking without a time of joining, half a marking and a time of joining at a post of the support. Synthetic data only.
 */
class PortalNewAnswersMigrationTest {
    private static final Instant T0 = Instant.parse("2026-12-01T10:00:00Z");

    @Test
    void postsThatExistedBeforeTheUpgradeStayUnmarked() throws Exception {
        String url = TestDatabase.createEmptyDatabase();
        migrate(url, "0079");
        JdbcTemplate db = db(url);
        UUID company = UUID.randomUUID(), project = UUID.randomUUID(), ticket = UUID.randomUUID();
        UUID customer = UUID.randomUUID(), support = UUID.randomUUID(), older = UUID.randomUUID(), newer = UUID.randomUUID(), answer = UUID.randomUUID();
        post(db, older, company, project, ticket, "customer", customer, T0);
        post(db, newer, company, project, ticket, "customer", customer, T0.plusSeconds(3600));
        post(db, answer, company, project, ticket, "support", support, T0.plusSeconds(7200));

        migrate(url, null);

        for (UUID id : new UUID[] { older, newer, answer }) {
            Map<String, Object> row = db.queryForMap("select joined_at, seen_at, seen_by, version from helpdesk_portal_post where id = ?", id);
            assertEquals(Arrays.asList(null, null, null, 1L), Arrays.asList(row.get("joined_at"), row.get("seen_at"), row.get("seen_by"),
                row.get("version")), id.toString());
        }
        assertEquals(0L, db.queryForObject("select count(*) from helpdesk_portal_post where company_id = ? and joined_at is not null and seen_at is null",
            Long.class, company));

        // A marking without a time of joining, half a marking and a time of joining at an answer of the support are refused.
        assertThrows(DataIntegrityViolationException.class,
            () -> db.update("update helpdesk_portal_post set seen_at = now(), seen_by = ? where id = ?", customer, older));
        assertThrows(DataIntegrityViolationException.class,
            () -> db.update("update helpdesk_portal_post set joined_at = now(), seen_at = now() where id = ?", newer));
        assertThrows(DataIntegrityViolationException.class,
            () -> db.update("update helpdesk_portal_post set joined_at = now() where id = ?", answer));
        // The right order is accepted.
        assertEquals(1, db.update("update helpdesk_portal_post set joined_at = created_at, seen_at = now(), seen_by = ? where id = ?", support, newer));
        assertEquals(1, db.update("update helpdesk_portal_post set joined_at = created_at where id = ?", older));
    }

    private static void post(JdbcTemplate db, UUID id, UUID company, UUID project, UUID ticket, String kind, UUID author, Instant at) {
        db.update("insert into helpdesk_portal_post (id, company_id, project_id, ticket_id, author_kind, author_id, body, created_at, position) "
            + "values (?, ?, ?, ?, ?, ?, 'Text', ?, case when ? = 'support' then 1 end)", id, company, project, ticket, kind, author,
            Timestamp.from(at), kind);
    }

    private static void migrate(String url, String target) {
        var configuration = Flyway.configure().dataSource(url, TestDatabase.username(), TestDatabase.password());
        (target == null ? configuration : configuration.target(target)).load().migrate();
    }

    private static JdbcTemplate db(String url) {
        return new JdbcTemplate(new DriverManagerDataSource(url, TestDatabase.username(), TestDatabase.password()));
    }
}
