"""Product lookup (QR scan) and consumer owned-products lifecycle routes."""

from __future__ import annotations

import json
from typing import Annotated

from fastapi import APIRouter, Depends, HTTPException, status
from sqlalchemy import select
from sqlalchemy.orm import Session

from app.db.models import Brand, Event, Product, User
from app.db.session import get_db

from .deps import get_current_user

router = APIRouter(prefix="/products", tags=["products"])


def _serialize_product(p: Product, brand_name: str) -> dict:
    return {
        "id": p.id,
        "brand_id": p.brand_id,
        "brand_name": brand_name,
        "qr_code": p.qr_code,
        "name": p.name,
        "category": p.category,
        "material_info": p.material_info,
        "repair_guide_url": p.repair_guide_url,
        "repair_steps": json.loads(p.repair_steps_json or "[]"),
        "embodied_co2e": p.embodied_co2e,
        "default_weight_kg": p.default_weight_kg,
    }


@router.get("/my")
def my_products(
    user: Annotated[User, Depends(get_current_user)],
    db: Annotated[Session, Depends(get_db)],
) -> dict:
    events = db.scalars(
        select(Event).where(Event.user_id == user.id).order_by(Event.created_at.desc())
    ).all()
    product_map: dict[str, dict] = {}
    for ev in events:
        if ev.product_id not in product_map:
            prod = db.get(Product, ev.product_id)
            if not prod:
                continue
            brand = db.get(Brand, prod.brand_id)
            product_map[ev.product_id] = {
                **_serialize_product(prod, brand.name if brand else "Brand"),
                "actions_count": 0,
                "verified_co2e_kg": 0.0,
                "timeline": [],
            }
        entry = product_map[ev.product_id]
        entry["actions_count"] += 1
        if ev.status == "verified":
            entry["verified_co2e_kg"] = round(entry["verified_co2e_kg"] + ev.co2e_kg, 3)
        entry["timeline"].append(
            {
                "event_id": ev.id,
                "action_type": ev.action_type,
                "status": ev.status,
                "co2e_kg": ev.co2e_kg,
                "points_awarded": ev.points_awarded,
                "created_at": ev.created_at.isoformat(),
            }
        )
    return {"items": list(product_map.values())}


@router.get("/scan/{qr_code}")
def scan_qr_code(
    qr_code: str,
    _: Annotated[User, Depends(get_current_user)],
    db: Annotated[Session, Depends(get_db)],
) -> dict:
    prod = db.scalar(select(Product).where(Product.qr_code == qr_code.strip()))
    if not prod:
        raise HTTPException(status_code=status.HTTP_404_NOT_FOUND, detail=f"Product '{qr_code}' not found")
    brand = db.get(Brand, prod.brand_id)
    return _serialize_product(prod, brand.name if brand else "Brand")


@router.get("/{product_id}")
def get_product(
    product_id: str,
    _: Annotated[User, Depends(get_current_user)],
    db: Annotated[Session, Depends(get_db)],
) -> dict:
    prod = db.get(Product, product_id)
    if not prod:
        raise HTTPException(status_code=status.HTTP_404_NOT_FOUND, detail="Product not found")
    brand = db.get(Brand, prod.brand_id)
    return _serialize_product(prod, brand.name if brand else "Brand")
