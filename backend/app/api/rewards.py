"""Consumer rewards balance, history, offers, and redemption routes."""

from __future__ import annotations

from typing import Annotated

from fastapi import APIRouter, Depends, HTTPException, status
from pydantic import BaseModel
from sqlalchemy import func, select
from sqlalchemy.orm import Session

from app.db.models import Brand, RewardLedger, RewardOffer, User
from app.db.session import get_db

from .deps import require_consumer

router = APIRouter(prefix="/rewards", tags=["rewards"])


class RedeemRequest(BaseModel):
    offer_id: str


@router.get("/balance")
def get_balance(
    user: Annotated[User, Depends(require_consumer)],
    db: Annotated[Session, Depends(get_db)],
) -> dict:
    total = db.scalar(
        select(func.coalesce(func.sum(RewardLedger.delta_points), 0)).where(
            RewardLedger.user_id == user.id
        )
    ) or 0
    history = db.scalars(
        select(RewardLedger)
        .where(RewardLedger.user_id == user.id)
        .order_by(RewardLedger.created_at.desc())
    ).all()
    return {
        "balance_points": int(total),
        "history": [
            {
                "id": h.id,
                "delta_points": h.delta_points,
                "reason": h.reason,
                "created_at": h.created_at.isoformat(),
            }
            for h in history
        ],
    }


@router.get("/offers")
def list_offers(
    _: Annotated[User, Depends(require_consumer)],
    db: Annotated[Session, Depends(get_db)],
) -> dict:
    offers = db.scalars(select(RewardOffer).where(RewardOffer.active.is_(True))).all()
    items = []
    for o in offers:
        brand = db.get(Brand, o.brand_id)
        items.append(
            {
                "id": o.id,
                "brand_name": brand.name if brand else "Brand",
                "title": o.title,
                "description": o.description,
                "points_cost": o.points_cost,
            }
        )
    return {"items": items}


@router.post("/redeem")
def redeem_offer(
    payload: RedeemRequest,
    user: Annotated[User, Depends(require_consumer)],
    db: Annotated[Session, Depends(get_db)],
) -> dict:
    offer = db.get(RewardOffer, payload.offer_id)
    if not offer or not offer.active:
        raise HTTPException(status_code=status.HTTP_404_NOT_FOUND, detail="Offer not found")
    balance = db.scalar(
        select(func.coalesce(func.sum(RewardLedger.delta_points), 0)).where(
            RewardLedger.user_id == user.id
        )
    ) or 0
    if int(balance) < offer.points_cost:
        raise HTTPException(status_code=status.HTTP_400_BAD_REQUEST, detail="Insufficient points balance")
    db.add(
        RewardLedger(
            user_id=user.id,
            brand_id=offer.brand_id,
            delta_points=-offer.points_cost,
            reason=f"Redeemed: {offer.title}",
        )
    )
    db.commit()
    return {
        "redeemed": True,
        "offer_title": offer.title,
        "discount_code": offer.discount_code,
        "remaining_points": int(balance) - offer.points_cost,
    }
