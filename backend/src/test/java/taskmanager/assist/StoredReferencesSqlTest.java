package taskmanager.assist;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.EnumSet;
import java.util.Set;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.JsonNodeType;

/**
 * TASK-159, F1: the list of whole record states of the tests is complete by construction. A JSON value has one of six types, a key
 * can be missing, and a record the start wrote is an object; the list must set the key {@code references} to a value of every type
 * and the whole {@code sources} value to every type other than an object (an object is the form of a whole record), so no state in
 * which "nothing of the record is left" can be forgotten the way the first matrix forgot the key and the explicit null.
 */
class StoredReferencesSqlTest {
    private static final ObjectMapper JSON = new ObjectMapper();
    /** The types a parsed JSON text can have; MISSING stands for a key that is not there, BINARY and POJO do not occur in text. */
    private static final Set<JsonNodeType> TYPES = EnumSet.of(JsonNodeType.NULL, JsonNodeType.BOOLEAN, JsonNodeType.NUMBER,
        JsonNodeType.STRING, JsonNodeType.ARRAY, JsonNodeType.OBJECT);

    @Test
    void theKeyIsTriedMissingAndWithEveryJsonType() {
        Set<JsonNodeType> seen = EnumSet.noneOf(JsonNodeType.class);
        for (String state : StoredReferencesSql.WHOLE_STATES) {
            if (state.startsWith("whole:") && !state.equals("whole:remove")) {
                seen.add(JSON.readTree(state.substring("whole:".length())).getNodeType());
            }
        }
        assertEquals(TYPES, seen, "the key `references` is set to a value of every JSON type");
        assertTrue(StoredReferencesSql.WHOLE_STATES.contains("whole:remove"), "the key `references` missing");
    }

    @Test
    void theWholeSourcesValueIsTriedWithEveryTypeThatIsNoRecordAndWithAnObjectWithoutTheKey() {
        Set<JsonNodeType> seen = EnumSet.noneOf(JsonNodeType.class);
        for (String state : StoredReferencesSql.WHOLE_STATES) {
            if (state.startsWith("sources:")) {
                JsonNode node = JSON.readTree(state.substring("sources:".length()));
                seen.add(node.getNodeType());
                if (node.isObject()) {
                    assertTrue(!node.has("references"), "an object of `sources` has no key `references`: " + state);
                }
            }
        }
        assertEquals(TYPES, seen, "the whole `sources` value has every JSON type, an object only without the key");
    }

    @Test
    void everyStateBecomesOneStatementOfItsKind() {
        assertEquals("sources - 'references'", StoredReferencesSql.change("whole:remove"));
        assertEquals("jsonb_set(sources, '{references}', 'null'::jsonb)", StoredReferencesSql.change("whole:null"));
        assertEquals("'[]'::jsonb", StoredReferencesSql.change("sources:[]"));
        assertEquals("sources #- '{references,digest}'", StoredReferencesSql.change("remove:digest"));
        assertEquals("jsonb_set(sources, '{references,digest}', 'null')", StoredReferencesSql.change("'{references,digest}', 'null'"));
    }
}
