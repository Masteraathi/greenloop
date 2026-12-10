"""Authentication, consent, data export, and account deletion routes."""

from __future__ import annotations

from datetime import datetime, timezone
from typing import Annotated

from fastapi import APIRouter, Depends, HTTPException, status
from pydantic import BaseModel, Field
from sqlalchemy import select
from sqlalchemy.orm import Session

from app.core.security import create_access_token, hash_password, verify_password
from app.db.models import Consent, Event, Post, Profile, RewardLedger, User
from app.db.session import get_db

from .deps import get_current_user

router = APIRouter(prefix="/auth", tags=["auth"])


class RegisterRequest(BaseModel):
    identifier: str = Field(..., min_length=3, description="Email or phone number")
    password: str = Field(..., min_length=4)
    full_name: str | None = None


class LoginRequest(BaseModel):
    identifier: str
    password: str


class ConsentRequest(BaseModel):
    proof_storage_opt_in: bool
    public_profile_opt_in: bool
    leaderboard_opt_in: bool = False


class AuthResponse(BaseModel):
    access_token: str
    token_type: str = "bearer"
    user_id: str
    role: str
    brand_id: str | None = None
    display_name: str | None = None
    has_profile: bool = False


def _find_user_by_identifier(db: Session, identifier: str) -> User | None:
    ident = identifier.strip()
    if "@" in ident:
        return db.scalar(select(User).where(User.email == ident.lower()))
    return db.scalar(select(User).where(User.phone == ident))


@router.post("/register", response_model=AuthResponse, status_code=status.HTTP_201_CREATED)
def register(payload: RegisterRequest, db: Annotated[Session, Depends(get_db)]) -> AuthResponse:
    ident = payload.identifier.strip()
    if _find_user_by_identifier(db, ident):
        raise HTTPException(status_code=status.HTTP_409_CONFLICT, detail="Account already exists")
    is_email = "@" in ident
    user = User(
        email=ident.lower() if is_email else None,
        phone=None if is_email else ident,
        password_hash=hash_password(payload.password),
        role="consumer",
        full_name=payload.full_name,
    )
    db.add(user)
    db.flush()
    db.add(
        Consent(
            user_id=user.id,
            proof_storage_opt_in=False,
            public_profile_opt_in=False,
            leaderboard_opt_in=False,
        )
    )
    db.commit()
    token = create_access_token(user.id, user.role)
    return AuthResponse(access_token=token, user_id=user.id, role=user.role, has_profile=False)


@router.post("/login", response_model=AuthResponse)
def login(payload: LoginRequest, db: Annotated[Session, Depends(get_db)]) -> AuthResponse:
    user = _find_user_by_identifier(db, payload.identifier)
    if not user or user.is_deleted or not verify_password(payload.password, user.password_hash):
        raise HTTPException(status_code=status.HTTP_401_UNAUTHORIZED, detail="Invalid credentials")
    profile = db.get(Profile, user.id)
    token = create_access_token(
        user.id,
        user.role,
        {"brand_id": user.brand_id} if user.brand_id else None,
    )
    return AuthResponse(
        access_token=token,
        user_id=user.id,
        role=user.role,
        brand_id=user.brand_id,
        display_name=profile.display_name if profile else user.full_name,
        has_profile=profile is not None,
    )


@router.post("/otp-request")
def request_otp(identifier: str) -> dict:
    """Simulated OTP dispatch for local development."""
    return {"sent": True, "identifier": identifier, "dev_hint": "Use password/OTP 'greenloop123' in dev"}


@router.get("/consent")
def get_consent(
    user: Annotated[User, Depends(get_current_user)],
    db: Annotated[Session, Depends(get_db)],
) -> dict:
    consent = db.get(Consent, user.id)
    if not consent:
        return {"proof_storage_opt_in": False, "public_profile_opt_in": False, "leaderboard_opt_in": False}
    return {
        "proof_storage_opt_in": consent.proof_storage_opt_in,
        "public_profile_opt_in": consent.public_profile_opt_in,
        "leaderboard_opt_in": consent.leaderboard_opt_in,
    }


