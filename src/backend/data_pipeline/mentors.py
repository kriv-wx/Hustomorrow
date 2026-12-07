"""Collect public faculty profiles for the mentor directory."""

import argparse
from concurrent.futures import ThreadPoolExecutor, as_completed
from datetime import datetime, timezone
import json
import os
from pathlib import Path
import re
import threading
import time
from urllib.error import HTTPError
from urllib.parse import urljoin
from urllib.request import Request, urlopen

from bs4 import BeautifulSoup
from dotenv import load_dotenv

if __package__:
    from .crawl_competitions import download
else:
    from crawl_competitions import download


ROOT = Path(__file__).resolve().parent
BACKEND = ROOT.parent
CONFIG = ROOT / "config" / "mentors.json"
DATA = ROOT / "data" / "mentors"
SEED = ROOT / "seed" / "mentors.json"

DEEPSEEK_ENDPOINT = "https://api.deepseek.com/chat/completions"
PPIO_ENDPOINT = "https://api.ppio.com/openai/v1/chat/completions"
PROMPT = """
你是高校导师信息整理助手。用户消息是教师主页的公开文本。
只输出一个 JSON 对象：
{"research_direction":"不超过40字的中文研究方向概括"}
优先使用页面中「研究方向 / 研究领域」的内容；没有时从个人简介里的研究描述概括；都没有则为 null。不要编造。
""".strip()


class RateLimiter:
    def __init__(self, per_minute):
        self.interval = 60.0 / per_minute
        self.lock = threading.Lock()
        self.next_time = time.monotonic()

    def wait(self):
        with self.lock:
            now = time.monotonic()
            self.next_time = max(self.next_time, now)
            delay = self.next_time - now
            self.next_time += self.interval
        if delay > 0:
            time.sleep(delay)


MODEL_LIMITER = RateLimiter(40)


def compact(text):
    return " ".join(text.split())


