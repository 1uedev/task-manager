package taskmanager.ai;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * TASK-149 (F4): the white space of Java's {@code String.strip} and {@code isBlank} as the shared catalog
 * contracts/cases/strip-whitespace.json lists it. The interface (javaStrip) and the stand in of the browser tests run over every
 * code point against the same list, so no place of the AI assistance strips with JavaScript's trim by mistake.
 */
class StripWhitespaceCatalogTest {
    private static final JsonMapper JSON = JsonMapper.builder().build();

    private static JsonNode catalog() throws IOException {
        return JSON.readTree(Files.readString(Path.of("..", "contracts", "cases", "strip-whitespace.json")));
    }

    @Test
    void theRangesAreExactlyTheCodePointsTheJdkStrips() throws IOException {
        List<int[]> listed = new ArrayList<>();
        for (JsonNode range : catalog().get("ranges")) {
            listed.add(new int[] { range.get(0).asInt(), range.get(1).asInt() });
        }
        List<String> failures = new ArrayList<>();
        for (int codePoint = 0; codePoint <= Character.MAX_CODE_POINT; codePoint++) {
            boolean inCatalog = false;
            for (int[] range : listed) {
                inCatalog |= codePoint >= range[0] && codePoint <= range[1];
            }
            String text = new String(Character.toChars(codePoint));
            // strip() itself, not only Character.isWhitespace: the catalog describes what the server does to a value.
            boolean stripped = text.strip().isEmpty();
            if (inCatalog != stripped || inCatalog != text.isBlank() || inCatalog != Character.isWhitespace(codePoint)) {
                failures.add("U+" + Integer.toHexString(codePoint).toUpperCase());
            }
        }
        assertEquals(List.of(), failures);
    }

    @Test
    void everyNamedValueIsStrippedAsListed() throws IOException {
        List<String> failures = new ArrayList<>();
        int count = 0;
        for (JsonNode entry : catalog().get("strips")) {
            count++;
            String value = entry.get("value").asString();
            if (!value.strip().equals(entry.get("stripped").asString())) {
                failures.add(entry.get("name").asString());
            }
        }
        assertEquals(List.of(), failures);
        assertEquals(12, count, "every case ran");
    }
}
