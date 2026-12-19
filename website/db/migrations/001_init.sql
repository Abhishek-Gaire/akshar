-- Akshar Language Lab — Initial PostgreSQL Schema
-- Migration: 001_init.sql
-- Compatible with PostgreSQL 16+

CREATE TABLE IF NOT EXISTS schema_migrations (
    version TEXT PRIMARY KEY,
    applied_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS contributions (
    id TEXT PRIMARY KEY,
    kind TEXT NOT NULL CHECK (kind IN ('transliteration', 'dictionary', 'sentence')),
    status TEXT NOT NULL DEFAULT 'pending' CHECK (status IN ('pending', 'verified', 'rejected', 'disputed')),
    romanized_input TEXT,
    devanagari_text TEXT NOT NULL,
    alternative_spellings JSONB NOT NULL DEFAULT '[]'::jsonb,
    meaning_pos TEXT,
    usage_example TEXT,
    sentence_tag TEXT CHECK (
        sentence_tag IS NULL OR
        sentence_tag IN ('standard', 'colloquial', 'mixed-nepali-english', 'regional', 'literary')
    ),
    context_note TEXT,
    contributor_handle TEXT,
    is_anonymous BOOLEAN NOT NULL DEFAULT TRUE,
    cc0_consent BOOLEAN NOT NULL CHECK (cc0_consent = TRUE),
    content_hash TEXT NOT NULL UNIQUE,
    confirm_count INTEGER NOT NULL DEFAULT 0 CHECK (confirm_count >= 0),
    reject_count INTEGER NOT NULL DEFAULT 0 CHECK (reject_count >= 0),
    report_count INTEGER NOT NULL DEFAULT 0 CHECK (report_count >= 0),
    moderator_note TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    verified_at TIMESTAMPTZ
);

CREATE INDEX IF NOT EXISTS idx_contributions_status_created
    ON contributions (status, created_at DESC);

CREATE INDEX IF NOT EXISTS idx_contributions_kind_status
    ON contributions (kind, status);

CREATE INDEX IF NOT EXISTS idx_contributions_verified_handle
    ON contributions (contributor_handle)
    WHERE status = 'verified' AND contributor_handle IS NOT NULL AND is_anonymous = FALSE;

CREATE TABLE IF NOT EXISTS contribution_votes (
    id TEXT PRIMARY KEY,
    contribution_id TEXT NOT NULL REFERENCES contributions(id) ON DELETE CASCADE,
    voter_fingerprint TEXT NOT NULL,
    vote_type TEXT NOT NULL CHECK (vote_type IN ('verify', 'reject', 'correction')),
    suggested_correction TEXT,
    comment TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    UNIQUE (contribution_id, voter_fingerprint)
);

CREATE INDEX IF NOT EXISTS idx_contribution_votes_contribution
    ON contribution_votes (contribution_id, created_at DESC);

CREATE TABLE IF NOT EXISTS abuse_reports (
    id TEXT PRIMARY KEY,
    contribution_id TEXT NOT NULL REFERENCES contributions(id) ON DELETE CASCADE,
    reporter_fingerprint TEXT NOT NULL,
    reason TEXT NOT NULL CHECK (reason IN ('spam', 'pii', 'abusive', 'wrong_language', 'copyright', 'other')),
    details TEXT,
    resolved BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_abuse_reports_open
    ON abuse_reports (resolved, created_at DESC);

CREATE TABLE IF NOT EXISTS moderation_events (
    id TEXT PRIMARY KEY,
    contribution_id TEXT NOT NULL REFERENCES contributions(id) ON DELETE CASCADE,
    actor TEXT NOT NULL,
    action TEXT NOT NULL,
    previous_status TEXT,
    new_status TEXT NOT NULL,
    reason TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_moderation_events_created
    ON moderation_events (created_at DESC);

INSERT INTO schema_migrations (version)
VALUES ('001_init.sql')
ON CONFLICT (version) DO NOTHING;
