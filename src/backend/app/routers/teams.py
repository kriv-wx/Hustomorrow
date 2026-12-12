from typing import Literal

from fastapi import APIRouter, Depends, Query, Response
from sqlalchemy.orm import Session

from app.core.database import get_db
from app.deps import error, get_current_user, require_email_account
from app.models import User
from app.schemas.common import Page
from app.schemas.team import (
    IncomingTeamApplicationList,
    TeamRecruitmentCreate,
    TeamRecruitmentOut,
    TeamRecruitmentUpdate,
    TeamResponseCreate,
    TeamResponseList,
)
from app.services.team import (
    accept_response,
    create_recruitment,
    create_response,
    delete_recruitment,
    get_recruitment,
    list_recruitments,
    list_incoming_applications,
    list_responses,
    recruitment_out,
    reject_response,
    remove_team_member,
    update_my_response,
    update_recruitment,
    withdraw_response,
)


router = APIRouter(prefix="/team-recruitments", tags=["team-recruitments"])


@router.get("", response_model=Page[TeamRecruitmentOut])
def team_recruitments(
    page: int = Query(1, ge=1),
    page_size: int = Query(20, ge=1, le=50),
    competition_id: int | None = None,
    status: Literal["draft", "open", "full", "closed"] | None = None,
    q: str | None = None,
    user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
) -> Page[TeamRecruitmentOut]:
    return list_recruitments(
        db,
        user,
        page=page,
        page_size=page_size,
        query=q,
        competition_id=competition_id,
        status=status,
    )


@router.post("", response_model=TeamRecruitmentOut, status_code=201)
def create_team_recruitment(
    body: TeamRecruitmentCreate,
    user: User = Depends(require_email_account),
    db: Session = Depends(get_db),
) -> TeamRecruitmentOut:
    try:
        recruitment = create_recruitment(db, user, body)
    except LookupError:
        raise error(404, "TEAM_NOT_FOUND", "队伍不存在") from None
    except PermissionError:
        raise error(403, "OWNER_REQUIRED", "只能为自己的队伍发布招募") from None
    except ValueError as exc:
        code = str(exc)
        messages = {
            "INVALID_COMPETITION": "只能选择已发布的赛事",
            "DEADLINE_PASSED": "招募截止时间必须晚于当前时间",
            "INVALID_ROLE": "岗位名称不能为空且不能重复",
            "TEAM_SIZE_TOO_LARGE": "队伍总人数不能超过 20 人",
            "TEAM_COMPETITION_MISMATCH": "队伍与招募选择的赛事不一致",
            "TEAM_ALREADY_HAS_RECRUITMENT": "该队伍已经发布过招募",
        }
        raise error(
            422,
            code,
            messages.get(code, "组队信息不符合要求"),
        ) from None
    return recruitment_out(db, recruitment, user)


@router.get(
    "/incoming-applications",
    response_model=IncomingTeamApplicationList,
)
def incoming_team_applications(
    user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
) -> IncomingTeamApplicationList:
    return list_incoming_applications(db, user)


@router.get("/{recruitment_id}", response_model=TeamRecruitmentOut)
def team_recruitment_detail(
    recruitment_id: int,
    user: User = Depends(require_email_account),
    db: Session = Depends(get_db),
) -> TeamRecruitmentOut:
    recruitment = get_recruitment(db, recruitment_id)
    if recruitment is None or (
        recruitment.status == "draft" and recruitment.owner_id != user.id
    ):
        raise error(404, "NOT_FOUND", "组队邀请不存在")
    return recruitment_out(db, recruitment, user)


@router.patch("/{recruitment_id}", response_model=TeamRecruitmentOut)
def update_team_recruitment(
    recruitment_id: int,
    body: TeamRecruitmentUpdate,
    user: User = Depends(require_email_account),
    db: Session = Depends(get_db),
) -> TeamRecruitmentOut:
    if not body.model_fields_set:
        raise error(400, "EMPTY_UPDATE", "没有可更新的字段")
    recruitment = get_recruitment(db, recruitment_id)
    if recruitment is None:
        raise error(404, "NOT_FOUND", "组队邀请不存在")
    if recruitment.owner_id != user.id:
        raise error(403, "OWNER_REQUIRED", "只有发布者可以编辑")
    try:
        recruitment = update_recruitment(db, recruitment, body)
    except ValueError as exc:
        code = str(exc)
        if code == "INVALID_COMPETITION":
            raise error(422, "INVALID_COMPETITION", "只能选择已发布的赛事") from None
        if code == "DEADLINE_PASSED":
            raise error(422, "DEADLINE_PASSED", "招募截止时间必须晚于当前时间") from None
        if code == "ROLE_HAS_RESPONSES":
            raise error(409, "ROLE_HAS_RESPONSES", "已有回应的岗位不能删除") from None
        if code == "TEAM_SIZE_TOO_LARGE":
            raise error(422, "TEAM_SIZE_TOO_LARGE", "已有成员与预计招募总数不能超过 20 人") from None
        raise error(409, "TEAM_SIZE_TOO_SMALL", "预计招募人数不能少于已入队人数") from None
    return recruitment_out(db, recruitment, user)


