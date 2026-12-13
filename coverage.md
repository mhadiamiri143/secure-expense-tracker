# Lab 4 - Code Coverage (JaCoCo)

## Goal
Measure how much of the production code the tests execute, and make the build fail when coverage drops below an agreed level.

## Setup
JaCoCo 0.8.16 is configured in `pom.xml` with three executions: `prepare-agent` (attaches the agent to the test JVM), `report` (test phase, writes `target/site/jacoco/`) and `check` (verify phase, enforces the gates). The Surefire argLine uses `@{argLine}` so the JaCoCo agent and the Mockito agent run together.

Run locally: `.\mvnw.cmd -B clean verify` and open `target/site/jacoco/index.html`.

## Quality gates (per package)
| Metric | Minimum |
|---|---|
| Line coverage | 0.80 |
| Branch coverage | 0.75 |
| Class coverage | 1.00 |

The build fails (`BUILD FAILURE`, "Rule violated") if any package is below a limit. The gates were not lowered at any point.

## Results (final run, 305 tests, 0 failures)
| Metric | Covered / Total | % |
|---|---|---|
| Lines | 1699 / 1792 | 94.8 |
| Branches | 529 / 610 | 86.7 |
| Instructions | 9722 / 10233 | 95.0 |

| Package | Line | Branch |
|---|---|---|
| repository | 1.00 | 1.00 |
| model | 0.98 | 0.85 |
| security | 0.97 | 0.83 |
| config | 0.96 | 0.78 |
| dto | 0.96 | 0.97 |
| service | 0.96 | 0.86 |
| web | 0.89 | 0.84 |

### CodeCov view
CodeCov shows **91.01%** (1631 of 1792 lines) for `main`. The numbers differ from JaCoCo because CodeCov counts a line as covered only if all its branches ran; 68 lines are "partial" (only some branches tested). 1631 fully covered + 68 partial = 1699 lines JaCoCo counts as covered (94.8%). Both come from the same JaCoCo XML report.

## What happened (first run failed)
The first `verify` run failed two gates:
1. Package `com.example.expenses` had 0% line and class coverage. It only contains `ExpenseTrackerApplication`, whose only code is `main()` that starts the server. Running it in a unit test would start the whole application, so this one class is excluded from the JaCoCo report and check (with a comment in `pom.xml`). No other class is excluded.
2. Package `web` had branch coverage 0.69 (< 0.75). I added `AuthControllerTest` (8 tests) and `IncomeControllerTest` (7 tests) using `@WebMvcTest`/MockMvc, covering validation errors, redirects and success paths. Branch coverage of `web` rose to 0.84.

Before the second round of tests the totals were 92.6% lines and 81.8% branches (measured on the first run, including the main class). The extra tests written for Lab 4 raised them to the figures above.

## Weakest classes (most missed branches)
| Class | Missed branches |
|---|---|
| RestoreService | 17 |
| QuickEntryParser | 10 |
| CsvImportService | 7 |
| RecurringController | 4 |
| Csv, BackupService | 4 each |

These are the restore/import and text-parsing paths with many error cases.

## Limits and improvement plan
- Coverage only shows that code ran, not that the test checked the result. Lab 4 mutation testing (see `mutation.md`) covers that.
- Next targets: error branches in `RestoreService` and `CsvImportService`, and the input rules in `QuickEntryParser`.
- CodeCov uploads the same JaCoCo XML in CI; its badge is in the README.

## AI assistance
Tests and configuration were written with the help of Claude (an AI assistant) and then run and checked by me on my own machine and in CI. All numbers above come from the generated JaCoCo report, not estimates.
