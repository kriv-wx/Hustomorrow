"""Save the selected section of a public announcement as a UTF-8 text file."""

from pathlib import Path
from urllib.error import URLError
from urllib.request import Request, urlopen

from bs4 import BeautifulSoup

RESULTS = Path(__file__).resolve().parent / "crawler_results"


def save_announcement(url, selector, expected_terms, filename):
    try:
        request = Request(url, headers={"User-Agent": "CampusAnnouncementCrawler/1.0"})
        with urlopen(request, timeout=25) as response:
            source_url = response.geturl()
            document = BeautifulSoup(
                response.read(),
                "html.parser",
                from_encoding=response.headers.get_content_charset(),
            )

        section = document.select_one(selector)
        if section is None:
            raise ValueError(f"未找到公告正文（选择器 {selector}），网页结构可能已变化。")

        for element in section.select("script, style, iframe, noscript"):
            element.decompose()
        for row in section.select("tr"):
            cells = row.find_all(["th", "td"], recursive=False)
            if cells:
                row.replace_with("\n" + " | ".join(cell.get_text(" ", strip=True) for cell in cells) + "\n")

        for element in section.select("br"):
            element.replace_with("\n")
        for element in section.select("p, div, h1, h2, h3, h4, li, blockquote"):
            element.insert_before("\n")
            element.insert_after("\n")
        lines = (" ".join(line.split()) for line in section.get_text().splitlines())
        text = "\n".join(line for line in lines if line)
        searchable_text = "".join(text.split())
        missing = [term for term in expected_terms if term not in searchable_text]
        if missing:
            raise ValueError(f"正文缺少校验词：{'、'.join(missing)}。请检查来源页面。")

        title = document.title.get_text(" ", strip=True) if document.title else ""
        RESULTS.mkdir(exist_ok=True)
        output = RESULTS / filename
        output.write_text(f"{title}\n来源：{source_url}\n\n{text}\n", encoding="utf-8")
    except (OSError, URLError, ValueError) as exc:
        raise SystemExit(f"抓取失败：{exc}\n来源：{url}") from exc

    print(f"已保存 {len(text)} 个字符：{output}")
