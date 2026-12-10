"""Idempotent seed script populating demo data matching the GreenLoop Stitch screens."""

from __future__ import annotations

import json
from datetime import datetime, timedelta, timezone

from sqlalchemy import select
from sqlalchemy.orm import Session

from emission_engine import load_default_registry
from app.core.config import settings
from app.core.security import hash_password
from app.db.models import (
    AuditLog,
    Brand,
    BrandIntegration,
    Consent,
    EmissionFactorVersion,
    Event,
    FeatureFlag,
    Follow,
    Notification,
    Post,
    Product,
    Profile,
    Proof,
    Report,
    RewardLedger,
    RewardOffer,
    User,
)
from app.services.hashing import sha256_bytes
from app.services.leaderboard_job import compute_monthly_leaderboard
from app.services.storage import storage


def seed_database(db: Session) -> None:
    if db.scalar(select(User.id).limit(1)) is not None:
        return

    now = datetime.now(timezone.utc)
    pw = hash_password("greenloop123")

    # 1. Brands
    ecohome = Brand(
        name="EcoHome Appliances",
        slug="ecohome",
        status="approved",
        contact_email="esg@ecohome.io",
        monthly_budget_points=50000,
        points_spent_this_month=4200,
        subscription_tier="Enterprise ESG",
        verification_rules_json=json.dumps(
            {
                "repair": {"require_photo": True, "allow_self_report": True},
                "return_recycle": {"require_photo": True, "require_dropoff_receipt": True},
                "cold_wash": {"require_photo": False, "max_daily": 2},
                "slow_delivery": {"require_photo": False},
            }
        ),
        reward_settings_json=json.dumps({"monthly_budget_points": 50000, "max_points_per_user_month": 500}),
    )
    nordic = Brand(
        name="NordicWear Apparel",
        slug="nordicwear",
        status="pending",
        contact_email="sustainability@nordicwear.com",
        monthly_budget_points=25000,
        subscription_tier="Growth ESG",
    )
    db.add_all([ecohome, nordic])
    db.flush()

    db.add(
        BrandIntegration(
            brand_id=ecohome.id,
            provider="Shopify",
            api_key_prefix="gl_live_shop91",
            api_key_hash=sha256_bytes(b"gl_live_shop91_demo"),
            status="connected",
            webhook_url="https://hooks.ecohome.io/greenloop",
        )
    )

    # 2. Users (Consumers, Brand Staff, Platform Admin)
    aathi = User(email="aathi@example.com", phone="+919876543210", password_hash=pw, role="consumer", full_name="Aathi")
    priya = User(email="priya@example.com", password_hash=pw, role="consumer", full_name="Priya")
    ravi = User(email="ravi@example.com", password_hash=pw, role="consumer", full_name="Ravi")
    brand_admin = User(email="brand@ecohome.io", password_hash=pw, role="brand_admin", brand_id=ecohome.id, full_name="Maya (EcoHome Admin)")
    brand_editor = User(email="editor@ecohome.io", password_hash=pw, role="brand_editor", brand_id=ecohome.id, full_name="Kiran (Verifier)")
    platform_admin = User(email="aarav@greenloop.io", password_hash=pw, role="platform_admin", full_name="Aarav (Super Admin)")
    db.add_all([aathi, priya, ravi, brand_admin, brand_editor, platform_admin])
    db.flush()

    # Consents & Profiles
    db.add_all(
        [
            Consent(user_id=aathi.id, proof_storage_opt_in=True, public_profile_opt_in=True, leaderboard_opt_in=True),
            Consent(user_id=priya.id, proof_storage_opt_in=True, public_profile_opt_in=True, leaderboard_opt_in=True),
            Consent(user_id=ravi.id, proof_storage_opt_in=True, public_profile_opt_in=True, leaderboard_opt_in=True),
        ]
    )
    db.add_all(
        [
            Profile(user_id=aathi.id, handle="aathi_eco", display_name="Aathi", bio="Fixing appliances and washing cold.", visibility="public"),
            Profile(user_id=priya.id, handle="priya_green", display_name="Priya", bio="Zero-waste electronics & cold cycles.", visibility="public"),
            Profile(user_id=ravi.id, handle="ravi_repairs", display_name="Ravi", bio="DIY repair enthusiast.", visibility="public"),
        ]
    )
    db.add_all(
        [
            Follow(follower_id=aathi.id, followee_id=priya.id),
            Follow(follower_id=aathi.id, followee_id=ravi.id),
            Follow(follower_id=priya.id, followee_id=aathi.id),
        ]
    )

    # 3. Products
    wm = Product(
        brand_id=ecohome.id,
        qr_code="GL-WM-X200",
        name="Washing Machine X200",
        category="Appliances",
        material_info="Recycled steel drum (62%), modular motor assembly, PFAS-free seals",
        repair_guide_url="https://ecohome.io/guides/wm-x200",
        repair_steps_json=json.dumps(
            [
                "Disconnect power and shut off water inlet valve.",
                "Open lower front service hatch to access drain filter.",
                "Replace worn gasket or clear lint trap, then run 30°C test cycle.",
            ]
        ),
        embodied_co2e=18.5,
        default_weight_kg=62.0,
    )
    laptop = Product(
        brand_id=ecohome.id,
        qr_code="GL-LP-L14",
        name="Laptop L14",
        category="Electronics",
        material_info="85% recycled aluminum chassis, user-replaceable battery & SSD",
        repair_guide_url="https://ecohome.io/guides/lp-l14",
        repair_steps_json=json.dumps(
            [
                "Power down and remove bottom Torx T5 screws.",
                "Disconnect battery ribbon cable before servicing.",
            ]
        ),
        embodied_co2e=42.0,
        default_weight_kg=1.4,
    )
    db.add_all([wm, laptop])
    db.flush()

    # 4. Emission Factors
    reg = load_default_registry(settings.emission_factors_csv)
    for ver in reg.versions:
        factors = {
            k: {"scope_unit": r.scope_unit, "value": r.value, "note": r.note}
            for k, r in reg.list_version(ver).items()
        }
        db.add(
            EmissionFactorVersion(
                version=ver,
                factors_json=json.dumps(factors),
                release_note="Initial 2026 DEFRA + CEA India baseline factors" if ver == "v2026.1" else "2025 baseline",
                created_by="Aarav",
                is_active=(ver == reg.latest_version),
            )
        )

    # 5. Events & Proofs
    sample_img = (
        b"\x89PNG\r\n\x1a\n\x00\x00\x00\rIHDR\x00\x00\x00\x01\x00\x00\x00\x01"
        b"\x08\x02\x00\x00\x00\x90wS\xde\x00\x00\x00\x0cIDATx\x9cc`\x00\x00\x00\x02\x00\x01H\xaf\xa4q\x00\x00\x00\x00IEND\xaeB`\x82"
    )
    proof_key_1 = storage.save_bytes("proofs", "png", sample_img)
    proof_key_2 = storage.save_bytes("proofs", "png", sample_img + b"v2")
    proof_key_dup = storage.save_bytes("proofs", "png", sample_img)

    e1 = Event(
        user_id=aathi.id,
        brand_id=ecohome.id,
        product_id=wm.id,
        action_type="repair",
        status="verified",
        verification_tier=3,
        co2e_kg=14.8,
        factor_version="v2026.1",
        formula_summary="18.5 * (1 - 0.2)",
        points_awarded=50,
        created_at=now - timedelta(days=3),
    )
    e2 = Event(
        user_id=aathi.id,
        brand_id=ecohome.id,
        product_id=wm.id,
        action_type="cold_wash",
        status="verified",
        verification_tier=2,
        co2e_kg=0.399,
        factor_version="v2026.1",
        formula_summary="(1.25 - 0.68) * 0.7 [grid:IN]",
        points_awarded=8,
        created_at=now - timedelta(days=1),
    )
    e3 = Event(
        user_id=aathi.id,
        brand_id=ecohome.id,
        product_id=laptop.id,
        action_type="return_recycle",
        status="verified",
        verification_tier=2,
        co2e_kg=3.1,
        factor_version="v2026.1",
        formula_summary="2.0 * (2.0 - 0.45)",
        points_awarded=15,
        created_at=now - timedelta(hours=12),
    )
    e_priya_1 = Event(
        user_id=priya.id,
        brand_id=ecohome.id,
        product_id=wm.id,
        action_type="cold_wash",
        status="verified",
        verification_tier=2,
        co2e_kg=0.4,
        factor_version="v2026.1",
        formula_summary="(1.25 - 0.68) * 0.7",
        points_awarded=8,
        created_at=now - timedelta(hours=4),
    )
    e_priya_2 = Event(
        user_id=priya.id,
        brand_id=ecohome.id,
        product_id=laptop.id,
        action_type="repair",
        status="verified",
        verification_tier=3,
        co2e_kg=33.6,
        factor_version="v2026.1",
        formula_summary="42.0 * (1 - 0.2)",
        points_awarded=50,
        created_at=now - timedelta(days=2),
    )
    e_flagged = Event(
        user_id=ravi.id,
        brand_id=ecohome.id,
        product_id=wm.id,
        action_type="repair",
        status="flagged",
        verification_tier=1,
        co2e_kg=0.0,
        points_awarded=0,
        flag_reason=f"Duplicate photo hash (SHA-256: {sha256_bytes(sample_img)[:10]}...)",
        created_at=now - timedelta(hours=3),
    )
    db.add_all([e1, e2, e3, e_priya_1, e_priya_2, e_flagged])
    db.flush()

    db.add_all(
        [
            Proof(event_id=e1.id, user_id=aathi.id, storage_key=proof_key_1, sha256_hash=sha256_bytes(sample_img), exif_stripped=True, status="checked"),
            Proof(event_id=e2.id, user_id=aathi.id, storage_key=proof_key_2, sha256_hash=sha256_bytes(sample_img + b"v2"), exif_stripped=True, status="checked"),
            Proof(event_id=e_flagged.id, user_id=ravi.id, storage_key=proof_key_dup, sha256_hash=sha256_bytes(sample_img), exif_stripped=True, status="flagged"),
        ]
    )

    # Rewards ledger & offers
    db.add_all(
        [
            RewardLedger(user_id=aathi.id, brand_id=ecohome.id, event_id=e1.id, delta_points=50, reason="Tier 3 repair confirmed"),
            RewardLedger(user_id=aathi.id, brand_id=ecohome.id, event_id=e2.id, delta_points=8, reason="Tier 2 cold wash proof checked"),
            RewardLedger(user_id=aathi.id, brand_id=ecohome.id, event_id=e3.id, delta_points=15, reason="Tier 2 return/recycle checked"),
            RewardOffer(brand_id=ecohome.id, title="15% off replacement parts", description="Valid on genuine EcoHome spares", points_cost=40, discount_code="ECO-PARTS-15"),
            RewardOffer(brand_id=ecohome.id, title="Free service call voucher", description="Technician visit for major appliances", points_cost=100, discount_code="ECO-CARE-FREE"),
        ]
    )

    # Community Posts
    p1 = Post(author_id=priya.id, text="Cold wash saved 0.4 kg CO2e on my morning cycle.", event_id=e_priya_1.id, status="published", created_at=now - timedelta(hours=2))
    p2 = Post(author_id=ravi.id, text="Good first repair! Replaced the drain filter using the step-by-step guide.", event_id=None, status="published", created_at=now - timedelta(hours=5))
    p3 = Post(author_id=aathi.id, text="Replaced the drum seal on my Washing Machine X200 — runs like new!", event_id=e1.id, status="published", created_at=now - timedelta(days=1))
    db.add_all([p1, p2, p3])
    db.flush()

    db.add(Report(reporter_id=aathi.id, target_type="post", target_id=p2.id, reason="Unverified repair claim check", status="open"))
    db.add(
        AuditLog(
            actor_id=platform_admin.id,
            actor_role="platform_admin",
            action="seed_initial_factors",
            target_type="emission_factor_version",
            target_id="v2026.1",
            reason="Initial platform setup with v2026.1 DEFRA + CEA factors",
        )
    )
    db.add_all(
        [
            FeatureFlag(brand_id=ecohome.id, flag_key="tier2_auto_proof_check", enabled=True, description="Enable automatic Tier 2 proof checking", updated_by="aarav@greenloop.io"),
            FeatureFlag(brand_id=ecohome.id, flag_key="esg_pdf_export", enabled=True, description="Allow PDF ESG Scope 3 export", updated_by="aarav@greenloop.io"),
        ]
    )
    db.add(
        Notification(
            user_id=aathi.id,
            title="Repair confirmed by EcoHome",
            body="Your Tier 3 Washing Machine X200 repair earned 50 points.",
            category="proof",
        )
    )
    db.commit()
    compute_monthly_leaderboard(db)


if __name__ == "__main__":
    from app.db.session import Base, SessionLocal, engine

    Base.metadata.create_all(bind=engine)
    with SessionLocal() as session:
        seed_database(session)
        print("Seeded GreenLoop database successfully.")
