from datetime import datetime, timezone
from uuid import uuid4

from sqlalchemy import case, func, or_, select, update
from sqlalchemy.exc import IntegrityError
from sqlalchemy.orm import Session

from app.models import (
    Competition,
    PlayerResume,
    Team,
    TeamMembership,
    TeamRecruitment,
    TeamResponse,
    User,
)
from app.schemas.common import Page
from app.schemas.team import (
    IncomingTeamApplicationList,
    IncomingTeamApplicationOut,
    TeamApplicationResume,
    TeamContact,
    TeamMemberOut,
    TeamRecruitmentCreate,
    TeamRecruitmentOut,
    TeamRecruitmentUpdate,
    TeamResponseCreate,
    TeamResponseList,
    TeamResponseOut,
    TeamRoleOut,
    TeamUserOut,
)


def _user_out(user: User, include_student_id: bool = False) -> TeamUserOut:
    return TeamUserOut(
        id=user.id,
        nickname=user.nickname,
        college=user.college,
        student_id=user.student_id if include_student_id else None,
        avatar_data=user.avatar_data,
        name_card_style=user.name_card_style,
    )


def _resume_snapshot(resume: PlayerResume) -> dict[str, object]:
    return {
        "personal_info": resume.personal_info,
        "contact_type": resume.contact_type,
        "contact_value": resume.contact_value,
        "contacts": [
            {"type": item.get("type", resume.contact_type), "value": item.get("value", resume.contact_value)}
            for item in (resume.contacts or [])
        ] or [{"type": resume.contact_type, "value": resume.contact_value}],
        "self_intro": resume.self_intro,
        "available_time": resume.available_time,
        "skills": list(resume.skills or []),
    }


def _counts(db: Session, recruitment_id: int) -> tuple[int, int]:
    accepted = db.scalar(
        select(func.count())
        .select_from(TeamMembership)
        .join(TeamRecruitment, TeamRecruitment.team_id == TeamMembership.team_id)
        .where(
            TeamRecruitment.id == recruitment_id,
            TeamMembership.recruitment_id == recruitment_id,
        )
    ) or 0
    pending = db.scalar(
        select(func.count())
        .select_from(TeamResponse)
        .where(
            TeamResponse.recruitment_id == recruitment_id,
            TeamResponse.status == "pending",
        )
    ) or 0
    return accepted, pending


def _normalized_roles(body_roles, existing: list[dict] | None = None) -> list[dict]:
    existing_by_key = {str(item.get("key")): item for item in (existing or [])}
    roles = []
    seen_keys = set()
    seen_names = set()
    for item in body_roles or []:
        name = item.name.strip()
        normalized_name = name.casefold()
        if not name or normalized_name in seen_names:
            raise ValueError("INVALID_ROLE")
        seen_names.add(normalized_name)
        key = item.key or uuid4().hex
        if key in seen_keys:
            raise ValueError("INVALID_ROLE")
        seen_keys.add(key)
        original = existing_by_key.get(key)
        if original is not None:
            original["name"] = name
            original["required_count"] = item.required_count
            roles.append(original)
        else:
            roles.append({"key": key, "name": name, "required_count": item.required_count})
    if not roles:
        raise ValueError("INVALID_ROLE")
    return roles


def _role_output(db: Session, recruitment: TeamRecruitment) -> list[TeamRoleOut]:
    accepted_rows = db.execute(
        select(TeamMembership.role_key, func.count())
        .select_from(TeamMembership)
        .where(
            TeamMembership.team_id == recruitment.team_id,
            TeamMembership.recruitment_id == recruitment.id,
        )
        .group_by(TeamMembership.role_key)
    ).all()
    accepted_by_key = {key: int(count) for key, count in accepted_rows if key}
    result = []
    for role in recruitment.roles or []:
        key = str(role.get("key", ""))
        required = max(1, int(role.get("required_count", 1)))
        accepted = accepted_by_key.get(key, 0)
        result.append(
            TeamRoleOut(
                key=key,
                name=str(role.get("name", "")),
                required_count=required,
                accepted_count=accepted,
                is_full=accepted >= required,
            )
        )
    return result


def _role_name(recruitment: TeamRecruitment, role_key: str) -> str | None:
    for role in recruitment.roles or []:
        if str(role.get("key")) == role_key:
            return str(role.get("name"))
    return None


