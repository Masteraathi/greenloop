"""Pure avoided-emissions (CO2e) calculators for GreenLoop actions.

All formulas floor negative outcomes at 0.0 and round to 3 decimal places,
matching Section 5.1 of GreenLoop: Full Project Structure (v3).
"""

from __future__ import annotations


def _floor_and_round(value: float) -> float:
    return round(max(0.0, float(value)), 3)


def calculate_cold_wash(kwh_hot: float, kwh_cold: float, grid_factor: float) -> float:
    """Compute avoided kg CO2e for switching from a hot wash to a cold wash."""
    return _floor_and_round((kwh_hot - kwh_cold) * grid_factor)


def calculate_repair(embodied_co2e: float, repair_share: float) -> float:
    """Compute avoided kg CO2e for repairing a product instead of replacing it."""
    clamped_share = max(0.0, min(1.0, float(repair_share)))
    return _floor_and_round(embodied_co2e * (1.0 - clamped_share))


def calculate_slow_delivery(
    weight_kg: float,
    distance_km: float,
    fast_factor: float,
    slow_factor: float,
) -> float:
    """Compute avoided kg CO2e for choosing consolidated slow delivery."""
    if weight_kg <= 0 or distance_km <= 0:
        return 0.0
    tonnes = weight_kg / 1000.0
    return _floor_and_round(tonnes * distance_km * (fast_factor - slow_factor))


def calculate_return_recycle(
    recovered_kg: float,
    virgin_factor: float,
    recycled_factor: float,
) -> float:
    """Compute avoided kg CO2e for returning or recycling product material."""
    if recovered_kg <= 0:
        return 0.0
    return _floor_and_round(recovered_kg * (virgin_factor - recycled_factor))
