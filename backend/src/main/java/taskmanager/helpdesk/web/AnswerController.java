package taskmanager.helpdesk.web;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import taskmanager.helpdesk.internal.AnswerService;
import taskmanager.permissions.AccessContext;

/**
 * New answers of customers (TASK-067, TASK-197): mails that joined an existing ticket and posts of portal accounts, which nobody
 * has marked as seen, in the projects in which the caller may send replies.
 */
@RestController
@RequestMapping("/api/v1/helpdesk/answers")
class AnswerController {
    private final AnswerService answers;
    private final Requests requests;

    AnswerController(AnswerService answers, Requests requests) {
        this.answers = answers;
        this.requests = requests;
    }

    record AnswerBody(String kind, UUID id, UUID projectId, long number, String fromAddress, String fromName, String subject, Instant receivedAt,
            long version) {
    }

    record SeenBody(UUID id, long version) {
    }

    @GetMapping
    List<AnswerBody> list() {
        AccessContext actor = requests.actor();
        return Requests.retrying(() -> answers.list(actor)).stream().map(a -> new AnswerBody(a.kind(), a.id(), a.projectId(), a.number(),
            a.fromAddress(), a.fromName(), a.subject(), a.receivedAt(), a.version())).toList();
    }

    /** Marks a new answer as seen for everybody; needs If-Match with the version of the mail. */
    @PostMapping("/{id}/seen")
    ResponseEntity<SeenBody> seen(@PathVariable UUID id, @RequestHeader(value = "If-Match", required = false) String ifMatch) {
        AccessContext actor = requests.actor();
        long version = Requests.expectedVersion(ifMatch);
        AnswerService.NewAnswer seen = Requests.retrying(() -> answers.seen(actor, id, version));
        return ResponseEntity.ok().eTag(Requests.etag(seen.version())).body(new SeenBody(seen.id(), seen.version()));
    }
}
