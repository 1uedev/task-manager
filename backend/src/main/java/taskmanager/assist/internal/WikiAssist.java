package taskmanager.assist.internal;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import taskmanager.platform.Snapshots;
import taskmanager.ai.AiRequest;
import taskmanager.ai.AiRuns;
import taskmanager.ai.AiSource;
import taskmanager.ai.AiUseCase;
import taskmanager.permissions.AccessContext;
import taskmanager.permissions.PermissionDenied;
import taskmanager.platform.ApiProblemException;
import taskmanager.wiki.WikiDrafts;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * The AI revision of a wiki draft (TASK-127, DEC-173, rule 2). A start passes one section of the current draft, or the whole
 * language version, as simple Markdown in which images, links to wiki pages and every block it cannot hold are placeholders,
 * with the goal of the person. An answer that loses, doubles or moves a placeholder is refused when the execution ends (prüffall
 * A05). The result is brought into its form on the server: the section before and after and the whole draft with the revised
 * section, checked like a save. The draft itself is not changed here; the person takes the result into the editor, saves it with
 * the normal save and publishes it, if at all, with the separate action. Every reading checks that the section is still the same
 * for the person, so a changed draft or a lost right makes the suggestion invalid (prüffall A09).
 */
@Service
public class WikiAssist {
    /** The kind of object of the revision in the AI foundation; its guard answers only for it. */
    public static final String OBJECT_KIND = "wiki_page";
    static final String PURPOSE = "wiki";
    private static final int GOAL_MAX = 500;
    private static final JsonMapper JSON = JsonMapper.builder().build();

    private final WikiDrafts wiki;
    private final AiRuns runs;
    private final Snapshots read;

    WikiAssist(WikiDrafts wiki, AiRuns runs, PlatformTransactionManager transactions) {
        this.wiki = wiki;
        this.runs = runs;
        // TASK-150, F2: every reading over several statements reads one snapshot of the database, see Snapshots.
        this.read = Snapshots.of(transactions);
    }

    /** The fixed goals of the interface; {@code custom} takes the own text of the person. */
    public enum Goal {
        SHORTER("shorter"), CLEARER("clearer"), FACTUAL("factual"), CUSTOM("custom");

        private final String key;

        Goal(String key) {
            this.key = key;
        }

        public static Goal of(String key) {
            for (Goal goal : values()) {
                if (goal.key.equals(key)) {
                    return goal;
                }
            }
            return null;
        }
    }

    /** A started revision of one section of the draft at {@code revision}. */
    public record Started(UUID runId, String language, int revision, Integer section, String heading) {
    }

    /** The result in place of its section, see {@link WikiDrafts.Revised}, with the notes of the model. */
    public record Result(int revision, Integer section, String heading, JsonNode original, JsonNode revised, JsonNode document,
            List<String> notes) {
    }

    /** The references kept with the suggestion; never sent to the model. */
    record References(String purpose, String language, Integer section, String heading, String fingerprint, List<String> placeholders) {
    }

    /** Whether the person may start a revision of the page now; a snapshot for the interface, never an authorization. */
    public boolean usable(AccessContext actor, UUID pageId, String language) {
        try {
            return Boolean.TRUE.equals(read.execute(status -> {
                WikiDrafts.Section section = wiki.section(actor, pageId, language, null, null);
                return runs.usable(actor, section.projectId(), AiUseCase.WIKI_REVISION);
            }));
        } catch (ApiProblemException refused) {
            if (refused.status() == 403 || refused.status() == 409) {
                return false;
            }
            throw refused;
        }
    }

    /**
     * Starts the revision of a section of the draft at exactly {@code revision}, or of the whole version without a section. The
     * language of the model is the language of the version.
     */
    public Started start(AccessContext actor, UUID pageId, String language, Integer revision, Integer section, String goalKey, String ownGoal) {
        Goal goal = Goal.of(goalKey);
        String custom = ownGoal == null ? null : ownGoal.strip();
        List<String> violations = new ArrayList<>();
        if (revision == null) {
            violations.add("revision.invalid");
        }
        if (goal == null || goal == Goal.CUSTOM && (custom == null || custom.isEmpty() || custom.length() > GOAL_MAX)) {
            violations.add("goal.invalid");
        }
        if (!violations.isEmpty()) {
            throw ApiProblemException.withViolations(400, "request.invalid", violations);
        }
        // TASK-153, F2: the section and the start of the execution are one decision: the section is read in a snapshot, and the start
        // plans its execution (rights, assignment, model, access, skill) in that same snapshot before it writes its record.
        return read.execute(status -> {
            WikiDrafts.Section part = wiki.section(actor, pageId, language, revision, section);
            return startIn(actor, pageId, part, goal, custom);
        });
    }

