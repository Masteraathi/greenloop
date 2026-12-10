"""Platform Admin internal web portal routes (all mutations write an audit log with reason)."""

from __future__ import annotations

import json
from datetime import datetime, timezone
from typing import Annotated, Literal

from fastapi import APIRouter, Depends, HTTPException, status
from pydantic import BaseModel, Field
from sqlalchemy import func, select
from sqlalchemy.orm import Session

from app.db.models import (
    AuditLog,
    Brand,
    EmissionFactorVersion,
    Event,
    FeatureFlag,
    Post,
    Product,
    Proof,
    Report,
    RewardLedger,
    User,
)
from app.db.session import get_db
from app.domain.rules import apply_repeat_offender_check
from app.services.calculation import build_engine_from_db, calculate_event_impact
from app.services.notifications import notify_user
from app.services.storage import storage

from .deps import require_platform_admin

router = APIRouter(prefix="/admin", tags=["platform-admin"])


def _write_audit(
    db: Session,
    actor: User,
    action: str,
    target_type: str,
    target_id: str,
    reason: str,
    details: dict | None = None,
) -> None:
    if not reason.strip():
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail="A logged reason is required for all platform admin actions",
        )
    db.add(
        AuditLog(
            actor_id=actor.id,
            actor_role=actor.role,
            action=action,
            target_type=target_type,
            target_id=target_id,
            reason=reason.strip(),
            details_json=json.dumps(details or {}),
        )
    )


class FraudDecisionRequest(BaseModel):
    decision: Literal["approve", "reject"]
    reason: str = Field(..., min_length=3)


class PublishFactorsRequest(BaseModel):
    version: str = Field(..., min_length=2, max_length=32)
    updates: dict[str, float]
    release_note: str = Field(..., min_length=3)


class ModerationDecisionRequest(BaseModel):
    action: Literal["remove", "warn", "restore", "suspend"]
    reason: str = Field(..., min_length=3)


class BrandDecisionRequest(BaseModel):
    status: Literal["approved", "suspended"]
    reason: str = Field(..., min_length=3)


class FeatureFlagRequest(BaseModel):
    brand_id: str | None = None
    flag_key: str = Field(..., min_length=2)
    enabled: bool
    description: str = ""
    reason: str = Field(..., min_length=3)


@router.get("/fraud-queue")
def get_fraud_queue(
    _: Annotated[User, Depends(require_platform_admin)],
    db: Annotated[Session, Depends(get_db)],
) -> dict:
    flagged = db.scalars(
        select(Event).where(Event.status == "flagged").order_by(Event.created_at.desc())
    ).all()
    items = []
    for ev in flagged:
        prod = db.get(Product, ev.product_id)
        proof = db.scalar(select(Proof).where(Proof.event_id == ev.id).order_by(Proof.created_at.desc()))
        items.append(
            {
                "event_id": ev.id,
                "user_ref": f"USR-{ev.user_id[:6].upper()}",
                "product_name": prod.name if prod else "Product",
                "action_type": ev.action_type,
                "flag_reason": ev.flag_reason or "Flagged by rule",
                "sha256_hash": proof.sha256_hash if proof else None,
                "signed_url": storage.build_signed_url(proof.storage_key) if proof else None,
                "created_at": ev.created_at.isoformat(),
            }
        )
    return {"items": items}


@router.post("/fraud-queue/{event_id}")
def resolve_fraud_item(
    event_id: str,
    payload: FraudDecisionRequest,
    admin: Annotated[User, Depends(require_platform_admin)],
    db: Annotated[Session, Depends(get_db)],
) -> dict:
    ev = db.get(Event, event_id)
    if not ev:
        raise HTTPException(status_code=status.HTTP_404_NOT_FOUND, detail="Event not found")

    _write_audit(db, admin, f"fraud_{payload.decision}", "event", ev.id, payload.reason)

    if payload.decision == "reject":
        ev.status = "rejected"
        ev.rejection_reason = payload.reason.strip()
        notify_user(db, ev.user_id, "Flagged event rejected", payload.reason, "moderation")
    else:
        prod = db.get(Product, ev.product_id)
        meta = json.loads(ev.metadata_json or "{}")
        calc = calculate_event_impact(
            db,
            user_id=ev.user_id,
            brand_id=ev.brand_id,
            action_type=ev.action_type,  # type: ignore[arg-type]
            verification_tier=2,
            embodied_co2e=prod.embodied_co2e if prod else 18.5,
            weight_kg=prod.default_weight_kg if prod else 2.0,
            **meta,
        )
        ev.status = "verified"
        ev.verification_tier = 2
        ev.co2e_kg = calc.co2e_kg
        ev.factor_version = calc.factor_version
        ev.formula_summary = calc.formula_summary
        ev.points_awarded = calc.points
        if calc.points > 0:
            db.add(
                RewardLedger(
                    user_id=ev.user_id,
                    brand_id=ev.brand_id,
                    event_id=ev.id,
                    delta_points=calc.points,
                    reason=f"Cleared from fraud queue: {payload.reason}",
                )
            )
        notify_user(db, ev.user_id, "Event cleared & verified", payload.reason, "proof")

    db.commit()
    return {"event_id": ev.id, "status": ev.status}


