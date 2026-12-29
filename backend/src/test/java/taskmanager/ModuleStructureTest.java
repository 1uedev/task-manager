package taskmanager;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModule;
import org.springframework.modulith.core.ApplicationModules;

class ModuleStructureTest {
    static final ApplicationModules MODULES = ApplicationModules.of(TaskManagerApplication.class);

    @Test
    void containsTheFirstSliceModules() {
        Set<String> names = MODULES.stream().map(module -> module.getIdentifier().toString()).collect(Collectors.toSet());
        assertEquals(Set.of("platform", "identity", "permissions", "projects", "tickets", "tags", "search", "appearance", "files", "jobs", "helpdesk", "sla", "time", "wiki", "requirements", "git", "ai", "operations", "assist", "comments", "relations", "notifications"), names);
    }

    /**
     * TASK-192: the notes of tickets are internal and no other module may read them, so no module depends on `comments`: not the search,
     * not the AI assistance, not the helpdesk or the portal. Adding one needs a decision and its own proof that the text stays internal.
     */
    @Test
    void noModuleDependsOnTheInternalNotes() {
        Set<String> users = MODULES.stream().filter(module -> !module.getIdentifier().toString().equals("comments"))
            .filter(module -> MODULES.getModuleByName("comments").map(comments -> module.getDirectDependencies(MODULES).contains(comments)).orElse(false))
            .map(module -> module.getIdentifier().toString()).collect(Collectors.toSet());
        assertEquals(Set.of(), users);
        // The check is not empty: the notes themselves do depend on the tickets, so the dependency query sees real edges.
        ApplicationModule comments = MODULES.getModuleByName("comments").orElseThrow();
        assertEquals(true, comments.getDirectDependencies(MODULES).contains(MODULES.getModuleByName("tickets").orElseThrow()));
    }

    @Test
    void boundariesAreRespected() {
        MODULES.verify();
    }
}
