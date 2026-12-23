package taskmanager.identity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.reset;

import java.sql.SQLException;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.CannotCreateTransactionException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import taskmanager.TestDatabase;
import taskmanager.identity.ApiClient.Response;
import taskmanager.identity.account.AccountService;
import taskmanager.identity.account.AccountService.Issued;

/**
 * TASK-173 (Claude review F1): the end of a skipped old session after the commit fails because its transaction cannot even be
 * opened, a {@code TransactionException} that is no {@code DataAccessException}. The login is committed, so the answer stays 200.
 * The transaction manager is a spy here, which is why this case has a class of its own: in a class that stubs other beans a spied
 * manager is hit by the transaction interceptor of the stubbed call and breaks the stubbing.
 */
@ExtendWith(OutputCaptureExtension.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = { "taskmanager.identity.source-failure-threshold=100000", "taskmanager.identity.user-failure-threshold=100000",
        "spring.datasource.hikari.connection-init-sql=SET lock_timeout = '400ms'" })
class IdentityBusyTransactionTest {
    private static final String DATABASE = freshDatabase();
    private static final String STRONG = "Correct-Horse-Battery-9";
    private static final ExecutorService POOL = Executors.newCachedThreadPool();

    private static String freshDatabase() {
        try {
            return TestDatabase.createEmptyDatabase();
        } catch (SQLException failure) {
            throw new IllegalStateException(failure);
        }
    }

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> DATABASE);
        registry.add("spring.datasource.username", TestDatabase::username);
        registry.add("spring.datasource.password", TestDatabase::password);
    }

    @AfterAll
    static void stopThreads() {
        POOL.shutdownNow();
    }

    @Value("${local.server.port}") int port;
    @Autowired AccountService accounts;
    @Autowired JdbcTemplate jdbc;
    @MockitoSpyBean PlatformTransactionManager transactions;

    @Test
    void aTransactionThatCannotBeOpenedWhenTheOldSessionIsEndedAfterTheCommitKeepsTheLogin(CapturedOutput output) throws Exception {
        Issued created = accounts.create("test", "txn-person", null);
        UUID account = created.account().id();
        ApiClient browser = new ApiClient(port);
        assertEquals(200, browser.get("/api/v1/session").status());
        assertEquals(200, browser.post("/api/v1/session", Map.of("username", "txn-person", "password", created.oneTimePassword())).status());
        assertEquals(200, browser.post("/api/v1/session/password", Map.of("currentPassword", created.oneTimePassword(), "newPassword", STRONG)).status());
        UUID previous = jdbc.queryForObject("select id from identity_session where account_id = ? and revoked_at is null", UUID.class, account);
        int sessions = jdbc.queryForObject("select count(*) from identity_session where account_id = ?", Integer.class, account);
        CountDownLatch locked = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        Future<?> holder = POOL.submit(() -> new TransactionTemplate(transactions).executeWithoutResult(status -> {
            jdbc.queryForList("select id from identity_session where id = ? for update", previous);
            locked.countDown();
            try {
                release.await(60, TimeUnit.SECONDS);
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
            }
        }));
        assertTrue(locked.await(15, TimeUnit.SECONDS));
        Response response;
        try {
            // Only the begin of the transaction that endLeftover opens fails, found by the call stack; every other one runs for real.
            doAnswer(invocation -> {
                for (StackTraceElement frame : new Throwable().getStackTrace()) {
                    if ("endLeftover".equals(frame.getMethodName())) {
                        throw new CannotCreateTransactionException("no connection for the end of the old session");
                    }
                }
                return invocation.callRealMethod();
            }).when(transactions).getTransaction(any());
            response = browser.post("/api/v1/session", Map.of("username", "txn-person", "password", STRONG));
        } finally {
            reset(transactions);
            release.countDown();
            holder.get(15, TimeUnit.SECONDS);
        }
        assertEquals(200, response.status(), "the login is committed, so it is answered: " + response.body());
        assertTrue(response.setCookies().size() >= 2, "the cookies of the new session are handed out");
        assertEquals(sessions + 1, jdbc.queryForObject("select count(*) from identity_session where account_id = ?", Integer.class, account));
        assertNull(jdbc.queryForObject("select revoked_at from identity_session where id = ?", java.sql.Timestamp.class, previous),
            "the old session stays open until it expires, a named limit");
        assertTrue(output.getAll().contains("The session a login replaced stays open until it expires: CannotCreateTransactionException"));
    }
}
