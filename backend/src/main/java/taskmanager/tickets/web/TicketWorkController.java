package taskmanager.tickets.web;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import taskmanager.identity.AccessContexts;
import taskmanager.identity.AuthenticationLevel;
import taskmanager.permissions.AccessContext;
import taskmanager.permissions.PermissionContexts;
import taskmanager.platform.ApiProblemException;
import taskmanager.tickets.internal.TicketWorkService;

/** The tickets of the start page of the person, across projects (TASK-183). Only reads; portal accounts are refused. */
@RestController
class TicketWorkController {
    private final TicketWorkService work;
    private final AccessContexts identity;
    private final PermissionContexts contexts;

    TicketWorkController(TicketWorkService work, AccessContexts identity, PermissionContexts contexts) {
        this.work = work;
        this.identity = identity;
        this.contexts = contexts;
    }

    @GetMapping("/api/v1/tickets/work")
    TicketWorkService.Work work() {
        if (identity.require().level() != AuthenticationLevel.FULL) {
            throw ApiProblemException.of(403, "auth.password_change_required");
        }
        AccessContext actor = contexts.current().orElseThrow(() -> ApiProblemException.of(403, "auth.forbidden"));
        return TicketController.retrying(() -> work.work(actor));
    }
}
