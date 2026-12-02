package cen4072.framework;

import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * Reads all settings from environment variables.
 * Credentials and the TOTP secret are NEVER hardcoded, printed, or written to disk.
 *
 * Environment variables:
 *   GITHUB_USERNAME     - test account username or email (needed for a fresh login)
 *   GITHUB_PASSWORD     - test account password (needed for a fresh login)
 *   GITHUB_TOTP_SECRET  - base32 setup key of the test account's authenticator app 2FA
 *   GITHUB_TEST_REPO    - optional "owner/name" repo the test account can write to
 *   GITHUB_SESSION_FILE - optional path for the saved session cookies (default .auth/github-session.json)
 *   HEADLESS            - "true" to hide the browsers (default false, so the demo shows them)
 *   DEMO_PAUSE_MS       - pause before/after each click, typing and page load (default 500, 0 = off)
 *   DEMO_TEST_PAUSE_MS  - pause between tests, before each browser closes (default 1000, 0 = off)
 */
public final class Config {

    private Config() {
    }

    public static final String BASE_URL = "https://github.com";

    public static String username() {
        return env("GITHUB_USERNAME");
    }

    public static String password() {
        return env("GITHUB_PASSWORD");
    }

    public static String totpSecret() {
        return env("GITHUB_TOTP_SECRET");
    }

    public static String testRepo() {
        return env("GITHUB_TEST_REPO");
    }

    /**
     * The GitHub username to expect once logged in, or null if GITHUB_USERNAME is an
     * email address (GitHub accepts either in the login field, but pages show the username).
     */
    public static String expectedLogin() {
        String user = username();
        return user == null || user.contains("@") ? null : user;
    }

    public static boolean hasLoginCredentials() {
        return username() != null && password() != null;
    }

    /** pause before/after each click, typing and page load, for the demo (default 500 ms) */
    public static long demoPauseMs() {
        return millis("DEMO_PAUSE_MS", 500);
    }

    /** pause between tests, before each browser closes (default 1000 ms) */
    public static long demoTestPauseMs() {
        return millis("DEMO_TEST_PAUSE_MS", 1000);
    }

    private static long millis(String name, long fallback) {
        String value = env(name);
        if (value == null) {
            return fallback;
        }
        try {
            return Long.parseLong(value.trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    public static boolean headless() {
        String value = env("HEADLESS");
        return value != null && value.equalsIgnoreCase("true");
    }

    public static Path sessionFile() {
        String value = env("GITHUB_SESSION_FILE");
        return value != null ? Paths.get(value) : Paths.get(".auth", "github-session.json");
    }

    /** Returns the trimmed value, or null when the variable is missing or blank. */
    private static String env(String name) {
        String value = System.getenv(name);
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
}
