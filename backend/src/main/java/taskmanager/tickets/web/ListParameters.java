package taskmanager.tickets.web;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import taskmanager.platform.ApiProblemException;
import taskmanager.tickets.internal.TicketListQuery;

/** Reads the query parameters of the ticket list (TASK-181); every unknown value answers 400 instead of being ignored. */
final class ListParameters {
    private static final int DEFAULT_LIMIT = 50;
    private static final int MAX_LIMIT = 200;
    private static final int MAX_VALUES = 30;
    private static final int MAX_TAGS = 10;
    private static final int MAX_TEXT = 200;
    private static final Set<String> PRIORITIES = Set.of("low", "normal", "high", "critical");
    private static final Set<String> MATCHES = Set.of(TicketListQuery.ALL, TicketListQuery.ANY, TicketListQuery.NONE_OF,
        TicketListQuery.UNTAGGED);

    private ListParameters() {
    }

    static TicketListQuery query(Integer limit, Long before, Integer offset, List<String> status, List<String> type,
            List<String> assignee, List<String> priority, List<String> tag, String tagMatch, String q, String state, Boolean overdue,
            String sort, String order) {
        List<String> violations = new ArrayList<>();
        int size = limit == null ? DEFAULT_LIMIT : limit;
        int skip = offset == null ? 0 : offset;
        String column = blank(sort) ? TicketListQuery.NUMBER : sort;
        if (size < 1 || size > MAX_LIMIT || (before != null && before < 1) || skip < 0) {
            violations.add("paging.invalid");
        }
        // The number cursor only fits the order of the numbers from the start of the list.
        if (before != null && (skip > 0 || !TicketListQuery.NUMBER.equals(column) || "asc".equals(order))) {
            violations.add("paging.invalid");
        }
        if (!TicketListQuery.SORTS.contains(column)) {
            violations.add("sort.invalid");
        }
        if (!blank(order) && !order.equals("asc") && !order.equals("desc")) {
            violations.add("order.invalid");
        }
        Set<String> priorities = values(priority, "priority.invalid", violations);
        if (!PRIORITIES.containsAll(priorities)) {
            violations.add("priority.invalid");
        }
        Set<String> assignees = values(assignee, "assignee.invalid", violations);
        for (String value : assignees) {
            if (!value.equals(TicketListQuery.ME) && !value.equals(TicketListQuery.NOBODY) && uuid(value) == null) {
                violations.add("assignee.invalid");
                break;
            }
        }
        String match = blank(tagMatch) ? TicketListQuery.ALL : tagMatch;
        List<UUID> tags = new ArrayList<>();
        for (String value : values(tag, "tags.invalid", violations)) {
            UUID id = uuid(value);
            if (id == null) {
                violations.add("tags.invalid");
                break;
            }
            tags.add(id);
        }
        if (!MATCHES.contains(match) || tags.size() > MAX_TAGS || (TicketListQuery.UNTAGGED.equals(match) && !tags.isEmpty())) {
            violations.add("tags.invalid");
        }
        String text = blank(q) ? null : q.strip();
        if (text != null && text.length() > MAX_TEXT) {
            violations.add("q.invalid");
        }
        String wanted = blank(state) ? null : state;
        if (wanted != null && !wanted.equals("open") && !wanted.equals("done")) {
            violations.add("state.invalid");
        }
        Set<String> statuses = values(status, "status.invalid", violations);
        Set<String> types = values(type, "type.invalid", violations);
        if (!violations.isEmpty()) {
            throw ApiProblemException.withViolations(400, "request.invalid", violations.stream().distinct().toList());
        }
        boolean descending = blank(order) ? TicketListQuery.NUMBER.equals(column) : order.equals("desc");
        return new TicketListQuery(size, before, skip, statuses, types, assignees, priorities, List.copyOf(tags), match, text, wanted,
            Boolean.TRUE.equals(overdue), column, descending);
    }

    private static boolean blank(String value) {
        return value == null || value.isBlank();
    }

    private static Set<String> values(List<String> raw, String code, List<String> violations) {
        Set<String> result = new LinkedHashSet<>();
        if (raw == null) {
            return result;
        }
        if (raw.size() > MAX_VALUES) {
            violations.add(code);
            return result;
        }
        raw.stream().filter(value -> !blank(value)).forEach(result::add);
        return result;
    }

    private static UUID uuid(String value) {
        try {
            UUID id = UUID.fromString(value);
            return id.toString().equalsIgnoreCase(value) ? id : null;
        } catch (IllegalArgumentException invalid) {
            return null;
        }
    }
}
