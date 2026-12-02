# Pseudocode - CEN 4072 GitHub Selenium tests

pseudocode for the framework and Colin's 4 test classes. the real code is in
`src/test/java/cen4072/`.

---

## 1. Config (Config.java)

```
FUNCTION env(name):
    value = read the environment variable
    IF its missing or blank: RETURN null
    RETURN value trimmed

username      = env("GITHUB_USERNAME")             // username OR the email works
expectedLogin = username, or null if it has an "@"  // pages show the username not the email
password      = env("GITHUB_PASSWORD")
totpSecret    = env("GITHUB_TOTP_SECRET")
testRepo      = env("GITHUB_TEST_REPO")              // optional, "owner/name"
sessionFile   = env("GITHUB_SESSION_FILE") OR ".auth/github-session.json"
headless      = env("HEADLESS") is "true"   (default = browsers show up)
demoPause     = env("DEMO_PAUSE_MS") OR 1000         // 0 turns the demo pauses off

RULE: passwords/secrets never get hardcoded, printed, logged or committed
```

## 2. making the 2fa codes (TotpGenerator.java)

```
PERIOD = 30 sec, DIGITS = 6, HMAC-SHA1   // RFC 6238

FUNCTION codeAt(secret, unixSeconds, digits):
    IF secret is null or blank: THROW IllegalArgumentException("secret missing")
    take out spaces and dashes, make it uppercase
    IF its not valid base32: THROW IllegalArgumentException("not base32")
    counter = unixSeconds / PERIOD            // whole number division
    RETURN library.generate(secret, counter, digits)   // dev.samstevens.totp
    // error messages never have the secret in them

FUNCTION secondsRemaining():
    RETURN PERIOD - (now % PERIOD)

FUNCTION currentCodeWithMargin(secret):
    IF less than 5 sec left in the window:
        wait for the next 30 sec window   // so the code doesnt expire while we type it
    RETURN codeAt(secret, now, 6)
```

## 3. Logging into github (GitHubAuth.java)

```
FUNCTION submitLoginForm(driver, username, password):
    open https://github.com/login
    wait till the username box shows up
    type username into #login_field
    type password into #password
    click Sign in

FUNCTION login(driver, username, password, totpSecret):
    submitLoginForm(driver, username, password)
    wait (25s max) till ONE of these:
        logged in | error banner | URL has "/sessions/two-factor" | URL has "verified-device"
    IF it timed out:                  RETURN UNEXPECTED_CHALLENGE   // like a captcha, we dont get around it
    IF logged in:                     RETURN SUCCESS                // account has no 2fa
    IF URL has "verified-device":     RETURN DEVICE_VERIFICATION_REQUIRED  // emailed code, not automated
    IF error banner:                  RETURN BAD_CREDENTIALS
    // now were on the 2fa page
    IF no totpSecret:                 RETURN TOTP_REQUIRED_BUT_NO_SECRET
    RETURN submitTotp(driver, currentCodeWithMargin(totpSecret))

FUNCTION submitTotp(driver, code):
    IF not on /sessions/two-factor/app: go there   // switches off passkey/sms
    wait for the code box, IF its not there RETURN UNEXPECTED_CHALLENGE
    type the code
    wait 2.5s, IF still on the 2fa page and Verify is clickable: click Verify
    wait (20s max) till logged in OR error OR device verification
    IF logged in:            RETURN SUCCESS
    IF device verification:  RETURN DEVICE_VERIFICATION_REQUIRED
    RETURN TOTP_REJECTED

FUNCTION loggedInUser(driver):
    RETURN whats in <meta name="user-login">   // "" when logged out
```

## 4. Saving the login so we only do it once (SessionStore.java, AuthSession.java, ManualSessionSaver.java)

```
// happens ONCE per run, the first time a test needs to be logged in
// why: a 2fa code should only get used once, so 4 threads cant all log in at the same time
SYNCHRONIZED FUNCTION getCookies():
    IF we already tried: RETURN the saved cookies (can be null)
    tried = true
    browser = new Chrome
    TRY:
        saved = read the cookie file (.auth/github-session.json)
        IF saved exists AND using it shows the right user on github:
            cookies = saved; RETURN
        IF no username or password:
            reason = "credentials not set"; RETURN
        outcome = login(browser, username, password, totpSecret)
        IF outcome == SUCCESS:
            cookies = all the browser cookies
            write them to the cookie file (gitignored)
        ELSE:
            reason = outcome + a hint
    FINALLY:
        browser.quit()

FUNCTION loginOrSkip(driver):           // the logged in tests call this
    cookies = getCookies()
    IF cookies is null: SKIP the test w the reason      // never counts as a pass
    open github.com, delete cookies, add each saved cookie, refresh
    IF not logged in: SKIP ("saved session rejected")

// what we actually use for the demo, also the backup if github shows a captcha or emails a code:
PROGRAM ManualSessionSaver:
    open a Chrome you can see on /login
    a person logs in by hand (does whatever github asks)
    wait up to 5 min till logged in
    save the cookies to the cookie file
    // everyone who runs the tests does this once on their own computer
```

