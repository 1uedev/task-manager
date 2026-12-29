/**
 * Mail notifications of stage 1 (TASK-194, DEC-208): a mail to a person when a ticket is assigned to them, when a customer
 * answers at their ticket and when an escalation stage of a service deadline addresses a group they belong to. The module
 * owns the queue of notifications, which stores each event once per person, the settings (sender, language, one switch per kind)
 * with the company right {@code notifications.manage} and the sending as background job over the SMTP access of a chosen
 * helpdesk mailbox. It publishes nothing; it only listens to the events of the other modules. Everything in sub-packages is
 * internal.
 */
@ApplicationModule(displayName = "Benachrichtigungen", allowedDependencies = { "platform", "identity", "permissions", "projects", "tickets",
    "helpdesk", "sla", "jobs", "appearance" })
package taskmanager.notifications;

import org.springframework.modulith.ApplicationModule;