@router.delete("/{recruitment_id}", status_code=204)
def delete_team_recruitment(
    recruitment_id: int,
    user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
) -> Response:
    recruitment = get_recruitment(db, recruitment_id)
    if recruitment is None:
        raise error(404, "NOT_FOUND", "组队邀请不存在")
    try:
        delete_recruitment(db, recruitment, user)
    except PermissionError:
        raise error(403, "OWNER_REQUIRED", "只有发布者可以删除") from None
    return Response(status_code=204)


@router.post("/{recruitment_id}/responses", response_model=TeamRecruitmentOut)
def respond_to_recruitment(
    recruitment_id: int,
    body: TeamResponseCreate,
    user: User = Depends(require_email_account),
    db: Session = Depends(get_db),
) -> TeamRecruitmentOut:
    recruitment = get_recruitment(db, recruitment_id)
    if recruitment is None:
        raise error(404, "NOT_FOUND", "组队邀请不存在")
    try:
        create_response(db, recruitment, user, body)
    except LookupError:
        raise error(404, "NOT_FOUND", "组队邀请不存在") from None
    except ValueError as exc:
        code = str(exc)
        messages = {
            "OWN_RECRUITMENT": (409, "不能回应自己的组队邀请"),
            "TEAM_FULL": (409, "队伍已满，无法继续回应"),
            "ROLE_FULL": (409, "该岗位已招满"),
            "RECRUITMENT_CLOSED": (409, "招募已截止"),
            "INVALID_ROLE": (422, "请选择有效岗位"),
            "ALREADY_RESPONDED": (409, "你已经回应过该组队邀请"),
            "RESUME_REQUIRED": (422, "申请时必须附上个人简历"),
            "RESUME_NOT_FOUND": (404, "选择的个人简历不存在"),
            "RESUME_OWNER_REQUIRED": (403, "只能使用自己发布的个人简历"),
            "RESUME_COMPETITION_MISMATCH": (409, "个人简历的意愿赛事与队伍不一致"),
            "RESUME_CLOSED": (409, "选择的个人简历已关闭"),
            "RECRUITMENT_DRAFT": (409, "该队伍仍是草稿，暂不能申请"),
        }
        status_code, message = messages.get(code, (409, "无法回应该组队邀请"))
        raise error(status_code, code, message) from None
    db.refresh(recruitment)
    return recruitment_out(db, recruitment, user)


@router.patch(
    "/{recruitment_id}/responses/mine",
    response_model=TeamRecruitmentOut,
)
def update_my_team_response(
    recruitment_id: int,
    body: TeamResponseCreate,
    user: User = Depends(require_email_account),
    db: Session = Depends(get_db),
) -> TeamRecruitmentOut:
    recruitment = get_recruitment(db, recruitment_id)
    if recruitment is None:
        raise error(404, "NOT_FOUND", "组队邀请不存在")
    if recruitment.owner_id != user.id and recruitment.status == "draft":
        raise error(404, "NOT_FOUND", "组队邀请不存在")
    try:
        update_my_response(db, recruitment, user, body)
    except LookupError as exc:
        code = str(exc)
        raise error(
            404,
            code,
            "回应不存在" if code == "RESPONSE_NOT_FOUND" else "组队邀请不存在",
        ) from None
    except ValueError as exc:
        code = str(exc)
        messages = {
            "RECRUITMENT_DRAFT": (409, "该队伍仍是草稿，暂不能编辑申请"),
            "RECRUITMENT_CLOSED": (409, "招募已截止"),
            "INVALID_ROLE": (422, "请选择有效岗位"),
            "ROLE_FULL": (409, "该岗位已招满"),
            "RESPONSE_NOT_PENDING": (409, "该申请已处理，不能再编辑"),
            "RESUME_REQUIRED": (422, "申请必须附上一份个人简历"),
            "RESUME_NOT_FOUND": (404, "选择的个人简历不存在"),
            "RESUME_OWNER_REQUIRED": (403, "只能使用自己发布的个人简历"),
            "RESUME_COMPETITION_MISMATCH": (409, "个人简历的赛事与队伍不一致"),
            "RESUME_CLOSED": (409, "选择的个人简历已关闭"),
        }
        status_code, message = messages.get(code, (409, "无法更新该申请"))
        raise error(status_code, code, message) from None
    db.refresh(recruitment)
    return recruitment_out(db, recruitment, user)


