from sqlalchemy import func, select
from sqlalchemy.orm import Session

from app.models import CollegeOption
from app.schemas.options import CollegeOptionCreate, CollegeOptionUpdate


def active_college_names(db: Session) -> list[str]:
    return list(
        db.scalars(
            select(CollegeOption.name)
            .where(CollegeOption.active.is_(True))
            .order_by(CollegeOption.sort_order.asc(), CollegeOption.name.asc())
        ).all()
    )


def list_college_options(db: Session) -> list[CollegeOption]:
    return list(
        db.scalars(
            select(CollegeOption).order_by(
                CollegeOption.sort_order.asc(),
                CollegeOption.name.asc(),
            )
        ).all()
    )


def create_college_option(db: Session, body: CollegeOptionCreate) -> CollegeOption:
    option = CollegeOption(
        name=body.name.strip(),
        sort_order=body.sort_order,
        active=body.active,
    )
    db.add(option)
    db.commit()
    db.refresh(option)
    return option


def update_college_option(
    db: Session,
    option: CollegeOption,
    body: CollegeOptionUpdate,
) -> CollegeOption:
    fields = body.model_fields_set
    if "name" in fields and body.name is not None:
        option.name = body.name.strip()
    if "sort_order" in fields and body.sort_order is not None:
        option.sort_order = body.sort_order
    if "active" in fields and body.active is not None:
        option.active = body.active
    db.commit()
    db.refresh(option)
    return option


def college_name_is_active(db: Session, name: str) -> bool:
    return db.scalar(
        select(func.count())
        .select_from(CollegeOption)
        .where(
            CollegeOption.active.is_(True),
            func.lower(CollegeOption.name) == name.strip().lower(),
        )
    ) == 1
