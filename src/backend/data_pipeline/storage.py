"""Store one current notice and one reference snapshot per source."""

import json
from pathlib import Path
import sqlite3
import tempfile
from urllib.parse import urldefrag, urlsplit, urlunsplit

DATA = Path(__file__).resolve().parent / "data"


def canonical_url(url):
    parts = urlsplit(urldefrag(url).url)
    path = parts.path.rstrip("/") or "/"
    return urlunsplit(("https", parts.netloc.lower(), path, parts.query, ""))


def atomic_write(path, content):
    path.parent.mkdir(parents=True, exist_ok=True)
    with tempfile.NamedTemporaryFile(
        mode="w", encoding="utf-8", newline="\n", dir=path.parent, delete=False,
    ) as stream:
        staged = Path(stream.name)
        try:
            stream.write(content)
        except Exception:
            stream.close()
            staged.unlink(missing_ok=True)
            raise
    try:
        staged.replace(path)
    finally:
        staged.unlink(missing_ok=True)


def store_notice(data, result, body, rank=None):
    kind = "latest" if rank is not None else "reference"
    target = data / "txt" / kind / f"{result['id']}.txt"
    url = canonical_url(result["landed_url"])
    state = data / "state.sqlite3"
    with sqlite3.connect(state, timeout=15) as conn:
        conn.execute("BEGIN IMMEDIATE")
        conn.execute("""
            CREATE TABLE IF NOT EXISTS snapshots (
                source_id TEXT NOT NULL,
                kind TEXT NOT NULL,
                notice_rank INTEGER,
                url TEXT NOT NULL,
                fingerprint TEXT NOT NULL,
                metadata TEXT NOT NULL,
                body TEXT NOT NULL,
                PRIMARY KEY (source_id, kind)
            )
        """)
        previous = conn.execute(
            "SELECT notice_rank, url, fingerprint, metadata, body FROM snapshots "
            "WHERE source_id = ? AND kind = ?", (result["id"], kind),
        ).fetchone()
        decision = "updated"
        metadata = json.loads(previous[3]) if previous else {}
        comparable = rank is not None and metadata.get("rank_basis") == result.get("rank_basis")
        if previous and comparable and previous[0] > rank:
            decision = "older_ignored"
        elif previous and previous[1:3] == (url, result["dedupe_fingerprint"]):
            decision = "unchanged"
            if rank is not None and (not comparable or previous[0] < rank):
                metadata.update(published_on=result["published_on"], rank_basis=result["rank_basis"])
                conn.execute(
                    "UPDATE snapshots SET notice_rank = ?, metadata = ? WHERE source_id = ? AND kind = ?",
                    (rank, json.dumps(metadata, ensure_ascii=False), result["id"], kind),
                )
        if decision != "updated":
            expected = previous[4]
            attempts = result["attempts"]
            result.update(metadata, attempts=attempts)
            if not target.exists() or target.read_bytes() != expected.encode("utf-8"):
                # Repair a missing or interrupted file write from the authoritative copy.
                atomic_write(target, expected)
            return target, decision

        headers = [result["title"], f"来源：{result['landed_url']}"]
        if result.get("attachment_url"):
            headers.append(result["attachment_url"])
        text = "\n".join(headers) + "\n\n" + body + "\n"
        conn.execute("""
            INSERT OR REPLACE INTO snapshots
                (source_id, kind, notice_rank, url, fingerprint, metadata, body)
            VALUES (?, ?, ?, ?, ?, ?, ?)
        """, (result["id"], kind, rank, url, result["dedupe_fingerprint"],
              json.dumps(result, ensure_ascii=False), text))
        atomic_write(target, text)
        return target, decision
