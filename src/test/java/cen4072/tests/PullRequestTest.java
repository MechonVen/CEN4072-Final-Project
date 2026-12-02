package cen4072.tests;

import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.openqa.selenium.By;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.testng.annotations.Test;

import cen4072.framework.BaseTest;

/** Class 6 (Jeremias): GitHub Pull Requests - listing, filtering, opening, diff tab, and access control. */
public class PullRequestTest extends BaseTest {

    private static final String REPO = "/octocat/Hello-World";
    private static final Pattern PR_URL = Pattern.compile(".*" + REPO + "/pull/(\\d+)$");
    private static final By PR_LINKS = By.cssSelector("a[href*='" + REPO + "/pull/']");
    // The Open / Closed / Merged badge at the top of a pull request page (data-status is pullOpened, pullClosed, pullMerged).
    private static final By STATE_LABEL = By.cssSelector("[data-component='StateLabel']");
    // One block per changed file on the "Files changed" tab.
    private static final By DIFF_ENTRY = By.cssSelector("[data-tagsearch-path], copilot-diff-entry, [id^='diff-']");

    /** Links to individual pull requests on the current page (not /files or #comment links), read inside a wait. */
    private List<String> prHrefs() {
        return webWait().until(d -> {
            List<String> hrefs = new ArrayList<>();
            for (WebElement e : d.findElements(PR_LINKS)) {
                String href = e.getAttribute("href");
                if (href != null && PR_URL.matcher(href).matches() && !hrefs.contains(href)) {
                    hrefs.add(href);
                }
            }
            return hrefs.isEmpty() ? null : hrefs;
        });
    }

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

    @Test(description = "Positive: the pull request list of a public repo shows pull requests")
    public void pullRequestListShowsPullRequests() {
        open(REPO + "/pulls");
        List<String> hrefs = prHrefs();

        assertTrue(hrefs.size() > 0);
        assertTrue(hrefs.get(0).contains(REPO + "/pull/"), "first link was: " + hrefs.get(0));
    }

    @Test(description = "Positive: filtering with is:closed lists pull requests that are not open")
    public void closedFilterListsClosedPullRequests() {
        open(REPO + "/pulls?q=is%3Apr+is%3Aclosed");
        driver().get(prHrefs().get(0));
        WebElement label = firstVisible(STATE_LABEL);
        String status = label.getAttribute("data-status");

        // A closed list holds pull requests that are "Closed" or "Merged", never "Open".
        assertFalse("pullOpened".equals(status), "data-status was: " + status);
        assertFalse(label.getText().trim().equalsIgnoreCase("Open"), "state was: " + label.getText());
    }

    @Test(description = "Positive: opening a pull request shows its number in the page title and URL")
    public void openingPullRequestShowsMatchingNumber() {
        open(REPO + "/pulls");
        String href = prHrefs().get(0);
        Matcher m = PR_URL.matcher(href);
        assertTrue(m.matches(), "unexpected link: " + href);
        String number = m.group(1);

        driver().get(href);
        webWait().until(ExpectedConditions.titleContains("Pull Request #" + number));

        assertTrue(driver().getCurrentUrl().endsWith("/pull/" + number));
        assertTrue(driver().getTitle().contains(REPO.substring(1)), "title was: " + driver().getTitle());
    }

    @Test(description = "Positive: the Files changed tab of a pull request shows at least one changed file")
    public void filesChangedTabShowsDiff() {
        open(REPO + "/pulls");
        String href = prHrefs().get(0);
        driver().get(href + "/files");
        webWait().until(ExpectedConditions.urlContains("/files"));
        webWait().until(d -> d.findElements(DIFF_ENTRY).isEmpty() ? null : Boolean.TRUE);

        assertTrue(driver().getCurrentUrl().contains("/pull/"));
        assertTrue(driver().findElements(DIFF_ENTRY).size() > 0);
    }

    @Test(description = "Negative/boundary: a pull request number far past the last one shows a 404")
    public void nonexistentPullRequestShows404() {
        open(REPO + "/pull/999999999");

        assertTrue(isNotFoundPage(), "title was: " + driver().getTitle());
    }

    @Test(description = "Negative: a logged-out user cannot start a new pull request")
    public void newPullRequestRequiresLogin() {
        open(REPO + "/pull/new/master");
        webWait().until(ExpectedConditions.urlContains("/login"));

        assertTrue(driver().getCurrentUrl().contains("return_to="));
        assertTrue(driver().getTitle().contains("Sign in"));
    }
}
