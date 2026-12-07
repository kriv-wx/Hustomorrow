"""挑战杯官网：组委会发布的第十五届创业计划竞赛通知。"""

from crawler_common import save_announcement


if __name__ == "__main__":
    save_announcement(
        url="https://www.tiaozhanbei.net/article/15842/",
        selector="article",
        expected_terms=("中国大学生创业计划竞赛", "终审决赛"),
        filename="challenge_cup.txt",
    )
