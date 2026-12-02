package cen4072.tests;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertTrue;

import org.openqa.selenium.By;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.testng.annotations.Test;

import cen4072.framework.BaseTest;
import cen4072.framework.Config;

/** Class 7 (Jeremias): GitHub star, watch, and fork - counts, login redirects, and the star toggle. */
public class StarWatchForkTest extends BaseTest {

    private static final String REPO = "/octocat/Hello-World";

    // Star control in the repo header. Logged out it is a link to /login; logged in it is the toggle.
    private static final By STAR_CONTROL = By.cssSelector(
            "[data-testid='star-button'], [data-testid='unstar-button'],"
            + " button[aria-label^='Star this repository'], button[aria-label^='Unstar this repository']");
    // The "4.1k stars" figure in the About sidebar: <strong>4.1k</strong> stars
    private static final By STAR_COUNT = By.xpath("//strong[normalize-space(following-sibling::text()[1])='stars']");
    private static final By WATCH_CONTROL = By.xpath(
            "//*[(self::button or self::summary) and (starts-with(@data-testid,'notifications')"
            + " or contains(normalize-space(.),'Watch') or contains(normalize-space(.),'Unwatch'))]");
    private static final By WATCH_OPTION_MENTIONS = By.xpath("//*[contains(normalize-space(text()),'Participating')]");
    private static final By WATCH_OPTION_ALL = By.xpath("//*[contains(normalize-space(text()),'All Activity')]");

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

    /** True when the star control's markup says the repo is starred (filled star icon, "Unstar", or "Starred"). */
    private static boolean looksStarred(WebElement control) {
        String html = control.getAttribute("outerHTML");
        return html != null && (html.contains("octicon-star-fill")
                || html.toLowerCase().contains("unstar") || html.contains("Starred"));
    }

    private void waitForStarState(boolean expected) {
        webWait().until(d -> {
            for (WebElement e : d.findElements(STAR_CONTROL)) {
                if (e.isDisplayed()) {
                    return looksStarred(e) == expected ? Boolean.TRUE : null;
                }
            }
            return null;
        });
    }

    @Test(description = "Positive: a public repo shows a star count")
    public void starCountShownOnPublicRepo() {
        open(REPO);
        String count = webWait().until(d -> {
            for (WebElement e : d.findElements(STAR_COUNT)) {
                String text = e.getText().trim();
                if (e.isDisplayed() && text.chars().anyMatch(Character::isDigit)) {
                    return text;
                }
            }
            return null;
        });

        assertTrue(count.chars().anyMatch(Character::isDigit), "star count was: " + count);
    }

    @Test(description = "Negative: a logged-out user who clicks Star is sent to the login page")
    public void loggedOutStarRedirectsToLogin() {
        open(REPO);
        firstVisible(STAR_CONTROL).click();
        webWait().until(ExpectedConditions.urlContains("/login"));

        assertTrue(driver().getCurrentUrl().contains("return_to="));
        assertTrue(driver().getTitle().contains("Sign in"));
    }

    @Test(description = "Positive (authenticated): starring then unstarring a repo toggles the star state")
    public void loggedInUserCanStarAndUnstar() {
        loginOrSkip();
        // Prefer the team's own test repo so no third-party repo gets starred; fall back to a public one.
        String repo = Config.testRepo() != null ? "/" + Config.testRepo() : REPO;
        open(repo);

        WebElement control = firstVisible(STAR_CONTROL);
        if (looksStarred(control)) {
            // Left over from an earlier run: reset to "not starred" first.
            control.click();
            waitForStarState(false);
        }

        boolean starred = false;
        try {
            firstVisible(STAR_CONTROL).click();
            waitForStarState(true);
            starred = true;
            assertTrue(looksStarred(firstVisible(STAR_CONTROL)), "repo should show as starred");

            firstVisible(STAR_CONTROL).click();
            waitForStarState(false);
            starred = false;
            assertEquals(looksStarred(firstVisible(STAR_CONTROL)), false, "repo should show as not starred");
        } finally {
            if (starred) {
                // Always put the test account back the way it was, even when an assertion failed.
                try {
                    firstVisible(STAR_CONTROL).click();
                    waitForStarState(false);
                } catch (RuntimeException ignored) {
                    // best effort cleanup
                }
            }
        }
    }

    @Test(description = "Positive (authenticated): the Watch menu lists its notification options")
    public void watchMenuShowsOptions() {
        loginOrSkip();
        open(REPO);
        firstVisible(WATCH_CONTROL).click();

        assertTrue(firstVisible(WATCH_OPTION_MENTIONS).isDisplayed());
        assertTrue(firstVisible(WATCH_OPTION_ALL).isDisplayed());
    }

    @Test(description = "Negative: a logged-out user cannot open the fork page")
    public void forkRequiresLogin() {
        open(REPO + "/fork");
        webWait().until(ExpectedConditions.urlContains("/login"));

        assertTrue(driver().getCurrentUrl().contains("return_to="));
        assertTrue(driver().getTitle().contains("Sign in"));
    }
}
