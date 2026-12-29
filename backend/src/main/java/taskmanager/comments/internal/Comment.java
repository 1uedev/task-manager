package taskmanager.comments.internal;

import java.time.Instant;
import java.util.UUID;

/** An internal note; {@code retractedAt} is {@code null} while it stands. */
public record Comment(UUID id, UUID companyId, UUID projectId, UUID ticketId, UUID authorId, String body, Instant createdAt,
        Instant updatedAt, Instant retractedAt, UUID retractedBy, long version) {
    public boolean retracted() {
        return retractedAt != null;
    }
}
