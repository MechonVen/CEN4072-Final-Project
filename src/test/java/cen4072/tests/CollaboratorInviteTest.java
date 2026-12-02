package cen4072.tests;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertTrue;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import org.openqa.selenium.By;
import org.openqa.selenium.StaleElementReferenceException;
import org.openqa.selenium.TimeoutException;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.WebDriverWait;
import org.testng.SkipException;
import org.testng.annotations.Test;

import cen4072.framework.BaseTest;
import cen4072.framework.Config;

/**
 * Class 5 (Jeremias): GitHub collaborator invitations - invite, invalid user, duplicate, cancel, and access control.
 *
 * The invite tests need two environment variables, and are SKIPPED (never faked as passed) without them:
 *   GITHUB_TEST_REPO          owner/name of a repo the logged-in test account OWNS (it needs Settings access)
 *   GITHUB_INVITEE_USERNAME   a different GitHub account that may receive the invitation (a teammate's own account)
 * Every invite test cancels its invitation again, so the repo is left clean.
 */
public class CollaboratorInviteTest extends BaseTest {

    // Two hyphens in a row are not allowed in GitHub usernames, so this account can never exist.
    private static final String NO_SUCH_USER = "no--such--user--cen4072";

    private static final By ADD_PEOPLE_BUTTON = By.xpath(
            "//*[(self::button or self::a) and contains(normalize-space(.),'Add people')]");
    private static final By INVITE_INPUT = By.cssSelector(
            "dialog input[type='text'], modal-dialog input[type='text'], [role='dialog'] input[type='text'],"
            + " input#search-member, input[name='member']");
    private static final By SUGGESTION = By.cssSelector("[role='option'], ul[role='listbox'] li, .select-menu-item");
    private static final By CONFIRM_INVITE = By.xpath("//button[contains(normalize-space(.),'to this repository')]");
    private static final By CONFIRM_CANCEL = By.xpath(
            "//*[self::dialog or @role='dialog' or self::modal-dialog]//button"
            + "[contains(normalize-space(.),'Cancel invit') or contains(normalize-space(.),'Confirm')"
            + " or contains(normalize-space(.),'Remove')]");

    // ---------- helpers ----------

    private static List<WebElement> visibleElements(WebDriver d, By locator) {
        List<WebElement> shown = new ArrayList<>();
        for (WebElement e : d.findElements(locator)) {
            if (e.isDisplayed()) {
                shown.add(e);
            }
        }
        return shown;
    }

    private WebElement firstVisible(By locator, Duration timeout) {
        WebDriverWait wait = new WebDriverWait(driver(), timeout);
        wait.ignoring(StaleElementReferenceException.class);
        return wait.until(d -> {
            List<WebElement> shown = visibleElements(d, locator);
            return shown.isEmpty() ? null : shown.get(0);
        });
    }

    private WebElement firstVisible(By locator) {
        return firstVisible(locator, TIMEOUT);
    }

    private int visibleCount(By locator) {
        return visibleElements(driver(), locator).size();
    }

    private String bodyText() {
        return driver().findElement(By.tagName("body")).getText();
    }

    private static int occurrences(String text, String word) {
        String haystack = text.toLowerCase();
        String needle = word.toLowerCase();
        int count = 0;
        for (int i = haystack.indexOf(needle); i >= 0; i = haystack.indexOf(needle, i + needle.length())) {
            count++;
        }
        return count;
    }

