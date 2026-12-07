"""Download the official Lanqiao Cup schedule and save its text as UTF-8."""

from html.parser import HTMLParser
from io import BytesIO
import json
from pathlib import Path
from urllib.parse import urlparse
from urllib.request import Request, urlopen

from pypdf import PdfReader


NOTICE_URL = "https://dasai.lanqiao.cn/notices/3004"
# The public endpoint used by the official notice page to load its content.
NOTICE_API = "https://www.guoxinlanqiao.com/api/web/news/selectone?nnid=3004"
OUTPUT_FILE = Path(__file__).resolve().parent / "crawler_results" / "lanqiao_schedule.txt"


class AttachmentLinks(HTMLParser):
    def __init__(self):
        super().__init__()
        self.urls = set()

    def handle_starttag(self, tag, attrs):
        if tag != "a":
            return
        url = urlparse(dict(attrs).get("href") or "")
        if (
            url.scheme == "https"
            and url.netloc == "x-static.lanqiao.cn"
            and url.path.lower().endswith(".pdf")
        ):
            self.urls.add(url.geturl())


def download(url):
    request = Request(url, headers={"User-Agent": "LanqiaoScheduleCrawler/1.0"})
    with urlopen(request, timeout=30) as response:
        return response.read()


def main():
    notice = json.loads(download(NOTICE_API))["news"]
    links = AttachmentLinks()
    links.feed(notice["content"])
    links.close()
    if len(links.urls) != 1:
        raise RuntimeError("Expected exactly one official PDF in the schedule notice.")
    pdf_url = next(iter(links.urls))

    pdf = PdfReader(BytesIO(download(pdf_url)))
    text = "\n\n".join(page.extract_text().strip() for page in pdf.pages).strip()
    if not text:
        raise RuntimeError("No text was extracted from the PDF.")

    OUTPUT_FILE.parent.mkdir(exist_ok=True)
    OUTPUT_FILE.write_text(
        f"{notice['title']}\n{NOTICE_URL}\n{pdf_url}\n\n{text}\n",
        encoding="utf-8",
    )
    print(f"Saved {len(text)} characters to {OUTPUT_FILE}")


if __name__ == "__main__":
    main()
