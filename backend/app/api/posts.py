"""Community posts routes (create, edit with audit trail, delete, like, signed media)."""

from __future__ import annotations

from datetime import datetime, timezone
from typing import Annotated

from fastapi import APIRouter, Depends, File, Form, HTTPException, UploadFile, status
from pydantic import BaseModel
from sqlalchemy import delete, func, select
from sqlalchemy.orm import Session

from app.db.models import Event, Post, PostLike, PostMedia, Profile, User
from app.db.session import get_db
from app.domain.rules import is_blocked
from app.services.content_filter import check_content_filter
from app.services.hashing import sha256_bytes
from app.services.storage import storage

from .deps import require_consumer

router = APIRouter(prefix="/posts", tags=["posts"])


class EditPostRequest(BaseModel):
    text: str


def serialize_post(db: Session, post: Post, viewer_id: str) -> dict:
    author = db.get(Profile, post.author_id)
    linked_event = db.get(Event, post.event_id) if post.event_id else None
    is_verified_badge = bool(linked_event and linked_event.status == "verified")
    media_rows = db.scalars(select(PostMedia).where(PostMedia.post_id == post.id)).all()
    likes_count = db.scalar(select(func.count(PostLike.id)).where(PostLike.post_id == post.id)) or 0
    liked_by_me = (
        db.scalar(
            select(PostLike.id).where(PostLike.post_id == post.id, PostLike.user_id == viewer_id)
        )
        is not None
    )
    return {
        "id": post.id,
        "author_id": post.author_id,
        "author_handle": author.handle if author else "user",
        "author_name": author.display_name if author else "GreenLoop User",
        "text": post.text,
        "status": post.status,
        "is_edited": post.is_edited,
        "verified_badge": is_verified_badge,
        "linked_event": {
            "id": linked_event.id,
            "action_type": linked_event.action_type,
            "co2e_kg": linked_event.co2e_kg,
            "verification_tier": linked_event.verification_tier,
        }
        if is_verified_badge and linked_event
        else None,
        "media": [
            {
                "id": m.id,
                "signed_url": storage.build_signed_url(m.storage_key),
                "is_blurred": m.is_blurred,
            }
            for m in media_rows
        ],
        "likes_count": int(likes_count),
        "liked_by_me": liked_by_me,
        "created_at": post.created_at.isoformat(),
    }


@router.post("", status_code=status.HTTP_201_CREATED)
async def create_post(
    text: Annotated[str, Form(...)],
    event_id: Annotated[str | None, Form()] = None,
    is_blurred: Annotated[bool, Form()] = False,
    file: UploadFile | None = File(default=None),
    user: Annotated[User, Depends(require_consumer)] = ...,
    db: Annotated[Session, Depends(get_db)] = ...,
) -> dict:
    profile = db.get(Profile, user.id)
    if profile and profile.suspended_until and profile.suspended_until > datetime.now(timezone.utc):
        raise HTTPException(
            status_code=status.HTTP_403_FORBIDDEN,
            detail="Posting is suspended due to repeated upheld reports",
        )

    clean_text = text.strip()
    if not clean_text:
        raise HTTPException(status_code=status.HTTP_400_BAD_REQUEST, detail="Post text cannot be empty")

    if event_id:
        ev = db.get(Event, event_id)
        if not ev or ev.user_id != user.id or ev.status != "verified":
            raise HTTPException(
                status_code=status.HTTP_400_BAD_REQUEST,
                detail="Linked event must belong to you and be verified",
            )

    matched_terms = check_content_filter(clean_text)
    post_status = "hidden" if matched_terms else "published"

    post = Post(
        author_id=user.id,
        text=clean_text,
        event_id=event_id,
        status=post_status,
    )
    db.add(post)
    db.flush()

    if file is not None:
        raw = await file.read()
        if raw:
            digest = sha256_bytes(raw)
            ext = (file.filename or "post.jpg").rsplit(".", 1)[-1]
            key = storage.save_bytes("posts", ext, raw)
            db.add(
                PostMedia(
                    post_id=post.id,
                    storage_key=key,
                    sha256_hash=digest,
                    is_blurred=is_blurred,
                )
            )

    db.commit()
    db.refresh(post)
    return {
        **serialize_post(db, post, user.id),
        "held_for_moderation": post_status == "hidden",
    }


@router.get("/{post_id}")
def get_post(
    post_id: str,
    user: Annotated[User, Depends(require_consumer)],
    db: Annotated[Session, Depends(get_db)],
) -> dict:
    post = db.get(Post, post_id)
    if not post or post.status == "removed":
        raise HTTPException(status_code=status.HTTP_404_NOT_FOUND, detail="Post not found")
    if is_blocked(db, user.id, post.author_id):
        raise HTTPException(status_code=status.HTTP_403_FORBIDDEN, detail="Post unavailable")
    return serialize_post(db, post, user.id)


@router.patch("/{post_id}")
def edit_post(
    post_id: str,
    payload: EditPostRequest,
    user: Annotated[User, Depends(require_consumer)],
    db: Annotated[Session, Depends(get_db)],
) -> dict:
    post = db.get(Post, post_id)
    if not post or post.author_id != user.id:
        raise HTTPException(status_code=status.HTTP_404_NOT_FOUND, detail="Post not found")
    if not post.is_edited:
        post.original_text = post.text
    post.text = payload.text.strip()
    post.is_edited = True
    if check_content_filter(post.text):
        post.status = "hidden"
    db.commit()
    return serialize_post(db, post, user.id)


@router.delete("/{post_id}")
def delete_post(
    post_id: str,
    user: Annotated[User, Depends(require_consumer)],
    db: Annotated[Session, Depends(get_db)],
) -> dict:
    """User can delete own post; linked verified event remains intact in the audit log."""
    post = db.get(Post, post_id)
    if not post or post.author_id != user.id:
        raise HTTPException(status_code=status.HTTP_404_NOT_FOUND, detail="Post not found")
    post.status = "removed"
    db.commit()
    return {"deleted": True, "post_id": post_id}


@router.post("/{post_id}/like")
def toggle_like(
    post_id: str,
    user: Annotated[User, Depends(require_consumer)],
    db: Annotated[Session, Depends(get_db)],
) -> dict:
    post = db.get(Post, post_id)
    if not post or post.status != "published":
        raise HTTPException(status_code=status.HTTP_404_NOT_FOUND, detail="Post not found")
    existing = db.scalar(
        select(PostLike).where(PostLike.post_id == post_id, PostLike.user_id == user.id)
    )
    if existing:
        db.execute(delete(PostLike).where(PostLike.id == existing.id))
        liked = False
    else:
        db.add(PostLike(post_id=post_id, user_id=user.id))
        liked = True
    db.commit()
    count = db.scalar(select(func.count(PostLike.id)).where(PostLike.post_id == post_id)) or 0
    return {"liked": liked, "likes_count": int(count)}
