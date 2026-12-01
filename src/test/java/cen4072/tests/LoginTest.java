package cen4072.tests;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertTrue;

import org.openqa.selenium.By;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.testng.SkipException;
import org.testng.annotations.Test;

import cen4072.framework.AuthSession;
import cen4072.framework.BaseTest;
import cen4072.framework.Config;
import cen4072.framework.GitHubAuth;

/** Class 1 (Colin): GitHub sign-in, including TOTP two-factor authentication. */
public class LoginTest extends BaseTest {

    /** A username that does not exist, so the negative tests never touch a real account. */
    private static final String FAKE_USER = "cen4072-nonexistent-user-zz91";

    @Test(description = "Positive: login page shows username, password and Sign in")
    public void loginPageShowsRequiredFields() {
        open("/login");
        WebElement username = waitFor(GitHubAuth.USERNAME_FIELD);
        WebElement password = driver().findElement(GitHubAuth.PASSWORD_FIELD);
        WebElement signIn = driver().findElement(By.cssSelector("input[name='commit']"));

        assertTrue(username.isDisplayed() && username.isEnabled(), "username field usable");
        assertEquals(password.getAttribute("type"), "password", "password field must mask input");
        assertTrue(signIn.isDisplayed(), "Sign in button visible");
        assertTrue(driver().getTitle().contains("Sign in to GitHub"));
    }

    @Test(description = "Negative: wrong username/password shows an error and does not log in")
    public void invalidCredentialsShowError() {
        GitHubAuth.submitLoginForm(driver(), FAKE_USER, "wrong-password-123");
        webWait().until(d -> GitHubAuth.hasVisibleError(d));

        assertTrue(GitHubAuth.visibleErrorText(driver()).contains("Incorrect username or password"),
                "expected the incorrect-credentials message");
        assertFalse(GitHubAuth.isLoggedIn(driver()), "must not be logged in");
    }

    @Test(description = "Boundary: an empty form is blocked by required-field validation")
    public void emptyFormIsNotSubmitted() {
        open("/login");
        waitFor(GitHubAuth.USERNAME_FIELD);
        driver().findElement(By.cssSelector("input[name='commit']")).click();

        Boolean usernameValid = (Boolean) ((JavascriptExecutor) driver())
                .executeScript("return document.getElementById('login_field').checkValidity();");
        assertFalse(usernameValid, "empty username should fail HTML5 validation");
        assertTrue(driver().getCurrentUrl().endsWith("/login"), "browser should stay on /login");
        assertFalse(GitHubAuth.isLoggedIn(driver()));
    }

    @Test(description = "Negative: a logged-out user opening Settings is sent to the login page")
    public void protectedPageRedirectsToLogin() {
        open("/settings/profile");
        webWait().until(ExpectedConditions.urlContains("/login"));

        assertTrue(driver().getCurrentUrl().contains("return_to="), "login should remember the return page");
        assertTrue(driver().getCurrentUrl().contains("settings"), "return_to should point back to settings");
        assertFalse(GitHubAuth.isLoggedIn(driver()));
    }

    @Test(description = "Positive: password + TOTP login (or saved session) signs in as the test account")
    public void authenticatedSessionMatchesTestAccount() {
        loginOrSkip();
        open("/settings/profile");
        webWait().until(d -> d.getCurrentUrl().contains("/settings/profile"));

        assertTrue(GitHubAuth.isLoggedIn(driver()), "should be signed in");
        if (Config.expectedLogin() != null) {
            assertEquals(GitHubAuth.loggedInUser(driver()).toLowerCase(), Config.expectedLogin().toLowerCase());
        }
    }

    @Test(description = "Negative: correct password but wrong 6-digit TOTP code is rejected")
    public void invalidTotpCodeIsRejected() {
        if (!Config.hasLoginCredentials() || Config.totpSecret() == null) {
            throw new SkipException("Needs GITHUB_USERNAME, GITHUB_PASSWORD and GITHUB_TOTP_SECRET");
        }
        // Make sure the shared session exists first, so this extra login does not race it.
        AuthSession.getCookies();

        GitHubAuth.submitLoginForm(driver(), Config.username(), Config.password());
        webWait().until(d -> d.getCurrentUrl().contains("/sessions/") || GitHubAuth.hasVisibleError(d));
        if (!driver().getCurrentUrl().contains("/sessions/two-factor")) {
            throw new SkipException("GitHub did not show the 2FA page (" + driver().getCurrentUrl()
                    .replaceAll("\\?.*", "") + ")");
        }
        GitHubAuth.Outcome outcome = GitHubAuth.submitTotp(driver(), "000000");

        assertEquals(outcome, GitHubAuth.Outcome.TOTP_REJECTED);
        assertFalse(GitHubAuth.isLoggedIn(driver()));
    }
}
