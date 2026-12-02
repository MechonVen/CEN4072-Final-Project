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

// third class(Colin): clicking around a public repo. readme, branches, files, tabs, 404s
public class RepositoryNavigationTest extends BaseTest {

    private static final String REPO = "/SeleniumHQ/selenium";

    @Test(description = "positive: repo home page shows its name and the readme")
    public void repoHomeShowsReadme() {
        open(REPO);
        //grab the readme text inside the wait cause it reloads once after page loads
        String readmeText = webWait().until(d -> {
            String text = d.findElement(By.cssSelector("article.markdown-body")).getText();
            return text.isBlank() ? null : text;
        });
        assertTrue(driver().getTitle().contains("SeleniumHQ/selenium"));
        assertTrue(readmeText.contains("Selenium"), "readme should mention selenium");
    }

    @Test(description = "Positive: branch button shows the default branch trunk")
    public void branchPickerShowsDefaultBranch() {
        open(REPO);
        String label = attributeOf(By.cssSelector("button[aria-label$=' branch']"), "aria-label");
        assertEquals(label, "trunk branch");
    }

    @Test(description = "positive: clicking the issues tab goes to the issue list")
    public void issuesTabNavigatesToIssueList() {
        open(REPO);
        WebElement issuesTab = webWait().until(ExpectedConditions.elementToBeClickable(
                By.cssSelector("a#issues-tab, nav[aria-label='Repository'] a[href$='/issues']")));
        issuesTab.click();
        webWait().until(ExpectedConditions.urlContains("/issues"));
        // Github changes the url first and the title a sec later so wait for both
        webWait().until(ExpectedConditions.titleContains("Issues"));
        assertTrue(driver().getTitle().startsWith("Issues"), "title was: " + driver().getTitle());
    }

    @Test(description = "positive: clicking a folder then a file shows the folder and file pages")
    public void openingFolderAndFileShowsContents() {
        open(REPO);
        // The page has a hidden mobile copy of every link so click the one u can see
        //.github is near the top so its on screen without scrolling
        clickVisible(By.cssSelector("a[title='.github']"));
        webWait().until(ExpectedConditions.urlContains("/tree/trunk/.github"));
        webWait().until(ExpectedConditions.titleContains(".github"));
        assertTrue(driver().getTitle().contains(".github"), "title was: " + driver().getTitle());

        open(REPO + "/tree/trunk/.github");
        String fileName = webWait().until(d -> d.findElements(By.cssSelector("a[title$='.md'], a[title$='.yml']"))
                .stream().filter(WebElement::isDisplayed).map(e -> e.getAttribute("title")).findFirst().orElse(null));
        clickVisible(By.cssSelector("a[title='" + fileName + "']"));
        webWait().until(ExpectedConditions.urlContains("/blob/trunk/.github/"));
        assertTrue(driver().getCurrentUrl().endsWith("/" + fileName), "should be on the file we clicked");

        // github sometimes never finishes drawing the file after the click. the url already
        // proves the click worked, so reload and check the file page has its name and a Raw button
        driver().navigate().refresh();
        // github sometimes sends its "Unicorn!" 503 page for file views, thats on their end so reload (3 tries max)
        for (int tries = 0; tries < 3; tries++) {
            String title = webWait().until(d -> {
                String t = d.getTitle();
                return t != null && (t.contains(fileName) || t.contains("Unicorn")) ? t : null;
            });
            if (!title.contains("Unicorn")) {
                break;
            }
            driver().navigate().refresh();
        }
        webWait().until(ExpectedConditions.titleContains(fileName));
        WebElement raw = webWait().until(d -> d.findElements(
                By.xpath("//a[normalize-space(.)='Raw'] | //button[normalize-space(.)='Raw']"))
                .stream().filter(WebElement::isDisplayed).findFirst().orElse(null));
        assertTrue(raw.isDisplayed(), "file page should have the Raw button");
    }

    // clicks the visible copy of a link. keeps trying if something is covering it or it reloads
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

    @Test(description = "negative: a repo that doesnt exist shows the 404 page")
    public void nonexistentRepositoryShows404() {
        open("/cen4072-no-owner-zz91/no-repo-zz91");
        assertTrue(isNotFoundPage(), "title was: " + driver().getTitle());
    }

    @Test(description = "Boundary: a branch that doesnt exist shows a 404")
    public void nonexistentBranchShows404() {
        open(REPO + "/tree/no-such-branch-zz91");
        assertTrue(isNotFoundPage(), "title was: " + driver().getTitle());
        assertFalse(driver().getCurrentUrl().endsWith(REPO), "shouldnt just go back to the default branch");
    }
}
