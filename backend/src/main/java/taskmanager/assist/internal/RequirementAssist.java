package taskmanager.assist.internal;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import taskmanager.platform.Snapshots;
import taskmanager.ai.AiRequest;
import taskmanager.ai.AiRuns;
import taskmanager.ai.AiSource;
import taskmanager.ai.AiUseCase;
import taskmanager.identity.AccountNames;
import taskmanager.permissions.AccessContext;
import taskmanager.permissions.PermissionDenied;
import taskmanager.platform.ApiProblemException;
import taskmanager.projects.ProjectConfiguration;
import taskmanager.requirements.RequirementReviews;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * The AI review of a requirement (TASK-127, DEC-173, rule 1). A start passes exactly the revision the person sees, with what the
 * person may read of it: the title, the description, every acceptance criterion with its number and the readable custom fields,
 * each as a required source. The suggestion keeps a digest of these sources and of whether the revision is the current one;
 * every reading assembles them again for the person who reads, so a changed revision, a newer revision or a lost right makes it
 * invalid (prüffall A09). Nothing here changes the requirement: a proposal goes only into the editor and is saved, with If-Match,
 * by the normal save, which follows the rules of the revisions (prüffall A04). The review never approves and never changes the
 * status.
 *
 * <p>TASK-147: the start of the current revision names the version of the requirement the person sees (F2); the digest covers that
 * version and, for every revision, the number of the current revision, so a further save or a new revision makes the review
 * invalid. A take over reads the execution once more and checks on the server that its revision is the current one at the same
 * version, that the person has {@code requirement.edit}, that the requirement is not discarded and that the target field is
 * writable for the person (F3).
 */
@Service
public class RequirementAssist {
    /** The kind of object of the review in the AI foundation; its guard answers only for it. */
    public static final String OBJECT_KIND = "requirement";
    static final String PURPOSE = "review";
    private static final JsonMapper JSON = JsonMapper.builder().build();

    private final RequirementReviews requirements;
    private final AiRuns runs;
    private final ObjectProvider<AccountNames> names;
    private final Snapshots read;

    RequirementAssist(RequirementReviews requirements, AiRuns runs, ObjectProvider<AccountNames> names, PlatformTransactionManager transactions) {
        this.requirements = requirements;
        this.runs = runs;
        this.names = names;
        // TASK-150, F2: every reading over several statements reads one snapshot of the database, see Snapshots.
        this.read = Snapshots.of(transactions);
    }

    /**
     * What a source refers to: the title, the description, one criterion with its number or the custom fields, with exactly the
     * text the model receives (TASK-148, F4), so the interface counts the occurrences of a passage in the same text.
     */
    public record SourceRef(String id, String part, Integer criterion, String text) {
    }

    /**
     * A started review of one revision with the language it writes in and the sources it was given; {@code version} is the version
     * of the requirement it is bound to, null for an older revision, which never changes.
     */
    public record Started(UUID runId, String language, int revision, Long version, List<SourceRef> sources) {
    }

    /** The fields a proposal can go into: the title, the description or the acceptance criteria. */
    public static final List<String> FIELDS = List.of("title", "description", "criteria");

    /** What a take over may put into the editor: the suggestion of the execution for exactly this revision and version. */
    public record Takeover(int revision, long version, String field, JsonNode content) {
    }

    /** The assembled sources of one start or check. */
    record Context(UUID requirementId, UUID projectId, int revision, boolean current, int currentRevision, long version, String language,
            List<AiSource> sources, List<SourceRef> refs) {
        /**
         * Purpose, language, requirement, revision, whether it is current, the number of the current revision, for the current
         * revision the version of the requirement, and every source with what it refers to.
         */
        String digest() {
            List<String> parts = new ArrayList<>();
            parts.add(PURPOSE);
            parts.add(language);
            parts.add(requirementId.toString());
            parts.add(Integer.toString(revision));
            parts.add(Boolean.toString(current));
            parts.add(Integer.toString(currentRevision));
            parts.add(current ? Long.toString(version) : "");
            for (int i = 0; i < sources.size(); i++) {
                parts.add(sources.get(i).id());
                parts.add(sources.get(i).label());
                parts.add(sources.get(i).text());
                parts.add(refs.get(i).part());
                parts.add(refs.get(i).criterion() == null ? "" : refs.get(i).criterion().toString());
            }
            return Digests.of(parts);
        }
    }

