package cen4072.tests;

import static org.testng.Assert.assertTrue;

import java.util.List;

import org.openqa.selenium.By;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.testng.annotations.Test;

import cen4072.framework.BaseTest;

// second class (Colin): github repo search, runs logged out and only reads stuff
public class RepositorySearchTest extends BaseTest {

    private static final By RESULTS_LIST = By.cssSelector("[data-testid='results-list']");
    private static final By RESULT_ITEMS = By.xpath("//*[@data-testid='results-list']/div");

    // opens the repo search page for a query
    private void search(String encodedQuery) {
        open("/search?q=" + encodedQuery + "&type=repositories");
    }

    @Test(description = "positive: searching selenium brings up SeleniumHQ/selenium")
    public void searchReturnsRelevantResults() {
        search("selenium");
        List<String> results = textsOf(RESULT_ITEMS);
        assertTrue(results.size() > 0, "should get at least one result");
        assertTrue(String.join("\n", results).contains("SeleniumHQ/selenium"),
                "the real selenium repo should be on the first page");
    }

    @Test(description = "negative: a nonsense search shows no repos")
    public void nonsenseQueryReturnsNoResults() {
        search("zzqxv8732kjhqwpmnbx11");
        // wait for the page to say nothing matched
        webWait().until(ExpectedConditions.textToBePresentInElementLocated(By.tagName("main"), "Repositories"));
        webWait().until(d -> d.findElement(By.tagName("main")).getText().toLowerCase().contains("did not match")
                || d.findElements(RESULTS_LIST).isEmpty());
        assertTrue(driver().findElements(RESULT_ITEMS).isEmpty(), "should be no results");
    }

    @Test(description = "positive: language:java filter only gives java repos")
    public void languageQualifierFiltersResults() {
        search("selenium+language%3Ajava");
        List<String> items = textsOf(RESULT_ITEMS);
        assertTrue(items.size() > 0, "should get at least one result");
        // every row should say Java
        for (String item : items) {
            assertTrue(item.contains("Java"), "this result isnt java: " + item);
        }
    }
}
