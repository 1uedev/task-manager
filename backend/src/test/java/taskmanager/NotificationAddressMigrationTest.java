package taskmanager;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import taskmanager.platform.MailAddress;

/**
 * Migration V0079 (TASK-196, DEC-209; finding F3 of the Claude review and hint H2 of the Codex review of TASK-194): the check of
 * the address of an account states the one rule of {@link MailAddress}. An address stored before it that breaks the rule is
 * removed instead of making the migration fail, the others stay, and afterwards the database accepts exactly what the rule
 * accepts. Synthetic addresses only.
 */
class NotificationAddressMigrationTest {
    private static final String LABEL_63 = "b".repeat(63);
    private static final String LABEL_64 = "b".repeat(64);

    @Test
    void anAddressThatBreaksTheRuleIsRemovedAndTheOthersStay() throws Exception {
        String url = TestDatabase.createEmptyDatabase();
        migrate(url, "0078");
        JdbcTemplate db = db(url);
        Map<String, String> stored = new LinkedHashMap<>();
        stored.put("lea@firma.example", "lea@firma.example");
        stored.put("lang@x." + LABEL_63 + ".example", "lang@x." + LABEL_63 + ".example");
        // V0077 let these through: a label of 64 characters, a local part of 65 characters (one atom of 64 plus one), an atom of 65.
        stored.put("zu@x." + LABEL_64 + ".example", null);
        stored.put("a".repeat(64) + ".b@firma.example", null);
        stored.put("a".repeat(65) + "@firma.example", null);
        Map<String, UUID> ids = new LinkedHashMap<>();
        int n = 0;
        for (String address : stored.keySet()) {
            UUID id = UUID.randomUUID();
            ids.put(address, id);
            db.update("insert into identity_account (id, username, password_hash, password_change_required, active, created_at, updated_at, email) "
                + "values (?, ?, 'x', false, true, now(), now(), ?)", id, "mig" + (n++) + "-user", address);
        }
        migrate(url, null);
        for (var entry : stored.entrySet()) {
            String now = db.queryForObject("select email from identity_account where id = ?", String.class, ids.get(entry.getKey()));
            assertEquals(entry.getValue(), now, entry.getKey());
        }
    }

    @Test
    void theDatabaseAcceptsExactlyWhatTheRuleAccepts() throws Exception {
        String url = TestDatabase.createEmptyDatabase();
        migrate(url, null);
        JdbcTemplate db = db(url);
        UUID id = UUID.randomUUID();
        db.update("insert into identity_account (id, username, password_hash, password_change_required, active, created_at, updated_at) "
            + "values (?, 'rule-user', 'x', false, true, now(), now())", id);
        List<String> values = List.of("lea@firma.example", "a.b+c@sub.firma.example", "a@b", "a@b.c", "1@2.3", "a-b@c-d.example",
            "a".repeat(64) + "@firma.example", "a".repeat(64) + ".b@firma.example", "a".repeat(65) + "@firma.example",
            "lea@" + LABEL_63 + ".example", "lea@" + LABEL_64 + ".example", "lea@x." + LABEL_63, "lea@x." + LABEL_64,
            "a".repeat(64) + "@" + LABEL_63 + "." + LABEL_63 + "." + "c".repeat(61),
            "a".repeat(64) + "@" + LABEL_63 + "." + LABEL_63 + "." + "c".repeat(62),
            "lea@-firma.example", "lea@firma-.example", "lea@firma..example", "lea@.firma.example", "lea@firma.example.", ".lea@firma.example",
            "lea.@firma.example", "le..a@firma.example", "lea@", "@firma.example", "lea", "lea@@firma.example", "lea@firma.exämple",
            "léa@firma.example", "lea@[127.0.0.1]", "\"lea\"@firma.example", "le a@firma.example", "lea@firma.example>", "lea@firma_example.example",
            "lea@firma.example, kim@firma.example", "lea@firma.example\nBcc: x@firma.example", "!#$%&'*+/=?^_`{|}~-@firma.example", "x@");
        for (String value : values) {
            boolean rule = MailAddress.normalize(value) != null && MailAddress.normalize(value).equals(value);
            boolean database;
            try {
                db.update("update identity_account set email = ? where id = ?", value, id);
                database = true;
            } catch (DataIntegrityViolationException refused) {
                database = false;
            }
            assertEquals(rule, database, "rule and database agree on " + value.replace("\n", "\\n"));
        }
        db.update("update identity_account set email = null where id = ?", id);
        assertNull(db.queryForObject("select email from identity_account where id = ?", String.class, id));
        assertThrows(DataIntegrityViolationException.class, () -> db.update("update identity_account set email = ? where id = ?", "LEA@firma.example", id),
            "the database keeps lower case");
    }

    private static void migrate(String url, String target) {
        var configuration = Flyway.configure().dataSource(url, TestDatabase.username(), TestDatabase.password());
        (target == null ? configuration : configuration.target(target)).load().migrate();
    }

    private static JdbcTemplate db(String url) {
        return new JdbcTemplate(new DriverManagerDataSource(url, TestDatabase.username(), TestDatabase.password()));
    }
}
