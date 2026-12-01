# Automated Testing of GitHub with Selenium WebDriver and TestNG

CEN 4072 Software Testing, Final Project (Group 5)
Colin Pearson and Jeremias Serrat
Repository: https://github.com/MechonVen/CEN4072-Final-Project

DRAFT. Colin's sections are filled in with real results. Jeremias's sections are marked TODO.
Full code goes in the appendix before submitting (the course requires it).

## 1. Introduction

GitHub is the website most developers use to host code, track issues, and review pull
requests. Because so many teams depend on it, it is a good real-world target for
automated, black-box functional testing. This project uses Selenium WebDriver to drive a
real Chrome browser against github.com, and TestNG to organize, run, and report the tests.

Objectives:

1. Automate sign-in, including two-factor authentication (2FA), for a dedicated test account.
2. Build 8 test classes with at least 5 test methods each (40+ tests), covering positive,
   negative, and boundary cases.
3. Run the test classes in parallel with TestNG while keeping every browser isolated.

## 2. Tools and setup

| Tool | Purpose |
|---|---|
| Java 17+ and Maven | Language and build/dependency management (`pom.xml`) |
| Selenium WebDriver 4.52 | Drives Chrome; Selenium Manager downloads the right chromedriver |
| TestNG 7.12 | Test annotations, assertions, skip handling, parallel runs, HTML reports |
| dev.samstevens.totp 1.7.1 | Generates RFC 6238 TOTP codes, the same 6-digit codes an authenticator app shows |
| Google Chrome | Browser under test (visible by default so the demo shows it; `HEADLESS=true` hides it) |

A throwaway GitHub account was created only for testing, so no personal account is used.
Its username, password, and TOTP secret are read from environment variables and are never
written into the code, the logs, or the repository.

## 3. Framework design

- **DriverFactory**: creates one ChromeDriver per test and stores it in a `ThreadLocal`, so
  each thread only ever sees its own browser.
- **BaseTest**: every test class extends it. `@BeforeMethod` opens a new browser and
  `@AfterMethod(alwaysRun = true)` always closes it, even after a failure. It also provides
  explicit-wait helpers that retry when GitHub re-renders part of a page.
- **GitHubAuth**: fills the login form, detects the 2FA page, types the TOTP code, and
  reports the outcome (success, bad credentials, wrong code, device verification, or an
  unexpected challenge such as a CAPTCHA).
- **TotpGenerator**: turns the base32 setup key into the current 6-digit code. If fewer than
  5 seconds are left in the 30 second window, it waits for the next window so the code does
  not expire while being submitted.
- **AuthSession / SessionStore**: logs in **once** per suite run and saves the session
  cookies. Every parallel browser loads those cookies instead of doing its own 2FA login.
  This matters because a TOTP code is meant to be used once, so four threads logging in at
  the same moment would conflict. If a saved session is still valid, no login is needed.
- **ManualSessionSaver**: if GitHub ever shows a CAPTCHA or emails a device-verification
  code, the suite does not try to get past it. A person logs in once in a visible browser
  and the session is saved for the automated runs.

Pseudocode for all of this is in `PSEUDOCODE.md`.

## 4. Test design

Each class mixes positive tests (the feature works), negative tests (bad input or no
permission is handled correctly), and boundary tests (empty, very long, or out-of-range input).

### 4.1 Colin's classes

| Class | Tests | Positive | Negative | Boundary |
|---|---|---|---|---|
| LoginTest | 6 | login page fields; logged-in session is the test account | wrong credentials; logged-out Settings redirects; wrong TOTP code rejected | empty form blocked |
| RepositorySearchTest | 6 | relevant results; `language:java` filter; clicking a result | nonsense query returns nothing | 250+ character query with HTML/quotes; empty query |
| RepositoryNavigationTest | 6 | README shown; default branch; folder then file view; Issues tab | nonexistent repo 404 | nonexistent branch 404 |
| IssuesTest | 7 | issue list; closed filter; issue title matches; create issue (logged in) | empty search state; New issue needs login | issue number 999999999 is 404 |

