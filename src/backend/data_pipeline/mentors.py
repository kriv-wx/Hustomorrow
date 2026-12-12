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
from urllib.parse import quote, urlencode, urljoin, urlsplit, urlunsplit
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
FACULTY_DIRECTORY = "https://faculty.hust.edu.cn/xy_list.jsp?urltype=tree.TreeTempUrl&wbtreeid=1031"
FACULTY_QUERY = "https://faculty.hust.edu.cn/system/resource/tsites/asy/asyqueryteacher.jsp"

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
    temporary = path.with_suffix(".json.tmp")
    temporary.write_text(json.dumps(payload, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    temporary.replace(path)


def read_records(path):
    return json.loads(path.read_text(encoding="utf-8")) if path.is_file() else []


def profile_key(url):
    parts = urlsplit(url)
    if parts.hostname == "faculty.hust.edu.cn":
        return urlunsplit(("https", parts.netloc, quote(parts.path, safe="/%"), "", ""))
    return urlunsplit(parts._replace(fragment=""))


def clean_research(value):
    if not value:
        return None
    value = re.sub(r"Research\s*focus", "", value, flags=re.IGNORECASE)
    value = re.split(r"团队成员|Research\s*group", value)[0]
    value = re.split(
        r"联系方式|电子邮箱|电子邮件|E-mail|发表论文|科研项目|开设课程|教学课程|[\w.+-]+@[\w.-]+\.[A-Za-z]{2,}",
        value,
        flags=re.IGNORECASE,
    )[0]
    value = value.replace("暂无内容", "")
    value = compact(value).strip(" ，,、;；：:")
    return value[:80] or None


def heuristic_research(text):
    match = re.search(
        r"研究(?:方向|领域)(?:和讲授课程|与兴趣|（[^）]{1,30}）)?\s*(?:为|是|：|:)?\s*([^。；;]{2,80})",
        text,
    )
    return match.group(1) if match else None


def profile_text(spec, soup):
    for selector in spec.get("profile_selectors", []):
        nodes = soup.select(selector)
        for node in sorted(nodes, key=lambda item: -len(item.get_text(" ", strip=True))):
            text = compact(node.get_text(" ", strip=True))
            if len(text) >= 150:
                return text
    return compact(soup.get_text(" ", strip=True))


def collect_teachers(spec):
    if "list_url" not in spec:
        return collect_directory_teachers(spec["directory_id"])
    found = {}
    portraits = set()
    for list_url in (spec["list_url"], *spec.get("extra_list_urls", [])):
        data, final, encoding = download(list_url)
        soup = BeautifulSoup(data, "html.parser", from_encoding=encoding)
        for node in soup.select(spec["list_selector"]):
            title = node.select_one(spec["name_selector"]) if "name_selector" in spec else node
            anchor = node if node.name == "a" else node.select_one("a[href]")
            if title is None or anchor is None:
                continue
            name = compact(title.get_text(" ", strip=True)).removesuffix("...")
            href = anchor.get("href") or ""
            if not name or len(name) > 50 or not href:
                continue
            url = urljoin(final, href)
            if urlsplit(url).scheme not in {"http", "https"} or url.endswith("#"):
                continue
            if spec.get("link_prefix") and spec["link_prefix"] not in url:
                continue
            url = spec.get("profile_redirects", {}).get(url, url)
            if spec.get("portrait_selector"):
                image = node.select_one(spec["portrait_selector"])
                if image and image.get("src"):
                    person = (name, urlsplit(urljoin(final, image["src"])).path)
                    if person in portraits:
                        continue
                    portraits.add(person)
            found.setdefault(profile_key(url), name)
    return found


def collect_directory_teachers(directory_id):
    params = {
        "collegeid": directory_id, "disciplineid": 0, "pagesize": 50,
        "rankid": 0, "honorid": 0, "py": "", "viewmode": 8,
        "viewid": 1036538, "siteOwner": 1845635658, "viewUniqueId": 1036538,
        "showlang": "", "type": "collgeteacher",
    }
    found = {}
    page = 1
    listed = 0
    while True:
        data, _, _ = download(f"{FACULTY_QUERY}?{urlencode(params | {'pageindex': page})}")
        payload = json.loads(data)
        teachers = payload["teacherData"]
        total = int(payload["totalnum"])
        last = int(payload["totalpage"])
        if total == 0 and not teachers and page == 1:
            return found
        if int(payload["pageindex"]) != page or not teachers:
            raise ValueError(f"教师名录分页不完整（第 {page} 页）")
        listed += len(teachers)
        for teacher in teachers:
            if not (teacher.get("doctorTutor") or teacher.get("gtutor")):
                continue
            name = compact(teacher.get("name") or teacher.get("showName") or "")
            url = teacher.get("url") or ""
            parts = urlsplit(url)
            if name and parts.scheme in {"http", "https"} and parts.hostname == "faculty.hust.edu.cn":
                found.setdefault(profile_key(url), name)
        if page >= last:
            if listed != total:
                raise ValueError(f"教师名录分页不完整（预期 {total}，实际 {listed}）")
            return found
        page += 1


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
    if spec.get("profile_name_selector") and (title := soup.select_one(spec["profile_name_selector"])):
        published_name = compact(title.get_text(" ", strip=True))
        if 0 < len(published_name) <= 50:
            name = published_name
    for span in soup.select("span[_tsites_encrypt_field]"):
        span.decompose()
    text = profile_text(spec, soup)
    if spec.get("require_tutor_label") and not re.search(r"(?:博士|硕士)(?:研究)?生导师|研究生导师", text):
        return None
    topics = [compact(a.get_text(" ", strip=True)) for a in soup.select("ul.direct li a[href]")]
    research = clean_research("、".join(filter(None, topics)))
    if not research:
        content = soup.select_one(".v_news_content, .jsnr, .dft-content, .jj")
        if content:
            research = clean_research(heuristic_research(compact(content.get_text(" ", strip=True))))
        elif spec.get("profile_selectors"):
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
        "profile_url": profile_key(final),
        "source": spec.get("source") or spec.get("list_url") or FACULTY_DIRECTORY,
        "fetched_at": datetime.now(timezone.utc).isoformat(timespec="seconds"),
        "extraction_mode": mode,
    }


def run_college(spec, args, seed):
    path = DATA / f"{spec['id']}.json"
    existing = {
        profile_key(item["profile_url"]): item
        for item in (*read_records(path), *seed) if item["college"] == spec["college"]
    }
    teachers = collect_teachers(spec)
    if args.missing_only or args.upgrade:
        teachers = {
            url: name
            for url, name in teachers.items()
            if url not in existing or (args.upgrade and not existing[url]["extraction_mode"].startswith("llm"))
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
                if item := future.result():
                    results.append(item)
            except Exception as exc:
                errors.append({"name": name, "url": url, "error": f"{type(exc).__name__}: {exc}"})
            if index % 10 == 0 or index == len(futures):
                print(f"  {index}/{len(futures)} done, errors={len(errors)}", flush=True)
    merged = dict(existing)
    for item in results:
        previous = merged.get(item["profile_url"])
        if previous and previous["research_direction"] and (
            not item["research_direction"] or (
                previous["extraction_mode"] == "llm" and item["extraction_mode"] != "llm"
            )
        ):
            continue
        merged[item["profile_url"]] = item
    final = sorted(merged.values(), key=lambda item: item["name"])
    if args.limit is None:
        write_json(path, final)
    error_path = DATA / f"{spec['id']}.errors.json"
    if errors:
        write_json(error_path, errors)
    elif args.limit is None:
        error_path.unlink(missing_ok=True)
    return results, errors


def combine(specs, seed):
    combined = {profile_key(item["profile_url"]): item for item in seed}
    for spec in specs:
        path = DATA / f"{spec['id']}.json"
        for item in read_records(path):
            key = profile_key(item["profile_url"])
            if item["college"] != spec["college"]:
                continue
            if key not in combined or combined[key]["college"] == item["college"]:
                combined[key] = item
    records = list(combined.values())
    write_json(DATA / "all.json", records)
    write_json(SEED, records)
    return records


def main():
    load_dotenv(BACKEND / ".env.ingestion")
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--only", action="append", help="只采集指定学院 ID，可重复")
    parser.add_argument("--limit", type=int, help="每个学院最多采集人数，用于调试")
    parser.add_argument("--workers", type=int, default=6, help="并发数")
    parser.add_argument("--no-llm", action="store_true", help="不调用模型，仅用规则提取")
    refresh = parser.add_mutually_exclusive_group()
    refresh.add_argument("--upgrade", action="store_true", help="只补跑尚未用上 LLM 的记录，保留已有结果")
    refresh.add_argument("--missing-only", action="store_true", help="只抓取尚未入快照的个人主页")
    args = parser.parse_args()
    if args.workers < 1 or (args.limit is not None and args.limit < 1):
        parser.error("--workers 和 --limit 必须是正整数")
    specs = json.loads(CONFIG.read_text(encoding="utf-8"))
    seed = read_records(SEED)
    if args.only:
        unknown = set(args.only) - {spec["id"] for spec in specs}
        if unknown:
            parser.error("unknown college IDs: " + ", ".join(sorted(unknown)))
        specs = [spec for spec in specs if spec["id"] in args.only]
    failures = 0
    processed = []
    for spec in specs:
        try:
            records, errors = run_college(spec, args, seed)
            processed.append(spec)
            failures += len(errors)
            if args.limit is not None:
                print(json.dumps(records, ensure_ascii=False, indent=2), flush=True)
        except (OSError, ValueError, KeyError) as exc:
            print(f"{spec['id']}: {type(exc).__name__}: {exc}", flush=True)
            failures += 1
    if args.limit is None:
        combined = combine(processed, seed)
        print(f"saved {len(combined)} mentors to {SEED}; failures={failures}")
    return 1 if failures else 0


if __name__ == "__main__":
    raise SystemExit(main())
