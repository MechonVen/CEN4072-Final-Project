# STATUS (updated Mon Nov 30 2026, night)

Branch: `colin/auth-and-tests` (not merged into `main`, so nothing of Jeremias's is touched).

## Who does what

**Colin's 4 classes (DONE, in this branch):**

1. `LoginTest`: login + TOTP 2FA (6 tests)
2. `RepositorySearchTest`: repo search (6 tests)
3. `RepositoryNavigationTest`: README, branches, files, tabs, 404s (6 tests)
4. `IssuesTest`: issue list, filters, open issue, access control, create issue (7 tests)

Plus `TotpGeneratorTest` (5 unit tests for the 2FA code generator; supporting, not one of the 8).

**Jeremias's 4 classes (TODO):** each needs at least 5 tests. These follow the plan from our
11/23 meeting (the first test is inviting the dummy account to a repo):

1. `CollaboratorInviteTest`: invite the test user to a repo you own; invite a username that
   does not exist (error); invite someone already invited (error/duplicate); pending invite
   is listed; cancel the invite. (Needs the repo OWNER logged in. The test account must own the
   repo, or run these with a session saved for the owner.)
2. `PullRequestTest`: PR list loads; open/closed filter; open a PR and check the Files changed
   tab; PR number 999999999 is 404; logged-out "New pull request" / compare needs login.
3. `StarWatchForkTest`: star count shows on a public repo; logged-out Star redirects to login;
   logged-in star then unstar toggles; Watch menu options appear; fork page needs login.
4. `ProfileSettingsTest`: public profile shows username; Repositories tab; nonexistent user is
   404; logged-in Settings profile shows the Name field; bio over 160 characters (boundary).

## Verified results (Colin's machine, actually run)

`mvn test`, Chrome 158 headless, JDK 27: **30 tests: 27 passed, 0 failed, 3 skipped.**
Passed 5 runs in a row (Nov 30) and 4 more (Dec 1). Parallel confirmed (classes start at the same second in the report).

The 3 skips are the tests that need the test account's login (env vars not set on Colin's machine):
`authenticatedSessionMatchesTestAccount`, `invalidTotpCodeIsRejected`, `loggedInUserCanCreateIssue`.

## What is NOT done yet

1. **Real login not run yet.** The test account login was shared between us by email (never put it in the
   repo). Set it in your own terminal and run `mvn test -Dtest=LoginTest` (README > Environment variables).
   GitHub accepts the account's email in `GITHUB_USERNAME`. Unknown: whether the GitHub password matches the
   email account's password, and whether the GitHub account has authenticator-app 2FA (if it does, its
   **setup key** goes in `GITHUB_TOTP_SECRET`; if GitHub emails a device code instead, use ManualSessionSaver).
2. Jeremias's 4 classes (above).
3. Uncomment those 4 classes in `testng.xml`.
4. Report: fill in the TODO parts of `docs/REPORT_DRAFT.md`, paste code in the appendix,
   convert to Word/PDF. PowerPoint and the narrated screen recording.
5. Merge this branch into `main` and **make the repo PUBLIC before submitting** (Dr. D has to see it).

## How Jeremias can continue

```bash
git fetch
git checkout colin/auth-and-tests          # or merge it into main first
mvn test                                    # should be 27 pass / 3 skip without credentials
```

Then set the test account variables (README.md > Environment variables) and run
`mvn test -Dtest=LoginTest`. Expected: all 6 pass. If GitHub shows a CAPTCHA or emails a
device code, run the manual session saver once (README.md > "If GitHub blocks the automated
login") and re-run.

To write a class: copy the pattern in `IssuesTest` (extend `BaseTest`, use `open()`,
`textOf()`, `webWait()`, and call `loginOrSkip()` for logged-in tests), then add it to
`testng.xml`. Add pseudocode for it to `PSEUDOCODE.md` (sections 8 to 11 show the format).

Never commit `.auth/` (saved login cookies) or any password/secret. `.gitignore` already
blocks `.auth/`, `.env`, and `target/`.

## Due dates

- Presentation + live demo: **Wed Dec 2, 10:00 AM, SH127** (Group 5, all members, whole session)
- Individual Canvas submissions (PPT, report with full code, narrated recording): Wed Dec 2, 11:59 PM