    /** The references kept with the suggestion; never sent to the model. {@code version} is null for an older revision. */
    record References(String purpose, int revision, Long version, String language, String digest) {
    }

    /** Whether the person may start the review at the requirement now; a snapshot for the interface, never an authorization. */
    public boolean usable(AccessContext actor, UUID requirementId, int revision) {
        return Boolean.TRUE.equals(read.execute(status -> {
            RequirementReviews.Review review = requirements.review(actor, requirementId, revision);
            return runs.usable(actor, review.projectId(), AiUseCase.REQUIREMENT_REVIEW);
        }));
    }

    /**
     * Starts the review of the revision in {@code de} or {@code en}. For the current revision {@code version} is the version of the
     * requirement the person sees: without it 428 {@code requirement.precondition_required}, with another one 412
     * {@code requirement.version_conflict} (TASK-147, F2). An older revision never changes and needs no version.
     */
    public Started review(AccessContext actor, UUID requirementId, int revision, Long version, String requestedLanguage) {
        String language = "en".equals(requestedLanguage) ? "en" : "de";
        // TASK-153, F2: the sources and the start of the execution are one decision: the requirement is read in a snapshot, and the
        // start plans its execution (rights, assignment, model, access, skill) in that same snapshot before it writes its record.
        return read.execute(status -> reviewIn(actor, requirementId, revision, version, language));
    }

    private Started reviewIn(AccessContext actor, UUID requirementId, int revision, Long version, String language) {
        Context context = context(actor, requirementId, revision, language);
        if (context.current()) {
            if (version == null) {
                throw ApiProblemException.of(428, "requirement.precondition_required");
            }
            if (version != context.version()) {
                throw ApiProblemException.of(412, "requirement.version_conflict");
            }
        }
        if (context.sources().isEmpty()) {
            throw ApiProblemException.of(409, "assist.no_sources");
        }
        Long bound = context.current() ? context.version() : null;
        References references = new References(PURPOSE, revision, bound, language, context.digest());
        UUID run = runs.start(actor, new AiRequest(AiUseCase.REQUIREMENT_REVIEW, language, context.projectId(), OBJECT_KIND, requirementId,
            (long) revision, null, context.sources(), references, false));
        return new Started(run, language, revision, bound, context.refs());
    }

    /**
     * The suggestion of a review for a take over into the editor of {@code field} (TASK-147, F3; TASK-148, F3), in this order:
     * 400 for an unknown field (in the controller); 404 {@code requirement.not_found} when the person may not read the requirement,
     * before anything of the execution is told; 404 {@code ai.run_not_found} for an execution of another person, use case or
     * requirement; 409 {@code assist.not_ready} while it runs and 409 with the code of a failed or cancelled one. Then an expired
     * suggestion 409 {@code ai.suggestion_expired}, before any classification of revision and version (TASK-149, F3; TASK-150, H3):
     * the clean up deletes expired suggestions with their references at a moment nobody can tell, so an expired one carries no
     * references and answers the same with and without its row. Only then, for a suggestion still valid in time, the revision and
     * the version, before the general check of the suggestion can hide them behind its reason: 409
     * {@code assist.review_not_current} for a review started on an older revision, 412 {@code requirement.version_conflict} when
     * the version or the current revision changed since the start; after that 409 with the reason of any other invalidation
     * (configuration or rights of the AI changed, a read rule changed); then 403 {@code auth.forbidden} without
     * {@code requirement.edit}, 409 {@code requirement.discarded} at a discarded requirement and 403 {@code auth.forbidden} when the
     * person may not write the field. Version, current revision, rights, status and field rule come from one REPEATABLE READ reading
     * after the reading of the execution (TASK-150, F2), so a change that happened before the answer is never missed.
     */
    public Takeover takeover(AccessContext actor, UUID requirementId, UUID runId, String field) {
        // TASK-153, F2: the requirement and its rights, the record and the suggestion with its check of the sources and the state
        // the take over is checked against are one decision and come from one snapshot of the database.
        return read.execute(status -> takeoverIn(actor, requirementId, runId, field));
    }