@router.put("/consent")
def update_consent(
    payload: ConsentRequest,
    user: Annotated[User, Depends(get_current_user)],
    db: Annotated[Session, Depends(get_db)],
) -> dict:
    consent = db.get(Consent, user.id)
    if not consent:
        consent = Consent(user_id=user.id)
        db.add(consent)
    consent.proof_storage_opt_in = payload.proof_storage_opt_in
    consent.public_profile_opt_in = payload.public_profile_opt_in
    consent.leaderboard_opt_in = payload.leaderboard_opt_in
    db.commit()
    return {
        "proof_storage_opt_in": consent.proof_storage_opt_in,
        "public_profile_opt_in": consent.public_profile_opt_in,
        "leaderboard_opt_in": consent.leaderboard_opt_in,
    }


@router.get("/me")
def get_me(
    user: Annotated[User, Depends(get_current_user)],
    db: Annotated[Session, Depends(get_db)],
) -> dict:
    profile = db.get(Profile, user.id)
    consent = db.get(Consent, user.id)
    return {
        "user_id": user.id,
        "email": user.email,
        "phone": user.phone,
        "role": user.role,
        "brand_id": user.brand_id,
        "profile": {
            "handle": profile.handle,
            "display_name": profile.display_name,
            "bio": profile.bio,
            "visibility": profile.visibility,
        }
        if profile
        else None,
        "consent": {
            "proof_storage_opt_in": consent.proof_storage_opt_in if consent else False,
            "public_profile_opt_in": consent.public_profile_opt_in if consent else False,
            "leaderboard_opt_in": consent.leaderboard_opt_in if consent else False,
        },
    }


@router.get("/export-data")
def export_my_data(
    user: Annotated[User, Depends(get_current_user)],
    db: Annotated[Session, Depends(get_db)],
) -> dict:
    """GDPR/DPDP personal data export for the signed-in consumer."""
    profile = db.get(Profile, user.id)
    events = db.scalars(select(Event).where(Event.user_id == user.id)).all()
    rewards = db.scalars(select(RewardLedger).where(RewardLedger.user_id == user.id)).all()
    posts = db.scalars(select(Post).where(Post.author_id == user.id)).all()
    return {
        "exported_at": datetime.now(timezone.utc).isoformat(),
        "user": {"id": user.id, "email": user.email, "phone": user.phone, "role": user.role},
        "profile": {
            "handle": profile.handle,
            "display_name": profile.display_name,
            "visibility": profile.visibility,
        }
        if profile
        else None,
        "events": [
            {
                "id": e.id,
                "action_type": e.action_type,
                "status": e.status,
                "co2e_kg": e.co2e_kg,
                "points_awarded": e.points_awarded,
                "factor_version": e.factor_version,
                "created_at": e.created_at.isoformat(),
            }
            for e in events
        ],
        "rewards": [
            {"id": r.id, "delta_points": r.delta_points, "reason": r.reason, "created_at": r.created_at.isoformat()}
            for r in rewards
        ],
        "posts": [{"id": p.id, "text": p.text, "status": p.status} for p in posts],
    }


@router.delete("/account")
def delete_account(
    user: Annotated[User, Depends(get_current_user)],
    db: Annotated[Session, Depends(get_db)],
) -> dict:
    """Soft-delete user account and anonymize PII while preserving immutable audit events."""
    user.is_deleted = True
    user.deleted_at = datetime.now(timezone.utc)
    user.email = None
    user.phone = None
    user.full_name = None
    profile = db.get(Profile, user.id)
    if profile:
        profile.visibility = "private"
        profile.display_name = "Deleted User"
        profile.bio = ""
    db.commit()
    return {"deleted": True}
