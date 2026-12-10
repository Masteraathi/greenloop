"""Domain rules enforcing privacy, verification tiers, anti-fraud, and moderation."""

from __future__ import annotations

from datetime import datetime, timedelta, timezone
from sqlalchemy import func, select
from sqlalchemy.orm import Session

from app.db.models import Block, Consent, Event, Follow, Post, Profile, Proof, Report

MAX_VERIFIED_ACTIONS_PER_DAY = 3
SAME_PRODUCT_COOLDOWN_DAYS = 30
REPEAT_OFFENDER_WINDOW_DAYS = 90
REPEAT_OFFENDER_THRESHOLD = 3
SUSPENSION_DAYS = 30


def check_duplicate_proof_hash(db: Session, sha256_hash: str, current_proof_id: str | None = None) -> bool:
    """Return True if another proof already exists with the same SHA-256 hash."""
    stmt = select(Proof.id).where(Proof.sha256_hash == sha256_hash)
    if current_proof_id:
        stmt = stmt.where(Proof.id != current_proof_id)
    return db.execute(stmt.limit(1)).first() is not None


def check_velocity_violations(
    db: Session,
    user_id: str,
    product_id: str,
    now: datetime | None = None,
) -> str | None:
    """Return a flag reason string if the velocity or 30-day same-product rule is triggered."""
    ts = now or datetime.now(timezone.utc)
    day_start = ts.replace(hour=0, minute=0, second=0, microsecond=0)
    daily_count = db.scalar(
        select(func.count(Event.id)).where(
            Event.user_id == user_id,
            Event.status == "verified",
            Event.created_at >= day_start,
        )
    ) or 0
    if daily_count >= MAX_VERIFIED_ACTIONS_PER_DAY:
        return f"Velocity limit exceeded: {daily_count} verified actions already logged today"

    cooldown_cutoff = ts - timedelta(days=SAME_PRODUCT_COOLDOWN_DAYS)
    recent_same_product = db.scalar(
        select(func.count(Event.id)).where(
            Event.user_id == user_id,
            Event.product_id == product_id,
            Event.status.in_(["verified", "pending"]),
            Event.created_at >= cooldown_cutoff,
        )
    ) or 0
    if recent_same_product >= 2:
        return "Same product logged twice within 30 days"
    return None


def is_blocked(db: Session, user_a: str, user_b: str) -> bool:
    """Return True if either user has blocked the other."""
    row = db.execute(
        select(Block.id).where(
            ((Block.blocker_id == user_a) & (Block.blocked_id == user_b))
            | ((Block.blocker_id == user_b) & (Block.blocked_id == user_a))
        ).limit(1)
    ).first()
    return row is not None


def can_view_profile(db: Session, viewer_id: str, target_profile: Profile) -> bool:
    """Backend enforcement of profile visibility (`private`, `followers`, `public`) and blocks."""
    if viewer_id == target_profile.user_id:
        return True
    if is_blocked(db, viewer_id, target_profile.user_id):
        return False
    if target_profile.visibility == "public":
        return True
    if target_profile.visibility == "followers":
        follows = db.execute(
            select(Follow.id).where(
                Follow.follower_id == viewer_id,
                Follow.followee_id == target_profile.user_id,
            ).limit(1)
        ).first()
        return follows is not None
    return False


def has_verified_badge(db: Session, user_id: str) -> bool:
    """True when user has >= 3 Tier 2 or Tier 3 verified events and 0 upheld reports in 90 days."""
    tier_count = db.scalar(
        select(func.count(Event.id)).where(
            Event.user_id == user_id,
            Event.status == "verified",
            Event.verification_tier >= 2,
        )
    ) or 0
    if tier_count < 3:
        return False
    upheld_reports = count_recent_upheld_reports(db, user_id)
    return upheld_reports == 0


def count_recent_upheld_reports(db: Session, target_user_id: str) -> int:
    """Count upheld reports against the user's profile or their posts in the past 90 days."""
    cutoff = datetime.now(timezone.utc) - timedelta(days=REPEAT_OFFENDER_WINDOW_DAYS)
    user_post_ids = select(Post.id).where(Post.author_id == target_user_id)
    count = db.scalar(
        select(func.count(Report.id)).where(
            Report.status == "upheld",
            Report.created_at >= cutoff,
            (
                ((Report.target_type == "profile") & (Report.target_id == target_user_id))
                | ((Report.target_type == "post") & (Report.target_id.in_(user_post_ids)))
            ),
        )
    )
    return int(count or 0)


def apply_repeat_offender_check(db: Session, target_user_id: str) -> bool:
    """Suspend posting for 30 days if user has >= 3 upheld reports in 90 days. Returns True if suspended."""
    if count_recent_upheld_reports(db, target_user_id) >= REPEAT_OFFENDER_THRESHOLD:
        profile = db.get(Profile, target_user_id)
        if profile:
            profile.suspended_until = datetime.now(timezone.utc) + timedelta(days=SUSPENSION_DAYS)
            return True
    return False


def is_leaderboard_eligible(db: Session, user_id: str, month_start: datetime) -> bool:
    """Eligible only if leaderboard opted-in, >=2 verified events this month, and 0 open flags."""
    consent = db.get(Consent, user_id)
    if not consent or not consent.leaderboard_opt_in:
        return False
    open_flags = db.scalar(
        select(func.count(Event.id)).where(
            Event.user_id == user_id,
            Event.status == "flagged",
        )
    ) or 0
    if open_flags > 0:
        return False
    verified_this_month = db.scalar(
        select(func.count(Event.id)).where(
            Event.user_id == user_id,
            Event.status == "verified",
            Event.created_at >= month_start,
        )
    ) or 0
    return verified_this_month >= 2
