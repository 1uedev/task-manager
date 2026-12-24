package taskmanager.identity.account;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * Stands in for the account repository in a test that needs a second change to complete between two steps of a directory sign
 * in: right after the lookup of an account by the identifier of its directory entry, the first call after {@link #arm()} waits
 * until {@link Pause#proceed()} is called. It returns what the real lookup returned and changes nothing else (TASK-050).
 */
public class PausableAccountRepository extends AccountRepository {
    /** One armed pause: the caller of the lookup waits at {@link #reached} until {@link #proceed} is released. */
    public static final class Pause {
        private final CountDownLatch reached = new CountDownLatch(1);
        private final CountDownLatch release = new CountDownLatch(1);

        public boolean awaitReached(long seconds) throws InterruptedException {
            return reached.await(seconds, TimeUnit.SECONDS);
        }

        public void proceed() {
            release.countDown();
        }
    }

    private static final AtomicReference<Pause> ARMED = new AtomicReference<>();

    private static final Deque<RuntimeException> SCRIPT = new ArrayDeque<>();

    /**
     * A script of the next lookups by directory identifier, one entry per lookup, that is one per attempt of a directory login: an
     * entry is thrown instead of the lookup, a null entry lets the real lookup run (TASK-173, the second attempt of a first login
     * over HTTP). {@link #clearScript()} ends it; an empty script changes nothing.
     */
    public static void script(RuntimeException... steps) {
        synchronized (SCRIPT) {
            SCRIPT.clear();
            for (RuntimeException step : steps) {
                SCRIPT.add(step == null ? NONE : step);
            }
        }
    }

    public static void clearScript() {
        synchronized (SCRIPT) {
            SCRIPT.clear();
        }
    }

    private static final RuntimeException NONE = new RuntimeException("no failure");

    public PausableAccountRepository(JdbcClient jdbc) {
        super(jdbc);
    }

    public static Pause arm() {
        Pause pause = new Pause();
        ARMED.set(pause);
        return pause;
    }

    @Override
    public Optional<AccountRecord> findByExternalId(String externalId) {
        RuntimeException scripted;
        synchronized (SCRIPT) {
            scripted = SCRIPT.poll();
        }
        if (scripted != null && scripted != NONE) {
            throw scripted;
        }
        Optional<AccountRecord> found = super.findByExternalId(externalId);
        Pause pause = found.isPresent() ? ARMED.getAndSet(null) : null;
        if (pause != null) {
            pause.reached.countDown();
            try {
                pause.release.await(30, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        return found;
    }
}