def _expected_recruits(recruitment: TeamRecruitment) -> int:
    return sum(
        max(1, int(role.get("required_count", 1)))
        for role in recruitment.roles or []
    )


def _role_accepted_count(db: Session, recruitment_id: int, role_key: str) -> int:
    return db.scalar(
        select(func.count())
        .select_from(TeamMembership)
        .join(TeamRecruitment, TeamRecruitment.team_id == TeamMembership.team_id)
        .where(
            TeamRecruitment.id == recruitment_id,
            TeamMembership.role_key == role_key,
            TeamMembership.recruitment_id == recruitment_id,
        )
    ) or 0


def recruitment_out(
    db: Session,
    recruitment: TeamRecruitment,
    current_user: User,
    *,
    include_owner_student_id: bool = False,
) -> TeamRecruitmentOut:
    owner = db.get(User, recruitment.owner_id)
    competition = db.get(Competition, recruitment.competition_id)
    if owner is None or competition is None:
        raise RuntimeError("team recruitment has missing owner or competition")
    accepted, pending = _counts(db, recruitment.id)
    mine = db.scalar(
        select(TeamResponse).where(
            TeamResponse.recruitment_id == recruitment.id,
            TeamResponse.applicant_id == current_user.id,
        )
    )
    membership_rows = db.execute(
        select(TeamMembership, User)
        .join(User, User.id == TeamMembership.user_id)
        .where(TeamMembership.team_id == recruitment.team_id)
        .order_by(TeamMembership.created_at.asc(), TeamMembership.id.asc())
    ).all()
    members = [
        TeamMemberOut(
            **_user_out(owner).model_dump(),
            role_name="队长",
            is_leader=True,
        )
    ]
    for membership, member in membership_rows:
        members.append(
            TeamMemberOut(
                **_user_out(member).model_dump(),
                role_key=membership.role_key,
                role_name=membership.role_name or "成员",
            )
        )
    expected = _expected_recruits(recruitment)
    occupied = recruitment.existing_members + accepted
    deadline = recruitment.recruitment_deadline
    if deadline.tzinfo is None:
        deadline = deadline.replace(tzinfo=timezone.utc)
    role_items = _role_output(db, recruitment)
    contacts = [
        TeamContact.model_validate(item)
        for item in (recruitment.contacts or [])
    ]
    if not contacts:
        contacts = [
            TeamContact(type=recruitment.contact_type, value=recruitment.contact_value)
        ]
    my_role_name = _role_name(recruitment, mine.role_key) if mine and mine.role_key else None
    my_resume = (
        TeamApplicationResume.model_validate(mine.resume_snapshot)
        if mine and mine.resume_snapshot
        else None
    )
    my_linked_resume = (
        db.get(PlayerResume, mine.resume_id)
        if mine and mine.resume_id is not None
        else None
    )
    return TeamRecruitmentOut(
        id=recruitment.id,
        team_id=recruitment.team_id,
        competition_id=competition.id,
        competition_title=competition.title,
        competition_category=competition.category,
        team_name=recruitment.team_name,
        owner=_user_out(owner, include_student_id=include_owner_student_id),
        contact_type=recruitment.contact_type,
        contact_value=recruitment.contact_value if current_user.email else "",
        contacts=contacts if current_user.email else [],
        team_size=recruitment.existing_members + expected,
        expected_recruits=expected,
        existing_members=recruitment.existing_members,
        accepted_count=accepted,
        occupied_count=occupied,
        pending_count=pending,
        is_full=accepted >= expected,
        is_expired=deadline <= datetime.now(timezone.utc),
        status=("full" if accepted >= expected and recruitment.status == "open" else recruitment.status),
        self_intro=recruitment.self_intro,
        recruitment_deadline=deadline,
        competition_deadline=competition.deadline,
        members=members,
        roles=role_items,
        missing_roles=recruitment.missing_roles,
        commitment_hours=recruitment.commitment_hours,
        collaboration_mode=recruitment.collaboration_mode,
        is_owner=recruitment.owner_id == current_user.id,
        my_response_id=mine.id if mine else None,
        my_response_status=mine.status if mine else None,
        my_response_role_key=mine.role_key if mine else None,
        my_response_role_name=my_role_name,
        my_response_resume=my_resume,
        my_response_resume_status=my_linked_resume.status if my_linked_resume else None,
        created_at=recruitment.created_at,
        updated_at=recruitment.updated_at,
    )


