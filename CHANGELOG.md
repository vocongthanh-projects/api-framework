# Changelog

All notable changes to `framework-api` (`vn.ots.qc.api:api-framework-parent` and modules) are documented in this file.
Adheres to [Keep a Changelog](https://keepachangelog.com/en/1.1.0/) and [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [1.3.1] - 2026-12-10

### Changed
- **Updated AI Rules & Skills**:
  - `api-testing-standards.md`: Added **Token Expiry Boundaries & Cache Invalidation on Secret Rotation** rule (verify invalid TTL boundaries, expired static token rejection, and immediate cache invalidation upon `POST /rotate`).
  - `ai-coding-standard.md` & `run-and-triage/SKILL.md`: Synced **Sequential Cross-Layer Execution & Worker Isolation** rule (never run API and UI suites concurrently on the same shared environment).

## [1.3.0] - 2026-12-02

### Added
- `template-consumer-api` now depends on `framework-allure` so Allure results (steps + redacted exchange traces) are produced next to the existing JUnit XML.
### Added
- **Failure breakdown in CI notifications (`scripts/notify_telegram.py`)**: GitLab failure messages now separate root causes (security gate, source standards, build/dependency, test-environment config, test cases, runner/target infra) per job, including downstream child pipelines, plus test totals and links to the GitLab Test report and job artifacts. Best-effort: any API error falls back to the plain message.

### Consumer Upgrade Notes
- Bump `api.framework.version` to `1.3.0`, add `framework-allure` (test scope), and generate the HTML report with `npx allure@3 generate allure-results --output allure-report`.

## [1.2.0] - 2026-12-02

### Security
- **Reusable Mandatory CI Secret Scanning Gate (`ci/security.gitlab-ci.yml` + `.gitleaks.toml`)**:
  - Added blocking `secret-scan` job (`zricethezav/gitleaks:v8.24.0`, `allow_failure: false`, `--redact`) scanning MR/push commit diffs.
  - Consumer API repositories inherit the exact versioned gate via `include: project: 'qc-quality-control/framework-api'`, `ref: 'v1.2.0'`, `file: '/ci/security.gitlab-ci.yml'`.
  - Updated `.githooks/pre-commit` with optional early local `gitleaks` staged check.

### Consumer Upgrade Notes
- Update `<api.framework.version>1.2.0</api.framework.version>` in `pom.xml` and `ref: 'v1.2.0'` in `.gitlab-ci.yml` `include:`.

## [1.1.1] - 2026-12-02

### Added
- **GitLab Maven Package Registry Publishing (`publish` stage on Git tags)**: Pushing an annotated `v*` tag to GitLab automatically deploys all `vn.ots.qc.api` Maven modules to the project's GitLab Maven Package Registry via `ci_settings.xml` and `CI_JOB_TOKEN`.
- **`CHANGELOG.md` & SemVer Governance**: Added `CHANGELOG.md` and synchronized the shared `Semantic Versioning, CHANGELOG.md & Release Tag Notes` rule across root and `template-consumer-api`.

### Fixed
- Fixed `<distributionManagement>` repository URL interpolation in root `pom.xml` to use `${env.CI_API_V4_URL}/projects/${env.CI_PROJECT_ID}/packages/maven`.

### Consumer Upgrade Notes
- Set `<api.framework.version>1.1.1</api.framework.version>` in consumer `pom.xml` (and `API_FRAMEWORK_VERSION: "1.1.1"` in `.gitlab-ci.yml`).

## [1.1.0] - 2026-12-02

### Added
- **`StepTrace` & `BaseApiTest.step()`**: Structured Vietnamese business-step trace recording integrated into `TestContext`, `TraceReportWriter`, and `AllureApiTraceListener` (nesting HTTP/SQL/NoSQL traces under Allure steps).
- **`BoundedPoller`**: Deterministic bounded polling utility replacing `Thread.sleep` for eventual consistency and async microservice assertions.
- **Unified AI Rules, Skills & 4-Layer Anti-Leak Guard**: Standardized English `.agents/rules/{ai-coding-standard,no-hardcode-config,api-testing-standards}.md`, `.agents/skills/*/SKILL.md` (with 6-dimension Cross-Endpoint `A <-> B` relational mapping), `.githooks`, and `scripts/check_hygiene.py`.

## [1.0.2] - 2026-11-29

### Added
- Multi-module Java 17 API framework (`framework-core`, `framework-http-jdk`, `framework-http-restassured`, `framework-testng`, `framework-allure`, `framework-contract`, `framework-fixtures`, `framework-sql`, `framework-nosql`) and `template-consumer-api`.
