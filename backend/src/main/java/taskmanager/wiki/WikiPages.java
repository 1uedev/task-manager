package taskmanager.wiki;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import taskmanager.permissions.AccessContext;

/**
 * What other modules learn about wiki pages (TASK-097, DEC-127): the requirements module links pages of the same project and
 * shows their published title. Pages are never deleted, so an identifier once linked stays valid; an archived page or one
 * without a published version is not shown.
 */
public interface WikiPages {
    /**
     * The published titles of the pages of the project that the caller may read: with {@code wiki.read}, not archived and with a
     * published language version, in {@code language} or the fallback of TASK-094 (never a draft). A page of another project,
     * an unknown, archived or unpublished page and every page of a caller without {@code wiki.read} are missing from the answer.
     */
    Map<UUID, String> publishedTitles(AccessContext actor, UUID projectId, Collection<UUID> pageIds, String language);

    /** A linked page as a reader sees it: the published title when there is one, and whether the page is archived. */
    record PageInfo(String title, boolean archived) {
    }

    /**
     * The pages of the project that the caller may read for the links of tickets (TASK-193): with {@code wiki.read}, in any state.
     * {@code title} is the published title in {@code language} or the fallback of TASK-094, never a draft, and {@code null}
     * without a published version and for an archived page unless the caller holds {@code wiki.publish} (TASK-200, DEC-210). A page of another project, an unknown page and every page of a caller without
     * {@code wiki.read} are missing from the answer.
     */
    Map<UUID, PageInfo> pages(AccessContext actor, UUID projectId, Collection<UUID> pageIds, String language);

    /**
     * The project of a page the caller may read (TASK-193, DEC-207): the page exists in the company and the caller holds
     * {@code wiki.read} in its project. Any state counts, also one without a published version, but an archived page only with
     * {@code wiki.publish} (TASK-200, DEC-210). Empty for an
     * unknown page and for a caller without the right, so the two cannot be told apart.
     */
    Optional<UUID> readableProject(AccessContext actor, UUID pageId);

    /**
     * One page above a found page (TASK-102, DEC-132): {@code available} with identifier and title, else neither, shown as
     * "Seite nicht verfügbar".
     */
    record PathEntry(UUID id, String title, boolean available) {
        public static PathEntry unavailable() {
            return new PathEntry(null, null, false);
        }
    }

    /**
     * The path of each page above it from the top for a search hit (TASK-102, DEC-132), every level kept. With {@code drafts}
     * (the search of drafts, only for a caller with a draft right) every parent that is not archived shows its draft title;
     * otherwise a parent with a published version that is not archived shows its published title in {@code language} or its
     * fallback, and every other parent is unavailable, without identifier or title. An archived parent is unavailable too and
     * the path goes on with its own parent, so no level up to the root is ever left out. A found page the caller may not see
     * has no entry in the answer.
     */
    Map<UUID, List<PathEntry>> paths(AccessContext actor, Collection<UUID> pageIds, String language, boolean drafts);

    /** Every page of the company as the search module keeps it (TASK-102), one after the other, for a rebuild of its projection. */
    void searchSources(UUID companyId, Consumer<WikiPageChanged> sink);
}
