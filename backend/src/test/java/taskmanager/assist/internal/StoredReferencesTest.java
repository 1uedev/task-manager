package taskmanager.assist.internal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;
import taskmanager.platform.ApiProblemException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * TASK-153, F3: the strict reading of stored references and the one decision between a changed source and a technical failure.
 * Pure tests without a database: every kind of broken value and every kind of refusal of a port.
 */
class StoredReferencesTest {
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final String DIGEST = "a".repeat(64);

    private static JsonNode node(String json) {
        return JSON.readTree(json);
    }

    @Test
    void aChecksumIsExactlyAnSha256InLowerCaseHex() {
        assertEquals(DIGEST, StoredReferences.checksum(node("\"" + DIGEST + "\""), "digest"));
        for (String broken : List.of("null", "\"\"", "7", "\"" + "a".repeat(63) + "\"", "\"" + "a".repeat(65) + "\"", "\"" + "A".repeat(64) + "\"",
            "\"" + "g".repeat(64) + "\"", "[]", "{}", "true")) {
            assertThrows(IllegalStateException.class, () -> StoredReferences.checksum(node(broken), "digest"), broken);
        }
    }

    /** TASK-155, F3: a record has exactly the keys the start wrote; a missing key is no explicit null and no extra key is allowed. */
    @Test
    void aRecordHasExactlyTheKeysTheStartWrote() {
        StoredReferences.shape(node("{\"a\":1,\"b\":null}"), "a", "b");
        for (String broken : List.of("{\"a\":1}", "{\"b\":null}", "{}", "{\"a\":1,\"b\":null,\"c\":2}", "{\"a\":1,\"c\":null}", "null", "[]", "\"a\"", "7")) {
            assertThrows(IllegalStateException.class, () -> StoredReferences.shape(node(broken), "a", "b"), broken);
        }
        assertTrue(StoredReferences.explicitNull(node("{\"b\":null}").path("b")));
        assertFalse(StoredReferences.explicitNull(node("{}").path("b")), "a missing key is no explicit null");
        assertFalse(StoredReferences.explicitNull(node("{\"b\":0}").path("b")));
        assertFalse(StoredReferences.explicitNull(node("{\"b\":\"\"}").path("b")));
    }

    @Test
    void aLanguageIsExactlyGermanOrEnglish() {
        assertEquals("de", StoredReferences.language(node("\"de\"")));
        assertEquals("en", StoredReferences.language(node("\"en\"")));
        for (String broken : List.of("null", "\"\"", "\"DE\"", "\"fr\"", "\"de \"", "1", "[]")) {
            assertThrows(IllegalStateException.class, () -> StoredReferences.language(node(broken)), broken);
        }
    }

    @Test
    void numbersAreWholeInRangeAndOfTheRightKind() {
        assertEquals(1, StoredReferences.integer(node("1"), "revision", 1));
        assertEquals(7L, StoredReferences.number(node("7"), "number", 1));
        assertEquals(1L << 40, StoredReferences.number(node(Long.toString(1L << 40)), "number", 1));
        for (String broken : List.of("0", "-1", "\"1\"", "1.5", "null", "true", "[]", "3000000000")) {
            assertThrows(IllegalStateException.class, () -> StoredReferences.integer(node(broken), "revision", 1), "integer " + broken);
        }
        for (String broken : List.of("0", "-1", "\"1\"", "1.5", "null", "true", "99999999999999999999999")) {
            assertThrows(IllegalStateException.class, () -> StoredReferences.number(node(broken), "number", 1), "number " + broken);
        }
    }

    @Test
    void thePurposeIsExactlyTheOneNamed() {
        StoredReferences.purpose(node("\"summary\""), "summary");
        for (String broken : List.of("\"mail\"", "\"\"", "null", "1")) {
            assertThrows(IllegalStateException.class, () -> StoredReferences.purpose(node(broken), "summary"), broken);
        }
    }

    @Test
    void onlyAMissingSuggestionRowIsNothingStoredAndAnEmptyRecordIsBroken() {
        // TASK-159, F1: Java null is what the port hands out when there is no row; every node of a row that is there is a record.
        assertTrue(StoredReferences.absent(null));
        assertFalse(StoredReferences.absent(node("null")));
        assertFalse(StoredReferences.absent(JSON.missingNode()));
        assertFalse(StoredReferences.absent(node("{}")));
        assertFalse(StoredReferences.absent(node("0")));
        for (String broken : List.of("null", "true", "false", "0", "1.5", "\"\"", "\"x\"", "[]", "[{}]", "{}")) {
            assertThrows(IllegalStateException.class, () -> StoredReferences.shape(node(broken), "purpose"), broken);
        }
        assertThrows(IllegalStateException.class, () -> StoredReferences.shape(JSON.missingNode(), "purpose"), "missing node");
        assertThrows(IllegalStateException.class, () -> StoredReferences.shape(null, "purpose"), "no node at all");
        StoredReferences.shape(node("{\"purpose\": null}"), "purpose");
    }

    @Test
    void onlyTheExpectedRefusalsMakeASuggestionInvalid() {
        for (String code : StoredReferences.TICKET_REFUSALS) {
            assertFalse(StoredReferences.invalidOrTechnical(ApiProblemException.of(403, code), StoredReferences.TICKET_REFUSALS), code);
        }
        for (String code : StoredReferences.REQUIREMENT_REFUSALS) {
            assertFalse(StoredReferences.invalidOrTechnical(ApiProblemException.of(404, code), StoredReferences.REQUIREMENT_REFUSALS), code);
        }
        for (String code : StoredReferences.WIKI_REFUSALS.stream().filter(code -> !code.equals("section.invalid")).toList()) {
            assertFalse(StoredReferences.invalidOrTechnical(ApiProblemException.of(404, code), StoredReferences.WIKI_REFUSALS), code);
        }
        assertFalse(StoredReferences.invalidOrTechnical(
            ApiProblemException.withViolations(400, "request.invalid", List.of("section.invalid")), StoredReferences.WIKI_REFUSALS));
    }

    @Test
    void everyOtherAnswerOfAPortIsATechnicalFailure() {
        // A 5xx is passed on as it is, so the retry rules of the controller see it.
        ApiProblemException busy = ApiProblemException.of(503, "ai.db_busy");
        assertSame(busy, assertThrows(ApiProblemException.class, () -> StoredReferences.invalidOrTechnical(busy, StoredReferences.TICKET_REFUSALS)));
        // A 4xx that is no expected refusal says the record or the application is broken.
        for (ApiProblemException unexpected : List.of(ApiProblemException.of(404, "requirement.revision_not_found"),
            ApiProblemException.of(400, "request.invalid"), ApiProblemException.of(409, "ticket.version_conflict"),
            ApiProblemException.withViolations(400, "request.invalid", List.of("language.invalid")),
            ApiProblemException.of(404, "wiki.page_not_found"))) {
            assertThrows(IllegalStateException.class, () -> StoredReferences.invalidOrTechnical(unexpected, StoredReferences.REQUIREMENT_REFUSALS),
                unexpected.status() + " " + unexpected.code());
        }
        // A code of one use case is not expected at another.
        assertThrows(IllegalStateException.class,
            () -> StoredReferences.invalidOrTechnical(ApiProblemException.of(404, "ticket.not_found"), StoredReferences.WIKI_REFUSALS));
        // A section violation is expected only where the use case has sections.
        assertThrows(IllegalStateException.class, () -> StoredReferences.invalidOrTechnical(
            ApiProblemException.withViolations(400, "request.invalid", List.of("section.invalid")), StoredReferences.TICKET_REFUSALS));
    }
}