    private Takeover takeoverIn(AccessContext actor, UUID requirementId, UUID runId, String field) {
        RequirementReviews.Editing editing = requirements.editing(actor, requirementId);
        AiRuns.Suggestion suggestion = runs.suggestion(actor, runId);
        if (suggestion.useCase() != AiUseCase.REQUIREMENT_REVIEW || !OBJECT_KIND.equals(suggestion.objectKind())
                || !requirementId.equals(suggestion.objectId())) {
            throw ApiProblemException.of(404, "ai.run_not_found");
        }
        if (!"succeeded".equals(suggestion.state())) {
            if (("failed".equals(suggestion.state()) || "refused".equals(suggestion.state())) && suggestion.code() != null) {
                throw ApiProblemException.of(409, suggestion.code());
            }
            throw ApiProblemException.of(409, "cancelled".equals(suggestion.state()) ? "ai.cancelled" : "assist.not_ready");
        }
        // TASK-159, F1 and H4: a record that cannot be read is the technical error (500). Where the guard of the run is reached, it
        // is raised while the run is read above (before the comparison with the requirement); where an invalidation skipped the guard,
        // it is raised here, after that comparison (404) and the 409 of a run that did not succeed. In both orders it comes before
        // revision and version, the invalidation, the rights, the status and the field rule.
        References references = references(suggestion.references());
        if (references != null) {
            if (references.version() == null) {
                // TASK-157, F3: an explicit null names a revision older than the current one; for the current revision the start
                // always wrote the version, so a null there is a broken record, the same answer as at the run route.
                if (references.revision() >= editing.currentRevision()) {
                    throw StoredReferences.unreadable("version");
                }
                throw ApiProblemException.of(409, "assist.review_not_current");
            }
            if (references.version() != editing.version() || references.revision() != editing.currentRevision()) {
                throw ApiProblemException.of(412, "requirement.version_conflict");
            }
        }
        if (suggestion.content() == null) {
            throw ApiProblemException.of(409, suggestion.invalid() != null ? suggestion.invalid() : "ai.suggestion_expired");
        }
        if (references == null) {
            throw ApiProblemException.of(404, "ai.run_not_found");
        }
        if (!editing.edit()) {
            throw ApiProblemException.of(403, "auth.forbidden");
        }
        if ("discarded".equals(editing.status())) {
            throw ApiProblemException.of(409, "requirement.discarded");
        }
        if (!editing.writable().contains(field)) {
            throw ApiProblemException.of(403, "auth.forbidden");
        }
        return new Takeover(references.revision(), editing.version(), field, suggestion.content());
    }

    /** Whether a review still matches what the person may read of the revision now, checked in the snapshot of the caller or a fresh one. */
    boolean stillValid(AccessContext actor, UUID projectId, UUID objectId, String referencesJson) {
        try {
            // TASK-159, F1: the text of a record is never Java null; JSON null or a record without content is refused as broken.
            References references = references(JSON.readTree(referencesJson));
            Context context = read.execute(status -> context(actor, objectId, references.revision(), references.language()));
            if (references.version() == null && context.current()) {
                // TASK-157, F3: no version is bound only to an older revision; the current one always carries its version.
                throw StoredReferences.unreadable("version");
            }
            return context.projectId().equals(projectId) && context.digest().equals(references.digest());
        } catch (ApiProblemException refused) {
            // TASK-153, F3: only the refusals the rules expect make the suggestion invalid; a 5xx answer and any other answer of a
            // port are technical failures, never a statement about the sources.
            return StoredReferences.invalidOrTechnical(refused, StoredReferences.REQUIREMENT_REFUSALS);
        } catch (PermissionDenied refused) {
            // TASK-150, F3: only a refusal of the business rules (a lost right, a lost object) makes the suggestion invalid. A lock
            // conflict is passed on and answered 503 with a hint to repeat; every other failure, of the database or of the stored
            // references, takes the technical path and is never told as a changed source.
            return false;
        }
    }

    /**
     * The references of a review as the start wrote them, read strictly (TASK-153, F3): purpose, a revision of at least 1, the
     * version of the requirement or null for an older revision, the language and the checksum. {@code null} only where there is
     * no suggestion row to read (the node is Java {@code null}); any other deviation, also a missing record or an explicit JSON
     * null, is a broken record and takes the technical path (TASK-159, F1).
     */
    private static References references(JsonNode node) {
        if (StoredReferences.absent(node)) {
            return null;
        }
        // TASK-155, F3: every key is written by the start; `version` is an explicit null for an older revision, a missing key
        // is a broken record and never an older revision.
        StoredReferences.shape(node, "purpose", "revision", "version", "language", "digest");
        StoredReferences.purpose(node.path("purpose"), PURPOSE);
        JsonNode version = node.path("version");
        return new References(PURPOSE, StoredReferences.integer(node.path("revision"), "revision", 1),
            StoredReferences.explicitNull(version) ? null : (Long) StoredReferences.number(version, "version", 0),
            StoredReferences.language(node.path("language")), StoredReferences.checksum(node.path("digest"), "digest"));
    }