def list_recruitments(
    db: Session,
    current_user: User,
    *,
    page: int,
    page_size: int,
    query: str | None,
    competition_id: int | None,
    status: str | None,
) -> Page[TeamRecruitmentOut]:
    _close_expired_recruitments(db)
    conditions = [
        or_(
            TeamRecruitment.status != "draft",
            TeamRecruitment.owner_id == current_user.id,
        )
    ]
    if competition_id is not None:
        conditions.append(TeamRecruitment.competition_id == competition_id)
    if status:
        conditions.append(TeamRecruitment.status == status)
    if query:
        pattern = f"%{query.strip()}%"
        conditions.append(
            or_(
                TeamRecruitment.team_name.ilike(pattern),
                TeamRecruitment.self_intro.ilike(pattern),
                Competition.title.ilike(pattern),
            )
        )
    base = select(TeamRecruitment).join(
        Competition, Competition.id == TeamRecruitment.competition_id
    ).where(*conditions)
    total = db.scalar(
        select(func.count())
        .select_from(TeamRecruitment)
        .join(Competition, Competition.id == TeamRecruitment.competition_id)
        .where(*conditions)
    ) or 0
    rows = db.scalars(
        base.order_by(
            case(
                (TeamRecruitment.status == "open", 0),
                (TeamRecruitment.status == "full", 1),
                else_=2,
            ),
            TeamRecruitment.created_at.desc(),
            TeamRecruitment.id.desc(),
        )
        .offset((page - 1) * page_size)
        .limit(page_size)
    ).all()
    return Page(
        items=[recruitment_out(db, row, current_user) for row in rows],
        page=page,
        page_size=page_size,
        total=total,
        has_next=page * page_size < total,
    )


def list_admin_recruitments(
    db: Session,
    admin: User,
    *,
    page: int,
    page_size: int,
    query: str | None,
    status: str | None,
) -> Page[TeamRecruitmentOut]:
    _close_expired_recruitments(db)
    conditions = []
    if status:
        conditions.append(TeamRecruitment.status == status)
    if query:
        pattern = f"%{query.strip()}%"
        conditions.append(
            or_(
                TeamRecruitment.team_name.ilike(pattern),
                TeamRecruitment.self_intro.ilike(pattern),
                TeamRecruitment.contact_value.ilike(pattern),
                Competition.title.ilike(pattern),
                User.nickname.ilike(pattern),
                User.college.ilike(pattern),
            )
        )
    base = (
        select(TeamRecruitment)
        .join(Competition, Competition.id == TeamRecruitment.competition_id)
        .join(User, User.id == TeamRecruitment.owner_id)
        .where(*conditions)
    )
    total = db.scalar(
        select(func.count())
        .select_from(TeamRecruitment)
        .join(Competition, Competition.id == TeamRecruitment.competition_id)
        .join(User, User.id == TeamRecruitment.owner_id)
        .where(*conditions)
    ) or 0
    rows = db.scalars(
        base.order_by(
            TeamRecruitment.created_at.desc(),
            TeamRecruitment.id.desc(),
        )
        .offset((page - 1) * page_size)
        .limit(page_size)
    ).all()
    return Page(
        items=[
            recruitment_out(
                db,
                row,
                admin,
                include_owner_student_id=True,
            )
            for row in rows
        ],
        page=page,
        page_size=page_size,
        total=total,
        has_next=page * page_size < total,
    )


def get_recruitment(db: Session, recruitment_id: int) -> TeamRecruitment | None:
    recruitment = db.get(TeamRecruitment, recruitment_id)
    if (
        recruitment is not None
        and recruitment.status == "open"
        and _deadline_utc(recruitment) <= datetime.now(timezone.utc)
    ):
        recruitment.status = "closed"
        db.commit()
        db.refresh(recruitment)
    return recruitment


def _deadline_utc(recruitment: TeamRecruitment) -> datetime:
    deadline = recruitment.recruitment_deadline
    return deadline if deadline.tzinfo else deadline.replace(tzinfo=timezone.utc)


def _close_expired_recruitments(db: Session) -> None:
    now = datetime.now(timezone.utc)
    result = db.execute(
        update(TeamRecruitment)
        .where(
            TeamRecruitment.status == "open",
            TeamRecruitment.recruitment_deadline <= now,
        )
        .values(status="closed")
    )
    if result.rowcount:
        db.commit()


