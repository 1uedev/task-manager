package taskmanager.notifications.internal;

/**
 * The text of a notification in German or English (TASK-194, DEC-208). It names the event, the key of the ticket and the link of
 * the application when the company stored its address. It never carries text of a customer mail, a portal post or a note; the
 * title of the ticket stands in the body only when the caller says the recipient may read it. The subject is one line.
 */
final class NotificationText {
    static final int MAX_TITLE = 200;

    /** The mail: a one line subject and the plain text. */
    record Mail(String subject, String text) {
    }

    private NotificationText() {
    }

    /**
     * @param kind assignment, answer or escalation
     * @param language {@code de} or {@code en}
     * @param ticketKey the key such as {@code PLAT-12}
     * @param title the title when the recipient may read it, else {@code null}
     * @param detail for an escalation {@code first_response:80} or {@code resolution:100}
     * @param link the link to the ticket or {@code null} when the application address is not stored
     */
    static Mail build(String kind, String language, String ticketKey, String title, String detail, String link) {
        boolean german = !"en".equals(language);
        String subject = switch (kind) {
            case Item.ASSIGNMENT -> german ? "Ticket " + ticketKey + " wurde Ihnen zugewiesen" : "Ticket " + ticketKey + " was assigned to you";
            case Item.ANSWER -> german ? "Neue Kundenantwort an Ticket " + ticketKey : "New customer answer at ticket " + ticketKey;
            case Item.ESCALATION -> german ? "Servicefrist von Ticket " + ticketKey + " eskaliert" : "Service deadline of ticket " + ticketKey + " escalated";
            default -> throw new IllegalArgumentException("kind");
        };
        StringBuilder text = new StringBuilder();
        text.append(german ? "Hallo," : "Hello,").append("\n\n");
        text.append(switch (kind) {
            case Item.ASSIGNMENT -> german ? "das Ticket " + ticketKey + " wurde Ihnen zugewiesen." : "the ticket " + ticketKey + " was assigned to you.";
            case Item.ANSWER -> german ? "ein Kunde hat an Ihrem Ticket " + ticketKey + " geantwortet. Die Antwort steht im Ticket."
                : "a customer answered at your ticket " + ticketKey + ". The answer is in the ticket.";
            default -> escalation(german, ticketKey, detail);
        }).append("\n");
        if (title != null) {
            text.append("\n").append(german ? "Titel: " : "Title: ").append(oneLine(title)).append("\n");
        }
        if (link != null) {
            text.append("\n").append(german ? "Zum Ticket: " : "Open the ticket: ").append(link).append("\n");
        }
        text.append("\n").append(german ? "Diese Nachricht wurde automatisch gesendet. Sie enthält keine Inhalte von Kundenmails."
            : "This message was sent automatically. It contains no content of customer mails.").append("\n");
        return new Mail(subject, text.toString());
    }

    private static String escalation(boolean german, String ticketKey, String detail) {
        String[] parts = detail == null ? new String[0] : detail.split(":", 2);
        String clock = parts.length == 2 ? parts[0] : "";
        String percent = parts.length == 2 ? parts[1] : "";
        String what = switch (clock) {
            case "first_response" -> german ? "die erste Reaktion" : "the first response";
            case "resolution" -> german ? "die Lösung" : "the resolution";
            default -> german ? "die Servicefrist" : "the service deadline";
        };
        if (percent.isEmpty()) {
            return german ? "für das Ticket " + ticketKey + " ist eine Eskalationsstufe erreicht." : "an escalation stage is reached for ticket " + ticketKey + ".";
        }
        return german ? "für das Ticket " + ticketKey + " hat " + what + " " + percent + " Prozent der Frist erreicht. Ihre Gruppe ist dafür vorgesehen."
            : "for ticket " + ticketKey + ", " + what + " reached " + percent + " percent of its deadline. Your group is addressed by this stage.";
    }

    /** One line: control characters and line breaks become one space, at most {@link #MAX_TITLE} characters. */
    static String oneLine(String value) {
        StringBuilder out = new StringBuilder();
        boolean space = false;
        for (int i = 0; i < value.length(); ) {
            int cp = value.codePointAt(i);
            i += Character.charCount(cp);
            if (Character.isISOControl(cp) || Character.isWhitespace(cp) || cp == 0x2028 || cp == 0x2029 || cp == 0x200B || cp == 0xFEFF) {
                space = out.length() > 0;
                continue;
            }
            if (space) {
                out.append(' ');
                space = false;
            }
            out.appendCodePoint(cp);
            if (out.codePointCount(0, out.length()) >= MAX_TITLE) {
                break;
            }
        }
        return out.toString();
    }
}
