"""Notification helper service."""

from __future__ import annotations

from sqlalchemy.orm import Session

from app.db.models import Notification


def notify_user(
    db: Session,
    user_id: str,
    title: str,
    body: str,
    category: str = "system",
) -> Notification:
    item = Notification(user_id=user_id, title=title, body=body, category=category)
    db.add(item)
    return item
