package taskmanager.tickets.internal;

import java.text.Collator;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import taskmanager.projects.ProjectConfiguration;
import taskmanager.tickets.TicketListPlanning.Deadline;
import taskmanager.tickets.TicketListTags.ListTag;

/** Filters and orders the rows of the ticket list (TASK-181); the rights are checked before. */
final class TicketListing {
    private static final List<String> PRIORITY_ORDER = List.of("low", "normal", "high", "critical");
    /** Missed deadlines before the others, then the nearer date; only paused deadlines have no date and come after them. */
    private static final Comparator<Deadline> URGENCY = Comparator.<Deadline, Boolean>comparing(deadline -> !deadline.overdue())
        .thenComparing(Deadline::due, Comparator.nullsLast(Comparator.<Instant>naturalOrder()));

    /** What is known of the rows beyond the columns of the ticket, only as far as the query asks for it. */
    record Known(Map<UUID, String> priorities, Map<UUID, Deadline> deadlines, Map<UUID, List<ListTag>> tags, Map<UUID, String> names) {
    }

    private TicketListing() {
    }

    static List<UUID> select(List<TicketRepository.ListRow> rows, TicketListQuery query, Known known, ProjectConfiguration configuration,
            String projectKey, UUID me, Set<String> readable) {
        Long wanted = numberOf(query.text(), projectKey);
        String text = query.text() == null ? null : query.text().toLowerCase(Locale.ROOT);
        List<TicketRepository.ListRow> found = new ArrayList<>();
        for (TicketRepository.ListRow row : rows) {
            if (matches(row, query, known, configuration, me) && (text == null || (wanted != null && wanted == row.number())
                    || contains(readable, "title", row.title(), text) || contains(readable, "description", row.description(), text))) {
                found.add(row);
            }
        }
        found.sort(order(query, known, configuration));
        return found.stream().map(TicketRepository.ListRow::id).toList();
    }

    /** A search text that names a ticket by its number or key, such as {@code 12} or {@code PLAT-12}. */
    private static Long numberOf(String text, String projectKey) {
        if (text == null) {
            return null;
        }
        Matcher match = Pattern.compile("(?:" + Pattern.quote(projectKey) + "-)?([0-9]{1,18})", Pattern.CASE_INSENSITIVE).matcher(text);
        return match.matches() ? Long.valueOf(match.group(1)) : null;
    }

    private static boolean contains(Set<String> readable, String field, String value, String text) {
        return readable.contains(field) && value != null && value.toLowerCase(Locale.ROOT).contains(text);
    }

    private static boolean matches(TicketRepository.ListRow row, TicketListQuery query, Known known, ProjectConfiguration configuration,
            UUID me) {
        if (!query.statuses().isEmpty() && !query.statuses().contains(row.status())) {
            return false;
        }
        if (query.state() != null && query.state().equals("done") != done(configuration, row.status())) {
            return false;
        }
        if (!query.types().isEmpty() && !query.types().contains(row.type())) {
            return false;
        }
        if (!query.assignees().isEmpty() && query.assignees().stream().noneMatch(wanted -> switch (wanted) {
            case TicketListQuery.ME -> me.equals(row.assignee());
            case TicketListQuery.NOBODY -> row.assignee() == null;
            default -> row.assignee() != null && row.assignee().toString().equals(wanted);
        })) {
            return false;
        }
        if (!query.priorities().isEmpty() && !query.priorities().contains(known.priorities().get(row.id()))) {
            return false;
        }
        if (query.overdue()) {
            Deadline deadline = known.deadlines().get(row.id());
            if (deadline == null || !deadline.overdue()) {
                return false;
            }
        }
        if (!query.filtersTags()) {
            return true;
        }
        List<UUID> carried = known.tags().getOrDefault(row.id(), List.of()).stream().map(ListTag::id).toList();
        return switch (query.tagMatch()) {
            case TicketListQuery.ANY -> query.tags().stream().anyMatch(carried::contains);
            case TicketListQuery.NONE_OF -> query.tags().stream().noneMatch(carried::contains);
            case TicketListQuery.UNTAGGED -> carried.isEmpty();
            default -> carried.containsAll(query.tags());
        };
    }

    private static boolean done(ProjectConfiguration configuration, String status) {
        return configuration.statuses().stream()
            .anyMatch(s -> s.key().equals(status) && ProjectConfiguration.CATEGORY_DONE.equals(s.category()));
    }

    /** The chosen column, then the newest first. A ticket without a value comes last in both directions. */
    private static Comparator<TicketRepository.ListRow> order(TicketListQuery query, Known known, ProjectConfiguration configuration) {
        Comparator<TicketRepository.ListRow> newest = Comparator.comparingLong(TicketRepository.ListRow::number).reversed();
        Collator collator = Collator.getInstance(Locale.GERMAN);
        boolean down = query.descending();
        Comparator<TicketRepository.ListRow> column = switch (query.sort()) {
            case TicketListQuery.TITLE -> by(TicketRepository.ListRow::title, collator::compare, down);
            case TicketListQuery.ASSIGNEE -> by(row -> row.assignee() == null ? null : known.names().get(row.assignee()),
                collator::compare, down);
            case TicketListQuery.STATUS -> by(row -> position(configuration.statuses().stream().map(s -> s.key()).toList(), row.status()),
                Integer::compare, down);
            case TicketListQuery.TYPE -> by(row -> position(configuration.ticketTypes().stream().map(t -> t.key()).toList(), row.type()),
                Integer::compare, down);
            case TicketListQuery.PRIORITY -> by(row -> position(PRIORITY_ORDER, known.priorities().get(row.id())), Integer::compare, down);
            case TicketListQuery.DUE -> by(row -> known.deadlines().get(row.id()), URGENCY, down);
            default -> down ? newest : newest.reversed();
        };
        return column.thenComparing(newest);
    }

    private static <T> Comparator<TicketRepository.ListRow> by(Function<TicketRepository.ListRow, T> value, Comparator<T> order, boolean down) {
        return Comparator.comparing(value, Comparator.nullsLast(down ? order.reversed() : order));
    }

    private static Integer position(List<String> order, String value) {
        int at = order.indexOf(value);
        return at < 0 ? null : at;
    }
}
