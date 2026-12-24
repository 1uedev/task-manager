package taskmanager.identity.session;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import taskmanager.identity.AuthenticationLevel;
import taskmanager.identity.account.AccountRecord;
import taskmanager.identity.account.AccountRepository;
import taskmanager.identity.account.Db;
import taskmanager.identity.account.PasswordHasher;
import taskmanager.identity.account.PasswordPolicy;
import taskmanager.identity.account.UsernameRules;
import taskmanager.identity.config.IdentityProperties;
import taskmanager.identity.directory.DirectoryAccounts;
import taskmanager.identity.directory.DirectoryClient;
import taskmanager.identity.directory.DirectoryClient.DirectoryUser;
import taskmanager.identity.directory.DirectoryUnavailableException;
import taskmanager.identity.directory.LdapSettings;
import taskmanager.identity.directory.LdapSettingsService;
import taskmanager.platform.ApiProblemException;

/**
 * Login, logout, the forced password change and the lookup of sessions.
 *
 * <p>The session period is fixed: it starts with the first successful login and its end is stored once.
 * Activity, polling, rotation of the session token and application restarts never move it. A password change
 * issues a new token but inherits the start and end of the period. A shortened setting applies
 * to existing sessions at once: the change itself lowers the stored end of every open session to at most start
 * plus the new duration, and the lowered end is never raised again. An extended setting only applies to later
 * logins. The effective end is still the earlier of the stored end and start plus the current duration.
 */
@Service
public class SessionService {
    private static final Logger log = LoggerFactory.getLogger(SessionService.class);
    private static final int MAX_NAME_LENGTH = 256;

    private final JdbcClient jdbc;
    private final AccountRepository accounts;
    private final PasswordHasher hasher;
    private final LoginThrottle throttle;
    private final SessionDuration duration;
    private final Clock clock;
    private final IdentityProperties properties;
    private final TransactionTemplate transaction;
    private final LdapSettingsService ldapSettings;
    private final DirectoryClient directory;
    private final DirectoryAccounts directoryAccounts;

    SessionService(JdbcClient jdbc, AccountRepository accounts, PasswordHasher hasher, LoginThrottle throttle,
            SessionDuration duration, Clock clock, IdentityProperties properties, PlatformTransactionManager transactions,
            LdapSettingsService ldapSettings, DirectoryClient directory, DirectoryAccounts directoryAccounts) {
        this.jdbc = jdbc;
        this.accounts = accounts;
        this.hasher = hasher;
        this.throttle = throttle;
        this.duration = duration;
        this.clock = clock;
        this.properties = properties;
        this.transaction = new TransactionTemplate(transactions);
        this.ldapSettings = ldapSettings;
        this.directory = directory;
        this.directoryAccounts = directoryAccounts;
    }

    /** A session as it is presented to the client. */
    public record SessionView(UUID accountId, String username, String displayName, AuthenticationLevel level,
            Instant startedAt, Instant expiresAt, Instant restrictedUntil, String authKind, String kind, UUID organizationId) {

        /** True for a portal account (TASK-075). */
        public boolean portal() {
            return organizationId != null;
        }
    }

    /** A freshly issued session together with the two secrets that exist only in the cookies. */
    public record Issued(String sessionToken, String csrfToken, SessionView view) {
    }

    /** A valid session found for a request. {@code csrfHash} is checked by the web layer. */
    public record Resolved(UUID sessionId, SessionView view, byte[] csrfHash) {
    }

    public Issued login(String rawUsername, String password, String sourceAddress) {
        return login(rawUsername, password, sourceAddress, null);
    }

    /**
     * @param replaced the session the request came with, or null. It ends in the transaction that starts the new one (TASK-172):
     *        a lock failure then rolls back the whole login, so no one time password is used up and no session exists that nobody
     *        received. The login never waits for the row of that session, and from its lock on waits for no row at all (TASK-173):
     *        a row some other transaction holds is skipped and ended once after the commit, which waits up to the lock timeout and
     *        can fail on any data access or transaction error. Then the old session stays valid until its own end (its start plus the
     *        fixed duration at most), the named limit of this method.
     */
    public Issued login(String rawUsername, String password, String sourceAddress, UUID replaced) {
        AtomicBoolean left = new AtomicBoolean();
        Issued issued = login(rawUsername, password, sourceAddress, replaced, left);
        if (left.get()) {
            endLeftover(replaced);
        }
        return issued;
    }

