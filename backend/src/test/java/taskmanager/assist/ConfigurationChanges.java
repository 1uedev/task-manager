package taskmanager.assist;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Predicate;

/**
 * TASK-158, F2.1: the one catalog of the configuration changes the stamp of a run holds and of the reads of the comparison at the
 * start, shared by the ticket class and the document class so that both classes prove the same matrix: five kinds of change at
 * six positions. The discarding of a draft is not a kind of this catalog on purpose: it is carried by the state of the draft, not
 * by a counter, and the administration test proves it with the vectors of the routes (backend/README.md names the real matrix).
 */
final class ConfigurationChanges {

    private ConfigurationChanges() {
    }

    /** The five SQL changes by name; every statement takes the use case of the run it must reach (formatted with {@code %s}). */
    static Map<String, String> changes() {
        Map<String, String> changes = new LinkedHashMap<>();
        changes.put("assignment turned off and on", "update ai_assignment set version = version + 1 where use_case = '%s'");
        changes.put("assignment switched off", "update ai_assignment set enabled = false, version = version + 1 where use_case = '%s'");
        changes.put("model version", "update ai_model set version = version + 1 where id = (select model_id from ai_assignment where use_case = '%s')");
        changes.put("access version", "update ai_provider set version = version + 1 where id = (select provider_id from ai_model where id = "
            + "(select model_id from ai_assignment where use_case = '%s'))");
        changes.put("skill selection", "insert into ai_skill_selection (company_id, use_case, language, selection) "
            + "select company_id, use_case, l.language, 5 from ai_assignment a cross join (values ('de'), ('en')) as l(language) where a.use_case = '%s' "
            + "on conflict (company_id, use_case, language) do update set selection = ai_skill_selection.selection + 1");
        return changes;
    }

    /**
     * Every read of the comparison in the transaction of the record (read committed): a change commits right after it. The last
     * position, {@code vector}, is the single statement over the whole configuration, marked in its text; everything committed up
     * to it is refused, only a change after it passes the start.
     */
    static Map<String, Predicate<String>> positions() {
        Map<String, Predicate<String>> positions = new LinkedHashMap<>();
        positions.put("assignment", sql -> sql.contains("from ai_assignment") && !sql.contains("configuration vector"));
        positions.put("model", sql -> sql.contains("from ai_model") && !sql.contains("configuration vector"));
        positions.put("access", sql -> sql.contains("from ai_provider") && !sql.contains("configuration vector"));
        positions.put("skill", sql -> sql.contains("from ai_skill_version") && !sql.contains("configuration vector"));
        positions.put("selection", sql -> sql.contains("from ai_skill_selection") && !sql.contains("configuration vector"));
        positions.put("vector", sql -> sql.contains("configuration vector"));
        return positions;
    }
}