    private Started startIn(AccessContext actor, UUID pageId, WikiDrafts.Section part, Goal goal, String custom) {
        if (part.empty()) {
            throw ApiProblemException.of(409, "assist.no_sources");
        }
        boolean de = !"en".equals(part.language());
        String label = part.section() == null ? (de ? "Ganze Seite" : "Whole page")
            : (de ? "Abschnitt „" + part.heading() + "“" : "Section “" + part.heading() + "”");
        AiSource source = new AiSource("S1", label, part.text(), true);
        References references = new References(PURPOSE, part.language(), part.section(), part.heading(), part.fingerprint(), part.placeholders());
        // The language of the execution is the language version itself (the wiki has de and en, the languages of the model);
        // the result route matches it against the version it names (TASK-147, F7).
        UUID run = runs.start(actor, new AiRequest(AiUseCase.WIKI_REVISION, part.language(), part.projectId(), OBJECT_KIND, pageId,
            (long) part.revision(), goal(goal, custom, de), List.of(source), references, false));
        return new Started(run, part.language(), part.revision(), part.section(), part.heading());
    }

    /**
     * The result of an execution of the person for this page and language version (TASK-147, F7): first the language like the
     * other routes of the wiki (400 for an unknown code, without a code the source language of the page) and the page (404
     * {@code wiki.page_not_found}), then the record of the execution, which must be one of the person, of this use case, this page
     * and this language version, else 404 {@code ai.run_not_found} in every state; only then the state: 409
     * {@code assist.not_ready} while it runs, 409 with the code of a failed or cancelled one; then, read after the execution, 403
     * {@code auth.forbidden} without {@code wiki.edit} and 409 {@code wiki.page_archived} (TASK-148, F3); then 409 with the reason
     * of an invalid suggestion; then the result checked like a save, 409 {@code wiki.section_changed} for a draft saved in
     * between and 409 {@code ai.invalid_output} also when the whole version with the result would exceed the size limit of the
     * wiki (TASK-148, H1).
     */
    public Result result(AccessContext actor, UUID pageId, String language, UUID runId) {
        // TASK-153, F2: the page and its language, the record and the suggestion with its check of the sources, the rights, the state of
        // the page and the draft the result is checked against are one decision and come from one snapshot of the database.
        return read.execute(status -> resultIn(actor, pageId, language, runId));
    }

    private Result resultIn(AccessContext actor, UUID pageId, String language, UUID runId) {
        String version = wiki.version(actor, pageId, language);
        AiRuns.Suggestion suggestion = runs.suggestion(actor, runId);
        if (suggestion.useCase() != AiUseCase.WIKI_REVISION || !OBJECT_KIND.equals(suggestion.objectKind()) || !pageId.equals(suggestion.objectId())
                || !version.equals(suggestion.language())) {
            throw ApiProblemException.of(404, "ai.run_not_found");
        }
        if (!"succeeded".equals(suggestion.state())) {
            if (("failed".equals(suggestion.state()) || "refused".equals(suggestion.state())) && suggestion.code() != null) {
                throw ApiProblemException.of(409, suggestion.code());
            }
            throw ApiProblemException.of(409, "cancelled".equals(suggestion.state()) ? "ai.cancelled" : "assist.not_ready");
        }
        // TASK-148, F3: the right to edit and the state of the page, read after the execution, before the general reason, which
        // would tell a lost wiki.edit or an archived page as ai.source_changed. TASK-150, F2: right, state and the draft the result
        // is checked against come from one snapshot, so a page archived or a right lost between the two readings is never missed.
        // TASK-159, F1 and H4: a record that cannot be read is the technical error (500). Where the guard of the run is reached, it is
        // raised while the run is read above (before the comparison with the page and the language version); where an invalidation
        // skipped the guard, it is raised here, after that comparison (404) and the 409 of a run that did not succeed. In both orders it
        // comes before the rights, the archive state and the invalidation.
        References references = references(suggestion.references());
        wiki.drafting(actor, pageId, version);
        if (suggestion.content() == null) {
            throw ApiProblemException.of(409, suggestion.invalid() != null ? suggestion.invalid() : "ai.suggestion_expired");
        }
        if (references == null || !version.equals(references.language())) {
            throw ApiProblemException.of(404, "ai.run_not_found");
        }
        WikiDrafts.Revised revised = wiki.revise(actor, pageId, references.language(), references.section(), references.fingerprint(),
            suggestion.content().path("text").asString());
        List<String> notes = new ArrayList<>();
        suggestion.content().path("notes").forEach(note -> notes.add(note.asString()));
        return new Result(revised.revision(), references.section(), references.heading(), revised.original(), revised.revised(),
            revised.document(), List.copyOf(notes));
    }

