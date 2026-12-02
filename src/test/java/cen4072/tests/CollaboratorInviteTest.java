package cen4072.tests;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import org.openqa.selenium.By;
import org.openqa.selenium.JavascriptExecutor;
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
 *   GITHUB_INVITE_REPO        owner/name of a repo the logged-in test account OWNS (it needs Settings access);
 *                             separate from GITHUB_TEST_REPO, which the other test classes use
 *   GITHUB_INVITEE_USERNAME   a different GitHub account that may receive the invitation (a teammate's own account)
 * Every invite test cancels its invitation again, so the repo is left clean.
 */
public class CollaboratorInviteTest extends BaseTest {

    // Two hyphens in a row are not allowed in GitHub usernames, so this account can never exist.
    private static final String NO_SUCH_USER = "no--such--user--cen4072";

    private static final By ADD_PEOPLE_BUTTON = By.xpath(
            "//*[(self::button or self::a) and contains(normalize-space(.),'Add people')]");
    private static final By INVITE_INPUT = By.cssSelector(
            "dialog input[type='text'], modal-dialog input[type='text'], details-dialog input[type='text'], [role='dialog'] input[type='text'],"
                    + " dialog input[type='search'], modal-dialog input[type='search'], details-dialog input[type='search'], [role='dialog'] input[type='search'],"
                    + " input#search-member, input[name='member']");
    private static final By SUGGESTION = By.cssSelector(
            "dialog [role='option'], modal-dialog [role='option'], details-dialog [role='option'], [role='dialog'] [role='option'],"
                    + " dialog ul[role='listbox'] li, modal-dialog ul[role='listbox'] li, details-dialog ul[role='listbox'] li, [role='dialog'] ul[role='listbox'] li,"
                    + " #repo-add-access-search-results li, .autocomplete-results li");
    private static final By DIALOG_RADIOS = By.cssSelector(
            "dialog input[type='radio'], modal-dialog input[type='radio'], details-dialog input[type='radio'], [role='dialog'] input[type='radio']");
    private static final By DIALOG_BUTTONS = By.cssSelector(
            "dialog button, dialog input[type='submit'], modal-dialog button, modal-dialog input[type='submit'],"
                    + " details-dialog button, details-dialog input[type='submit'], [role='dialog'] button, [role='dialog'] input[type='submit']");
    private static final By CONFIRM_INVITE = By.xpath(
            "//*[self::dialog or self::modal-dialog or self::details-dialog or @role='dialog']"
                    + "//*[(self::button or (self::input and @type='submit')) and ("
                    + "contains(normalize-space(.),'to this repository')"
                    + " or contains(normalize-space(.),'to repository')"
                    + " or (contains(normalize-space(.),'Add ') and contains(normalize-space(.),' to '))"
                    + " or contains(normalize-space(.),'Invite')"
                    + " or contains(@value,'Invite')"
                    + " or (@type='submit' and not(contains(normalize-space(.),'Cancel')) and not(contains(normalize-space(.),'Close')))"
                    + ")]");
    private static final By CONFIRM_CANCEL = By.xpath(
            "//*[self::dialog or @role='dialog' or self::modal-dialog or self::details-dialog]//button"
                    + "[(contains(normalize-space(.),'Cancel') and contains(normalize-space(.),'invit'))"
                    + " or contains(normalize-space(.),'Confirm')"
                    + " or contains(normalize-space(.),'Remove')]");
    private static final By SUDO_PASSWORD = By.cssSelector("#sudo_password, input[name='sudo_password']");
    private static final By SUDO_SUBMIT = By.cssSelector("form[action*='sudo'] button[type='submit'], button[type='submit']");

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

    /** Visible suggestion items inside the Add people dialog, excluding empty-state / "no results" rows. */
    private List<WebElement> selectableSuggestions(WebDriver d) {
        List<WebElement> matches = new ArrayList<>();
        for (WebElement e : visibleElements(d, SUGGESTION)) {
            String text = e.getText().trim().toLowerCase();
            if (text.isEmpty()) {
                continue;
            }
            if (text.contains("no results")
                    || text.contains("could not find")
                    || text.contains("didn't match")
                    || text.contains("0 results")) {
                continue;
            }
            if ("true".equalsIgnoreCase(e.getAttribute("aria-disabled"))) {
                continue;
            }
            matches.add(e);
        }
        return matches;
    }

    /** Visible and enabled confirm-invite buttons inside the Add people dialog. */
    private List<WebElement> enabledConfirmButtons(WebDriver d) {
        List<WebElement> enabled = new ArrayList<>();
        for (WebElement e : visibleElements(d, CONFIRM_INVITE)) {
            if (e.isEnabled() && !"true".equalsIgnoreCase(e.getAttribute("aria-disabled"))) {
                enabled.add(e);
            }
        }
        return enabled;
    }

    private void ensureRoleSelectedIfPresent(WebDriver d) {
        List<WebElement> radios = d.findElements(DIALOG_RADIOS);
        if (radios.isEmpty()) {
            return;
        }
        for (WebElement r : radios) {
            if (r.isSelected()) {
                return;
            }
        }
        WebElement first = radios.get(0);
        try {
            if (first.isDisplayed()) {
                first.click();
            } else {
                ((JavascriptExecutor) d).executeScript("arguments[0].click();", first);
            }
        } catch (RuntimeException ignored) {
            // best effort
        }
    }

    private void logDialogButtons(WebDriver d) {
        for (WebElement b : d.findElements(DIALOG_BUTTONS)) {
            try {
                System.out.println("[CollaboratorInviteTest] Dialog button: tag=" + b.getTagName()
                        + ", type=" + b.getAttribute("type")
                        + ", text='" + b.getText().replaceAll("\\s+", " ").trim() + "'"
                        + ", value='" + b.getAttribute("value") + "'"
                        + ", displayed=" + b.isDisplayed()
                        + ", enabled=" + b.isEnabled()
                        + ", ariaDisabled=" + b.getAttribute("aria-disabled"));
            } catch (RuntimeException ignored) {
                // ignore stale elements during diagnostic logging
            }
        }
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

    /**
     * Reads a setting from:
     *   1. Process environment variables (System.getenv)
     *   2. JVM system properties (-DNAME=value)
     *   3. A local .env file in the project root (if present)
     * Surrounding quotes and whitespace are stripped.
     */
    private static String readSetting(String name) {
        String value = System.getenv(name);
        if (value == null || value.isBlank()) {
            value = System.getProperty(name);
        }
        if (value == null || value.isBlank()) {
            value = readFromDotEnv(name);
        }
        if (value == null || value.isBlank()) {
            return null;
        }
        return stripQuotes(value);
    }

    private static String readFromDotEnv(String name) {
        Path envFile = Paths.get(".env");
        if (!Files.isRegularFile(envFile)) {
            return null;
        }
        try {
            for (String line : Files.readAllLines(envFile, StandardCharsets.UTF_8)) {
                String trimmed = line.trim();
                if (trimmed.isEmpty() || trimmed.startsWith("#")) {
                    continue;
                }
                if (trimmed.startsWith("export ")) {
                    trimmed = trimmed.substring("export ".length()).trim();
                }
                int eq = trimmed.indexOf('=');
                if (eq <= 0) {
                    continue;
                }
                String key = trimmed.substring(0, eq).trim();
                if (key.equals(name)) {
                    return trimmed.substring(eq + 1).trim();
                }
            }
        } catch (IOException ignored) {
            // fall back to missing-variable SkipException
        }
        return null;
    }

    private static String stripQuotes(String value) {
        String trimmed = value.trim();
        if ((trimmed.startsWith("\"") && trimmed.endsWith("\""))
                || (trimmed.startsWith("'") && trimmed.endsWith("'"))) {
            trimmed = trimmed.substring(1, trimmed.length() - 1).trim();
        }
        return trimmed.isEmpty() ? null : trimmed;
    }

    /** The test account's own repo, from GITHUB_INVITE_REPO (GITHUB_TEST_REPO is used by the other test classes). */
    private String repoPath() {
        String raw = readSetting("GITHUB_INVITE_REPO");
        if (raw == null) {
            throw new SkipException(
                    "GITHUB_INVITE_REPO is not set. Provide it as an environment variable, "
                            + "a JVM -DGITHUB_INVITE_REPO=owner/name property, or in a .env file.");
        }
        String normalized = raw
                .replaceFirst("^https?://github\\.com/", "")
                .replaceFirst("\\.git$", "")
                .replaceAll("^/+|/+$", "");
        if (!normalized.matches("[A-Za-z0-9._-]+/[A-Za-z0-9._-]+")) {
            throw new SkipException(
                    "GITHUB_INVITE_REPO must be owner/name (or a GitHub repo URL), but was: " + raw);
        }
        return "/" + normalized;
    }

    private String invitee() {
        String user = readSetting("GITHUB_INVITEE_USERNAME");
        if (user == null) {
            throw new SkipException(
                    "GITHUB_INVITEE_USERNAME is not set. Provide it as an environment variable, "
                            + "a JVM -DGITHUB_INVITEE_USERNAME=user property, or in a .env file.");
        }
        if (!user.matches("[A-Za-z0-9-]+")) {
            throw new SkipException("GITHUB_INVITEE_USERNAME is invalid: " + user);
        }
        return user;
    }

    private void openAccessSettings() {
        String repo = repoPath();
        String targetPath = repo + "/settings/access";
        System.out.println("[CollaboratorInviteTest] Opening " + Config.BASE_URL + targetPath);
        open(targetPath);

        if (driver().getCurrentUrl().contains("/login")) {
            throw new SkipException(
                    "GitHub redirected to /login when opening " + targetPath);
        }

        if (driver().getCurrentUrl().contains("/sessions/sudo")) {
            handleSudoPrompt(repo);
        }

        if (isNotFoundPage()) {
            throw new SkipException(
                    "The test account cannot open Settings > Collaborators on " + repo.substring(1)
                            + " (404 Not Found - verify the repo exists and the logged-in test account has Admin/Owner access)");
        }
    }

    private void handleSudoPrompt(String repo) {
        String password = readSetting("GITHUB_PASSWORD");
        if (password != null) {
            List<WebElement> passwordFields = visibleElements(driver(), SUDO_PASSWORD);
            if (!passwordFields.isEmpty()) {
                passwordFields.get(0).clear();
                passwordFields.get(0).sendKeys(password);
                List<WebElement> submitButtons = visibleElements(driver(), SUDO_SUBMIT);
                if (!submitButtons.isEmpty()) {
                    submitButtons.get(0).click();
                    try {
                        webWait().until(d -> !d.getCurrentUrl().contains("/sessions/sudo"));
                    } catch (TimeoutException ignored) {
                        // handled below if still on sudo page
                    }
                }
            }
        }
        if (driver().getCurrentUrl().contains("/sessions/sudo")) {
            throw new SkipException(
                    "GitHub requested sudo/2FA confirmation to open " + repo.substring(1) + "/settings/access");
        }
    }

    /** Direct cancel/trash control inside the list row that mentions this user. */
    private static By cancelControlFor(String user) {
        return By.xpath(
                "//*[(self::button or self::summary or self::a) and ("
                        + "(contains(normalize-space(.),'Cancel') and contains(normalize-space(.),'invit'))"
                        + " or (contains(@aria-label,'Cancel') and contains(@aria-label,'invit'))"
                        + " or contains(@aria-label,'Remove')"
                        + " or contains(@aria-label,'Delete')"
                        + " or contains(normalize-space(.),'Cancel invit')"
                        + ")]" + rowMentioning(user));
    }

    /** Fallback button inside the row (e.g. a "..." menu or trash-icon button with @aria-haspopup). */
    private static By rowActionButtonFor(String user) {
        return By.xpath(
                "//*[self::summary or self::button[@aria-haspopup] or self::button]" + rowMentioning(user));
    }

    private static String rowMentioning(String user) {
        return "[ancestor::*[self::li or self::tr or contains(@class,'Box-row')]"
                + "[contains(translate(normalize-space(.),'ABCDEFGHIJKLMNOPQRSTUVWXYZ','abcdefghijklmnopqrstuvwxyz'),'"
                + user.toLowerCase() + "')]]";
    }

    /** Opens the Add people dialog, searches for the user and sends the invite. False if GitHub did not offer it. */
    private boolean sendInvite(String user) {
        firstVisible(ADD_PEOPLE_BUTTON).click();
        WebElement input = firstVisible(INVITE_INPUT);
        input.clear();
        input.sendKeys(user);

        WebElement option;
        try {
            WebDriverWait wait = new WebDriverWait(driver(), Duration.ofSeconds(10));
            wait.ignoring(StaleElementReferenceException.class);
            option = wait.until(d -> {
                for (WebElement e : selectableSuggestions(d)) {
                    if (e.getText().toLowerCase().contains(user.toLowerCase())) {
                        return e;
                    }
                }
                return null;
            });
        } catch (TimeoutException e) {
            System.out.println("[CollaboratorInviteTest] No selectable suggestion matched '" + user + "'");
            return false;
        }

        option.click();
        // GitHub takes a moment after selecting a user to render and enable the "Invite <user>" button.
        pause(2500);

        try {
            WebDriverWait confirmWait = new WebDriverWait(driver(), Duration.ofSeconds(15));
            confirmWait.ignoring(StaleElementReferenceException.class);
            WebElement confirmBtn = confirmWait.until(d -> {
                List<WebElement> buttons = enabledConfirmButtons(d);
                if (!buttons.isEmpty()) {
                    return buttons.get(0);
                }
                ensureRoleSelectedIfPresent(d);
                buttons = enabledConfirmButtons(d);
                return buttons.isEmpty() ? null : buttons.get(0);
            });
            confirmBtn.click();
            return true;
        } catch (TimeoutException e) {
            System.out.println("[CollaboratorInviteTest] Confirm invite button did not appear/enable after selecting '" + user + "'");
            logDialogButtons(driver());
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
        List<WebElement> directCancel = visibleElements(driver(), cancel);
        if (!directCancel.isEmpty()) {
            directCancel.get(0).click();
        } else {
            List<WebElement> rowButtons = visibleElements(driver(), rowActionButtonFor(user));
            if (rowButtons.isEmpty()) {
                throw new SkipException("Could not find a Cancel invite control for " + user);
            }
            // Click the row's action/trash/menu button (last button in the row is the action icon, not the username link).
            rowButtons.get(rowButtons.size() - 1).click();
        }

        // Handle either a confirmation dialog ("Cancel MechonVen's invitation") or an opened "..." dropdown menu.
        try {
            firstVisible(CONFIRM_CANCEL, Duration.ofSeconds(5)).click();
        } catch (TimeoutException noConfirmDialog) {
            List<WebElement> menuCancel = visibleElements(driver(), cancel);
            if (!menuCancel.isEmpty()) {
                menuCancel.get(0).click();
                try {
                    firstVisible(CONFIRM_CANCEL, Duration.ofSeconds(5)).click();
                } catch (TimeoutException ignored) {
                    // canceled directly from menu
                }
            }
        }

        // Wait for the confirmation dialog to close, then wait for the user to leave the access list.
        try {
            webWait().until(d -> visibleElements(d, CONFIRM_CANCEL).isEmpty() ? Boolean.TRUE : null);
        } catch (TimeoutException ignored) {
            // proceed
        }
        try {
            new WebDriverWait(driver(), Duration.ofSeconds(10)).until(d ->
                    d.findElement(By.tagName("body")).getText().toLowerCase()
                            .contains(user.toLowerCase()) ? null : Boolean.TRUE);
        } catch (TimeoutException flashBannerStillShowing) {
            // A "canceled invitation for <user>" banner may still contain the username; reload to verify list is clean.
            openAccessSettings();
            webWait().until(d -> d.findElement(By.tagName("body")).getText().toLowerCase()
                    .contains(user.toLowerCase()) ? null : Boolean.TRUE);
        }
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
        WebElement input = firstVisible(INVITE_INPUT);
        input.clear();
        input.sendKeys(NO_SUCH_USER);
        pause(3000); // give the user search time to answer; there is nothing to wait FOR in a negative case

        assertEquals(selectableSuggestions(driver()).size(), 0,
                "a suggestion was offered for a user that cannot exist");
        assertEquals(enabledConfirmButtons(driver()).size(), 0,
                "an invite button was offered for a user that cannot exist");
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
        System.out.println("[CollaboratorInviteTest] Opening public logged-out check: "
                + Config.BASE_URL + "/octocat/Hello-World/settings/access");
        open("/octocat/Hello-World/settings/access");

        // GitHub answers a logged-out visitor with a 404 (or a sign-in page); settings are never shown.
        assertTrue(driver().getCurrentUrl().contains("/login") || isNotFoundPage(),
                "url was " + driver().getCurrentUrl() + ", title was: " + driver().getTitle());
    }
}