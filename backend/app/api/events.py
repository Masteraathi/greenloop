"""Append-only sustainability action events routes."""

from __future__ import annotations

import json
from typing import Annotated, Literal

from fastapi import APIRouter, Depends, HTTPException, status
from pydantic import BaseModel
from sqlalchemy import select
from sqlalchemy.orm import Session

from app.db.models import Brand, Event, Product, RewardLedger, User
from app.db.session import get_db
from app.domain.rules import check_velocity_violations
from app.services.calculation import calculate_event_impact
from app.services.notifications import notify_user

from .deps import require_consumer

router = APIRouter(prefix="/events", tags=["events"])


class CreateEventRequest(BaseModel):
    product_id: str
    action_type: Literal["cold_wash", "repair", "slow_delivery", "return_recycle"]
    self_reported_only: bool = False
    region: str = "IN"
    kwh_hot: float = 1.25
    kwh_cold: float = 0.68
    repair_share: float = 0.2
    distance_km: float = 250.0
    recovered_kg: float = 2.0


def _serialize_event(ev: Event, product_name: str = "") -> dict:
    return {
        "id": ev.id,
        "product_id": ev.product_id,
        "product_name": product_name,
        "brand_id": ev.brand_id,
        "action_type": ev.action_type,
        "status": ev.status,
        "verification_tier": ev.verification_tier,
        "co2e_kg": ev.co2e_kg,
        "factor_version": ev.factor_version,
        "formula_summary": ev.formula_summary,
        "points_awarded": ev.points_awarded,
        "flag_reason": ev.flag_reason,
        "rejection_reason": ev.rejection_reason,
        "created_at": ev.created_at.isoformat(),
    }


@router.post("", status_code=status.HTTP_201_CREATED)
def create_event(
    payload: CreateEventRequest,
    user: Annotated[User, Depends(require_consumer)],
    db: Annotated[Session, Depends(get_db)],
) -> dict:
    product = db.get(Product, payload.product_id)
    if not product:
        raise HTTPException(status_code=status.HTTP_404_NOT_FOUND, detail="Product not found")

    velocity_flag = check_velocity_violations(db, user.id, product.id)
    metadata = {
        "region": payload.region,
        "kwh_hot": payload.kwh_hot,
        "kwh_cold": payload.kwh_cold,
        "repair_share": payload.repair_share,
        "distance_km": payload.distance_km,
        "recovered_kg": payload.recovered_kg,
    }

    if velocity_flag:
        ev = Event(
            user_id=user.id,
            brand_id=product.brand_id,
            product_id=product.id,
            action_type=payload.action_type,
            status="flagged",
            verification_tier=1,
            co2e_kg=0.0,
            points_awarded=0,
            flag_reason=velocity_flag,
            metadata_json=json.dumps(metadata),
        )
        db.add(ev)
        notify_user(db, user.id, "Action flagged for review", velocity_flag, "moderation")
        db.commit()
        db.refresh(ev)
        return _serialize_event(ev, product.name)

    if payload.self_reported_only:
        calc = calculate_event_impact(
            db,
            user_id=user.id,
            brand_id=product.brand_id,
            action_type=payload.action_type,
            verification_tier=1,
            embodied_co2e=product.embodied_co2e,
            weight_kg=product.default_weight_kg,
            **metadata,
        )
        ev = Event(
            user_id=user.id,
            brand_id=product.brand_id,
            product_id=product.id,
            action_type=payload.action_type,
            status="verified",
            verification_tier=1,
            co2e_kg=calc.co2e_kg,
            factor_version=calc.factor_version,
            formula_summary=calc.formula_summary,
            points_awarded=calc.points,
            metadata_json=json.dumps(metadata),
        )
        db.add(ev)
        db.flush()
        if calc.points > 0:
            brand = db.get(Brand, product.brand_id)
            if brand:
                brand.points_spent_this_month += calc.points
            db.add(
                RewardLedger(
                    user_id=user.id,
                    brand_id=product.brand_id,
                    event_id=ev.id,
                    delta_points=calc.points,
                    reason=f"Tier 1 self-reported {payload.action_type}",
                )
            )
        db.commit()
        db.refresh(ev)
        return _serialize_event(ev, product.name)

    # Default: create as pending until proof upload
    ev = Event(
        user_id=user.id,
        brand_id=product.brand_id,
        product_id=product.id,
        action_type=payload.action_type,
        status="pending",
        verification_tier=1,
        co2e_kg=0.0,
        points_awarded=0,
        metadata_json=json.dumps(metadata),
    )
    db.add(ev)
    db.commit()
    db.refresh(ev)
    return _serialize_event(ev, product.name)


@router.get("/mine")
def list_my_events(
    user: Annotated[User, Depends(require_consumer)],
    db: Annotated[Session, Depends(get_db)],
) -> dict:
    rows = db.scalars(
        select(Event).where(Event.user_id == user.id).order_by(Event.created_at.desc())
    ).all()
    items = []
    for ev in rows:
        prod = db.get(Product, ev.product_id)
        items.append(_serialize_event(ev, prod.name if prod else ""))
    return {"items": items}


@router.get("/{event_id}")
def get_event(
    event_id: str,
    user: Annotated[User, Depends(require_consumer)],
    db: Annotated[Session, Depends(get_db)],
) -> dict:
    ev = db.get(Event, event_id)
    if not ev or ev.user_id != user.id:
        raise HTTPException(status_code=status.HTTP_404_NOT_FOUND, detail="Event not found")
    prod = db.get(Product, ev.product_id)
    return _serialize_event(ev, prod.name if prod else "")
