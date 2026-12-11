# Lab 3: Unit testing with JUnit and Mockito

## Approach

The project already had 219 tests, mostly Spring integration tests on an in-memory database. I looked for classes with business rules but no direct test and added fast unit tests for them. External dependencies (repositories, the audit log, the password encoder) are mocked with Mockito, so these tests need no database and no Spring context.

Versions required by the lab are pinned in `pom.xml`: JUnit 6.1.3 and Mockito 5.24.0 (they override Spring Boot's managed versions).

## What was added

48 new tests in 9 classes, plus a small helper (`TestUsers`).

| Class under test | Rules checked |
|---|---|
| `LoginAttemptService`, `LoginAttemptListener` | Wrong passwords are counted and logged; the fifth locks the account; unknown usernames are ignored; a success resets the counter; Spring Security events reach the service |
| `BudgetService` | Setting a limit creates or updates (never two budgets per category); removing a missing budget does nothing |
| `IncomeService` | Source is trimmed; month total is 0.00 when empty and rounded to cents; another user's income gives "not found" and deletes nothing |
| `SavingsGoalService` | Empty "already saved" means zero; deposit and withdraw update the amount; taking out more than saved is rejected and not logged |
| `AuditService` | Entries use the injected clock; details over 500 characters are cut and end with "..."; exactly 500 is kept |
| `UserService`, `AppUserDetailsService` | Usernames are stored lowercase; the password is stored only encoded; a taken name fails before saving; locked state is passed to Spring Security; an unknown user gets a generic error |
| `Csv` | Quoting, CSV-injection prefix, parsing of quotes, line breaks, BOM and blank lines |

## FIRST principles

- **Fast:** no database, no Spring; each class ran in under a second in the CI log (for example 0.58 s for `SavingsGoalServiceTest`).
- **Independent:** every test builds its own objects in `@BeforeEach`; Mockito mocks are created per test.
- **Repeatable:** a fixed `Clock` and fixed dates; no real time, network or files.
- **Self-validating:** every test ends in an assertion or a `verify` call.
- **Thorough:** each rule above has a normal case and an edge case (missing, not owned, exact limit).

Mockito runs in strict mode (`MockitoExtension`), so an unused stub fails the test.

## Results

`./mvnw -B test` on my laptop (Java 17, 11 December 2026): **267 tests, 0 failures, 0 errors, 0 skipped, BUILD SUCCESS**. The earlier suite had 219 tests, so 48 were added. The same suite runs on every push in the CI/CD pipeline (see [CICD.md](CICD.md)).

The first CI log with the new tests showed a Mockito warning about self-attaching on JDK 21. I fixed it by loading Mockito as a Java agent through Surefire's `argLine`, using the standard `maven-dependency-plugin` `properties` goal.

The earlier Lab 1 failure (a test that depended on test order) is the reason independence matters here.

## AI assistance

The tests were drafted with Claude and checked against the source code. Expected strings (such as audit messages) were taken from the code, and the suite was run before and after.

## Limits

- Coverage and mutation scores are not measured yet (Labs 4 and later).
- Controllers and repositories are tested by the existing Spring tests, not by Mockito.
- Mocks hide real database behavior, so the integration tests remain necessary.
