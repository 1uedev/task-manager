package taskmanager.comments.web;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import taskmanager.comments.internal.CommentRevision;
import taskmanager.comments.internal.CommentService;
import taskmanager.permissions.AccessContext;

/**
 * Internal notes at tickets (TASK-192, DEC-206). The ETag of a note is its version; changing and retracting need it as
 * If-Match (428 without, 412 when it is no longer current). The text of a retracted note is {@code null}; its revisions stay
 * readable for the readers of the field.
 */
@RestController
@RequestMapping("/api/v1/projects/{projectId}/tickets/{number}/comments")
class CommentController {
    private final CommentService service;
    private final CommentRequests requests;

    CommentController(CommentService service, CommentRequests requests) {
        this.service = service;
        this.requests = requests;
    }

    record CommentBody(UUID id, UUID authorId, String body, Instant createdAt, Instant updatedAt, boolean edited, boolean retracted,
            Instant retractedAt, UUID retractedBy, long version, boolean own, boolean changeable) {
        static CommentBody of(CommentService.View view) {
            var c = view.comment();
            return new CommentBody(c.id(), c.authorId(), view.body(), c.createdAt(), c.updatedAt(), view.edited(), c.retracted(), c.retractedAt(),
                c.retractedBy(), c.version(), view.own(), view.changeable());
        }
    }

    record ListBody(List<CommentBody> comments, boolean writable) {
    }

    record RevisionBody(int revision, String kind, Instant occurredAt, UUID actorId, String body) {
        static RevisionBody of(CommentRevision r) {
            return new RevisionBody(r.revision(), r.kind(), r.occurredAt(), r.actorId(), r.body());
        }
    }

    record TextRequest(String body) {
    }

    @GetMapping
    ListBody list(@PathVariable UUID projectId, @PathVariable long number) {
        AccessContext actor = requests.actor();
        CommentService.Listing listing = CommentRequests.retrying(() -> service.list(actor, projectId, number));
        return new ListBody(listing.comments().stream().map(CommentBody::of).toList(), listing.writable());
    }

    @PostMapping
    ResponseEntity<CommentBody> add(@PathVariable UUID projectId, @PathVariable long number, @RequestBody(required = false) TextRequest body) {
        AccessContext actor = requests.actor();
        String text = body == null ? null : body.body();
        CommentService.View view = CommentRequests.retrying(() -> service.add(actor, projectId, number, text));
        return ResponseEntity.status(201).eTag(CommentRequests.etag(view.comment().version())).body(CommentBody.of(view));
    }

    @PutMapping("/{id}")
    ResponseEntity<CommentBody> edit(@PathVariable UUID projectId, @PathVariable long number, @PathVariable UUID id,
            @RequestHeader(value = HttpHeaders.IF_MATCH, required = false) String ifMatch, @RequestBody(required = false) TextRequest body) {
        AccessContext actor = requests.actor();
        long version = CommentRequests.expectedVersion(ifMatch);
        String text = body == null ? null : body.body();
        CommentService.View view = CommentRequests.retrying(() -> service.edit(actor, projectId, number, id, version, text));
        return ResponseEntity.ok().eTag(CommentRequests.etag(view.comment().version())).body(CommentBody.of(view));
    }

    @PostMapping("/{id}/retract")
    ResponseEntity<CommentBody> retract(@PathVariable UUID projectId, @PathVariable long number, @PathVariable UUID id,
            @RequestHeader(value = HttpHeaders.IF_MATCH, required = false) String ifMatch) {
        AccessContext actor = requests.actor();
        long version = CommentRequests.expectedVersion(ifMatch);
        CommentService.View view = CommentRequests.retrying(() -> service.retract(actor, projectId, number, id, version));
        return ResponseEntity.ok().eTag(CommentRequests.etag(view.comment().version())).body(CommentBody.of(view));
    }

    @GetMapping("/{id}/revisions")
    List<RevisionBody> revisions(@PathVariable UUID projectId, @PathVariable long number, @PathVariable UUID id) {
        AccessContext actor = requests.actor();
        return CommentRequests.retrying(() -> service.revisions(actor, projectId, number, id)).stream().map(RevisionBody::of).toList();
    }
}