    /** Whether the section is still the same for the person, checked in the snapshot of the caller or a fresh one. */
    boolean stillValid(AccessContext actor, UUID projectId, UUID objectId, String referencesJson) {
        try {
            // TASK-159, F1: the text of a record is never Java null; JSON null or a record without content is refused as broken.
            References references = references(JSON.readTree(referencesJson));
            WikiDrafts.Section section = read.execute(status -> wiki.section(actor, objectId, references.language(), null,
                references.section()));
            return section.projectId().equals(projectId) && section.fingerprint().equals(references.fingerprint());
        } catch (ApiProblemException refused) {
            // TASK-153, F3: only the refusals the rules expect make the suggestion invalid; a 5xx answer and any other answer of a
            // port are technical failures, never a statement about the sources.
            return StoredReferences.invalidOrTechnical(refused, StoredReferences.WIKI_REFUSALS);
        } catch (PermissionDenied refused) {
            // TASK-150, F3: only a refusal of the business rules (a lost right, a lost object) makes the suggestion invalid. A lock
            // conflict is passed on and answered 503 with a hint to repeat; every other failure, of the database or of the stored
            // references, takes the technical path and is never told as a changed source.
            return false;
        }
    }

    /** The check of the answer when the execution ends: every placeholder of the source once and in its kind of place (A05). */
    String contentProblem(String referencesJson, JsonNode content) {
        JsonNode node = JSON.readTree(referencesJson);
        if (node.isNull() || node.isMissingNode()) {
            // The references of the plan of this run, not a stored record: a run without any is no revision of a section.
            return "ai.invalid_output";
        }
        References references = references(node);
        return WikiDrafts.problem(content.path("text").asString(), references.placeholders());
    }

    /**
     * The references of a revision as the start wrote them, read strictly (TASK-153, F3): purpose, the language version, the
     * number of the section (at least 1) or null for the whole version, the heading or null, the fingerprint as SHA-256 and the
     * placeholders as strings. {@code null} only where there is no suggestion row to read (the node is Java {@code null}); any
     * other deviation, also a missing record or an explicit JSON null, is a broken record and takes the technical path
     * (TASK-159, F1).
     */
    private static References references(JsonNode node) {
        if (StoredReferences.absent(node)) {
            return null;
        }
        // TASK-155, F3: every key is written by the start; `section` and `heading` are explicit nulls together for the whole version
        // and a number with a text for a section, so a missing key is never read as the whole version.
        StoredReferences.shape(node, "purpose", "language", "section", "heading", "fingerprint", "placeholders");
        StoredReferences.purpose(node.path("purpose"), PURPOSE);
        JsonNode placeholdersNode = node.path("placeholders");
        if (!placeholdersNode.isArray()) {
            throw StoredReferences.unreadable("placeholders");
        }
        List<String> placeholders = new ArrayList<>();
        for (JsonNode token : placeholdersNode) {
            if (!token.isString()) {
                throw StoredReferences.unreadable("placeholders");
            }
            placeholders.add(token.asString());
        }
        JsonNode section = node.path("section");
        JsonNode heading = node.path("heading");
        if (StoredReferences.explicitNull(section) != StoredReferences.explicitNull(heading) || !heading.isNull() && !heading.isString()) {
            throw StoredReferences.unreadable("heading");
        }
        return new References(PURPOSE, StoredReferences.language(node.path("language")),
            StoredReferences.explicitNull(section) ? null : (Integer) StoredReferences.integer(section, "section", 1),
            StoredReferences.explicitNull(heading) ? null : heading.asString(),
            StoredReferences.checksum(node.path("fingerprint"), "fingerprint"), List.copyOf(placeholders));
    }

    private static String goal(Goal goal, String custom, boolean de) {
        return switch (goal) {
            case SHORTER -> de ? "Fasse den Text kürzer." : "Make the text shorter.";
            case CLEARER -> de ? "Gliedere den Text klarer." : "Structure the text more clearly.";
            case FACTUAL -> de ? "Formuliere den Text sachlicher." : "Make the wording more factual.";
            case CUSTOM -> custom;
        };
    }
}
