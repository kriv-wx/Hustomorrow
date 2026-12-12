"""Collect and verify public notices listed in config/competitions.json."""

import argparse
from concurrent.futures import ThreadPoolExecutor
from datetime import date, datetime
import ast
import gzip
from hashlib import sha256
from io import BytesIO
import json
from pathlib import Path
import re
import sqlite3
import time
from urllib.error import HTTPError
from urllib.parse import urldefrag, urlencode, urljoin, urlsplit
from urllib.request import Request, urlopen
from xml.etree import ElementTree
import zipfile

from bs4 import BeautifulSoup
from pypdf import PdfReader
from pypdf.errors import PdfReadError

if __package__:
    from .storage import DATA, store_notice
else:
    from storage import DATA, store_notice


ROOT = Path(__file__).resolve().parent
CONFIG = ROOT / "config" / "competitions.json"
EXAM_CONFIG = ROOT / "config" / "exams.json"
REFERENCE_CONFIG = ROOT / "config" / "reference_sources.json"
LANQIAO_NOTICE_API = "https://www.guoxinlanqiao.com/api/web/news/selectone?nnid="
DEFAULT_SECTIONS = (
    ".v_news_content", "#vsb_content", ".wp_articlecontent", ".TRS_Editor", "#ReportIDtext",
    ".newsMain-content", ".entry-content", "article", "main",
    "#content", "#main", "body",
)
TOPICS = re.compile(
    r"报名|参赛|通知|规程|赛程|比赛|赛事|竞赛|组委会|考生|考试|"
    r"competition|contest|registration|rules|rounds",
    re.IGNORECASE,
)
CHALLENGE_PAGE = re.compile(
    r"just a moment|verify you are human|attention required|请完成安全验证|"
    r"访问被拒绝|请输入验证码后继续访问|请开启\s*javascript|enable javascript to run",
    re.IGNORECASE,
)
MAX_DOWNLOAD = 20 * 1024 * 1024
DATE = re.compile(r"(20\d{2})[-/.年](\d{1,2})[-/.月](\d{1,2})(?!\d)")
VIEW_COUNT = re.compile(
    r"(?:点击数|点击量|浏览量|阅读量)\s*[：:]?\s*[\d,]+|[\d,]+\s*次(?:阅读|浏览|点击|访问)"
)


def normalize(text):
    return re.sub(r"\s+", "", text).casefold()


def fingerprint(body):
    text = " ".join(VIEW_COUNT.sub("", body).split())
    return sha256(text.encode("utf-8")).hexdigest()


SCHEDULE_WORDS = re.compile(
    r"报名|参赛时间|比赛时间|竞赛时间|截止|赛程|日程|考[试务]|时间安排|"
    r"register|registration|deadline|contest\s+(?:start|end|dates?)",
    re.IGNORECASE,
)
SCHEDULE_DATE = re.compile(
    r"(?:\d{1,2}\s*月\s*\d{1,2}\s*[日号]|20\d{2}\s*[-/.]\s*\d{1,2}\s*[-/.]\s*\d{1,2}|"
    r"(?:January|February|March|April|May|June|July|August|September|October|November|December)\s+\d{1,2})",
    re.IGNORECASE,
)
RESULT_HEADLINE = re.compile(r"获奖|名单|公示|证书|成绩|评审结果|晋级|颁奖|征题|讲评|教师")
BROWSER_HEADERS = {
    "User-Agent": (
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 "
        "(KHTML, like Gecko) Chrome/124.0 Safari/537.36"
    ),
    "Accept": "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8",
    "Accept-Language": "zh-CN,zh;q=0.9",
}
PLAIN_HEADERS = {"User-Agent": "HustomorrowNoticeCrawler/1.0"}
BLOCK_PAGE = re.compile(r"var arg1=|__jsl_clearance|jsl_clearance", re.IGNORECASE)


def has_schedule(body):
    text = " ".join(body.split())
    return any(
        SCHEDULE_WORDS.search(text[max(0, match.start() - 80):match.end() + 80])
        for match in SCHEDULE_DATE.finditer(text)
    )