    private Issued login(String rawUsername, String password, String sourceAddress, UUID replaced, AtomicBoolean left) {
        Instant now = clock.instant();
        String attempted = rawUsername == null ? "" : rawUsername;
        String userSubject = LoginThrottle.userSubject(attempted);
        String sourceSubject = LoginThrottle.sourceSubject(sourceAddress);
        throttle.requireNotBlocked(List.of(userSubject, sourceSubject), now);

        String normalized = attempted.length() > MAX_NAME_LENGTH ? "" : UsernameRules.normalize(attempted);
        Optional<AccountRecord> existing = UsernameRules.isValid(normalized) ? accounts.findByUsername(normalized) : Optional.empty();
        String secret = password == null ? "" : password;
        // A local account of this name decides alone, with its own password. The directory is asked only for names without one;
        // an account that came from the directory never takes a local password (TASK-046).
        Optional<AccountRecord> found = existing.filter(a -> !a.fromDirectory());
        if (found.isEmpty() && UsernameRules.isValid(normalized)) {
            LdapSettings settings = ldapSettings.find().filter(LdapSettings::enabled).orElse(null);
            if (settings != null) {
                return loginWithDirectory(settings, normalized, secret, userSubject, sourceSubject, now, replaced, left);
            }
        }
        boolean valid = found.filter(AccountRecord::active).filter(a -> hasher.matches(secret, a.passwordHash())).isPresent();
        if (!valid) {
            if (found.isEmpty() || !found.get().active()) {
                hasher.burn(secret);
            }
            throttle.recordFailure(userSubject, sourceSubject, now);
            throw ApiProblemException.of(401, "auth.invalid_credentials");
        }
        AccountRecord verified = found.get();
        if (verified.passwordChangeRequired() && !now.isBefore(verified.oneTimeExpiresAt())) {
            throw ApiProblemException.of(401, "auth.one_time_password_expired");
        }
        Issued issued;
        try {
            issued = transaction.execute(status -> startSession(verified, now, replaced, left));
        } catch (ApiProblemException refused) {
            if ("auth.invalid_credentials".equals(refused.code())) {
                // The password was correct when it was checked but is no longer the account's password.
                throttle.recordFailure(userSubject, sourceSubject, now);
            }
            throw refused;
        }
        forgetFailures(userSubject);
        return issued;
    }

    /**
     * The login of a person the directory authenticates. The directory is asked outside of any database transaction. A failure of
     * the directory is a 503 and counts neither for nor against the person; a wrong password counts like a wrong local password.
     * The account is found by the identifier of the directory entry or created, and its session starts in one transaction.
     */
    private Issued loginWithDirectory(LdapSettings settings, String name, String secret, String userSubject, String sourceSubject, Instant now,
            UUID replaced, AtomicBoolean left) {
        Optional<DirectoryUser> person;
        try {
            person = directory.authenticate(settings, name, secret);
        } catch (DirectoryUnavailableException e) {
            log.warn("The directory did not answer a login: {}", e.reason());
            throw ApiProblemException.of(503, "auth.directory_unavailable");
        }
        if (person.isEmpty()) {
            throttle.recordFailure(userSubject, sourceSubject, now);
            throw ApiProblemException.of(401, "auth.invalid_credentials");
        }
        Issued issued;
        try {
            try {
                issued = transaction.execute(status -> startDirectorySession(person.get(), name, now, replaced, left));
            } catch (DuplicateKeyException race) {
                // The same person logged in for the first time twice at once; the other one has created the account by now.
                issued = transaction.execute(status -> startDirectorySession(person.get(), name, now, replaced, left));
            }
        } catch (DuplicateKeyException conflict) {
            // The name or the entry is taken by an account that is not the person's.
            throttle.recordFailure(userSubject, sourceSubject, now);
            throw ApiProblemException.of(401, "auth.invalid_credentials");
        } catch (ApiProblemException refused) {
            if ("auth.invalid_credentials".equals(refused.code())) {
                throttle.recordFailure(userSubject, sourceSubject, now);
            }
            throw refused;
        }
        forgetFailures(userSubject);
        return issued;
    }

