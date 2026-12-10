"""Consumer reporting, blocking, and notifications routes."""

from __future__ import annotations

from typing import Annotated, Literal

from fastapi import APIRouter, Depends, HTTPException, status
from pydantic import BaseModel, Field
from sqlalchemy import delete, select
from sqlalchemy.orm import Session

from app.db.models import Block, Follow, Notification, Profile, Report, User
from app.db.session import get_db

from .deps import require_consumer

router = APIRouter(tags=["safety"])


class ReportRequest(BaseModel):
    target_type: Literal["post", "profile"]
    target_id: str
    reason: str = Field(..., min_length=3, max_length=500)


@router.post("/reports", status_code=status.HTTP_201_CREATED)
def submit_report(
    payload: ReportRequest,
    user: Annotated[User, Depends(require_consumer)],
    db: Annotated[Session, Depends(get_db)],
) -> dict:
    rep = Report(
        reporter_id=user.id,
        target_type=payload.target_type,
        target_id=payload.target_id,
        reason=payload.reason.strip(),
        status="open",
    )
    db.add(rep)
    db.commit()
    db.refresh(rep)
    return {"report_id": rep.id, "status": rep.status}


@router.post("/blocks/{target_user_id}", status_code=status.HTTP_201_CREATED)
def block_user(
    target_user_id: str,
    user: Annotated[User, Depends(require_consumer)],
    db: Annotated[Session, Depends(get_db)],
) -> dict:
    if target_user_id == user.id:
        raise HTTPException(status_code=status.HTTP_400_BAD_REQUEST, detail="Cannot block yourself")
    existing = db.scalar(
        select(Block).where(Block.blocker_id == user.id, Block.blocked_id == target_user_id)
    )
    if not existing:
        db.add(Block(blocker_id=user.id, blocked_id=target_user_id))
        # Remove follow relationships in both directions
        db.execute(
            delete(Follow).where(
                ((Follow.follower_id == user.id) & (Follow.followee_id == target_user_id))
                | ((Follow.follower_id == target_user_id) & (Follow.followee_id == user.id))
            )
        )
        db.commit()
    return {"blocked": True, "target_user_id": target_user_id}


@router.delete("/blocks/{target_user_id}")
def unblock_user(
    target_user_id: str,
    user: Annotated[User, Depends(require_consumer)],
    db: Annotated[Session, Depends(get_db)],
) -> dict:
    db.execute(delete(Block).where(Block.blocker_id == user.id, Block.blocked_id == target_user_id))
    db.commit()
    return {"blocked": False, "target_user_id": target_user_id}


@router.get("/blocks")
def list_blocked(
    user: Annotated[User, Depends(require_consumer)],
    db: Annotated[Session, Depends(get_db)],
) -> dict:
    rows = db.scalars(select(Block).where(Block.blocker_id == user.id)).all()
    items = []
    for b in rows:
        prof = db.get(Profile, b.blocked_id)
        items.append(
            {
                "user_id": b.blocked_id,
                "handle": prof.handle if prof else "user",
                "display_name": prof.display_name if prof else "User",
            }
        )
    return {"items": items}


@router.get("/notifications")
def list_notifications(
    user: Annotated[User, Depends(require_consumer)],
    db: Annotated[Session, Depends(get_db)],
) -> dict:
    rows = db.scalars(
        select(Notification)
        .where(Notification.user_id == user.id)
        .order_by(Notification.created_at.desc())
        .limit(50)
    ).all()
    return {
        "items": [
            {
                "id": n.id,
                "title": n.title,
                "body": n.body,
                "category": n.category,
                "is_read": n.is_read,
                "created_at": n.created_at.isoformat(),
            }
            for n in rows
        ]
    }


@router.post("/notifications/{notification_id}/read")
def mark_notification_read(
    notification_id: str,
    user: Annotated[User, Depends(require_consumer)],
    db: Annotated[Session, Depends(get_db)],
) -> dict:
    notif = db.get(Notification, notification_id)
    if not notif or notif.user_id != user.id:
        raise HTTPException(status_code=status.HTTP_404_NOT_FOUND, detail="Notification not found")
    notif.is_read = True
    db.commit()
    return {"is_read": True}