## 5. Starting and closing the browsers (DriverFactory.java, BaseTest.java, DemoListener.java)

```
threadDriver = ThreadLocal<WebDriver>       // one browser per thread

FUNCTION newChrome(headless):
    options = ChromeOptions
    IF headless: add "--headless=new"
    window 1400x1000, english, no notifications
    driver = new ChromeDriver(options)      // selenium manager finds chromedriver
    page load timeout 45s, implicit wait 0 (only explicit waits)
    RETURN driver

BEFORE EACH TEST:
    original = newChrome(headless)
    corner = this threads corner (0-3, each thread gets one the first time)
    move + resize the window to that quarter of the screen   // 4 browsers, one per corner
    driver = wrap original w DemoListener                     // demo pauses, see below
    threadDriver.set(driver)

DEMO LISTENER (so you can actually follow the demo, DEMO_PAUSE_MS default 1000, 0 = off):
    BEFORE a click or typing: red outline on the element, scroll to it, pause
    AFTER a click, typing, page load or refresh: pause
    finding elements does NOT pause (the waits look for stuff a bunch of times a second)
    AFTER EACH TEST, before closing: pause so the last page stays up

AFTER EACH TEST (always runs, even if the test failed):
    driver = threadDriver.get()
    IF theres a driver:
        TRY driver.quit() FINALLY threadDriver.remove()

FUNCTION webWait():
    RETURN WebDriverWait(20s) that ignores StaleElementReferenceException
    // github redraws parts of the page after it loads so the wait just tries again

FUNCTION textOf(locator):      wait till its visible, RETURN its text
FUNCTION attributeOf(locator): wait till its found, RETURN the attribute
FUNCTION textsOf(locator):     wait till theres at least one, RETURN all the texts
FUNCTION isNotFoundPage():     RETURN title has "not found" in it
```

## 6. Running in parallel (testng.xml)

```
SUITE parallel = "classes", thread-count = 4
    each test class gets its own thread
    up to 4 classes run at once
    tests inside one class go one after another on that thread
    every test still gets its own new browser (section 5) in a ThreadLocal
    so 2 tests never share a WebDriver
    the shared login (section 4) is synchronized so it only happens once
```

## 7. Asserts and errors (every test)

```
FOR every test:
    use explicit waits for whatever we expect (url, title, element, text)
    THEN assert the exact result w a message that shows what we actually got
        like assertTrue(isNotFoundPage(), "title was: " + title)

    IF a wait times out:           testng marks it FAILED w the timeout message
    IF an assert fails:            testng marks it FAILED w the message
    IF a login/env var is missing: throw SkipException(reason) -> SKIPPED, not passed
    after the test the browser always closes (alwaysRun = true)

    negative tests use a fake username so they never lock out a real account
    error messages never have passwords or the 2fa secret in them
```

---

## 8. Class 1: LoginTest

```
TEST loginPageShowsRequiredFields (positive):
    open /login
    ASSERT username box is visible and enabled
    ASSERT password box type == "password"
    ASSERT Sign in button shows, title has "Sign in to GitHub"

TEST invalidCredentialsShowError (negative):
    submitLoginForm("cen4072fakeUser", "wrong-password12")
    wait till the error banner shows
    ASSERT it says "Incorrect username or password"
    ASSERT not logged in

TEST emptyFormIsNotSubmitted (boundary):
    open /login, click Sign in w nothing typed
    ASSERT the username box fails the browsers required check
    ASSERT still on /login, not logged in

TEST protectedPageRedirectsToLogin (negative):
    open /settings/profile logged out
    wait till URL has /login
    ASSERT URL has return_to= pointing back to settings, not logged in

TEST authenticatedSessionMatchesTestAccount (positive, needs the login):
    loginOrSkip()
    open /settings/profile
    ASSERT logged in
    IF GITHUB_USERNAME is a username (not the email): ASSERT logged in user == that

TEST invalidTotpCodeIsRejected (negative, needs the login + the 2fa key):
    IF login or key missing: SKIP
    make sure the shared login happens first (so they dont race)
    submit the right username + password
    IF not on the 2fa page: SKIP w the URL
    outcome = submitTotp("000000")
    ASSERT outcome == TOTP_REJECTED, not logged in
```