    /**
     * Clears the counter of failed attempts of a login name after a login or a password change that is committed already
     * (TASK-170). A counter row another request holds for longer than the lock timeout must not turn the committed session
     * into an error: the person would not receive the cookie of a session that exists. The counter then stays as it is and
     * forgets its failures by itself after an hour.
     */
    private void forgetFailures(String userSubject) {
        try {
            throttle.recordSuccess(userSubject);
        } catch (org.springframework.dao.DataAccessException | org.springframework.transaction.TransactionException busy) {
            // The transaction of the counter may fail to open or to commit as well as a statement in it (TASK-172).
            log.warn("The counter of failed logins could not be cleared after a successful login: {}", busy.getClass().getSimpleName());
        }
    }

    private Issued startDirectorySession(DirectoryUser person, String name, Instant now, UUID replaced, AtomicBoolean left) {
        // Setting row first, shared, as in every login: see startSession.
        duration.hoursForShare();
        return startSession(directoryAccounts.assign(person, name, now), now, replaced, left);
    }

    /**
     * Starts the session of a login whose password was verified outside this transaction. The account row is
     * locked and read again first, because a reset, a password change or a deactivation may have been committed
     * since the check. Only the credential that was verified may start a session, and a one time password is
     * consumed here, in the same transaction that creates its restricted session.
     */
    private Issued startSession(AccountRecord verified, Instant now, UUID replaced, AtomicBoolean left) {
        // Setting row first, shared: a concurrent shortening of the period waits and then also shortens this session.
        int hours = duration.hoursForShare();
        AccountRecord account = accounts.findByIdForUpdate(verified.id()).orElse(null);
        if (account == null || !account.active() || !account.passwordHash().equals(verified.passwordHash())
                || !Objects.equals(account.authKind(), verified.authKind()) || !Objects.equals(account.externalId(), verified.externalId())) {
            throw ApiProblemException.of(401, "auth.invalid_credentials");
        }
        if (account.passwordChangeRequired()) {
            if (!now.isBefore(account.oneTimeExpiresAt())) {
                throw ApiProblemException.of(401, "auth.one_time_password_expired");
            }
            if (account.oneTimeUsedAt() != null) {
                throw ApiProblemException.of(401, "auth.one_time_password_used");
            }
            accounts.markOneTimeUsed(account.id(), now);
        }
        // The clean up of old sessions never waits (TASK-173, review F1; skip locked alone makes it cycle free, the place before the old
        // session is a precaution that no test pins): a mass revoke
        // (password change, deactivation, reset, conversion, restore) that holds an expired row and then waits for the old session
        // this login holds would close a lock cycle with a clean up that waited for that row. From the lock of the old session on,
        // this transaction waits for no row any more: only its own row is updated and the new session is inserted.
        purgeOld(now);
        if (replaced != null) {
            // Never wait for the row of the old session either (TASK-172, review F1): a request of that session holds it (share) and
            // then takes other account rows, so waiting here while holding this account would close a lock cycle. A row that is
            // held is skipped and ended after the commit, once, and else stays open until it expires.
            left.set(!endSessionWithoutWaiting(replaced, now));
        }
        Instant expires = now.plus(Duration.ofHours(hours));
        Instant restrictedUntil = account.passwordChangeRequired() ? now.plus(properties.restrictedSessionValidity()) : null;
        return insertSession(account, now, expires, restrictedUntil, now);
    }

    private Issued insertSession(AccountRecord account, Instant startedAt, Instant expiresAt, Instant restrictedUntil, Instant now) {
        String token = Tokens.random();
        String csrf = Tokens.random();
        UUID id = UUID.randomUUID();
        jdbc.sql("""
                insert into identity_session (id, account_id, token_hash, csrf_hash, started_at, expires_at, restricted, restricted_expires_at, created_at)
                values (?, ?, ?, ?, ?, ?, ?, ?, ?)
                """)
            .params(id, account.id(), Tokens.hash(token), Tokens.hash(csrf), Db.ts(startedAt), Db.ts(expiresAt),
                restrictedUntil != null, Db.ts(restrictedUntil), Db.ts(now))
            .update();
        AuthenticationLevel level = restrictedUntil != null ? AuthenticationLevel.PASSWORD_CHANGE_REQUIRED : AuthenticationLevel.FULL;
        return new Issued(token, csrf, new SessionView(account.id(), account.username(), account.displayName(), level,
            startedAt, expiresAt, restrictedUntil, account.authKind(), account.kind(), account.organizationId()));
    }

