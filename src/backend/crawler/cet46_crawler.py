"""中国教育考试网：全国大学英语四、六级笔试及口试公告。"""

from crawler_common import save_announcement


if __name__ == "__main__":
    save_announcement(
        url="https://www.neea.edu.cn/html1/report/2609/1-1.htm",
        selector="#ReportIDtext",
        expected_terms=("英语四级", "英语六级", "开考科目及时间"),
        filename="cet46.txt",
    )
