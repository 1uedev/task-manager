package taskmanager.tickets.internal;

import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * What the ticket list of a project is asked for (TASK-181, DEC-203). Empty sets and {@code null} filter nothing. Every part
 * that looks at a field needs its read rule, so no order, count or missing row tells anything the caller may not read.
 * {@code assignees} holds account identifiers, {@code me} and {@code none}; {@code tagMatch} works as in the search.
 */
public record TicketListQuery(int limit, Long before, int offset, Set<String> statuses, Set<String> types, Set<String> assignees,
        Set<String> priorities, List<UUID> tags, String tagMatch, String text, String state, boolean overdue, String sort,
        boolean descending) {
    public static final String NUMBER = "number";
    public static final String TITLE = "title";
    public static final String STATUS = "status";
    public static final String TYPE = "type";
    public static final String ASSIGNEE = "assignee";
    public static final String PRIORITY = "priority";
    public static final String DUE = "due";
    public static final Set<String> SORTS = Set.of(NUMBER, TITLE, STATUS, TYPE, ASSIGNEE, PRIORITY, DUE);
    public static final String ALL = "all";
    public static final String ANY = "any";
    public static final String NONE_OF = "none";
    public static final String UNTAGGED = "untagged";
    public static final String ME = "me";
    public static final String NOBODY = "none";

    /** Whether the tags decide which tickets are listed. */
    boolean filtersTags() {
        return !tags.isEmpty() || UNTAGGED.equals(tagMatch);
    }

    /** The newest first order of the numbers without any filter, which the database answers on its own. */
    boolean plain() {
        return statuses.isEmpty() && types.isEmpty() && assignees.isEmpty() && priorities.isEmpty() && !filtersTags() && text == null
            && state == null && !overdue && NUMBER.equals(sort) && descending;
    }
}
