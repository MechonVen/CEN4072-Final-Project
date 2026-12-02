package cen4072.tests;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.openqa.selenium.By;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.testng.annotations.Test;

import cen4072.framework.BaseTest;
import cen4072.framework.Config;
import cen4072.framework.GitHubAuth;

/** Class 8 (Jeremias): GitHub profiles and settings - public profile, 404s, access control, and a bio boundary. */
public class ProfileSettingsTest extends BaseTest {

    private static final String PUBLIC_USER = "octocat";
    // GitHub limits the profile bio to 160 characters.
    private static final int BIO_LIMIT = 160;

    private static final By NICKNAME = By.cssSelector("span.p-nickname, [itemprop='additionalName']");
    private static final By NAME_FIELD = By.cssSelector("#user_profile_name, input[name='user[profile_name]']");
    private static final By BIO_FIELD = By.cssSelector("#user_profile_bio, textarea[name='user[profile_bio]']");

    private WebElement firstVisible(By locator) {
        return webWait().until(d -> {
            for (WebElement e : d.findElements(locator)) {
                if (e.isDisplayed()) {
                    return e;
                }
            }
            return null;
        });
    }

    @Test(description = "Positive: a public profile shows the username in the page and the title")
    public void publicProfileShowsUsername() {
        open("/" + PUBLIC_USER);
        String nickname = firstVisible(NICKNAME).getText().trim();

        assertEquals(nickname.toLowerCase(), PUBLIC_USER);
        assertTrue(driver().getTitle().toLowerCase().contains(PUBLIC_USER), "title was: " + driver().getTitle());
    }

    @Test(description = "Positive: the Repositories tab of a profile lists the user's repositories")
    public void repositoriesTabListsRepositories() {
        open("/" + PUBLIC_USER + "?tab=repositories");
        List<String> repoLinks = webWait().until(d -> {
            List<String> found = new ArrayList<>();
            for (WebElement e : d.findElements(By.cssSelector("a[href^='/" + PUBLIC_USER + "/']"))) {
                String href = e.getAttribute("href");
                if (href != null && href.matches(".*/" + PUBLIC_USER + "/[A-Za-z0-9._-]+$")) {
                    found.add(href);
                }
            }
            return found.isEmpty() ? null : found;
        });

        assertTrue(repoLinks.contains(Config.BASE_URL + "/" + PUBLIC_USER + "/Hello-World"),
                "repo links were: " + repoLinks);
    }

    @Test(description = "Negative: a username that cannot exist shows a 404")
    public void nonexistentUserShows404() {
        // Two hyphens in a row are not allowed in GitHub usernames, so this account can never exist.
        open("/no--such--user--cen4072");

        assertTrue(isNotFoundPage(), "title was: " + driver().getTitle());
    }

    @Test(description = "Negative: a logged-out user cannot open the profile settings")
    public void settingsRequiresLoginWhenLoggedOut() {
        open("/settings/profile");
        webWait().until(ExpectedConditions.urlContains("/login"));

        assertTrue(driver().getCurrentUrl().contains("return_to="));
        assertTrue(driver().getTitle().contains("Sign in"));
    }

    @Test(description = "Positive (authenticated): the profile settings page shows an editable Name field")
    public void loggedInSettingsShowsNameField() {
        loginOrSkip();
        open("/settings/profile");
        WebElement name = firstVisible(NAME_FIELD);

        assertTrue(driver().getCurrentUrl().contains("/settings/profile"), "url was: " + driver().getCurrentUrl());
        assertFalse(GitHubAuth.loggedInUser(driver()).isEmpty(), "no signed-in user on the page");
        assertTrue(name.isEnabled());
    }

    @Test(description = "Boundary (authenticated): the bio field keeps at most 160 characters; nothing is saved")
    public void bioLongerThanLimitIsCutOff() {
        loginOrSkip();
        open("/settings/profile");
        WebElement bio = firstVisible(BIO_FIELD);
        bio.clear();
        bio.sendKeys("x".repeat(BIO_LIMIT + 40));
        String entered = bio.getAttribute("value");

        // The form is never submitted, so the test account's real bio is not changed.
        assertEquals(entered.length(), BIO_LIMIT, "bio field accepted " + entered.length() + " characters");
    }
}
