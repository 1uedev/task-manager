/**
 * Operation of an installation (TASK-131, DEC-161): the command {@code after-restore}, which prepares a restored
 * installation before anyone works with it again, and the refusal of the web server and the worker while that command has
 * not run. Since TASK-133 (DEC-163) the module also shows the state of the installation (page "Betrieb", right
 * {@code operations.read}, endpoint for external monitoring with its own key) and writes the diagnostics package. The module calls what the other modules offer for a restore
 * ({@code IdentityRestore}, {@code HelpdeskRestore}, {@code NotificationsRestore}, {@code AiRestore}, {@code FilesRestore}); it owns no business data.
 */
@ApplicationModule(displayName = "Betrieb", allowedDependencies = { "platform", "identity", "permissions", "helpdesk", "notifications", "ai", "files", "jobs" })
package taskmanager.operations;

import org.springframework.modulith.ApplicationModule;
