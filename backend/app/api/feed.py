"""Pull-based paginated community feed ranked by verification rule (not likes)."""

from __future__ import annotations

from typing import Annotated

from fastapi import APIRouter, Depends, Query
from sqlalchemy import select
from sqlalchemy.orm import Session

from app.db.models import Event, Follow, Post, Profile, User
from app.db.session import get_db
from app.domain.rules import is_blocked

from .deps import require_consumer
from .posts import serialize_post

router = APIRouter(prefix="/feed", tags=["feed"])


@router.get("")
def get_feed(
    cursor: int = Query(default=0, ge=0),
    limit: int = Query(default=20, ge=1, le=50),
    verified_only: bool = Query(default=False),
    user: Annotated[User, Depends(require_consumer)] = ...,
    db: Annotated[Session, Depends(get_db)] = ...,
) -> dict:
    following_ids = set(
        db.scalars(select(Follow.followee_id).where(Follow.follower_id == user.id)).all()
    )
    following_ids.add(user.id)

    # Also include public profiles if user hasn't followed anyone yet?
    # Rule (Section 2.1 #16): "Posts from people you follow, verified posts first, then recent"
    candidate_posts = db.scalars(
        select(Post)
        .where(Post.status == "published", Post.author_id.in_(following_ids))
        .order_by(Post.created_at.desc())
    ).all()

    filtered = []
    for p in candidate_posts:
        if is_blocked(db, user.id, p.author_id):
            continue
        author_profile = db.get(Profile, p.author_id)
        if not author_profile:
            continue
        if p.author_id != user.id and author_profile.visibility == "private":
            continue
        ev = db.get(Event, p.event_id) if p.event_id else None
        is_verified = bool(ev and ev.status == "verified")
        if verified_only and not is_verified:
            continue
        filtered.append((is_verified, p))

    # Verified posts first; within each group, newest first (likes never affect rank)
    filtered.sort(key=lambda item: (0 if item[0] else 1, -item[1].created_at.timestamp()))
    page_items = [serialize_post(db, p, user.id) for _, p in filtered[cursor : cursor + limit]]
    next_cursor = cursor + limit if (cursor + limit) < len(filtered) else None
    return {
        "items": page_items,
        "next_cursor": next_cursor,
        "total": len(filtered),
    }