def write_json(path, payload):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(payload, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")


def clean_research(value):
    if not value:
        return None
    value = re.sub(r"Research\s*focus", "", value, flags=re.IGNORECASE)
    value = re.split(r"团队成员|Research\s*group", value)[0]
    value = value.replace("暂无内容", "")
    value = compact(value).strip(" ，,、;；")
    return value[:80] or None


def heuristic_research(text):
    match = re.search(r"(?:主要)?研究方向(?:为|是|：|:)?\s*([^。；;]{2,80})", text)
    if match:
        return compact(match.group(1))[:80]
    match = re.search(r"研究领域(?:为|是|：|:)?\s*([^。；;]{2,80})", text)
    if match:
        return compact(match.group(1))[:80]
    return None


def profile_text(spec, soup):
    for selector in spec.get("profile_selectors", []):
        nodes = soup.select(selector)
        for node in sorted(nodes, key=lambda item: -len(item.get_text(" ", strip=True))):
            text = compact(node.get_text(" ", strip=True))
            if len(text) >= 150:
                return text
    return compact(soup.get_text(" ", strip=True))


def collect_teachers(spec):
    data, final, encoding = download(spec["list_url"])
    soup = BeautifulSoup(data, "html.parser", from_encoding=encoding)
    found = {}
    for anchor in soup.select(spec["list_selector"]):
        name = compact(anchor.get_text(" ", strip=True))
        href = anchor.get("href") or ""
        if not name or len(name) > 20 or href.startswith("javascript"):
            continue
        url = urljoin(final, href)
        if not url.startswith("http") or url.endswith("#"):
            continue
        if spec.get("link_prefix") and spec["link_prefix"] not in url:
            continue
        found.setdefault(url, name)
    return found


def parse_model_json(content):
    content = content.strip()
    if content.startswith("```"):
        content = re.sub(r"^```[a-zA-Z]*\s*", "", content)
        content = re.sub(r"\s*```$", "", content)
    try:
        return json.loads(content)
    except json.JSONDecodeError:
        match = re.search(r"\{.*\}", content, re.DOTALL)
        if match:
            return json.loads(match.group(0))
        raise


def call_model(name, text):
    provider = (os.getenv("LLM_PROVIDER") or "deepseek").strip().lower()
    if provider == "ppio":
        endpoint, default_model = PPIO_ENDPOINT, "deepseek/deepseek-v4.1-flash"
    elif provider == "deepseek":
        endpoint, default_model = DEEPSEEK_ENDPOINT, "deepseek-flash"
    else:
        raise ValueError("LLM_PROVIDER 必须是 deepseek 或 ppio")
    api_key = os.getenv("DEEPSEEK_API_KEY", "").strip()
    if not api_key:
        raise ValueError("未配置 DEEPSEEK_API_KEY")
    payload = {
        "model": os.getenv("DEEPSEEK_MODEL") or default_model,
        "messages": [
            {"role": "system", "content": PROMPT},
            {"role": "user", "content": json.dumps({"name": name, "text": text}, ensure_ascii=False)},
        ],
        "response_format": {"type": "json_object"},
        "max_tokens": 300,
        "temperature": 0.2,
    }
    if provider == "deepseek":
        payload["thinking"] = {"type": "disabled"}
    request = Request(
        endpoint,
        data=json.dumps(payload, ensure_ascii=False).encode("utf-8"),
        headers={"Authorization": f"Bearer {api_key}", "Content-Type": "application/json"},
    )
    for attempt in range(3):
        MODEL_LIMITER.wait()
        try:
            with urlopen(request, timeout=45) as response:
                result = json.load(response)
            return parse_model_json(result["choices"][0]["message"]["content"])
        except HTTPError as exc:
            if exc.code == 429 and attempt < 2:
                time.sleep(20)
                continue
            raise
        except (KeyError, IndexError, TypeError, ValueError):
            if attempt:
                raise
            time.sleep(2)
    raise ValueError("模型未返回有效 JSON")


def extract_teacher(spec, name, url, use_llm):
    data, final, encoding = download(url)
    soup = BeautifulSoup(data, "html.parser", from_encoding=encoding)
    for span in soup.select("span[_tsites_encrypt_field]"):
        span.decompose()
    text = profile_text(spec, soup)
    research = clean_research(heuristic_research(text))
    mode = "heuristic"
    if use_llm:
        try:
            info = call_model(name, text[:4000])
            value = compact(str(info.get("research_direction") or ""))
            if value and value.lower() != "null":
                research = clean_research(value[:80])
            mode = "llm"
        except Exception as exc:
            mode = f"heuristic ({type(exc).__name__})"
    return {
        "name": name,
        "college": spec["college"],
        "research_direction": research,
        "profile_url": final.replace("http://faculty.hust.edu.cn", "https://faculty.hust.edu.cn"),
        "source": spec.get("source", spec["list_url"]),
        "fetched_at": datetime.now(timezone.utc).isoformat(timespec="seconds"),
        "extraction_mode": mode,
    }


def run_college(spec, args):
    path = DATA / f"{spec['id']}.json"
    existing = {}
    if args.upgrade and path.is_file():
        existing = {item["profile_url"]: item for item in json.loads(path.read_text(encoding="utf-8"))}
    teachers = collect_teachers(spec)
    if existing:
        teachers = {
            url: name
            for url, name in teachers.items()
            if url not in existing or not existing[url]["extraction_mode"].startswith("llm")
        }
    if args.limit:
        teachers = dict(list(teachers.items())[: args.limit])
    print(f"{spec['id']}: {len(teachers)} teachers to process, {len(existing)} existing", flush=True)
    results, errors = [], []
    with ThreadPoolExecutor(max_workers=args.workers) as pool:
        futures = {
            pool.submit(extract_teacher, spec, name, url, not args.no_llm): (name, url)
            for url, name in teachers.items()
        }
        for index, future in enumerate(as_completed(futures), 1):
            name, url = futures[future]
            try:
                results.append(future.result())
            except Exception as exc:
                errors.append({"name": name, "url": url, "error": f"{type(exc).__name__}: {exc}"})
            if index % 10 == 0 or index == len(futures):
                print(f"  {index}/{len(futures)} done, errors={len(errors)}", flush=True)
    merged = dict(existing)
    for item in results:
        merged[item["profile_url"]] = item
    final = sorted(merged.values(), key=lambda item: item["name"])
    write_json(path, final)
    if errors:
        write_json(DATA / f"{spec['id']}.errors.json", errors)
    return final


def combine(specs):
    combined = []
    for spec in specs:
        path = DATA / f"{spec['id']}.json"
        if path.is_file():
            combined += json.loads(path.read_text(encoding="utf-8"))
    write_json(DATA / "all.json", combined)
    write_json(SEED, combined)
    return combined


def main():
    load_dotenv(BACKEND / ".env.ingestion")
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--only", action="append", help="只采集指定学院 ID，可重复")
    parser.add_argument("--limit", type=int, help="每个学院最多采集人数，用于调试")
    parser.add_argument("--workers", type=int, default=6, help="并发数")
    parser.add_argument("--no-llm", action="store_true", help="不调用模型，仅用规则提取")
    parser.add_argument("--upgrade", action="store_true", help="只补跑尚未用上 LLM 的记录，保留已有结果")
    args = parser.parse_args()
    specs = json.loads(CONFIG.read_text(encoding="utf-8"))
    if args.only:
        unknown = set(args.only) - {spec["id"] for spec in specs}
        if unknown:
            parser.error("unknown college IDs: " + ", ".join(sorted(unknown)))
        specs = [spec for spec in specs if spec["id"] in args.only]
    for spec in specs:
        run_college(spec, args)
    combined = combine(json.loads(CONFIG.read_text(encoding="utf-8")))
    print(f"saved {len(combined)} mentors to {DATA}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
