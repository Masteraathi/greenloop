"""Proof upload, SHA-256 duplicate detection, and HMAC-signed private media serving."""

from __future__ import annotations

import json
from typing import Annotated

from fastapi import APIRouter, Depends, File, Form, HTTPException, Query, Response, UploadFile, status
from sqlalchemy import select
from sqlalchemy.orm import Session

from app.db.models import Brand, Consent, Event, Product, Proof, RewardLedger, User
from app.db.session import get_db
from app.domain.rules import check_duplicate_proof_hash
from app.services.calculation import calculate_event_impact
from app.services.hashing import sha256_bytes
from app.services.notifications import notify_user
from app.services.storage import storage

from .deps import require_consumer

router = APIRouter(prefix="/proofs", tags=["proofs"])


@router.post("/upload", status_code=status.HTTP_201_CREATED)
async def upload_proof(
    event_id: Annotated[str, Form(...)],
    exif_stripped: Annotated[bool, Form()] = True,
    duration_sec: Annotated[float | None, Form()] = None,
    file: UploadFile = File(...),
    user: Annotated[User, Depends(require_consumer)] = ...,
    db: Annotated[Session, Depends(get_db)] = ...,
) -> dict:
    consent = db.get(Consent, user.id)
    if not consent or not consent.proof_storage_opt_in:
        raise HTTPException(
            status_code=status.HTTP_403_FORBIDDEN,
            detail="Proof storage opt-in consent is required before uploading proof",
        )
    ev = db.get(Event, event_id)
    if not ev or ev.user_id != user.id:
        raise HTTPException(status_code=status.HTTP_404_NOT_FOUND, detail="Event not found")
    if duration_sec is not None and duration_sec > 30.0:
        raise HTTPException(status_code=status.HTTP_400_BAD_REQUEST, detail="Video proof max duration is 30 seconds")

    content = await file.read()
    if not content:
        raise HTTPException(status_code=status.HTTP_400_BAD_REQUEST, detail="Empty file")

    digest = sha256_bytes(content)
    ext = (file.filename or "proof.jpg").rsplit(".", 1)[-1]
    storage_key = storage.save_bytes("proofs", ext, content)

    is_duplicate = check_duplicate_proof_hash(db, digest)
    proof_status = "flagged" if is_duplicate else "checked"

    proof = Proof(
        event_id=ev.id,
        user_id=user.id,
        storage_key=storage_key,
        sha256_hash=digest,
        media_type=file.content_type or "image/jpeg",
        duration_sec=duration_sec,
        exif_stripped=exif_stripped,
        status=proof_status,
    )
    db.add(proof)

    if is_duplicate:
        ev.status = "flagged"
        ev.flag_reason = f"Duplicate proof hash detected (SHA-256: {digest[:12]}...)"
        notify_user(db, user.id, "Proof flagged", ev.flag_reason, "proof")
    else:
        # Tier 2 proof checked: passes hash + content check
        product = db.get(Product, ev.product_id)
        meta = json.loads(ev.metadata_json or "{}")
        calc = calculate_event_impact(
            db,
            user_id=user.id,
            brand_id=ev.brand_id,
            action_type=ev.action_type,  # type: ignore[arg-type]
            verification_tier=2,
            embodied_co2e=product.embodied_co2e if product else 18.5,
            weight_kg=product.default_weight_kg if product else 2.0,
            **meta,
        )
        ev.status = "verified"
        ev.verification_tier = 2
        ev.co2e_kg = calc.co2e_kg
        ev.factor_version = calc.factor_version
        ev.formula_summary = calc.formula_summary
        ev.points_awarded = calc.points
        if calc.points > 0:
            brand = db.get(Brand, ev.brand_id)
            if brand:
                brand.points_spent_this_month += calc.points
            db.add(
                RewardLedger(
                    user_id=user.id,
                    brand_id=ev.brand_id,
                    event_id=ev.id,
                    delta_points=calc.points,
                    reason=f"Tier 2 proof checked ({ev.action_type})",
                )
            )
        notify_user(
            db,
            user.id,
            "Proof verified (Tier 2)",
            f"Earned {calc.points} pts and saved {calc.co2e_kg} kg CO2e.",
            "proof",
        )

    db.commit()
    return {
        "proof_id": proof.id,
        "event_id": ev.id,
        "status": ev.status,
        "verification_tier": ev.verification_tier,
        "co2e_kg": ev.co2e_kg,
        "points_awarded": ev.points_awarded,
        "sha256_hash": digest,
        "signed_url": storage.build_signed_url(storage_key),
    }


@router.get("/mine")
def list_my_proofs(
    user: Annotated[User, Depends(require_consumer)],
    db: Annotated[Session, Depends(get_db)],
) -> dict:
    rows = db.scalars(
        select(Proof).where(Proof.user_id == user.id).order_by(Proof.created_at.desc())
    ).all()
    items = []
    for p in rows:
        ev = db.get(Event, p.event_id)
        prod = db.get(Product, ev.product_id) if ev else None
        items.append(
            {
                "id": p.id,
                "event_id": p.event_id,
                "product_name": prod.name if prod else "",
                "action_type": ev.action_type if ev else "",
                "status": ev.status if ev else p.status,
                "verification_tier": ev.verification_tier if ev else 1,
                "co2e_kg": ev.co2e_kg if ev else 0.0,
                "points_awarded": ev.points_awarded if ev else 0,
                "reason": (ev.rejection_reason or ev.flag_reason) if ev else None,
                "sha256_hash": p.sha256_hash,
                "signed_url": storage.build_signed_url(p.storage_key),
                "created_at": p.created_at.isoformat(),
            }
        )
    return {"items": items}


@router.get("/media")
def get_signed_media(
    key: str = Query(...),
    exp: int = Query(...),
    sig: str = Query(...),
) -> Response:
    """Serve private media only when HMAC signature and expiration are valid."""
    if not storage.verify_signed_params(key, exp, sig):
        raise HTTPException(status_code=status.HTTP_403_FORBIDDEN, detail="Invalid or expired signed URL")
    try:
        data = storage.read_bytes(key)
    except FileNotFoundError as exc:
        raise HTTPException(status_code=status.HTTP_404_NOT_FOUND, detail="Media not found") from exc
    media_type = "image/png" if key.endswith(".png") else "image/jpeg"
    return Response(content=data, media_type=media_type)