@router.get("/{recruitment_id}/responses", response_model=TeamResponseList)
def recruitment_responses(
    recruitment_id: int,
    user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
) -> TeamResponseList:
    recruitment = get_recruitment(db, recruitment_id)
    if recruitment is None:
        raise error(404, "NOT_FOUND", "组队邀请不存在")
    try:
        return list_responses(db, recruitment, user)
    except PermissionError:
        raise error(403, "OWNER_REQUIRED", "只有发布者可以查看回应列表") from None


@router.post("/{recruitment_id}/responses/{response_id}/accept", response_model=TeamRecruitmentOut)
def accept_team_response(
    recruitment_id: int,
    response_id: int,
    user: User = Depends(require_email_account),
    db: Session = Depends(get_db),
) -> TeamRecruitmentOut:
    try:
        recruitment = accept_response(db, recruitment_id, response_id, user)
    except LookupError as exc:
        code = str(exc)
        message = "回应不存在" if code == "RESPONSE_NOT_FOUND" else "组队邀请不存在"
        raise error(404, code, message) from None
    except PermissionError:
        raise error(403, "OWNER_REQUIRED", "只有发布者可以邀请成员") from None
    except ValueError as exc:
        code = str(exc)
        if code == "TEAM_FULL":
            raise error(409, "TEAM_FULL", "队伍已满，不能继续邀请") from None
        if code == "ROLE_FULL":
            raise error(409, "ROLE_FULL", "该岗位已招满") from None
        if code == "RECRUITMENT_CLOSED":
            raise error(409, "RECRUITMENT_CLOSED", "招募已截止") from None
        if code == "INVALID_ROLE":
            raise error(422, "INVALID_ROLE", "该岗位已不存在") from None
        raise error(409, "RESPONSE_NOT_PENDING", "该回应已处理") from None
    return recruitment_out(db, recruitment, user)


@router.post("/{recruitment_id}/responses/{response_id}/reject", status_code=204)
def reject_team_response(
    recruitment_id: int,
    response_id: int,
    user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
) -> Response:
    try:
        reject_response(db, recruitment_id, response_id, user)
    except LookupError as exc:
        raise error(404, str(exc), "回应或邀请不存在") from None
    except PermissionError:
        raise error(403, "OWNER_REQUIRED", "只有发布者可以处理回应") from None
    except ValueError:
        raise error(409, "RESPONSE_NOT_PENDING", "该回应已处理") from None
    return Response(status_code=204)


@router.delete("/responses/{response_id}", status_code=204)
def withdraw_team_response(
    response_id: int,
    user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
) -> Response:
    try:
        withdraw_response(db, response_id, user)
    except LookupError:
        raise error(404, "NOT_FOUND", "回应不存在") from None
    except PermissionError:
        raise error(403, "APPLICANT_REQUIRED", "不能撤回其他人的回应") from None
    except ValueError:
        raise error(409, "RESPONSE_NOT_PENDING", "该回应已处理") from None
    return Response(status_code=204)


@router.delete(
    "/{recruitment_id}/members/{member_user_id}",
    response_model=TeamRecruitmentOut,
)
def remove_member(
    recruitment_id: int,
    member_user_id: int,
    user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
) -> TeamRecruitmentOut:
    try:
        recruitment = remove_team_member(
            db,
            recruitment_id,
            member_user_id,
            user,
        )
    except LookupError:
        raise error(404, "NOT_FOUND", "队伍不存在") from None
    except PermissionError:
        raise error(403, "OWNER_REQUIRED", "只有队长可以移除队员") from None
    except ValueError:
        raise error(422, "CANNOT_REMOVE_OWNER", "不能移除队长") from None
    return recruitment_out(db, recruitment, user)