    /** Finds the session behind a token, or nothing when it is unknown, revoked, expired or its account is deactivated. */
    @Transactional(readOnly = true)
    public Optional<Resolved> resolve(String token) {
        Instant now = clock.instant();
        return jdbc.sql("""
                select s.id, s.account_id, s.csrf_hash, s.started_at, s.expires_at, s.restricted, s.restricted_expires_at,
                       a.username, a.display_name, a.active, a.password_change_required, a.auth_kind,
                       a.kind, a.organization_id,
                       (select value from identity_setting where name = 'session_duration_hours') as duration_hours
                from identity_session s join identity_account a on a.id = s.account_id
                where s.token_hash = ? and s.revoked_at is null
                """)
            .param(Tokens.hash(token))
            .query((rs, row) -> {
                Instant started = Db.instant(rs, "started_at");
                Instant stored = Db.instant(rs, "expires_at");
                Instant current = started.plus(Duration.ofHours(Long.parseLong(rs.getString("duration_hours"))));
                Instant effective = stored.isBefore(current) ? stored : current;
                Instant restrictedUntil = Db.instant(rs, "restricted_expires_at");
                boolean restricted = rs.getBoolean("restricted");
                // A full session never belongs to an account that still has to change its password.
                boolean alive = rs.getBoolean("active") && now.isBefore(effective) && (!restricted || now.isBefore(restrictedUntil))
                    && (restricted || !rs.getBoolean("password_change_required"));
                if (!alive) {
                    return null;
                }
                AuthenticationLevel level = restricted ? AuthenticationLevel.PASSWORD_CHANGE_REQUIRED : AuthenticationLevel.FULL;
                SessionView view = new SessionView(rs.getObject("account_id", UUID.class), rs.getString("username"),
                    rs.getString("display_name"), level, started, effective, restrictedUntil, rs.getString("auth_kind"),
                    rs.getString("kind"), rs.getObject("organization_id", UUID.class));
                return new Resolved(rs.getObject("id", UUID.class), view, rs.getBytes("csrf_hash"));
            })
            .optional();
    }

    @Transactional
    public void logout(UUID sessionId) {
        endSession(sessionId, clock.instant());
    }

    /**
     * Ends the session in this transaction when its row is free. Returns false only when the row exists, is still open and is
     * held by another transaction; a session that is gone or ended already counts as ended.
     */
    private boolean endSessionWithoutWaiting(UUID sessionId, Instant now) {
        boolean locked = jdbc.sql("select id from identity_session where id = ? and revoked_at is null for update skip locked")
            .param(sessionId).query(UUID.class).optional().isPresent();
        if (locked) {
            endSession(sessionId, now);
            return true;
        }
        return jdbc.sql("select count(*) from identity_session where id = ? and revoked_at is null").param(sessionId)
            .query(Integer.class).single() == 0;
    }

    /**
     * Ends the session of a login that was skipped because another request held its row, once, after the commit of the new one. A
     * failure (the row stays held) is logged and leaves the old session open until it expires; the person has their new session.
     */
    private void endLeftover(UUID sessionId) {
        try {
            transaction.executeWithoutResult(status -> endSession(sessionId, clock.instant()));
        } catch (org.springframework.dao.DataAccessException | org.springframework.transaction.TransactionException busy) {
            log.warn("The session a login replaced stays open until it expires: {}", busy.getClass().getSimpleName());
        }
    }

    private void endSession(UUID sessionId, Instant now) {
        jdbc.sql("update identity_session set revoked_at = ?, revoke_reason = 'logout' where id = ? and revoked_at is null")
            .params(Db.ts(now), sessionId).update();
    }

