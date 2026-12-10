"""Follow graph routes with daily 500-follow anti-spam limit and block checks."""

from __future__ import annotations

from typing import Annotated

from fastapi import APIRouter, Depends, HTTPException, status
from sqlalchemy import delete, select
from sqlalchemy.orm import Session

from app.core.rate_limit import follow_rate_limiter
from app.db.models import Follow, Profile, User
from app.db.session import get_db
from app.domain.rules import is_blocked
from app.services.notifications import notify_user

from .deps import require_consumer

router = APIRouter(prefix="/follows", tags=["follows"])


@router.post("/{target_user_id}", status_code=status.HTTP_201_CREATED)
def follow_user(
    target_user_id: str,
    user: Annotated[User, Depends(require_consumer)],
    db: Annotated[Session, Depends(get_db)],
) -> dict:
    if target_user_id == user.id:
        raise HTTPException(status_code=status.HTTP_400_BAD_REQUEST, detail="Cannot follow yourself")
    if is_blocked(db, user.id, target_user_id):
        raise HTTPException(status_code=status.HTTP_403_FORBIDDEN, detail="Follow not permitted due to block")
    if not db.get(Profile, target_user_id):
        raise HTTPException(status_code=status.HTTP_404_NOT_FOUND, detail="Target profile not found")
    if not follow_rate_limiter.allow(user.id):
        raise HTTPException(
            status_code=status.HTTP_429_TOO_MANY_REQUESTS,
            detail="Daily follow limit (500/day) exceeded",
        )
    existing = db.scalar(
        select(Follow).where(Follow.follower_id == user.id, Follow.followee_id == target_user_id)
    )
    if not existing:
        db.add(Follow(follower_id=user.id, followee_id=target_user_id))
        my_profile = db.get(Profile, user.id)
        name = my_profile.display_name if my_profile else "Someone"
        notify_user(db, target_user_id, "New follower", f"{name} started following you.", "social")
        db.commit()
    return {"following": True, "target_user_id": target_user_id}


@router.delete("/{target_user_id}")
def unfollow_user(
    target_user_id: str,
    user: Annotated[User, Depends(require_consumer)],
    db: Annotated[Session, Depends(get_db)],
) -> dict:
    db.execute(
        delete(Follow).where(Follow.follower_id == user.id, Follow.followee_id == target_user_id)
    )
    db.commit()
    return {"following": False, "target_user_id": target_user_id}


@router.get("/connections")
def list_connections(
    user: Annotated[User, Depends(require_consumer)],
    db: Annotated[Session, Depends(get_db)],
) -> dict:
    follower_ids = db.scalars(select(Follow.follower_id).where(Follow.followee_id == user.id)).all()
    following_ids = db.scalars(select(Follow.followee_id).where(Follow.follower_id == user.id)).all()

    def _hydrate(uids: list[str]) -> list[dict]:
        out = []
        for uid in uids:
            if is_blocked(db, user.id, uid):
                continue
            p = db.get(Profile, uid)
            if p:
                out.append(
                    {
                        "user_id": p.user_id,
                        "handle": p.handle,
                        "display_name": p.display_name,
                        "visibility": p.visibility,
                    }
                )
        return out

    return {
        "followers": _hydrate(list(follower_ids)),
        "following": _hydrate(list(following_ids)),
    }