def candidate_entry(index, page_url, rank, title, url, published_on, basis):
    return {
        "url": url,
        "title": title,
        "scope": index.get("scope", "官网最新赛务通知"),
        "selector": index.get("selector"),
        "adapter": "lanqiao" if index.get("feed") == "lanqiao" else None,
        "attachments": index.get("attachments", []),
        "prefer_attachment": index.get("prefer_attachment", False),
        "require_schedule": index.get("require_schedule", True),
        "rank": rank,
        "rank_basis": "schedule:" + basis,
        "published_on": published_on,
        "index_url": page_url,
    }


def find_candidates(index):
    if index.get("feed") == "ruankao_sign":
        return [ruankao_sign_candidate(index)]
    if index.get("feed") == "jcyxds":
        return jcyxds_candidates(index)
    pages = index.get("urls") or [index["url"]]
    if index.get("rolling_page"):
        page = pages[0]
        return [candidate_entry(index, page, 0, None, page, None, "rolling_page")]
    candidates = {}
    for page in pages:
        for entry in find_candidates_on_page(index, page):
            candidates.setdefault(entry["url"], entry)
    if not candidates:
        raise ValueError("公告栏没有匹配且能确定先后顺序的赛务通知")
    limit = index.get("limit", 6)
    return sorted(candidates.values(), key=lambda item: item["rank"], reverse=True)[:limit]


def find_candidates_on_page(index, page):
    data, page_url, encoding = download(page)
    allowed_host = urlsplit(page).hostname
    if urlsplit(page_url).hostname != allowed_host:
        raise ValueError("公告栏跳转到了未登记的域名")

    def eligible(title):
        excluded = index.get("title_exclude")
        return (
            re.search(index["title_pattern"], title, re.IGNORECASE)
            and not RESULT_HEADLINE.search(title)
            and not (excluded and re.search(excluded, title, re.IGNORECASE))
        )

    candidates = {}
    if index.get("feed") == "lanqiao":
        for item in json.loads(data)["datalist"]:
            title = item["title"]
            if eligible(title) and item.get("publishTime"):
                published = date.fromisoformat(item["publishTime"][:10])
                if published <= date.today():
                    url = f"https://dasai.lanqiao.cn/notices/{int(item['nnid'])}"
                    rank = int(published.strftime("%Y%m%d"))
                    candidates[url] = candidate_entry(index, page_url, rank, title, url, published.isoformat(), "publication_date")
    else:
        soup = BeautifulSoup(data, "html.parser", from_encoding=encoding)
        position = 0
        for link in soup.select(index.get("links", "a[href]")):
            label = link.get_text(" ", strip=True)
            if not eligible(label):
                continue
            href = urldefrag(urljoin(page_url, link["href"])).url
            parts = urlsplit(href)
            if parts.hostname != allowed_host or parts.scheme not in {"http", "https"} or href in candidates:
                continue
            relative = parts.path + ("?" + parts.query if parts.query else "")
            match = re.fullmatch(index["link_pattern"], relative)
            if match is None:
                continue
            if index.get("rank_by") == "order":
                position += 1
                candidates[href] = candidate_entry(index, page_url, 10_000_000 - position, label, href, None, "list_order")
                continue
            if number := match.groupdict().get("number"):
                candidates[href] = candidate_entry(index, page_url, int(number), label, href, None, "article_number")
                continue
            row = link
            for _ in range(index.get("date_parent_levels", 1)):
                row = row.parent or row
            date_source = relative if index.get("date_from_url") else row.get_text(" ", strip=True)
            for date_match in reversed(list(DATE.finditer(date_source))):
                try:
                    published = date(*map(int, date_match.groups()))
                except ValueError:
                    continue
                if published <= date.today():
                    basis = "url_date" if index.get("date_from_url") else "publication_date"
                    rank = int(published.strftime("%Y%m%d"))
                    candidates[href] = candidate_entry(index, page_url, rank, label, href, published.isoformat(), basis)
                    break
    return list(candidates.values())


RUANKAO_SIGN_DATETIME = re.compile(r"20\d{2}-\d{2}-\d{2} \d{2}:\d{2}")


