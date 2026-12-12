from fastapi import APIRouter, Depends, Query
from sqlalchemy.orm import Session

from app.core.database import get_db
from app.deps import error, get_current_user, require_email_account
from app.models import ResumeInvitation, User
from app.schemas.common import Page
from app.schemas.resume import (
    PlayerResumeCreate,
    PlayerResumeOut,
    PlayerResumeUpdate,
    ResumeInvitationCreate,
    ResumeInvitationList,
    ResumeInvitationOut,
)
from app.services.resume import (
    accept_invitation,
    create_resume,
    delete_resume,
    get_resume,
    invite_resume,
    list_my_invitations,
    list_resumes,
    reject_invitation,
    resume_out,
    update_resume,
)


router = APIRouter(tags=["discovery"])


@router.get("/player-resumes", response_model=Page[PlayerResumeOut])
def player_resumes(
    page: int = Query(1, ge=1),
    page_size: int = Query(20, ge=1, le=50),
    competition_id: int | None = None,
    q: str | None = None,
    user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
) -> Page[PlayerResumeOut]:
    return list_resumes(
        db,
        user,
        page=page,
        page_size=page_size,
        query=q,
        competition_id=competition_id,
        mine=False,
    )


@router.get("/player-resumes/mine", response_model=Page[PlayerResumeOut])
def my_player_resumes(
    page: int = Query(1, ge=1),
    page_size: int = Query(20, ge=1, le=50),
    user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
) -> Page[PlayerResumeOut]:
    return list_resumes(
        db,
        user,
        page=page,
        page_size=page_size,
        query=None,
        competition_id=None,
        mine=True,
    )


@router.post("/player-resumes", response_model=PlayerResumeOut, status_code=201)
def create_player_resume(
    body: PlayerResumeCreate,
    user: User = Depends(require_email_account),
    db: Session = Depends(get_db),
) -> PlayerResumeOut:
    try:
        resume = create_resume(db, user, body)
    except ValueError:
        raise error(422, "INVALID_COMPETITION", "只能选择已发布的赛事") from None
    return resume_out(db, resume, user)


@router.get("/player-resumes/{resume_id}", response_model=PlayerResumeOut)
def player_resume_detail(
    resume_id: int,
    user: User = Depends(require_email_account),
    db: Session = Depends(get_db),
) -> PlayerResumeOut:
    resume = get_resume(db, resume_id)
    if resume is None or (resume.status == "draft" and resume.owner_id != user.id):
        raise error(404, "NOT_FOUND", "个人简历不存在")
    return resume_out(db, resume, user)


@router.patch("/player-resumes/{resume_id}", response_model=PlayerResumeOut)
def update_player_resume(
    resume_id: int,
    body: PlayerResumeUpdate,
    user: User = Depends(require_email_account),
    db: Session = Depends(get_db),
) -> PlayerResumeOut:
    if not body.model_fields_set:
        raise error(400, "EMPTY_UPDATE", "没有可更新的字段")
    resume = get_resume(db, resume_id)
    if resume is None:
        raise error(404, "NOT_FOUND", "个人简历不存在")
    if resume.owner_id != user.id:
        raise error(403, "OWNER_REQUIRED", "只能编辑自己的简历")
    try:
        resume = update_resume(db, resume, body)
    except ValueError:
        raise error(422, "INVALID_COMPETITION", "只能选择已发布的赛事") from None
    return resume_out(db, resume, user)


@router.delete("/player-resumes/{resume_id}", status_code=204)
def delete_player_resume(
    resume_id: int,
    user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    from fastapi import Response

    resume = get_resume(db, resume_id)
    if resume is None:
        raise error(404, "NOT_FOUND", "个人简历不存在")
    try:
        delete_resume(db, resume, user)
    except PermissionError:
        raise error(403, "OWNER_REQUIRED", "只能删除自己的简历") from None
    return Response(status_code=204)


@router.post(
    "/player-resumes/{resume_id}/invitations",
    response_model=ResumeInvitationOut,
    status_code=201,
)
def invite_player_resume(
    resume_id: int,
    body: ResumeInvitationCreate,
    user: User = Depends(require_email_account),
    db: Session = Depends(get_db),
) -> ResumeInvitationOut:
    resume = get_resume(db, resume_id)
    if resume is None:
        raise error(404, "NOT_FOUND", "个人简历不存在")
    try:
        invitation = invite_resume(db, resume, user, body)
    except LookupError:
        raise error(404, "TEAM_NOT_FOUND", "组队邀请不存在") from None
    except PermissionError:
        raise error(403, "OWNER_REQUIRED", "只能用自己的队伍发出邀请") from None
    except ValueError as exc:
        code = str(exc)
        messages = {
            "COMPETITION_MISMATCH": "简历意愿赛事与队伍赛事不一致",
            "RECRUITMENT_CLOSED": "该队伍招募已截止",
            "TEAM_FULL": "该队伍已满员",
            "ROLE_FULL": "该岗位已招满",
            "INVALID_ROLE": "请选择有效岗位",
            "RESUME_CLOSED": "该简历已关闭",
            "ALREADY_INVITED": "已经邀请过该简历",
        }
        raise error(409, code, messages.get(code, "暂时无法邀请")) from None
    return _invitation_from_service(db, invitation)


@router.get("/resume-invitations/mine", response_model=ResumeInvitationList)
def my_resume_invitations(
    user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
) -> ResumeInvitationList:
    return list_my_invitations(db, user)


@router.post(
    "/resume-invitations/{invitation_id}/accept",
    response_model=ResumeInvitationOut,
)
def accept_resume_invitation(
    invitation_id: int,
    user: User = Depends(require_email_account),
    db: Session = Depends(get_db),
) -> ResumeInvitationOut:
    invitation = db.get(ResumeInvitation, invitation_id)
    if invitation is None:
        raise error(404, "NOT_FOUND", "邀请不存在")
    try:
        invitation = accept_invitation(db, invitation, user)
    except PermissionError:
        raise error(403, "RESUME_OWNER_REQUIRED", "只能处理自己简历收到的邀请") from None
    except LookupError:
        raise error(404, "TEAM_NOT_FOUND", "队伍不存在") from None
    except ValueError as exc:
        code = str(exc)
        messages = {
            "INVITATION_NOT_PENDING": "该邀请已处理",
            "RECRUITMENT_CLOSED": "该队伍招募已截止",
            "TEAM_FULL": "该队伍已满员",
            "ROLE_FULL": "该岗位已招满",
            "INVALID_ROLE": "邀请岗位已不存在",
            "ALREADY_RESPONDED": "你已经申请或加入该队伍",
        }
        raise error(409, code, messages.get(code, "暂时无法接受邀请")) from None
    return _invitation_from_service(db, invitation)


@router.post("/resume-invitations/{invitation_id}/reject", status_code=204)
def reject_resume_invitation(
    invitation_id: int,
    user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    invitation = db.get(ResumeInvitation, invitation_id)
    if invitation is None:
        raise error(404, "NOT_FOUND", "邀请不存在")
    try:
        reject_invitation(db, invitation, user)
    except PermissionError:
        raise error(403, "RESUME_OWNER_REQUIRED", "只能处理自己简历收到的邀请") from None
    except ValueError:
        raise error(409, "INVITATION_NOT_PENDING", "该邀请已处理") from None


def _invitation_from_service(db: Session, invitation: ResumeInvitation) -> ResumeInvitationOut:
    from app.services.resume import _invitation_out

    return _invitation_out(db, invitation)
