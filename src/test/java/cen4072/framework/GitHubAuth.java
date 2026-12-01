package cen4072.framework;

import java.time.Duration;
import java.util.List;

import org.openqa.selenium.By;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.TimeoutException;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.WebDriverWait;

/**
 * Logs in to GitHub through the normal web form, then completes authenticator-app
 * 2FA with a TOTP code. It never tries to get around a CAPTCHA, email device
 * verification, or any other security challenge: those are reported as an outcome
 * so the caller can fall back to a saved session.
 */
public final class GitHubAuth {

    public enum Outcome {
        SUCCESS,
        BAD_CREDENTIALS,
        TOTP_REQUIRED_BUT_NO_SECRET,
        TOTP_REJECTED,
        DEVICE_VERIFICATION_REQUIRED,
        UNEXPECTED_CHALLENGE
    }

    public static final By USERNAME_FIELD = By.id("login_field");
    public static final By PASSWORD_FIELD = By.id("password");
    public static final By SIGN_IN_BUTTON = By.cssSelector("input[name='commit'], button[type='submit']");
    public static final By FLASH_ERROR = By.cssSelector(".flash-error, .js-flash-alert");
    public static final By TOTP_FIELD = By.cssSelector("#app_totp, input[name='app_otp'], input[autocomplete='one-time-code']");

    private GitHubAuth() {
    }

    /** Fills the username/password form and submits it. */
    public static void submitLoginForm(WebDriver driver, String username, String password) {
        driver.get(Config.BASE_URL + "/login");
        WebDriverWait wait = new WebDriverWait(driver, Duration.ofSeconds(20));
        wait.until(d -> d.findElement(USERNAME_FIELD).isDisplayed());
        driver.findElement(USERNAME_FIELD).clear();
        driver.findElement(USERNAME_FIELD).sendKeys(username);
        driver.findElement(PASSWORD_FIELD).clear();
        driver.findElement(PASSWORD_FIELD).sendKeys(password);
        driver.findElement(By.cssSelector("input[name='commit']")).click();
    }

    /** Full login: password, then TOTP if GitHub asks for it. */
    public static Outcome login(WebDriver driver, String username, String password, String totpSecret) {
        submitLoginForm(driver, username, password);
        Outcome afterPassword = waitForPostPasswordState(driver);
        if (afterPassword != null) {
            return afterPassword;
        }
        // GitHub is asking for a second factor.
        if (totpSecret == null) {
            return Outcome.TOTP_REQUIRED_BUT_NO_SECRET;
        }
        return submitTotp(driver, TotpGenerator.currentCodeWithMargin(totpSecret));
    }

    /**
     * Types a TOTP code into the 2FA page and waits for the result.
     * Public so the negative test can submit a deliberately wrong code.
     */
    public static Outcome submitTotp(WebDriver driver, String code) {
        if (!driver.getCurrentUrl().contains("/sessions/two-factor/app")) {
            // The account may default to another method (passkey, SMS); switch to the authenticator app.
            driver.get(Config.BASE_URL + "/sessions/two-factor/app");
        }
        WebDriverWait wait = new WebDriverWait(driver, Duration.ofSeconds(15));
        WebElement field;
        try {
            field = wait.until(d -> {
                List<WebElement> found = d.findElements(TOTP_FIELD);
                return found.isEmpty() || !found.get(0).isDisplayed() ? null : found.get(0);
            });
        } catch (TimeoutException e) {
            return Outcome.UNEXPECTED_CHALLENGE;
        }
        field.sendKeys(code);
        // GitHub usually submits by itself after 6 digits. If it has not, press the Verify button.
        sleep(2500);
        if (driver.getCurrentUrl().contains("/sessions/two-factor")) {
            List<WebElement> buttons = driver.findElements(By.cssSelector("form button[type='submit']"));
            if (!buttons.isEmpty() && buttons.get(0).isDisplayed() && buttons.get(0).isEnabled()) {
                buttons.get(0).click();
            }
        }
        try {
            new WebDriverWait(driver, Duration.ofSeconds(20)).until(d ->
                    isLoggedIn(d) || hasVisibleError(d) || d.getCurrentUrl().contains("verified-device"));
        } catch (TimeoutException e) {
            return Outcome.TOTP_REJECTED;
        }
        if (isLoggedIn(driver)) {
            return Outcome.SUCCESS;
        }
        if (driver.getCurrentUrl().contains("verified-device")) {
            return Outcome.DEVICE_VERIFICATION_REQUIRED;
        }
        return Outcome.TOTP_REJECTED;
    }

    /**
     * After the password is submitted: returns a final outcome, or null when GitHub
     * moved on to the two-factor page.
     */
    private static Outcome waitForPostPasswordState(WebDriver driver) {
        try {
            new WebDriverWait(driver, Duration.ofSeconds(25)).until(d ->
                    isLoggedIn(d) || hasVisibleError(d)
                            || d.getCurrentUrl().contains("/sessions/two-factor")
                            || d.getCurrentUrl().contains("verified-device"));
        } catch (TimeoutException e) {
            return Outcome.UNEXPECTED_CHALLENGE;
        }
        String url = driver.getCurrentUrl();
        if (isLoggedIn(driver)) {
            return Outcome.SUCCESS;
        }
        if (url.contains("verified-device")) {
            return Outcome.DEVICE_VERIFICATION_REQUIRED;
        }
        if (url.contains("/sessions/two-factor")) {
            return null;
        }
        return Outcome.BAD_CREDENTIALS;
    }

    /** GitHub puts the signed-in username in a meta tag on every page; it is empty when logged out. */
    public static String loggedInUser(WebDriver driver) {
        Object value = ((JavascriptExecutor) driver).executeScript(
                "var m = document.querySelector('meta[name=\"user-login\"]'); return m ? m.content : '';");
        return value == null ? "" : value.toString();
    }

    public static boolean isLoggedIn(WebDriver driver) {
        return !loggedInUser(driver).isEmpty();
    }

    public static boolean hasVisibleError(WebDriver driver) {
        for (WebElement e : driver.findElements(FLASH_ERROR)) {
            if (e.isDisplayed() && !e.getText().isBlank()) {
                return true;
            }
        }
        return false;
    }

    public static String visibleErrorText(WebDriver driver) {
        for (WebElement e : driver.findElements(FLASH_ERROR)) {
            if (e.isDisplayed() && !e.getText().isBlank()) {
                return e.getText().trim();
            }
        }
        return "";
    }

    private static void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
