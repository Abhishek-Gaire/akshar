# Akshar Lab & Official Website

**Akshar Lab & Website** (`website/`) is Akshar's bilingual Nepali/English web portal, interactive Romanized Nepali Playground, and community linguistic contribution and moderation platform.

> [!IMPORTANT]
> **Implementation vs. Public Deployment Status:**
> The `website/` application is **implemented and passes CI** (SvelteKit 2 + Svelte 5 + TypeScript strict mode + PostgreSQL + Docker Compose, `svelte-check`, Vitest test suite, and production `@sveltejs/adapter-node` build). However, **no public production domain or hosted instance has been deployed yet** - official domain selection and production hosting await project owner approval. Zero production URLs are hardcoded in the codebase; all origins and secrets are environment-configured.

---

## Architecture & Tech Stack

- **Framework:** SvelteKit 2 + Svelte 5 + TypeScript (strict mode) with `@sveltejs/adapter-node` for portable Linux/Docker self-hosting.
- **Database:** PostgreSQL (`pg`) with versioned SQL migrations ([`website/db/migrations/001_init.sql`](https://github.com/Rajsitaula/akshar/blob/main/website/db/migrations/001_init.sql)) creating `schema_migrations`, `contributions`, `contribution_votes`, `abuse_reports`, and `moderation_events`. Falls back cleanly to a seeded in-memory store when `DATABASE_URL` is unset (for local development and Vitest).
- **21 Page Routes + 9 API Endpoints:**
  - **Public Information & Docs:** `/`, `/features`, `/download`, `/about`, `/roadmap`, `/changelog`, `/corpus`, `/benchmark`, `/developers`, `/docs`, `/contributors`, `/privacy`, `/security`, `/licenses`
  - **Interactive Engine Playground:** `/playground` (verified by `src/lib/engine/parity.test.ts`)
  - **Akshar Language Lab:** `/lab`, `/lab/transliteration`, `/lab/dictionary`, `/lab/sentences`, `/lab/verify`
  - **Protected Maintainer Moderation:** `/admin`
  - **API Endpoints:** `/api/health`, `/api/contributions`, `/api/contributions/[id]/vote`, `/api/contributions/[id]/report`, `/api/admin/login`, `/api/admin/logout`, `/api/admin/queue`, `/api/admin/moderate`, `/api/admin/export`

---

## Community Contribution & Moderation Workflow

Every voluntary linguistic submission follows an auditable state machine governed by [`docs/LAB_MODERATION.md`](https://github.com/Rajsitaula/akshar/blob/main/docs/LAB_MODERATION.md):

```mermaid
flowchart LR
    Submit["Community Submission (CC0-1.0 Consent)"] --> Validate["Automated Intake (NFC + PII Block + Spam + Hash)"]
    Validate --> Pending["pending"]
    Pending -->|"3+ verify votes (0 reject) OR Maintainer"| Verified["verified"]
    Pending -->|"Conflict, correction, PII report, or 2+ reports"| Disputed["disputed"]
    Pending -->|"3+ reject votes (0 verify) OR Maintainer"| Rejected["rejected"]
    Disputed -->|"Maintainer Adjudication"| Verified
    Disputed -->|"Maintainer Adjudication"| Rejected
    Verified -->|"GET /api/admin/export (verified + cc0_consent)"| Corpus["Akshar Corpus PR"]
```

### Canonical Lifecycle States

| State | Meaning | Exported to Akshar Corpus? |
| :--- | :--- | :---: |
| **`pending`** | Passed automated intake validation; awaiting community review or maintainer decision | **NEVER** |
| **`verified`** | Confirmed by `>= 3` independent community confirmations (`0` rejections) OR authenticated maintainer approval | **YES** *(only if `cc0_consent = true`)* |
| **`disputed`** | Escalated due to conflicting votes, a correction suggestion, any single `pii` report, or `>= 2` abuse reports | **NEVER** |
| **`rejected`** | Confirmed invalid, off-language, spam, abusive, or copyrighted by `>= 3` rejections (`0` confirmations) or maintainer action | **NEVER** |

---

## Security, Anti-Spam & Privacy Safeguards

1. **Mandatory `CC0-1.0` Public-Domain Consent:** Submissions without explicit `cc0Consent === true` fail with HTTP `400`.
2. **Automated PII Blocker (HTTP `422`):** Scans all fields (Romanized input, Devanagari text, alternatives, meaning, usage example, context note, contributor handle) and rejects emails, Nepal (`+977`, `98xxxxxxxx`/`97xxxxxxxx`/`96xxxxxxxx`) and international phones, 13–19 digit card/ID numbers, and secret/token patterns (`password=`, `api_key=`, `Bearer ...`, `ghp_...`, `sk-...`, `AKIA...`, JWTs).
3. **Unicode NFC & Duplicate Prevention (HTTP `409`):** Normalizes Devanagari to NFC, collapses accidental double viramas (`््`), rejects control characters, and deduplicates via canonical SHA-256 `content_hash`.
4. **Cloudflare Turnstile & Sliding-Window Rate Limiting:**
   - Turnstile fails closed in production when `TURNSTILE_SECRET_KEY` is configured (`website/src/lib/server/turnstile.ts`).
   - Per-IP sliding-window buckets return HTTP `429` with `Retry-After`: `submit` (12 / 10 min), `vote` (45 / 10 min), `report` (10 / 10 min), `admin_login` (8 / 15 min).
   - Voter de-duplication uses salted HMAC-SHA256 fingerprints (`UNIQUE (contribution_id, voter_fingerprint)`) and strips all fingerprints/IP metadata from exports.
5. **Protected Maintainer Console (`/admin`):** Constant-time `crypto.timingSafeEqual` verification of `ADMIN_API_TOKEN` (fails closed with HTTP `503` if unset), issuing HMAC-SHA256 signed `HttpOnly`, `SameSite=Strict` cookies (12-hour TTL), plus immutable `moderation_events` audit trails.
6. **Zero Ads & Zero Telemetry:** No ad networks, trackers, or third-party surveillance scripts.

---

## Running Locally or via Docker

Requires **Node.js 22+** and **npm 10+** (or Docker Compose):

```bash
cd website
cp .env.example .env
npm ci
npm run check   # svelte-kit sync + svelte-check
npm test        # Vitest (parity, validation, contributions, rateLimit)
npm run build   # production adapter-node bundle
npm run dev     # local dev server (uses in-memory store if DATABASE_URL is unset)
```

For PostgreSQL + Docker self-hosting, configure `PUBLIC_APP_URL`, `ORIGIN`, `POSTGRES_PASSWORD`, `ADMIN_API_TOKEN`, `ADMIN_SESSION_SECRET`, and optional Turnstile keys per [`website/README.md`](https://github.com/Rajsitaula/akshar/blob/main/website/README.md).

---

## Related Wiki Pages & Source Links

- **Wiki:** [Akshar Corpus](Akshar-Corpus) · [Linguistic Contributions](Linguistic-Contributions) · [नेपालीमा भाषागत योगदान](Linguistic-Contributions-ne) · [Security](Security) · [Offline Privacy](Offline-Privacy)
- **Repository:** [`website/README.md`](https://github.com/Rajsitaula/akshar/blob/main/website/README.md) · [`docs/LAB_MODERATION.md`](https://github.com/Rajsitaula/akshar/blob/main/docs/LAB_MODERATION.md) · [`website/db/migrations/001_init.sql`](https://github.com/Rajsitaula/akshar/blob/main/website/db/migrations/001_init.sql)
## Production deployment

The official website and Language Lab use a protected-main, GitHub-hosted
CI pipeline, immutable SHA-tagged AMD64 images in GHCR, and a pull-only
deployment timer on rajlab (separate from the development Raspberry Pi
tailnet). Cloudflare Tunnel serves projectakshar.org from the loopback
origin on port 8090. PostgreSQL uses an external persistent Docker volume.
Every new image is checked against database readiness; failed releases
roll back to the previous digest. Google Play AAB generation is manual,
with upload/promotion performed by the maintainer in Play Console.

See the [production deployment runbook](https://github.com/Rajsitaula/akshar/blob/main/docs/PRODUCTION_DEPLOYMENT.md)
for the one-time setup commands, security controls, rollback, backups and troubleshooting.
