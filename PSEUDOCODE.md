# Pseudocode - CEN 4072 GitHub Selenium Test Suite

Readable pseudocode for the framework and Colin's four test classes. Code lives in
`src/test/java/cen4072/`.

---

## 1. Configuration (Config.java)

```
FUNCTION env(name):
    value = read environment variable name
    IF value is missing or blank: RETURN null
    RETURN trimmed value

username      = env("GITHUB_USERNAME")             // username OR email
expectedLogin = username, or null if it contains "@"  // pages show the username, not the email
password      = env("GITHUB_PASSWORD")
totpSecret    = env("GITHUB_TOTP_SECRET")
testRepo      = env("GITHUB_TEST_REPO")              // optional "owner/name"
sessionFile   = env("GITHUB_SESSION_FILE") OR ".auth/github-session.json"
headless      = env("HEADLESS") is "true"   (default: browsers are visible)

RULE: credentials are never hardcoded, printed, logged, or committed.
```

## 2. TOTP code generation (TotpGenerator.java)

```
CONSTANT PERIOD = 30 seconds, DIGITS = 6, ALGORITHM = HMAC-SHA1   // RFC 6238

FUNCTION codeAt(secret, unixSeconds, digits):
    IF secret is null or blank: THROW IllegalArgumentException("secret missing")
    secret = remove spaces and dashes from secret, convert to uppercase
    IF secret is not valid base32: THROW IllegalArgumentException("not base32")
    counter = unixSeconds / PERIOD            // integer division
    RETURN library.generate(secret, counter, digits)   // dev.samstevens.totp
    // error messages never include the secret

FUNCTION secondsRemaining():
    RETURN PERIOD - (now % PERIOD)

FUNCTION currentCodeWithMargin(secret):
    IF secondsRemaining() < 5:
        WAIT until the next 30 second window starts
    RETURN codeAt(secret, now, 6)
```

## 3. GitHub authentication (GitHubAuth.java)

```
FUNCTION submitLoginForm(driver, username, password):
    open https://github.com/login
    WAIT until username field is visible
    type username into #login_field
    type password into #password
    click "Sign in"

FUNCTION login(driver, username, password, totpSecret):
    submitLoginForm(driver, username, password)
    WAIT (max 25s) until ONE OF:
        logged in | error banner shown | URL has "/sessions/two-factor" | URL has "verified-device"
    IF timed out:                     RETURN UNEXPECTED_CHALLENGE   // e.g. CAPTCHA; not bypassed
    IF logged in:                     RETURN SUCCESS                // account has no 2FA
    IF URL has "verified-device":     RETURN DEVICE_VERIFICATION_REQUIRED  // emailed code; not automated
    IF error banner:                  RETURN BAD_CREDENTIALS
    // on the 2FA page
    IF totpSecret is null:            RETURN TOTP_REQUIRED_BUT_NO_SECRET
    RETURN submitTotp(driver, currentCodeWithMargin(totpSecret))

FUNCTION submitTotp(driver, code):
    IF not on /sessions/two-factor/app: open /sessions/two-factor/app   // switch from passkey/SMS
    WAIT for the authenticator code field; IF missing RETURN UNEXPECTED_CHALLENGE
    type code
    pause 2.5s; IF still on 2FA page AND Verify button enabled: click Verify
    WAIT (max 20s) until logged in OR error OR device verification
    IF logged in:            RETURN SUCCESS
    IF device verification:  RETURN DEVICE_VERIFICATION_REQUIRED
    RETURN TOTP_REJECTED

FUNCTION loggedInUser(driver):
    RETURN content of <meta name="user-login">   // "" when logged out
```

## 4. Reusable session (SessionStore.java, AuthSession.java, ManualSessionSaver.java)

```
// Done ONCE per suite run, the first time any test needs to be logged in.
// Reason: a TOTP code should only be used once, so parallel threads must not all log in.
SYNCHRONIZED FUNCTION getCookies():
    IF already attempted: RETURN cached cookies (may be null)
    attempted = true
    browser = new Chrome
    TRY:
        saved = read cookie file (.auth/github-session.json)
        IF saved exists AND applying it makes GitHub show the expected user:
            cookies = saved; RETURN
        IF username or password missing:
            reason = "credentials not set"; RETURN
        outcome = login(browser, username, password, totpSecret)
        IF outcome == SUCCESS:
            cookies = all browser cookies
            write cookies to the cookie file (gitignored)
        ELSE:
            reason = outcome + hint
    FINALLY:
        browser.quit()

FUNCTION loginOrSkip(driver):           // called by authenticated tests
    cookies = getCookies()
    IF cookies is null: SKIP test with reason       // never reported as passed
    open github.com, delete cookies, add each saved cookie, refresh
    IF not logged in: SKIP test ("saved session rejected")

// Fallback when GitHub shows a CAPTCHA or emailed device code:
PROGRAM ManualSessionSaver:
    open a VISIBLE Chrome on /login
    a person logs in by hand (including any challenge)
    WAIT up to 5 minutes until logged in
    save cookies to the cookie file
```