    /**
     * Replaces the password. With the one time password as current password this completes the forced change.
     * The check of the current password, the credential change, the end of all sessions of the account and the
     * new session happen in one transaction, so a one time password cannot be used twice.
     */
    public Issued changePassword(UUID sessionId, String current, String next, String sourceAddress) {
        Instant now = clock.instant();
        String sessionOwner = jdbc.sql("select a.username from identity_session s join identity_account a on a.id = s.account_id where s.id = ?")
            .param(sessionId).query(String.class).optional().orElseThrow(() -> ApiProblemException.of(401, "auth.session_expired"));
        String userSubject = LoginThrottle.userSubject(sessionOwner);
        String sourceSubject = LoginThrottle.sourceSubject(sourceAddress);
        throttle.requireNotBlocked(List.of(userSubject, sourceSubject), now);
        try {
            String currentSecret = current == null ? "" : current;
            String nextSecret = next == null ? "" : next;
            Issued issued = transaction.execute(status -> replacePassword(sessionId, currentSecret, nextSecret, now));
            forgetFailures(userSubject);
            return issued;
        } catch (ApiProblemException e) {
            if ("password.current_incorrect".equals(e.code())) {
                throttle.recordFailure(userSubject, sourceSubject, now);
            }
            throw e;
        }
    }

    private Issued replacePassword(UUID sessionId, String current, String next, Instant now) {
        // Setting row first, shared, as in a login: a concurrent shortening waits for this replacement and then
        // also shortens the new session, or it commits first and this replacement reads the shortened value.
        int hours = duration.hoursForShare();
        UUID accountId = jdbc.sql("select account_id from identity_session where id = ?").param(sessionId).query(UUID.class).single();
        AccountRecord account = accounts.findByIdForUpdate(accountId).orElseThrow();
        // The session may have ended while the account row was locked by a concurrent change.
        Integer open = jdbc.sql("select count(*) from identity_session where id = ? and revoked_at is null").param(sessionId).query(Integer.class).single();
        if (open == 0 || !account.active()) {
            throw ApiProblemException.of(401, "auth.session_expired");
        }
        if (account.fromDirectory()) {
            throw ApiProblemException.of(409, "account.directory_managed");
        }
        if (!hasher.matches(current, account.passwordHash())) {
            throw ApiProblemException.of(400, "password.current_incorrect");
        }
        if (account.passwordChangeRequired() && !now.isBefore(account.oneTimeExpiresAt())) {
            throw ApiProblemException.of(401, "auth.one_time_password_expired");
        }
        List<String> violations = PasswordPolicy.violations(next, account.username());
        if (violations.isEmpty() && next.equals(current)) {
            violations = List.of("password.unchanged");
        }
        if (!violations.isEmpty()) {
            throw ApiProblemException.withViolations(400, "password.policy_violation", violations);
        }
        Instant started = jdbc.sql("select started_at from identity_session where id = ?").param(sessionId)
            .query((rs, row) -> Db.instant(rs, "started_at")).single();
        Instant expires = jdbc.sql("select expires_at from identity_session where id = ?").param(sessionId)
            .query((rs, row) -> Db.instant(rs, "expires_at")).single();
        accounts.updatePassword(accountId, hasher.hash(next), null, now);
        jdbc.sql("update identity_session set revoked_at = ?, revoke_reason = 'password.changed' where account_id = ? and revoked_at is null")
            .params(Db.ts(now), accountId).update();
        accounts.audit(account.username(), "password.changed", accountId, account.passwordChangeRequired() ? "forced" : "chosen", now);
        AccountRecord updated = accounts.findById(accountId).orElseThrow();
        // Same start and end as the session it replaces: the change must not extend the fixed period, and the
        // end never exceeds start plus the duration that is current while the setting is held.
        Instant limit = started.plus(Duration.ofHours(hours));
        Instant effectiveEnd = expires.isBefore(limit) ? expires : limit;
        return insertSession(updated, started, effectiveEnd, null, now);
    }

    /** Deletes the sessions that expired more than a week ago, without waiting: a row another transaction holds is left for the next login. */
    private void purgeOld(Instant now) {
        jdbc.sql("""
                delete from identity_session where id in (
                    select id from identity_session where expires_at < ? for update skip locked)
                """).param(Db.ts(now.minus(Duration.ofDays(7)))).update();
    }
}
