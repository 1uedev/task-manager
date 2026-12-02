package taskmanager.assist;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * The shared case catalog contracts/cases/assist-routes.json for the server tests (TASK-148, TASK-149): reading it, the texts it
 * describes and the comparison of an answer with what a case expects. The stand in of the browser tests reads the same file.
 */
final class AssistCatalog {
    private static final JsonMapper JSON = JsonMapper.builder().build();

    private AssistCatalog() {
    }

    static JsonNode read() {
        try {
            return JSON.readTree(Files.readString(Path.of("..", "contracts", "cases", "assist-routes.json")));
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    /** A text of the catalog: a string, or {@code around} + {@code times} times {@code repeat} + {@code around}. */
    static String spec(JsonNode text) {
        if (text.isString()) {
            return text.asString();
        }
        String around = text.has("around") ? text.get("around").asString() : "";
        return around + text.get("repeat").asString().repeat(text.get("times").asInt()) + around;
    }

    /** The status and code of an answer next to what the case expects, and its violations when the case names them; null when they agree. */
    static String disagreement(String name, JsonNode expected, int status, String code, List<String> violations, String body) {
        int wantedStatus = expected.get("status").asInt();
        String wantedCode = expected.get("code").isNull() ? null : expected.get("code").asString();
        String actual = status >= 400 ? code : null;
        if (status == wantedStatus && Objects.equals(wantedCode, actual)) {
            JsonNode named = expected.get("violations");
            if (named != null) {
                List<String> wanted = new ArrayList<>();
                named.forEach(v -> wanted.add(v.asString()));
                if (!wanted.equals(violations)) {
                    return name + ": violations " + violations + " instead of " + wanted;
                }
            }
            return null;
        }
        return name + ": " + status + " " + actual + " instead of " + wantedStatus + " " + wantedCode + " (" + body + ")";
    }
}
