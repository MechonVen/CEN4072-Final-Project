# CEN 4072 Final Project - GitHub Selenium Test Suite

Automated tests for github.com using **Java, Selenium WebDriver 4, TestNG, and Maven**.
Team: Colin Pearson and Jeremias Serrat.

- 8 test classes x at least 5 tests each (4 classes per partner, see `STATUS.md`)
- Login with username + password + **TOTP two-factor code** generated in Java
- Saved, reusable login session so 2FA is done once per run, not once per browser
- TestNG **parallel** execution (4 classes at once), one isolated browser per test

## Requirements

| Tool | Version used |
|---|---|
| JDK | 17 or newer (built with `release 17`; tested on JDK 27) |
| Maven | 3.x (IntelliJ's bundled Maven works) |
| Google Chrome | any current version (tested on 158) |

Dependencies (downloaded by Maven, see `pom.xml`):

- `org.seleniumhq.selenium:selenium-java:4.52.0` (Selenium Manager downloads chromedriver automatically)
- `org.testng:testng:7.12.0`
- `dev.samstevens.totp:totp:1.7.1` (TOTP / RFC 6238 codes)

## Environment variables

Nothing secret is stored in the code or the repo. Set these on your own machine only.

| Variable | Needed for | Description |
|---|---|---|
| `GITHUB_USERNAME` | logged-in tests | Username **or email** of the shared **test** account (not your personal account) |
| `GITHUB_PASSWORD` | logged-in tests | Password of the test account |
| `GITHUB_TOTP_SECRET` | logged-in tests | The base32 **setup key** shown when authenticator-app 2FA was turned on for the test account (spaces are fine) |
| `GITHUB_TEST_REPO` | issue creation test | `owner/name` of a repo the test account can write to |
| `GITHUB_SESSION_FILE` | optional | Where the saved login cookies go (default `.auth/github-session.json`, gitignored) |
| `HEADLESS` | optional | `true` to hide the browsers; by default they open visibly so you can watch |
| `DEMO_PAUSE_MS` | optional | Pause (ms) before and after every click, typing and page load (the element is outlined in red first). Default `500`, `0` turns it off |
| `DEMO_TEST_PAUSE_MS` | optional | Pause (ms) between tests, before each browser closes. Default `1000` |

Windows PowerShell (current window only):

```powershell
$env:GITHUB_USERNAME = "the-test-account"
$env:GITHUB_PASSWORD = "..."
$env:GITHUB_TOTP_SECRET = "..."
```

macOS / Linux / Git Bash:

```bash
export GITHUB_USERNAME=the-test-account GITHUB_PASSWORD=... GITHUB_TOTP_SECRET=...
```

In IntelliJ: Run > Edit Configurations > (TestNG config) > Environment variables.

If the variables are not set, tests that need a login are **skipped** with the reason.
They are never reported as passed.

### Getting the TOTP secret

Settings > Password and authentication > Two-factor authentication > Authenticator app >
"Setup key". If 2FA is already on and nobody saved the key, re-configure the authenticator
app on the test account to get a new key (add it to your phone app too).

## Running the tests

```bash
mvn test                                   # full suite, one test at a time (demo)
mvn test -DsuiteXmlFile=testng-parallel.xml   # same suite, 4 classes in parallel, one per screen corner
mvn test -Dtest=LoginTest                  # one class
mvn test -Dtest=IssuesTest#newIssueRequiresLogin   # one method
```

Reports: `target/surefire-reports/emailable-report.html` and `index.html`.

In IntelliJ: right-click `testng.xml` > Run.

### If GitHub blocks the automated login

GitHub may show a CAPTCHA or email a device-verification code. The suite does **not**
try to get around those. Instead, save a session by hand once:

```bash
mvn test-compile exec:java -Dexec.mainClass=cen4072.framework.ManualSessionSaver
```

A visible Chrome opens; log in to the test account yourself. The cookies are saved to
`.auth/github-session.json` (gitignored; treat it like a password) and every later run
reuses them until GitHub expires the session.

## Project layout

```
src/test/java/cen4072/
  framework/   Config, DriverFactory, BaseTest, GitHubAuth, TotpGenerator,
               SessionStore, AuthSession, ManualSessionSaver
  tests/       LoginTest, RepositorySearchTest, RepositoryNavigationTest, IssuesTest,
               TotpGeneratorTest (+ Jeremias's 4 classes)
testng.xml     suite: parallel="classes" thread-count="4"
PSEUDOCODE.md  pseudocode for the framework and tests
docs/REPORT_DRAFT.md  report draft
STATUS.md      what is done / what is left
```

## Adding a test class

1. Create `src/test/java/cen4072/tests/YourTest.java` that `extends BaseTest`.
2. Use `open("/path")`, `waitFor(locator)`, `textOf(locator)`, `webWait()`.
3. For logged-in tests call `loginOrSkip()` first.
4. Add `<class name="cen4072.tests.YourTest"/>` to `testng.xml`.