def create_recruitment(
    db: Session,
    owner: User,
    body: TeamRecruitmentCreate,
) -> TeamRecruitment:
    competition = db.get(Competition, body.competition_id)
    if (
        competition is None
        or competition.visibility_status != "published"
        or competition.event_type != "competition"
    ):
        raise ValueError("INVALID_COMPETITION")
    deadline = body.recruitment_deadline
    if deadline.tzinfo is None:
        deadline = deadline.replace(tzinfo=timezone.utc)
    if deadline <= datetime.now(timezone.utc):
        raise ValueError("DEADLINE_PASSED")
    roles = _normalized_roles(body.roles or [])
    contacts = [item.model_dump() for item in (body.contacts or [])]
    if not contacts:
        contacts = [{"type": body.contact_type, "value": body.contact_value.strip()}]
    expected = sum(int(role["required_count"]) for role in roles)
    if expected + body.existing_members > 20:
        raise ValueError("TEAM_SIZE_TOO_LARGE")
    if body.team_id is not None:
        team = db.get(Team, body.team_id, with_for_update=True)
        if team is None:
            raise LookupError("TEAM_NOT_FOUND")
        if team.owner_id != owner.id:
            raise PermissionError("OWNER_REQUIRED")
        if team.competition_id != competition.id:
            raise ValueError("TEAM_COMPETITION_MISMATCH")
        if db.scalar(
            select(TeamRecruitment).where(TeamRecruitment.team_id == team.id)
        ) is not None:
            raise ValueError("TEAM_ALREADY_HAS_RECRUITMENT")
    else:
        team = Team(
            owner_id=owner.id,
            competition_id=competition.id,
            name=body.team_name.strip(),
            declaration="",
            contacts=[],
        )
        db.add(team)
        db.flush()
    recruitment = TeamRecruitment(
        owner_id=owner.id,
        competition_id=competition.id,
        team_id=team.id,
        team_name=team.name,
        contact_type=str(contacts[0]["type"]),
        contact_value=str(contacts[0]["value"]),
        contacts=contacts,
        team_size=expected + body.existing_members,
        expected_recruits=expected,
        existing_members=body.existing_members,
        self_intro=body.self_intro.strip(),
        roles=roles,
        recruitment_deadline=deadline,
        missing_roles=[str(role["name"]) for role in roles],
        commitment_hours=body.commitment_hours,
        collaboration_mode=body.collaboration_mode,
        status="draft" if body.save_as_draft else "open",
    )
    db.add(recruitment)
    db.commit()
    db.refresh(recruitment)
    return recruitment


