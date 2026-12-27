# Lab 8: Secret Scanning, Vulnerability Management and Code Quality

Project: Secure Expense Tracker (Spring Boot 3.5.16, Java). Scans run on 27 December 2026.

## 1. Tool integration

The workflow `.github/workflows/security-scan.yml` ("Security and Quality") runs on pushes to `main`, on pull requests and manually. It has three jobs:

| Tool | Job | How it runs |
|---|---|---|
| GitGuardian | secret scan | `ggshield secret scan ci` (ggshield 1.57.0 pinned), full git history fetched |
| Snyk | dependency scan | Snyk Maven action on `pom.xml`, `--severity-threshold=high` |
| SonarQube Cloud | code quality | `./mvnw verify` plus the Sonar Maven plugin, JaCoCo report sent for coverage |

API keys are repository secrets (`GITGUARDIAN_API_KEY`, `SNYK_TOKEN`, `SONAR_TOKEN`), never in code. The jobs skip Dependabot pull requests, because Dependabot cannot read these secrets. The scans are a separate workflow, so a scanner problem does not block the CI and Docker build. Sonar's Automatic Analysis was replaced by this CI-based analysis, which adds coverage.

## 2. Results

**GitGuardian:** passed, no secret was reported.

**Snyk:** 78 dependencies tested, 67 open issues: 17 critical and 50 high. They come from the Spring Boot 3.5.16 starters: Tomcat embed, Jackson databind, Spring Framework, Spring Security, Thymeleaf-Spring6, PostgreSQL driver 42.7.11 and Logback. For most, Snyk advises Spring Boot 4.0.0 (a major upgrade); for PostgreSQL, driver 42.7.15. We did not upgrade: a major jump can break the app, and Dependabot's Boot 4 pull request was closed on purpose earlier. The Snyk step uses `continue-on-error`, so its job is green even with findings. Green does not mean "no vulnerabilities"; read the log. GitHub Dependabot showed 0 open alerts, so the two tools disagree (different advisory databases).

**SonarQube Cloud** (main, commit dfaf713, Quality Gate: Passed):

| Metric | Value |
|---|---|
| Lines of code | 4.8k |
| Security | 9 open issues, rating E |
| Reliability | 2 open issues, rating C |
| Maintainability | 1 open issue, rating A |
| Coverage | 92.6% |
| Duplications | 2.8% |

Coverage differs by tool: JaCoCo 94.8% lines, Codecov 91.01%, Sonar 92.6%, since each counts lines and branches differently. The earlier Automatic Analysis (6.8k lines, 31 reliability issues) covered other files, so it cannot be compared with this CI analysis.

## 3. Sonar findings reviewed

- **Pin GitHub Actions to a commit hash** (5x, `ci.yml`, `docker-build.yml`): real, tags can move. Planned: pin full SHAs.
- **Forked code in a privileged workflow** (`docker-build.yml`): the workflow only starts after CI succeeds on a push to `main`, so no fork code is built. To be reviewed.
- **Hard-coded credentials** (`DemoDataSeeder.java`, 2 issues): the demo account password is in a class that only runs with the `demo` profile. Low risk, but it should come from configuration.
- **CSRF disabled** (`SecurityConfig.java`): CSRF stays on for the app. It is ignored only for `/h2-console/**` in the dev profile.
- **`@Transactional` without `rollbackFor`** (`BackupService.java`): real, the method throws a checked `IOException`.
- **Regex alternatives not grouped** (`QuickEntryParser.java`): to be checked.

These findings are still open; none was fixed or suppressed yet.

## 4. Problems in our own pipeline

The first run failed the Sonar Quality Gate (C security rating on new code) because of `security-scan.yml` itself: permissions at workflow level, an unpinned `pip install`, and the Snyk action on `@master`. We moved permissions to job level, pinned ggshield and pinned the Snyk action to a commit SHA (commit 84dc697). The gate then passed.

## 5. Lessons learned

- Each tool finds different problems; none replaces the others.
- Results depend on scope and database, so compare numbers only from the same tool and setup.
- A green check can hide findings; read the log.
- Workflow files are code and need the same security review.
- Tokens stay in repository secrets, and only the repository owner can add them.

## 6. Who did what

Repository owner (mhadiamiri143): created the tool accounts and API tokens and stored them as secrets (needs admin rights). Munizah Anwaar: workflow file, pull request #12, fixes, analysis of the results and this report.
