package taskmanager.operations.internal;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import org.springframework.stereotype.Component;

/**
 * The key of the monitoring endpoint (TASK-133, DEC-163, rule 2). It is bound to no account: the installation reads it from the
 * environment, and whoever holds it may read the status document and nothing else. Only its SHA-256 is kept in memory and
 * the comparison takes the same time for every value of the same length, so a wrong key tells nothing about the right one.
 */
@Component
public class MonitoringKey {
    private static final String SCHEME = "bearer ";
    private final byte[] digest;

    MonitoringKey(OperationsProperties properties) {
        this.digest = properties.monitoringKey().isEmpty() ? null : sha256(properties.monitoringKey());
    }

    /** Whether the installation has a key at all; without one the endpoint is off. */
    public boolean configured() {
        return digest != null;
    }

    /** Whether the value of an {@code Authorization} header is {@code Bearer} and the key; false without a key. */
    public boolean accepts(String authorization) {
        if (digest == null || authorization == null || authorization.length() <= SCHEME.length()
                || !authorization.regionMatches(true, 0, SCHEME, 0, SCHEME.length())) {
            return false;
        }
        return MessageDigest.isEqual(digest, sha256(authorization.substring(SCHEME.length()).trim()));
    }

    private static byte[] sha256(String value) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException unavailable) {
            throw new IllegalStateException(unavailable);
        }
    }
}