def update_recruitment(
    db: Session,
    recruitment: TeamRecruitment,
    body: TeamRecruitmentUpdate,
) -> TeamRecruitment:
    fields = body.model_fields_set
    if "competition_id" in fields and body.competition_id is not None:
        competition = db.get(Competition, body.competition_id)
        if (
            competition is None
            or competition.visibility_status != "published"
            or competition.event_type != "competition"
        ):
            raise ValueError("INVALID_COMPETITION")
        recruitment.competition_id = competition.id
        team = db.get(Team, recruitment.team_id)
        if team is not None:
            team.competition_id = competition.id
    if "team_name" in fields and body.team_name is not None:
        recruitment.team_name = body.team_name.strip()
        team = db.get(Team, recruitment.team_id)
        if team is not None:
            team.name = recruitment.team_name
    if "contact_type" in fields and body.contact_type is not None:
        recruitment.contact_type = body.contact_type
    if "contact_value" in fields and body.contact_value is not None:
        recruitment.contact_value = body.contact_value.strip()
    if "contacts" in fields and body.contacts is not None:
        contacts = [item.model_dump() for item in body.contacts]
        recruitment.contacts = contacts
        recruitment.contact_type = str(contacts[0]["type"])
        recruitment.contact_value = str(contacts[0]["value"])
    elif "contact_type" in fields or "contact_value" in fields:
        recruitment.contacts = [
            {"type": recruitment.contact_type, "value": recruitment.contact_value}
        ]
    if "self_intro" in fields and body.self_intro is not None:
        recruitment.self_intro = body.self_intro.strip()
    if "recruitment_deadline" in fields and body.recruitment_deadline is not None:
        deadline = body.recruitment_deadline
        if deadline.tzinfo is None:
            deadline = deadline.replace(tzinfo=timezone.utc)
        if deadline <= datetime.now(timezone.utc):
            raise ValueError("DEADLINE_PASSED")
        recruitment.recruitment_deadline = deadline
    if "commitment_hours" in fields:
        recruitment.commitment_hours = body.commitment_hours
    if "collaboration_mode" in fields:
        recruitment.collaboration_mode = body.collaboration_mode
    if "roles" in fields and body.roles is not None:
        active_role_keys = set(
            db.scalars(
                select(TeamResponse.role_key).where(
                    TeamResponse.recruitment_id == recruitment.id,
                    TeamResponse.status.in_(("pending", "accepted")),
                    TeamResponse.role_key.is_not(None),
                )
            ).all()
        )
        roles = _normalized_roles(body.roles, existing=recruitment.roles or [])
        next_keys = {str(role["key"]) for role in roles}
        if active_role_keys - next_keys:
            raise ValueError("ROLE_HAS_RESPONSES")
        for role in roles:
            accepted = _role_accepted_count(db, recruitment.id, str(role["key"]))
            if accepted > int(role["required_count"]):
                raise ValueError("TEAM_SIZE_TOO_SMALL")
        recruitment.roles = roles
        recruitment.missing_roles = [str(role["name"]) for role in roles]
    if "existing_members" in fields and body.existing_members is not None:
        recruitment.existing_members = body.existing_members
    expected = sum(int(role.get("required_count", 1)) for role in recruitment.roles or [])
    if expected < 1 or expected + recruitment.existing_members > 20:
        raise ValueError("TEAM_SIZE_TOO_LARGE")
    accepted, _ = _counts(db, recruitment.id)
    recruitment.expected_recruits = expected
    recruitment.team_size = expected + recruitment.existing_members
    if body.save_as_draft is True:
        recruitment.status = "draft"
    elif body.save_as_draft is False:
        recruitment.status = "full" if accepted >= expected else "open"
    elif recruitment.status != "draft":
        recruitment.status = "full" if accepted >= expected else "open"
    db.commit()
    db.refresh(recruitment)
    return recruitment


def create_response(
    db: Session,
    recruitment: TeamRecruitment,
    applicant: User,
    body: TeamResponseCreate,
) -> TeamResponse:
    locked = db.get(TeamRecruitment, recruitment.id, with_for_update=True)
    if locked is None:
        raise LookupError("NOT_FOUND")
    if locked.owner_id == applicant.id:
        raise ValueError("OWN_RECRUITMENT")
    if locked.recruitment_deadline <= datetime.now(timezone.utc):
        raise ValueError("RECRUITMENT_CLOSED")
    accepted, _ = _counts(db, locked.id)
    expected = _expected_recruits(locked)
    if locked.status == "draft":
        raise ValueError("RECRUITMENT_DRAFT")
    if locked.status != "open" or accepted >= expected:
        if locked.status == "open":
            locked.status = "full"
            db.commit()
        raise ValueError("TEAM_FULL")
    role = next(
        (item for item in locked.roles or [] if str(item.get("key")) == body.role_key),
        None,
    )
    if role is None:
        raise ValueError("INVALID_ROLE")
    role_required = max(1, int(role.get("required_count", 1)))
    if _role_accepted_count(db, locked.id, body.role_key) >= role_required:
        raise ValueError("ROLE_FULL")

    if body.resume_id is not None:
        resume = db.get(PlayerResume, body.resume_id, with_for_update=True)
        if resume is None:
            raise ValueError("RESUME_NOT_FOUND")
        if resume.owner_id != applicant.id:
            raise ValueError("RESUME_OWNER_REQUIRED")
        if resume.competition_id != locked.competition_id:
            raise ValueError("RESUME_COMPETITION_MISMATCH")
        if resume.status not in ("open", "draft"):
            raise ValueError("RESUME_CLOSED")
    else:
        payload = body.resume
        if payload is None:
            raise ValueError("RESUME_REQUIRED")
        resume = PlayerResume(
            owner_id=applicant.id,
            competition_id=locked.competition_id,
            personal_info=payload.personal_info.strip(),
            contact_type=payload.contact_type,
            contact_value=payload.contact_value.strip(),
            self_intro=payload.self_intro.strip(),
            available_time=payload.available_time.strip(),
            skills=[item.strip() for item in payload.skills if item.strip()],
            contacts=[
                item.model_dump()
                for item in (payload.contacts or [])
            ] or [{"type": payload.contact_type, "value": payload.contact_value.strip()}],
            status="open" if body.publish_resume else "draft",
        )
        db.add(resume)
        db.flush()

    snapshot = _resume_snapshot(resume)
    existing = db.scalar(
        select(TeamResponse)
        .where(
            TeamResponse.recruitment_id == locked.id,
            TeamResponse.applicant_id == applicant.id,
        )
        .with_for_update()
    )
    if existing is not None:
        if existing.status != "withdrawn":
            raise ValueError("ALREADY_RESPONDED")
        existing.resume_id = resume.id
        existing.resume_snapshot = snapshot
        existing.personal_info = resume.personal_info
        existing.contact_type = resume.contact_type
        existing.contact_value = resume.contact_value
        existing.role_key = body.role_key
        existing.status = "pending"
        try:
            db.commit()
        except IntegrityError:
            db.rollback()
            raise ValueError("ALREADY_RESPONDED") from None
        db.refresh(existing)
        return existing
    response = TeamResponse(
        recruitment_id=locked.id,
        applicant_id=applicant.id,
        resume_id=resume.id,
        resume_snapshot=snapshot,
        personal_info=resume.personal_info,
        contact_type=resume.contact_type,
        contact_value=resume.contact_value,
        role_key=body.role_key,
        status="pending",
    )
    db.add(response)
    try:
        db.commit()
    except IntegrityError:
        db.rollback()
        raise ValueError("ALREADY_RESPONDED") from None
    db.refresh(response)
    return response


