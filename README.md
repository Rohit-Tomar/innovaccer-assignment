# Magnolia Bay: member ingest-and-merge service

A backend for a (made-up) health plan whose care managers phone members about a diabetes check (GSD) or a breast cancer
screening (BCS-E). It reads messy member and claim files, builds **one golden record per real person**, leaves out people
who must not be called, and returns a ranked call list. Sending the same file again changes nothing. It reads the
vendor's old (v1) and new (v2) member exports side by side.

**Live:** https://innovaccer-assignment.onrender.com/admin (the API key is in the written answer)

**Result with the supplied v1 files:** 115 rows → **112** golden records (3 merges), 9 opted out, 4 gaps closed by claims,
**101** members on the call list. With the supplied v2 page on top: 6 rows → **114** golden records, still 3 merges and
101 on the call list, 10 opted out, 1 deceased.

## Architecture

```mermaid
flowchart LR
    caller["Files, care apps,<br/>admin page"] -->|"HTTPS + API key"| filters
    subgraph render["Render, Singapore"]
        subgraph app["Spring Boot app in Docker"]
            filters["Filters<br/>key gives tenant"] --> ingest["Ingest<br/>check, lock, save"]
            filters --> read["Lookup, worklist,<br/>status"]
            ingest --> rebuild["Match people,<br/>rebuild golden record"]
        end
        db[("PostgreSQL 18")]
    end
    ingest --> db
    rebuild --> db
    read --> db
```

- **Replay safe:** every original row is saved under a hash of its content, and a known row is skipped.
- **Rebuilt, not patched:** a golden record is always built from all saved rows, so file order does not matter.
- **Parallel files are safe:** Postgres locks cover only the members in the file. A page is saved fully or not at all.
- **Traceable:** bad rows go to `dead_letter`, and every merge goes to `merge_audit`.
- **Tenant isolation:** every table and query uses `tenant_id`, which comes from the API key.

**Code layout** (`com.rohit.assignment`): `controller` → `service` → `repository`, with implementations in each `impl`
package. `auth` turns the API key into a tenant; the rest of the code sees only the tenant. `mapper` reads source rows and
writes responses, `matching` finds the same person, `rule` decides which value wins, `lock` and `concurrency` keep
parallel files safe. `enums`, `exception` and `util` hold what the others share.

## Deployment

App and database both run on Render's free plan in Singapore, described in [`render.yaml`](render.yaml). A push to `main`
deploys. The database accepts connections only from inside Render and expires on 29 January 2027. The app sleeps when
idle, so the first request can take over a minute.

| Environment variable | Purpose | Set by |
|---|---|---|
| `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USERNAME`, `DB_PASSWORD` | Database | Render, or `.env` locally |
| `TENANT_ID`, `API_KEY` | The health plan and its key | `render.yaml` and Render, or `.env` locally |
| `MEMBER_SCHEMA_VERSIONS` | Member export versions we accept, `v1,v2` by default | Optional: Render's Environment page, or `.env` locally |
| `TEST_API_KEY` | Optional key for a separate plan with made-up test data | Render |
| `PORT` | HTTP port, default 8080 | Render |

Business values (priority, opt-out values, measures, limits) are in `application.yml`. `nicknames.yml` lists common
nicknames, such as Bob for Robert. It holds no member data, and a nickname alone never merges two people.

## Run it

You need JDK 17+ and Docker.

```bash
docker run -d --name postgres -e POSTGRES_USER=app -e POSTGRES_PASSWORD=change-me -p 127.0.0.1:5432:5432 postgres:18
cp .env.example .env                                    # set a long random API_KEY (16+ characters)
./mvnw spring-boot:run
API_KEY=your-key samples/load.sh http://localhost:8080  # in a second terminal: loads made-up sample files
./mvnw test                                             # starts its own Postgres in Docker
```

## API

| Endpoint | Purpose |
|---|---|
| `POST /v1/ingestions/members`, `/v1/ingestions/claims` | Load one file, as the vendor sends it, v1 or v2 |
| `POST /v1/members/lookup` | Find a person by any of their member IDs |
| `POST /v1/worklist/search` | Ranked call list; filter by care manager, measure, language |
| `GET /v1/status` | Counts and last ingest |
| `GET /v1/dead-letters` | Rows that were set aside: which row, which field, when. No names or phones |
| `GET /admin`, `/health/liveness`, `/health/readiness`, `/metrics` | Operations, no key needed |

