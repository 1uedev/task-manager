package taskmanager.comments.internal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import org.junit.jupiter.api.Test;
import taskmanager.permissions.AccessContext;
import taskmanager.permissions.Decision;
import taskmanager.permissions.Permissions;
import taskmanager.permissions.ResourceContext;
import taskmanager.platform.ApiProblemException;
import taskmanager.projects.ProjectAccess;
import taskmanager.tickets.TicketAccess;

/**
 * TASK-192: a portal account never reaches a note, even when the rights core would allow every action and field. The rights
 * core refuses a portal account for this resource as well; the gate of the service is the layer that does not depend on that,
 * so it is proved alone with a permissions port that allows everything (the mutation that removes it survives every API test).
 */
class CommentServicePortalGateTest {
    private final UUID company = UUID.randomUUID();
    private final UUID project = UUID.randomUUID();
    private final CommentRepository repository = mock(CommentRepository.class);
    private final ProjectAccess projects = mock(ProjectAccess.class);
    private final TicketAccess tickets = mock(TicketAccess.class);
    private final Permissions permissions = mock(Permissions.class);
    private final CommentService service = new CommentService(repository, projects, tickets, permissions, Clock.systemUTC());

    private AccessContext actor(boolean external) {
        return new AccessContext(company, UUID.randomUUID(), UUID.randomUUID(), 1, false, external, external ? UUID.randomUUID() : null);
    }

    private void everythingAllowed() {
        Set<String> field = Set.of(TicketAccess.COMMENTS_FIELD);
        when(permissions.inspect(any(), any(), any(), any())).thenReturn(new Decision(true, field, field));
        when(projects.resource(any(), any(), any(), any(), org.mockito.ArgumentMatchers.anyBoolean())).thenReturn((Supplier<ResourceContext>) () -> null);
        when(tickets.find(any(), any(), org.mockito.ArgumentMatchers.anyLong())).thenReturn(Optional.of(UUID.randomUUID()));
    }

    private void refused(Runnable call) {
        ApiProblemException problem = assertThrows(ApiProblemException.class, call::run);
        assertEquals(404, problem.status());
        assertEquals("ticket.not_found", problem.code());
    }

    @Test
    void aPortalAccountGetsNothingOnAnyOperationWhateverTheRightsCoreSays() {
        everythingAllowed();
        AccessContext portal = actor(true);
        UUID id = UUID.randomUUID();
        refused(() -> service.list(portal, project, 1));
        refused(() -> service.revisions(portal, project, 1, id));
        refused(() -> service.add(portal, project, 1, "Text"));
        refused(() -> service.edit(portal, project, 1, id, 1, "Text"));
        refused(() -> service.retract(portal, project, 1, id, 1));
        verifyNoInteractions(permissions, tickets, repository);
    }

    @Test
    void anInternalAccountPassesTheGateOfTheSameSetUp() {
        everythingAllowed();
        when(repository.ofTicket(any())).thenReturn(java.util.List.of());
        when(repository.editCounts(any())).thenReturn(java.util.Map.of());
        assertEquals(0, service.list(actor(false), project, 1).comments().size());
        verify(permissions, org.mockito.Mockito.atLeastOnce()).inspect(any(), any(), any(), any());
        verify(repository, org.mockito.Mockito.atLeastOnce()).ofTicket(any());
        verify(tickets, never()).lockForCommentChange(any());
    }
}