def update_my_response(
    db: Session,
    recruitment: TeamRecruitment,
    applicant: User,
    body: TeamResponseCreate,
) -> TeamResponse:
    locked = db.get(TeamRecruitment, recruitment.id, with_for_update=True)
    if locked is None:
        raise LookupError("NOT_FOUND")
    if locked.status == "draft":
        raise ValueError("RECRUITMENT_DRAFT")
    if locked.recruitment_deadline <= datetime.now(timezone.utc):
        raise ValueError("RECRUITMENT_CLOSED")
    role = next(
        (item for item in locked.roles or [] if str(item.get("key")) == body.role_key),
        None,
    )
    if role is None:
        raise ValueError("INVALID_ROLE")
    accepted = _role_accepted_count(db, locked.id, body.role_key)
    if accepted >= max(1, int(role.get("required_count", 1))):
        raise ValueError("ROLE_FULL")
    response = db.scalar(
        select(TeamResponse)
        .where(
            TeamResponse.recruitment_id == locked.id,
            TeamResponse.applicant_id == applicant.id,
        )
        .with_for_update()
    )
    if response is None:
        raise LookupError("RESPONSE_NOT_FOUND")
    if response.status != "pending":
        raise ValueError("RESPONSE_NOT_PENDING")

    if body.resume_id is not None:
        resume = db.get(PlayerResume, body.resume_id, with_for_update=True)
        if resume is None:
            raise ValueError("RESUME_NOT_FOUND")
        if resume.owner_id != applicant.id:
            raise ValueError("RESUME_OWNER_REQUIRED")
        if resume.competition_id != locked.competition_id:
            raise ValueError("RESUME_COMPETITION_MISMATCH")
        if resume.status not in ("open", "draft"):
            raise ValueError("RESUME_CLOSED")
    else:
        payload = body.resume
        if payload is None:
            raise ValueError("RESUME_REQUIRED")
        resume = (
            db.get(PlayerResume, response.resume_id, with_for_update=True)
            if response.resume_id is not None
            else None
        )
        if (
            resume is not None
            and resume.owner_id == applicant.id
            and resume.status == "draft"
            and resume.competition_id == locked.competition_id
        ):
            resume.personal_info = payload.personal_info.strip()
            resume.contact_type = payload.contact_type
            resume.contact_value = payload.contact_value.strip()
            resume.contacts = (
                [item.model_dump() for item in payload.contacts]
                if payload.contacts
                else [{"type": payload.contact_type, "value": payload.contact_value.strip()}]
            )
            resume.self_intro = payload.self_intro.strip()
            resume.available_time = payload.available_time.strip()
            resume.skills = [item.strip() for item in payload.skills if item.strip()]
            if body.publish_resume:
                resume.status = "open"
        else:
            resume = PlayerResume(
                owner_id=applicant.id,
                competition_id=locked.competition_id,
                personal_info=payload.personal_info.strip(),
                contact_type=payload.contact_type,
                contact_value=payload.contact_value.strip(),
                self_intro=payload.self_intro.strip(),
                available_time=payload.available_time.strip(),
                skills=[item.strip() for item in payload.skills if item.strip()],
                status="open" if body.publish_resume else "draft",
            )
            db.add(resume)
            db.flush()

    response.resume_id = resume.id
    response.resume_snapshot = _resume_snapshot(resume)
    response.personal_info = resume.personal_info
    response.contact_type = resume.contact_type
    response.contact_value = resume.contact_value
    response.role_key = body.role_key
    db.commit()
    db.refresh(response)
    return response