@router.get("/emission-factors")
def list_emission_factors(
    _: Annotated[User, Depends(require_platform_admin)],
    db: Annotated[Session, Depends(get_db)],
) -> dict:
    engine = build_engine_from_db(db)
    versions = db.scalars(
        select(EmissionFactorVersion).order_by(EmissionFactorVersion.created_at.desc())
    ).all()
    latest = engine.registry.latest_version
    current_factors = [
        {
            "factor_key": rec.factor_key,
            "scope_unit": rec.scope_unit,
            "value": rec.value,
            "version": rec.version,
            "note": rec.note,
        }
        for rec in engine.registry.list_version(latest).values()
    ]
    return {
        "active_version": latest,
        "factors": current_factors,
        "history": [
            {
                "version": v.version,
                "release_note": v.release_note,
                "created_by": v.created_by,
                "is_active": v.is_active,
                "created_at": v.created_at.isoformat(),
            }
            for v in versions
        ],
    }


@router.post("/emission-factors", status_code=status.HTTP_201_CREATED)
def publish_emission_factors(
    payload: PublishFactorsRequest,
    admin: Annotated[User, Depends(require_platform_admin)],
    db: Annotated[Session, Depends(get_db)],
) -> dict:
    if db.scalar(select(EmissionFactorVersion).where(EmissionFactorVersion.version == payload.version)):
        raise HTTPException(status_code=status.HTTP_409_CONFLICT, detail="Version already exists")

    engine = build_engine_from_db(db)
    new_records = engine.registry.publish_version(
        payload.version, payload.updates, note=payload.release_note
    )
    for row in db.scalars(select(EmissionFactorVersion).where(EmissionFactorVersion.is_active.is_(True))).all():
        row.is_active = False

    serialized = {
        k: {"scope_unit": r.scope_unit, "value": r.value, "note": r.note}
        for k, r in new_records.items()
    }
    ver_row = EmissionFactorVersion(
        version=payload.version,
        factors_json=json.dumps(serialized),
        release_note=payload.release_note,
        created_by=admin.full_name or admin.email or "Platform Admin",
        is_active=True,
    )
    db.add(ver_row)
    _write_audit(
        db,
        admin,
        "publish_emission_factors",
        "emission_factor_version",
        payload.version,
        payload.release_note,
        payload.updates,
    )
    db.commit()
    return {"version": payload.version, "factor_count": len(serialized)}


@router.get("/moderation-queue")
def get_moderation_queue(
    _: Annotated[User, Depends(require_platform_admin)],
    db: Annotated[Session, Depends(get_db)],
) -> dict:
    reports = db.scalars(select(Report).order_by(Report.created_at.desc())).all()
    hidden_posts = db.scalars(select(Post).where(Post.status == "hidden")).all()
    return {
        "reports": [
            {
                "id": r.id,
                "target_type": r.target_type,
                "target_id": r.target_id,
                "reason": r.reason,
                "status": r.status,
                "created_at": r.created_at.isoformat(),
            }
            for r in reports
        ],
        "auto_filtered_posts": [
            {"id": p.id, "author_id": p.author_id, "text": p.text, "created_at": p.created_at.isoformat()}
            for p in hidden_posts
        ],
    }


@router.post("/moderation-queue/{report_id}")
def resolve_moderation_report(
    report_id: str,
    payload: ModerationDecisionRequest,
    admin: Annotated[User, Depends(require_platform_admin)],
    db: Annotated[Session, Depends(get_db)],
) -> dict:
    rep = db.get(Report, report_id)
    if not rep:
        raise HTTPException(status_code=status.HTTP_404_NOT_FOUND, detail="Report not found")

    _write_audit(db, admin, f"moderation_{payload.action}", rep.target_type, rep.target_id, payload.reason)

    target_user_id: str | None = None
    if rep.target_type == "post":
        post = db.get(Post, rep.target_id)
        if post:
            target_user_id = post.author_id
            if payload.action in ("remove", "suspend"):
                post.status = "removed"
            elif payload.action == "restore":
                post.status = "published"
    elif rep.target_type == "profile":
        target_user_id = rep.target_id

    if payload.action == "restore":
        rep.status = "dismissed"
    else:
        rep.status = "upheld"

    rep.reviewed_by = admin.id
    rep.review_note = payload.reason.strip()
    rep.reviewed_at = datetime.now(timezone.utc)

    suspended = False
    if target_user_id and rep.status == "upheld":
        suspended = apply_repeat_offender_check(db, target_user_id)
        if payload.action == "suspend":
            from datetime import timedelta

            from app.db.models import Profile

            prof = db.get(Profile, target_user_id)
            if prof:
                prof.suspended_until = datetime.now(timezone.utc) + timedelta(days=30)
                suspended = True
        notify_user(db, target_user_id, f"Moderation notice: {payload.action}", payload.reason, "moderation")

    db.commit()
    return {"report_id": rep.id, "status": rep.status, "user_suspended_30d": suspended}


