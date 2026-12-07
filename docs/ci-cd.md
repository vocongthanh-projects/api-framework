# CI/CD

## OTS/FLI source pipeline rule

Every source push/MR pipeline is lightweight. It may validate configuration and versions, resolve dependencies, compile production and test sources, run static checks, and package artifacts. It must not execute API, browser/UI, Appium/mobile, database, integration, or product tests.

Full test suites run through a separately configured test infrastructure project/runner, using its own schedule or explicit trigger. Do not add product URLs, credentials, or local config files to a source compile pipeline.

## Framework API source pipeline

The `framework-api` GitLab project runs:

```text
validate/compile/install -> consumer template compile compatibility -> Telegram notification
```

- `compile-framework-and-template` builds and installs framework modules in the job workspace with `-DskipTests`, then runs the consumer template's `clean verify`. It does not run API tests.
- `maven-publish` runs only on semantic version Git tags (`vX.Y.Z`) and deploys the compiled Maven modules to the project's GitLab Maven Package Registry via `ci_settings.xml` and `CI_JOB_TOKEN`.
- `notify` reports pipeline status to Telegram. Notification failure does not change the compile result.

The current project path is `qc-quality-control/framework-api` (GitLab project ID `1263`), with `develop` as the integration branch. The GitHub mirror uses `main`; verify both trees match after source changes.

## API consumer source pipeline

The `api-consumer` compile job requires `API_FRAMEWORK_PROJECT_ID` so Maven can resolve the framework through the project package registry. Cross-project package access uses GitLab job-token permissions/allowlist; do not add a broad PAT just for dependency resolution.

The root CI runs `clean verify -DskipTests`. This compiles consumer test sources and resolves dependencies without executing TestNG. Product service URLs and test credentials are not required by this pipeline.

## Consumer test suites

The dedicated test infrastructure owns schedules/triggers, runner tags, product environment settings, test identities, device/browser availability, and test-result reporting. Keep its configuration independent from source push pipelines. It may include test-only templates, but source `.gitlab-ci.yml` files must not trigger those templates on push/MR.

For API suites that need database access, protect the connection variables and use a runner with explicit test database access. Browser/Appium suites likewise require dedicated browsers/devices and must run on their designated infrastructure. Never assume the GitLab host or an untagged shared runner has product connectivity or test devices.

### Unified consumer CI/CD standard (`generate_ci.py`)

Consumer test repositories (`api-ag270`, `ui-ag270`) share one dynamic child-pipeline model:

- **Per-target split:** `scripts/generate_ci.py` generates one verify job per portal or workflow (`portal-gconnect-verify`, `workflow-gconnect-verify`, etc.) on `schedule`, `web`, or shared-core edits, and diff-selects only changed portals/workflows on push/MR.
- **Explicit target override (`TARGET_MODULES` / `[ci:<target>]`):** set `TARGET_MODULES` / `TARGET_PORTAL` / `CI_MODULES` (or include `[ci:gconnect]` / `[ci:gconnect,chatbox]` in the commit message) to run only matching targets even when multiple folders changed.
- **Maven registry & internal HTTP GitLab:** `~/.m2/settings.xml` must pass `Job-Token: ${CI_JOB_TOKEN}` via `<configuration><httpHeaders>` on `api-framework-registry` (not `<username>gitlab-ci-token</username>`), and override `maven-default-http-blocker` when the internal GitLab instance uses `http://`.
- **Environment hydration & anti-collision:** materialize `config-local.properties` from protected GitLab File variable `CONFIG_LOCAL_PROPERTIES` in `before_script` (and remove it in `after_script`). Shared-target jobs use `resource_group: gconnect-dev` plus a host-level `fcntl.flock` lock across API and UI repos on `macmini`, paired with staggered nightly schedules (`02:00` API, `02:30` UI `Asia/Ho_Chi_Minh`).
- **2-tier Smoke Gate & speed:** push/MR runs `-Dgroups=smoke` (`--grep @smoke` on UI) when smoke tests exist; `schedule`, `web`, or `[ci:full]`/`CI_SUITE=full` runs full regression. Enable `interruptible: true`, auto-cancel redundant pipelines, shared `$HOME/.m2/repository`, and `-Dmaven.artifact.threads=5 -T 1C`.
- **Known-bug separation:** tag known product issues with `@known-bug` so `notify_telegram.py` separates *New Failures* from *Known Bugs* (`🐛 X KNOWN BUG (0 NEW)`).

## Telegram result notifications

Configure masked `TELEGRAM_BOT_TOKEN`, `TELEGRAM_CHAT_GITLAB_OTS_FLI`, `TELEGRAM_THREAD_CI_FAILURES`, `TELEGRAM_THREAD_GITLAB_OTS_FLI`, and `GITLAB_TOKEN` (for downstream job inspection) in GitLab. Success/failure jobs report outcomes to the configured Telegram monitor; notification failures are allowed to fail without changing the pipeline result.