def list_responses(
    db: Session,
    recruitment: TeamRecruitment,
    owner: User,
) -> TeamResponseList:
    if recruitment.owner_id != owner.id:
        raise PermissionError("OWNER_REQUIRED")
    rows = db.scalars(
        select(TeamResponse)
        .where(TeamResponse.recruitment_id == recruitment.id)
        .order_by(TeamResponse.created_at.desc(), TeamResponse.id.desc())
    ).all()
    items = []
    for row in rows:
        applicant = db.get(User, row.applicant_id)
        if applicant is None:
            continue
        items.append(
            TeamResponseOut(
                id=row.id,
                recruitment_id=row.recruitment_id,
                applicant=_user_out(applicant, include_student_id=True),
                role_key=row.role_key,
                role_name=(
                    _role_name(recruitment, row.role_key)
                    if row.role_key
                    else None
                ),
                resume_id=row.resume_id,
                resume=(
                    TeamApplicationResume.model_validate(row.resume_snapshot)
                    if row.resume_snapshot
                    else None
                ),
                personal_info=row.personal_info,
                contact_type=row.contact_type,
                contact_value=row.contact_value,
                status=row.status,
                created_at=row.created_at,
                updated_at=row.updated_at,
            )
        )
    return TeamResponseList(items=items, total=len(items))


def list_incoming_applications(
    db: Session,
    owner: User,
) -> IncomingTeamApplicationList:
    rows = db.execute(
        select(TeamResponse, TeamRecruitment, Competition)
        .join(TeamRecruitment, TeamRecruitment.id == TeamResponse.recruitment_id)
        .join(Competition, Competition.id == TeamRecruitment.competition_id)
        .where(
            TeamRecruitment.owner_id == owner.id,
            TeamResponse.status.in_(("pending", "accepted", "rejected")),
        )
        .order_by(
            case((TeamResponse.status == "pending", 0), else_=1),
            TeamResponse.updated_at.desc(),
            TeamResponse.id.desc(),
        )
    ).all()
    items = []
    for response, team, competition in rows:
        applicant = db.get(User, response.applicant_id)
        if applicant is None:
            continue
        items.append(
            IncomingTeamApplicationOut(
                id=response.id,
                recruitment_id=response.recruitment_id,
                team_name=team.team_name,
                competition_title=competition.title,
                applicant=_user_out(applicant, include_student_id=True),
                role_key=response.role_key,
                role_name=(
                    _role_name(team, response.role_key)
                    if response.role_key
                    else None
                ),
                resume_id=response.resume_id,
                resume=(
                    TeamApplicationResume.model_validate(response.resume_snapshot)
                    if response.resume_snapshot
                    else None
                ),
                personal_info=response.personal_info,
                contact_type=response.contact_type,
                contact_value=response.contact_value,
                status=response.status,
                created_at=response.created_at,
                updated_at=response.updated_at,
            )
        )
    return IncomingTeamApplicationList(items=items, total=len(items))


