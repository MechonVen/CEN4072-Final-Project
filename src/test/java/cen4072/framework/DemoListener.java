package cen4072.framework;

import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.events.WebDriverListener;

/**
 * Slows the tests down so you can follow them during the demo.
 * Before every click or typing, the element gets a red outline and the test waits,
 * and after every page load, click, or typing the test waits again.
 * The wait is DEMO_PAUSE_MS (default 1000 ms). DEMO_PAUSE_MS=0 runs at full speed.
 * Finding elements is not slowed down, because the waits look for elements many times a second.
 */
public class DemoListener implements WebDriverListener {

    private final WebDriver original;

    public DemoListener(WebDriver original) {
        this.original = original;
    }

    @Override
    public void afterGet(WebDriver driver, String url) {
        pause();
    }

    @Override
    public void afterRefresh(WebDriver.Navigation navigation) {
        pause();
    }

    @Override
    public void beforeClick(WebElement element) {
        highlight(element);
        pause();
    }

    @Override
    public void afterClick(WebElement element) {
        pause();
    }

    @Override
    public void beforeSendKeys(WebElement element, CharSequence... keysToSend) {
        highlight(element);
        pause();
    }

    @Override
    public void afterSendKeys(WebElement element, CharSequence... keysToSend) {
        pause();
    }

    /** Red outline on the element about to be used, so viewers can see what the test is doing. */
    private void highlight(WebElement element) {
        if (Config.demoPauseMs() <= 0) {
            return;
        }
        try {
            ((JavascriptExecutor) original).executeScript(
                    "arguments[0].style.outline='3px solid red';"
                    + "arguments[0].scrollIntoView({block:'center'});", element);
        } catch (RuntimeException ignored) {
            // the highlight is only for show; never fail a test because of it
        }
    }

    static void pause() {
        long ms = Config.demoPauseMs();
        if (ms <= 0) {
            return;
        }
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
