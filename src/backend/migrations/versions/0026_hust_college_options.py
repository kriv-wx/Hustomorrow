"""Align college options with the HUST directory."""

from alembic import op
import sqlalchemy as sa


revision = "0026_hust_colleges"
down_revision = "0025_member_source"
branch_labels = None
depends_on = None


# https://www.hust.edu.cn/yxsz.htm
COLLEGES = (
    "数学与统计学院",
    "物理学院",
    "化学与化工学院",
    "生命科学与技术学院",
    "机械科学与工程学院",
    "材料科学与工程学院",
    "能源与动力工程学院",
    "中欧清洁与可再生能源学院",
    "电气与电子工程学院",
    "船舶与海洋工程学院",
    "电子信息与通信学院",
    "光学与电子信息学院",
    "未来技术学院",
    "工程科学学院",
    "集成电路学院",
    "人工智能与自动化学院",
    "计算机科学与技术学院",
    "航空航天学院",
    "建筑与城市规划学院",
    "土木与水利工程学院",
    "环境科学与工程学院",
    "网络空间安全学院",
    "软件学院",
    "设计学院",
    "管理学院",
    "经济学院",
    "公共管理学院",
    "人文学院",
    "哲学学院",
    "法学院",
    "社会学院",
    "马克思主义学院",
    "外国语学院",
    "新闻与信息传播学院",
    "教育科学研究院",
    "体育学院",
    "艺术学院",
    "基础医学院",
    "公共卫生学院",
    "药学院",
    "法医学系",
    "医药卫生管理学院",
    "护理学院",
    "生殖健康研究所",
    "口腔医学院",
    "第一临床学院",
    "第二临床学院",
    "第三临床学院",
    "医疗装备科学与工程研究院",
)

RENAMED = {
    "光电与集成学院": "光学与电子信息学院",
    "电气自动化学院": "电气与电子工程学院",
    "能源与动力学院": "能源与动力工程学院",
}


def upgrade() -> None:
    db = op.get_bind()
    for old, new in RENAMED.items():
        params = {"old": old, "new": new}
        db.execute(sa.text("""
            UPDATE college_options SET name = :new, updated_at = now()
            WHERE name = :old
              AND NOT EXISTS (SELECT 1 FROM college_options WHERE lower(name) = lower(:new))
        """), params)
        db.execute(sa.text("""
            UPDATE college_options SET active = false, updated_at = now()
            WHERE name = :old AND active
        """), params)
        for table in ("users", "mentors", "clubs"):
            db.execute(sa.text(f"UPDATE {table} SET college = :new WHERE college = :old"), params)
        db.execute(sa.text("""
            UPDATE competitions
            SET target_colleges = CASE
                WHEN :new = ANY(target_colleges) THEN array_remove(target_colleges, :old)
                ELSE array_replace(target_colleges, :old, :new)
            END
            WHERE :old = ANY(target_colleges)
        """), params)

    db.execute(sa.text("""
        UPDATE college_options SET active = false, updated_at = now()
        WHERE name IN ('同济医学院', '其他') AND active
    """))
    db.execute(sa.text("""
        INSERT INTO college_options (name, sort_order, active)
        VALUES (:name, :sort_order, true)
        ON CONFLICT (lower(name)) DO UPDATE
        SET sort_order = EXCLUDED.sort_order, active = true, updated_at = now()
    """), [{"name": name, "sort_order": index * 10} for index, name in enumerate(COLLEGES)])


def downgrade() -> None:
    # Canonical names are also stored on user and content records created after this upgrade.
    # Keep the data correction when downgrading the application.
    pass
