"""GreenLoop avoided-emissions and reward calculation package."""

from .calculators import (
    calculate_cold_wash,
    calculate_repair,
    calculate_return_recycle,
    calculate_slow_delivery,
)
from .caps import (
    ACTION_BASE_POINTS,
    DEFAULT_MONTHLY_CO2E_CAPS_KG,
    TIER_MULTIPLIERS,
    apply_monthly_co2e_cap,
    calculate_reward_points,
)
from .engine import ActionInput, ActionType, CalculationResult, EmissionEngine
from .factors import FactorRecord, FactorRegistry, load_default_registry

__all__ = [
    "ACTION_BASE_POINTS",
    "ActionInput",
    "ActionType",
    "CalculationResult",
    "DEFAULT_MONTHLY_CO2E_CAPS_KG",
    "EmissionEngine",
    "FactorRecord",
    "FactorRegistry",
    "TIER_MULTIPLIERS",
    "apply_monthly_co2e_cap",
    "calculate_cold_wash",
    "calculate_repair",
    "calculate_return_recycle",
    "calculate_reward_points",
    "calculate_slow_delivery",
    "load_default_registry",
]