def ruankao_sign_candidate(index):
    data, page_url, encoding = download(index["url"])
    soup = BeautifulSoup(data, "html.parser", from_encoding=encoding)
    province = index.get("province", "湖北")
    for row in soup.select(".listCont.selectorg"):
        name = row.select_one(".col1")
        if not name or name.get_text(strip=True) != province:
            continue
        windows = [" ".join(node.get_text(" ", strip=True).split()) for node in row.select(".timeW")]
        register = RUANKAO_SIGN_DATETIME.findall(windows[0] if windows else "")
        payment = RUANKAO_SIGN_DATETIME.findall(windows[1] if len(windows) > 1 else "")
        if len(register) != 2:
            raise ValueError("报名门户的报名时间格式无法识别")
        option = soup.select_one("select option")
        period = " ".join(option.get_text(" ", strip=True).split()) if option else ""
        title = (
            f"{period}（{province}考区）报名" if period
            else f"计算机技术与软件资格考试（{province}考区）报名"
        )
        body = (
            f"全国计算机技术与软件专业技术资格（水平）考试{province}考区报名时间："
            f"{register[0]} 至 {register[1]}。\n"
            f"{province}考区缴费时间："
            + (f"{payment[0]} 至 {payment[1]}。" if len(payment) == 2 else "以报名系统为准。")
        )
        end = datetime.strptime(register[1], "%Y-%m-%d %H:%M")
        entry = candidate_entry(
            index, page_url, int(end.strftime("%Y%m%d%H%M")), title,
            page_url, end.date().isoformat(), "registration_deadline",
        )
        entry["adapter"] = "ruankao_sign"
        entry["synthetic_body"] = body
        return entry
    raise ValueError(f"报名门户没有 {province} 考区信息")


def parse_news_files(value):
    if not value:
        return []
    if isinstance(value, list):
        files = value
    else:
        try:
            files = ast.literal_eval(value)
        except (ValueError, SyntaxError):
            files = []
    return [item for item in files if isinstance(item, dict) and item.get("fileUrl")]


def jcyxds_candidates(index):
    base = index["url"].rstrip("/")
    name = index.get("competition_name", "医学创新大赛")
    query = urlencode({"competitionName": name, "pageNum": 1, "pageSize": 10})
    data, page_url, encoding = download(f"{base}/home/competition/page?{query}")
    competitions = json.loads(data)["data"]["records"]
    if not competitions:
        raise ValueError("赛事平台没有匹配的竞赛")
    competition_id = competitions[0]["competitionId"]
    query = urlencode({"competitionId": competition_id, "pageNum": 1, "pageSize": 30})
    data, page_url, encoding = download(f"{base}/home/competition/news/page?{query}")
    records = json.loads(data)["data"]["records"]
    candidates = {}
    for record in records:
        title = (record.get("newsTitle") or "").strip()
        if not title or not re.search(index["title_pattern"], title, re.IGNORECASE):
            continue
        if RESULT_HEADLINE.search(title):
            continue
        published = (record.get("publishTime") or "")[:19]
        rank = int(re.sub(r"\D", "", published)[:14] or 0)
        files = parse_news_files(record.get("newsFiles"))
        url = files[0]["fileUrl"] if files else base.replace("/prod-api", "") + "/"
        entry = candidate_entry(index, page_url, rank, title, url, published[:10], "publication_time")
        entry["adapter"] = "jcyxds"
        entry["news_info"] = record.get("newsInfo") or ""
        entry["files"] = files
        candidates[record.get("newsId") or url] = entry
    if not candidates:
        raise ValueError("赛事平台没有匹配的赛务通知")
    limit = index.get("limit", 10)
    return sorted(candidates.values(), key=lambda item: item["rank"], reverse=True)[:limit]


def collect_latest(source):
    return next(collect_notices(source))


def collect_notices(source):
    errors = []
    try:
        candidates = find_candidates(source["index"])
    except (OSError, ValueError) as exc:
        candidates = []
        errors.append(str(exc))
    candidates.extend(
        {"rank": 0, "rank_basis": "fallback", "require_schedule": False, **entry}
        for entry in source.get("poll_fallback", [])
    )
    seen = set()
    yielded = False
    for entry in candidates:
        if entry["url"] in seen:
            continue
        seen.add(entry["url"])
        try:
            collected = collect(source, entry)
        except (OSError, ValueError, KeyError, PdfReadError) as exc:
            errors.append(f"{entry['url']}：{exc}")
            continue
        yielded = True
        yield entry, collected
    if not yielded:
        raise ValueError("没有取得可核验的赛务公告：" + " · ".join(errors))


