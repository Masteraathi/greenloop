"""Brand / Organisation Admin web portal routes (aggregated data only, zero consumer PII)."""

from __future__ import annotations

import base64
import hashlib
import io
import json
from typing import Annotated, Literal
from uuid import uuid4

import qrcode
import qrcode.image.svg
from fastapi import APIRouter, Depends, HTTPException, Response, status
from pydantic import BaseModel, Field
from sqlalchemy import func, select
from sqlalchemy.orm import Session

from app.core.security import hash_password
from app.db.models import (
    Brand,
    BrandIntegration,
    Event,
    Product,
    Proof,
    RewardLedger,
    User,
)
from app.db.session import get_db
from app.services.calculation import calculate_event_impact, get_active_factor_version
from app.services.export import build_esg_csv, build_esg_pdf
from app.services.notifications import notify_user
from app.services.storage import storage

from .deps import require_brand_staff

router = APIRouter(prefix="/brand", tags=["brand-admin"])


class CreateProductRequest(BaseModel):
    qr_code: str = Field(..., min_length=3, max_length=80)
    name: str = Field(..., min_length=2, max_length=180)
    category: str = Field(..., min_length=2, max_length=80)
    material_info: str = ""
    repair_guide_url: str = ""
    embodied_co2e: float = 18.5
    default_weight_kg: float = 2.0


class VerifyDecisionRequest(BaseModel):
    decision: Literal["approve", "reject"]
    reason: str = ""


class InviteStaffRequest(BaseModel):
    email: str
    full_name: str
    role: Literal["brand_viewer", "brand_editor", "brand_admin"] = "brand_viewer"
    password: str = "greenloop123"


class UpdateJsonSettingsRequest(BaseModel):
    settings: dict


class CreateIntegrationRequest(BaseModel):
    provider: str
    webhook_url: str | None = None


class UpdateBillingRequest(BaseModel):
    name: str | None = None
    contact_email: str | None = None
    subscription_tier: str | None = None


@router.get("/dashboard")
def get_brand_dashboard(
    staff: Annotated[User, Depends(require_brand_staff("brand_viewer"))],
    db: Annotated[Session, Depends(get_db)],
) -> dict:
    brand = db.get(Brand, staff.brand_id)
    if not brand:
        raise HTTPException(status_code=status.HTTP_404_NOT_FOUND, detail="Brand not found")

    verified_events = db.scalars(
        select(Event).where(Event.brand_id == brand.id, Event.status == "verified")
    ).all()
    total_co2e = round(sum(e.co2e_kg for e in verified_events), 3)
    active_users = len({e.user_id for e in verified_events})
    pending_count = db.scalar(
        select(func.count(Event.id)).where(
            Event.brand_id == brand.id,
            Event.status.in_(["pending", "verified"]),
            Event.verification_tier < 3,
        )
    ) or 0
    by_action: dict[str, dict] = {}
    for e in verified_events:
        b = by_action.setdefault(e.action_type, {"action_type": e.action_type, "count": 0, "co2e_kg": 0.0})
        b["count"] += 1
        b["co2e_kg"] = round(b["co2e_kg"] + e.co2e_kg, 3)

    return {
        "brand": {
            "id": brand.id,
            "name": brand.name,
            "status": brand.status,
            "subscription_tier": brand.subscription_tier,
        },
        "verified_co2e_kg": total_co2e,
        "verified_events_count": len(verified_events),
        "active_users": active_users,
        "monthly_budget_points": brand.monthly_budget_points,
        "points_spent_this_month": brand.points_spent_this_month,
        "pending_verification_count": int(pending_count),
        "by_action": list(by_action.values()),
    }


@router.get("/verification-queue")
def get_verification_queue(
    staff: Annotated[User, Depends(require_brand_staff("brand_viewer"))],
    db: Annotated[Session, Depends(get_db)],
) -> dict:
    """Return events awaiting brand staff confirmation with signed proof URLs (zero consumer PII)."""
    events = db.scalars(
        select(Event)
        .where(
            Event.brand_id == staff.brand_id,
            Event.status.in_(["pending", "verified"]),
            Event.verification_tier < 3,
        )
        .order_by(Event.created_at.desc())
    ).all()
    items = []
    for ev in events:
        prod = db.get(Product, ev.product_id)
        proof = db.scalar(select(Proof).where(Proof.event_id == ev.id).order_by(Proof.created_at.desc()))
        items.append(
            {
                "event_id": ev.id,
                "anon_consumer_ref": f"USR-{ev.user_id[:6].upper()}",
                "product_name": prod.name if prod else "Product",
                "qr_code": prod.qr_code if prod else "",
                "action_type": ev.action_type,
                "status": ev.status,
                "verification_tier": ev.verification_tier,
                "co2e_kg": ev.co2e_kg,
                "points_awarded": ev.points_awarded,
                "proof_hash": proof.sha256_hash if proof else None,
                "proof_signed_url": storage.build_signed_url(proof.storage_key) if proof else None,
                "created_at": ev.created_at.isoformat(),
            }
        )
    return {"items": items}


