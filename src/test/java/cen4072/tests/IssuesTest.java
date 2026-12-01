package cen4072.tests;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.openqa.selenium.By;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.testng.SkipException;
import org.testng.annotations.Test;

import cen4072.framework.BaseTest;
import cen4072.framework.Config;

// fourth class (Colin): github issues, the list, filters, opening one, and who can make one
public class IssuesTest extends BaseTest {

    private static final String PUBLIC_REPO = "/octocat/Hello-World";
    private static final By ISSUE_LINKS = By.cssSelector("[data-testid='issue-listitem-title-link']");

    // grabs the links to every issue on the page, keeps trying till the list loads
    private List<String> issueHrefs() {
        return webWait().until(d -> {
            List<String> hrefs = new ArrayList<>();
            for (WebElement e : d.findElements(ISSUE_LINKS)) {
                hrefs.add(e.getAttribute("href"));
            }
            return hrefs.isEmpty() ? null : hrefs;
        });
    }

    @Test(description = "positive: issue list on a public repo shows issues")
    public void issueListShowsIssues() {
        open(PUBLIC_REPO + "/issues");
        List<String> hrefs = issueHrefs();
        assertTrue(hrefs.size() > 0, "should be at least one issue");
        assertTrue(hrefs.get(0).contains("/octocat/Hello-World/issues/"), "link should go to an issue in this repo");
    }

    @Test(description = "positive: is:closed filter only shows issues that arent open")
    public void closedFilterListsClosedIssues() {
        open(PUBLIC_REPO + "/issues?q=is%3Aissue%20is%3Aclosed");
        // the list reloads once the filter kicks in so read the links inside the wait
        driver().get(issueHrefs().get(0));
        String state = textOf(By.cssSelector("[data-testid='header-state']"));
        // github says "Done" or "Not planned" for closed ones, never "Open"
        assertFalse(state.equalsIgnoreCase("Open"), "state was: " + state);
    }

    @Test(description = "negative: a search that matches nothing shows the empty message")
    public void noMatchSearchShowsEmptyState() {
        open(PUBLIC_REPO + "/issues?q=is%3Aissue%20zzqxv8732kjhqwpmnbx11");
        webWait().until(ExpectedConditions.textToBePresentInElementLocated(
                By.tagName("main"), "No results matched your search"));
        assertEquals(driver().findElements(ISSUE_LINKS).size(), 0, "should be no issues listed");
    }

    @Test(description = "positive: clicking an issue opens it with the same title")
    public void openingIssueShowsMatchingTitle() {
        open(PUBLIC_REPO + "/issues");
        String listTitle = textOf(ISSUE_LINKS);
        // the row can reload right when you click it so keep trying till the click lands
        webWait().until(d -> {
            d.findElement(ISSUE_LINKS).click();
            return true;
        });
        webWait().until(ExpectedConditions.urlMatches("/issues/\\d+$"));
        assertEquals(textOf(By.cssSelector("[data-testid='issue-title']")), listTitle, "title should match the list");
    }

    @Test(description = "boundary: an issue number way past the last one shows a 404")
    public void nonexistentIssueShows404() {
        open(PUBLIC_REPO + "/issues/999999999");
        assertTrue(isNotFoundPage(), "title was: " + driver().getTitle());
    }

    @Test(description = "negative: logged out user cant open the new issue form")
    public void newIssueRequiresLogin() {
        open(PUBLIC_REPO + "/issues/new");
        webWait().until(ExpectedConditions.urlContains("/login"));
        assertTrue(driver().getCurrentUrl().contains("return_to="), "login should remember where you were going");
        assertTrue(driver().getTitle().contains("Sign in"), "should be on the sign in page");
    }

    @Test(description = "positive (logged in): test account can make an issue in the test repo")
    public void loggedInUserCanCreateIssue() {
        if (Config.testRepo() == null) {
            throw new SkipException("Set GITHUB_TEST_REPO=owner/name (a repo the test account can write to)");
        }
        loginOrSkip();
        // timestamp in the title so every run makes a different issue
        String title = "CEN4072 automated test issue " + System.currentTimeMillis();
        open("/" + Config.testRepo() + "/issues/new");
        WebElement titleBox = waitFor(By.cssSelector("input[aria-label='Add a title'], #issue_title"));
        titleBox.sendKeys(title);
        WebElement create = webWait().until(ExpectedConditions.elementToBeClickable(
                By.xpath("//button[normalize-space(.)='Create' or normalize-space(.)='Submit new issue']")));
        create.click();
        webWait().until(ExpectedConditions.urlMatches("/issues/\\d+$"));
        assertEquals(textOf(By.cssSelector("[data-testid='issue-title']")), title, "new issue should have our title");
    }
}
