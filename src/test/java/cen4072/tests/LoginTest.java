package cen4072.tests;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertTrue;

import org.openqa.selenium.By;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.WebElement;
import org.testng.annotations.Test;

import cen4072.framework.BaseTest;
import cen4072.framework.GitHubAuth;

// first class (Colin): github sign in, with TOTP 2fa
public class LoginTest extends BaseTest {
    // fake username so the negative tests never hit a real account
    private static final String Fake_user = "cen4072-nonexistent-user-zz91";

    @Test(description = "positive: login page shows username, password and sign in")
    public void loginPageShowsRequiredFields() {
        open("/login");
        WebElement username = waitFor(GitHubAuth.USERNAME_FIELD);
        WebElement password = driver().findElement(GitHubAuth.PASSWORD_FIELD);
        WebElement signIn = driver().findElement(By.cssSelector("input[name='commit']"));
        assertTrue(username.isDisplayed() && username.isEnabled(), "username field usable");
        assertEquals(password.getAttribute("type"), "password", "password field hides input");
        assertTrue(signIn.isDisplayed(), "sign in button visible");
        assertTrue(driver().getTitle().contains("Sign in to GitHub"));
    }

    @Test(description = "negative: wrong username/password shows an error and doesnt log in")
    public void invalidCredentialsShowError() {
        GitHubAuth.submitLoginForm(driver(), Fake_user, "wrong-password12");
        webWait().until(d -> GitHubAuth.hasVisibleError(d));
        assertTrue(GitHubAuth.visibleErrorText(driver()).contains("Incorrect username or password"),
                "should show the wrong login message");
        assertFalse(GitHubAuth.isLoggedIn(driver()), "should not be logged in");
    }

    @Test(description = "boundary: empty form gets blocked by required field check")
    public void emptyFormIsNotSubmitted() {
        open("/login");
        waitFor(GitHubAuth.USERNAME_FIELD);
        driver().findElement(By.cssSelector("input[name='commit']")).click();

        // ask the browser if the empty username box passes its required check
        Boolean usernameValid = (Boolean) ((JavascriptExecutor) driver())
                .executeScript("return document.getElementById('login_field').checkValidity();");
        assertFalse(usernameValid, "empty username should fail");
        assertTrue(driver().getCurrentUrl().endsWith("/login"), "browser should stay on /login");
        assertFalse(GitHubAuth.isLoggedIn(driver()));
    }
}