## 9. Class 2: RepositorySearchTest (logged out, only reads stuff)

```
FUNCTION search(query): open /search?q=<query>&type=repositories
RESULT_ITEMS = the rows inside [data-testid=results-list]

TEST searchReturnsRelevantResults (positive):
    search("selenium")
    results = textsOf(RESULT_ITEMS)
    ASSERT theres results AND one of them is "SeleniumHQ/selenium"

TEST nonsenseQueryReturnsNoResults (negative):
    search("zzqxv8732kjhqwpmnbx11")
    wait till the page says "did not match" or theres no list
    ASSERT 0 result rows

TEST languageQualifierFiltersResults (positive):
    search("selenium language:java")
    FOR EACH row: ASSERT it says "Java"

TEST clickingResultOpensRepository (positive):
    search("selenium"), href = first result link
    click it (keep trying if the row reloads)
    ASSERT URL == href AND title has the repo name

TEST longSpecialCharacterQueryHandledGracefully (boundary):
    search(250 letters + "<b id=\"cen4072probe\">x</b>" + quotes + "&")
    ASSERT not a 404 and no "error" in the title
    ASSERT theres no element w id "cen4072probe"   // search text didnt turn into html
TEST emptyQueryShowsNoResultsList (boundary):
    search("")
    ASSERT no results list, not a 404
```

## 10. Class 3: RepositoryNavigationTest (SeleniumHQ/selenium, only reads stuff)

```
TEST repoHomeShowsReadme (positive):
    open /SeleniumHQ/selenium
    readme = wait till the README has text
    ASSERT title has "SeleniumHQ/selenium" AND readme has "Selenium"

TEST branchPickerShowsDefaultBranch (positive):
    open repo
    ASSERT branch button aria-label == "trunk branch"

TEST openingFolderAndFileShowsContents (positive):
    open repo, click the visible ".github" folder link
    wait till URL has /tree/trunk/.github and title has ".github"
    open the folder, pick the first visible .md or .yml file, click it
    wait till URL has /blob/trunk/.github/
    ASSERT URL ends w the file name           // proves the click worked
    reload the page                           // github sometimes never finishes drawing the file
    wait till title has the file name
    ASSERT the "Raw" button shows (only file pages have it)

TEST issuesTabNavigatesToIssueList (positive):
    open repo, click the Issues tab
    wait till URL has /issues and title has "Issues"
    ASSERT title starts w "Issues"

TEST nonexistentRepositoryShows404 (negative):
    open /cen4072-no-owner-zz91/no-repo-zz91
    ASSERT isNotFoundPage()

TEST nonexistentBranchShows404 (boundary):
    open repo /tree/no-such-branch-zz91
    ASSERT isNotFoundPage() AND it didnt just go back to the repo home page
```

## 11. Class 4: IssuesTest (octocat/Hello-World public repo)

```
FUNCTION issueHrefs(): wait till theres at least one issue link, RETURN all the links

TEST issueListShowsIssues (positive):
    open /octocat/Hello-World/issues
    ASSERT at least one issue AND the first link goes to /octocat/Hello-World/issues/

TEST closedFilterListsClosedIssues (positive):
    open issues w "is:issue is:closed"
    open the first one
    ASSERT the state badge is NOT "Open"    // github says "Done" or "Not planned"

TEST noMatchSearchShowsEmptyState (negative):
    open issues w "is:issue zzqxv8732kjhqwpmnbx11"
    wait till it says "No results matched your search"
    ASSERT 0 issue rows

TEST openingIssueShowsMatchingTitle (positive):
    listTitle = text of the first issue, click it
    wait till URL is /issues/<number>
    ASSERT the issue page title == listTitle

TEST nonexistentIssueShows404 (boundary):
    open /octocat/Hello-World/issues/999999999
    ASSERT isNotFoundPage()

TEST newIssueRequiresLogin (negative):
    open /octocat/Hello-World/issues/new logged out
    ASSERT it sends you to /login w return_to

TEST loggedInUserCanCreateIssue (positive, needs the login + GITHUB_TEST_REPO):
    IF no GITHUB_TEST_REPO: SKIP
    loginOrSkip()
    open /<testRepo>/issues/new, type a unique title, click Create
    wait till URL is /issues/<number>
    ASSERT the issue page title == our title
```
