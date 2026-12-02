# STATUS (Dec 1 night)

branch: `colin/auth-and-tests`

## Jeremias - still to do

1. uncomment your 4 classes in `testng.xml` and make sure they pass with `mvn test`, then push
2. report sections: 4 intro paragraph, 4.2 your classes, 5 Parallel Execution, 6.1 Problems Found and Fixed, 7 Limitations, 8 Conclusion
3. slides (Canva, shared to you): slide 7 your classes, slide 9 your results, add a Live demo slide and a Q&A slide at the end
4. before 10 AM Wed: merge into `main` and make the repo PUBLIC (Settings > General > Danger Zone > Change visibility)

## Classes

Colin:
1. `LoginTest` (6 tests)
2. `RepositorySearchTest` (6)
3. `RepositoryNavigationTest` (6)
4. `IssuesTest` (7)

plus `TotpGeneratorTest` (5 unit tests for the 2fa code generator)

Jeremias:
1. `CollaboratorInviteTest` (5)
2. `PullRequestTest` (6)
3. `StarWatchForkTest` (5)
4. `ProfileSettingsTest` (6)

## Results so far

`mvn test` logged in to the test account through a saved session: 30 tests, 28 passed, 0 failed, 2 skipped (Colin's classes).
- `invalidTotpCodeIsRejected` skips because no 2fa key is set up, we log in by hand once instead
- `loggedInUserCanCreateIssue` skips without `GITHUB_TEST_REPO`

browsers show by default for the demo, each one in its own corner, with a red outline and a 1 sec pause on every click/typing/page load.
`HEADLESS=true` hides them, `DEMO_PAUSE_MS=0` runs full speed.
if a test lands on GitHub's "Unicorn!" page thats github being overloaded, just rerun it.

## Running it on your computer

```bash
git fetch
git checkout colin/auth-and-tests
mvn test-compile exec:java -Dexec.mainClass=cen4072.framework.ManualSessionSaver   # once, log in by hand when chrome opens
mvn test
```

the saved login only works on the computer you ran it on. never commit `.auth/` or any password, `.gitignore` already blocks `.auth/`, `.env` and `target/`.

## Due

- presentation + live demo: Wed Dec 2, 10:00 AM, SH127
- each of us uploads on Canvas ("Final Project Presentation"): PowerPoint, report with full code appendix, voiced screen recording. Canvas allows 2 attempts, locks Wed 11:59 PM
