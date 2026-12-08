package taskmanager.assist.internal;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.SimpleTransactionStatus;
import taskmanager.ai.AiUseCase;
import taskmanager.helpdesk.TicketConversation;
import taskmanager.permissions.AccessContext;
import taskmanager.platform.ApiProblemException;
import taskmanager.sla.TicketPriorities;
import taskmanager.tickets.TicketReader;
import taskmanager.wiki.WikiDrafts;

/**
 * TASK-155, H2: what the check of a stored suggestion does with every kind of answer of a port. The ports answer through
 * stand ins that refuse with an exactly named answer, so that the rows of the table are reached without a state of the data that
 * produces them: an expected refusal makes the suggestion invalid, a 5xx answer and every other answer is a technical error.
 * No database is used.
 */
class PortAnswersAtTheCheckTest {
    private static final String DIGEST = "a".repeat(64);
    private static final UUID PROJECT = UUID.randomUUID();
    private static final UUID OBJECT = UUID.randomUUID();
    private static final AccessContext ACTOR = new AccessContext(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), 0, false, false, null);

    /** A transaction manager that opens nothing: the check only needs a place to run in. */
    private static final PlatformTransactionManager NO_TRANSACTIONS = new PlatformTransactionManager() {
        @Override
        public TransactionStatus getTransaction(TransactionDefinition definition) {
            return new SimpleTransactionStatus(true);
        }

        @Override
        public void commit(TransactionStatus status) {
        }

        @Override
        public void rollback(TransactionStatus status) {
        }
    };

    private static final List<Object[]> EXPECTED = List.of(new Object[] {403, "auth.forbidden"}, new Object[] {404, "project.not_found"});
    private static final List<Object[]> UNEXPECTED = List.of(new Object[] {409, "x.unexpected"}, new Object[] {400, "request.invalid"},
        new Object[] {404, "x.other_not_found"}, new Object[] {403, "x.other_forbidden"}, new Object[] {412, "ticket.version_conflict"});

    @SuppressWarnings("unchecked")
    private static <T> T refusing(Class<T> port, int status, String code) {
        InvocationHandler handler = (proxy, method, arguments) -> {
            throw ApiProblemException.of(status, code);
        };
        return (T) Proxy.newProxyInstance(port.getClassLoader(), new Class<?>[] {port}, handler);
    }

    private static TicketAssist tickets(int status, String code) {
        return new TicketAssist(refusing(TicketReader.class, status, code), refusing(TicketPriorities.class, status, code),
            refusing(TicketConversation.class, status, code), null, null, NO_TRANSACTIONS);
    }

    private static String ticketReferences(String purpose) {
        return "{\"purpose\":\"" + purpose + "\",\"number\":1,\"language\":\"de\",\"digest\":\"" + DIGEST + "\"}";
    }

    private static boolean ticketCheck(AiUseCase useCase, String purpose, int status, String code) {
        return tickets(status, code).stillValid(useCase, ACTOR, PROJECT, OBJECT, ticketReferences(purpose));
    }

    @Test
    void anExpectedRefusalOfAPortMakesATicketSuggestionInvalidAndAnyOtherAnswerIsATechnicalError() {
        for (Object[] answer : List.of(new Object[] {404, "ticket.not_found"}, EXPECTED.get(0), EXPECTED.get(1))) {
            int status = (Integer) answer[0];
            String code = (String) answer[1];
            assertFalse(ticketCheck(AiUseCase.TICKET_SUMMARY, "summary", status, code), code);
            assertFalse(ticketCheck(AiUseCase.REPLY_DRAFT, "mail", status, code), code);
            assertFalse(ticketCheck(AiUseCase.REPLY_DRAFT, "portal", status, code), code);
        }
        for (Object[] answer : UNEXPECTED) {
            int status = (Integer) answer[0];
            String code = (String) answer[1];
            assertThrows(IllegalStateException.class, () -> ticketCheck(AiUseCase.TICKET_SUMMARY, "summary", status, code), "summary " + code);
            assertThrows(IllegalStateException.class, () -> ticketCheck(AiUseCase.REPLY_DRAFT, "mail", status, code), "mail " + code);
            assertThrows(IllegalStateException.class, () -> ticketCheck(AiUseCase.REPLY_DRAFT, "portal", status, code), "portal " + code);
        }
        for (int status : List.of(500, 502, 503)) {
            assertThrows(ApiProblemException.class, () -> ticketCheck(AiUseCase.TICKET_SUMMARY, "summary", status, "ticket.not_found"), "5xx " + status);
            assertThrows(ApiProblemException.class, () -> ticketCheck(AiUseCase.REPLY_DRAFT, "mail", status, "auth.forbidden"), "5xx " + status);
        }
    }

    /**
     * The customer context of a draft gone (a contact without address for a mail, no customer for the portal) makes the draft
     * invalid; the same answers at a summary, which never asks for them, are no expected refusal there.
     */
    @Test
    void theStatesOfTheCustomerContextMakeADraftInvalidAndAreNoExpectedAnswerOfASummary() {
        assertTrue(!ticketCheck(AiUseCase.REPLY_DRAFT, "mail", 409, "helpdesk.reply_no_contact"));
        assertTrue(!ticketCheck(AiUseCase.REPLY_DRAFT, "portal", 409, "helpdesk.portal_no_customer"));
        assertThrows(IllegalStateException.class, () -> ticketCheck(AiUseCase.TICKET_SUMMARY, "summary", 409, "helpdesk.reply_no_contact"));
        assertThrows(IllegalStateException.class, () -> ticketCheck(AiUseCase.TICKET_SUMMARY, "summary", 409, "helpdesk.portal_no_customer"));
    }

    private static boolean wikiCheck(int status, String code) {
        WikiAssist assist = new WikiAssist(refusing(WikiDrafts.class, status, code), null, NO_TRANSACTIONS);
        String references = "{\"purpose\":\"wiki\",\"language\":\"de\",\"section\":null,\"heading\":null,\"fingerprint\":\"" + DIGEST
            + "\",\"placeholders\":[]}";
        return assist.stillValid(ACTOR, PROJECT, OBJECT, references);
    }

    @Test
    void anExpectedRefusalOfThePortMakesAWikiSuggestionInvalidAndAnyOtherAnswerIsATechnicalError() {
        for (String code : StoredReferences.WIKI_REFUSALS) {
            if (!code.equals("section.invalid")) {
                int status = code.equals("auth.forbidden") ? 403 : code.equals("wiki.page_archived") ? 409 : 404;
                assertFalse(wikiCheck(status, code), code);
            }
        }
        for (Object[] answer : UNEXPECTED) {
            int status = (Integer) answer[0];
            String code = (String) answer[1];
            assertThrows(IllegalStateException.class, () -> wikiCheck(status, code), code);
        }
        assertThrows(ApiProblemException.class, () -> wikiCheck(500, "wiki.page_not_found"));
    }
}
