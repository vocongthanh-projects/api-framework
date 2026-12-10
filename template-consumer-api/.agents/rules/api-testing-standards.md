---
trigger: always_on
description: API automation architecture & testing standards — domain clients, DTO contracts, assertion integrity, Before-Action-After, cleanup, cross-module mapping, and multi-system workflows.
---

# API Testing & Architecture Standards (`api-testing-standards`)

## 1. Package Layout, Domain Clients & DTO Contract Boundaries
- **Standard Consumer Package Layout (`docs/CONSUMER_SOURCE_LAYOUT.md`)**:
  ```text
  src/test/java/<package_root>/
  ├── auth/ base/ config/ data/ runtime/                 # shared consumer infrastructure
  ├── portals/<portal>/
  │   ├── contracts/<domain>/model/                      # portal-wide contracts not owned by a single service
  │   └── modules/<module>/{client/<service>,model/<service>,tests}/
  ├── services/<service>/{client,model}/                 # cross-portal shared service owner
  ├── contracts/<domain>/model/                          # neutral cross-portal contracts
  └── workflows/<workflow>/tests/                        # cross-module / cross-portal E2E scenarios
  ```
- **Dedicated Bounded-Context Domain Clients (No God Clients, No Verb-Only Clients)**:
  - Name clients after the business domain (`<Feature>Client` or `<Portal><Feature>Client`). Clients wrap HTTP requests/responses via `ApiClient` only — **never** put assertions or scenario orchestration inside a client.
  - **One Method Per Endpoint**: Even when `PATCH /items/{id}` and `DELETE /items/{id}` share the same path, keep separate methods (URL-encoding path params via `URLEncoder`) and fail fast if base template variables (`{tenantId}`) are missing. Never assume the Web SPA host (`baseUrl`) and API Gateway (`apiUrl`) are the same origin.
- **Empirical DTO Discipline (Inspect Real Payloads First)**:
  - **Never make `Response` inherit `Request`** (write-only fields such as `password` or `description` are not echoed back, exposing misleading `null` getters).
  - **Never cross-import DTOs across independent portals**, and **never alias two endpoints to one DTO** unless both real responses were verified to match (e.g., `DELETE` often returns a receipt `{ deleted }` rather than the full entity). Do not guess unobserved fields or enum/union values.

## 2. Assertion Integrity & Transparent Failure Reporting (Zero False Passes)
- **Never weaken assertions to accommodate backend bugs or data drift**:
  - Assert strictly against business specifications (BRD/PRD/AC) and RESTful HTTP semantics (`200`/`201` success, `400` validation error, `401` unauthenticated, `403` forbidden, `404` not found, `409` conflict / `IN_USE`).
  - **Strictly prohibited**: altering expected status/values to match broken backend behavior, accepting undocumented multi-status disjunctions (`200 || 500`, `"any 4xx"`), wrapping required assertions inside `if (body != null)` / `try-catch`, or falling back to an alternate endpoint/record/actor when the primary flow fails.
  - **Negative vs Positive Assertions**: Negative tests MUST pin the **exact HTTP status** (`400` validation vs `403` forbidden — a `403` means the request never reached validation!) plus the exact business `errorCode` when defined. Positive tests verify HTTP status, envelope structure (confirming `data` is a non-null array/object before indexing), and persisted business fields — avoid brittle-pinning cosmetic success strings (`"OK"`) unless required by AC. Keep scenario assertions directly in the test rather than creating empty `<Resource>Verification` wrapper classes.
  - **Proactive Anomaly & Data-Drift Escalation**: Whenever an assertion fails or API/DB payloads exhibit internal business contradictions (e.g., mismatched `wardCode` vs ward name, conflicting state timestamps), keep the test **RED** and report immediately to the user: affected entity/endpoint, `Expected` (per spec) vs `Actual` (observed), and whether it indicates a backend bug or environment data drift.
  - **Field Assertion Scope (BA Backend Contract vs UI Presentation)**: Always remind the user — when BA/Tech Specs explicitly define backend response fields, assert 100% of that contract; when specs only describe UI screens, assert all fields required to render the UI without inventing assertions on undocumented internal fields.
  - **Requirement Grounding (`requirement` vs `context` vs `inferred`)**: Tag any unconfirmed business assumption explicitly as `ASSUMPTION: ...` for QC review rather than silently encoding guessed rules as hard expectations.

## 3. `Before – Action – After` Verification, `List ↔ Detail` Consistency & Safe Cleanup
- **Mandatory 3-Step Verification for All Mutating Operations (`Create / Update / Patch / Delete`)**:
  1. **BEFORE**: Verify precondition state (absent before create; holds initial value before update; exists before delete).
  2. **ACTION**: Execute the API call and assert HTTP status + response envelope.
  3. **AFTER**: Never trust a self-reported HTTP `200 OK` receipt alone — re-read the exact entity by its unique ID via an independent **GET API or Database query** to prove persistence, field-level updates, or deletion (`404` / soft-delete flag).
- **100% `List View ↔ Detail View` Consistency (Mismatch = 100% Bug)**:
  - Entity status codes and display labels (`status`, `statusText`) returned by the List API and Detail API MUST match 100% across every state transition. Fail immediately on mismatch with `[<Subsystem>] STATE INCONSISTENCY BUG: List ('%s') != Detail ('%s')`.
