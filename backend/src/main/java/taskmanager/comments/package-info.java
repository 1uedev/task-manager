/**
 * Internal notes at tickets (TASK-192, DEC-206): plain text of a person at one ticket, never visible to a customer, with
 * changes and retractions by the author that keep every earlier text, the ticket field {@code comments} of the field rules and
 * the project action {@code ticket.comment}. The conversation with the customer stays with the helpdesk (mail replies and
 * portal posts); a note is not part of it. The ticket history names the kind of a change and the identifier, never the text.
 * Everything in sub-packages is internal.
 */
@ApplicationModule(displayName = "Comments", allowedDependencies = { "platform", "identity", "permissions", "projects", "tickets" })
package taskmanager.comments;

import org.springframework.modulith.ApplicationModule;
