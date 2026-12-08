CREATE TABLE IF NOT EXISTS competitions (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    event_type TEXT NOT NULL DEFAULT 'competition'
        CHECK (event_type IN ('competition', 'exam')),
    title TEXT NOT NULL,
    deadline TIMESTAMPTZ,
    deadline_precision TEXT CHECK (deadline_precision IN ('datetime', 'date')),
    deadline_evidence TEXT,
    target_colleges TEXT[] NOT NULL,
    category TEXT NOT NULL,
    tags TEXT[] NOT NULL,
    summary TEXT NOT NULL,
    source_url TEXT NOT NULL,
    source_title TEXT NOT NULL,
    attachment_url TEXT,
    url_hash TEXT NOT NULL UNIQUE,
    content_hash TEXT NOT NULL,
    visibility_status TEXT NOT NULL DEFAULT 'published'
        CHECK (visibility_status IN ('published', 'unpublished')),
    extraction_mode TEXT NOT NULL CHECK (extraction_mode IN ('model', 'fixture')),
    manual_fields TEXT[] NOT NULL DEFAULT '{}',
    deadline_review JSONB,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CHECK ((deadline IS NULL) = (deadline_evidence IS NULL)),
    CHECK ((deadline IS NULL) = (deadline_precision IS NULL))
);