Plus `TotpGeneratorTest` (5 unit tests, no browser) that checks the TOTP code generator
against the official RFC 6238 test vectors, the 30 second window edge, leading zeros, setup
keys typed with spaces, and invalid secrets.

### 4.2 Jeremias's classes (TODO)

TODO: CollaboratorInviteTest, PullRequestTest, StarWatchForkTest, ProfileSettingsTest.

## 5. Parallel execution

`testng.xml` uses `parallel="classes" thread-count="4"`, so up to four test classes run at
once. In the run reports, browsers from different classes start at the same second and their
run times overlap, which confirms the classes really run in parallel. Isolation comes from
the `ThreadLocal` driver plus a new browser per test method. The one shared resource, the
login session, is created inside a `synchronized` method so it happens only once.

A full run of Colin's classes takes about 32 to 40 seconds in parallel.

## 6. Results (actual, Nov 30 2026, Colin's machine)

Command: `mvn test`. Chrome 158, headless, JDK 27.

| Class | Passed | Failed | Skipped |
|---|---|---|---|
| LoginTest | 5 | 0 | 1 |
| RepositorySearchTest | 6 | 0 | 0 |
| RepositoryNavigationTest | 6 | 0 | 0 |
| IssuesTest | 6 | 0 | 1 |
| TotpGeneratorTest | 5 | 0 | 0 |
| **Total** | **28** | **0** | **2** |

The suite passed 5 times in a row after the stability fixes below, and 4 more times in a row on Dec 1 after the last fix.

The 3 skipped tests need the test account's credentials, which were not set on the machine
used for this run: `authenticatedSessionMatchesTestAccount`, `invalidTotpCodeIsRejected`,
and `loggedInUserCanCreateIssue`. TestNG reports them as SKIPPED with the reason. They are
not counted as passing. TODO: re-run with the credentials set and update this table.

### 6.1 Problems found and fixed while running the tests

1. **Stale elements.** GitHub's pages render, then re-render parts of the page (issue lists,
   search results, README, branch button). Reading an element found before the re-render
   threw `StaleElementReferenceException`. Fix: all waits ignore stale elements and retry,
   and text/attributes are read inside the wait.
2. **Title updates late.** Clicking a tab changes the URL right away, but the tab title
   updates a moment later. Fix: wait for the title as well as the URL.
3. **File view does not always finish.** After clicking a file, the URL changes to the file
   view, but GitHub's in-page navigation sometimes keeps the folder's title or never finishes
   drawing the file. That is GitHub behavior, not a test bug. The test checks the URL (which
   proves the click worked), then reloads and checks the file page's title and "Raw" button.
4. **Hidden duplicate links.** The file list has a hidden mobile copy of every link, so the
   tests pick the visible one.
5. **Closed issue label.** GitHub labels closed issues "Done" (completed) or "Not planned",
   not "Closed", so the test asserts the state is not "Open".
6. **Link far down the page.** The README.md entry is far down the page and could not be
   clicked reliably in headless Chrome. The test now uses the `.github` folder near the top
   of the list and then opens a file inside it.

## 7. Limitations

- Tests run against the live github.com site, so a GitHub UI change can break locators.
  Locators prefer stable `data-testid`, `id`, and `aria-label` attributes to reduce this.
- Read-only tests use public repos (SeleniumHQ/selenium, octocat/Hello-World) whose
  content can change. Assertions check structure, not exact counts.
- The 2FA login has not yet been run against the real test account (credentials were not
  available on the machine at the time of this draft).
- GitHub may require a CAPTCHA or emailed device code for new devices. This is
  intentionally not bypassed; a one-time manual session save is the supported workaround.
- Only Chrome is tested.

## 8. Conclusion

TODO after the final run: summary of results, what we learned (explicit waits, handling
dynamic pages, parallel isolation, keeping secrets out of the repo).

## Appendix: full source code

TODO: paste the final code from `src/test/java` and `testng.xml`/`pom.xml` here.
