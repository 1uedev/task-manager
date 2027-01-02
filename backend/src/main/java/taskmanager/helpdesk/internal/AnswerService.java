package taskmanager.helpdesk.internal;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import taskmanager.permissions.AccessContext;
import taskmanager.platform.ApiProblemException;
import taskmanager.projects.ProjectAccess;
import taskmanager.tickets.TicketAccess;
import tools.jackson.databind.json.JsonMapper;

/**
 * New answers of customers (TASK-067, DEC-097). A mail that joins a ticket that already exists, by itself as the answer to a
 * reply or through a person in the review queue, changes neither status nor assignee of the ticket. So that it is not
 * overlooked, it stays new until a person marks it as seen. List and marking need what a reply needs: membership, the project
 * action {@code helpdesk.reply}, {@code ticket.read} and the read rules of {@code mail} and {@code contact}; whoever answers
 * the customer is whoever has to see the answer.
 *
 * <p>A post of a portal account is a new answer in the same way (TASK-197, DEC-211): every such post joins a ticket that exists
 * and stays new until a person with these rights marks it as seen for everybody. Posts of the support and posts written before
 * migration V0080 never are. The list holds both kinds in one order, the time of joining.
 *
 * <p>Locks, in this order: rights, project row ({@code FOR SHARE}), the mail or the post, the ticket row ({@code FOR SHARE}).
 * This is the order of taking a mail from the review queue to its ticket, without its lock of the customer of the ticket. A
 * post takes no lock of its own before the ticket row: its writer holds the ticket row and only inserts.
 */
@Service
public class AnswerService {
    private static final int LIMIT = 100;
    private static final JsonMapper JSON = JsonMapper.builder().build();

    private final HelpdeskRepository repository;
    private final PortalRepository posts;
    private final ReplyService replies;
    private final ProjectAccess projects;
    private final TicketAccess tickets;
    private final Clock clock;

    AnswerService(HelpdeskRepository repository, PortalRepository posts, ReplyService replies, ProjectAccess projects, TicketAccess tickets,
            Clock clock) {
        this.repository = repository;
        this.posts = posts;
        this.replies = replies;
        this.projects = projects;
        this.tickets = tickets;
        this.clock = clock;
    }

    /**
     * A new answer with the number of its ticket: {@code mail} is a mail that joined the ticket, {@code post} a post of a portal
     * account (TASK-197, DEC-211). A post has no address and no subject, and no name of its author is looked up.
     */
    public record NewAnswer(String kind, UUID id, UUID projectId, long number, String fromAddress, String fromName, String subject,
            Instant receivedAt, long version) {
        public static final String MAIL = "mail";
        public static final String POST = "post";
    }

    /** The new answers of the projects in which the caller may reply, the latest first, at most one hundred. */
    @Transactional
    public List<NewAnswer> list(AccessContext actor) {
        List<UUID> allowed = projects.memberships(actor.companyId(), actor.userId()).stream().sorted()
            .filter(project -> replies.mayReply(actor, project)).toList();
        // Each kind is read with the limit of the list, so the first hundred of the common order are among them. The order is the
        // time of joining the ticket, the identifier decides between equal times (TASK-197).
        List<Joined> found = new ArrayList<>();
        for (HelpdeskRepository.JoinedMessage joined : repository.newAnswers(actor.companyId(), allowed, LIMIT)) {
            Message mail = joined.mail();
            tickets.locate(mail.ticketId()).filter(location -> location.projectId().equals(mail.projectId()))
                .ifPresent(location -> found.add(new Joined(joined.joinedAt(), new NewAnswer(NewAnswer.MAIL, mail.id(), mail.projectId(),
                    location.number(), mail.fromAddress(), mail.fromName(), mail.subject(), mail.receivedAt(), mail.version()))));
        }
        for (PortalRepository.NewAnswerPost entry : posts.newAnswerPosts(actor.companyId(), allowed, LIMIT)) {
            PortalRepository.Post post = entry.post();
            tickets.locate(post.ticketId()).filter(location -> location.projectId().equals(post.projectId()))
                .ifPresent(location -> found.add(new Joined(entry.joinedAt(), new NewAnswer(NewAnswer.POST, post.id(), post.projectId(),
                    location.number(), null, null, null, post.createdAt(), entry.version()))));
        }
        // The identifier is compared as text, as the database orders a uuid, so the tie breaker of the merge is that of each read.
        found.sort(Comparator.comparing(Joined::joinedAt).reversed()
            .thenComparing(Comparator.comparing((Joined j) -> j.answer().id().toString()).reversed()));
        return found.stream().limit(LIMIT).map(Joined::answer).toList();
    }

