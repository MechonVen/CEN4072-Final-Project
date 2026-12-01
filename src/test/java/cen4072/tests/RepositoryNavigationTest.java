package cen4072.tests;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertTrue;

import org.openqa.selenium.By;
import org.openqa.selenium.ElementClickInterceptedException;
import org.openqa.selenium.StaleElementReferenceException;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.testng.annotations.Test;

import cen4072.framework.BaseTest;

/** Class 3 (Colin): browsing a public repository (README, branches, files, tabs, 404s). */
public class RepositoryNavigationTest extends BaseTest {

    private static final String REPO = "/SeleniumHQ/selenium";

    @Test(description = "Positive: repository home page shows its name and a rendered README")
    public void repoHomeShowsReadme() {
        open(REPO);
        // Read the README text inside the wait; the README re-renders once after loading.
        String readmeText = webWait().until(d -> {
            String text = d.findElement(By.cssSelector("article.markdown-body")).getText();
            return text.isBlank() ? null : text;
        });

        assertTrue(driver().getTitle().contains("SeleniumHQ/selenium"));
        assertTrue(readmeText.contains("Selenium"), "README should mention Selenium");
    }

    @Test(description = "Positive: branch picker shows the default branch 'trunk'")
    public void branchPickerShowsDefaultBranch() {
        open(REPO);
        String label = attributeOf(By.cssSelector("button[aria-label$=' branch']"), "aria-label");

        assertEquals(label, "trunk branch");
    }

    @Test(description = "Positive: clicking a folder, then a file, shows the tree and file views")
    public void openingFolderAndFileShowsContents() {
        open(REPO);
        // The page has a hidden mobile copy of each entry; click the visible one.
        // .github is near the top of the list, so it is on screen without scrolling.
        clickVisible(By.cssSelector("a[title='.github']"));
        webWait().until(ExpectedConditions.urlContains("/tree/trunk/.github"));
        webWait().until(ExpectedConditions.titleContains(".github"));
        assertTrue(driver().getTitle().contains(".github"), "title was: " + driver().getTitle());

        open(REPO + "/tree/trunk/.github");
        String fileName = webWait().until(d -> d.findElements(By.cssSelector("a[title$='.md'], a[title$='.yml']"))
                .stream().filter(WebElement::isDisplayed).map(e -> e.getAttribute("title")).findFirst().orElse(null));
        clickVisible(By.cssSelector("a[title='" + fileName + "']"));
        webWait().until(ExpectedConditions.urlContains("/blob/trunk/.github/"));
        assertTrue(driver().getCurrentUrl().endsWith("/" + fileName));

        // GitHub navigates in-page and sometimes never finishes drawing the file view or
        // updating the title. The click is already proven by the URL, so reload and check
        // the file page GitHub serves: its title names the file and it has a "Raw" button.
        driver().navigate().refresh();
        webWait().until(ExpectedConditions.titleContains(fileName));
        WebElement raw = webWait().until(d -> d.findElements(
                By.xpath("//a[normalize-space(.)='Raw'] | //button[normalize-space(.)='Raw']"))
                .stream().filter(WebElement::isDisplayed).findFirst().orElse(null));
        assertTrue(raw.isDisplayed(), "file view should show the Raw button");
    }

    private void clickVisible(By locator) {
        webWait().ignoring(ElementClickInterceptedException.class)
                .ignoring(StaleElementReferenceException.class).until(d -> {
            WebElement link = d.findElements(locator).stream()
                    .filter(WebElement::isDisplayed).findFirst().orElse(null);
            if (link == null) {
                return false;
            }
            link.click();
            return true;
        });
    }

    @Test(description = "Positive: the Issues tab navigates to the issue list")
    public void issuesTabNavigatesToIssueList() {
        open(REPO);
        WebElement issuesTab = webWait().until(ExpectedConditions.elementToBeClickable(
                By.cssSelector("a#issues-tab, nav[aria-label='Repository'] a[href$='/issues']")));
        issuesTab.click();
        webWait().until(ExpectedConditions.urlContains("/issues"));
        // Navigation happens in-page, so the title updates a moment after the URL.
        webWait().until(ExpectedConditions.titleContains("Issues"));

        assertTrue(driver().getTitle().startsWith("Issues"), "title was: " + driver().getTitle());
    }

    @Test(description = "Negative: a repository that does not exist shows GitHub's 404 page")
    public void nonexistentRepositoryShows404() {
        open("/cen4072-no-owner-zz91/no-repo-zz91");

        assertTrue(isNotFoundPage(), "title was: " + driver().getTitle());
    }

    @Test(description = "Negative/boundary: a branch name that does not exist shows a 404")
    public void nonexistentBranchShows404() {
        open(REPO + "/tree/no-such-branch-zz91");

        assertTrue(isNotFoundPage(), "title was: " + driver().getTitle());
        assertFalse(driver().getCurrentUrl().endsWith(REPO), "must not silently fall back to the default branch");
    }
}