## 5. WebDriver initialization and cleanup (DriverFactory.java, BaseTest.java)

```
threadDriver = ThreadLocal<WebDriver>       // one browser per thread

FUNCTION newChrome(headless):
    options = ChromeOptions
    IF headless: add "--headless=new"
    add window size 1400x1000, language en-US, no notifications
    driver = new ChromeDriver(options)      // Selenium Manager finds chromedriver
    set page load timeout 45s, implicit wait 0 (explicit waits only)
    RETURN driver

BEFORE EACH TEST METHOD:
    original = newChrome(Config.headless)
    corner = this thread's corner (0..3, handed out once per thread)
    move/resize original to that quarter of the screen   // 4 parallel browsers, one per corner
    driver = wrap original with DemoListener             // demo pauses, see below
    threadDriver.set(driver)

DEMO LISTENER (makes the live demo easy to follow; DEMO_PAUSE_MS, default 1000, 0 = off):
    BEFORE click or typing: outline the element in red, scroll it into view, pause
    AFTER click, typing, page load or refresh: pause
    finding elements is NOT paused (waits look for elements many times a second)
    AFTER EACH TEST, before closing the browser: pause so the last page stays up

AFTER EACH TEST METHOD (always runs, even after a failure):
    driver = threadDriver.get()
    IF driver exists:
        TRY driver.quit() FINALLY threadDriver.remove()

FUNCTION webWait():
    RETURN WebDriverWait(20s) that ignores StaleElementReferenceException
    // GitHub re-renders parts of pages after load; the wait just retries

FUNCTION textOf(locator):      RETURN WAIT until element visible, then its text
FUNCTION attributeOf(locator): RETURN WAIT until element found, then the attribute
FUNCTION textsOf(locator):     RETURN WAIT until at least one match, then all texts
FUNCTION isNotFoundPage():     RETURN page title contains "not found"
```

## 6. Parallel execution (testng.xml)

```
SUITE parallel = "classes", thread-count = 4
    each test CLASS is assigned to a worker thread
    up to 4 classes run at the same time
    methods inside one class run one after another on that class's thread
    every method still gets its own new browser (section 5), held in a ThreadLocal,
    so no two tests ever share a WebDriver
    the shared login (section 4) is synchronized so it happens only once
```

## 7. Assertions and error handling (all tests)

```
FOR every test:
    use explicit waits for the condition we expect (URL, title, element, text)
    THEN assert the exact expected result with a message that shows the actual value
        e.g. assertTrue(isNotFoundPage(), "title was: " + title)

    IF a wait times out:            TestNG marks the test FAILED with the timeout message
    IF an assertion fails:          TestNG marks the test FAILED with the message
    IF a required credential/env var is missing:
                                    throw SkipException(reason)  -> test is SKIPPED, not passed
    AFTER the test, the browser is always closed (alwaysRun = true)

    Negative tests use a username that does not exist, so they never lock a real account.
    Error messages never contain passwords or the TOTP secret.
```

---

## 8. Class 1: LoginTest

```
TEST loginPageShowsRequiredFields (positive):
    open /login
    ASSERT username field visible and enabled
    ASSERT password field type == "password"
    ASSERT Sign in button visible; title contains "Sign in to GitHub"

TEST invalidCredentialsShowError (negative):
    submitLoginForm("cen4072-nonexistent-user-zz91", "wrong-password-123")
    WAIT until error banner visible
    ASSERT error text contains "Incorrect username or password"
    ASSERT not logged in

TEST emptyFormIsNotSubmitted (boundary):
    open /login, click Sign in with both fields empty
    ASSERT username field fails HTML5 validity check
    ASSERT URL still ends with /login; not logged in

TEST protectedPageRedirectsToLogin (negative):
    open /settings/profile while logged out
    WAIT until URL contains /login
    ASSERT URL has return_to= pointing back to settings; not logged in

TEST authenticatedSessionMatchesTestAccount (positive, needs credentials):
    loginOrSkip()
    open /settings/profile
    ASSERT logged in
    IF GITHUB_USERNAME is a username (not an email): ASSERT logged-in user == it

TEST invalidTotpCodeIsRejected (negative, needs credentials + TOTP secret):
    IF credentials or secret missing: SKIP
    make sure the shared session is created first (avoid racing it)
    submit correct username + password
    IF not on the 2FA page: SKIP with the URL path
    outcome = submitTotp("000000")
    ASSERT outcome == TOTP_REJECTED; not logged in
```

