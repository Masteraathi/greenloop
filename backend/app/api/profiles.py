"""Consumer profiles (own profile, edit, setup, public profile with visibility enforcement)."""

from __future__ import annotations

from typing import Annotated, Literal

from fastapi import APIRouter, Depends, HTTPException, status
from pydantic import BaseModel, Field
from sqlalchemy import func, select
from sqlalchemy.orm import Session

from app.db.models import Event, Follow, Post, Profile, User
from app.db.session import get_db
from app.domain.rules import can_view_profile, has_verified_badge
from app.services.content_filter import check_content_filter

from .deps import require_consumer

router = APIRouter(prefix="/profiles", tags=["profiles"])


class ProfileUpsertRequest(BaseModel):
    handle: str = Field(..., min_length=2, max_length=40, pattern=r"^[a-zA-Z0-9_]+$")
    display_name: str = Field(..., min_length=1, max_length=80)
    bio: str = Field(default="", max_length=280)
    visibility: Literal["private", "followers", "public"] = "private"


def _profile_stats(db: Session, user_id: str) -> dict:
    verified_co2e = db.scalar(
        select(func.coalesce(func.sum(Event.co2e_kg), 0.0)).where(
            Event.user_id == user_id,
            Event.status == "verified",
        )
    ) or 0.0
    verified_actions = db.scalar(
        select(func.count(Event.id)).where(
            Event.user_id == user_id,
            Event.status == "verified",
        )
    ) or 0
    followers_count = db.scalar(
        select(func.count(Follow.id)).where(Follow.followee_id == user_id)
    ) or 0
    following_count = db.scalar(
        select(func.count(Follow.id)).where(Follow.follower_id == user_id)
    ) or 0
    return {
        "verified_co2e_kg": round(float(verified_co2e), 3),
        "verified_actions_count": int(verified_actions),
        "verified_badge": has_verified_badge(db, user_id),
        "followers_count": int(followers_count),
        "following_count": int(following_count),
    }


@router.get("/me")
def get_my_profile(
    user: Annotated[User, Depends(require_consumer)],
    db: Annotated[Session, Depends(get_db)],
) -> dict:
    profile = db.get(Profile, user.id)
    if not profile:
        raise HTTPException(status_code=status.HTTP_404_NOT_FOUND, detail="Profile not set up yet")
    stats = _profile_stats(db, user.id)
    return {
        "user_id": profile.user_id,
        "handle": profile.handle,
        "display_name": profile.display_name,
        "bio": profile.bio,
        "photo_url": profile.photo_url,
        "visibility": profile.visibility,
        **stats,
    }


@router.put("/me")
def upsert_my_profile(
    payload: ProfileUpsertRequest,
    user: Annotated[User, Depends(require_consumer)],
    db: Annotated[Session, Depends(get_db)],
) -> dict:
    handle_clean = payload.handle.strip().lower()
    if check_content_filter(handle_clean):
        raise HTTPException(status_code=status.HTTP_400_BAD_REQUEST, detail="Handle contains disallowed terms")

    existing_handle = db.scalar(select(Profile).where(Profile.handle == handle_clean))
    if existing_handle and existing_handle.user_id != user.id:
        raise HTTPException(status_code=status.HTTP_409_CONFLICT, detail="Handle already taken")

    profile = db.get(Profile, user.id)
    if not profile:
        profile = Profile(
            user_id=user.id,
            handle=handle_clean,
            display_name=payload.display_name.strip(),
            bio=payload.bio.strip(),
            visibility=payload.visibility,
        )
        db.add(profile)
    else:
        profile.handle = handle_clean
        profile.display_name = payload.display_name.strip()
        profile.bio = payload.bio.strip()
        profile.visibility = payload.visibility
    db.commit()
    db.refresh(profile)
    return {
        "user_id": profile.user_id,
        "handle": profile.handle,
        "display_name": profile.display_name,
        "bio": profile.bio,
        "visibility": profile.visibility,
        **_profile_stats(db, user.id),
    }


@router.get("/{target_user_id}")
def get_public_profile(
    target_user_id: str,
    viewer: Annotated[User, Depends(require_consumer)],
    db: Annotated[Session, Depends(get_db)],
) -> dict:
    """Backend enforces profile visibility & blocks; never exposes email/phone/location."""
    target = db.get(Profile, target_user_id)
    if not target:
        raise HTTPException(status_code=status.HTTP_404_NOT_FOUND, detail="Profile not found")
    if not can_view_profile(db, viewer.id, target):
        raise HTTPException(status_code=status.HTTP_403_FORBIDDEN, detail="This profile is private")

    is_following = (
        db.scalar(
            select(Follow.id).where(
                Follow.follower_id == viewer.id,
                Follow.followee_id == target.user_id,
            )
        )
        is not None
    )
    posts = db.scalars(
        select(Post)
        .where(Post.author_id == target.user_id, Post.status == "published")
        .order_by(Post.created_at.desc())
        .limit(20)
    ).all()
    return {
        "user_id": target.user_id,
        "handle": target.handle,
        "display_name": target.display_name,
        "bio": target.bio,
        "photo_url": target.photo_url,
        "visibility": target.visibility,
        "is_following": is_following,
        **_profile_stats(db, target.user_id),
        "posts": [
            {
                "id": p.id,
                "text": p.text,
                "event_id": p.event_id,
                "is_edited": p.is_edited,
                "created_at": p.created_at.isoformat(),
            }
            for p in posts
        ],
    }
