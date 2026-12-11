# CI/CD Pipeline

The pipeline is defined in [`.github/workflows/ci.yml`](.github/workflows/ci.yml) and runs on GitHub Actions.

## Starting point

The original project had a workflow that ran `./mvnw test` on Java 17. For this course it was extended to use Java 21, package the application, publish the results, limit when it runs and set a time limit.

## Triggers

- Every push to `main`
- Every pull request targeting `main`
- Manually, from the Actions tab (`workflow_dispatch`)

## Stages

| Step | What it does |
|---|---|
| Check out the code | Copies the repository onto a fresh Ubuntu machine |
| Set up JDK 21 | Installs Temurin Java 21 and caches Maven libraries |
| Compile, test and package | `./mvnw -B -ntp verify` compiles, runs the tests and builds the JAR |
| Upload test reports | Saves the test results, even when a test fails |
| Upload application JAR | Saves the built application, only when everything passed |

## Reproducible builds

- Each run starts on a new machine, so nothing depends on a developer's laptop.
- The Java major version is fixed at 21.
- The Maven wrapper fixes the Maven version.
- The Spring Boot parent in `pom.xml` fixes the library versions.

## Code quality

- A compile error or failing test stops the pipeline, so no JAR is published from broken code.
- Test reports are kept for 14 days to help find the cause of a failure.
- Pull requests are checked before they are merged.

## A fault the pipeline found

The first run failed: 1 of 219 tests, `GoalsTest.createAGoalAndSaveTowardIt`, expected one savings goal and found two. `LoggingPrivacyTest` saves a goal without removing it, and both classes share one in-memory test database, so the result depended on the order in which the classes ran. `GoalsTest` now looks only at the goals of its own test user.

## Security

- `GITHUB_TOKEN` has read-only access to the repository.
- The workflow needs no passwords or secrets.

## Limitations

- `ubuntu-latest` and the action major tags (such as `@v7`) can change over time.
- The pipeline reports failures but does not by itself block a merge; that needs a branch protection rule.
- Delivery stops at the JAR artifact. Docker image publishing is added in the containerization lab.
