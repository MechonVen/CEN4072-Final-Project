package cen4072.framework;

import java.time.Duration;
import java.util.List;
import java.util.Map;

import org.openqa.selenium.WebDriver;
import org.openqa.selenium.support.ui.WebDriverWait;

/**
 * Fallback when GitHub will not accept an automated login (CAPTCHA, emailed device
 * code, passkey only). Opens a visible Chrome window on the GitHub login page; a
 * PERSON completes the login, including any security challenge. Once signed in, the
 * cookies are saved to .auth/github-session.json and the test suite reuses them.
 *
 * Run:  mvn test-compile exec:java -Dexec.mainClass=cen4072.framework.ManualSessionSaver
 */
public final class ManualSessionSaver {

    private ManualSessionSaver() {
    }

    public static void main(String[] args) throws Exception {
        WebDriver driver = DriverFactory.newChrome(false);
        try {
            driver.get(Config.BASE_URL + "/login");
            System.out.println("Log in to the TEST account in the Chrome window (you have 5 minutes)...");
            new WebDriverWait(driver, Duration.ofMinutes(5), Duration.ofSeconds(2))
                    .until(GitHubAuth::isLoggedIn);
            List<Map<String, Object>> cookies = SessionStore.capture(driver);
            SessionStore.save(cookies, Config.sessionFile());
            System.out.println("Saved session for " + GitHubAuth.loggedInUser(driver)
                    + " to " + Config.sessionFile() + " (gitignored, do not share).");
        } finally {
            driver.quit();
        }
    }
}
