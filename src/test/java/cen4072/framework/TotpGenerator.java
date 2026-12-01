package cen4072.framework;

import dev.samstevens.totp.code.CodeGenerator;
import dev.samstevens.totp.code.DefaultCodeGenerator;
import dev.samstevens.totp.code.HashingAlgorithm;
import dev.samstevens.totp.exceptions.CodeGenerationException;

/**
 * Generates 6-digit TOTP codes (RFC 6238, SHA-1, 30 second period), the same
 * codes an authenticator app shows for the test account.
 * Uses the dev.samstevens.totp library.
 */
public final class TotpGenerator {

    public static final int PERIOD_SECONDS = 30;
    public static final int DIGITS = 6;

    private TotpGenerator() {
    }

    /** Code for the current 30 second window. */
    public static String currentCode(String base32Secret) {
        return codeAt(base32Secret, System.currentTimeMillis() / 1000L, DIGITS);
    }

    /** Current code, after waiting out the last few seconds of a window if needed. */
    public static String currentCodeWithMargin(String base32Secret) {
        waitIfWindowEndingSoon(5);
        return currentCode(base32Secret);
    }

    /** Code for a specific Unix time (seconds). Used by the unit tests. */
    public static String codeAt(String base32Secret, long epochSeconds, int digits) {
        if (base32Secret == null || base32Secret.isBlank()) {
            throw new IllegalArgumentException("TOTP secret is missing");
        }
        String secret = normalize(base32Secret);
        if (!secret.matches("[A-Z2-7]+=*")) {
            throw new IllegalArgumentException("TOTP secret is not valid base32");
        }
        CodeGenerator generator = new DefaultCodeGenerator(HashingAlgorithm.SHA1, digits);
        try {
            return generator.generate(secret, epochSeconds / PERIOD_SECONDS);
        } catch (CodeGenerationException e) {
            // Do not include the secret in the message.
            throw new IllegalStateException("Could not generate TOTP code", e);
        }
    }

    /** Seconds left before the current code expires. */
    public static long secondsRemaining() {
        long now = System.currentTimeMillis() / 1000L;
        return PERIOD_SECONDS - (now % PERIOD_SECONDS);
    }

    /**
     * If the current code is about to expire, wait for the next window so the
     * code does not expire between typing it and GitHub checking it.
     */
    public static void waitIfWindowEndingSoon(int minimumSeconds) {
        long remaining = secondsRemaining();
        if (remaining < minimumSeconds) {
            try {
                Thread.sleep((remaining + 1) * 1000L);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }

    /** GitHub shows the setup key in groups with spaces; strip them and uppercase. */
    static String normalize(String secret) {
        return secret.replaceAll("[\\s-]", "").toUpperCase();
    }
}
