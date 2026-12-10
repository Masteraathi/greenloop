"""Unified GreenLoop emission and reward calculation entrypoint."""

from __future__ import annotations

from dataclasses import dataclass
from typing import Literal

from .calculators import (
    calculate_cold_wash,
    calculate_repair,
    calculate_return_recycle,
    calculate_slow_delivery,
)
from .caps import apply_monthly_co2e_cap, calculate_reward_points
from .factors import FactorRegistry, load_default_registry

ActionType = Literal["cold_wash", "repair", "slow_delivery", "return_recycle"]


@dataclass(frozen=True)
class ActionInput:
    """Normalized inputs for calculating avoided CO2e and points for a single event."""

    action: ActionType
    verification_tier: int = 1
    region: str = "IN"
    kwh_hot: float = 1.25
    kwh_cold: float = 0.68
    embodied_co2e: float = 0.0
    repair_share: float = 0.2
    weight_kg: float = 0.0
    distance_km: float = 0.0
    recovered_kg: float = 0.0
    virgin_factor_key: str = "material:virgin"
    recycled_factor_key: str = "material:recycled"
    month_to_date_co2e_kg: float = 0.0
    remaining_brand_budget_points: int | None = None
    factor_version: str | None = None


@dataclass(frozen=True)
class CalculationResult:
    """Authoritative backend calculation result stored alongside the event."""

    action: ActionType
    co2e_kg: float
    raw_co2e_kg: float
    capped: bool
    points: int
    verification_tier: int
    factor_version: str
    formula_summary: str


class EmissionEngine:
    """Orchestrates factor lookup, formula execution, monthly capping, and points math."""

    def __init__(self, registry: FactorRegistry | None = None) -> None:
        self.registry = registry or load_default_registry()

    def evaluate(self, payload: ActionInput) -> CalculationResult:
        """Compute avoided emissions and reward points for `payload`."""
        version = payload.factor_version or self.registry.latest_version

        if payload.action == "cold_wash":
            grid_key = f"grid:{payload.region.upper()}"
            try:
                grid_factor = self.registry.get(grid_key, version)
            except KeyError:
                grid_key = "grid:DEFAULT"
                grid_factor = self.registry.get(grid_key, version)
            raw_co2e = calculate_cold_wash(payload.kwh_hot, payload.kwh_cold, grid_factor)
            formula = f"({payload.kwh_hot} - {payload.kwh_cold}) * {grid_factor} [{grid_key}]"
        elif payload.action == "repair":
            embodied = payload.embodied_co2e
            if embodied <= 0:
                embodied = self.registry.get("repair:appliance_base", version)
            raw_co2e = calculate_repair(embodied, payload.repair_share)
            formula = f"{embodied} * (1 - {payload.repair_share})"
        elif payload.action == "slow_delivery":
            fast_f = self.registry.get("transport:fast", version)
            slow_f = self.registry.get("transport:slow", version)
            raw_co2e = calculate_slow_delivery(
                payload.weight_kg,
                payload.distance_km,
                fast_f,
                slow_f,
            )
            formula = (
                f"({payload.weight_kg} / 1000 * {payload.distance_km}) * ({fast_f} - {slow_f})"
            )
        elif payload.action == "return_recycle":
            virgin_f = self.registry.get(payload.virgin_factor_key, version)
            recycled_f = self.registry.get(payload.recycled_factor_key, version)
            raw_co2e = calculate_return_recycle(payload.recovered_kg, virgin_f, recycled_f)
            formula = f"{payload.recovered_kg} * ({virgin_f} - {recycled_f})"
        else:
            raise ValueError(f"Unknown action type: {payload.action}")

        awarded_co2e, capped = apply_monthly_co2e_cap(
            action=payload.action,
            proposed_co2e_kg=raw_co2e,
            month_to_date_co2e_kg=payload.month_to_date_co2e_kg,
        )
        points = calculate_reward_points(
            action=payload.action,
            verification_tier=payload.verification_tier,
            remaining_brand_budget_points=payload.remaining_brand_budget_points,
        )
        return CalculationResult(
            action=payload.action,
            co2e_kg=awarded_co2e,
            raw_co2e_kg=raw_co2e,
            capped=capped,
            points=points,
            verification_tier=payload.verification_tier,
            factor_version=version,
            formula_summary=formula,
        )
