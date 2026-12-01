package cen4072.tests;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertTrue;

import org.openqa.selenium.By;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.testng.annotations.Test;

import cen4072.framework.BaseTest;

// third class (Colin): clicking around a public repo (readme, branches, files, tabs, 404s)
public class RepositoryNavigationTest extends BaseTest {

    private static final String REPO = "/SeleniumHQ/selenium";

    @Test(description = "positive: repo home page shows its name and the readme")
    public void repoHomeShowsReadme() {
        open(REPO);
        // grab the readme text inside the wait cause it reloads once after the page loads
        String readmeText = webWait().until(d -> {
            String text = d.findElement(By.cssSelector("article.markdown-body")).getText();
            return text.isBlank() ? null : text;
        });
        assertTrue(driver().getTitle().contains("SeleniumHQ/selenium"));
        assertTrue(readmeText.contains("Selenium"), "readme should mention selenium");
    }

    @Test(description = "positive: branch button shows the default branch trunk")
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
        // github changes the url first and the title a sec later so wait for both
        webWait().until(ExpectedConditions.titleContains("Issues"));
        assertTrue(driver().getTitle().startsWith("Issues"), "title was: " + driver().getTitle());
    }
}
