# Lab 4 - Mutation Testing (PiTest)

## Goal
Coverage says a line ran. Mutation testing checks whether the tests would notice if the line were wrong. PiTest makes small changes (mutants) to the compiled code, such as flipping a `>` or removing a method call, and re-runs the tests. If a test fails, the mutant is killed (good). If all tests still pass, it survived (a weak spot).

## Setup
`pitest-maven` 1.30.2 with `pitest-junit5-plugin` 1.2.3, configured in `pom.xml`. It is not part of the normal build because it is slow. Run it with:

`.\mvnw.cmd -B org.pitest:pitest-maven:mutationCoverage`

Report: `target/pit-reports/index.html` (and `mutations.xml`). Target classes and tests are `com.example.expenses.*`; the `ExpenseTrackerApplication` main class is excluded. Gates: `mutationThreshold` 80 and `coverageThreshold` 80, so the build fails below either. Two settings were needed: `parseSurefireArgLine=false` (PiTest otherwise copies the literal `@{argLine}` and crashes) and no `withHistory` (needs a history plugin we do not use).

## Results
| | First run | Final run |
|---|---|---|
| Mutations generated | 911 | 911 |
| Killed | 698 (77%) | 761 (84%) |
| Survived | 151 | 107 |
| No coverage | 62 | 43 |
| Timed out | 4 | 4 |
| Test strength | 82% | 88% |
| Tests run | 1970 | 1811 |

The first run failed the gate ("Mutation score of 77 is below threshold of 80"). The final run reports `BUILD SUCCESS` with 84%.

## What I changed
I read `mutations.xml`, found where most survivors were, and wrote tests that check exact results instead of only "no exception":
- `ExpenseServiceTest` (create, import, update, exact audit-log text, trimming of notes) - `ExpenseService` had the most survivors.
- `SmallClassesTest` (`ExpenseFilter`, `ExpenseForm`, `MoneyFormatter`, `RestoreService.Plan`).
- Stronger assertions in `IncomeServiceTest` (saved value, audit text, repository calls).
The gate was never lowered.

## What still survives
Remaining weak spots (survived + no coverage): `RestoreService` 14, `RecurringController` 14, `DemoDataSeeder` 12, `QuickEntryParser` 11, `CsvImportService` 10, `RecurringExpenseService` 9.
Some survivors are equivalent mutants, which change the code but not its behaviour (for example a `>` to `>=` on a length limit that no input can distinguish), so they cannot be killed by any test. `DemoDataSeeder` only fills sample data on start-up.

## Limits
- PiTest is slow, so in CI it runs in a separate workflow, not on every push.
- 84% is a score on this code and these tests only; it does not prove absence of bugs.
- Next step: tests for the error paths in `RestoreService` and `RecurringController`.

## AI assistance
The analysis of survivors and the new tests were prepared with Claude (an AI assistant). I ran PiTest myself and the numbers above are from its report.