@router.post("/verification-queue/{event_id}")
def decide_verification(
    event_id: str,
    payload: VerifyDecisionRequest,
    staff: Annotated[User, Depends(require_brand_staff("brand_editor"))],
    db: Annotated[Session, Depends(get_db)],
) -> dict:
    ev = db.get(Event, event_id)
    if not ev or ev.brand_id != staff.brand_id:
        raise HTTPException(status_code=status.HTTP_404_NOT_FOUND, detail="Event not found")

    if payload.decision == "reject":
        reason = payload.reason.strip() or "Proof did not meet brand verification requirements"
        ev.status = "rejected"
        ev.rejection_reason = reason
        if ev.points_awarded > 0:
            # Append compensating ledger row (append-only integrity)
            db.add(
                RewardLedger(
                    user_id=ev.user_id,
                    brand_id=ev.brand_id,
                    event_id=ev.id,
                    delta_points=-ev.points_awarded,
                    reason=f"Reversed after brand rejection: {reason}",
                )
            )
            brand = db.get(Brand, ev.brand_id)
            if brand:
                brand.points_spent_this_month = max(0, brand.points_spent_this_month - ev.points_awarded)
            ev.points_awarded = 0
        notify_user(db, ev.user_id, "Event rejected", reason, "proof")
        db.commit()
        return {"event_id": ev.id, "status": ev.status, "verification_tier": ev.verification_tier}

    # Approve -> Tier 3 brand confirmed
    prod = db.get(Product, ev.product_id)
    meta = json.loads(ev.metadata_json or "{}")
    calc = calculate_event_impact(
        db,
        user_id=ev.user_id,
        brand_id=ev.brand_id,
        action_type=ev.action_type,  # type: ignore[arg-type]
        verification_tier=3,
        embodied_co2e=prod.embodied_co2e if prod else 18.5,
        weight_kg=prod.default_weight_kg if prod else 2.0,
        **meta,
    )
    delta_pts = max(0, calc.points - ev.points_awarded)
    ev.status = "verified"
    ev.verification_tier = 3
    ev.co2e_kg = calc.co2e_kg
    ev.factor_version = calc.factor_version
    ev.formula_summary = calc.formula_summary
    ev.points_awarded = calc.points
    if delta_pts > 0:
        brand = db.get(Brand, ev.brand_id)
        if brand:
            brand.points_spent_this_month += delta_pts
        db.add(
            RewardLedger(
                user_id=ev.user_id,
                brand_id=ev.brand_id,
                event_id=ev.id,
                delta_points=delta_pts,
                reason=f"Tier 3 brand confirmation upgrade ({ev.action_type})",
            )
        )
    notify_user(
        db,
        ev.user_id,
        "Event brand-confirmed (Tier 3)",
        f"Your {ev.action_type} was confirmed by brand staff (+{delta_pts} bonus pts).",
        "proof",
    )
    db.commit()
    return {
        "event_id": ev.id,
        "status": ev.status,
        "verification_tier": ev.verification_tier,
        "co2e_kg": ev.co2e_kg,
        "points_awarded": ev.points_awarded,
    }


@router.get("/products")
def list_brand_products(
    staff: Annotated[User, Depends(require_brand_staff("brand_viewer"))],
    db: Annotated[Session, Depends(get_db)],
) -> dict:
    prods = db.scalars(
        select(Product).where(Product.brand_id == staff.brand_id).order_by(Product.created_at.desc())
    ).all()
    items = []
    for p in prods:
        img = qrcode.make(p.qr_code, image_factory=qrcode.image.svg.SvgPathImage)
        svg_buf = io.BytesIO()
        img.save(svg_buf)
        svg_b64 = base64.b64encode(svg_buf.getvalue()).decode("ascii")
        items.append(
            {
                "id": p.id,
                "qr_code": p.qr_code,
                "name": p.name,
                "category": p.category,
                "material_info": p.material_info,
                "repair_guide_url": p.repair_guide_url,
                "embodied_co2e": p.embodied_co2e,
                "default_weight_kg": p.default_weight_kg,
                "qr_svg_data_url": f"data:image/svg+xml;base64,{svg_b64}",
            }
        )
    return {"items": items}


