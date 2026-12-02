package cen4072.framework;

import java.time.Duration;

import org.openqa.selenium.By;
import org.openqa.selenium.StaleElementReferenceException;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;
import org.testng.ITestContext;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.BeforeMethod;

/**
 * Every test method gets a brand new browser (opened before, closed after), so
 * tests cannot affect each other even when classes run in parallel.
 * Test classes extend this and call driver() / waitFor().
 */
public abstract class BaseTest {

    protected static final Duration TIMEOUT = Duration.ofSeconds(20);

    @BeforeMethod(alwaysRun = true)
    public void startBrowser(ITestContext context) {
        // parallel run = each browser gets a corner, one at a time = maximized
        String parallel = String.valueOf(context.getSuite().getParallel());
        boolean isParallel = !"none".equalsIgnoreCase(parallel) && !"false".equalsIgnoreCase(parallel)
                && !"null".equals(parallel) && context.getSuite().getXmlSuite().getThreadCount() > 1;
        DriverFactory.createDriver(isParallel);
    }

    @AfterMethod(alwaysRun = true)
    public void closeBrowser() {
        demoPause(Config.demoTestPauseMs()); // 1 sec between tests so the last page stays up
        DriverFactory.quitDriver();
    }

    /** Short pause so people watching the demo can see each page. DEMO_PAUSE_MS=0 turns it off. */
    protected void demoPause(long ms) {
        if (ms <= 0) {
            return;
        }
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    protected WebDriver driver() {
        return DriverFactory.getDriver();
    }

    /** GitHub re-renders parts of the page after loading, so waits retry on stale elements. */
    protected WebDriverWait webWait() {
        WebDriverWait wait = new WebDriverWait(driver(), TIMEOUT);
        wait.ignoring(StaleElementReferenceException.class);
        return wait;
    }

    protected WebElement waitFor(By locator) {
        return webWait().until(ExpectedConditions.visibilityOfElementLocated(locator));
    }

    /** Reads visible text inside a wait, so a re-render between find and read just retries. */
    protected String textOf(By locator) {
        return webWait().until(d -> {
            WebElement e = d.findElement(locator);
            return e.isDisplayed() ? e.getText().trim() : null;
        });
    }

    /** Reads an attribute inside a wait (same reason as textOf). */
    protected String attributeOf(By locator, String attribute) {
        return webWait().until(d -> d.findElement(locator).getAttribute(attribute));
    }

    /** Collects text from every match inside a wait; never returns an empty list. */
    protected java.util.List<String> textsOf(By locator) {
        return webWait().until(d -> {
            java.util.List<String> texts = new java.util.ArrayList<>();
            for (WebElement e : d.findElements(locator)) {
                texts.add(e.getText());
            }
            return texts.isEmpty() ? null : texts;
        });
    }

    protected void open(String path) {
        driver().get(Config.BASE_URL + path); // DemoListener pauses after the page loads
    }

    /** GitHub's 404 page; used by the negative tests. */
    protected boolean isNotFoundPage() {
        String title = driver().getTitle();
        return title != null && title.toLowerCase().contains("not found");
    }

    /** Logs this test's browser in with the shared suite session, or skips the test. */
    protected void loginOrSkip() {
        AuthSession.loginOrSkip(driver());
    }
}
