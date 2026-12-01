package cen4072.framework;

import java.io.IOException;
import java.util.List;
import java.util.Map;

import org.openqa.selenium.WebDriver;
import org.testng.SkipException;

/**
 * Gets ONE logged-in GitHub session for the whole suite, the first time a test
 * needs it, and shares its cookies with every parallel browser.
 *
 * Why only once: a TOTP code is meant to be used once, so four threads logging in
 * at the same moment with the same code would fail. Logging in once also keeps the
 * number of logins GitHub sees low.
 *
 * Order tried:
 *   1. Saved session file (.auth/github-session.json) if it is still valid.
 *   2. Fresh login with GITHUB_USERNAME / GITHUB_PASSWORD / GITHUB_TOTP_SECRET.
 *   3. Otherwise authenticated tests are SKIPPED with the reason (never faked as passed).
 */
public final class AuthSession {

    private static boolean attempted = false;
    private static List<Map<String, Object>> cookies = null;
    private static String unavailableReason = null;

    private AuthSession() {
    }

    public static synchronized List<Map<String, Object>> getCookies() {
        if (!attempted) {
            attempted = true;
            establish();
        }
        return cookies;
    }

    public static synchronized String unavailableReason() {
        return unavailableReason;
    }

    /** Logs the given browser in by loading the shared cookies, or skips the test. */
    public static void loginOrSkip(WebDriver driver) {
        List<Map<String, Object>> shared = getCookies();
        if (shared == null) {
            throw new SkipException("No authenticated GitHub session: " + unavailableReason());
        }
        if (!SessionStore.apply(driver, shared)) {
            throw new SkipException("Saved GitHub session was rejected after loading cookies");
        }
    }

    private static void establish() {
        WebDriver driver = null;
        try {
            driver = DriverFactory.newChrome();

            // 1. Reuse a saved session.
            List<Map<String, Object>> saved = SessionStore.read(Config.sessionFile());
            if (saved != null && SessionStore.apply(driver, saved)) {
                if (Config.expectedLogin() == null
                        || GitHubAuth.loggedInUser(driver).equalsIgnoreCase(Config.expectedLogin())) {
                    cookies = SessionStore.capture(driver);
                    System.out.println("[AuthSession] Reused saved GitHub session.");
                    return;
                }
            }

            // 2. Fresh login.
            if (!Config.hasLoginCredentials()) {
                unavailableReason = "GITHUB_USERNAME / GITHUB_PASSWORD are not set and no valid saved session exists";
                return;
            }
            driver.manage().deleteAllCookies();
            GitHubAuth.Outcome outcome = GitHubAuth.login(
                    driver, Config.username(), Config.password(), Config.totpSecret());
            System.out.println("[AuthSession] Fresh login outcome: " + outcome);
            if (outcome == GitHubAuth.Outcome.SUCCESS) {
                cookies = SessionStore.capture(driver);
                SessionStore.save(cookies, Config.sessionFile());
            } else {
                unavailableReason = "login outcome " + outcome + explain(outcome);
            }
        } catch (IOException | RuntimeException e) {
            unavailableReason = "session setup failed: " + e.getClass().getSimpleName();
        } finally {
            if (driver != null) {
                driver.quit();
            }
        }
    }

    private static String explain(GitHubAuth.Outcome outcome) {
        switch (outcome) {
            case DEVICE_VERIFICATION_REQUIRED:
                return " (GitHub emailed a device code. Not automated on purpose; run ManualSessionSaver once.)";
            case UNEXPECTED_CHALLENGE:
                return " (CAPTCHA or other challenge. Not bypassed; run ManualSessionSaver once.)";
            case TOTP_REQUIRED_BUT_NO_SECRET:
                return " (set GITHUB_TOTP_SECRET)";
            default:
                return "";
        }
    }
}