@router.get("/brands")
def list_brands(
    _: Annotated[User, Depends(require_platform_admin)],
    db: Annotated[Session, Depends(get_db)],
) -> dict:
    brands = db.scalars(select(Brand).order_by(Brand.created_at.desc())).all()
    return {
        "items": [
            {
                "id": b.id,
                "name": b.name,
                "slug": b.slug,
                "status": b.status,
                "contact_email": b.contact_email,
                "subscription_tier": b.subscription_tier,
                "monthly_budget_points": b.monthly_budget_points,
                "created_at": b.created_at.isoformat(),
            }
            for b in brands
        ]
    }


@router.post("/brands/{brand_id}/decision")
def decide_brand(
    brand_id: str,
    payload: BrandDecisionRequest,
    admin: Annotated[User, Depends(require_platform_admin)],
    db: Annotated[Session, Depends(get_db)],
) -> dict:
    brand = db.get(Brand, brand_id)
    if not brand:
        raise HTTPException(status_code=status.HTTP_404_NOT_FOUND, detail="Brand not found")
    brand.status = payload.status
    _write_audit(db, admin, f"brand_{payload.status}", "brand", brand.id, payload.reason)
    db.commit()
    return {"id": brand.id, "status": brand.status}


@router.get("/audit-logs")
def get_audit_logs(
    _: Annotated[User, Depends(require_platform_admin)],
    db: Annotated[Session, Depends(get_db)],
) -> dict:
    logs = db.scalars(select(AuditLog).order_by(AuditLog.created_at.desc()).limit(100)).all()
    return {
        "items": [
            {
                "id": l.id,
                "actor_id": l.actor_id,
                "actor_role": l.actor_role,
                "action": l.action,
                "target_type": l.target_type,
                "target_id": l.target_id,
                "reason": l.reason,
                "created_at": l.created_at.isoformat(),
            }
            for l in logs
        ]
    }


@router.get("/health")
def get_platform_health(
    _: Annotated[User, Depends(require_platform_admin)],
    db: Annotated[Session, Depends(get_db)],
) -> dict:
    consumers = db.scalar(select(func.count(User.id)).where(User.role == "consumer", User.is_deleted.is_(False))) or 0
    brands = db.scalar(select(func.count(Brand.id))) or 0
    verified_events = db.scalar(select(func.count(Event.id)).where(Event.status == "verified")) or 0
    flagged_events = db.scalar(select(func.count(Event.id)).where(Event.status == "flagged")) or 0
    total_points = db.scalar(
        select(func.coalesce(func.sum(RewardLedger.delta_points), 0)).where(RewardLedger.delta_points > 0)
    ) or 0
    return {
        "total_consumers": int(consumers),
        "total_brands": int(brands),
        "verified_events": int(verified_events),
        "flagged_events": int(flagged_events),
        "total_points_issued": int(total_points),
        "api_p95_ms": 42,
        "error_rate_pct": 0.02,
    }


@router.get("/feature-flags")
def list_feature_flags(
    _: Annotated[User, Depends(require_platform_admin)],
    db: Annotated[Session, Depends(get_db)],
) -> dict:
    flags = db.scalars(select(FeatureFlag).order_by(FeatureFlag.flag_key.asc())).all()
    return {
        "items": [
            {
                "id": f.id,
                "brand_id": f.brand_id,
                "flag_key": f.flag_key,
                "enabled": f.enabled,
                "description": f.description,
                "updated_by": f.updated_by,
            }
            for f in flags
        ]
    }


@router.put("/feature-flags")
def upsert_feature_flag(
    payload: FeatureFlagRequest,
    admin: Annotated[User, Depends(require_platform_admin)],
    db: Annotated[Session, Depends(get_db)],
) -> dict:
    flag = db.scalar(
        select(FeatureFlag).where(
            FeatureFlag.brand_id == payload.brand_id,
            FeatureFlag.flag_key == payload.flag_key,
        )
    )
    if not flag:
        flag = FeatureFlag(
            brand_id=payload.brand_id,
            flag_key=payload.flag_key,
            enabled=payload.enabled,
            description=payload.description,
            updated_by=admin.email or "admin",
        )
        db.add(flag)
    else:
        flag.enabled = payload.enabled
        flag.description = payload.description or flag.description
        flag.updated_by = admin.email or "admin"
    _write_audit(
        db,
        admin,
        "toggle_feature_flag",
        "feature_flag",
        payload.flag_key,
        payload.reason,
        {"brand_id": payload.brand_id, "enabled": payload.enabled},
    )
    db.commit()
    return {"flag_key": flag.flag_key, "enabled": flag.enabled}
