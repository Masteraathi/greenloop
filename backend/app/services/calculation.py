"""Backend wrapper around greenloop-emission-engine with DB factor-version sync."""

from __future__ import annotations

import json
from datetime import datetime, timezone
from sqlalchemy import func, select
from sqlalchemy.orm import Session

from emission_engine import (
    ActionInput,
    ActionType,
    CalculationResult,
    EmissionEngine,
    FactorRecord,
    FactorRegistry,
    load_default_registry,
)
from app.core.config import settings
from app.db.models import Brand, EmissionFactorVersion, Event


def build_engine_from_db(db: Session) -> EmissionEngine:
    """Build an EmissionEngine loaded with CSV defaults plus any DB-published versions."""
    csv_path = settings.emission_factors_csv if settings.emission_factors_csv.exists() else None
    base_reg = load_default_registry(csv_path)
    records: list[FactorRecord] = []
    for ver in base_reg.versions:
        records.extend(base_reg.list_version(ver).values())

    db_versions = db.scalars(
        select(EmissionFactorVersion).order_by(EmissionFactorVersion.created_at.asc())
    ).all()
    reg = FactorRegistry(records)
    for row in db_versions:
        if row.version not in reg.versions:
            parsed: dict[str, dict] = json.loads(row.factors_json)
            updates = {k: float(v["value"]) for k, v in parsed.items()}
            reg.publish_version(row.version, updates, note=row.release_note)
    return EmissionEngine(reg)


def get_active_factor_version(db: Session) -> str:
    active = db.scalar(
        select(EmissionFactorVersion.version)
        .where(EmissionFactorVersion.is_active.is_(True))
        .order_by(EmissionFactorVersion.created_at.desc())
        .limit(1)
    )
    return active or "v2026.1"


def calculate_event_impact(
    db: Session,
    *,
    user_id: str,
    brand_id: str,
    action_type: ActionType,
    verification_tier: int,
    embodied_co2e: float = 0.0,
    weight_kg: float = 0.0,
    region: str = "IN",
    kwh_hot: float = 1.25,
    kwh_cold: float = 0.68,
    repair_share: float = 0.2,
    distance_km: float = 250.0,
    recovered_kg: float = 2.0,
    factor_version: str | None = None,
    **_extra: object,
) -> CalculationResult:
    now = datetime.now(timezone.utc)
    month_start = now.replace(day=1, hour=0, minute=0, second=0, microsecond=0)
    month_to_date = db.scalar(
        select(func.coalesce(func.sum(Event.co2e_kg), 0.0)).where(
            Event.user_id == user_id,
            Event.action_type == action_type,
            Event.status == "verified",
            Event.created_at >= month_start,
        )
    ) or 0.0

    brand = db.get(Brand, brand_id)
    remaining_budget: int | None = None
    if brand is not None:
        remaining_budget = max(0, brand.monthly_budget_points - brand.points_spent_this_month)

    engine = build_engine_from_db(db)
    active_ver = factor_version or get_active_factor_version(db)
    payload = ActionInput(
        action=action_type,
        verification_tier=verification_tier,
        region=region,
        kwh_hot=kwh_hot,
        kwh_cold=kwh_cold,
        embodied_co2e=embodied_co2e,
        repair_share=repair_share,
        weight_kg=weight_kg,
        distance_km=distance_km,
        recovered_kg=recovered_kg,
        month_to_date_co2e_kg=float(month_to_date),
        remaining_brand_budget_points=remaining_budget,
        factor_version=active_ver,
    )
    return engine.evaluate(payload)
