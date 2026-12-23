# Lab 7 - Code Security Analysis in GitHub

All features are free for this public repository. Work done by Munizah Anwaar (Lab 7 files, pull requests, alert review and this report) and the repository owner mhadiamiri143 (repository settings and secrets, which only the owner can change).

## 1. Code scanning (CodeQL)
Workflow `.github/workflows/codeql-analysis.yml` runs on every push and pull request to `main` and weekly (Monday 04:23 UTC). Language `java-kotlin`, query suite `security-and-quality`, build mode `manual`: the build step is `./mvnw -B -ntp -DskipTests compile` on JDK 21 (tests are not needed for analysis). Results appear under Security > Code scanning, and the "Code scanning results" check on a pull request shows new alerts only.

## 2. Secret scanning
Secret Protection and **Push protection** are enabled in Settings > Advanced Security, so a push that contains a recognised secret is blocked. No custom patterns were added: the project has no secrets in its files (DB password comes from `DB_PASSWORD`, `.env` is not committed). CI secrets (`DOCKER_USERNAME`, `DOCKER_PASSWORD`, `CODECOV_TOKEN`, `DEPENDABOT_ALERTS_TOKEN`) are stored only as Actions secrets.

## 3. Dependabot
- Dependabot alerts and security updates: on.
- Version updates: `.github/dependabot.yml`, ecosystems `maven` and `github-actions`, schedule weekly, at most 5 open pull requests each, reviewer and assignee set. Weekly (not daily) keeps the number of PRs and CI runs small.
- `.github/workflows/dependabot-alerts.yml` (manual run) fails when open alerts exist. The first run failed with **HTTP 403 "Resource not accessible by integration"**, because the default `GITHUB_TOKEN` cannot read Dependabot alerts. Fix: a fine-grained personal access token with only "Dependabot alerts: read" on this one repository (expires 18 Jan 2027), stored as secret `DEPENDABOT_ALERTS_TOKEN`. The second run passed.

## 4. Integration in CI/CD
Pull requests run the CI/CD Pipeline (tests, JaCoCo gates) and CodeQL; `main` is analysed again after every merge. The Docker image is pushed only after CI succeeds on a `main` push, so Dependabot pull requests never publish an image.

## 5. Security policy
- Alerts are reviewed when they appear. Real vulnerabilities are fixed first, ordered by severity (High and Critical first).
- A false positive is dismissed with a written reason, not ignored.
- Dependabot pull requests are merged only if all checks pass. A major upgrade or a failing PR is not merged without a local test (see below).
- A secret that is ever exposed must be revoked and replaced, not only deleted from the code.
- Tokens have minimum permissions and an expiry date.

## 6. Results (18-19 December 2026)
| Area | Result |
|---|---|
| Code scanning | 2 alerts: 1 Warning, 1 Note. Both dismissed as false positives (below) |
| Secret scanning | 0 alerts |
| Dependabot alerts | 0 open, 0 closed |
| Dependabot PRs | 5: 2 merged (`codecov-action` 5 to 7, `upload-artifact` 6 to 7), 1 closed, 2 open |

**False positives.** (1) `ExpenseFilter.java:22` "Dereferenced variable may be null": `q.strip()` runs only when `StringUtils.hasText(q)` is true, which is never true for null. (2) `QuickEntryParser.java:158` "Missing catch of NumberFormatException": `parseInt` only receives regex groups of at most 4 digits, so it cannot overflow.

**Dependabot PRs.** Spring Boot 3.5.16 to 4.2.0 failed its checks, so it was closed and ignored for major versions. `pitest-maven` 1.31.0 also failed a check, and our 84% mutation score was measured with 1.30.2, so it stays open. Maven 3.10.3 passed and is still to be tested locally.

**Time to remediate:** the two alerts appeared and were reviewed and dismissed as false positives on the same day, 18 December. There were no real vulnerabilities to fix.

## 7. Limits and AI assistance
CodeQL and Dependabot only find known patterns and known vulnerable versions; they do not replace tests or review. The configuration and report were prepared with help from Claude (AI assistant) and checked by us in the GitHub interface.
