# Akshar Language Lab — Moderation, Security & Export Policy

**Applies to:** Akshar Language Lab (`website/` — `/lab/**`, `/api/contributions/**`, `/admin`, `/api/admin/**`)  
**Software License:** Apache License 2.0 · **Community Dataset License:** CC0-1.0 (Public Domain)

This document defines the lifecycle states, anti-abuse defenses, PII filters, reviewer permissions, and corpus export gate governing community linguistic submissions to **Akshar (अक्षर)**.

---

## 1. Contribution Pipeline & States

Every voluntary linguistic submission (Transliteration Pair, Nepali Dictionary Word, or Parallel Sentence) follows an explicit, auditable pipeline:

```text
Submission (CC0-1.0)
  → Automated Validation (NFC Devanagari + PII Block + Spam + Duplicate Hash)
    → Pending Queue
      → Community Verification OR Maintainer Review
        → Verified (Eligible for CC0 JSONL Export)
          → Akshar Corpus → Akshar Engine
```

### Canonical Status States

| State | Meaning | Included in Verified Corpus Export? |
| --- | --- | --- |
| `pending` | Passed intake validation; awaiting peer confirmation or maintainer review. | **NEVER** |
| `verified` | Confirmed accurate by community consensus (`>= 3` independent confirmations with `0` rejections) OR explicitly approved by an authenticated maintainer. | **YES** (only when `cc0_consent = true`) |
| `disputed` | Escalated for human maintainer adjudication due to conflicting votes, a community correction suggestion, a PII report, or `>= 2` abuse reports. | **NEVER** |
| `rejected` | Confirmed invalid, off-language, spam, abusive, or copyrighted by `>= 3` independent rejections (`0` confirmations) or maintainer rejection. | **NEVER** |

---

## 2. Automated Intake Validation & PII Filtering

Before any submission is persisted in PostgreSQL (`contributions`) or the development in-memory store, `website/src/lib/server/validation.ts` enforces:

1. **Explicit CC0-1.0 Consent:** `cc0Consent === true` is mandatory. Submissions without explicit public-domain dedication are rejected with HTTP `400`.
2. **Unicode NFC & Devanagari Sanity:**
   - All Devanagari text is normalized to Unicode **NFC** and accidental double-virama sequences (`््`) are collapsed.
   - Devanagari text must contain at least one Devanagari code point (`U+0900`–`U+097F`).
   - Romanized inputs must contain Latin letters and obey strict field length limits.
   - Control characters (`U+0000`–`U+001F`, `U+007F`) are rejected.
3. **Automated PII Blocker (HTTP `422`):** Scans **all** fields (Romanized input, Devanagari text, alternatives, meaning, usage example, context note, and contributor handle) and rejects submissions containing:
   - Email addresses
   - Nepal (`+977` / `98xxxxxxxx` / `97xxxxxxxx` / `96xxxxxxxx`) and international phone numbers
   - 13–19 digit payment card numbers or long numeric identifiers
   - Obvious password/secret/OTP/API-token patterns (`password=`, `api_key=`, `Bearer ...`, `ghp_...`, `sk-...`, `AKIA...`, JWT strings)
4. **Duplicate Detection (HTTP `409`):** Canonical SHA-256 `content_hash` over `(kind, lower(romanized_input), nfc(devanagari_text), sentence_tag)` prevents duplicate flooding and directs contributors to verify the existing entry instead.
5. **Spam Heuristics:** Rejects extreme repeated characters (`aaaaaaaa`) and standalone link spam.

---

## 3. Anti-Spam, Turnstile & Rate Limiting

- **Cloudflare Turnstile (`website/src/lib/server/turnstile.ts`):**
  - When `TURNSTILE_SECRET_KEY` is configured in production, `POST /api/contributions` strictly validates `turnstileToken` against Cloudflare's `siteverify` endpoint and fails closed on missing, invalid, or expired tokens.
  - When unset in local development or automated tests, Turnstile is cleanly bypassed (logging a warning if `NODE_ENV=production`).
- **Sliding-Window Rate Limiter (`website/src/lib/server/rateLimit.ts`):**
  - Keyed per client IP + route bucket, returning HTTP `429` with `Retry-After`:
    - `submit` (`POST /api/contributions`): 12 requests / 10 minutes
    - `vote` (`POST /api/contributions/[id]/vote`): 45 requests / 10 minutes
    - `report` (`POST /api/contributions/[id]/report`): 10 requests / 10 minutes
    - `admin_login` (`POST /api/admin/login`): 8 attempts / 15 minutes
- **Voter De-Duplication:** Community review votes derive a salted HMAC-SHA256 fingerprint (never storing raw IP addresses alongside public exports) enforced by a `UNIQUE (contribution_id, voter_fingerprint)` constraint.

---

## 4. Reviewer Permissions & Consensus Rules

### Community Reviewers (Public `/lab/verify`)
- Can cast one vote per contribution: `verify`, `reject`, or `correction` (with a required suggested correction).
- Can file abuse reports (`spam`, `pii`, `abusive`, `wrong_language`, `copyright`, `other`).
- Consensus transitions:
  - `>= 3` `verify` votes and `0` `reject` votes on a `pending` entry → `verified`.
  - `>= 3` `reject` votes and `0` `verify` votes on a `pending` entry → `rejected`.
  - Conflicting votes (`>= 2` confirm + `>= 1` reject, or `>= 1` confirm + `>= 2` reject) or any `correction` vote → `disputed`.
  - Any single `pii` abuse report immediately quarantines a `pending` or `verified` entry to `disputed` for urgent maintainer inspection.
  - `>= 2` general abuse reports escalate a `pending` or `verified` entry to `disputed`.

### Authenticated Maintainers (Protected `/admin` & `/api/admin/**`)
- Authenticated via `ADMIN_API_TOKEN` checked with constant-time `crypto.timingSafeEqual` (SHA-256 digest comparison), issuing an HMAC-SHA256 signed `HttpOnly`, `SameSite=Strict` session cookie (12-hour TTL), or via `Authorization: Bearer <ADMIN_API_TOKEN>` for CLI tooling.
- If `ADMIN_API_TOKEN` is unset, admin login fails closed (HTTP `503`).
- Maintainers can `verify`, `reject`, `dispute`, or `restore_pending` any entry with an audit reason. Every action appends an immutable record to `moderation_events` and resolves open abuse reports when finalizing an entry.

---

## 5. Verified-Only Corpus Export Gate

`GET /api/admin/export` (authenticated maintainer-only) generates NDJSON/JSONL strictly from records matching:

```sql
WHERE status = 'verified' AND cc0_consent = TRUE
```

- **Unverified (`pending`), `disputed`, and `rejected` records are NEVER exported.**
- Exported JSONL strips all internal voter/reporter fingerprints, IP metadata, and moderation notes, emitting only clean linguistic fields, optional public contributor handle (or `"anonymous"`), `"license": "CC0-1.0"`, and `verified_at`.
- Before merging an exported JSONL drop into `corpus/`, maintainers run a final license, NFC, and PII spot-check via pull request review.
