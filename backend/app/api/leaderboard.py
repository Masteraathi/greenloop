"""Monthly Green Score leaderboard routes (reads precomputed snapshots)."""

from __future__ import annotations

from datetime import datetime, timezone
from typing import Annotated

from fastapi import APIRouter, Depends, Query
from sqlalchemy import select
from sqlalchemy.orm import Session

from app.db.models import LeaderboardSnapshot, Profile, User
from app.db.session import get_db
from app.domain.rules import is_blocked
from app.services.leaderboard_job import compute_monthly_leaderboard

from .deps import require_consumer

router = APIRouter(prefix="/leaderboard", tags=["leaderboard"])


@router.get("")
def get_leaderboard(
    period: str | None = Query(default=None, description="YYYY-MM"),
    user: Annotated[User, Depends(require_consumer)] = ...,
    db: Annotated[Session, Depends(get_db)] = ...,
) -> dict:
    target_period = period or datetime.now(timezone.utc).strftime("%Y-%m")
    snaps = db.scalars(
        select(LeaderboardSnapshot)
        .where(LeaderboardSnapshot.period == target_period)
        .order_by(LeaderboardSnapshot.rank.asc())
    ).all()
    if not snaps:
        snaps = compute_monthly_leaderboard(db, target_period)

    items = []
    for s in snaps:
        if is_blocked(db, user.id, s.user_id):
            continue
        prof = db.get(Profile, s.user_id)
        items.append(
            {
                "rank": s.rank,
                "user_id": s.user_id,
                "handle": prof.handle if prof else "user",
                "display_name": prof.display_name if prof else "Consumer",
                "score_co2e_kg": s.score_co2e_kg,
                "verified_events_count": s.verified_events_count,
                "is_me": s.user_id == user.id,
            }
        )
    return {"period": target_period, "items": items}
