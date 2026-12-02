package cen4072.framework;

import java.awt.GraphicsEnvironment;
import java.awt.Rectangle;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;

import org.openqa.selenium.Dimension;
import org.openqa.selenium.Point;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeOptions;
import org.openqa.selenium.support.events.EventFiringDecorator;

/**
 * One WebDriver per thread. TestNG runs test classes on parallel threads, and
 * ThreadLocal makes sure no two threads ever share a browser.
 * Selenium Manager (built into Selenium 4) downloads the matching chromedriver.
 */
public final class DriverFactory {

    private static final ThreadLocal<WebDriver> DRIVER = new ThreadLocal<>();

    // each test thread gets its own corner of the screen (0 top-left, 1 top-right, 2 bottom-left, 3 bottom-right)
    private static final AtomicInteger NEXT_CORNER = new AtomicInteger();
    private static final ThreadLocal<Integer> CORNER =
            ThreadLocal.withInitial(() -> NEXT_CORNER.getAndIncrement() % 4);

    private DriverFactory() {
    }

    public static WebDriver createDriver() {
        return createDriver(true);
    }

    public static WebDriver createDriver(boolean parallel) {
        WebDriver original = newChrome();
        if (parallel) {
            snapToCorner(original);
        } else if (!Config.headless()) {
            original.manage().window().maximize(); // one at a time, so use the whole screen
        }
        // wrap the browser so every page load, click and typing pauses for the demo
        WebDriver driver = new EventFiringDecorator<>(new DemoListener(original)).decorate(original);
        DRIVER.set(driver);
        return driver;
    }

    public static WebDriver getDriver() {
        WebDriver driver = DRIVER.get();
        if (driver == null) {
            throw new IllegalStateException("No WebDriver for this thread. Was createDriver() called?");
        }
        return driver;
    }

    public static void quitDriver() {
        WebDriver driver = DRIVER.get();
        if (driver != null) {
            try {
                driver.quit();
            } finally {
                DRIVER.remove();
            }
        }
    }

    /** Puts this thread's browser in its own quarter of the screen so all 4 parallel ones are visible. */
    private static void snapToCorner(WebDriver driver) {
        if (Config.headless() || GraphicsEnvironment.isHeadless()) {
            return;
        }
        try {
            Rectangle screen = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
            int w = screen.width / 2;
            int h = screen.height / 2;
            int corner = CORNER.get();
            int x = screen.x + (corner % 2) * w;
            int y = screen.y + (corner / 2) * h;
            driver.manage().window().setPosition(new Point(x, y));
            driver.manage().window().setSize(new Dimension(w, h));
        } catch (RuntimeException ignored) {
            // window placement is only for the demo; never fail a test because of it
        }
    }

    /** A standalone browser that is not tied to the thread (used for the one-time suite login). */
    public static WebDriver newChrome() {
        return newChrome(Config.headless());
    }

    public static WebDriver newChrome(boolean headless) {
        ChromeOptions options = new ChromeOptions();
        if (headless) {
            options.addArguments("--headless=new");
        }
        options.addArguments("--window-size=1400,1000", "--lang=en-US", "--disable-notifications");
        WebDriver driver = new ChromeDriver(options);
        driver.manage().timeouts().pageLoadTimeout(Duration.ofSeconds(45));
        driver.manage().timeouts().implicitlyWait(Duration.ZERO);
        return driver;
    }
}