def accept_response(
    db: Session,
    recruitment_id: int,
    response_id: int,
    owner: User,
) -> TeamRecruitment:
    recruitment = db.get(TeamRecruitment, recruitment_id, with_for_update=True)
    if recruitment is None:
        raise LookupError("NOT_FOUND")
    if recruitment.owner_id != owner.id:
        raise PermissionError("OWNER_REQUIRED")
    response = db.get(TeamResponse, response_id, with_for_update=True)
    if response is None or response.recruitment_id != recruitment.id:
        raise LookupError("RESPONSE_NOT_FOUND")
    if response.status == "accepted":
        return recruitment
    if response.status != "pending":
        raise ValueError("RESPONSE_NOT_PENDING")
    if recruitment.recruitment_deadline <= datetime.now(timezone.utc):
        raise ValueError("RECRUITMENT_CLOSED")
    role_key = response.role_key
    if role_key is None:
        role_key = next(
            (
                str(role.get("key"))
                for role in recruitment.roles or []
                if _role_accepted_count(db, recruitment.id, str(role.get("key")))
                < max(1, int(role.get("required_count", 1)))
            ),
            None,
        )
        if role_key is None:
            raise ValueError("TEAM_FULL")
        response.role_key = role_key
    role = next(
        (item for item in recruitment.roles or [] if str(item.get("key")) == role_key),
        None,
    )
    if role is None:
        raise ValueError("INVALID_ROLE")
    if _role_accepted_count(db, recruitment.id, role_key) >= max(
        1, int(role.get("required_count", 1))
    ):
        raise ValueError("ROLE_FULL")
    accepted, _ = _counts(db, recruitment.id)
    expected = _expected_recruits(recruitment)
    if recruitment.status != "open" or accepted >= expected:
        recruitment.status = "full"
        db.commit()
        raise ValueError("TEAM_FULL")
    response.status = "accepted"
    membership = db.scalar(
        select(TeamMembership).where(
            TeamMembership.team_id == recruitment.team_id,
            TeamMembership.user_id == response.applicant_id,
        )
    )
    if membership is None:
        db.add(
            TeamMembership(
                team_id=recruitment.team_id,
                recruitment_id=recruitment.id,
                user_id=response.applicant_id,
                role_key=role_key,
                role_name=str(role.get("name", "成员")),
            )
        )
    if accepted + 1 >= expected:
        recruitment.status = "full"
    db.commit()
    db.refresh(recruitment)
    return recruitment


def reject_response(
    db: Session,
    recruitment_id: int,
    response_id: int,
    owner: User,
) -> None:
    recruitment = db.get(TeamRecruitment, recruitment_id)
    if recruitment is None:
        raise LookupError("NOT_FOUND")
    if recruitment.owner_id != owner.id:
        raise PermissionError("OWNER_REQUIRED")
    response = db.get(TeamResponse, response_id, with_for_update=True)
    if response is None or response.recruitment_id != recruitment.id:
        raise LookupError("RESPONSE_NOT_FOUND")
    if response.status != "pending":
        raise ValueError("RESPONSE_NOT_PENDING")
    response.status = "rejected"
    db.commit()


def remove_team_member(
    db: Session,
    recruitment_id: int,
    member_user_id: int,
    owner: User,
) -> TeamRecruitment:
    recruitment = db.get(TeamRecruitment, recruitment_id, with_for_update=True)
    if recruitment is None:
        raise LookupError("NOT_FOUND")
    if recruitment.owner_id != owner.id:
        raise PermissionError("OWNER_REQUIRED")
    if member_user_id == recruitment.owner_id:
        raise ValueError("CANNOT_REMOVE_OWNER")
    membership = db.scalar(
        select(TeamMembership)
        .where(
            TeamMembership.team_id == recruitment.team_id,
            TeamMembership.user_id == member_user_id,
        )
        .with_for_update()
    )
    if membership is None:
        return recruitment
    db.delete(membership)
    response = db.scalar(
        select(TeamResponse).where(
            TeamResponse.recruitment_id == recruitment.id,
            TeamResponse.applicant_id == member_user_id,
            TeamResponse.status == "accepted",
        )
    )
    if response is not None:
        db.delete(response)
    if recruitment.status == "full":
        deadline = recruitment.recruitment_deadline
        if deadline.tzinfo is None:
            deadline = deadline.replace(tzinfo=timezone.utc)
        recruitment.status = (
            "closed" if deadline <= datetime.now(timezone.utc) else "open"
        )
    db.commit()
    db.refresh(recruitment)
    return recruitment


def withdraw_response(db: Session, response_id: int, applicant: User) -> None:
    response = db.get(TeamResponse, response_id, with_for_update=True)
    if response is None:
        raise LookupError("NOT_FOUND")
    if response.applicant_id != applicant.id:
        raise PermissionError("APPLICANT_REQUIRED")
    if response.status != "pending":
        raise ValueError("RESPONSE_NOT_PENDING")
    response.status = "withdrawn"
    db.commit()


def delete_recruitment(
    db: Session,
    recruitment: TeamRecruitment,
    owner: User,
) -> None:
    if recruitment.owner_id != owner.id:
        raise PermissionError("OWNER_REQUIRED")
    db.delete(recruitment)
    db.commit()
