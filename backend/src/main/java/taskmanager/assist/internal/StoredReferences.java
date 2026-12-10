package taskmanager.assist.internal;

import java.util.Set;
import java.util.regex.Pattern;
import taskmanager.platform.ApiProblemException;
import tools.jackson.databind.JsonNode;

/**
 * The strict reading of the references a start stored with its suggestion (TASK-153, F3). They are written by the application
 * itself, so a record that does not have exactly the form the start wrote is broken: a revision outside its range, a language that
 * is none of ours, a checksum that is no SHA-256 or an entry that is missing is no statement about the sources, and is never read
 * as a change of them. Every reader names the first violation with {@link #unreadable} and the caller takes the technical path
 * (500) instead of telling the person that a source changed.
 *
 * <p>Only one thing is "nothing stored" (TASK-159, F1): there is no suggestion row to read, because it expired and the clean up
 * deleted it, or the execution has none. The port then hands out Java {@code null}, which every reader reads as {@code null}. A
 * suggestion row whose record has no key {@code references}, holds an explicit JSON null there or anything but an object is
 * broken like a record with a broken key, whatever else made the suggestion invalid before: the reader reads the node the port
 * hands out, and a node that is there but empty is no statement that nothing was stored.
 */
final class StoredReferences {
    private static final Pattern SHA_256 = Pattern.compile("[0-9a-f]{64}");

    private StoredReferences() {
    }

    /**
     * {@code true} when there is no suggestion row, so no record to read: the port hands out Java {@code null}. A node that is
     * missing (the key {@code references} is not in the record) or an explicit JSON null is not absent but a broken record, and
     * {@link #shape} refuses it (TASK-159, F1).
     */
    static boolean absent(JsonNode node) {
        return node == null;
    }

    /**
     * The record has exactly the keys the start wrote, each of them present (TASK-155, F3). A missing key is broken like a key of
     * the wrong type; only the keys a reader names as nullable may carry an explicit {@code null}, and that null is a statement of
     * the start (an older revision, a whole version), which a missing key is not. A key the start never wrote is broken too.
     */
    static void shape(JsonNode node, String... keys) {
        if (node == null || node.isMissingNode() || node.isNull()) {
            throw unreadable("none");
        }
        if (!node.isObject() || node.size() != keys.length) {
            throw unreadable("keys");
        }
        for (String key : keys) {
            if (!node.has(key)) {
                throw unreadable(key);
            }
        }
    }

    /** {@code true} for an explicit {@code null} of a key that is present; call after {@link #shape}. */
    static boolean explicitNull(JsonNode node) {
        return node != null && node.isNull();
    }

    static IllegalStateException unreadable(String what) {
        return new IllegalStateException("the stored references of a suggestion are unreadable: " + what);
    }

    /** The SHA-256 checksum in lower case hex that every start writes; empty or any other string is broken. */
    static String checksum(JsonNode node, String name) {
        if (!node.isString() || !SHA_256.matcher(node.asString()).matches()) {
            throw unreadable(name);
        }
        return node.asString();
    }

    /** One of the languages of the application, {@code de} or {@code en}, exactly. */
    static String language(JsonNode node) {
        if (!node.isString() || !"de".equals(node.asString()) && !"en".equals(node.asString())) {
            throw unreadable("language");
        }
        return node.asString();
    }

    /** A whole number of at least {@code minimum} that fits an {@code int}. */
    static int integer(JsonNode node, String name, int minimum) {
        if (!node.isInt() || node.asInt() < minimum) {
            throw unreadable(name);
        }
        return node.asInt();
    }

    /** A whole number of at least {@code minimum} that fits a {@code long}. */
    static long number(JsonNode node, String name, long minimum) {
        if (!node.isIntegralNumber() || !node.canConvertToLong() || node.asLong() < minimum) {
            throw unreadable(name);
        }
        return node.asLong();
    }

    /** The purpose a start wrote; any other value than the one named is broken. */
    static void purpose(JsonNode node, String expected) {
        if (!node.isString() || !expected.equals(node.asString())) {
            throw unreadable("purpose");
        }
    }

    /**
     * What a guard makes of the refusal of a port while it assembles the sources again (TASK-153, F3). Only the refusals the rules
     * expect there make a suggestion invalid: a lost right, a lost project or object, and for the wiki a section or version that
     * is gone. Every other answer, a 5xx or a 4xx that is no expected refusal (a revision that does not exist, an invalid
     * language), says that the stored record or the application is broken: it is passed on as a technical failure, never told as a
     * change of the sources.
     *
     * @return {@code false}, the suggestion is no longer valid; otherwise it throws
     */
    static boolean invalidOrTechnical(ApiProblemException refused, Set<String> expected) {
        if (refused.status() >= 500) {
            throw refused;
        }
        boolean section = refused.status() == 400 && "request.invalid".equals(refused.code()) && expected.contains("section.invalid")
            && refused.violations().contains("section.invalid");
        if (expected.contains(refused.code()) || section) {
            return false;
        }
        throw new IllegalStateException("a port refused the sources of a suggestion with an unexpected answer: " + refused.status() + " " + refused.code(), refused);
    }

    /** The refusals a guard of the ticket suggestions expects. */
    static final Set<String> TICKET_REFUSALS = Set.of("auth.forbidden", "project.not_found", "ticket.not_found");
    /**
     * The refusals a guard of the reply drafts expects (TASK-155, H2): besides the common ones the two states the support can reach
     * after the draft was written, a contact without address for a mail and no customer for the portal. Both say that the
     * customer context of the draft is gone and make the suggestion invalid; they are no technical error.
     */
    static final Set<String> DRAFT_REFUSALS = Set.of("auth.forbidden", "project.not_found", "ticket.not_found", "helpdesk.reply_no_contact",
        "helpdesk.portal_no_customer");
    /** The refusals a guard of the requirement review expects; a missing revision is no expected refusal, revisions are never deleted. */
    static final Set<String> REQUIREMENT_REFUSALS = Set.of("auth.forbidden", "project.not_found", "requirement.not_found");
    /** The refusals a guard of the wiki revision expects, with a section that no longer exists. */
    static final Set<String> WIKI_REFUSALS = Set.of("auth.forbidden", "project.not_found", "wiki.page_not_found", "wiki.language_not_found",
        "wiki.page_archived", "section.invalid");
}