    private Context context(AccessContext actor, UUID requirementId, int revision, String language) {
        RequirementReviews.Review review = requirements.review(actor, requirementId, revision);
        boolean de = !"en".equals(language);
        List<AiSource> sources = new ArrayList<>();
        List<SourceRef> refs = new ArrayList<>();
        if (review.title() != null && !review.title().isBlank()) {
            add(sources, refs, de ? "Titel von " + review.key() : "Title of " + review.key(), review.title().strip(), "title", null);
        }
        if (review.description() != null && !review.description().isBlank()) {
            add(sources, refs, de ? "Beschreibung" : "Description", review.description().strip(), "description", null);
        }
        if (review.criteria() != null) {
            if (review.criteria().stream().allMatch(c -> c.text() == null || c.text().isBlank())) {
                // Without criteria the model still sees that there are none, a finding of the kind missing_criterion.
                add(sources, refs, de ? "Abnahmekriterien" : "Acceptance criteria",
                    de ? "Es sind keine Abnahmekriterien erfasst." : "No acceptance criteria are recorded.", "criteria", null);
            }
            for (RequirementReviews.Criterion criterion : review.criteria()) {
                if (criterion.text() != null && !criterion.text().isBlank()) {
                    add(sources, refs, (de ? "Abnahmekriterium K" : "Acceptance criterion K") + criterion.id(), criterion.text().strip(),
                        "criterion", criterion.id());
                }
            }
        }
        StringBuilder fields = new StringBuilder();
        for (RequirementReviews.Field field : review.fields()) {
            String value = value(field.definition(), field.value(), de);
            if (value != null && !value.isBlank()) {
                fields.append(field.definition().name()).append(": ").append(value.strip().replace('\n', ' ')).append('\n');
            }
        }
        if (!fields.isEmpty()) {
            add(sources, refs, de ? "Eigene Felder" : "Custom fields", fields.toString().strip(), "fields", null);
        }
        return new Context(review.id(), review.projectId(), review.revision(), review.current(), review.currentRevision(), review.version(),
            de ? "de" : "en", List.copyOf(sources), List.copyOf(refs));
    }

    private static void add(List<AiSource> sources, List<SourceRef> refs, String label, String text, String part, Integer criterion) {
        String id = "S" + (sources.size() + 1);
        sources.add(new AiSource(id, label, text, true));
        refs.add(new SourceRef(id, part, criterion, text));
    }

    private String value(ProjectConfiguration.CustomField field, String value, boolean de) {
        return switch (field.type()) {
            case ProjectConfiguration.BOOLEAN -> "true".equals(value) ? (de ? "ja" : "yes") : (de ? "nein" : "no");
            case ProjectConfiguration.SELECT -> field.option(value).map(ProjectConfiguration.Option::name).orElse(value);
            case ProjectConfiguration.USER -> person(value);
            default -> value;
        };
    }

    /** The shown name of a person; an unknown or unreadable one is left out rather than passed as an identifier. */
    private String person(String value) {
        AccountNames accounts = names.getIfUnique();
        if (accounts == null) {
            return null;
        }
        try {
            return accounts.shownName(UUID.fromString(value)).orElse(null);
        } catch (IllegalArgumentException invalid) {
            return null;
        }
    }

    /** SHA-256 over values with their lengths, so that no two different lists give the same digest. */
    static final class Digests {
        private Digests() {
        }

        static String of(List<String> values) {
            try {
                MessageDigest sha = MessageDigest.getInstance("SHA-256");
                for (String value : values) {
                    byte[] bytes = (value == null ? "" : value).getBytes(StandardCharsets.UTF_8);
                    sha.update(Integer.toString(bytes.length).getBytes(StandardCharsets.US_ASCII));
                    sha.update((byte) ':');
                    sha.update(bytes);
                }
                return HexFormat.of().formatHex(sha.digest());
            } catch (NoSuchAlgorithmException impossible) {
                throw new IllegalStateException(impossible);
            }
        }
    }
}
