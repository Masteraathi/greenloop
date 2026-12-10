"""Monthly CO2e caps and verification-tier reward calculations."""

from __future__ import annotations

ACTION_BASE_POINTS: dict[str, int] = {
    "repair": 50,
    "return_recycle": 20,
    "cold_wash": 10,
    "slow_delivery": 5,
}

TIER_MULTIPLIERS: dict[int, float] = {
    1: 0.25,  # Self-reported (no proof)
    2: 0.75,  # Proof checked (hash + content check)
    3: 1.00,  # Brand confirmed
}

DEFAULT_MONTHLY_CO2E_CAPS_KG: dict[str, float] = {
    "cold_wash": 25.0,
    "repair": 250.0,
    "slow_delivery": 30.0,
    "return_recycle": 100.0,
}


def apply_monthly_co2e_cap(
    action: str,
    proposed_co2e_kg: float,
    month_to_date_co2e_kg: float,
    cap_overrides: dict[str, float] | None = None,
) -> tuple[float, bool]:
    """Clamp `proposed_co2e_kg` so user's monthly total for `action` does not exceed the cap.

    Returns `(awarded_co2e_kg, was_capped)`.
    """
    caps = cap_overrides if cap_overrides is not None else DEFAULT_MONTHLY_CO2E_CAPS_KG
    cap = caps.get(action)
    if cap is None:
        return round(max(0.0, proposed_co2e_kg), 3), False
    remaining = max(0.0, cap - max(0.0, month_to_date_co2e_kg))
    if proposed_co2e_kg > remaining:
        return round(remaining, 3), True
    return round(max(0.0, proposed_co2e_kg), 3), False


def calculate_reward_points(
    action: str,
    verification_tier: int,
    remaining_brand_budget_points: int | None = None,
    base_points_override: int | None = None,
) -> int:
    """Compute integer reward points = round(base_points * tier_multiplier), bounded by brand budget."""
    if verification_tier not in TIER_MULTIPLIERS:
        raise ValueError(f"Unsupported verification tier: {verification_tier}")
    if action not in ACTION_BASE_POINTS and base_points_override is None:
        raise ValueError(f"Unsupported action type: {action}")

    base = base_points_override if base_points_override is not None else ACTION_BASE_POINTS[action]
    raw_points = base * TIER_MULTIPLIERS[verification_tier]
    # Standard half-up rounding for clean .5 values (e.g. 50 * 0.75 = 37.5 -> 38)
    points = int(raw_points + 0.5)
    if remaining_brand_budget_points is not None:
        points = min(points, max(0, remaining_brand_budget_points))
    return max(0, points)
