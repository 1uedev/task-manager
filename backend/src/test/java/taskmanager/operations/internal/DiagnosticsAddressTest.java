package taskmanager.operations.internal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** The address of the database in the diagnostics package: host, port, name and user, never a query or credentials (TASK-133, O16). */
class DiagnosticsAddressTest {
    @Test
    void theAddressIsReducedToWhatNamesTheDatabase() {
        Map<String, String> cases = new java.util.LinkedHashMap<>();
        cases.put("jdbc:postgresql://db:5432/taskmanager", "db|5432|taskmanager");
        cases.put("jdbc:postgresql://db/taskmanager?password=hunter2&user=x", "db|null|taskmanager");
        cases.put("jdbc:postgresql://user:hunter2@db:5433/taskmanager", "db|5433|taskmanager");
        cases.put("jdbc:postgresql://db:5432/taskmanager?sslmode=require#hunter2", "db|5432|taskmanager");
        for (var entry : cases.entrySet()) {
            var reduced = DiagnosticsCommandRunner.database(entry.getKey(), "app");
            assertEquals(entry.getValue(), reduced.get("host") + "|" + reduced.get("port") + "|" + reduced.get("name"), entry.getKey());
            assertFalse(reduced.toString().contains("hunter2"), entry.getKey());
            assertEquals("app", reduced.get("user"), entry.getKey());
        }
    }

    @Test
    void anAddressThatCannotBeReadShowsNothingOfItsText() {
        for (String broken : List.of("", "not a url", "jdbc:postgresql://exa mple/x?password=hunter2", "jdbc:postgresql://db:port/x?password=hunter2")) {
            var reduced = DiagnosticsCommandRunner.database(broken, "");
            assertFalse(reduced.toString().contains("hunter2"), broken);
            assertFalse(reduced.toString().contains("not a url"), broken);
            assertFalse(reduced.toString().contains("exa mple"), broken);
        }
    }
}
