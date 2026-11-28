# DevPath

DevPath is a student placement-preparation portal with a responsive browser frontend and a Spring Boot / MySQL account service.

## Run locally

Requirements: Java 21 and Maven 3.9+. The default local profile uses a file-backed H2 database so the app can start without a separate database service. Docker Compose runs MySQL 8.4.

1. Start the database and app with `docker compose up --build`, or run `mvn spring-boot:run` for the H2 local profile.
2. Open [http://localhost:8081](http://localhost:8081).

To use MySQL when running Spring Boot directly, set `DB_URL`, `DB_USERNAME`, and `DB_PASSWORD` before `mvn spring-boot:run`. The packaged application is `target/devpath-deploy.jar`.

## Implemented

- BCrypt-hashed registration and login backed by MySQL; account email uniqueness and validated profile updates.
- Account-specific learning activity, streaks, DSA progress, aptitude results, test history, preferences, and resume details saved in that browser's local storage.
- Responsive dashboard with activity calendar, progress views and performance filters.
- DSA topic/difficulty/company/search/status filters, language-specific starter templates, problem descriptions and hints.
- Timed, navigable placement practice tests with review flags, scoring, history and dashboard summaries.
- Aptitude explanations, formulas, worked examples and answer feedback.
- ATS-friendly resume preview, save and browser print-to-PDF.
- Dark and light themes, responsive mobile navigation and profile preferences.

## Code execution

DevPath sends code to a Judge0-compatible isolated runner through the Spring Boot backend. The browser never receives the runner token, and DevPath never executes student code in its own process. The backend limits source to 100 KB, limits requests to 10 per IP per minute, and requests a 2-second CPU, 5-second wall-clock, and 128 MB memory limit from the runner.

Copy `.env.example` into your deployment's secret manager or environment configuration and supply:

```text
JUDGE0_BASE_URL=https://your-private-judge0-host
JUDGE0_AUTH_TOKEN=your-runner-token
```

Use a private Judge0 CE installation or a managed Judge0-compatible service. Do not use an unrestricted public compiler endpoint for production student submissions. The current Two Sum templates are complete runnable programs in C, C++, Java, Python, and JavaScript. The other problem entries now open with compiler-valid standalone templates; students must implement their solution using the documented input/output contract before submitting.

For Docker Compose, put the Judge0 values in the shell environment (or an untracked `.env` file) before running `docker compose up --build`. For Kubernetes, create the required secret before applying the deployment:

```powershell
kubectl create secret generic devpath-runner --from-literal=base-url='https://your-private-judge0-host' --from-literal=auth-token='your-runner-token'
```

## Data and security notes

Authentication and profile records are stored in MySQL. Learning activity and resume content currently persist in browser local storage, isolated by the signed-in email on that browser; they do not sync across devices or browsers. The sign-in response is kept in session storage. For production, add short-lived signed access tokens, CSRF protection, rate limiting, restrictive CORS, HTTPS, server-side progress APIs, and secret-managed database credentials.

## Deployment

`Dockerfile` and `docker-compose.yml` provide the app and MySQL services. `Jenkinsfile` builds the Maven package and container image. `k8s/` contains Kubernetes deployment and service manifests; configure an external secret for the database password before deployment.
