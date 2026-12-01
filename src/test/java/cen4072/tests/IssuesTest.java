package cen4072.tests;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertTrue;

import java.util.List;

import org.openqa.selenium.By;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.testng.SkipException;
import org.testng.annotations.Test;

import cen4072.framework.BaseTest;
import cen4072.framework.Config;

/** Class 4 (Colin): GitHub Issues - listing, filtering, opening, and access control. */
public class IssuesTest extends BaseTest {

    private static final String PUBLIC_REPO = "/octocat/Hello-World";
    private static final By ISSUE_LINKS = By.cssSelector("[data-testid='issue-listitem-title-link']");

    private List<String> issueHrefs() {
        return webWait().until(d -> {
            List<String> hrefs = new java.util.ArrayList<>();
            for (WebElement e : d.findElements(ISSUE_LINKS)) {
                hrefs.add(e.getAttribute("href"));
            }
            return hrefs.isEmpty() ? null : hrefs;
        });
    }

    @Test(description = "Positive: the issue list of a public repo shows issues")
    public void issueListShowsIssues() {
        open(PUBLIC_REPO + "/issues");
        List<String> hrefs = issueHrefs();

        assertTrue(hrefs.size() > 0);
        assertTrue(hrefs.get(0).contains("/octocat/Hello-World/issues/"));
    }

    @Test(description = "Positive: filtering with is:closed lists issues that are not open")
    public void closedFilterListsClosedIssues() {
        open(PUBLIC_REPO + "/issues?q=is%3Aissue%20is%3Aclosed");
        // The list re-renders once the filter is applied, so links are read inside a wait.
        driver().get(issueHrefs().get(0));
        String state = textOf(By.cssSelector("[data-testid='header-state']"));

        // GitHub labels closed issues "Done" (completed) or "Closed"/"Not planned", never "Open".
        assertFalse(state.equalsIgnoreCase("Open"), "state was: " + state);
    }

    @Test(description = "Negative: a search that matches nothing shows the empty state")
    public void noMatchSearchShowsEmptyState() {
        open(PUBLIC_REPO + "/issues?q=is%3Aissue%20zzqxv8732kjhqwpmnbx11");
        webWait().until(ExpectedConditions.textToBePresentInElementLocated(
                By.tagName("main"), "No results matched your search"));

        assertEquals(driver().findElements(ISSUE_LINKS).size(), 0);
    }

    @Test(description = "Positive: clicking an issue opens it with the same title")
    public void openingIssueShowsMatchingTitle() {
        open(PUBLIC_REPO + "/issues");
        String listTitle = textOf(ISSUE_LINKS);
        webWait().until(d -> {
            d.findElement(ISSUE_LINKS).click();
            return true;
        });
        webWait().until(ExpectedConditions.urlMatches("/issues/\\d+$"));

        assertEquals(textOf(By.cssSelector("[data-testid='issue-title']")), listTitle);
    }

    @Test(description = "Negative/boundary: an issue number far past the last issue shows a 404")
    public void nonexistentIssueShows404() {
        open(PUBLIC_REPO + "/issues/999999999");

        assertTrue(isNotFoundPage(), "title was: " + driver().getTitle());
    }

    @Test(description = "Negative: a logged-out user cannot open the New issue form")
    public void newIssueRequiresLogin() {
        open(PUBLIC_REPO + "/issues/new");
        webWait().until(ExpectedConditions.urlContains("/login"));

        assertTrue(driver().getCurrentUrl().contains("return_to="));
        assertTrue(driver().getTitle().contains("Sign in"));
    }

    @Test(description = "Positive (authenticated): the test account can create an issue in the test repo")
    public void loggedInUserCanCreateIssue() {
        if (Config.testRepo() == null) {
            throw new SkipException("Set GITHUB_TEST_REPO=owner/name (a repo the test account can write to)");
        }
        loginOrSkip();
        String title = "CEN4072 automated test issue " + System.currentTimeMillis();
        open("/" + Config.testRepo() + "/issues/new");
        WebElement titleBox = waitFor(By.cssSelector("input[aria-label='Add a title'], #issue_title"));
        titleBox.sendKeys(title);
        WebElement create = webWait().until(ExpectedConditions.elementToBeClickable(
                By.xpath("//button[normalize-space(.)='Create' or normalize-space(.)='Submit new issue']")));
        create.click();
        webWait().until(ExpectedConditions.urlMatches("/issues/\\d+$"));

        assertEquals(textOf(By.cssSelector("[data-testid='issue-title']")), title);
    }
}
