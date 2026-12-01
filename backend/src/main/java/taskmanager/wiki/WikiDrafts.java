package taskmanager.wiki;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import taskmanager.permissions.AccessContext;
import taskmanager.wiki.internal.WikiMarkdown;
import tools.jackson.databind.JsonNode;

/**
 * What the AI revision reads of a wiki draft and how its result comes back (TASK-127, DEC-173). Both need {@code wiki.edit} in
 * the project of the page, which must not be archived; a page the caller may not see answers 404 like the routes of the wiki.
 * The text is the simple Markdown of {@link WikiMarkdown}: images, links to wiki pages and every block it cannot hold are
 * placeholders that the result has to carry back unchanged. Nothing here changes the page; the revised document goes into the
 * editor and is saved, as every draft, with the normal save.
 */
public interface WikiDrafts {
    /**
     * One section of the current draft of a language version, or the whole version when {@code section} is {@code null}. A
     * section is the {@code section}th heading at the top of the document up to the next heading at the top. {@code fingerprint}
     * covers page, language, section, the normalized blocks of the section, the text and the original of every placeholder, so it
     * changes whenever the section does, also where only the blocks show it (TASK-147, F5). {@code empty} says that the section
     * holds nothing but paragraphs without visible text; such a section is no source.
     */
    record Section(UUID pageId, UUID projectId, String language, int revision, Integer section, String heading, String text,
            List<String> placeholders, String fingerprint, boolean empty) {
    }

    /**
     * The result put in place of its section in the current draft: {@code original} and {@code revised} are the section before
     * and after as documents of their own, {@code document} the whole draft with the revised section, all checked like a save.
     */
    record Revised(int revision, JsonNode original, JsonNode revised, JsonNode document) {
    }

    /**
     * The language version a request of the AI revision names, checked like the other routes of the wiki: an unknown code is 400
     * {@code request.invalid} with {@code language.invalid}, a page the caller may not see 404 {@code wiki.page_not_found};
     * without a code it is the source language of the page (TASK-147, F7).
     */
    String version(AccessContext actor, UUID pageId, String language);

    /**
     * Whether the caller may still revise the draft of the language version now (TASK-148, F3): 403 {@code auth.forbidden}
     * without {@code wiki.edit}, 409 {@code wiki.page_archived} for an archived page, 404 for a page or language version the caller
     * cannot see. The result route of the revision checks it before the general reason of an invalid suggestion, which would
     * otherwise hide it as {@code ai.source_changed}.
     */
    void drafting(AccessContext actor, UUID pageId, String language);

    /**
     * The section of the current draft. With {@code basedOn} the draft has to be at exactly that revision, else 412
     * {@code wiki.version_conflict}; an unknown section is 400 {@code section.invalid}; without {@code wiki.edit} 403.
     */
    Section section(AccessContext actor, UUID pageId, String language, Integer basedOn, Integer section);

    /**
     * The revised text in place of the section of the current draft. The section must still have the {@code fingerprint} of the
     * start, else 409 {@code wiki.section_changed}; a text whose placeholders differ is 409 {@code ai.placeholders_changed}, one
     * that does not give a document the save of the draft would take, with the images of the page and the links to pages of the
     * project (TASK-147, F8), 409 {@code ai.invalid_output}.
     */
    Revised revise(AccessContext actor, UUID pageId, String language, Integer section, String fingerprint, String text);

    /**
     * Whether a result keeps exactly the given placeholders, each once and in its kind of place, with no other string in their
     * form, and gives a document of the wiki schema with its allowed addresses: {@code null} when it does, else
     * {@code ai.placeholders_changed} or {@code ai.invalid_output}. It needs no draft and runs when the execution ends.
     */
    static String problem(String text, Collection<String> placeholders) {
        return WikiMarkdown.problem(text, placeholders);
    }
}
