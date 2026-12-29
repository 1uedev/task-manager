/**
 * Relations of tickets (TASK-193, DEC-207): the kinds "related to", "blocks" and "duplicate of" between tickets of one company
 * and the link of a ticket with the wiki pages of its project, visible from both sides under the read rights of both sides,
 * with the ticket field {@code relations}. Public: the ports of the tickets module it implements. Everything in sub-packages is
 * internal.
 */
@ApplicationModule(displayName = "Relations", allowedDependencies = { "platform", "identity", "permissions", "projects", "tickets", "wiki" })
package taskmanager.relations;

import org.springframework.modulith.ApplicationModule;