    private static void pause(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private String repoPath() {
        if (Config.testRepo() == null) {
            throw new SkipException("Set GITHUB_TEST_REPO=owner/name (a repo the test account owns)");
        }
        return "/" + Config.testRepo();
    }

    private String invitee() {
        String user = System.getenv("GITHUB_INVITEE_USERNAME");
        if (user == null || !user.trim().matches("[A-Za-z0-9-]+")) {
            throw new SkipException("Set GITHUB_INVITEE_USERNAME to the GitHub username that should be invited");
        }
        return user.trim();
    }

    private void openAccessSettings() {
        open(repoPath() + "/settings/access");
        if (isNotFoundPage()) {
            throw new SkipException("The test account cannot open Settings > Collaborators on " + Config.testRepo());
        }
    }

    /** The cancel control inside the list row that mentions this user. */
    private static By cancelControlFor(String user) {
        return By.xpath("//*[(self::button or self::summary or self::a) and (contains(normalize-space(.),'Cancel invit')"
                + " or contains(@aria-label,'Cancel invit'))]" + rowMentioning(user));
    }

    /** The row's "..." menu button, used when the cancel control is hidden inside it. */
    private static By rowMenuFor(String user) {
        return By.xpath("//*[self::summary or (self::button and @aria-haspopup)]" + rowMentioning(user));
    }

    private static String rowMentioning(String user) {
        return "[ancestor::*[self::li or self::tr or contains(@class,'Box-row')]"
                + "[contains(translate(normalize-space(.),'ABCDEFGHIJKLMNOPQRSTUVWXYZ','abcdefghijklmnopqrstuvwxyz'),'"
                + user.toLowerCase() + "')]]";
    }

    /** Opens the Add people dialog, searches for the user and sends the invite. False if GitHub did not offer it. */
    private boolean sendInvite(String user) {
        firstVisible(ADD_PEOPLE_BUTTON).click();
        firstVisible(INVITE_INPUT).sendKeys(user);
        try {
            WebDriverWait wait = new WebDriverWait(driver(), Duration.ofSeconds(10));
            wait.ignoring(StaleElementReferenceException.class);
            WebElement option = wait.until(d -> {
                for (WebElement e : visibleElements(d, SUGGESTION)) {
                    if (e.getText().toLowerCase().contains(user.toLowerCase())) {
                        return e;
                    }
                }
                return null;
            });
            option.click();
            firstVisible(CONFIRM_INVITE).click();
            return true;
        } catch (TimeoutException e) {
            return false;
        }
    }

    /** Waits until the access list shows the user together with a pending / awaiting marker. */
    private void waitForPendingListed(String user) {
        webWait().until(d -> {
            String text = d.findElement(By.tagName("body")).getText().toLowerCase();
            boolean pending = text.contains("pending") || text.contains("awaiting");
            return text.contains(user.toLowerCase()) && pending ? Boolean.TRUE : null;
        });
    }

    private void cancelInviteFor(String user) {
        By cancel = cancelControlFor(user);
        if (visibleCount(cancel) == 0) {
            List<WebElement> menus = visibleElements(driver(), rowMenuFor(user));
            if (menus.isEmpty()) {
                throw new SkipException("Could not find a Cancel invite control for " + user);
            }
            menus.get(0).click();
        }
        firstVisible(cancel).click();
        try {
            firstVisible(CONFIRM_CANCEL, Duration.ofSeconds(3)).click();
        } catch (TimeoutException noConfirmDialog) {
            // some versions cancel straight away
        }
        webWait().until(d -> d.findElement(By.tagName("body")).getText().toLowerCase()
                .contains(user.toLowerCase()) ? null : Boolean.TRUE);
    }

    /** Starts a test from a clean state: removes a leftover pending invitation for this user, if any. */
    private void cancelInviteIfPending(String user) {
        if (occurrences(bodyText(), user) > 0) {
            cancelInviteFor(user);
        }
    }

    private void cleanUp(String user) {
        try {
            openAccessSettings();
            cancelInviteIfPending(user);
        } catch (RuntimeException ignored) {
            // best effort: never hide the real test result behind a cleanup problem
        }
    }

    // ---------- tests ----------

    @Test(description = "Positive (authenticated): inviting a user lists a pending invitation")
    public void inviteUserShowsPendingInvitation() {
        String user = invitee();
        loginOrSkip();
        openAccessSettings();
        cancelInviteIfPending(user);
        try {
            assertTrue(sendInvite(user), "GitHub did not offer to invite " + user);
            waitForPendingListed(user);

            String text = bodyText().toLowerCase();
            assertTrue(text.contains(user.toLowerCase()));
            assertTrue(text.contains("pending") || text.contains("awaiting"));
        } finally {
            cleanUp(user);
        }
    }

    @Test(description = "Negative (authenticated): a username that does not exist cannot be invited")
    public void inviteNonexistentUserOffersNoMatch() {
        loginOrSkip();
        openAccessSettings();
        firstVisible(ADD_PEOPLE_BUTTON).click();
        firstVisible(INVITE_INPUT).sendKeys(NO_SUCH_USER);
        pause(3000); // give the user search time to answer; there is nothing to wait FOR in a negative case

        assertEquals(visibleCount(SUGGESTION), 0, "a suggestion was offered for a user that cannot exist");
        assertEquals(visibleCount(CONFIRM_INVITE), 0, "an invite button was offered for a user that cannot exist");
    }

    @Test(description = "Negative (authenticated): inviting the same user twice does not create a second entry")
    public void reinviteDoesNotCreateDuplicateEntry() {
        String user = invitee();
        loginOrSkip();
        openAccessSettings();
        cancelInviteIfPending(user);
        try {
            assertTrue(sendInvite(user), "GitHub did not offer to invite " + user);
            waitForPendingListed(user);
            openAccessSettings(); // fresh page, so no "invitation sent" banner is counted
            int before = occurrences(bodyText(), user);
            assertTrue(before > 0);

            sendInvite(user); // GitHub may refuse it or quietly re-send it; either way there must be one entry
            openAccessSettings();
            assertEquals(occurrences(bodyText(), user), before, "the invitee appears more often after a second invite");
        } finally {
            cleanUp(user);
        }
    }

    @Test(description = "Positive (authenticated): cancelling an invitation removes it from the list")
    public void cancelInviteRemovesPendingEntry() {
        String user = invitee();
        loginOrSkip();
        openAccessSettings();
        cancelInviteIfPending(user);
        try {
            assertTrue(sendInvite(user), "GitHub did not offer to invite " + user);
            waitForPendingListed(user);

            cancelInviteFor(user);
            openAccessSettings();

            assertFalse(bodyText().toLowerCase().contains(user.toLowerCase()), user + " is still listed");
        } finally {
            cleanUp(user);
        }
    }

    @Test(description = "Negative: a logged-out user cannot open a repo's collaborator settings")
    public void accessSettingsHiddenFromLoggedOutUser() {
        open("/octocat/Hello-World/settings/access");

        // GitHub answers a logged-out visitor with a 404 (or a sign-in page); settings are never shown.
        assertTrue(driver().getCurrentUrl().contains("/login") || isNotFoundPage(),
                "url was " + driver().getCurrentUrl() + ", title was: " + driver().getTitle());
    }
}
