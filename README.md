# Magnolia Bay: member ingest-and-merge service

## What this is

Magnolia Bay is a (made-up) Medicaid health plan with 286,000 members. Its care managers phone members who are due for a
diabetes check (GSD) or a breast cancer screening (BCS-E). Member data arrives from a vendor as JSON pages. It has
duplicates, mixed formats and people who must not be called.

This backend service:

1. reads the member pages and the recent-claims file,
2. builds **one golden record per real person**,
3. leaves out people who opted out or have died, and gaps that a claim already closed,
4. returns a ranked call list for each care manager.

Sending the same file again changes nothing. There is no worklist screen: other apps use the API, and `/admin` shows counts.

**Live app:** https://innovaccer-assignment.onrender.com/admin (the API key is in the written answer)

**Stack:** Java 17, Spring Boot 4.1, PostgreSQL 18, Flyway, Docker, JUnit with Testcontainers

**Contents:** [Results](#result-with-the-supplied-files) · [Architecture](#architecture) · [Deployment](#deployment) ·
[Run it](#run-it) · [API](#api) · [Data issues](#data-issues-found) · [Assumptions](#assumptions-to-confirm) ·
[Scaling note](#architecture-note-5-million-members-per-tenant) · [AI note](#ai-usage-note) ·
[Cut list](#limits-and-cut-list)

## Result with the supplied files

| Check | Result |
|---|---|
| Member rows received | 115 |
| Golden records | **112** (3 people had two IDs) |
| Opted out: kept, flagged, never listed | 9 |
| Gaps closed by claims | 4 |
| Members on the worklist | **101** |
| Same six files loaded again | 0 inserted, every count identical |

The supplied files are not in this repo. `samples/` holds made-up files with the same kinds of problems, and more.

## Architecture

One Spring Boot app and one PostgreSQL database. Nothing else is needed to run it.

```mermaid
flowchart TB
    vendor["Export files<br/>member pages, claims"]
    client["Care-management apps<br/>and AI agents"]
    ops["Operations<br/>admin page, health, metrics"]

    subgraph render["Render, Singapore, free plan"]
        subgraph app["Web service: Spring Boot in Docker"]
            filters["Filters<br/>request ID, API key gives tenant, body size"]
            ingest["Ingest<br/>check rows, lock members, save raw rows"]
            rebuild["Golden record rebuild<br/>match people, apply merge rules"]
            read["Member lookup, worklist, status"]
        end
        db[("PostgreSQL 18<br/>raw rows, golden records,<br/>merge audit, dead letters")]
    end

    vendor -->|"POST /v1/ingestions"| filters
    client -->|"POST /v1/members/lookup<br/>POST /v1/worklist/search"| filters
    ops -->|"GET /v1/status"| filters
    filters --> ingest
    filters --> read
    ingest --> rebuild
    ingest -->|"raw rows, bad rows"| db
    rebuild -->|"golden records, audit"| db
    read -->|"one SQL query, no locks"| db
```

Someone (or a script such as `samples/load.sh`) sends the files. The service does not call the vendor API itself. Health,
metrics and the empty admin page need no key.

**One page, step by step** (steps 2 to 6 are one transaction: all of the page or nothing):

1. The API key decides the tenant.
2. Each row is checked. Bad rows are set aside with a reason.
3. The members in the page are locked, so parallel files cannot mix.
4. The original rows are saved. Rows seen before are skipped.
5. IDs that belong to the same person are found, and that golden record is rebuilt from all saved rows.
6. Every merge is written to the audit table, and the page is committed.

**Code layout** (`src/main/java/com/rohit/assignment`):

| Package | Job |
|---|---|
| `controller`, `dto` | HTTP endpoints, request and response shapes |
| `security` | Request ID, API key and body-size filters |
| `service` | Ingest, rebuild, lookup, worklist, status |
| `mapper` | Source rows to models (one class per source version), database rows, responses |
| `matching`, `rule` | Who is the same person; which value wins |
| `lock`, `repository` | Postgres locks and SQL |
| `exception`, `config`, `model` | Error format, checked settings, domain records |

**Tables:** `source_record` (original rows), `golden_record` (one per person), `member_identity` (every member ID and its
person), `merge_audit`, `dead_letter`, `ingest_run`. Every table has `tenant_id`, and so does every query.

**Design decisions**

- **Replay safe.** Each row is saved under a hash of its content. A known hash is skipped. If an old value returns in a
  later snapshot (X, then Y, then X), its date moves forward, so the newest truth wins.
- **Order does not matter.** A golden record is always rebuilt from all saved rows, so late files and undone merges work.
- **Parallel files are safe.** Postgres advisory locks cover single members and single persons, across all app
  instances. Files with different people do not wait for each other.
- **Bad rows** go to `dead_letter` with a reason; the good rows of the page are saved.
- **Every merge, split and doubtful pair** is written to `merge_audit`.

**Priority** (agreed at kickoff): `risk score × open gaps + full weeks since last contact`. Weeks are capped at 12, and
never contacted counts as 12. Ties go to higher risk, then member ID.

## Deployment

| Part | Where |
|---|---|
| App | [Render](https://render.com) web service `innovaccer-assignment`, Docker, free plan, Singapore |
| Database | Render PostgreSQL 18, `innovaccer-assignment-db`, free plan, Singapore. It accepts connections only from inside Render |
| Setup | [`render.yaml`](render.yaml) describes both, so the whole setup can be created again from this repo |
| Release | A push to `main` builds the `Dockerfile` and deploys it |
| Health check | A new version goes live only after `/health/readiness` answers |
| Schema | Flyway creates and updates the tables when the app starts |
| Logs | JSON lines in the Render dashboard, with a request ID and no member data |

The free app sleeps after 15 minutes without requests; the next request can take over a minute. The free database expires
on 29 January 2027.

**Environment variables.** No value is stored in this repo. On Render they are under the web service's Environment tab;
locally they come from `.env`.

| Variable | Purpose | On Render | Local default |
|---|---|---|---|
| `DB_HOST` | Database host | From the database | `localhost` |
| `DB_PORT` | Database port | From the database | `5432` |
| `DB_NAME` | Database name | From the database | `postgres` |
| `DB_USERNAME`, `DB_PASSWORD` | Database login | From the database | None, set in `.env` |
| `TENANT_ID` | The health plan this key opens | `magnolia-bay` | `magnolia-bay` |
| `API_KEY` | Key for that plan, 16+ characters | Generated by Render | None, set in `.env` |
| `TEST_API_KEY` | Key for `test-plan`, a separate plan for live tests with made-up data | Generated by Render | Random, so nobody can open it |
| `PORT` | HTTP port | Set by Render | `8080` |

## Run it

You need JDK 17+ and Docker.

```bash
docker run -d --name postgres -e POSTGRES_USER=app -e POSTGRES_PASSWORD=change-me -p 127.0.0.1:5432:5432 postgres:18
cp .env.example .env          # set DB_USERNAME, DB_PASSWORD and a long random API_KEY (16+ characters)
./mvnw spring-boot:run        # Windows: mvnw.cmd spring-boot:run
```

Load the samples, then open http://localhost:8080/admin:

```bash
API_KEY=your-key samples/load.sh http://localhost:8080
```

`samples/load.sh <url> <folder>` loads any folder with `members_page_*.json` and `recent_claims.json`.

**Tests** (they start their own Postgres in Docker):

```bash
./mvnw test
```

With Colima, first set `DOCKER_HOST=unix://$HOME/.colima/default/docker.sock` and
`TESTCONTAINERS_DOCKER_SOCKET_OVERRIDE=/var/run/docker.sock`.

**Docker:**

```bash
docker build -t magnolia .
docker run --rm --env-file .env -e DB_HOST=host.docker.internal -p 8080:8080 magnolia
```

## API

Every `/v1` call needs the header `X-API-Key`. The key decides the tenant (health plan).

| Endpoint | Purpose |
|---|---|
| `POST /v1/ingestions/members` | Load one export page, exactly as the vendor sends it |
| `POST /v1/ingestions/claims` | Load the recent-claims file |
| `POST /v1/members/lookup` | Find a member by ID; either ID of a merged person works |
| `POST /v1/worklist/search` | Ranked call list; filter by care manager, measure, language |
| `GET /v1/status` | Counts, data issues, last ingest |
| `GET /admin` | Small status page; asks for the key, shows counts only |
| `GET /health/liveness`, `/health/readiness`, `/metrics` | Operations, no key needed |

```bash
curl -X POST http://localhost:8080/v1/members/lookup -H "X-API-Key: $API_KEY" \
  -H "Content-Type: application/json" -d '{"memberId":"DEMO-009"}'

curl -X POST http://localhost:8080/v1/worklist/search -H "X-API-Key: $API_KEY" \
  -H "Content-Type: application/json" -d '{"careManager":"Demo Manager A.","page":0,"size":10}'
```

Responses look like `{"status":"SUCCESS","message":"...","detail":{...}}`. Errors return a code and field name, never the
value. `503` with `Retry-After` means busy: send the same request again, it is safe.

**Why POST for lookup and search?** Member IDs, names and phones stay out of URLs, and so out of access logs.

## Data issues found

| Issue in the supplied files | Handling |
|---|---|
| 3 people under two IDs (nickname, same last name, birth year, phone, call time) | Merged, audited, both IDs still work |
| 29 phone numbers shared by several members | Phone alone never matches |
| Opt-out written as Y, yes, TRUE, 1, N, no, 0 or blank | Normalized; an unknown value means do not call |
| Contact times in three time zones | Compared in UTC |
| 2 contacts dated after the snapshot | Kept and flagged; a future time counts as 0 weeks |
| 9 men with a breast screening gap | Kept and flagged; removing a gap is a clinical decision |
| Claims dated after the snapshot | Used: they close gaps the export still shows as open |
| Lab, flu and wellness claims (`A1C-LAB`, `FLU`, `AWV`) | Do not close a gap |

## Assumptions to confirm

- **Merging changed since kickoff.** My stage 1 note said nickname pairs are flagged, not merged. The build brief asks for
  one record per real member. So a nickname alone is still only flagged, and a merge also needs the exact same logged
  call. Two members never contacted are not proof. If one of a doubtful pair opted out, neither is called.
- **Conflicts:** newest contact wins, then newest snapshot, then the most complete row. Blanks never overwrite.
- **Opt-out is permanent** here, even if a later row says "no". Blank means not opted out.
- **A claim closes a gap** when its code equals the measure, its note is `closes_gap`, and its date is in the window:
  the measure year for GSD; from 1 October two years earlier for BCS-E.
- **The measure year comes from the snapshot date**, so gaps do not reopen on 1 January.
- Times without a zone are UTC. A missing or invalid risk score counts as 0 and is flagged.
- Gap codes that are not configured are kept and flagged, but not scored.
- **For compliance to review:** any holder of a tenant's key can see names and phones, because care managers call from
  this list. A key identifies an app, not a person.

## Settings

Business values live in `application.yml` (limits, timeouts, priority, opt-out values, measures and their windows) and
`nicknames.yml`. Bad values stop the app at startup. A new measure needs only YAML. After changing a merge setting, saved
members must be rebuilt (`GoldenRecordRebuilder`).
Secrets come only from [environment variables](#deployment).

A new source version needs one new `RecordMapper` class, chosen with `?schemaVersion=`.

## Architecture note: 5 million members per tenant

**The limit is the feed, not the merge.** At 25 rows per page and 3 requests per second, 5M members take about 18.5 hours. We need larger pages, a bulk file, or changed rows only.

**Queue.** A fetcher saves each page to encrypted storage and queues only its location, so no PHI sits in the queue. Stateless workers run today's page processor. Queues are split by tenant, so one plan cannot slow another.

**Backpressure.** Workers take a page only when they have a free database connection. If the queue grows past a limit, the fetcher pauses. We alert on the age of the oldest page, because the list must be ready by 8:30 a.m.

**Retries.** Delivery is at-least-once. That is safe because replay changes nothing. Temporary errors retry with growing, random delays; vendor 429s follow `Retry-After`. A page is acknowledged only after its commit.

**Dead letters.** A bad row goes to the dead-letter table while its page continues. A page that fails five times goes to a dead-letter queue, raises an alert, and can be replayed after a fix.

**Database.** Partition tables by tenant, then by member hash. Prepare worklist scores overnight and serve reads from a replica. Old raw rows move to cheaper storage.

**What Postgres gives up.** We chose it for transactions: rows, gaps and merges commit together. In return, writes go to one primary, so scaling writes further means sharding by tenant. Keeping raw history costs storage. Advisory locks use shared memory, so pages must stay small. Replicas can be slightly behind, so an opt-out must be checked on the primary just before a call.

## AI-usage note

**Tools:** Claude Code (Claude Opus 5.6), for design options, code, tests, deployment and drafting this README.

**Output I rejected:** the AI's design skipped any row whose hash it had already seen. I reviewed it with a value that goes X, then Y, then X again. The third row would be skipped and the golden record would stay on Y, which is wrong. Now the date moves forward and the record is rebuilt. A test covers it. I also rejected its single lock per tenant, because files for one plan would wait for each other.

**What I did:** ran the stakeholder conversation, set the rules for scope, privacy and layering, reviewed the design over several rounds, and approved it before any code was written.

## Measured locally

One laptop, app and Postgres together, 3 parallel uploads, 286,000 generated members (the plan's size) in pages of 250.
This is not a promise for the free Render plan.

| Step | Result |
|---|---|
| First load | 17 s, 1,144 pages, no errors |
| Full replay | 5 s, 0 rows inserted |
| Worklist for one care manager | about 3 ms |
| Worklist for the whole plan | about 210 ms |

## Limits and cut list

- **Corrected or reversed claims:** the feed has no claim ID, so a corrected claim is saved beside the old one and the gap
  stays closed.
- **Not built:** pulling pages from the live vendor API, a queue, saving call outcomes, a screen to review doubtful pairs,
  SSO and per-user access, row-level security in Postgres, marking members missing from a newer export.
- One request may hold 250 rows and 1 MB. Three uploads run at once per instance; more get `503`.
- The empty Spring Boot, Docker and Render skeleton was set up before the stage started. All business code was written
  during it.
