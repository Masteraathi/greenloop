"""Scheduled/reproducible monthly leaderboard snapshot generator."""

from __future__ import annotations

from datetime import datetime, timezone
from sqlalchemy import delete, func, select
from sqlalchemy.orm import Session

from app.db.models import Consent, Event, LeaderboardSnapshot, Profile


def compute_monthly_leaderboard(db: Session, period: str | None = None) -> list[LeaderboardSnapshot]:
    """Compute and store ranked monthly snapshots for eligible opt-in consumers.

    Rules (Section 5.3):
    - Only consumers with `leaderboard_opt_in == True`
    - At least 2 verified events in the calendar month
    - Zero open flagged events
    - Sorted by Green Score descending, ties broken by earliest last verified date
    """
    now = datetime.now(timezone.utc)
    target_period = period or now.strftime("%Y-%m")
    year, month = map(int, target_period.split("-"))
    month_start = datetime(year, month, 1, tzinfo=timezone.utc)
    if month == 12:
        month_end = datetime(year + 1, 1, 1, tzinfo=timezone.utc)
    else:
        month_end = datetime(year, month + 1, 1, tzinfo=timezone.utc)

    opted_in_ids = set(
        db.scalars(select(Consent.user_id).where(Consent.leaderboard_opt_in.is_(True))).all()
    )
    flagged_ids = set(
        db.scalars(select(Event.user_id).where(Event.status == "flagged").distinct()).all()
    )

    rows = db.execute(
        select(
            Event.user_id,
            func.coalesce(func.sum(Event.co2e_kg), 0.0).label("score"),
            func.count(Event.id).label("cnt"),
            func.max(Event.created_at).label("last_verified"),
        )
        .where(
            Event.status == "verified",
            Event.created_at >= month_start,
            Event.created_at < month_end,
        )
        .group_by(Event.user_id)
    ).all()

    eligible = []
    for row in rows:
        uid = row.user_id
        if uid not in opted_in_ids or uid in flagged_ids:
            continue
        if int(row.cnt) < 2:
            continue
        if not db.get(Profile, uid):
            continue
        eligible.append(
            {
                "user_id": uid,
                "score": round(float(row.score), 3),
                "cnt": int(row.cnt),
                "last_verified": row.last_verified,
            }
        )

    eligible.sort(key=lambda item: (-item["score"], item["last_verified"]))

    db.execute(delete(LeaderboardSnapshot).where(LeaderboardSnapshot.period == target_period))
    snapshots: list[LeaderboardSnapshot] = []
    for idx, item in enumerate(eligible, start=1):
        snap = LeaderboardSnapshot(
            period=target_period,
            user_id=item["user_id"],
            score_co2e_kg=item["score"],
            rank=idx,
            verified_events_count=item["cnt"],
            computed_at=now,
        )
        db.add(snap)
        snapshots.append(snap)
    db.commit()
    return snapshots
