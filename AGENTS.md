# Repository AI Instructions

This repository contains reusable API test automation infrastructure (`framework-api`). Product endpoints, DTOs, credentials, test data, and business scenarios belong to consumer repositories.

## Before changing files

- Read this file, `README.md`, [Framework Source Layout](docs/framework-source-layout.md), [Consumer Source Layout](docs/consumer-source-layout.md), and `.agents/rules/*.md`.
- Treat the Maven coordinates and module boundaries already present in the repository as authoritative; do not rename or split them based only on assumptions.
- Keep framework Java packages grouped by reusable capability inside their Maven module, and mirror those packages under `src/test/java`. Product APIs, DTOs, and business scenarios belong in consumer repositories.

## CI boundary

- A source push pipeline on GitLab must stay lightweight: run `python3 scripts/check_hygiene.py`, validate configuration and dependency metadata, then compile/package as configured. Do not add or trigger product/API test suites on the source runner.
- API suites run through separately configured test infrastructure. Do not publish, deploy, push, or trigger remote pipelines unless explicitly asked.

<!-- workspace-ai-standard -->
## Shared coding standard

Follow `.agents/rules/ai-coding-standard.md`, `.agents/rules/no-hardcode-config.md`, and `.agents/rules/api-testing-standards.md` as the common baseline for Claude Code, Codex, and Antigravity, together with `.agents/skills/*/SKILL.md`.
<!-- workspace-ai-standard -->
