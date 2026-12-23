package taskmanager.identity.session;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.sql.SQLException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.dao.CannotAcquireLockException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.SimpleTransactionStatus;
import taskmanager.identity.account.AccountRepository;
import taskmanager.identity.account.PasswordHasher;
import taskmanager.identity.config.IdentityProperties;
import taskmanager.identity.directory.DirectoryAccounts;
import taskmanager.identity.directory.DirectoryClient;
import taskmanager.identity.directory.DirectoryClient.DirectoryUser;
import taskmanager.identity.directory.LdapSettings;
import taskmanager.identity.directory.LdapSettingsService;

/**
 * TASK-172, evidence for the second attempt of the first directory login (Codex review of TASK-170): when two first logins of
 * a person race, the loser asks again in a transaction of its own. A lock failure of that second attempt is passed on as it is:
 * it is not turned into a refusal and counts as no failed attempt. The case needs two exceptions in a row at the same place,
 * which no HTTP test can arrange, so the collaborators are replaced.
 */
class SessionServiceRaceTest {
    @Test
    void aLockFailureOfTheSecondAttemptAfterALostRaceIsPassedOnAndCountsNothing() {
        LoginThrottle throttle = mock(LoginThrottle.class);
        LdapSettingsService settings = mock(LdapSettingsService.class);
        DirectoryClient directory = mock(DirectoryClient.class);
        DirectoryAccounts accounts = mock(DirectoryAccounts.class);
        SessionDuration duration = mock(SessionDuration.class);
        PlatformTransactionManager transactions = mock(PlatformTransactionManager.class);
        when(transactions.getTransaction(any())).thenAnswer(call -> new SimpleTransactionStatus());
        when(settings.find()).thenReturn(Optional.of(new LdapSettings(true, "ldap://127.0.0.1:1", "none", "cn=s", "ou=p", "(uid={0})", "uid", "cn",
            Instant.EPOCH)));
        when(directory.authenticate(any(), any(), any())).thenReturn(Optional.of(new DirectoryUser("entry-1", "Wettlauf")));
        when(accounts.assign(any(), any(), any()))
            .thenThrow(new DuplicateKeyException("lost the race"))
            .thenThrow(new CannotAcquireLockException("lock timeout", new SQLException("lock timeout", "55P03")));
        SessionService service = new SessionService(mock(JdbcClient.class), mock(AccountRepository.class), mock(PasswordHasher.class), throttle,
            duration, Clock.fixed(Instant.parse("2026-12-23T10:00:00Z"), ZoneOffset.UTC), mock(IdentityProperties.class), transactions, settings,
            directory, accounts);

        CannotAcquireLockException thrown = assertThrows(CannotAcquireLockException.class, () -> service.login("race-lock", "secret-pass-123", "127.0.0.1"));

        assertEquals("55P03", ((SQLException) thrown.getCause()).getSQLState());
        verify(accounts, times(2)).assign(any(), any(), any());
        verify(throttle, never()).recordFailure(any(), any(), any());
        verify(throttle, never()).recordSuccess(any());
        verify(throttle).requireNotBlocked(any(List.class), any());
    }
}
