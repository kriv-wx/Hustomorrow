CREATE TABLE IF NOT EXISTS competition_crawl_state (
    source_id TEXT PRIMARY KEY,
    rank_basis TEXT NOT NULL,
    notice_rank BIGINT NOT NULL,
    source_url TEXT NOT NULL,
    fingerprint TEXT NOT NULL
);
