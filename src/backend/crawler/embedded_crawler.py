"""全国大学生嵌入式芯片与系统设计竞赛：官网芯片应用赛道参赛流程。"""

from crawler_common import save_announcement


if __name__ == "__main__":
    save_announcement(
        url="https://www.socchina.net/home",
        selector=".cslc_box:has(> .cs_sm_box)",
        expected_terms=("芯片应用参赛流程", "报名截止时间", "全国总决赛"),
        filename="embedded.txt",
    )
