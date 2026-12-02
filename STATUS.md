# STATUS (updated Tue Dec 1 2026, night)

Branch: `colin/auth-and-tests` (not merged into `main`, so nothing of Jeremias's is touched).

## Tonight (Dec 1) - what's left

**Report split** (Word doc, comments on each heading say who writes it):
- Colin: 1 Intro, 2 Tools and Setup, 3 Framework Design, 4.1 his classes, 6 Results
- Jeremias: 4 intro paragraph, 4.2 his classes, 5 Parallel Execution, 6.1 Problems Found and Fixed, 7 Limitations, 8 Conclusion
- the code appendix is already in the doc (current code, 16 files). add Jeremias's 4 classes to it once they're pushed

**Before 10 AM Wed:**
1. Jeremias pushes his 4 classes and uncomments them in `testng.xml`
2. merge `colin/auth-and-tests` into `main`
3. make the repo PUBLIC (Jeremias owns it: Settings > General > Danger Zone > Change visibility)
4. whoever demos runs ManualSessionSaver once on that laptop, then `mvn test`

**Canvas (each of us, "Final Project Presentation"):** PowerPoint, report with full code appendix, voiced screen recording.
Dr. D's email says due tonight; Canvas locks Wed 12/2 11:59 PM.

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

`mvn test`, Chrome 158, JDK 27, logged in to the real test account (CenFinalProject) through a saved session:
**30 tests: 28 passed, 0 failed, 2 skipped** (Dec 1 evening). Parallel confirmed (classes start at the same second in the report).

The 2 skips:
- `invalidTotpCodeIsRejected`: needs `GITHUB_TOTP_SECRET`. We log in by hand once instead (ManualSessionSaver), so no 2FA key is set up.
- `loggedInUserCanCreateIssue`: needs `GITHUB_TEST_REPO` (a repo the test account can write to).

Browsers now open visibly by default so the demo shows them. Set `HEADLESS=true` to hide them.
Demo mode (Dec 1): each of the 4 parallel browsers snaps to its own corner of the screen, and every click,
typing and page load gets a red outline and a 1 sec pause (`DEMO_PAUSE_MS`, default 1000, 0 = full speed).
Full visible run takes about 1 min. If one test shows GitHub's "Unicorn!" page, that's GitHub rate limiting
after many runs, not our test; rerun it.

## What is NOT done yet

1. **Real login: DONE on Colin's machine.** The GitHub password is the same as the email account's. Each person
   who runs the tests has to run ManualSessionSaver once on their own computer (the saved login is gitignored
   and never pushed).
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