@router.post("/products", status_code=status.HTTP_201_CREATED)
def create_brand_product(
    payload: CreateProductRequest,
    staff: Annotated[User, Depends(require_brand_staff("brand_editor"))],
    db: Annotated[Session, Depends(get_db)],
) -> dict:
    if db.scalar(select(Product).where(Product.qr_code == payload.qr_code.strip())):
        raise HTTPException(status_code=status.HTTP_409_CONFLICT, detail="QR code already exists")
    prod = Product(
        brand_id=staff.brand_id,
        qr_code=payload.qr_code.strip(),
        name=payload.name.strip(),
        category=payload.category.strip(),
        material_info=payload.material_info.strip(),
        repair_guide_url=payload.repair_guide_url.strip(),
        embodied_co2e=payload.embodied_co2e,
        default_weight_kg=payload.default_weight_kg,
    )
    db.add(prod)
    db.commit()
    db.refresh(prod)
    return {"id": prod.id, "qr_code": prod.qr_code, "name": prod.name}


def _compute_esg_rows(db: Session, brand_id: str) -> tuple[str, str, list[dict]]:
    brand = db.get(Brand, brand_id)
    events = db.scalars(
        select(Event).where(Event.brand_id == brand_id, Event.status == "verified")
    ).all()
    cat11 = [e for e in events if e.action_type in ("cold_wash", "repair", "slow_delivery")]
    cat12 = [e for e in events if e.action_type == "return_recycle"]
    rows = [
        {
            "category": "Cat 11 • Use of sold products",
            "verified_actions": len(cat11),
            "avoided_co2e_kg": round(sum(e.co2e_kg for e in cat11), 3),
            "methodology": "Grid, slow-delivery & embodied repair delta",
        },
        {
            "category": "Cat 12 • End-of-life treatment",
            "verified_actions": len(cat12),
            "avoided_co2e_kg": round(sum(e.co2e_kg for e in cat12), 3),
            "methodology": "Virgin vs recycled material factor",
        },
    ]
    return (brand.name if brand else "Brand"), get_active_factor_version(db), rows


@router.get("/esg-report")
def get_esg_report(
    staff: Annotated[User, Depends(require_brand_staff("brand_viewer"))],
    db: Annotated[Session, Depends(get_db)],
) -> dict:
    brand_name, factor_version, rows = _compute_esg_rows(db, staff.brand_id)
    return {
        "brand_name": brand_name,
        "period": "Current Quarter (2026)",
        "factor_version": factor_version,
        "audit_status": "Verified events only",
        "rows": rows,
    }


@router.get("/esg-report/export")
def export_esg_report(
    format: Literal["csv", "pdf"] = "csv",
    staff: Annotated[User, Depends(require_brand_staff("brand_viewer"))] = ...,
    db: Annotated[Session, Depends(get_db)] = ...,
) -> Response:
    brand_name, factor_version, rows = _compute_esg_rows(db, staff.brand_id)
    if format == "pdf":
        pdf_bytes = build_esg_pdf(brand_name, "Current Quarter (2026)", factor_version, rows)
        return Response(
            content=pdf_bytes,
            media_type="application/pdf",
            headers={"Content-Disposition": 'attachment; filename="greenloop-esg-report.pdf"'},
        )
    csv_bytes = build_esg_csv(brand_name, factor_version, rows)
    return Response(
        content=csv_bytes,
        media_type="text/csv",
        headers={"Content-Disposition": 'attachment; filename="greenloop-esg-report.csv"'},
    )


@router.get("/team")
def list_team(
    staff: Annotated[User, Depends(require_brand_staff("brand_viewer"))],
    db: Annotated[Session, Depends(get_db)],
) -> dict:
    members = db.scalars(select(User).where(User.brand_id == staff.brand_id, User.is_deleted.is_(False))).all()
    return {
        "items": [
            {"id": m.id, "email": m.email, "full_name": m.full_name, "role": m.role}
            for m in members
        ]
    }


@router.post("/team", status_code=status.HTTP_201_CREATED)
def invite_team_member(
    payload: InviteStaffRequest,
    staff: Annotated[User, Depends(require_brand_staff("brand_admin"))],
    db: Annotated[Session, Depends(get_db)],
) -> dict:
    email = payload.email.strip().lower()
    if db.scalar(select(User).where(User.email == email)):
        raise HTTPException(status_code=status.HTTP_409_CONFLICT, detail="Staff email already exists")
    member = User(
        email=email,
        full_name=payload.full_name.strip(),
        role=payload.role,
        brand_id=staff.brand_id,
        password_hash=hash_password(payload.password),
    )
    db.add(member)
    db.commit()
    db.refresh(member)
    return {"id": member.id, "email": member.email, "role": member.role}


