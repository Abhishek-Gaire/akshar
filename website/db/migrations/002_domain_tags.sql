-- Copyright (C) 2026 The Akshar Contributors
-- Licensed under the Apache License, Version 2.0
-- Akshar Language Lab - Expand Domain / Style Tags
-- Migration: 002_domain_tags.sql

ALTER TABLE contributions DROP CONSTRAINT IF EXISTS contributions_sentence_tag_check;

ALTER TABLE contributions
    ADD CONSTRAINT contributions_sentence_tag_check CHECK (
        sentence_tag IS NULL OR
        sentence_tag IN (
            'everyday',
            'colloquial',
            'formal',
            'mixed_nepali_english',
            'geography',
            'standard',
            'mixed-nepali-english',
            'regional',
            'literary'
        )
    );

INSERT INTO schema_migrations (version)
VALUES ('002_domain_tags.sql')
ON CONFLICT (version) DO NOTHING;