```bash
curl -X POST http://localhost:8080/v1/worklist/search -H "X-API-Key: $API_KEY" \
  -H "Content-Type: application/json" -d '{"careManager":"Demo Manager A.","page":0,"size":10}'
```

To check that the app is running **and** connected to its database, open `/health/readiness`: `"db":{"status":"UP"}`
means connected, and the answer is 503 when it is not.

A v2 page says `"version": 2` itself, and that selects the reader; a page without a version is v1. The optional
`?schemaVersion=v2` parameter must agree with the page.

Lookup and search use POST so that member IDs and names stay out of URLs and access logs.

**Priority** (agreed at kickoff): `risk score × open gaps + full weeks since last contact`, at most 12 weeks; never
contacted counts as 12.

## Schema v2 cutover

The vendor renamed and nested most fields, moved consent to `consent.outreach`, and now sends closed gaps too.

**Reprocess, not migrate.** Every original row was already saved, so there was nothing to convert. When a v2 row arrives,
that person's golden record is rebuilt from all their saved v1 and v2 rows. No table changed.

| Situation | Rule |
|---|---|
| v1 and v2 disagree | The newer source time wins: `meta.source_updated_at` for v2, the export date for v1 |
| Opt-out, withdrawn consent or a death | Always wins, from any version and at any age. A v1 replay cannot undo it |
| A claim closed the gap, v2 still says open | The gap stays closed |
| v2 consent is blank or unknown | Do not call, until someone checks it. A later "granted" does not lift this |
| Bad gap status or no `source_updated_at` | The row is set aside and listed at `/v1/dead-letters`; the rest of the page loads |
| `left_voicemail` in v2 | Shown as `voicemail`, as before |
| Member only in v1 | Stays on the call list |

**Switch v1 off:** set `MEMBER_SCHEMA_VERSIONS=v2` in the environment and restart. No code change. New v1 member pages get a clear 400
error; saved v1 rows stay in use, and claims are not affected.

**Roll back:** set `MEMBER_SCHEMA_VERSIONS=v1` and restart. New v2 pages are refused. Records already rebuilt with v2
**stay as they are and are not recomputed**; recomputing them from v1 is deferred. Opt-outs and deaths reported by v2 stay
in force. Do not deploy a build from before v2: it cannot read the saved v2 rows.

**Add v3:** write one new `RecordMapper` and add `v3` to the setting. Cleaning and merge rules are shared.

In `/v1/status`, `gapsClosedByClaims` keeps its name for API users, but now also counts gaps that v2 reports as closed.

## Data issues found

| Issue | Handling |
|---|---|
| 3 people under two IDs with nicknames | Merged; both IDs still work |
| 29 phone numbers shared by several members | Phone alone never matches |
| Opt-out written in many ways (Y, yes, TRUE, 1, blank) | Normalized; an unknown value means do not call |
| Contact times in three time zones | Compared in UTC |
| 2 contacts after the snapshot date, 9 men with a BCS-E gap | Kept and flagged |
| 4 member IDs with different personal details in v1 and v2 | The ID is trusted; the newer source wins (confirmed by the plan) |
| Claims newer than the export | Close the gap if code, note and date fit |

## Assumptions

- **Nicknames (changed since kickoff):** I first planned only to flag them. Now two IDs merge if last name, birth year,
  phone **and** the exact last call match. Without that proof they are flagged, not merged.
- **Conflicts:** between v1 and v2 the newer source time wins; among v1 rows the newest contact wins. An opt-out or a
  death always wins, even over newer data.
- **Claim windows:** the measure year for GSD; from 1 October two years earlier for BCS-E.
- Blank opt-out means not opted out. Times without a zone are UTC. A missing risk score counts as 0 and is flagged.
- **For compliance to review:** anyone with a plan's key can see names and phones.

## Cut list

- Pulling from the live vendor API, a real queue, single sign-on, a review screen, saving call outcomes.
- The feed has no claim ID, so a corrected or reversed claim does not reopen a gap.
- Recomputing golden records from v1 only, after a rollback.
- One request holds at most 250 rows and 1 MB.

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