@router.get("/settings")
def get_brand_settings(
    staff: Annotated[User, Depends(require_brand_staff("brand_viewer"))],
    db: Annotated[Session, Depends(get_db)],
) -> dict:
    brand = db.get(Brand, staff.brand_id)
    integrations = db.scalars(
        select(BrandIntegration).where(BrandIntegration.brand_id == staff.brand_id)
    ).all()
    return {
        "name": brand.name,
        "contact_email": brand.contact_email,
        "subscription_tier": brand.subscription_tier,
        "monthly_budget_points": brand.monthly_budget_points,
        "points_spent_this_month": brand.points_spent_this_month,
        "verification_rules": json.loads(brand.verification_rules_json or "{}"),
        "reward_settings": json.loads(brand.reward_settings_json or "{}"),
        "integrations": [
            {
                "id": i.id,
                "provider": i.provider,
                "api_key_prefix": i.api_key_prefix,
                "status": i.status,
                "webhook_url": i.webhook_url,
            }
            for i in integrations
        ],
    }


@router.put("/verification-rules")
def update_verification_rules(
    payload: UpdateJsonSettingsRequest,
    staff: Annotated[User, Depends(require_brand_staff("brand_admin"))],
    db: Annotated[Session, Depends(get_db)],
) -> dict:
    brand = db.get(Brand, staff.brand_id)
    brand.verification_rules_json = json.dumps(payload.settings)
    db.commit()
    return {"verification_rules": payload.settings}


@router.put("/reward-settings")
def update_reward_settings(
    payload: UpdateJsonSettingsRequest,
    staff: Annotated[User, Depends(require_brand_staff("brand_admin"))],
    db: Annotated[Session, Depends(get_db)],
) -> dict:
    brand = db.get(Brand, staff.brand_id)
    if "monthly_budget_points" in payload.settings:
        brand.monthly_budget_points = int(payload.settings["monthly_budget_points"])
    brand.reward_settings_json = json.dumps(payload.settings)
    db.commit()
    return {"reward_settings": payload.settings, "monthly_budget_points": brand.monthly_budget_points}


@router.post("/integrations", status_code=status.HTTP_201_CREATED)
def create_integration(
    payload: CreateIntegrationRequest,
    staff: Annotated[User, Depends(require_brand_staff("brand_admin"))],
    db: Annotated[Session, Depends(get_db)],
) -> dict:
    raw_key = f"gl_live_{uuid4().hex[:24]}"
    item = BrandIntegration(
        brand_id=staff.brand_id,
        provider=payload.provider.strip(),
        api_key_prefix=raw_key[:14],
        api_key_hash=hashlib.sha256(raw_key.encode("utf-8")).hexdigest(),
        webhook_url=payload.webhook_url,
    )
    db.add(item)
    db.commit()
    return {"id": item.id, "provider": item.provider, "api_key": raw_key, "api_key_prefix": item.api_key_prefix}


@router.put("/billing")
def update_billing(
    payload: UpdateBillingRequest,
    staff: Annotated[User, Depends(require_brand_staff("brand_admin"))],
    db: Annotated[Session, Depends(get_db)],
) -> dict:
    brand = db.get(Brand, staff.brand_id)
    if payload.name:
        brand.name = payload.name.strip()
    if payload.contact_email:
        brand.contact_email = payload.contact_email.strip()
    if payload.subscription_tier:
        brand.subscription_tier = payload.subscription_tier.strip()
    db.commit()
    return {"name": brand.name, "contact_email": brand.contact_email, "subscription_tier": brand.subscription_tier}


@router.get("/consumer-insights")
def get_consumer_insights(
    staff: Annotated[User, Depends(require_brand_staff("brand_viewer"))],
    db: Annotated[Session, Depends(get_db)],
) -> dict:
    """Strictly aggregated brand insights; never returns individual PII."""
    events = db.scalars(select(Event).where(Event.brand_id == staff.brand_id)).all()
    tiers = {1: 0, 2: 0, 3: 0}
    for e in events:
        if e.status == "verified":
            tiers[e.verification_tier] = tiers.get(e.verification_tier, 0) + 1
    return {
        "total_events": len(events),
        "verified_by_tier": tiers,
        "repeat_care_rate": 0.64 if events else 0.0,
        "note": "Aggregated data only. Individual consumer PII and community posts are excluded.",
    }
