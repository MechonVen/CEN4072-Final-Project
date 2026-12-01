package cen4072.tests;

import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertTrue;

import java.util.List;

import org.openqa.selenium.By;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.testng.annotations.Test;

import cen4072.framework.BaseTest;

/** Class 2 (Colin): GitHub repository search. Runs logged out, read-only. */
public class RepositorySearchTest extends BaseTest {

    private static final By RESULTS_LIST = By.cssSelector("[data-testid='results-list']");
    private static final By RESULT_LINKS = By.cssSelector("[data-testid='results-list'] .search-title a");

    private void search(String encodedQuery) {
        open("/search?q=" + encodedQuery + "&type=repositories");
    }

    private static final By RESULT_ITEMS = By.xpath("//*[@data-testid='results-list']/div");

    @Test(description = "Positive: searching 'selenium' returns results with SeleniumHQ/selenium in them")
    public void searchReturnsRelevantResults() {
        search("selenium");
        List<String> results = textsOf(RESULT_ITEMS);

        assertTrue(results.size() > 0, "expected at least one result");
        assertTrue(String.join("\n", results).contains("SeleniumHQ/selenium"),
                "the official Selenium repo should be in the first page of results");
    }

    @Test(description = "Negative: a nonsense query shows no repository results")
    public void nonsenseQueryReturnsNoResults() {
        search("zzqxv8732kjhqwpmnbx11");
        webWait().until(ExpectedConditions.textToBePresentInElementLocated(By.tagName("main"), "Repositories"));
        webWait().until(d -> d.findElement(By.tagName("main")).getText().toLowerCase().contains("did not match")
                || d.findElements(RESULTS_LIST).isEmpty());

        assertTrue(driver().findElements(RESULT_ITEMS).isEmpty(), "no result rows expected");
    }

    @Test(description = "Positive: the language:java qualifier only returns Java repositories")
    public void languageQualifierFiltersResults() {
        search("selenium+language%3Ajava");
        List<String> items = textsOf(RESULT_ITEMS);

        assertTrue(items.size() > 0);
        for (String item : items) {
            assertTrue(item.contains("Java"), "every result should be marked Java: " + item);
        }
    }

    @Test(description = "Positive: clicking the first result opens that repository page")
    public void clickingResultOpensRepository() {
        search("selenium");
        String href = attributeOf(RESULT_LINKS, "href");
        // Clicking can hit a re-rendered row; retry the find + click until it lands.
        webWait().until(d -> {
            d.findElement(RESULT_LINKS).click();
            return true;
        });
        webWait().until(ExpectedConditions.urlToBe(href));
        webWait().until(ExpectedConditions.titleContains(href.replace("https://github.com/", "")));

        String repoName = href.replace("https://github.com/", "");
        assertTrue(driver().getTitle().contains(repoName), "title should name " + repoName);
    }

    @Test(description = "Boundary: a very long query with special characters is handled without an error page")
    public void longSpecialCharacterQueryHandledGracefully() {
        // 250 letters plus an HTML tag, quotes and an ampersand (URL-encoded).
        String longQuery = "a".repeat(250) + "+%3Cb+id%3D%22cen4072probe%22%3Ex%3C%2Fb%3E+%22%27%26";
        search(longQuery);
        webWait().until(d -> d.getTitle() != null && !d.getTitle().isBlank());

        assertFalse(isNotFoundPage(), "should not be a 404");
        assertFalse(driver().getTitle().toLowerCase().contains("error"), "no error page expected");
        assertTrue(driver().findElements(By.id("cen4072probe")).isEmpty(),
                "query text must not be injected as markup");
    }

    @Test(description = "Boundary: an empty query does not show a results list")
    public void emptyQueryShowsNoResultsList() {
        search("");
        webWait().until(d -> d.getTitle() != null && !d.getTitle().isBlank());

        assertTrue(driver().findElements(RESULTS_LIST).isEmpty(), "empty query should not list repositories");
        assertFalse(isNotFoundPage());
    }
}
