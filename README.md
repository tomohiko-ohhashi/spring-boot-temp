# spring-boot-temp

[![CI](https://github.com/tomohiko-ohhashi/spring-boot-temp/actions/workflows/ci.yml/badge.svg)](https://github.com/tomohiko-ohhashi/spring-boot-temp/actions/workflows/ci.yml)

A full-stack application template: **Spring Boot 4.2 (Java 25) + Next.js 16.5 + PostgreSQL 18 +
Valkey**, with Flyway migrations, session-based security, tests on a real database, Docker, CI and
Terraform for AWS. Clone it and start building features on day one.

[日本語の説明は下にあります](#日本語)

## What's inside

| Layer | Choice | Version |
|---|---|---|
| Language / runtime | Java (LTS) | 25 |
| Backend framework | Spring Boot (Spring Framework 7, Spring Security 7) | 4.2.0 |
| SQL mapper | MyBatis (XML mappers) | 3.5 / starter 4.1.0 |
| Database | PostgreSQL | 18 |
| Migrations | Flyway | managed by Spring Boot |
| Short-lived data (carts) | Valkey (Redis-compatible) via Spring Data Redis | 9.1 |
| Email | Spring Mail over SMTP (Amazon SES on AWS, Mailpit locally) | Mailpit 1.35 |
| API docs | springdoc-openapi (OpenAPI 3.1, Swagger UI) | 3.2.1 |
| File storage | Any S3-compatible store through AWS SDK for Java v2 (Amazon S3 on AWS, SeaweedFS locally) | 2.60 / SeaweedFS 4.57 |
| Background work | ShedLock (scheduled jobs), a task queue in PostgreSQL, Spring Batch | 7.12 / – / 6.1 |
| Search | PostgreSQL's pg_trgm (trigram GIN indexes: words anywhere, and typos) | – |
| CSV import and export | Apache Commons CSV (UTF-8 or Shift_JIS in, UTF-8 for Excel out) | 1.14 |
| Social login | Spring Security OAuth 2.0 Client (Google, GitHub, any OpenID Connect provider; a mock one locally) | – / mock-oauth2-server 8.0 |
| Push notifications | Web Push (RFC 8030 / 8291 / 8292) written with the JDK's own crypto, no library | – |
| Calling other services | HTTP interface clients on `RestClient` (JDK HttpClient), Spring Framework's `@Retryable` | – |
| Webhooks | Standard Webhooks signatures (HMAC-SHA256), checked with the JDK's own crypto | – |
| Traces and metrics | OpenTelemetry over OTLP (Micrometer); X-Ray and CloudWatch on AWS, Grafana's otel-lgtm locally | – / otel-lgtm 0.43 |
| GraphQL (study sample only) | Spring for GraphQL / graphql-java | 2.1.0 / 26.1 |
| Frontend | Next.js (App Router, Cache Components, React Compiler) / React | 16.5.1 / 19.3 |
| UI | shadcn/ui (Base UI) + Tailwind CSS | 4.3 |
| Data fetching | TanStack Query + openapi-fetch (types generated from the backend) | |
| Languages | English and Japanese: typed dictionaries, no library; both prerendered, picked by a cookie | – |
| Node.js | LTS | 26 |
| Tests | JUnit 5 + Testcontainers, Vitest + Testing Library, Playwright | |
| Load tests | k6 | 2.4 |
| Infrastructure | Terraform + AWS (VPC, ALB, ECS Fargate, RDS, ElastiCache Serverless, S3, ECR, WAF, AWS Backup, EventBridge Scheduler, CloudWatch, X-Ray) | 1.17 / AWS provider 6.75 |
| CI | GitHub Actions, CodeQL, Dependabot, Trivy (images, dependencies, secrets, Dockerfiles, Terraform) | – / – / – / 0.77 |

```mermaid
flowchart LR
  browser[Browser] -->|"/*"| next[Next.js :3000]
  browser -->|"/api/*"| api[Spring Boot :8080]
  next -. "/api/* (local dev proxy)" .-> api
  api --> db[(PostgreSQL 18)]
  api --> cache[(Valkey 9.1)]
  api --> smtp[SMTP: SES / Mailpit]
  api --> files[(S3 / SeaweedFS)]
  api --> push[Browser push services]
  api --> rates[Exchange rate API]
  api --> idp[Google / GitHub / OpenID Connect]
  inventory[Inventory system] -->|"webhook"| api
```

The browser only ever talks to one origin. Locally, Next.js forwards `/api/*` to the backend
(`frontend/src/proxy.ts`); on AWS the load balancer routes `/api/*` straight to the backend.
Cookies stay first-party, so no CORS and no tokens in JavaScript.

## Quick start

Requirements: Docker. That's it for running everything.

```bash
docker compose --profile app up --build
```

Open http://localhost:3000 and log in with a demo account:

| Email | Password | Role |
|---|---|---|
| `user@example.com` | `user-password` | USER |
| `support@example.com` | `support-password` | SUPPORT (sees users, cannot change them) |
| `admin@example.com` | `admin-password` | ADMIN |

Swagger UI: http://localhost:8080/swagger-ui.html

Emails (email confirmation, password reset) never leave your machine: Mailpit catches them at
http://localhost:8025.

### Ports already taken on your machine?

The defaults are 5432 (PostgreSQL), 6379 (Valkey), 1025 + 8025 (Mailpit), 8333 (file storage),
8090 (mock OpenID Connect provider), 8080 (backend) and 3000 (frontend). To move them on your machine only, copy `.env.example` to `.env` (git-ignored) and set
what you need:

```bash
cp .env.example .env   # then uncomment / edit DB_PORT, CACHE_PORT, MAIL_PORT, STORAGE_PORT, ...
```

Docker Compose, `./gradlew bootRun`, `npm run dev`, `npm run gen:api` and `npm run e2e` all read
it. Containers keep the usual ports inside, so nothing else changes.

The dev server serves its scripts to `localhost` and `127.0.0.1` only (Chrome does not save
passwords for `http://localhost`, so `http://127.0.0.1:3000` is handy). To open it from another
device too, list its hostnames: `ALLOWED_DEV_ORIGINS=100.64.0.1,my-pc`. Without that the page loads
but never becomes interactive.

To open a SQL shell on the local database without caring about ports:
`docker compose exec db psql -U app app`.

## Developing

Requirements: Docker, JDK 25 (Gradle downloads it if missing), Node.js 26.

```bash
# Backend: starts PostgreSQL and Valkey from compose.yaml, then the app on :8080 (or BACKEND_PORT)
cd backend && ./gradlew bootRun

# Frontend: dev server on :3000 (or FRONTEND_PORT) with hot reload, /api/* forwarded to the backend
cd frontend && npm ci && npm run dev
```

`bootRun` starts the containers of `compose.yaml` only when none of them is running. After a pull
that adds a service (file storage was added later), run `docker compose up -d` once.

No local database at all? `./gradlew bootTestRun` runs the backend against a throwaway
Testcontainers PostgreSQL.

**Hot reload.** The frontend reloads on save. The backend uses Spring Boot DevTools: it restarts
in a few seconds whenever compiled classes change, and you stay logged in because sessions live in
PostgreSQL. DevTools only restarts after a compile, so pick one of these:

- Terminal: keep `./gradlew bootRun` running and run `./gradlew -t classes` in a second terminal.
  It recompiles on every save.
- IntelliJ IDEA: run `BackendApplication` and press **Build → Build Project** (Ctrl+F9) after a
  change. To make it automatic, turn on **Settings → Build, Execution, Deployment → Compiler →
  Build project automatically** and **Settings → Advanced Settings → Allow auto-make to start even
  if developed application is currently running**.

DevTools is a `developmentOnly` dependency, so it is never in the jar or the Docker image.

| Task | Command |
|---|---|
| Backend tests (real PostgreSQL via Testcontainers) | `cd backend && ./gradlew check` |
| Format Java (google-java-format) | `cd backend && ./gradlew spotlessApply` |
| Frontend unit tests / lint / types | `cd frontend && npm test && npm run lint && npm run typecheck` |
| Regenerate API types after changing the backend | `cd frontend && npm run gen:api` (backend running) |
| End-to-end tests | `docker compose --profile app up -d --build && cd frontend && npm run e2e` |

### Database diagram and table docs

[`docs/schema`](docs/schema/README.md) has an ER diagram (Mermaid, which GitHub draws) and a page
per table with columns, constraints and indexes. [tbls](https://github.com/k1LoW/tbls) generates it
from the migrations, and the descriptions come from `COMMENT ON` in the SQL. After adding a
migration:

```bash
scripts/schema-docs.sh   # needs only Docker; your local database is not touched
```

CI fails when `docs/schema` is out of date.

### API conventions

**Errors** are always `application/problem+json` ([RFC 9457](https://www.rfc-editor.org/rfc/rfc9457)),
including 401/403 from Spring Security and Spring MVC's own 405/415. Branch on `type`, never on
`title` or `detail` (those are for people):

| `type` (after `urn:problem-type:`) | Status | When |
|---|---|---|
| `validation-failed` | 400 | request body is invalid; `errors` maps field → reason |
| `invalid-cursor` / `invalid-link` | 400 | broken paging cursor / expired or used email link |
| `unauthenticated` / `invalid-credentials` | 401 | not logged in / wrong email or password |
| `forbidden` / `csrf-token-invalid` | 403 | missing role / missing or stale CSRF token |
| `not-found` / `conflict` | 404 / 409 | no such row (or not yours) / someone else saved first |
| `too-many-requests` | 429 | rate limits (with `Retry-After` and `retryAfter`), login lockout, email resend cooldown |
| `internal-error` | 500 | anything unexpected (logged, details never sent) |
| status name, e.g. `method-not-allowed` | any | other errors Spring raises itself |

Add a new type as a constant in `common/Problems.java`. The OpenAPI document declares the
`Problem` schema as the `4XX`/`5XX` response of every operation, so the frontend gets it as a
type; `ApiError.type` gives the name without the prefix.

**Validation** rules are written once, as Bean Validation annotations on the request records
(`@NotBlank`, `@Size`, `@Pattern`, `@Min` ...). The backend enforces them (`validation-failed`
above). `npm run gen:api` also turns them, through the OpenAPI document, into Zod schemas
(`frontend/src/lib/api/zod.gen.ts`), and every mutation checks its body with
`validate(zXRequest, body)` before sending. A failure throws the same `validation-failed` problem
locally, so forms show it like a server error without a round trip. Rules that need the database
(an email already used) stay on the server only. Write `@Pattern` with `^...$`: Java matches the
whole value, JavaScript searches inside it.

**Lists** come in two shapes:

- **Cursor** (`CursorPage`: `items`, `nextCursor`) for feeds and "load more" / infinite scroll,
  like `GET /api/notes?size=10&cursor=...`. Stable when rows are added meanwhile and fast at any
  depth (keyset `WHERE (updated_at, id) < (...)` on an index). Pass `nextCursor` back until it is
  `null`.
- **Page numbers** (`PageResponse`: `content`, `totalPages`, ...) only where people need "page 3 of
  10", like the admin user table. It costs a `count(*)` and gets slower with deep `OFFSET`s.

### Roles and permissions

Code checks **permissions**, never role names. Each user has one role; the `roles` and
`role_permissions` tables say what each role may do:

| Role | Permissions |
|---|---|
| USER | (none: only their own data) |
| SUPPORT | `USER_READ` |
| ADMIN | `USER_READ`, `USER_WRITE`, `PRODUCT_WRITE`, `NOTICE_SEND`, `AUDIT_READ`, `SETTINGS_WRITE` |

```java
@RequirePermission(Permission.USER_WRITE)
@PutMapping(ApiPaths.ADMIN_USER_ROLE)
public UserResponse changeRole(...)
```

To add a permission: a constant in `user/Permission.java`, grant it in a migration
(`INSERT INTO role_permissions ...`), protect the endpoint with `@RequirePermission`. To add a role:
a constant in `user/Role.java` and rows in `roles` / `role_permissions`. Permissions are read at
login and kept in the session; changing a user's role or disabling them logs them out everywhere,
so they never keep old permissions. `GET /api/auth/me` returns `permissions`, and the frontend's
`can(user, "USER_WRITE")` hides what would fail (the backend still checks every call).

The admin screen (`/admin`) searches users (email or name, role, status), changes roles, disables
and enables users, and shows the roles. A user's page (`/admin/users/{id}`) shows their last login
and logged-in devices, logs them out everywhere, and emails them a password reset link. Admins never
set or see passwords: the user picks a new one through the link, so nobody else ever knows it. Nobody can change their own role or disable themselves, and the last admin cannot be
demoted or disabled. Roles are edited in migrations, not on screen: a mistake there would change
everyone's access at once.

### Master data screens (products)

`/admin/products` is the pattern for a maintenance screen over reference data (needs
`PRODUCT_WRITE`): search by code or name, a paged list, one form that adds or edits.

- **Never deleted.** Turning off "Selling" (`active = false`) hides a product from the shop while
  old carts and orders still point at a real row.
- **Optimistic locking.** The form sends the `version` it loaded; `UPDATE ... WHERE id = ? AND
  version = ?` changes nothing if someone saved in between, and the API answers 409 instead of
  silently overwriting their change.
- **Unique codes** come from a database constraint; a duplicate SKU is a 409, not a 500.
- Search escapes `%` and `_`, so they match themselves.
- **CSV export and import** (`product.ProductCsv`, `ProductCsvService`): "Export CSV" downloads
  every product as `sku,name,price,active`, streamed from a MyBatis `Cursor` (no matter how many
  rows, memory stays flat), UTF-8 with a byte order mark so Excel opens it. Edit it and "Import CSV"
  it back:
  - Picking a file first sends it with `dryRun=true`: the screen shows how many products would be
    added, changed and left as they are, or a table of lines to fix. Only then can it be imported.
  - Each line is checked by the same annotations as the form (`ProductRequest`), plus numbers,
    true/false and SKUs that appear twice. One bad line and nothing is saved (one transaction);
    up to 5,000 lines per file.
  - New SKUs are added, changed ones updated; products missing from the file stay as they are (an
    import never deletes or stops selling anything by leaving it out).
  - Files saved by Excel in Japanese are Shift_JIS: anything that is not valid UTF-8 is read as
    Windows-31J. Cells starting with `=`, `+`, `-` or `@` are written with a leading `'` so a
    spreadsheet does not run them as formulas (CSV injection), and the `'` is removed on import.
  - Both are in the audit log (`PRODUCTS_EXPORTED`, `PRODUCTS_IMPORTED` with the counts).

The Admin menu shows only the screens the user's permissions allow (`adminSections` in
`frontend/src/lib/permissions.ts`); add a screen there and in `app/[lang]/(app)/admin/`.

### Search (pg_trgm)

The notes list (`GET /api/notes?q=`) and the shop (`GET /api/products?q=`) search with PostgreSQL's
own `pg_trgm` extension: no search server to run, and it works on Amazon RDS and any other
PostgreSQL.

- **Words anywhere.** `ILIKE '%word%'` normally reads the whole table; GIN trigram indexes
  (`gin_trgm_ops` on notes' title and body, products' SKU and name, in `V2` and `V5`) make it an
  index lookup. `NoteMapperTest` checks the plan uses them. Japanese works too, as long as the
  database's locale is not `C` (the default `en_US.UTF-8` is fine).
- **Typos.** `'kyto' <% title` is true when a word in the title is similar enough
  (`word_similarity` ≥ `pg_trgm.word_similarity_threshold`, 0.6 by default): one letter missing or
  extra is found, swapped letters often are not. Lower the threshold for looser matches.
- **Order.** Notes stay newest first, so the cursor pages keep working. The shop lists names that
  really contain the search first, then the closest ones (`word_similarity` descending).
- The notes page marks where the words appear (`lib/highlight.ts`); a note found through a typo has
  no mark.
- Long texts or many languages (stemming, "run" finding "running") call for PostgreSQL's
  `tsvector` full-text search or a search service such as OpenSearch; pg_trgm is the simple
  start.

### In-app notifications

The bell in the header shows how many notifications are unread (checked every minute and when the
tab gets focus); `/notifications` lists them newest first and opens each one's link.

- Any feature tells a user something with `NotificationService.notify(userId, title, body, link)`.
  It joins the caller's transaction, so the notice exists only if what it talks about was saved.
  Registration sends a welcome; password, email, two-factor and passkey changes leave a notice next
  to the email they already send.
- Admins with `NOTICE_SEND` send one to every enabled user from `/admin/notices` (one row per
  user, so read state is per user).
- `link` is a path inside the app only (`/shop`, never `https://...` or `//...`), so a notice
  cannot send users to another site.
- Every query is scoped by the user; someone else's notification is a 404.
- Read notifications are deleted after `app.notifications.read-retention` (90 days) by a daily
  job; unread ones stay.
- Each notification is also pushed to the user's browsers that turned on push (next section).

### Push notifications (Web Push)

The bell's notifications can also pop up on the user's phone or computer while the app is closed.
Account → **Push notifications** → **Turn on** in each browser (Chrome, Edge, Firefox, Safari;
on iPhone and iPad, from the app added to the Home Screen). **Send a test** checks it.

| What | How |
|---|---|
| Sending | `NotificationService.notify` / `notifyEveryone` call `PushService`, which adds one `push.send` task per browser to the task queue (in the same transaction). A busy push service (429, 5xx) is retried by the queue; one that says the subscription is gone (404, 410) makes the app forget it. Anything else can call `pushService.sendToUserLater(userId, PushMessage.of(title, body, "/path"))` |
| Protocol | The app speaks Web Push itself (`push/`): each message is encrypted for that one browser (RFC 8291, AES-128-GCM; the push service in between cannot read it), and every request carries a VAPID token signed with the server's key (RFC 8292). About 300 lines on the JDK's own ECDH, HKDF, AES-GCM and ECDSA, checked against the RFC's example in `PushEncryptionTest` |
| Browser | `frontend/public/sw.js`, a service worker that shows the notification and opens its link (paths inside the app only). It caches nothing. `src/lib/push.ts` subscribes; each visit re-saves the subscription, so the server knows it is still alive |
| Keys | `VAPID_PUBLIC_KEY` / `VAPID_PRIVATE_KEY` (base64url as `npx web-push generate-vapid-keys` prints them, or PEM). Locally, without them, the backend makes a pair at startup, so browsers subscribe again after a restart (automatically, on the next visit). On AWS, Terraform generates the pair into Secrets Manager (`push.tf`); in production nothing is generated, and push stays off without keys |
| Tests | `PushIntegrationTest` runs a fake push service, decrypts what it receives and checks the VAPID signature; the E2E test turns push on and off with a stand-in for the browser's push service |

Rules that keep it safe:

- **Only real push services.** The endpoint comes from the browser, so the server posts only to
  `app.push.allowed-hosts` (FCM, Mozilla, Apple, Microsoft by default) over https, never follows
  redirects, and refuses keys that are not points on P-256. Otherwise anyone could make the server
  send requests to internal addresses.
- **Logging out stops the pushes.** A subscription remembers the login session it was saved in;
  logging out, "log out other devices", a password change or an admin's "log out everywhere"
  deletes it on the server, and logging out in the browser also unsubscribes it there. A browser
  never carries one user's subscription over to the next person who logs in.
- **Short and private.** A push holds at most about 4 KB, so titles and bodies are cut
  (`PushMessage.of`); the text is encrypted end to end, but keep secrets out of it anyway: it shows
  on the lock screen.
- Push needs a secure context: https, or `http://localhost` / `http://127.0.0.1`. On a LAN or
  Tailscale address over plain http the card says the browser cannot do it.

Not needed? Delete the `push` package, `V14__create_push_subscriptions.sql`, `public/sw.js`,
`src/lib/push.ts`, `push-card.tsx`, `push.tf`, and the two calls in `NotificationService`.

### File uploads (note attachments)

Each note can hold files: open "0 files" under a note, then **Attach a file**. Images show as
thumbnails; other files download.

| What | How |
|---|---|
| Storage | Any S3-compatible store (`storage/ObjectStorage.java`). Locally the `storage` container (SeaweedFS, data in the `storage-data` volume); on AWS a private S3 bucket (`infra/terraform/app/storage.tf`). The database keeps the name, type and size (`note_attachments`); the bytes are in the bucket under `users/<user>/notes/<note>/<id>` |
| Upload | `POST /api/notes/{noteId}/attachments`, multipart, field `file`. The file goes through the backend, so the bucket stays private and no CORS or extra CSP is needed |
| Download | `GET /api/notes/{noteId}/attachments/{id}` streams it back after the owner check. Images open in the browser, everything else downloads (`Content-Disposition`); `nosniff` and the API's CSP stop a file from running as a page |
| Types | Only `png jpg jpeg gif webp pdf txt csv md`, by extension, and the first bytes must match (a page renamed to `cat.png` is refused). The content type sent back comes from this list, never from the browser. No SVG or HTML: they can carry scripts |
| Limits | 10 MB per file (`ATTACHMENT_MAX_SIZE`) and 10 files per note (the `notes.attachments-per-note` setting); the page checks both before sending, and the API answers 413 / 409 |
| Cleanup | Deleting an attachment, a note or an account deletes the files too, through the task queue (retried until storage answers). The nightly `orphanFiles` batch job sweeps up anything left over |
| Backups | On AWS the bucket keeps old versions for `storage_noncurrent_days` (30), so a deleted or overwritten file can be brought back; with `backup_copy_region` every file is also replicated to a bucket there |

For files much larger than 10 MB (video), let the browser upload straight to S3 with a presigned
URL instead: the backend then only signs the URL and records the result. That needs CORS on the
bucket and the bucket's host in the page's `connect-src`. Not needed? Delete the `attachment` and
`storage` packages, `V11__create_note_attachments.sql`, `note-attachments.tsx`, the `storage`
service and `storage.tf`.

### Background work: scheduled jobs, a task queue and batch jobs

Three tools, from small to large:

| Tool | Use it for | Example in the template |
|---|---|---|
| `@Scheduled` + `@SchedulerLock` (ShedLock) | Short, periodic housekeeping in the web app | Deleting expired email links and old login failures (hourly), read notifications after 90 days and failed tasks after 30 days (daily) |
| `TaskQueue.add(type, payload)` + a `TaskHandler` | Follow-up work of a change: must happen, may fail, can wait seconds | Deleting a note's or an account's files from storage |
| Spring Batch job | Long or heavy work over many rows or files, in its own process | `orphanFiles`: every night, deletes stored files that no attachment points to |

**Scheduled jobs.** Every backend instance runs the scheduler; ShedLock (`scheduling/SchedulingConfig`,
table `shedlock`) lets one of them run each job at a time. Name the lock after the job:

```java
@Scheduled(cron = "0 37 3 * * *")
@SchedulerLock(name = "notification-cleanup")
public void deleteOldReadNotifications() { ... }
```

Cron times are in the server's time zone (UTC on AWS).

**Task queue** (`queue/`, table `task_queue`). Add a task inside the transaction of the change that
needs it, so the two commit or roll back together (an "outbox"):

```java
@Transactional
public void delete(...) {
  String key = attachments.delete(...);   // the row
  storageCleanup.deleteLater(key);        // a task: storage.delete-object {key}
}
```

Workers on every instance poll every second and take tasks with `FOR UPDATE SKIP LOCKED`, so each
task runs once and a busy task never blocks the others. A task runs in one transaction with the
removal of its row: when it fails, its database changes roll back and it is tried again after 10 s,
20 s, 40 s, ... up to an hour; after 8 attempts it stays in the table with `failed_at` and
`last_error` (look with `SELECT * FROM task_queue WHERE failed_at IS NOT NULL`, retry with
`UPDATE task_queue SET failed_at = NULL, attempts = 0, run_at = now() WHERE id = ...`). A task can
run twice (a crash after the work, before the commit), so handlers must be safe to repeat. A new
kind of task is a `@Component` implementing `TaskHandler<YourPayloadRecord>`.

PostgreSQL is enough for thousands of tasks a minute and needs nothing new to run. Reach for SQS
or another broker when other systems publish the work too, or the volume is far beyond that.

**Batch jobs** (`batch/`, tables `BATCH_*`). The same image with the `batch` profile runs one job
and exits with 0 (done) or 1 (failed); Spring Batch records every run, its counts and where it
stopped. On AWS, EventBridge Scheduler starts each job as its own ECS task
(`infra/terraform/app/batch.tf`, `orphan_files_schedule`, default 04:30 in `batch_timezone`);
the Deploy workflow keeps those tasks on the deployed image. Locally:

```bash
cd backend && ./gradlew bootRun --args='--spring.profiles.active=batch --spring.batch.job.name=orphanFiles'
```

To run one on AWS now (Console: ECS → the cluster → Tasks → Run new task, family
`<prefix>-batch-orphan-files`, the private subnets and the tasks' security group) or with
`aws ecs run-task`. To add a job: a `Job` bean in `batch/`, and a line in `local.batch_jobs`.

### Rate limits

Every API call counts against a limit, per user (or per client IP before login), so one script or
one stuck browser cannot take the API for itself. Calls that are expensive or cost money, such as
sending email, get stricter limits of their own:

| Policy | Limit | Per | Where |
|---|---|---|---|
| `api` | 600 / minute | user (IP before login) | every API call |
| `sign-in` | 30 / 5 minutes | client IP | log in, passkey login, the code after a social login (on top of the per-email lockout) |
| `sign-up` | 20 / hour | client IP | register |
| `email` | 10 / hour | user (IP before login) | resend confirmation, forgot password, change email, admin "send reset link" |
| `upload` | 100 / hour | user | note attachments |
| `push-test` | 10 / hour | user | Account → Push notifications → Send a test |
| `broadcast` | 10 / hour | user | admin notices to everyone |

Over a limit, the answer is 429 (`too-many-requests`) with `Retry-After` in seconds and a
message such as "Try again in 3 minutes.", which the page shows. Limits allow bursts: all
`limit` calls may come at once, after which one more is allowed every period / limit.

To limit a method, name a policy on it and add the policy to `app.rate-limits.policies` in
`application.yaml` (a name with no policy stops the app at startup):

```java
@RateLimit("sign-up")
@PostMapping(ApiPaths.AUTH_REGISTER)
public UserResponse register(...)
```

The counts live in Valkey, so they hold across all backend instances, with one small key per
caller that expires on its own (`ratelimit/gcra.lua`: the generic cell rate algorithm, one
atomic script using Valkey's clock). If Valkey is down, calls are let through rather than refused.
`RATE_LIMITS_ENABLED=false` turns them all off. The integration tests run with them off, except
`RateLimitIntegrationTest`. On AWS, the WAF's per-IP limits stop floods before they reach the
app; these limits work on any cloud and know who is logged in.

### Audit log

Logins (and failed ones), changes people make to their own account, and everything admins do
are written to `audit_events`: when, what, who, to what, from which IP and browser, and details
such as a role before and after. Admins with `AUDIT_READ` read it at `/admin/audit`, filtered by
action, email or dates; a user's admin page links to everything about that user.

Record an event where the change is made, inside its transaction, so a change is never saved
without its record and a rolled-back change leaves none:

```java
audit.event(AuditAction.USER_ROLE_CHANGED)
    .target("user", user.id())
    .detail("from", user.role())
    .detail("to", role)
    .record();
```

The actor is the logged-in user unless `.actor(...)` says otherwise; the IP and browser come from
the current request. Details are read by people, so never put passwords, codes, tokens or message
bodies in them. A new kind of event is a constant in `AuditAction`; after `npm run gen:api` the
screen lists it and names it from the constant (`USER_ROLE_CHANGED` → "User role changed").

Rows are only ever added: a trigger refuses `UPDATE`, and there are no foreign keys, so the record
outlives the user it mentions. A daily job deletes events older than `app.audit.retention`
(400 days; check what your own rules require). Application logs are for finding bugs and are
thrown away quickly; this table is for answering "who did this, and when?".

### Settings admins change on screen

Some things should change without a deploy. Admins with `SETTINGS_WRITE` change them at
`/admin/settings`:

| Setting | Default | What it does |
|---|---|---|
| `sign-up.open` | on | Off: registering answers 403 and the sign-up page says sign-up is closed |
| `announcement` | empty | One line at the top of every page, such as planned maintenance |
| `notes.attachments-per-note` | 10 | How many files one note may have |

Each setting is a constant in `settings/Setting.java` with its type (on/off, a whole number, one
line of text), default and description; the table `app_settings` holds only values that differ
from the default, so adding a setting needs no migration. Read one anywhere:

```java
if (!settings.isOn(Setting.SIGN_UP_OPEN)) {
  throw new ForbiddenException("Sign-up is closed for now.");
}
int max = settings.number(Setting.ATTACHMENTS_PER_NOTE);
```

Values are kept in memory and read again every 30 seconds, so reading a setting on every request
costs nothing; the instance that saved a change uses it at once, the others within 30 seconds.
Saving sends the version that was shown, so two admins cannot overwrite each other (409), and
every change goes to the audit log with the value before and after. `GET /api/settings/public`
gives pages the announcement and whether sign-up is open, before login too.

Keep what differs between environments (URLs, sizes of servers) and anything secret in
`application.yaml` and environment variables: a setting is for what an admin decides.

### Talking to other systems: calling an API, receiving webhooks

Two samples show both directions, with the parts that are easy to get wrong.

**Calling an API** (`integration/exchangerate/`): the cart shows its total in US dollars and euros
too, from the ECB reference rates at [Frankfurter](https://frankfurter.dev) (free, no key).

| What | How |
|---|---|
| Client | An interface with `@GetExchange` (`ExchangeRateApi`); Spring makes the client (`@ImportHttpServices`). Base URL and timeouts in `application.yaml` (`spring.http.serviceclient.exchange-rates.*`); every client waits at most 2 s to connect and 5 s for an answer (`spring.http.clients.*`) |
| Retries | `@Retryable` on `RatesFetcher.fetch`: up to 3 tries, 200 ms then 400 ms apart with jitter, only for timeouts, 5xx and 429 (a 400 means our request is wrong; trying again will not help). It goes on a separate bean because it works through a proxy. The HTTP client is the JDK's (`spring.http.clients.imperative.factory: jdk`): Apache HttpClient, which the S3 client brings along, would otherwise be picked and quietly retry 429 and 503 itself |
| When it is down | `ExchangeRateService` keeps the last good answer, asks again after an hour, and when that fails keeps showing the old answer for up to 3 days; after that the page shows the yen total alone. A page never fails because of another service |
| Tests | `ExchangeRateIntegrationTest` points the client at a local stand-in (`FakeExchangeRates`) that can answer 503, 400, ... |

Point it elsewhere with `EXCHANGE_RATES_URL`. For your own API: copy the interface, add a group
to `ExchangeRateConfig`, and keep retries on calls that are safe to repeat (GET, or a POST with an
idempotency key).

**Receiving webhooks** (`integration/webhook/`): an inventory system tells the shop that a price
changed or a product is discontinued, at `POST /api/webhooks/inventory`. Messages follow
[Standard Webhooks](https://www.standardwebhooks.com/), the format Svix, Resend, Clerk and others
use:

| Step | How |
|---|---|
| Who sent it | `webhook-signature: v1,<base64 HMAC-SHA256 of "id.timestamp.body">` with a shared secret (`INVENTORY_WEBHOOK_SECRET`, raw or `whsec_` + base64), checked over the exact bytes received, in constant time. Several signatures are allowed, so the secret can be rotated without a gap. No secret configured: 404 |
| Replays | `webhook-timestamp` must be within 5 minutes |
| Repeats | Senders retry until they get a 2xx, so each `webhook-id` is recorded (`webhook_events`) and a repeat answers 204 and does nothing. Ids are forgotten after 30 days |
| Slow work | The message goes on the task queue in the same transaction, and the answer is 204 at once; the change is made by the queue, with its retries |
| Order | Messages can arrive out of order; a change older than the product's last update is ignored |

Try it with the backend running (`scripts/send-webhook.sh` signs with the local secret):

```bash
scripts/send-webhook.sh price-changed MUG-001 1500
```

On AWS, Terraform generates the secret into Secrets Manager (`webhooks.tf`); give its value to the
sender. The endpoint needs no login and no CSRF token: the signature is its authentication.

### Load testing (k6)

`loadtest/api.js` is a [k6](https://grafana.com/docs/k6/) script: one test user logs in once, and
every virtual user then does what a person does (profile, notes list, products, unread count, and
writes a note that it deletes again). It fails when more than 1% of calls fail, when the slowest
5% take over 500 ms, or when any call is rate limited.

```bash
docker compose run --rm k6
```

That is the smoke profile: 1 user for 30 seconds against the backend on this machine, the same
check CI runs on the production images before the E2E tests. For real load:

```bash
docker compose run --rm -e PROFILE=load -e VUS=50 k6
```

`PROFILE=load` ramps up to `VUS` users (default 20) over a minute, holds 3 minutes and ramps down.
Every call counts against the per-user rate limit (600 a minute), so **turn rate limits off on
the environment under test** (`RATE_LIMITS_ENABLED=false`), or the run fails with `rate_limited`.
Point it elsewhere with `LOADTEST_BASE_URL` in `.env` and the test user's `-e EMAIL=... -e
PASSWORD=...`. Run it against staging, not production: it writes notes, and its traffic is
indistinguishable from an attack for the WAF. On a laptop, 20 users gave about 95 requests a
second with 95% answered within 13 ms; watch the same run in Grafana (Monitoring) to see where
time goes.

### Frontend patterns

Each common page shape has one working example to copy:

| Pattern | Where | How |
|---|---|---|
| Server rendering (SSR) | `/shop` product list | A Server Component (`components/shop/product-list.tsx`) calls the API with `serverApi()` (`lib/api/server.ts`: typed like the browser client, passes on the session cookie) inside `<Suspense>`, so the shell shows at once and the products stream in |
| Search in the URL | `/shop?q=mug` | `next/form` submits as a client-side navigation; the URL can be shared and Back undoes a search, and the form works before JavaScript loads |
| Optimistic update | cart `+` / `-` / Add to cart | `useSetCartQuantity` changes the cached cart at once (`lib/cart.ts`), rolls back on error, then takes the server's cart |
| Infinite scroll | `/notifications` | `LoadMore` (`components/layout/load-more.tsx`) loads the next cursor page near the bottom (IntersectionObserver) and is a real button too. `/notes` keeps an explicit "Load more" |
| Loading | `[lang]/(app)/loading.tsx` | Shown at once while a page is prepared |
| Errors | `[lang]/(app)/error.tsx`, `global-error.tsx` | "Try again" re-renders the page (`retry()`); the header stays |
| 404 | `app/[lang]/not-found.tsx` (`[...missing]` sends unknown URLs there) | A ghost that floats (still for users who ask for less motion) and talks when poked |
| Dark mode | header and home page | `ThemeToggle` cycles light, dark, system; next-themes sets the `dark` class before the page paints |

### Languages (English and Japanese)

Every screen is in English and Japanese, and **the URL does not say which**: `/notes` is the
same address in both.

- **Which language**: the `locale` cookie, else the browser's Accept-Language (then kept in the
  cookie). `src/proxy.ts` rewrites `/notes` to `app/[lang]/notes`, and both languages are
  prerendered (`generateStaticParams` in `app/[lang]/layout.tsx`), so pages stay static.
  `/ja/notes` switches to Japanese and redirects to `/notes`, for a link that must open in one.
- **The account remembers it**: `users.locale` is set at sign-up from the page's language and
  changed on the Account page (`PUT /api/account/locale`). After logging in on another browser,
  the app switches to the account's language.
- **Text**: one file per area in `frontend/src/i18n/messages/` with `en` and `ja` side by side;
  `ja` is typed by `en`, so a missing translation fails `npm run typecheck`. Client components
  use `const { m, format } = useI18n()`; pages use `pageI18n(params)` and
  `titleFrom((m) => m.notes.title)`. Dates go through `format.dateTime()` / `format.date()`.
- **Links**: pages live under `[lang]` but URLs have no language, so use `@/components/link`
  and `useAppRouter()` (`lib/routes.ts` types their hrefs); ESLint forbids `next/link` and
  `next/navigation`'s `useRouter` and `redirect`.
- **Backend**: text for people is in `backend/src/main/resources/messages.properties` (English)
  and `messages_ja.properties`. Error details (`detail`, and the field messages in `errors`)
  follow the request's `Accept-Language`, which the frontend sets to the page's language;
  anything else gets English. Bean validation messages come out in the same language.
  Emails and notifications follow the recipient's `users.locale`, since they are read later.
- **Backend errors**: throw with a key, not a sentence: `new NotFoundException("error.notFound.note")`,
  `new ConflictException("error.cart.full", max)`. Validation annotations take
  `message = "{validation.sku}"`. `MessagesTest` fails when a key is missing from either file or
  is used in code (or an email template) but written nowhere. Messages go through MessageFormat:
  `{0}` is an argument, `''` an apostrophe.
- **Emails**: templates say `#{mail.verifyEmail.intro}` instead of the words; `Mailer.send(to,
  locale, subject, template, model)` renders them in that language. Durations are
  `Durations.describe(ttl)` ("24 hours", "24時間").
- **Another language**: add it to `locales` in `src/i18n/config.ts` and `Languages.java`, then
  add it to every messages file (the typecheck lists what is missing) and a
  `messages_<tag>.properties` (MessagesTest lists what is missing).

### GraphQL sample (for learning)

The app talks REST. Next to it, `POST /api/graphql` serves a small GraphQL schema over the same
data, to see how the two compare. Open **GraphQL** in the header: pick an example, run it, and
read what REST would need for the same thing.

```graphql
{ me { displayName notes(first: 3) { nodes { title } } cart { total lines { product { name } } } } }
```

| What | Where |
|---|---|
| Schema | `backend/src/main/resources/graphql/schema.graphqls`; locally also at `/api/graphql/schema` |
| Resolvers | `graphql/GraphQlController.java`: `@QueryMapping`, `@SchemaMapping` (a field runs only when asked for), `@MutationMapping` |
| N+1 | `CartLine.product` uses `@BatchMapping`: one `WHERE id IN (...)` for all lines, not one query per line |
| Validation | `createNote` takes `NoteDtos.CreateNoteRequest`, so the rules are the same as `POST /api/notes` |
| Errors | Still HTTP 200, with `errors[].extensions.classification` (`BAD_REQUEST`, `NOT_FOUND`); other failures say only `INTERNAL_ERROR` (`GraphQlConfig`) |
| Limits | Queries deeper than 8 levels or with more than 200 fields are rejected before they run. Production turns off introspection and `/api/graphql/schema` |
| Security | Same as REST: session cookie and CSRF header (`lib/graphql.ts` adds it), and every resolver goes through the REST services |
| Frontend | `components/graphql/` (the playground) and `lib/graphql.ts` (a 20-line `fetch` client) |

When to reach for it: several clients (web, mobile, partners) that each want a different shape,
or screens that show deep, connected data. For one Next.js frontend with generated OpenAPI types,
REST stays simpler: HTTP caching works, and errors are status codes. Not needed? Delete the
`graphql` packages (backend and frontend), `schema.graphqls`, the `spring.graphql` settings, the
`GraphQL` nav line and the dependency.

### Adding a feature (the sample `notes` feature is the pattern)

1. **Migration**: add `backend/src/main/resources/db/migration/V7__create_xxx.sql` with
   `COMMENT ON` for the table, then run `scripts/schema-docs.sh`. Never edit a migration that
   has been applied anywhere; add a new one instead.
2. **Backend**: a record for the row, a `@Mapper` interface + `resources/mapper/XxxMapper.xml`,
   a service with `@Transactional`, a `@RestController` with validated request records. Errors
   are thrown with keys in `messages.properties` and `messages_ja.properties`.
3. **Types**: `npm run gen:api` updates `frontend/src/lib/api/schema.d.ts`.
4. **Frontend**: hooks in `src/lib/queries.ts`, components with shadcn/ui
   (`npx shadcn@latest add dialog`), a page under `src/app/[lang]/(app)/`, its text in
   `src/i18n/messages/` (English and Japanese).
5. **Tests**: an integration test with `ApiClient` (backend) and a Playwright scenario.

## Project layout

```
backend/                 Spring Boot (Gradle Kotlin DSL)
  src/main/java/.../auth   login, registration, lockout, CSRF
  src/main/java/.../note   sample feature (CRUD, cursor paging, optimistic locking)
  src/main/java/.../product, .../cart   products in PostgreSQL, carts in Valkey with a TTL
  src/main/java/.../user   users + admin API
  src/main/java/.../attachment, .../storage   note files and the S3 client
  src/main/java/.../scheduling, .../queue, .../batch   ShedLock, the task queue, Spring Batch jobs
  src/main/java/.../notification, .../push   the bell, and Web Push to browsers
  src/main/java/.../integration   calling another API (exchange rates), receiving a webhook
  src/main/java/.../ratelimit   per-user and per-IP rate limits in Valkey
  src/main/java/.../audit   the audit log (who did what, append-only)
  src/main/java/.../settings   settings admins change on screen
  src/main/java/.../graphql   GraphQL study sample (schema in resources/graphql)
  src/main/resources/db/migration   Flyway SQL (schema)
  src/main/resources/db/seed        demo users and products (local only)
  src/main/resources/mapper         MyBatis XML
frontend/                Next.js (App Router)
  src/app/[lang]           pages, once per language ((app)/ = logged-in area)
  src/i18n                 languages: config, messages (en + ja), useI18n
  src/components/ui        shadcn/ui components
  src/lib/api              typed API client, CSRF, error handling
  public/sw.js             service worker for push notifications
  e2e/                     Playwright tests
infra/terraform/         AWS (bootstrap = state bucket, app = everything else)
loadtest/                k6 load test
compose.yaml             local stack
.github/                 CI, CodeQL, Trivy, deploy, Dependabot
```

## Why these choices

- **Flyway over Liquibase**: migrations are plain SQL (PostgreSQL features like `uuidv7()` just
  work), Spring Boot ships a first-party starter, and Flyway Community stays Apache 2.0 while
  Liquibase 5 moved to the FSL. Liquibase shines when one changelog must target many databases.
- **MyBatis**: the SQL you review is the SQL that runs. Mappers are tested against a real
  PostgreSQL (`@MybatisTest` + Testcontainers).
- **Session cookie instead of JWT**: the session lives server-side (Spring Session JDBC, shared by
  all instances), the cookie is `HttpOnly` + `SameSite=Lax`, and logout really logs out.
- **Valkey for short-lived data**: carts change often, belong to one user and may simply expire,
  so they live in Valkey (`cart:<userId>` hashes with a 7-day TTL) instead of PostgreSQL. Valkey
  is the open-source (BSD) fork of Redis that AWS, Google Cloud and most Linux distributions
  ship; any Redis-compatible server works. Prices are always read from PostgreSQL, never from
  the cache. Sessions stay in PostgreSQL so that a cache restart logs nobody out.
- **Email over plain SMTP**: Spring Mail talks to any provider (Amazon SES, SendGrid, Postmark,
  your own server) with four environment variables and no vendor SDK. Mailpit plays the server
  locally and in tests, so the integration and E2E tests open real emails and click their links.
  Every email has an HTML part and a plain-text part, rendered by Thymeleaf from
  `backend/src/main/resources/templates/mail/<name>.html` and `.txt` (`layout.html` is the frame,
  `parts.html` the button). Values are escaped in HTML; tables and inline styles only, because
  email clients drop `<style>` blocks. Preview them in Mailpit, which also scores client support
  (HTML Check tab).
- **S3 protocol for files**: the AWS SDK's S3 client is used only as a client of the S3 API,
  which Google Cloud Storage (interoperability mode), Cloudflare R2, Backblaze B2, MinIO-style
  servers and SeaweedFS all speak; set `STORAGE_ENDPOINT` and keys and nothing else changes.
  SeaweedFS (Apache 2.0) plays S3 locally and in the tests, since MinIO stopped publishing images.
- **Task queue in PostgreSQL**: follow-up work is saved in the same transaction as the change,
  which a separate broker cannot do without a second system to keep in step. `SKIP LOCKED` makes
  the table a proper queue; there is nothing new to run, back up or secure.
- **Web Push without a library or a cloud service**: the protocol is three short RFCs, and the
  JDK already has every algorithm they need. The Java libraries for it are years behind and pull
  in BouncyCastle; Firebase Cloud Messaging or Amazon SNS would tie the app to one vendor for what
  every browser does over the open standard anyway.
- **HTTP interfaces and `@Retryable` from Spring itself**: Spring Framework 7 has retries built in
  and Spring Boot 4 builds API clients from an annotated interface, so OpenFeign, Resilience4j and
  Spring Retry are not needed. Webhooks follow Standard Webhooks rather than a made-up scheme, so
  senders can use its libraries and readers already know the rules.
- **Rate limits in the app as well as the WAF**: the WAF sees only IP addresses and exists only on
  AWS; the app knows the user, so it can be fair to an office behind one address and strict on
  the few calls that send email. A dozen lines of Lua in Valkey, which is already there, replace a
  rate limiting library.
- **Audit log in its own table**: a row written in the same transaction as the change cannot
  go missing, and SQL answers "everything this admin did last month" in a query. Shipping it to a
  log service instead would tie it to one vendor and lose that guarantee.
- **Trivy for security scanning**: one open-source (Apache 2.0) tool covers the images we ship,
  lockfiles, committed secrets, Dockerfiles and Terraform, with no account or service to sign up
  for. CodeQL reads our own code; Trivy checks everything around it.
- **k6 for load tests**: tests are plain JavaScript in the repository, thresholds turn a run into
  pass or fail, and it is one binary (or image) with nothing to install on the server.
- **OpenTelemetry for traces and metrics**: the open standard every monitoring service reads
  (X-Ray, CloudWatch, Grafana, Datadog, Google Cloud, Azure Monitor), so moving to another one is
  a collector setting, not a code change. Spring Boot 4 ships it as a starter; no agent to attach.
- **JSpecify null safety**: every package is `@NullMarked`, like Spring Framework 7 itself, so
  IntelliJ IDEA flags a possible `null` wherever one is not declared `@Nullable`.
- **Static rendering + client data fetching**: pages prerender into a static shell (fast, cheap);
  data comes from the API with TanStack Query. The backend is the only security boundary.

## Security

- Spring Security 7: session fixation protection, CSRF (cookie → `X-XSRF-TOKEN` header, token
  rotated on login), method security (`@PreAuthorize`), 401/403 as JSON.
- Passwords: BCrypt through `DelegatingPasswordEncoder` (`{bcrypt}` prefix, upgradeable),
  12+ characters; the same error for unknown email and wrong password.
- Lockout: 5 failed logins for one email from one client IP lock that pair for 15 minutes. A
  stranger who knows your email can lock out only themselves, and unknown emails lock the same
  way, so a 429 reveals nothing. The client IP is the rightmost untrusted `X-Forwarded-For`
  entry (Tomcat trusts only private-network proxies), so it cannot be spoofed from outside.
- Email links (confirmation, password reset): 256-bit random tokens, stored only as SHA-256
  hashes, single use, short-lived (24 h / 1 h), at most one per minute per user. "Forgot password"
  answers the same for unknown addresses; a reset logs the user out on every device and lifts the
  login lockout. Unverified users can still log in (a banner asks them to confirm).
- Account page (`/account`): changing the password, changing the email address and deleting the
  account all ask for the current password, and wrong guesses count towards the login lockout.
  A password change logs out every other device and emails the user. A new email address is used
  only after the link sent to it is opened (a typo cannot lock anyone out); then the old address
  is told and every device is logged out. Deleting removes the user's rows (`ON DELETE CASCADE`)
  and publishes `UserDeletedEvent` so other stores (the Valkey cart) clean up too; the last
  admin cannot delete themselves.
- Two-factor authentication (TOTP, RFC 6238, implemented in `auth/Totp.java`): turned on from
  the account page with any authenticator app (QR code or a typed key). It is switched on only
  after the app shows a working code, so a half-finished setup cannot lock anyone out. Login then
  answers `401 mfa-required` after a correct password, and no session starts until the code is
  sent too; wrong codes count towards the login lockout, and each code works once (the last used
  30-second step is stored). Ten backup codes (about 59 bits each, stored as SHA-256) are shown
  once and can be replaced. The secrets are encrypted with AES-256-GCM under
  `MFA_ENCRYPTION_KEY` (Terraform keeps it in Secrets Manager; **never change it**, or users with
  two-factor on cannot log in). Turning it off needs the password; an admin can turn it off for a
  user who lost their phone, which also logs them out everywhere.
- Passkeys (WebAuthn, Spring Security's `Webauthn4JRelyingPartyOperations` with the app's own
  MyBatis tables `passkeys` / `passkey_users`): added from the account page (needs the password),
  then "Log in with a passkey" on the login page. User verification (fingerprint, face, PIN) is
  required, so a passkey login skips the password and the two-factor code. Discoverable
  credentials: the login asks for no email, so it cannot be used to probe for accounts. Each
  ceremony's challenge is kept in the session and works once. The relying party is
  `PASSKEY_RP_ID` (a host name) used from `PASSKEY_ORIGINS`; locally that is
  `http://localhost:<FRONTEND_PORT>`. **Browsers refuse passkeys on an IP address** such as
  `http://127.0.0.1`, and on plain http other than localhost: open the app at `localhost` to try
  them, and use HTTPS in production (Terraform passes the site's URL).
- Social login (Spring Security's OAuth 2.0 Client, `auth.SocialLogin`): "Continue with Google"
  and the like on the login and sign-up pages, for each provider that has a client id
  (`GOOGLE_CLIENT_ID` / `GITHUB_CLIENT_ID` / `OIDC_*` with their secrets; Terraform:
  `social_login`, see `infra/terraform/app/social.tf`). Register
  `<site>/api/auth/social/callback/<google|github|oidc>` as the redirect address. Locally the
  `oidc` service in compose.yaml is a mock provider whose page takes any user name and the claims
  to send (`{"email": "you@example.com", "email_verified": true}` makes an account). The rules:
  - A provider account that is linked (`user_identities`, by the provider's stable id, never the
    email) logs in as its user. One that is not makes a new account, only with an address the
    provider says is verified and that nobody here has. It is **never linked to an existing
    account by matching the email**: that user logs in as usual and links it on the account page
    (a POST starts the link, so another site cannot link its own account at the provider).
  - With two-factor authentication on, the provider counts as the password: the browser comes
    back to `/login?step=code` and no session starts until a code is sent
    (`POST /api/auth/social/code`, the same lockout as the login form). A passkey still skips it.
  - An account made this way has no password (`users.password_hash` is NULL, `hasPassword: false`).
    It sets one through the emailed reset link; until then the settings that ask for the current
    password say so. The last way to log in (no password, passkey or other social login) cannot
    be unlinked. The provider's tokens are not kept, and linking or unlinking sends a security
    notice.
- Devices: the account page lists every session of the user (browser, IP, last activity, taken
  from Spring Session) and logs out one device or all others. The API names a session by a hash
  of its id, so the session cookie value never appears in a response.
- Terms of service: registration needs the "I agree" box (`acceptTerms`, checked by the API
  too), and `terms_acceptances` records which version each user agreed to and when. The current
  version is `TERMS_VERSION` (default `2026-12-01`); change it whenever `/terms` or `/privacy`
  changes, and every logged-in user gets a dialog that only "I agree" or "Log out" closes. Earlier
  agreements stay as the record. The pages' text is a sample to replace.
- Every query is scoped by the owner (`WHERE owner_id = ...`), so ids cannot be probed (404).
- RFC 9457 problem details; internal errors never leak.
- Headers: strict CSP for the API, CSP/`X-Frame-Options`/`Referrer-Policy` etc. for pages.
  (Pages use `'unsafe-inline'` scripts to stay statically rendered; switch to nonces in
  `src/proxy.ts` if your threat model needs it, see the Next.js CSP guide.)
- Open-redirect-safe `?next=` handling, non-root containers, read-only root filesystem for the backend on ECS.
- Least-privilege database user: Flyway migrates as the schema owner; the app runs as
  `app_runtime` (read/write on tables, no DDL), created by `db/roles/afterMigrate.sql` in the
  `prod` profile.
- AWS: private subnets for app and DB, passwords generated by Terraform into Secrets Manager
  (never in Terraform state), encrypted storage, TLS 1.2+/1.3 only on the load balancer, WAF with managed rules and per-IP rate limits (stricter on
  `/api/auth/*`), GitHub OIDC deploys (no stored AWS keys).
- CI: CodeQL (our own code), Dependabot (updates) and Trivy (`.github/workflows/trivy.yml`).
  Trivy scans both production images (vulnerabilities in OS packages, the backend's jars and the
  frontend's `node_modules`, plus secrets baked into a layer) and the repository (the frontend
  lockfile, committed secrets, Dockerfiles and Terraform). A fixable HIGH or CRITICAL fails the
  job; MEDIUM and up go to the Security tab (Code scanning); it runs weekly too, for
  vulnerabilities published since. The images take the latest OS fixes when built (`apt-get
  upgrade` / `apk upgrade`), and the frontend image drops npm, which the server never uses.
  Settings kept on purpose are marked next to the Terraform resource with
  `#trivy:ignore:<ID>` and the reason (a public load balancer, S3-managed keys, ...); accepted
  vulnerabilities go in `.trivyignore`. Scan locally with
  `docker run --rm -v /var/run/docker.sock:/var/run/docker.sock aquasec/trivy:0.77.0 image app-backend`.

## Deploying to AWS

1. Create the state bucket once:
   `cd infra/terraform/bootstrap && terraform init && terraform apply -var="bucket_name=<unique-name>"`
2. `cd ../app`, copy `backend.hcl.example` → `backend.hcl` and `terraform.tfvars.example` →
   `terraform.tfvars`, then `terraform init -backend-config=backend.hcl && terraform apply`.
3. In GitHub, add repository variables `AWS_DEPLOY_ROLE_ARN` (Terraform output),
   `AWS_REGION` and `APP_PREFIX` (`<name>-<environment>`, e.g. `app-dev`).
4. Push to `main` (or run the Deploy workflow): images go to ECR tagged with the commit SHA, and
   each service moves to a new task definition revision pinned to those images. If the new
   tasks fail their health checks, ECS rolls back to the previous revision on its own.
5. Open the `url` output. Add an ACM certificate (`certificate_arn`) before real users arrive:
   without HTTPS, cookies are not marked `Secure`. With your own DNS name, also set `site_url`
   so links in emails use it.
6. Email: set `mail_domain` to send through Amazon SES, add the DKIM records from the
   `mail_dns_records` output to your DNS, and request SES production access (a new account can
   only send to verified addresses). Without it, emails are dropped with a log line.

After changing a task definition in Terraform (environment variables, CPU...), run the Deploy
workflow: Terraform registers the revision, the workflow rolls it out with the current images.

**Scaling**: both services autoscale between `min_tasks` (1) and `max_tasks` (4) on CPU
(`scale_cpu_percent`, 60) and on load balancer requests per task (`scale_requests_per_task`,
1000/min). Any task can serve any request: sessions are in PostgreSQL, carts in Valkey, and
ElastiCache Serverless scales on its own. Database storage grows up to 5x by itself. Each backend
task gets `db_connection_budget / (max_tasks x 2)` connections (x 2 because a deploy runs old and
new tasks side by side), so raise `db_connection_budget` with a bigger `db_instance_class`. For
read-heavy apps, `db_read_replica = true` adds a replica, and the backend sends `readOnly`
transactions to it (`ReadReplicaConfig`); a replica lags by milliseconds, so read your own fresh
writes inside the writing transaction.

**Rotating the database passwords**: ECS reads secrets only when a task starts, so passwords do
not rotate on their own. Bump `db_password_version` in `terraform.tfvars`, `terraform apply`, then
run the Deploy workflow. New tasks migrate with the new master password and set the new
`app_runtime` password on startup.

Rough cost of the defaults in Tokyo (NAT gateway, ALB, RDS `db.t4g.micro`, ElastiCache Serverless
for Valkey at its minimum, two small Fargate tasks, WAF): about USD 110–160/month, an estimate; check the AWS Pricing Calculator. `terraform destroy` removes it all (set
`deletion_protection = false` first).

## Monitoring

| What | Where (AWS) | Where (locally) |
|---|---|---|
| Logs, one JSON line each with `traceId` | CloudWatch Logs `/ecs/<prefix>/backend` and `/frontend` | the terminal |
| Traces of API calls and queue tasks | AWS X-Ray (`tracing_sampling_probability`, 10% of requests) | Grafana → Explore → Tempo |
| Load balancer, tasks, database | CloudWatch metrics, and the `<prefix>` dashboard (`dashboard_url` output) | – |
| The backend's own metrics | CloudWatch namespace `<prefix>`: logins and failed logins (`app.audit.events`), database connections in use and waited for | Grafana → Explore → Prometheus (everything) |
| Every request to the load balancer | S3 `<prefix>-alb-logs-<account>`, kept `alb_log_retention_days` (90); query with Athena | – |

**Alarms** go to the SNS topic `<prefix>-alarms` and, with `alarm_email` set, to that address
(confirm the subscription email). They fire on: 5xx from the load balancer or either service
(10 in 5 minutes), API p99 over 2 s for 15 minutes, a task failing health checks for 10 minutes,
service CPU or memory over 85%, database CPU over 80%, database storage under 10% free,
connections over 90% of `db_connection_budget`, and more than `login_failure_alarm_threshold`
(100) failed logins in 5 minutes. Each sends again when it is back to OK.

The backend reports through OpenTelemetry (`spring-boot-starter-opentelemetry`): every HTTP call,
outgoing API call, Valkey command and queue task becomes a span, and the trace ID is in every log
line, so a log line leads to its trace and back. On AWS an OpenTelemetry collector (AWS Distro)
runs next to the backend in the same task and forwards traces to X-Ray and the metrics listed in
`monitoring.tf` to CloudWatch; the rest are dropped there, because each CloudWatch metric costs
money. To add one, record it with Micrometer (`meterRegistry.counter("app.thing", ...)`) and add
its name to the collector's `metric_declarations`. The queue's once-a-second polling is not
traced (`QueueObservations`), or it would bury everything else.

To see traces and metrics locally:

```sh
docker compose --profile observability up -d
```

then put `OTLP_EXPORT=true` in `.env`, restart `bootRun`, use the app and open Grafana at
http://localhost:3001 (Explore → Tempo for traces, Prometheus for metrics). Without the flag
nothing is sent and nothing needs to run.

## Backups and restore

| What | Where | Kept |
|---|---|---|
| Any point in time (to the second, about 5 minutes behind) | RDS automated backups | `db_backup_retention_days` (7) |
| Daily snapshot, 03:00 JST | AWS Backup vault `<prefix>` | `db_backup_retention_days` (7) |
| Monthly snapshot, the 1st | AWS Backup vault `<prefix>` | `backup_monthly_retention_days` (365) |
| Copies of both snapshots | vault `<prefix>-copy` in `backup_copy_region` | same as above |
| Last snapshot when the instance is deleted | RDS (`<prefix>-final`) | until you delete it |
| Attached files: old and deleted versions | S3 bucket `<prefix>-files-<account>` (versioning) | `storage_noncurrent_days` (30) |
| Attached files: a copy of every new file | bucket `<prefix>-files-copy-<account>` in `backup_copy_region` | same |

A deleted file comes back by deleting its "delete marker" (S3 console → the bucket → Show
versions); the row in `note_attachments` is in the database backups. The automated backups also survive a deleted instance (`delete_automated_backups = false`) until
their retention runs out. For production, set `backup_copy_region` (e.g. `ap-northeast-3`, Osaka):
the snapshots and the secrets (database passwords, two-factor key) are then in a second region too.
`backup_vault_lock = true` stops anyone deleting snapshots early (governance mode: an administrator
can still lift it). Valkey is not backed up on purpose: it only holds carts; sessions are in
PostgreSQL.

**Local database**: `scripts/db-backup.sh` saves the `db` container to `backups/*.dump`
(git-ignored), and `scripts/db-restore.sh backups/<file>.dump` drops the local database and puts
the dump back. The backend reconnects on its own.

**Restoring on AWS** (example names for `name = "app"`, `environment = "prod"`; times are UTC):

1. Restore into a new instance next to the live one. From a snapshot instead, open AWS Backup →
   Backup vaults → `app-prod` → the recovery point → Restore, with the same subnet group,
   security group and parameter group.

   ```
   aws rds restore-db-instance-to-point-in-time --source-db-instance-identifier app-prod --target-db-instance-identifier app-prod-restored --restore-time 2026-12-12T01:23:00Z --db-subnet-group-name app-prod --db-parameter-group-name app-prod --vpc-security-group-ids $(aws rds describe-db-instances --db-instance-identifier app-prod --query 'DBInstances[0].VpcSecurityGroups[0].VpcSecurityGroupId' --output text) --no-publicly-accessible
   ```

2. When it is `available`, swap the names. The app keeps its address, so it reconnects by itself;
   it shows errors for the few minutes in between. Writes made after the restore time stay in
   `app-prod-old`.

   ```
   aws rds modify-db-instance --db-instance-identifier app-prod --new-db-instance-identifier app-prod-old --apply-immediately
   ```

   ```
   aws rds modify-db-instance --db-instance-identifier app-prod-restored --new-db-instance-identifier app-prod --apply-immediately
   ```

3. Point Terraform at the restored instance, then apply to bring back its settings (deletion
   protection, backups, monitoring). With `db_read_replica`, also `terraform state rm
   'aws_db_instance.replica[0]'` and delete the old replica: Terraform creates a new one.

   ```
   terraform state rm aws_db_instance.main && terraform import aws_db_instance.main app-prod && terraform apply
   ```

4. Once you are sure, delete the old one (it keeps a final snapshot).

   ```
   aws rds modify-db-instance --db-instance-identifier app-prod-old --no-deletion-protection --apply-immediately
   ```

   ```
   aws rds delete-db-instance --db-instance-identifier app-prod-old --final-db-snapshot-identifier app-prod-old-final
   ```

Practise step 1 every few months with a throw-away name, check that it becomes `available`, and
delete it with `--skip-final-snapshot`: a backup you have never restored is only a hope.

If the whole region is down, the copies in `app-prod-copy` and the replicated secrets (same names)
are in `backup_copy_region`: restore the newest copy there and run the app against it (this
template does not build the second region for you).

**The two-factor key** (`<prefix>/mfa-key` in Secrets Manager) encrypts the authenticator secrets
stored in the database, so every backup needs that same key to be useful. Never change it. Keep a
copy of its value offline, e.g. in your password manager:

```
aws secretsmanager get-secret-value --secret-id app-prod/mfa-key --query SecretString --output text
```

A deleted secret can be brought back for 30 days (`aws secretsmanager restore-secret`). If the key
is lost anyway, an administrator can turn two-factor authentication off per user (Admin → Users →
the user) and they set it up again.

## Running on another cloud

Only `infra/terraform` is AWS-specific. The application uses no AWS service directly: the S3
client speaks the S3 protocol, which most providers offer. Both images take
their settings from environment variables, so Google Cloud Run, Azure Container Apps,
Kubernetes or a single VM with Docker Compose all work. You need:

- **Valkey 8+ or Redis 7+** (Memorystore, Azure Managed Redis, or a container).
- **PostgreSQL 16+** (18 recommended) with two users: a schema owner for migrations and a login
  role for the app (Flyway creates the latter if the owner may `CREATE ROLE`).
- **Backend container** (port 8080, health check `/actuator/health/readiness`):

  | Variable | Value |
  |---|---|
  | `SPRING_PROFILES_ACTIVE` | `prod` (set in the image) |
  | `DB_URL` | `jdbc:postgresql://<host>:5432/<db>?sslmode=require` |
  | `DB_MIGRATION_USERNAME` / `DB_MIGRATION_PASSWORD` | the schema owner |
  | `DB_USERNAME` / `DB_PASSWORD` | the app role, e.g. `app_runtime` (password `[A-Za-z0-9]` only) |
  | `APP_SECURITY_SECURE_COOKIES` | `true` behind HTTPS (the default in `prod`) |
  | `DB_POOL_SIZE` | connections per backend instance (default 10); keep instances x this below `max_connections` |
  | `DB_READ_URL` | optional JDBC URL of a read replica for `readOnly` transactions |
  | `APP_BASE_URL` | the public address of the frontend, e.g. `https://app.example.com` (links in emails) |
  | `APP_NAME` | the product name in emails and authenticator apps (default `App`) |
  | `MAIL_HOST` / `MAIL_PORT` / `MAIL_USERNAME` / `MAIL_PASSWORD` / `MAIL_FROM` | any SMTP service with STARTTLS (no `MAIL_HOST`: emails are dropped with a log line) |
  | `CACHE_ENDPOINT` | `<host>:<port>` of Valkey/Redis in cluster mode with TLS (`prod` expects that; change `spring.data.redis` in `application-prod.yaml` for a single server) |
  | `STORAGE_BUCKET` / `STORAGE_ENDPOINT` / `STORAGE_REGION` | a private bucket and the S3 API address, e.g. `https://storage.googleapis.com` (GCS) or `https://<account>.r2.cloudflarestorage.com` (R2). No endpoint means Amazon S3 |
  | `STORAGE_ACCESS_KEY` / `STORAGE_SECRET_KEY` | the bucket's HMAC keys; leave them out to use the platform's credentials (AWS role) |
  | `VAPID_PUBLIC_KEY` / `VAPID_PRIVATE_KEY` | push notifications: a P-256 pair from `npx web-push generate-vapid-keys` (same on every instance; without it push is off). `VAPID_SUBJECT` is a `mailto:` for push services (default `mailto:` + `MAIL_FROM`) |
  | `INVENTORY_WEBHOOK_SECRET` | the sample webhook's shared secret (at least 16 bytes; without it the endpoint answers 404) |
  | `EXCHANGE_RATES_URL` | optional; default `https://api.frankfurter.dev/v1`. The backend needs outbound HTTPS for it (and for push services) |
  | `RATE_LIMITS_ENABLED` | optional; `false` turns the app's rate limits off (default on; limits are in `application.yaml`) |
  | `OTLP_EXPORT` / `OTLP_ENDPOINT` | optional; `true` sends traces and metrics over OTLP/HTTP to that collector (default `http://localhost:4318`), e.g. Grafana Cloud, Google Cloud's or Azure's OpenTelemetry collector |
  | `TRACING_SAMPLING_PROBABILITY` | optional; share of requests traced (default 0.1 in `prod`) |

- **Frontend container** (port 3000) with `BACKEND_URL` pointing at the backend.
- **One public origin**: route `/api/*` to the backend and everything else to the frontend (a
  load balancer path rule or an ingress). Without that, the frontend forwards `/api/*` to
  `BACKEND_URL` itself, which also works (it buffers request bodies up to 50 MB:
  `proxyClientMaxBodySize` in `next.config.ts`). Keep cookies first-party; no CORS is configured.
- If the proxy in front is not on a private network, set `server.tomcat.remoteip.internal-proxies`
  to its addresses so the login lockout and the rate limits see real client IPs.

## Before you build a real product

- Rename the package (`com.example.app`), the `name` in Terraform and the page titles, and set
  `APP_NAME` (the name in emails and authenticator apps).
- Remove the demo accounts and products (`db/seed`) and the hint on the login page.
- Replace the sample text of `/terms` and `/privacy` (have it reviewed), and set `TERMS_VERSION`
  to its date.
- Set `certificate_arn`, `db_multi_az = true`, `min_tasks = 2` and `backup_copy_region` for production,
  and practise a restore once (see "Backups and restore").

## 日本語

Spring Boot 4.2（Java 25）＋ Next.js 16.5 ＋ PostgreSQL 18 のフルスタック・テンプレートです。
クローンしてすぐに機能開発を始められるよう、次のものが最初から入っています。

- **バックエンド**：Spring Boot 4.2、MyBatis（SQL は XML に書く）、Flyway によるマイグレーション、
  Valkey（Redis 互換。カートのような一時データを期限つきで持つ）、
  Spring Security（セッション Cookie・CSRF・メール＋IP ごとのログイン締め出し）、OpenAPI（Swagger UI）
- **フロントエンド**：Next.js 16.5（App Router）、shadcn/ui、TanStack Query。API の型はバックエンドの
  OpenAPI から自動生成（Java の項目名を変えると TypeScript のビルドで気づける）
- **テスト**：Testcontainers で本物の PostgreSQL を使う結合テスト、Vitest、Playwright の E2E
- **Docker**：`docker compose --profile app up --build` だけで全部が動く
- **AWS**：Terraform で VPC・ALB・ECS Fargate・RDS・ElastiCache Serverless（Valkey）・ECR・WAF・
  GitHub OIDC のデプロイ用ロールを作成
- **CI**：GitHub Actions（テスト・E2E・負荷試験の小さな確認・Terraform の検証）、CodeQL、Dependabot、Trivy（脆弱性の検査）

### すぐ動かす

```bash
docker compose --profile app up --build
```

http://localhost:3000 を開き、`user@example.com` / `user-password`（サポートは
`support@example.com` / `support-password`、管理者は `admin@example.com` / `admin-password`）でログインできます。

PC でほかのアプリがポート（5432・6379・1025・8025・8333・8090・8080・3000）を使っているときは、`.env.example` を
`.env` にコピーして `DB_PORT` `CACHE_PORT` `MAIL_PORT` `MAIL_UI_PORT` `STORAGE_PORT` `OIDC_PORT` `BACKEND_PORT` `FRONTEND_PORT` を書きかえます（`.env` は git に入りません）。
Docker Compose・`./gradlew bootRun`・`npm run dev` などがすべてこれを読みます。
開発サーバーの画面が動く（JS が届く）のは `localhost` と `127.0.0.1` だけです（Chrome は `http://localhost` のパスワードを
保存しないので `http://127.0.0.1:3000` が便利）。ほかの端末から開くときは `ALLOWED_DEV_ORIGINS=100.64.0.1,my-pc` のように足します。

### コードを変えたときの自動反映

フロントエンドは保存すればすぐ反映されます。バックエンドは Spring Boot DevTools が入っていて、
コンパイルし直されたクラスを見つけると数秒で自動で再起動します（セッションは PostgreSQL にあるので
ログインしたまま）。コンパイルのしかたは2つです。

- ターミナル：`./gradlew bootRun` を動かしたまま、別のターミナルで `./gradlew -t classes`
  （保存するたびにコンパイル）
- IntelliJ IDEA：`BackendApplication` を実行し、変えたら **Build → Build Project**（Ctrl+F9）。
  自動にするなら **Settings → Build, Execution, Deployment → Compiler → Build project
  automatically** と **Settings → Advanced Settings → Allow auto-make to start even if developed
  application is currently running** をオン

DevTools は開発のときだけ使う依存（`developmentOnly`）なので、jar や Docker イメージには入りません。

### 一時データ（Valkey）とカートのサンプル

ログインして「Shop」を開くと、商品（PostgreSQL）をカート（Valkey）に入れられます。カートは
`cart:<ユーザーID>` のハッシュで、さわらないまま7日たつと自動で消えます（`app.cart.ttl`）。値段は
毎回 PostgreSQL から読むので、キャッシュの値で払わせることはありません。セッションは PostgreSQL の
ままなので、Valkey を再起動してもログアウトされません。

### メールとアカウント（メール確認・パスワード再設定・アカウント画面）

登録するとメールアドレスの確認リンクが届き、確認するまで画面の上にお知らせが出ます（ログインはできます）。
ログイン画面の「Forgot your password?」から、パスワード再設定のリンクを送れます。手元ではメールは外に
出ず、Mailpit が受け取って http://localhost:8025 で読めます。

メールは HTML とテキストの両方を送ります。中身は `backend/src/main/resources/templates/mail/` の
`<名前>.html` と `.txt`（Thymeleaf）で、枠は `layout.html`、ボタンは `parts.html` です。メールソフトは
`<style>` を捨てるので、表と style 属性だけで書きます。Mailpit の「HTML Check」で、どのメールソフトで
崩れるかも見られます。メールに出る名前は `APP_NAME` で変えます。文は `#{mail....}` で
`messages.properties`（英語）と `messages_ja.properties`（日本語）から取り、受け取る人の言語
（`users.locale`）で送ります。

- リンクの中身は 256 ビットの乱数で、DB には SHA-256 のハッシュだけを保存。1回使うと消え、確認は
  24時間・再設定は1時間で切れます。同じ人には1分に1通まで
- 「パスワードを忘れた」は、登録のないアドレスにも同じ答えを返します（だれが登録しているか探れないように）
- 再設定すると、すべての端末でログアウトし、ログインの締め出しも解けます
- 「Account」画面（右上の名前から）で、表示名・パスワード・メールアドレスを変えたり、退会したりできます。
  パスワード・メール・退会は今のパスワードを聞き、まちがいはログインの締め出しにも数えます
- パスワードを変えると、ほかの端末はログアウトし、本人にお知らせのメールが届きます
- 新しいメールアドレスは、そこへ送ったリンクを開くまで使われません（打ちまちがいで入れなくならないように）。
  切りかわると古いアドレスにお知らせが届き、すべての端末でログアウトします
- 退会すると、その人の行は `ON DELETE CASCADE` で消え、`UserDeletedEvent` を受けて Valkey のカートも消えます。
  最後の管理者は退会できません
- 2段階認証（TOTP）：Account 画面から、Google Authenticator や 1Password などのアプリで設定します
  （QR コードか、手で打つキー）。アプリが出したコードが通ってから有効になるので、設定の途中で
  入れなくなることはありません。有効にすると、パスワードが合っていても `401 mfa-required` が返り、
  コードを送るまでセッションは始まりません。まちがったコードはログインの締め出しに数え、同じコードは
  2回使えません。予備コード10個（SHA-256 で保存）は1回だけ表示し、作り直せます。秘密の値は
  `MFA_ENCRYPTION_KEY` で AES-256-GCM の暗号にして保存します（本番は Terraform が Secrets Manager に
  置きます。**あとから変えないこと**。変えると2段階認証の人が全員ログインできなくなります）。
  解除は今のパスワードが要ります。スマホをなくした人は、管理者が解除できます（その人は全端末でログアウト）
- パスキー：Account 画面で追加し（今のパスワードが要ります）、ログイン画面の「Log in with a passkey」で
  入れます。指紋・顔・PIN の確認を必須にしているので、パスキーでのログインはパスワードも2段階認証の
  コードも聞きません。メールアドレスを打たずに入るので、登録の有無も探れません。保存は自前の
  `passkeys` / `passkey_users` 表（MyBatis）、検証は Spring Security の WebAuthn です。
  **ブラウザは IP アドレス（`http://127.0.0.1` など）ではパスキーを使わせません**。手元で試すときは
  `http://localhost:<FRONTEND_PORT>` で開いてください。本番は HTTPS が必要です
- ソーシャルログイン（Spring Security の OAuth 2.0 Client、`auth.SocialLogin`）：client id を入れた
  サービスごとに、ログイン・登録画面へ「Continue with Google」などのボタンが出ます（`GOOGLE_CLIENT_ID` /
  `GITHUB_CLIENT_ID` / `OIDC_*` と、それぞれの secret。Terraform は `social_login`、
  `infra/terraform/app/social.tf`）。サービス側には `<サイト>/api/auth/social/callback/<google|github|oidc>`
  を戻り先として登録します。手元では compose.yaml の `oidc` が模擬のサービスで、どんなユーザー名でも
  入れ、送る中身（`{"email": "you@example.com", "email_verified": true}` でアカウントができる）も選べます。
  決まり：
  - つないだアカウント（`user_identities`。サービスの変わらない ID で見て、メールアドレスでは見ない）は
    その人としてログインします。つないでいなければ新しいアカウントを作りますが、サービスが「確認ずみ」と
    言うアドレスで、ここにまだだれもいないときだけです。**メールアドレスが同じというだけで、いまの
    アカウントにはつなぎません**。その人はふつうにログインしてから Account 画面でつなぎます（つなぐのは
    POST から始めるので、ほかのサイトが自分のアカウントをつながせることはできません）
  - 2段階認証がオンなら、サービスでのログインをパスワードのかわりとみなし、`/login?step=code` に戻って
    コードを送るまでセッションは始まりません（`POST /api/auth/social/code`。ログイン画面と同じ締め出し）。
    パスキーは今までどおりコードなし
  - この方法で作ったアカウントにはパスワードがありません（`users.password_hash` が NULL、`hasPassword: false`）。
    メールで届く再設定のリンクで決めます。それまでは、今のパスワードを聞く設定でその旨を出します。
    最後のログイン手段（パスワード・パスキー・ほかのソーシャルログインがない）は外せません。サービスの
    トークンは持たず、つないだ・外したときはセキュリティのお知らせを送ります
- 「Devices」には、ログインしている端末（ブラウザ・IP・最後に使った時刻）が並び、1台ずつ、またはほかの全部を
  ログアウトできます。API では端末をセッション ID のハッシュで呼ぶので、Cookie の値は外に出ません
- 利用規約：登録には「I agree」のチェックが要ります（`acceptTerms`。API でも確かめます）。だれが
  どの版にいつ同意したかは `terms_acceptances` 表に残ります。今の版は `TERMS_VERSION`（既定は
  `2026-12-01`）。`/terms` や `/privacy` の文を変えたらこれも変えると、ログイン中の人に「I agree」か
  「Log out」でしか閉じられない画面が出ます。前の版への同意も記録として残ります。2つのページの文は
  見本なので、公開前に差しかえてください
- 本番は SMTP ならどのサービスでも使えます。AWS では `mail_domain` を入れると Amazon SES を用意し、
  DNS に入れる DKIM のレコードを `mail_dns_records` に出します。新しい SES は送り先が確認済みの
  アドレスだけ（サンドボックス）なので、公開前に本番利用を申請します

### アプリ内のお知らせ

画面右上のベルに、まだ読んでいないお知らせの数が出ます（1分ごとと、タブに戻ったときに確かめます）。
`/notifications` に新しい順に並び、押すとそのお知らせのリンク先へ飛びます。

- どの機能からでも `NotificationService.notify(userId, title, body, link)` で知らせられます。呼んだ側と
  同じトランザクションに入るので、知らせる中身が保存されたときだけ残ります。登録したときの「ようこそ」と、
  パスワード・メール・2段階認証・パスキーを変えたときのお知らせ（メールと一緒）が入っています
- `NOTICE_SEND` を持つ管理者は `/admin/notices` から全員（止めていない人）に送れます。1人1行なので、
  読んだかどうかは人ごとです
- `link` はアプリの中のパス（`/shop` など）だけ。`https://...` や `//...` は断るので、外のサイトへは飛ばせません
- どの問い合わせも本人のものに絞るので、ほかの人のお知らせは 404 です
- 読んだお知らせは `app.notifications.read-retention`（90日）たつと毎日のジョブが消します。読んでいないものは残します
- お知らせは、プッシュ通知をオンにしたブラウザにも届きます（次の節）

### プッシュ通知（Web Push）

ベルのお知らせを、アプリを閉じていてもスマホや PC の通知として出せます。アカウント画面の
**Push notifications** → **Turn on** をブラウザごとに押します（Chrome・Edge・Firefox・Safari。iPhone・iPad は
ホーム画面に追加したアプリから）。**Send a test** で届くか確かめられます。

| 項目 | しくみ |
|---|---|
| 送り方 | `NotificationService.notify` / `notifyEveryone` が `PushService` を呼び、ブラウザ1つにつき1つ `push.send` のタスクをキューに積みます（同じトランザクションで）。プッシュのサービスが混んでいる（429・5xx）ときはキューがやり直し、「もうない」（404・410）と言われたら購読を消します。ほかの機能からは `pushService.sendToUserLater(userId, PushMessage.of(題, 本文, "/パス"))` |
| 通信の決まり | `push/` が Web Push を自分で話します。メッセージはそのブラウザだけが読めるように暗号化し（RFC 8291・AES-128-GCM。間のプッシュのサービスにも読めません）、毎回サーバーの鍵で署名した VAPID のトークンをつけます（RFC 8292）。JDK に入っている ECDH・HKDF・AES-GCM・ECDSA で 300 行ほど。RFC の見本の値と同じになることを `PushEncryptionTest` で確かめています |
| ブラウザ側 | `frontend/public/sw.js`（Service Worker）が通知を出し、押されたらリンク先（アプリの中のパスだけ）を開きます。何もキャッシュしません。購読は `src/lib/push.ts`。開くたびに購読を送り直すので、サーバーは生きている購読を知っています |
| 鍵 | `VAPID_PUBLIC_KEY` / `VAPID_PRIVATE_KEY`（`npx web-push generate-vapid-keys` が出す base64url か PEM）。手元で未設定なら起動のたびに鍵を作るので、再起動のあとはブラウザが購読し直します（次に開いたとき自動で）。AWS では Terraform が鍵を作って Secrets Manager に入れます（`push.tf`）。本番では作らず、鍵がなければプッシュは止まったままです |
| テスト | `PushIntegrationTest` がにせのプッシュのサービスを立て、届いたものを復号し、VAPID の署名を確かめます。E2E はブラウザのプッシュのサービスの代わりを置いてオン・オフを確かめます |

安全のための決まり：

- **本物のプッシュのサービスにだけ送る**：送り先の URL はブラウザから来るので、`app.push.allowed-hosts`
  （既定は FCM・Mozilla・Apple・Microsoft）の https にだけ送り、リダイレクトはたどらず、P-256 の点でない鍵は断ります。
  そうしないと、だれでもサーバーに中のアドレスへ通信させられてしまいます
- **ログアウトしたら届かない**：購読は保存したときのログインを覚えていて、ログアウト・「ほかの端末をログアウト」・
  パスワードの変更・管理者の「全端末ログアウト」でサーバーから消えます。ブラウザでのログアウトはブラウザ側の購読も
  解きます。次にそのブラウザでログインした別の人に、前の人の通知が届くことはありません
- **短く、秘密は入れない**：1回のプッシュは 4KB ほどまでなので、題と本文は切りつめます（`PushMessage.of`）。
  中身は端から端まで暗号化されますが、ロック画面に出るので秘密は書かないでください
- プッシュは安全な接続でしか使えません：https か `http://localhost` / `http://127.0.0.1`。LAN や Tailscale の
  アドレスを http で開いたときは、カードに「このブラウザでは使えない」と出ます

要らなければ `push` パッケージ・`V14__create_push_subscriptions.sql`・`public/sw.js`・`src/lib/push.ts`・
`push-card.tsx`・`push.tf` と、`NotificationService` の2か所の呼び出しを消してください。

### ロールと権限

コードで見るのは**権限**で、ロールの名前は見ません。ユーザーはロールを1つ持ち、ロールごとの権限は
`roles` と `role_permissions` の表にあります（USER：なし、SUPPORT：`USER_READ`、ADMIN：`USER_READ` `USER_WRITE` `PRODUCT_WRITE` `NOTICE_SEND` `AUDIT_READ` `SETTINGS_WRITE`）。
API は `@RequirePermission(Permission.USER_WRITE)` のように守ります。

- 権限を足す：`user/Permission.java` に定数 → マイグレーションで `role_permissions` に行を足す → API に `@RequirePermission`
- 権限はログインのときに読んでセッションに持ちます。ロールを変えたり止めたりしたユーザーは全端末でログアウトするので、古い権限が残りません
- フロントは `GET /api/auth/me` の `permissions` を見て、`can(user, "USER_WRITE")` でできないボタンを隠します（API でも必ず確かめます）
- 管理画面（`/admin`）でユーザーを探す（メールか名前・ロール・状態）・ロールの変更・止める／戻す・ロールの一覧ができます。
  ユーザーの画面（`/admin/users/{id}`）では最後のログインとログイン中の端末を見て、全端末からログアウトさせたり、
  パスワード再設定のメールを送ったりできます。管理者がパスワードを決めたり見たりはできません（本人がリンクから決めるので、ほかの人は知りません）。自分自身は変えられず、最後の管理者は外せません。
  ロールの中身は画面ではなくマイグレーションで変えます（まちがえると全員の権限が一度に変わるので）

### マスタの管理画面（商品）

`/admin/products` は、マスタ（商品のような基本のデータ）を直す画面の見本です（`PRODUCT_WRITE` が要ります）。
コードか名前で探す・ページで分けた一覧・足すと直すを1つのフォームで、の形です。

- **消さない**：「Selling」を外す（`active = false`）とお店から見えなくなり、前のカートや注文は本物の行を指したままです
- **楽観ロック**：フォームは読んだときの `version` を送り、`UPDATE ... WHERE id = ? AND version = ?` で、
  あいだにほかの人が保存していたら何も変えずに 409 を返します（だまって上書きしない）
- **コードの重複**は DB の一意制約で止め、500 ではなく 409 を返します
- 検索の `%` `_` は文字そのものとして探します
- **CSV の書き出しと取りこみ**（`product.ProductCsv`・`ProductCsvService`）：「Export CSV」で全商品を
  `sku,name,price,active` の CSV にします。MyBatis の `Cursor` で流すので、何行あってもメモリは増えません。
  Excel で開けるよう、UTF-8 に BOM をつけます。直して「Import CSV」で戻せます
  - ファイルを選ぶと、まず `dryRun=true` で送ります。追加・変更・そのままの数か、直す行の表が出て、
    それから取りこめます
  - 1行ずつ、フォームと同じ注釈（`ProductRequest`）と、数字・true/false・同じ SKU が2回ないかを確かめます。
    1行でもまちがいがあれば何も保存しません（1つのトランザクション）。1ファイル 5,000 行まで
  - 新しい SKU は追加、ちがうものは変更します。ファイルにない商品はそのままです（書かなかったからといって、
    消したり販売を止めたりはしません）
  - 日本語の Excel で保存した CSV は Shift_JIS です。UTF-8 として読めないときは Windows-31J で読みます。
    `=` `+` `-` `@` で始まるセルは、表計算ソフトが式として動かさないよう頭に `'` をつけて書き出し
    （CSV インジェクション対策）、取りこむときに外します
  - どちらも監査ログに残ります（`PRODUCTS_EXPORTED`、`PRODUCTS_IMPORTED` は件数つき）

Admin のメニューは権限で見られる画面だけ出します（`frontend/src/lib/permissions.ts` の `adminSections`）。
画面を足すときはここと `app/[lang]/(app)/admin/` に足します。

### 検索（pg_trgm）

メモの一覧（`GET /api/notes?q=`）とショップ（`GET /api/products?q=`）は、PostgreSQL についてくる
`pg_trgm` で探します。検索用のサーバーはいらず、Amazon RDS でもほかの PostgreSQL でも動きます。

- **どこにあることばでも**：`ILIKE '%ことば%'` はふつう表を全部読みますが、GIN のトライグラム索引
  （メモのタイトルと本文、商品の SKU と名前に `gin_trgm_ops`。`V2` と `V5`）で索引を引くだけになります。
  索引が使われることは `NoteMapperTest` で確かめています。DB のロケールが `C` でなければ日本語も探せます
  （ふつうの `en_US.UTF-8` で大丈夫）
- **打ちまちがい**：`'kyto' <% title` は、タイトルに十分似たことばがあれば当たります
  （`word_similarity` が `pg_trgm.word_similarity_threshold` 以上。ふつうは 0.6）。1文字ぬけ・多いは見つかり、
  入れかわりは見つからないこともあります。ゆるくしたいときは値を下げます
- **並び**：メモは新しい順のまま（カーソルのページ分けがそのまま使えます）。ショップは、本当にふくむ名前を先に、
  そのあと近い順（`word_similarity` の大きい順）に出します
- メモの画面は当たったところに印をつけます（`lib/highlight.ts`）。打ちまちがいで見つかったメモには印はつきません
- 長い文章や、ことばの形のちがい（run で running も）まで探すなら、PostgreSQL の `tsvector` の全文検索や
  OpenSearch のような検索サービスにします。pg_trgm は手軽な始め方です

### ファイルのアップロード（メモの添付）

メモごとにファイルをつけられます。メモの下の「0 files」を開いて **Attach a file**。画像は小さく表示し、ほかはダウンロードします。

| 何 | どうしているか |
|---|---|
| 置き場所 | S3 互換ならどこでも（`storage/ObjectStorage.java`）。手元は `storage` コンテナ（SeaweedFS。中身は `storage-data` ボリューム）、AWS は非公開の S3 バケット（`infra/terraform/app/storage.tf`）。DB には名前・種類・大きさだけ（`note_attachments`）、中身はバケットの `users/<ユーザー>/notes/<メモ>/<id>` |
| 上げる | `POST /api/notes/{noteId}/attachments`（multipart、項目名 `file`）。バックエンドを通すので、バケットは非公開のまま、CORS も CSP の追加も要りません |
| 落とす | `GET /api/notes/{noteId}/attachments/{id}`。持ち主か確かめてから流します。画像はブラウザで開き、ほかはダウンロード（`Content-Disposition`）。`nosniff` と API の CSP で、ファイルがページとして動くのを止めます |
| 種類 | `png jpg jpeg gif webp pdf txt csv md` だけ。拡張子に加えて先頭のバイトも見ます（`cat.png` に名前を変えた HTML は断る）。返す種類はこの表から決め、ブラウザが言ってきたものは使いません。SVG・HTML は中にスクリプトを入れられるので入れていません |
| 上限 | 1つ 10MB（`ATTACHMENT_MAX_SIZE`）、メモ1つに10個（設定 `notes.attachments-per-note`）。画面でも送る前に確かめ、API は 413・409 を返します |
| 後片づけ | 添付・メモ・アカウントを消すと、ファイルもタスクキューで消します（ストレージが答えるまでやり直す）。取り残しは毎晩のバッチ `orphanFiles` が掃除します |
| バックアップ | AWS ではバケットが古い版を `storage_noncurrent_days`（30）日残すので、消したり上書きしたりしたファイルも戻せます。`backup_copy_region` を入れると、別リージョンのバケットにも写します |

10MB よりずっと大きいファイル（動画など）は、ブラウザから S3 へ直接上げる（署名つき URL）ほうが向いています。バックエンドは URL に署名して結果を記録するだけになります。そのときはバケットの CORS と、ページの `connect-src` にバケットのホストが要ります。要らなければ、`attachment`・`storage` パッケージ、`V11__create_note_attachments.sql`、`note-attachments.tsx`、`storage` サービス、`storage.tf` を消してください。

バックエンドを `./gradlew bootRun` で動かしているときは、`compose.yaml` のコンテナが1つも動いていないときだけ全部を立ち上げます。前から動かしていた人は、一度だけ次を流してください。

```bash
docker compose up -d
```

### 定期ジョブ・タスクキュー・バッチ

小さいものから3つあります。

| 道具 | 向いていること | テンプレートの例 |
|---|---|---|
| `@Scheduled` ＋ `@SchedulerLock`（ShedLock） | Web アプリの中の、短い定期の片づけ | 期限切れのメールのリンク・古いログイン失敗（毎時）、読んでから90日たったお知らせ・30日たった失敗タスク（毎日）を消す |
| `TaskQueue.add(種類, 中身)` ＋ `TaskHandler` | 変更のあとに必ずやりたいこと（失敗しうる・数秒待てる） | メモやアカウントを消したときの、ストレージのファイル削除 |
| Spring Batch のジョブ | 多くの行やファイルをなめる、長い・重い処理（別のプロセス） | `orphanFiles`：毎晩、どの添付も指していないファイルを消す |

**定期ジョブ**：スケジューラーはどのインスタンスでも動き、ShedLock（`scheduling/SchedulingConfig`・表 `shedlock`）が1つのジョブを同時に1台だけに走らせます。`@SchedulerLock(name = "ジョブ名")` をつけるだけです。cron の時刻はサーバーのタイムゾーン（AWS では UTC）です。

**タスクキュー**（`queue/`・表 `task_queue`）：変更と同じトランザクションの中でタスクを足します（アウトボックス）。変更がロールバックすればタスクも消えます。各インスタンスのワーカーが1秒ごとに `FOR UPDATE SKIP LOCKED` で取るので、タスクは1回だけ動き、重いタスクがほかを待たせません。失敗すると DB の変更は戻り、10秒・20秒・40秒…（最大1時間）あとにやり直し、8回だめなら `failed_at` と `last_error` をつけて残します（見る：`SELECT * FROM task_queue WHERE failed_at IS NOT NULL`）。2回動くことがある（作業のあと、コミットの前に落ちた）ので、ハンドラーは何度やっても同じ結果になるように書きます。新しい種類は `TaskHandler<中身のレコード>` を実装した `@Component` です。1分に数千件くらいまでは PostgreSQL で足ります。ほかのシステムも仕事を入れる、量がずっと多い、となったら SQS などを考えます。

**バッチ**（`batch/`・表 `BATCH_*`）：同じイメージを `batch` プロファイルで動かすと、ジョブを1つ走らせて、成功なら 0、失敗なら 1 で終わります。Spring Batch が毎回の結果・件数・どこまで進んだかを残します。AWS では EventBridge Scheduler が、ジョブごとの ECS タスクを起こします（`infra/terraform/app/batch.tf`。`orphan_files_schedule`、既定は `batch_timezone` の 4:30）。Deploy のワークフローがそのタスクも新しいイメージに合わせます。手元で動かすとき：

```bash
cd backend && ./gradlew bootRun --args='--spring.profiles.active=batch --spring.batch.job.name=orphanFiles'
```

### 回数制限

API の呼び出しは、すべてユーザーごと（ログイン前はアクセス元の IP ごと）に回数を数えます。1つのスクリプトや
止まらなくなったブラウザが API をひとりじめできないようにするためです。メールを送るなど、重いもの・お金のかかるものは、
さらにきびしい制限を別につけています。

| 名前 | 回数 | 数える単位 | どこ |
|---|---|---|---|
| `api` | 1分に 600 回 | ユーザー（ログイン前は IP） | すべての API |
| `sign-in` | 5分に 30 回 | IP | ログイン・パスキーでのログイン・ソーシャルログインのあとのコード（メールごとの締め出しとは別に） |
| `sign-up` | 1時間に 20 回 | IP | 新規登録 |
| `email` | 1時間に 10 回 | ユーザー（ログイン前は IP） | 確認メールの再送・パスワードを忘れた・メールの変更・管理者の「再設定メールを送る」 |
| `upload` | 1時間に 100 回 | ユーザー | メモの添付 |
| `push-test` | 1時間に 10 回 | ユーザー | Account → プッシュ通知 → テスト送信 |
| `broadcast` | 1時間に 10 回 | ユーザー | 管理者からの一斉通知 |

こえると 429（`too-many-requests`）で、`Retry-After`（秒）と「Try again in 3 minutes.」のような文が返り、画面にはその文が出ます。
決めた回数まではまとめて呼べて、そのあとは「期間 ÷ 回数」ごとに1回ずつ増えていきます。

メソッドに制限をつけるときは、名前を書いて、`application.yaml` の `app.rate-limits.policies` にその名前を足します
（足し忘れると起動しません）：

```java
@RateLimit("sign-up")
@PostMapping(ApiPaths.AUTH_REGISTER)
public UserResponse register(...)
```

数は Valkey に置くので、backend が何台あっても同じ数え方になります。呼ぶ人ごとに小さなキーが1つで、勝手に消えます
（`ratelimit/gcra.lua`。GCRA という方式を、Valkey の時計で1回の操作でやる短いスクリプト）。Valkey が止まったときは、
断らずに通します。`RATE_LIMITS_ENABLED=false` で全部切れます。結合テストは切った状態で動かし、`RateLimitIntegrationTest`
だけがつけて確かめます。AWS では WAF の IP ごとの制限が、大量のアクセスをアプリの手前で止めます。こちらはどのクラウドでも
動き、だれがログインしているかも分かる制限です。

### 監査ログ

ログイン（失敗も）、本人が自分のアカウントを変えたこと、管理者がしたことは全部 `audit_events` に残ります。
いつ・何を・だれが・何に・どの IP とブラウザから、それにロールの前と後のような中身です。
`AUDIT_READ` を持つ管理者が `/admin/audit` で、操作の種類・メール・日付でしぼって見られます。
管理画面のユーザーのページからは、その人に関係するものだけを開けます。

変更をするその場所で、同じトランザクションの中で書きます。変更だけ残って記録がない、ということが起きません
（取り消された変更は記録も残りません）：

```java
audit.event(AuditAction.USER_ROLE_CHANGED)
    .target("user", user.id())
    .detail("from", user.role())
    .detail("to", role)
    .record();
```

だれがやったかはログイン中のユーザー（`.actor(...)` で変えられます）、IP とブラウザはそのリクエストから取ります。
中身は人が読むので、パスワード・コード・トークン・本文は入れません。新しい種類は `AuditAction` に定数を足すだけです
（`npm run gen:api` のあと、画面の一覧に出て、名前は定数から作られます。`USER_ROLE_CHANGED` → 「User role changed」）。

行は足すだけです。`UPDATE` はトリガーが断り、外部キーもないので、ユーザーが消えても記録は残ります。
`app.audit.retention`（400日。自分のところの決まりを確かめてください）より古いものは毎日のジョブで消します。
アプリのログはバグ探し用ですぐ捨てるもの、こちらは「だれがいつやったか」に答えるためのものです。

### 画面で変える設定

デプロイせずに変えたいものは、`SETTINGS_WRITE` を持つ管理者が `/admin/settings` で変えられます。

| 設定 | はじめ | 何が変わるか |
|---|---|---|
| `sign-up.open` | オン | オフ：新規登録は 403 になり、登録の画面に「Sign-up is closed」と出ます |
| `announcement` | 空 | 全ページのいちばん上に出す1行（メンテナンスのお知らせなど） |
| `notes.attachments-per-note` | 10 | メモ1つにつけられるファイルの数 |

設定は `settings/Setting.java` の定数1つ（型〔オン／オフ・整数・1行の文〕、はじめの値、説明）です。
`app_settings` の表には、はじめの値から変えたものだけが入るので、設定を足すのにマイグレーションは要りません。
使うときは `settings.isOn(Setting.SIGN_UP_OPEN)` や `settings.number(Setting.ATTACHMENTS_PER_NOTE)` で読みます。

値はメモリに持ち、30秒ごとに読み直すので、毎回のリクエストで読んでも重くありません。保存した台ではすぐ、
ほかの台でも30秒以内に変わります。保存のときは画面に出ていた版を送るので、2人の管理者が上書きし合うことはなく（409）、
変更は前と後の値つきで監査ログに残ります。`GET /api/settings/public` は、ログイン前の画面にもお知らせと登録できるかを返します。

環境ごとにちがうもの（URL・サーバーの大きさ）や秘密は、これまでどおり `application.yaml` と環境変数に置きます。
設定は「管理者が決めること」のためのものです。

### ほかのシステムとのつなぎ（API を呼ぶ・Webhook を受ける）

両方向のサンプルが1つずつあります。まちがえやすいところを押さえた形です。

**API を呼ぶ**（`integration/exchangerate/`）：カートの合計に、米ドルとユーロでのめやすも出します。
レートは [Frankfurter](https://frankfurter.dev)（無料・キー不要）の ECB の参考レートです。

| こと | どうしているか |
|---|---|
| クライアント | `@GetExchange` をつけたインターフェース（`ExchangeRateApi`）を書くと、Spring が中身を作ります（`@ImportHttpServices`）。URL とタイムアウトは `application.yaml` の `spring.http.serviceclient.exchange-rates.*`。どのクライアントも、つなぐのに最大 2 秒・答えを待つのに最大 5 秒（`spring.http.clients.*`） |
| リトライ | `RatesFetcher.fetch` の `@Retryable`：最大3回、200 ms・400 ms（＋ゆらぎ）あけて。タイムアウト・5xx・429 のときだけ（400 はこちらの頼み方がまちがいなので、やり直しても同じ）。プロキシで動くので別の bean にしています。HTTP クライアントは JDK のもの（`spring.http.clients.imperative.factory: jdk`）。S3 のクライアントについてくる Apache HttpClient が選ばれると、429・503 を裏で勝手に1回やり直すためです |
| 相手が落ちたとき | `ExchangeRateService` が前の答えを持っておき、1時間たったら聞き直します。失敗したら前の答えを最大3日まで出し続け、それより古ければ円の合計だけを出します。ほかのサービスのせいで画面がエラーにはなりません |
| テスト | `ExchangeRateIntegrationTest` が、手元に立てた代役（`FakeExchangeRates`。503 や 400 も返せる）に向けて確かめます |

向け先は `EXCHANGE_RATES_URL` で変えられます。自分の API を足すときは、インターフェースを写して
`ExchangeRateConfig` にグループを足し、リトライは何度やっても同じになる呼び出し（GET、または冪等キーつきの POST）だけにします。

**Webhook を受ける**（`integration/webhook/`）：在庫のシステムが「値段が変わった」「売るのをやめた」を
`POST /api/webhooks/inventory` に知らせてくる想定です。形は Svix・Resend・Clerk などが使う
[Standard Webhooks](https://www.standardwebhooks.com/) に合わせています。

| こと | どうしているか |
|---|---|
| だれが送ったか | `webhook-signature: v1,<"id.timestamp.本文" の HMAC-SHA256 を base64>`。共有の秘密（`INVENTORY_WEBHOOK_SECRET`。そのままの文字列か `whsec_`＋base64）で、受けたバイト列そのものに対して、かかる時間が変わらない比べ方で確かめます。署名は複数つけられるので、秘密を切れ目なく入れ替えられます。秘密がなければ 404 |
| 使い回し | `webhook-timestamp` が5分以内でなければ受けません |
| 二重に届く | 送る側は 2xx が返るまで送り直すので、`webhook-id` を `webhook_events` に残し、2回目は 204 を返して何もしません。id は30日で忘れます |
| 重い処理 | 同じトランザクションでタスクキューに積み、すぐ 204 を返します。中身の反映はキューが（リトライつきで）やります |
| 順番 | 届く順番は前後するので、商品の最後の更新より古い変更は捨てます |

backend を動かした状態で試せます（`scripts/send-webhook.sh` が手元の秘密で署名します）：

```bash
scripts/send-webhook.sh price-changed MUG-001 1500
```

AWS では Terraform が秘密を作って Secrets Manager に入れます（`webhooks.tf`）。その値を送る側に渡してください。
この口はログインも CSRF のトークンも要りません。署名がそのかわりです。

### 負荷試験（k6）

`loadtest/api.js` は [k6](https://grafana.com/docs/k6/) の台本です。テスト用のユーザーで1回だけログインし、
仮想ユーザーがみんなで人と同じ動き（プロフィール・メモ一覧・商品・未読の数、メモを書いて消す）をくり返します。
失敗が 1% を超える、遅いほうの 5% が 500 ms を超える、1回でも回数制限にかかる、のどれかで失敗になります。

```bash
docker compose run --rm k6
```

これは小さな確認（1人で30秒、この PC の backend に）で、CI も本番用のイメージに対して E2E の前に流しています。本当に負荷をかけるとき：

```bash
docker compose run --rm -e PROFILE=load -e VUS=50 k6
```

`PROFILE=load` は1分かけて `VUS` 人（決めなければ20人）まで増やし、3分続けて、減らします。
どの呼び出しも1人あたりの回数制限（1分600回）に数えられるので、**試す先の回数制限を切っておきます**（`RATE_LIMITS_ENABLED=false`）。
切らないと `rate_limited` で失敗します。向け先は `.env` の `LOADTEST_BASE_URL`、テスト用ユーザーは `-e EMAIL=... -e PASSWORD=...` で変えます。
メモを書きこみ、WAF から見ると攻撃と見分けがつかないので、本番ではなくステージングに向けてください。
手元のノート PC では、20人で毎秒約95回、95% が 13 ms 以内でした。Grafana（監視）で同じ時間を見ると、どこに時間がかかっているか分かります。

### 脆弱性の検査（Trivy）

`.github/workflows/trivy.yml` が、本番用の2つのイメージ（OS のパッケージ・backend の jar・frontend の `node_modules` の脆弱性と、
層に焼きこまれた秘密）と、リポジトリ（frontend の lockfile・コミットされた秘密・Dockerfile・Terraform）を調べます。
直せる HIGH・CRITICAL があればジョブが失敗し、MEDIUM 以上は Security タブ（Code scanning）に出ます。新しく見つかる脆弱性のために毎週も流れます。
イメージは作るときに OS の修正を取りこみ（`apt-get upgrade`・`apk upgrade`）、frontend のイメージからはサーバーが使わない npm を消しています。
わざとそうしている設定（公開のロードバランサー、S3 の鍵は S3 まかせ、など）は、Terraform のリソースの上に理由と `#trivy:ignore:<ID>` を書いています。
受け入れる脆弱性は `.trivyignore` に書きます。

### フロントの形のサンプル

よくある画面の形を、それぞれ1か所ずつ動く見本にしています：

| 形 | 場所 | しくみ |
|---|---|---|
| サーバーで描画（SSR） | `/shop` の商品一覧 | Server Component（`components/shop/product-list.tsx`）が `serverApi()`（`lib/api/server.ts`。ブラウザと同じ型つきで、セッションの Cookie を渡す）で API を呼びます。`<Suspense>` の中なので、枠がすぐ出て商品があとから流れこみます |
| 検索を URL に | `/shop?q=mug` | `next/form` が画面内の移動として送ります。URL を共有でき、戻るで検索を戻せ、JS が届く前でも動きます |
| 楽観的更新 | カートの `+` `-`・Add to cart | `useSetCartQuantity` がキャッシュのカートをすぐ変え（`lib/cart.ts`）、失敗したら戻し、最後はサーバーのカートに合わせます |
| 無限スクロール | `/notifications` | `LoadMore`（`components/layout/load-more.tsx`）が下に近づくと次のページを読みます（IntersectionObserver）。ボタンとしても押せます。`/notes` は「もっと見る」ボタンのまま |
| 読み込み中 | `[lang]/(app)/loading.tsx` | 画面の用意ができるまで、すぐに出ます |
| エラー | `[lang]/(app)/error.tsx`・`global-error.tsx` | 「もう一度」で描き直します（`retry()`）。ヘッダーは残ります |
| 404 | `app/[lang]/not-found.tsx`（知らない URL は `[...missing]` がここへ送ります） | ふわふわ浮くおばけ（動きを減らす設定の人には止まって見えます）。つつくとしゃべります |
| ダークモード | ヘッダーとトップページ | `ThemeToggle` でライト → ダーク → OS に合わせる、の順に切りかえ。next-themes が描く前に `dark` クラスをつけるので、ちらつきません |

### 多言語（英語・日本語）

画面はすべて英語と日本語があり、**URL には言語が出ません**（`/notes` はどちらでも `/notes`）。

- **どの言語で出すか**：Cookie の `locale`、なければブラウザの Accept-Language（そのあと Cookie に残します）。`src/proxy.ts` が `/notes` を `app/[lang]/notes` に書きかえ、両方の言語を事前描画しておくので（`app/[lang]/layout.tsx` の `generateStaticParams`）、ページは静的なままです。`/ja/notes` のように言語つきで開くと、その言語に切りかえて `/notes` に移ります
- **アカウントが覚える**：`users.locale` は登録したときの画面の言語で、アカウント画面で変えられます（`PUT /api/account/locale`）。別のブラウザでログインすると、アカウントの言語に切りかわります
- **文**：`frontend/src/i18n/messages/` に場所ごとのファイルがあり、`en` と `ja` を並べて書きます。`ja` は `en` の型なので、訳し忘れは `npm run typecheck` で落ちます。クライアントのコンポーネントは `const { m, format } = useI18n()`、ページは `pageI18n(params)` と `titleFrom((m) => m.notes.title)`。日時は `format.dateTime()`・`format.date()` で
- **リンク**：ページは `[lang]` の下ですが URL には言語がないので、`@/components/link` と `useAppRouter()` を使います（`lib/routes.ts` が href の型を作ります）。`next/link` と `next/navigation` の `useRouter`・`redirect` は ESLint で禁止しています
- **バックエンド**：人が読む文は `backend/src/main/resources/messages.properties`（英語）と `messages_ja.properties`（日本語）にあります。エラーの文（`detail` と、`errors` の項目ごとの文）はリクエストの `Accept-Language` に合わせます。フロントは画面の言語を送り、それ以外の言語は英語です。入力チェック（Bean Validation）の文も同じ言語で出ます。メールとお知らせはあとで読むものなので、受け取る人の `users.locale` に合わせます
- **バックエンドのエラー**：文ではなくキーで投げます（`new NotFoundException("error.notFound.note")`、`new ConflictException("error.cart.full", max)`）。入力チェックの注釈は `message = "{validation.sku}"`。どちらかのファイルにキーがない、コード（やメールのテンプレート）で使っているのにどこにも書いていない、を `MessagesTest` が見つけます。文は MessageFormat を通るので、`{0}` が引数、`''` がアポストロフィです
- **メール**：テンプレートには文ではなく `#{mail.verifyEmail.intro}` と書き、`Mailer.send(宛先, 言語, 件名, テンプレート, 値)` がその言語で組み立てます。時間の長さは `Durations.describe(ttl)`（「24 hours」「24時間」）
- **言語を足すとき**：`src/i18n/config.ts` の `locales` と `Languages.java` に足し、messages のファイルすべてに書きます（足りない所は typecheck が教えてくれます）。バックエンドは `messages_<言語>.properties` を足します（足りない所は MessagesTest が教えてくれます）

### GraphQL のサンプル（勉強用）

アプリ本体は REST です。その横で、同じデータを読む小さな GraphQL を `POST /api/graphql` に置いています。ヘッダーの **GraphQL** を開いて、例を選んで実行すると、同じことを REST でやると何が要るかも出ます。

| 何 | どこ |
|---|---|
| スキーマ | `backend/src/main/resources/graphql/schema.graphqls`。手元では `/api/graphql/schema` でも見られます |
| リゾルバー | `graphql/GraphQlController.java`。`@QueryMapping`・`@SchemaMapping`（聞かれた項目だけ動く）・`@MutationMapping` |
| N+1 | `CartLine.product` は `@BatchMapping`。行ごとに1回ではなく、`WHERE id IN (...)` の1回で読みます |
| 入力チェック | `createNote` は `NoteDtos.CreateNoteRequest` を受けるので、`POST /api/notes` と同じルールです |
| エラー | HTTP は 200 のまま、`errors[].extensions.classification`（`BAD_REQUEST`・`NOT_FOUND`）で分かります。それ以外は `INTERNAL_ERROR` だけ（`GraphQlConfig`） |
| 制限 | 8段より深い、または200項目より多い問い合わせは、動かす前に断ります。本番ではスキーマを見せません（introspection と `/api/graphql/schema` を止める） |
| 守り | REST と同じ。セッションの Cookie と CSRF のヘッダー（`lib/graphql.ts` がつける）。中身は REST と同じサービスを通ります |
| フロント | `components/graphql/`（試す画面）と `lib/graphql.ts`（20行ほどの `fetch`） |

向いているのは、使う側（Web・スマホ・取引先）がいくつもあって欲しい形がちがうときや、つながったデータを深く出す画面が多いときです。自分の Next.js だけで OpenAPI から型を作れるなら、REST のほうが素直です（HTTP のキャッシュが効き、エラーは状態コード）。要らなければ、`graphql` パッケージ（バックエンドとフロント）・`schema.graphqls`・`spring.graphql` の設定・ナビの `GraphQL` の行・依存を消してください。

### ER 図と表の説明

[`docs/schema`](docs/schema/README.md) に ER 図（Mermaid。GitHub がそのまま図にします）と、表ごとの
列・制約・インデックスの説明があります。[tbls](https://github.com/k1LoW/tbls) がマイグレーションから
作り、説明文は SQL の `COMMENT ON` から入ります。マイグレーションを足したら、次を流してコミットします
（Docker だけあれば動き、手元の DB にはさわりません）。CI は図が古いままだと落ちます。

```bash
scripts/schema-docs.sh
```

### API の返し方

**エラー**はいつも `application/problem+json`（RFC 9457）です。Spring Security の 401/403 や
Spring MVC の 405/415 も同じ形です。画面での分け方は `type` で決め、`title` `detail`（人が読む文）では
決めません。種類は上の英語の表のとおりで、新しく足すときは `common/Problems.java` に定数を足します。
OpenAPI にはすべての操作の `4XX`/`5XX` として `Problem` の形が書かれ、フロントでは `ApiError.type` で
`urn:problem-type:` を除いた名前が取れます。

**入力チェック**のルールは、受け取る record の注釈（`@NotBlank` `@Size` `@Pattern` `@Min` など）にだけ書きます。
バックエンドはそれで確かめ（上の `validation-failed`）、`npm run gen:api` が OpenAPI 経由で同じルールの Zod スキーマ
（`frontend/src/lib/api/zod.gen.ts`）を作ります。フロントは送る前に `validate(zXRequest, body)` で確かめ、だめなら
サーバーと同じ形のエラーをその場で出します（通信しない）。「そのメールはもう使われている」のように DB を見るものはサーバーだけです。
`@Pattern` は `^...$` で書きます（Java は全体、JavaScript は一部が合えば通るため）。

**一覧**は2つの形があります。

- **カーソル**（`items` と `nextCursor`）：「もっと見る」や無限スクロール向け。例 `GET /api/notes?size=10&cursor=...`。
  途中で行が増えてもずれず、何ページ目でも速い。`nextCursor` が `null` になるまで渡し返します
- **ページ番号**（`content` と `totalPages` など）：管理画面の表のように「3/10ページ」が要るときだけ。
  件数を数えるぶん重く、奥のページほど遅くなります

### マイグレーションの足し方

`backend/src/main/resources/db/migration/` に `V7__create_xxx.sql` のように番号を上げた SQL を
足します。一度どこかで適用したファイルは書き換えず、変更も新しい番号のファイルで行います。
起動時に Flyway が自動で適用します。

### 本番（AWS）へ

上の「Deploying to AWS」の手順のとおりです。まず `infra/terraform/bootstrap` で状態ファイル用の
S3 バケットを作り、`infra/terraform/app` で `terraform apply`、GitHub に変数を3つ入れて `main` に
push すると ECR にイメージが上がり ECS が入れ替わります。イメージはコミットごとのタグで固定するので、
新しい版が起動に失敗すると ECS が自動で前の版に戻します。

台数は CPU とリクエスト数を見て `min_tasks`〜`max_tasks`（既定 1〜4）の間で自動で増減します。セッションは
PostgreSQL、カートは Valkey にあるので、どの台が受けても同じです。1台あたりの DB 接続数は
`db_connection_budget ÷ (max_tasks × 2)` で決まります（デプロイ中は新旧が同時に動くので×2）。読み込みが多いときは
`db_read_replica = true` で読み取り専用のレプリカを足すと、`readOnly` のトランザクションはそちらへ行きます
（数ミリ秒遅れるので、書いた直後の値は書いたトランザクションの中で読みます）。

DB のパスワードは自動では変わりません（ECS はタスクの起動時にしか読まないため）。変えるときは
`db_password_version` を上げて `terraform apply` し、Deploy を流します。アプリは DB を
`app_runtime`（表の読み書きだけ、表の作成・削除はできない）で使い、マイグレーションだけが持ち主の
ユーザーで動きます。

### 監視

| 何を | どこで（AWS） | どこで（手元） |
|---|---|---|
| ログ（1行1つの JSON、`traceId` つき） | CloudWatch Logs `/ecs/<prefix>/backend`・`/frontend` | ターミナル |
| API の呼び出しとキューのタスクのトレース | AWS X-Ray（`tracing_sampling_probability`、リクエストの 10%） | Grafana → Explore → Tempo |
| ロードバランサー・タスク・DB | CloudWatch のメトリクスと、ダッシュボード `<prefix>`（出力 `dashboard_url`） | – |
| backend 自身のメトリクス | CloudWatch の名前空間 `<prefix>`：ログインと失敗（`app.audit.events`）、DB 接続の使用中と待ち | Grafana → Explore → Prometheus（全部） |
| ロードバランサーへの全リクエスト | S3 `<prefix>-alb-logs-<アカウント>`、`alb_log_retention_days`（90日）。Athena で調べる | – |

**アラーム**は SNS トピック `<prefix>-alarms` に送られ、`alarm_email` を入れるとそのアドレスにメールが届きます
（最初に届く確認メールで承認します）。鳴るのは：ロードバランサーか各サービスの 5xx（5分に10回）、API の遅い 1% が
15分続けて 2 秒超え、タスクが10分ヘルスチェックに落ち続ける、サービスの CPU かメモリが 85% 超え、DB の CPU が 80% 超え、
DB の空きが 10% 未満、DB 接続が `db_connection_budget` の 90% 超え、5分でログイン失敗が `login_failure_alarm_threshold`（100回）超え。
戻ったときも知らせます。

backend は OpenTelemetry（`spring-boot-starter-opentelemetry`）で報告します。HTTP の呼び出し・外の API・Valkey・キューの
タスクがそれぞれスパンになり、ログの全行にトレース ID が入るので、ログからトレースへ、トレースからログへたどれます。
AWS では同じタスクの中で OpenTelemetry のコレクター（AWS Distro）が動き、トレースを X-Ray へ、`monitoring.tf` に
書いたメトリクスだけを CloudWatch へ送ります（CloudWatch はメトリクス1つごとにお金がかかるので、ほかは捨てます）。
足すときは Micrometer で記録して（`meterRegistry.counter("app.thing", ...)`）、名前をコレクターの `metric_declarations` に
足します。キューの1秒ごとの見回りはトレースしません（`QueueObservations`。ほかのトレースが埋もれるので）。

手元でトレースとメトリクスを見るときは：

```sh
docker compose --profile observability up -d
```

のあと `.env` に `OTLP_EXPORT=true` を入れて `bootRun` を立て直し、アプリを使ってから Grafana
（http://localhost:3001 、Explore → Tempo がトレース、Prometheus がメトリクス）を開きます。入れなければ何も送らず、何も動かさなくて済みます。

### バックアップと戻し方

| 何を | どこに | 何日 |
|---|---|---|
| 好きな時刻（秒まで。5分ほど遅れ） | RDS の自動バックアップ | `db_backup_retention_days`（7） |
| 毎日 3:00（日本時間）のスナップショット | AWS Backup の金庫 `<prefix>` | `db_backup_retention_days`（7） |
| 毎月1日のスナップショット | AWS Backup の金庫 `<prefix>` | `backup_monthly_retention_days`（365） |
| 両方の写し | `backup_copy_region` の金庫 `<prefix>-copy` | 上と同じ |
| インスタンスを消したときの最後のスナップショット | RDS（`<prefix>-final`） | 消すまで |
| 添付ファイルの古い版・消した版 | S3 バケット `<prefix>-files-<アカウント>`（バージョニング） | `storage_noncurrent_days`（30） |
| 添付ファイルの写し（新しいファイルを全部） | `backup_copy_region` のバケット `<prefix>-files-copy-<アカウント>` | 同じ |

インスタンスを消しても自動バックアップは保存日数まで残ります（`delete_automated_backups = false`）。
本番では `backup_copy_region`（例：大阪 `ap-northeast-3`）を入れると、スナップショットと秘密
（DB のパスワード・2段階認証の鍵）が別のリージョンにも置かれます。`backup_vault_lock = true` で、
期限前のスナップショットを消せなくなります（ガバナンスモード：管理者は外せる）。Valkey はカートしか
持たないので、わざとバックアップしません（セッションは PostgreSQL）。

**手元の DB**：`scripts/db-backup.sh` で `backups/*.dump` に保存（git には入りません）、
`scripts/db-restore.sh backups/<ファイル>.dump` で手元の DB を消してから戻します。バックエンドは
自分でつなぎ直します。

**AWS で戻す**：上の「Restoring on AWS」のとおり。①今の DB の横に、指定した時刻の新しい
インスタンスを作る（時刻は UTC。日本時間から9時間引く）→ ②名前を入れかえる（アプリは同じ
アドレスのまま、数分エラーのあと自分でつなぎ直す）→ ③Terraform を新しいほうにつけかえて
`terraform apply` → ④確かめてから古いほうを消す。数か月に1回は①だけ練習して、消しておきます。

**2段階認証の鍵**（Secrets Manager の `<prefix>/mfa-key`）は、DB に入っている認証アプリの秘密を
暗号にしているので、どのバックアップを戻すにもこの鍵が要ります。変えないこと。値はパスワード管理
アプリなどにも控えておきます。消しても30日は戻せます。それでもなくしたら、管理者がユーザーごとに
2段階認証を外し、本人に設定し直してもらいます。

### ほかのクラウドで動かす

AWS 専用なのは `infra/terraform` だけです。アプリは AWS のサービスを直接は使いません（ファイルの S3 クライアントは
S3 の通信の決まりで話すだけで、Google Cloud Storage・Cloudflare R2 なども同じ決まりで話せます。`STORAGE_ENDPOINT` とキーを変えるだけ。
プッシュ通知も Web Push の標準だけで送るので、`VAPID_PUBLIC_KEY` / `VAPID_PRIVATE_KEY` を渡せばどこでも動きます。
Webhook の秘密は `INVENTORY_WEBHOOK_SECRET`、為替レートの向け先は `EXCHANGE_RATES_URL`、回数制限を切るのは `RATE_LIMITS_ENABLED=false` です。トレースとメトリクスは OpenTelemetry の標準なので、`OTLP_EXPORT=true` と `OTLP_ENDPOINT` でどこの監視サービスにも送れます）。
backend・frontend とも Docker イメージで、設定は環境変数だけなので、Cloud Run・Azure Container Apps・
Kubernetes・Docker Compose の VM などに載せられます。渡す環境変数と、要るもの（PostgreSQL・
Valkey・コンテナ2つ・`/api/*` の振り分け）は上の「Running on another cloud」にまとめています。

## License

[MIT](LICENSE)
