package taskmanager.assist;

import java.util.List;

/**
 * The SQL expressions of the tests that break the stored references of a suggestion (TASK-155, F3; TASK-159, F1). A change is one of
 * <ul>
 * <li>the arguments of {@code jsonb_set(sources, ...)},</li>
 * <li>{@code remove:key}, which takes the key out of the record {@code references}, so a missing key is tried exactly like a key of
 * a wrong value,</li>
 * <li>{@code whole:remove}, which takes the key {@code references} itself out of {@code sources},</li>
 * <li>{@code whole:<json>}, which sets the key {@code references} to any JSON value, and</li>
 * <li>{@code sources:<json>}, which replaces the whole {@code sources} value, whose column only demands a JSON value that is not
 * SQL null.</li>
 * </ul>
 */
final class StoredReferencesSql {
    private StoredReferencesSql() {
    }

    static String change(String change) {
        if (change.startsWith("remove:")) {
            return "sources #- '{references," + change.substring("remove:".length()) + "}'";
        }
        if (change.equals("whole:remove")) {
            return "sources - 'references'";
        }
        if (change.startsWith("whole:")) {
            return "jsonb_set(sources, '{references}', '" + change.substring("whole:".length()) + "'::jsonb)";
        }
        if (change.startsWith("sources:")) {
            return "'" + change.substring("sources:".length()) + "'::jsonb";
        }
        return "jsonb_set(sources, " + change + ")";
    }

    /**
     * Every state of the whole record (TASK-159, F1), by the type JSON can have: the key {@code references} missing, and the key set
     * to each type of value (null, a boolean, a whole number, a decimal, an empty and a non empty string, an empty and a non empty
     * array, an empty object), and then the whole {@code sources} value that is not an object (null, a boolean, a number, a string,
     * an array) or an object without the key. A record the start wrote is an object with every key, which the per key breaks of the
     * tests cover; these are the states in which nothing of it is left or it is no object at all. The test of the stand in that
     * checks that no type is missing is {@code StoredReferencesSqlTest}.
     */
    static final List<String> WHOLE_STATES = List.of(
        "whole:remove", "whole:null", "whole:true", "whole:false", "whole:0", "whole:1", "whole:1.5", "whole:\"\"", "whole:\"x\"",
        "whole:[]", "whole:[{}]", "whole:{}",
        "sources:null", "sources:true", "sources:0", "sources:\"x\"", "sources:[]", "sources:{}", "sources:{\"ids\":[]}");
}