def download(url):
    parts = urlsplit(url)
    if parts.scheme not in {"https", "http"} or not parts.hostname:
        raise ValueError("来源 URL 必须使用 HTTP(S)")
    error = ValueError("来源未返回内容")
    for headers in (BROWSER_HEADERS, PLAIN_HEADERS):
        for attempt in range(2):
            try:
                with urlopen(Request(url, headers=headers), timeout=14) as response:
                    data = response.read(MAX_DOWNLOAD + 1)
                    if data.startswith(b"\x1f\x8b"):
                        with gzip.GzipFile(fileobj=BytesIO(data)) as compressed:
                            data = compressed.read(MAX_DOWNLOAD + 1)
                    if len(data) > MAX_DOWNLOAD:
                        raise ValueError("下载内容超过 20 MiB")
                    if data.strip() and not BLOCK_PAGE.search(data[:4096].decode("utf-8", "ignore")):
                        return data, response.geturl(), response.headers.get_content_charset()
                    error = ValueError("来源返回空内容或访问验证页")
                    break
            except HTTPError as exc:
                error = exc
                if exc.code not in {429, 500, 502, 503, 504} or attempt:
                    break
            except OSError as exc:
                error = exc
                if attempt:
                    break
            time.sleep(1.5)
    raise error


def pdf_text(data):
    reader = PdfReader(BytesIO(data))
    return "\n\n".join(text for page in reader.pages if (text := (page.extract_text() or "").strip()))


WORD_NS = "{http://schemas.openxmlformats.org/wordprocessingml/2006/main}"


def docx_text(data):
    with zipfile.ZipFile(BytesIO(data)) as archive:
        root = ElementTree.fromstring(archive.read("word/document.xml"))
    return "\n".join(
        text
        for paragraph in root.iter(WORD_NS + "p")
        if (text := "".join(node.text or "" for node in paragraph.iter(WORD_NS + "t")).strip())
    )


def assess(title, body, terms):
    if len(normalize(body)) < 100:
        raise ValueError("有效正文不足 100 字符")
    text = normalize(f"{title}\n{body}")
    missing = [term for term in terms if normalize(term) not in text]
    if missing:
        raise ValueError("缺少赛事关键词：" + "、".join(missing))
    if not TOPICS.search(body):
        raise ValueError("未检测到报名、赛事或考试等相关信息")


def html_text(data, encoding, selector, terms):
    soup = BeautifulSoup(data, "html.parser", from_encoding=encoding)
    title = soup.title.get_text(" ", strip=True) if soup.title else ""
    if CHALLENGE_PAGE.search(title):
        raise ValueError("站点返回访问验证页")
    for tag in soup.select("script, style, iframe, noscript, nav, footer, aside"):
        tag.decompose()
    sections = (selector,) if selector else DEFAULT_SECTIONS
    first_error = None
    for candidate in sections:
        for node in soup.select(candidate):
            body = "\n".join(
                clean for line in node.get_text("\n", strip=True).splitlines()
                if (clean := " ".join(line.split()))
            )
            if len(body) < 500 and CHALLENGE_PAGE.search(body):
                first_error = first_error or "站点返回访问验证或依赖 JavaScript"
                continue
            try:
                assess(title, body, terms)
            except ValueError as exc:
                first_error = first_error or str(exc)
                continue
            if node.name == "body":
                # Generic full-page extraction can preserve menus along with the notice.
                return title, body, "html_full_page"
            return title, body, "html"
    raise ValueError(first_error or f"没有找到正文区域 {selector or 'main/article'}")


