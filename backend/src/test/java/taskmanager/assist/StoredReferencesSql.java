package taskmanager.assist;

/**
 * The SQL expressions of the tests that break the stored references of a suggestion (TASK-155, F3): a change is either the
 * arguments of {@code jsonb_set(sources, ...)} or {@code remove:key}, which takes the key out of the record, so a missing key is
 * tried exactly like a key of a wrong value.
 */
final class StoredReferencesSql {
    private StoredReferencesSql() {
    }

    static String change(String change) {
        if (change.startsWith("remove:")) {
            return "sources #- '{references," + change.substring("remove:".length()) + "}'";
        }
        return "jsonb_set(sources, " + change + ")";
    }
}
