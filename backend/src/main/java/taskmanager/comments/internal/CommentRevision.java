package taskmanager.comments.internal;

import java.time.Instant;
import java.util.UUID;

/** One state of a note: the text it had after {@code kind} happened. */
public record CommentRevision(int revision, String kind, Instant occurredAt, UUID actorId, String body) {
    public static final String CREATED = "created";
    public static final String EDITED = "edited";
    public static final String RETRACTED = "retracted";
}