- **Record Isolation, Recursive Trees & Deterministic Cleanup (`ResourceLedger`)**:
  - Create test-owned records with human-readable names + `UniqueData` suffixes so parallel workers never collide; register IDs in `resources().register(...)` immediately upon creation and untrack only after verified API deletion. **Never** mutate/delete shared pre-existing records, never sweep-delete by shared prefix, never swallow cleanup errors, never assert hardcoded total counts on shared tables, and **never mutate administrator accounts**.
  - When querying hierarchical tree responses (`tree`), traverse **recursively across all depths** and filter by **positive type inclusion** (`type.equals("group_place")`), never by exclusion (`!type.equals("device")`).
  - For asynchronous eventual consistency, use `BoundedPoller.pollUntil(...)` — never `Thread.sleep`.
- **Token Expiry Boundaries & Cache Invalidation on Secret Rotation**:
  - Whenever credentials or tokens support caching (`cacheable` / `cacheTtlSeconds`) or TTL signing (`ttlSeconds` / `exp`), explicitly verify: (1) invalid TTL boundary values (`0`, negative, non-numeric) are rejected (`400`/`422`), (2) expired static tokens are rejected by downstream targets (`401`), and (3) rotating a cacheable secret (`POST /rotate`) invalidates any cached token immediately within the TTL window rather than serving stale credentials.

## 4. Test Data Externalization, Database Access & Language Convention (Vietnamese Output Rules)
- **Separate Logic from Test Data**: Store scenario/boundary rows in `src/test/resources/testdata/<feature>.csv` (`CsvDataProvider`) or JSON templates, and SQL/NoSQL queries in `src/test/resources/sql/*.sql` (`framework-sql`) and `src/test/resources/nosql/*.json` (`framework-nosql`). Use direct DB access strictly for **READ/VERIFY** — perform all teardown mutations through application APIs.
- **100% English Executable Code — Mandatory Vietnamese Documentation & Step Comments**:
  - Write **all** executable Java code (classes, methods, variables, DTOs, enums, assertion failure messages, runtime logs, filenames, commit messages) in **English**.
  - Write **all** human-facing QC documentation and step narratives in **Vietnamese**:
    1. **Class-level JavaDoc (`/** ... */`)**: State endpoint/module scope, `DỮ LIỆU — ...` (data & cleanup strategy), and `BUG SẢN PHẨM ĐANG GIỮ ĐỎ` (known product bugs intentionally kept RED, if any).
    2. **`@Test(description = "...")` & `step("...")` labels**: Clear Vietnamese business narrative.
    3. **Inline Step Comments inside EVERY `@Test` method body**: Place a Vietnamese step comment immediately above every logical step:
       ```java
       // step 1 — "Khởi tạo vai trò kiểm thử độc lập và xác nhận trạng thái ban đầu"
       ```

## 5. Cross-Module Data Mapping (`A ↔ B`), Cross-System Workflows & 6 Coverage Dimensions
- **Mandatory Cross-Module / Cross-Screen Data Mapping (`Source A ↔ Consumer B`) — Beyond Isolated CRUD**:
  Whenever Module A manages master data, categories, roles/groups, credentials, or system settings consumed by lookups, dropdowns, filters, scopes, or counters in Module B, automate all **5 Mapping Checks**:
  1. **1-to-1 Reference Set Equality (Never Just `size > 0`)**: Selectable/lookup items returned on B MUST equal (`Set` equality) the active/valid records on A.
  2. **Lifecycle & Referential Gating (`Active / Inactive / Deleted + 409 IN_USE`)**: Creating/enabling on A surfaces on B; disabling/locking/deleting on A hides or blocks selection on B; deleting an in-use record on A enforces `409 Conflict / IN_USE`.
  3. **Direction & RBAC Scope Subsetting**: B exposes only the valid subset matching direction (`IN` vs `OUT`) or the actor's assigned group/role scope, leaking zero out-of-scope items from A.
  4. **Live Config / Permission Effect (`Config/RBAC on A -> Workflow Behavior on B`)**: Toggling a policy or permission on A immediately alters execution behavior on B.
  5. **KPI Counter & Audit Log Reconciliation (`Mutation on A -> Summary / Audit Log on B`)**: Linked counts (`user_count`, `usedBy`) and Audit Log entries on B match the exact actor `username` and action performed on A.
- **End-to-End Cross-System Workflows (`workflows/<workflow>/tests/`) & Anti-Loop Upstream Rule**:
  - **Pattern A (Multi-System Backend Chain `A -> B -> C`)**: Drive the full chain via API workflow tests with `BoundedPoller` and deterministic teardown.
  - **Pattern B (Hybrid `A [API seed] -> B [UI] -> A [API verify]`)**: Seed upstream System A via API and verify reverse state propagation on A via API after UI actions on B.
  - When a task AC omits upstream data origin: (1) read `flows.seedRef` in `.plane-automation.json`; (2) run at most 1 bounded search in `workflows/` and Plane `parent/relations`; (3) if still unclear, **STOP IMMEDIATELY and ask the human** (max 3 concise questions) — never fabricate endpoints.
- **Mandatory 6 Coverage Dimensions & Non-Automatable Escalation (`critical` vs `non_critical`)**:
  - Cover all 6 dimensions: **(1) Happy Path**, **(2) Validation & Boundary**, **(3) Auth & RBAC Negative (`401/403`)**, **(4) Before–Action–After + `List ↔ Detail` + Cleanup**, **(5) Cross-Module Data Mapping (`A ↔ B`)**, **(6) Cross-System Propagation**.
  - Never bypass CAPTCHA/security controls or write dummy green stubs. Classify blockers as `MANUAL_ONLY`, `NEEDS_TESTABILITY_HOOK`, or `BLOCKED_BY_SPEC`: if blocking the core A–Z happy path (`critical`), record via `qa_record_gap` and **STOP to ask Human**; if affecting only a secondary/edge branch (`non_critical`), record via `qa_record_gap`, complete full execution, and report a split summary (`Automated Cases` vs `Manual / Blocked Cases`).
