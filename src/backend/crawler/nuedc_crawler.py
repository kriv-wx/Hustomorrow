"""全国大学生电子设计竞赛培训网：组委会发布的专题赛通知。"""

from crawler_common import save_announcement


if __name__ == "__main__":
    save_announcement(
        url="https://nuedc-training.com.cn/index/news/details/new_id/353",
        selector=".newsMain-content",
        expected_terms=("全国大学生电子设计竞赛", "初赛竞赛时间"),
        filename="nuedc.txt",
    )