## 9. Class 2: RepositorySearchTest (logged out, read-only)

```
FUNCTION search(query): open /search?q=<query>&type=repositories
RESULT_ITEMS = rows inside [data-testid=results-list]

TEST searchReturnsRelevantResults (positive):
    search("selenium")
    results = textsOf(RESULT_ITEMS)
    ASSERT results not empty AND contain "SeleniumHQ/selenium"

TEST nonsenseQueryReturnsNoResults (negative):
    search("zzqxv8732kjhqwpmnbx11")
    WAIT until page says "did not match" or list is absent
    ASSERT zero result rows

TEST languageQualifierFiltersResults (positive):
    search("selenium language:java")
    FOR EACH result row: ASSERT row text contains "Java"

TEST clickingResultOpensRepository (positive):
    search("selenium"); href = first result link
    click it (retry if the row re-renders)
    ASSERT URL == href AND title contains the repo name

TEST longSpecialCharacterQueryHandledGracefully (boundary):
    search(250 letters + "<b id=\"cen4072probe\">x</b>" + quotes + "&")
    ASSERT not a 404 and title has no "error"
    ASSERT no element with id "cen4072probe" exists (query not rendered as HTML)

TEST emptyQueryShowsNoResultsList (boundary):
    search("")
    ASSERT no results list; not a 404
```

## 10. Class 3: RepositoryNavigationTest (SeleniumHQ/selenium, read-only)

```
TEST repoHomeShowsReadme (positive):
    open /SeleniumHQ/selenium
    readme = WAIT until README article has text
    ASSERT title contains "SeleniumHQ/selenium" AND readme contains "Selenium"

TEST branchPickerShowsDefaultBranch (positive):
    open repo
    ASSERT branch button aria-label == "trunk branch"

TEST openingFolderAndFileShowsContents (positive):
    open repo; click the visible ".github" folder link
    WAIT URL contains /tree/trunk/.github and title contains ".github"
    open the folder; pick the first visible .md or .yml file; click it
    WAIT URL contains /blob/trunk/.github/
    ASSERT URL ends with the file name            // proves the click navigated
    reload the page                                // in-page view sometimes never finishes drawing
    WAIT title contains the file name
    ASSERT the "Raw" button is visible (only file views have it)

TEST issuesTabNavigatesToIssueList (positive):
    open repo; click the Issues tab
    WAIT URL contains /issues and title contains "Issues"
    ASSERT title starts with "Issues"

TEST nonexistentRepositoryShows404 (negative):
    open /cen4072-no-owner-zz91/no-repo-zz91
    ASSERT isNotFoundPage()

TEST nonexistentBranchShows404 (negative/boundary):
    open repo /tree/no-such-branch-zz91
    ASSERT isNotFoundPage() AND did not fall back to the repo home page
```

## 11. Class 4: IssuesTest (octocat/Hello-World public repo)

```
FUNCTION issueHrefs(): WAIT until at least one issue title link, RETURN all hrefs

TEST issueListShowsIssues (positive):
    open /octocat/Hello-World/issues
    ASSERT at least one issue AND first link points to /octocat/Hello-World/issues/

TEST closedFilterListsClosedIssues (positive):
    open issues with query "is:issue is:closed"
    open the first issue
    ASSERT the state badge is NOT "Open"    // GitHub shows "Done"/"Closed"/"Not planned"

TEST noMatchSearchShowsEmptyState (negative):
    open issues with query "is:issue zzqxv8732kjhqwpmnbx11"
    WAIT until "No results matched your search"
    ASSERT zero issue rows

TEST openingIssueShowsMatchingTitle (positive):
    listTitle = text of first issue in list; click it
    WAIT URL matches /issues/<number>
    ASSERT issue page title == listTitle

TEST nonexistentIssueShows404 (negative/boundary):
    open /octocat/Hello-World/issues/999999999
    ASSERT isNotFoundPage()

TEST newIssueRequiresLogin (negative):
    open /octocat/Hello-World/issues/new while logged out
    ASSERT redirected to /login with return_to

TEST loggedInUserCanCreateIssue (positive, needs credentials + GITHUB_TEST_REPO):
    IF GITHUB_TEST_REPO missing: SKIP
    loginOrSkip()
    open /<testRepo>/issues/new; type unique title; click Create
    WAIT URL matches /issues/<number>
    ASSERT issue page title == the unique title
```
