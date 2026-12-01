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
}
