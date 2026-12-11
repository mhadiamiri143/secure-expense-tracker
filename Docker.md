# Containerization

Files: [`Dockerfile`](Dockerfile), [`docker-compose.yml`](docker-compose.yml), [`.dockerignore`](.dockerignore), [`.github/workflows/docker-build.yml`](.github/workflows/docker-build.yml).

## Run

Copy `.env.example` to `.env`, set `DB_PASSWORD`, then run `docker compose up -d --build` and open http://localhost:8080.

## Dockerfile

A multi-stage build: Maven and the JDK compile the JAR in the first stage; the final image holds only a Java 21 runtime and the JAR.

## Compose

| Part | Purpose |
|---|---|
| `db` | PostgreSQL 17 |
| `web` | The application, connected through environment variables |
| `db_data` | Named volume, so data survives removing the containers |
| `healthcheck` | `web` starts only after the database accepts connections |
| `restart: on-failure` | Restarts a container whose process crashes |

The only application change is the PostgreSQL driver in `pom.xml`. Without Compose the app still uses H2.

## Anti-patterns avoided

- No passwords in the Dockerfile, Compose file or repository; `.env` is ignored by Git and Docker.
- No `:latest` base images.
- `COPY` rather than `ADD`.
- The app runs as a non-root user.
- No `apt-get upgrade`.
- Build tools and source code are not in the final image.
- The port is published on `127.0.0.1` only.

## Tests performed

Run by hand on Windows with Docker Desktop, 11 December 2026.

| Step | Observed result |
|---|---|
| `docker compose up -d --build` | Image built, `db` healthy, `web` started; an account and an expense were created |
| `docker compose stop db`, refresh | The app showed its own "500 Something went wrong" page |
| `docker compose start db`, refresh | The expense list loaded again |
| `docker compose down`, then `up -d` | Both containers reported healthy and the expense was still there |

The app does not hide a database outage: pages needing data fail until the database returns. The `web` health check only tests that port 8080 accepts connections, so it does not detect a database outage.

## Limitations

- Image tags such as `21-jre-noble` can receive updates, so builds are not bit-for-bit identical.
- A health check marks a container unhealthy but does not restart it.
- The image build skips tests; the CI pipeline runs them first.

## Publishing workflow

`docker-build.yml` runs after the CI/CD pipeline succeeds on `main` (or manually), builds for `linux/amd64` and `linux/arm64`, and pushes to DockerHub with the tags `latest` and the commit hash.

## Audit of the SorrentoMarina reference workflow

1. **Trigger:** `workflow_run` on "CI/CD Pipeline", with the job condition `conclusion == 'success'`. That condition also makes its manual `workflow_dispatch` trigger skip the job.
2. **Secrets:** `DOCKER_USERNAME` and `DOCKER_PASSWORD` are GitHub repository secrets.
3. **Platforms:** `linux/amd64` and `linux/arm64`, so it runs on common PCs and ARM machines such as Apple Silicon.
4. **Caching:** Maven's `~/.m2` is cached by `pom.xml` hash, and Docker layers use the GitHub Actions cache (`type=gha`).
5. **Tags:** `docker/metadata-action` produces `latest` and `jakarta-ee10`; both are fixed names, so an image cannot be traced to a commit.

This project keeps the same trigger idea, but also allows manual runs, builds the exact commit that passed, and tags images with the commit hash.

## Docker and Podman

Docker uses a central daemon that normally runs as root, a single point of failure. Podman has no daemon and can run containers without root, which limits the damage of a container escape. Podman was studied here, not used.