def find_attachments(page, url, allowed_hosts):
    candidates = {}
    for link in page.select("a[href]"):
        attachment = urldefrag(urljoin(url, link["href"])).url
        parts = urlsplit(attachment)
        if parts.scheme not in {"http", "https"} or parts.hostname not in allowed_hosts:
            continue
        target = (parts.path + ("?" + parts.query if parts.query else "")).lower()
        if not re.search(r"\.(?:pdf|docx)(?:$|[?&])", target):
            continue
        label = link.get_text(" ", strip=True)
        candidates[attachment] = bool(SCHEDULE_WORDS.search(label) or "通知" in label)
    return sorted(candidates, key=candidates.get, reverse=True)[:3]


def collect(source, entry):
    url = entry["url"]
    attachment = None
    page = None
    if entry.get("adapter") == "ruankao_sign":
        title, body = entry["title"], entry["synthetic_body"]
        assess(title, body, source["terms"])
        if "rank" in entry and entry.get("require_schedule", True) and not has_schedule(body):
            raise ValueError("未找到与报名、考试或赛程相邻的明确日期")
        return title, body, url, None, "registration_table"
    if entry.get("adapter") == "jcyxds":
        title = entry["title"]
        body, attachment, method = "", None, "notice"
        if entry.get("news_info"):
            body = BeautifulSoup(entry["news_info"], "html.parser").get_text("\n", strip=True)
        for file in entry.get("files", []):
            if len(normalize(body)) >= 100:
                break
            try:
                data, landed, _ = download(file["fileUrl"])
                if data.startswith(b"%PDF"):
                    text, kind = pdf_text(data), "pdf"
                elif data.startswith(b"PK\x03\x04"):
                    text, kind = docx_text(data), "docx"
                else:
                    continue
                if text.strip():
                    body, attachment, method = text, landed, kind
                    break
            except (OSError, ValueError, PdfReadError, zipfile.BadZipFile, ElementTree.ParseError):
                continue
        if not body.strip():
            body = title + "。详见官方通知。"
        assess(title, body, source["terms"])
        if "rank" in entry and entry.get("require_schedule", True) and not has_schedule(body):
            raise ValueError("未找到与报名、考试或赛程相邻的明确日期")
        return title, body, entry["url"], attachment, method
    if entry.get("adapter") == "lanqiao":
        match = re.fullmatch(r"/notices/(\d+)/?", urlsplit(url).path)
        if not match:
            raise ValueError("蓝桥杯通知地址无编号")
        payload, _, _ = download(LANQIAO_NOTICE_API + match[1])
        notice = json.loads(payload)["news"]
        title = notice["title"].strip()
        page = BeautifulSoup(notice["content"], "html.parser")
        body, method = page.get_text("\n", strip=True), "html"
        attachment_hosts = {"x-static.lanqiao.cn"}
    else:
        data, url, encoding = download(url)
        if data.startswith(b"%PDF"):
            title, body = source["name"], pdf_text(data)
            method = "pdf"
            attachment_hosts = set()
        else:
            attachment_hosts = set(entry.get("attachments", []))
            if attachment_hosts:
                page = BeautifulSoup(data, "html.parser", from_encoding=encoding)
            try:
                title, body, method = html_text(data, encoding, entry.get("selector"), source["terms"])
            except ValueError:
                if page is None:
                    raise
                title, body, method = entry.get("title") or source["name"], "", "html"
    if page is not None and (
        entry.get("prefer_attachment") or not has_schedule(body) or len(normalize(body)) < 100
    ):
        for candidate in find_attachments(page, url, attachment_hosts):
            try:
                data, landed, _ = download(candidate)
                if data.startswith(b"%PDF"):
                    text, kind = pdf_text(data), "pdf"
                elif data.startswith(b"PK\x03\x04"):
                    text, kind = docx_text(data), "docx"
                else:
                    continue
                assess(title, text, source["terms"])
                if "rank" in entry and entry.get("require_schedule", True) and not has_schedule(text):
                    continue
            except (OSError, ValueError, PdfReadError, zipfile.BadZipFile, ElementTree.ParseError):
                continue
            body, attachment, method = text, landed, kind
            break
    title = entry.get("title") or " ".join(title.split()) or source["name"]
    body = body.strip()
    assess(title if attachment or method != "pdf" else "", body, source["terms"])
    if "rank" in entry and entry.get("require_schedule", True) and not has_schedule(body):
        raise ValueError("未找到与报名、考试或赛程相邻的明确日期")
    return title, body, url, attachment, method


