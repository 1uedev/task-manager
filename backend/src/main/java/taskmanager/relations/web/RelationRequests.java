package taskmanager.relations.web;

import java.util.function.Supplier;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Component;
import taskmanager.identity.AccessContexts;
import taskmanager.identity.AuthenticationLevel;
import taskmanager.permissions.AccessContext;
import taskmanager.permissions.PermissionContexts;
import taskmanager.platform.ApiProblemException;
import taskmanager.platform.RetryableFailures;

/**
 * What the endpoints of the relations module share (TASK-193): the caller with a complete login and the answer 503
 * {@code relation.busy} with {@code Retry-After} for a lock that could not be taken in time or a deadlock, after which the whole
 * request may be repeated.
 */
@Component
class RelationRequests {
    private final AccessContexts identity;
    private final PermissionContexts contexts;

    RelationRequests(AccessContexts identity, PermissionContexts contexts) {
        this.identity = identity;
        this.contexts = contexts;
    }

    /** The permissions context of a request with a complete login. */
    AccessContext actor() {
        var request = identity.require();
        if (request.level() != AuthenticationLevel.FULL) {
            throw ApiProblemException.of(403, "auth.password_change_required");
        }
        return contexts.current().orElseThrow(() -> ApiProblemException.of(403, "auth.forbidden"));
    }

    static <T> T retrying(Supplier<T> call) {
        try {
            return call.get();
        } catch (DataAccessException failure) {
            if (RetryableFailures.isRetryable(failure)) {
                throw ApiProblemException.retryAfter(503, "relation.busy", 1);
            }
            throw failure;
        }
    }
}
