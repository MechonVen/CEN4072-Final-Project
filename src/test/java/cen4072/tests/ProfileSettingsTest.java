package cen4072.tests;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertTrue;
import static org.testng.Assert.fail;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import org.openqa.selenium.By;
import org.openqa.selenium.StaleElementReferenceException;
import org.openqa.selenium.TimeoutException;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;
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
    // The Name input: the long-standing id/name, an aria-label or autocomplete of "name", or the input tied to a "Name" label.
    private static final By NAME_FIELD = By.xpath(
            "//input[@id='user_profile_name' or @name='user[profile_name]' or @name='profile_name'"
                    + " or translate(@aria-label,'NAME','name')='name' or @autocomplete='name']"
                    + " | //input[@id=//label[normalize-space(.)='Name']/@for]");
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

        // Checked first, without waiting: a bounce to the login page fails in a second with a clear message
        // instead of timing out later while looking for a field that is not on that page.
        assertTrue(driver().getCurrentUrl().contains("/settings/profile"), "url was: " + driver().getCurrentUrl());
        assertFalse(GitHubAuth.loggedInUser(driver()).isEmpty(), "no signed-in user on the page");

        WebElement name = null;
        try {
            WebDriverWait wait = new WebDriverWait(driver(), Duration.ofSeconds(10));
            wait.ignoring(StaleElementReferenceException.class);
            name = wait.until(d -> {
                for (WebElement e : d.findElements(NAME_FIELD)) {
                    if (e.isDisplayed()) {
                        return e;
                    }
                }
                return null;
            });
        } catch (TimeoutException notFound) {
            // Say what IS on the page, so the failure message shows which locator to use.
            StringBuilder inputs = new StringBuilder();
            try {
                int shown = 0;
                for (WebElement e : driver().findElements(By.tagName("input"))) {
                    if (shown++ == 12) {
                        break;
                    }
                    inputs.append("[id=").append(e.getAttribute("id"))
                            .append(", name=").append(e.getAttribute("name"))
                            .append(", aria-label=").append(e.getAttribute("aria-label")).append("] ");
                }
            } catch (RuntimeException ignored) {
                // the list is only extra detail for the failure message
            }
            fail("No Name field found on " + driver().getCurrentUrl() + " (title: " + driver().getTitle()
                    + "). Inputs on the page: " + inputs);
        }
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