def run_one(source, data, latest_only):
    result = {
        "id": source["id"],
        "name": source["name"],
        "type": source["type"],
        "official": source["official"],
        "official_note": source.get("official_note"),
        "status": "failed",
        "attempts": [],
    }
    entries = [] if latest_only else source["entries"]
    if index := source.get("index"):
        try:
            entries = [*find_candidates(index), *entries]
        except (OSError, ValueError) as exc:
            result["attempts"].append({"url": index.get("url") or index["urls"][0], "error": str(exc)})
    for entry in entries:
        try:
            title, body, url, attachment, method = collect(source, entry)
        except HTTPError as exc:
            error = f"HTTP {exc.code}"
        except (ValueError, KeyError, OSError, RuntimeError) as exc:
            error = str(exc)
        except Exception as exc:
            # A malformed PDF or unexpected site response must not abort the other sources.
            error = f"{type(exc).__name__}: {exc}"
        else:
            result.update(
                status="ok", title=title, landed_url=url, attachment_url=attachment,
                scope=entry["scope"], method=method, characters=len(body),
                content_sha256=sha256(body.encode("utf-8")).hexdigest(),
                dedupe_fingerprint=fingerprint(body),
                published_on=entry.get("published_on"), rank_basis=entry.get("rank_basis"),
                index_url=entry.get("index_url"),
            )
            if "rank" not in entry and (data / "txt" / "latest" / f"{source['id']}.txt").is_file():
                result.update(kind="reference", decision="checked_only")
                break
            try:
                target, decision = store_notice(data, result, body, entry.get("rank"))
                if decision == "updated":
                    extraction = data / "extractions" / f"{source['id']}.json"
                    if extraction.is_file():
                        saved = json.loads(extraction.read_text(encoding="utf-8"))["notice"]
                        if (saved["source_url"], saved["content_hash"]) != (url, result["content_sha256"]):
                            extraction.unlink(missing_ok=True)
            except (OSError, sqlite3.Error) as exc:
                result["status"] = "failed"
                result["attempts"].append({"url": url, "error": f"保存失败：{exc}"})
                break
            result.update(
                file=target.relative_to(data).as_posix(),
                decision=decision, kind="latest" if "rank" in entry else "reference",
            )
            break
        result["attempts"].append({"url": entry["url"], "error": error})
    return result


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("ids", nargs="*", help="Only collect the listed source IDs")
    parser.add_argument("--out", type=Path, default=DATA, help="Data directory with latest TXT and deduplication state")
    parser.add_argument("--latest-only", action="store_true", help="Poll only configured indexes and skip reference snapshots")
    args = parser.parse_args()
    sources = json.loads(CONFIG.read_text(encoding="utf-8"))
    if EXAM_CONFIG.is_file():
        sources += json.loads(EXAM_CONFIG.read_text(encoding="utf-8"))
    if not args.latest_only and REFERENCE_CONFIG.is_file():
        sources += json.loads(REFERENCE_CONFIG.read_text(encoding="utf-8"))
    unknown = set(args.ids) - {source["id"] for source in sources}
    if unknown:
        parser.error("unknown source IDs: " + ", ".join(sorted(unknown)))
    selected = [item for item in sources if not args.ids or item["id"] in args.ids]
    if args.latest_only:
        selected = [item for item in selected if item.get("index")]
    if not selected:
        parser.error("no sources match the selected collection mode")
    data = args.out.resolve()
    data.mkdir(parents=True, exist_ok=True)
    with ThreadPoolExecutor(max_workers=5) as pool:
        results = list(pool.map(lambda source: run_one(source, data, args.latest_only), selected))
    for result in results:
        status = result["status"]
        detail = f"{result['kind']} {result['decision']}" if status == "ok" else result["attempts"][-1]["error"]
        print(f"{status:6} {result['id']:27} {detail}")
    passed = sum(result["status"] == "ok" for result in results)
    print(f"Validated {passed}/{len(results)}; current TXT: {data / 'txt'}")
    return 0 if passed == len(results) else 1


if __name__ == "__main__":
    raise SystemExit(main())
