"""Consumer personal CO2e impact and calculation methodology routes."""

from __future__ import annotations

from typing import Annotated

from fastapi import APIRouter, Depends
from sqlalchemy import func, select
from sqlalchemy.orm import Session

from app.db.models import Event, User
from app.db.session import get_db
from app.services.calculation import get_active_factor_version

from .deps import require_consumer

router = APIRouter(prefix="/impact", tags=["impact"])


@router.get("/summary")
def get_impact_summary(
    user: Annotated[User, Depends(require_consumer)],
    db: Annotated[Session, Depends(get_db)],
) -> dict:
    verified_events = db.scalars(
        select(Event)
        .where(Event.user_id == user.id, Event.status == "verified")
        .order_by(Event.created_at.desc())
    ).all()
    total_co2e = round(sum(e.co2e_kg for e in verified_events), 3)
    by_action: dict[str, dict] = {}
    for e in verified_events:
        bucket = by_action.setdefault(e.action_type, {"action_type": e.action_type, "count": 0, "co2e_kg": 0.0})
        bucket["count"] += 1
        bucket["co2e_kg"] = round(bucket["co2e_kg"] + e.co2e_kg, 3)

    pending_count = db.scalar(
        select(func.count(Event.id)).where(Event.user_id == user.id, Event.status == "pending")
    ) or 0

    return {
        "total_verified_co2e_kg": total_co2e,
        "verified_actions_count": len(verified_events),
        "pending_actions_count": int(pending_count),
        "active_factor_version": get_active_factor_version(db),
        "by_action": list(by_action.values()),
        "methodology_notes": [
            "Only verified events are counted toward CO2e totals.",
            "Cold wash: (kWh_hot - kWh_cold) * region grid factor.",
            "Repair: embodied CO2e * (1 - repair share).",
            "Slow delivery: (weight kg / 1000 * distance km) * (fast - slow factor).",
            "Return / recycle: recovered kg * (virgin - recycled factor).",
        ],
    }
