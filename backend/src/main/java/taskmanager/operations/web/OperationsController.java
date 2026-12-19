package taskmanager.operations.web;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import taskmanager.identity.AccessContext;
import taskmanager.identity.AccessContexts;
import taskmanager.identity.AuthenticationLevel;
import taskmanager.operations.internal.MonitoringKey;
import taskmanager.operations.internal.StatusReport;
import taskmanager.operations.internal.StatusService;
import taskmanager.platform.AdministrationRight;
import taskmanager.platform.AdministrationRights;
import taskmanager.platform.ApiProblemException;

/**
 * The state of the installation for the operation (TASK-133, DEC-163, REQ-OPS-006).
 *
 * <ul>
 *   <li>{@code GET /api/v1/operations/overview} is the page "Betrieb": a complete login and the company right
 *       {@code operations.read}, checked first in the service transaction; the endpoint refuses a request that clearly lacks
 *       it before.</li>
 *   <li>{@code GET /api/v1/operations/status} is for external monitoring: the key from
 *       {@code TASK_MANAGER_MONITORING_KEY} as {@code Authorization: Bearer}, bound to no account and to no session. The
 *       authentication filter lets exactly this path pass without a session; this endpoint decides on the key. Without a key
 *       in the installation the endpoint is off (404). It answers 200 for ok and warning and 503 for critical, so a simple
 *       HTTP check alarms when the installation is not fit to work.</li>
 * </ul>
 */
@RestController
@RequestMapping("/api/v1/operations")
class OperationsController {
    private final StatusService status;
    private final MonitoringKey key;
    private final AccessContexts contexts;
    private final ObjectProvider<AdministrationRights> rights;

    OperationsController(StatusService status, MonitoringKey key, AccessContexts contexts, ObjectProvider<AdministrationRights> rights) {
        this.status = status;
        this.key = key;
        this.contexts = contexts;
        this.rights = rights;
    }

    @GetMapping("/overview")
    StatusReport overview() {
        administrator();
        return status.overview();
    }

    @GetMapping("/status")
    ResponseEntity<StatusReport> monitoring(@RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization) {
        if (!key.configured()) {
            throw ApiProblemException.of(404, "operations.monitoring_disabled");
        }
        if (!key.accepts(authorization)) {
            throw ApiProblemException.of(401, "operations.monitoring_key_invalid");
        }
        StatusReport report = status.monitoring();
        return ResponseEntity.status(StatusReport.CRITICAL.equals(report.status()) ? 503 : 200).body(report);
    }

    /** A snapshot of the right: it spares an unauthorized request the work, the service decides. */
    private AccessContext administrator() {
        AccessContext context = contexts.require();
        if (context.level() != AuthenticationLevel.FULL) {
            throw ApiProblemException.of(403, "auth.password_change_required");
        }
        var port = AdministrationRights.unique(rights);
        if (port == null || !port.held().contains(AdministrationRight.OPERATIONS_READ)) {
            throw ApiProblemException.of(403, "auth.forbidden");
        }
        return context;
    }
}