    private record Joined(Instant joinedAt, NewAnswer answer) {
    }

    /**
     * Marks a new answer, a mail or a post, as seen for everybody. Without {@code ticket.read} the entry does not exist for the
     * caller (404), without the rights of a reply the marking is refused (403); an entry that is no new answer gives 409. An entry
     * whose ticket left the project of the entry does not exist for the caller either (TASK-088). The identifier of a post names
     * a post, that of a mail a mail; no identifier is both (TASK-197).
     */
    @Transactional
    public NewAnswer seen(AccessContext actor, UUID id, long expectedVersion) {
        Optional<Message> known = repository.message(actor.companyId(), id);
        if (known.isEmpty()) {
            return seenPost(actor, id, expectedVersion);
        }
        Message unlocked = known.get();
        replies.requireReply(actor, unlocked.projectId(), AnswerService::notFound);
        Message mail = repository.lockMessage(actor.companyId(), id).orElseThrow(AnswerService::notFound);
        // The rights above are those of the project of the mail. The ticket decides what the caller may see, so it has to live
        // there still (TASK-088, F1); the shared lock keeps it there until the commit, as for every helpdesk change. A mail
        // without ticket (still in the review queue) is no answer and ends below with 412 or 409 as before.
        if (mail.ticketId() != null) {
            if (!inPlace(actor, mail.ticketId(), mail.projectId())) {
                throw notFound();
            }
            tickets.lockForHelpdeskChange(mail.ticketId());
            if (!inPlace(actor, mail.ticketId(), mail.projectId())) {
                throw notFound();
            }
        }
        if (mail.version() != expectedVersion) {
            throw ApiProblemException.of(412, "helpdesk.version_conflict");
        }
        if (!repository.newAnswer(id)) {
            throw ApiProblemException.of(409, "helpdesk.answer_not_new");
        }
        Instant now = clock.instant();
        repository.answerSeen(id, now, actor.userId());
        repository.audit(actor.companyId(), "message", id, "answer.seen", JSON.writeValueAsString(new Detail(mail.ticketId())), actor.userId(), now);
        Message after = repository.message(actor.companyId(), id).orElseThrow();
        return new NewAnswer(NewAnswer.MAIL, after.id(), after.projectId(), 0, after.fromAddress(), after.fromName(), after.subject(),
            after.receivedAt(), after.version());
    }

    /** The same steps and the same lock order for a post: rights, the post, the ticket row. */
    private NewAnswer seenPost(AccessContext actor, UUID id, long expectedVersion) {
        PortalRepository.Post unlocked = posts.answerPost(actor.companyId(), id).orElseThrow(AnswerService::notFound).post();
        replies.requireReply(actor, unlocked.projectId(), AnswerService::notFound);
        PortalRepository.NewAnswerPost entry = posts.lockAnswerPost(actor.companyId(), id).orElseThrow(AnswerService::notFound);
        PortalRepository.Post post = entry.post();
        if (!inPlace(actor, post.ticketId(), post.projectId())) {
            throw notFound();
        }
        tickets.lockForHelpdeskChange(post.ticketId());
        if (!inPlace(actor, post.ticketId(), post.projectId())) {
            throw notFound();
        }
        if (entry.version() != expectedVersion) {
            throw ApiProblemException.of(412, "helpdesk.version_conflict");
        }
        if (!entry.isNew()) {
            throw ApiProblemException.of(409, "helpdesk.answer_not_new");
        }
        Instant now = clock.instant();
        posts.answerSeen(id, now, actor.userId());
        repository.audit(actor.companyId(), "post", id, "answer.seen", JSON.writeValueAsString(new Detail(post.ticketId())), actor.userId(), now);
        PortalRepository.NewAnswerPost after = posts.answerPost(actor.companyId(), id).orElseThrow();
        return new NewAnswer(NewAnswer.POST, id, post.projectId(), 0, null, null, null, post.createdAt(), after.version());
    }

    /** Whether the ticket lives in the company of the caller and in the project of the entry. */
    private boolean inPlace(AccessContext actor, UUID ticketId, UUID projectId) {
        return tickets.locate(ticketId)
            .filter(location -> location.companyId().equals(actor.companyId()) && location.projectId().equals(projectId))
            .isPresent();
    }

    private record Detail(UUID ticketId) {
    }

    private static ApiProblemException notFound() {
        return ApiProblemException.of(404, "helpdesk.message_not_found");
    }
}
