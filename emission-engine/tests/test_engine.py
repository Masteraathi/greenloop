import pytest

from emission_engine import (
    ActionInput,
    EmissionEngine,
    apply_monthly_co2e_cap,
    calculate_cold_wash,
    calculate_repair,
    calculate_return_recycle,
    calculate_reward_points,
    calculate_slow_delivery,
    load_default_registry,
)


def test_cold_wash_calculation_matches_india_grid() -> None:
    # (1.25 - 0.68) * 0.70 = 0.399
    assert calculate_cold_wash(1.25, 0.68, 0.70) == 0.399


def test_cold_wash_negative_delta_floors_at_zero() -> None:
    assert calculate_cold_wash(0.5, 1.0, 0.70) == 0.0


def test_repair_calculation_and_clamping() -> None:
    # 18.50 * (1 - 0.2) = 14.800
    assert calculate_repair(18.50, 0.2) == 14.8
    assert calculate_repair(18.50, 1.5) == 0.0


def test_slow_delivery_calculation() -> None:
    # (500 / 1000 * 400) * (0.60 - 0.05) = 200 * 0.55 = 110.0
    assert calculate_slow_delivery(500.0, 400.0, 0.60, 0.05) == 110.0


def test_slow_delivery_negative_factor_diff_floors_at_zero() -> None:
    assert calculate_slow_delivery(100.0, 50.0, 0.05, 0.60) == 0.0


def test_return_recycle_calculation() -> None:
    # 2.5 * (2.00 - 0.45) = 3.875
    assert calculate_return_recycle(2.5, 2.00, 0.45) == 3.875


def test_return_recycle_non_positive_weight() -> None:
    assert calculate_return_recycle(0.0, 2.0, 0.45) == 0.0
    assert calculate_return_recycle(-1.0, 2.0, 0.45) == 0.0


def test_reward_points_tier_2_repair_rounds_up_half() -> None:
    # 50 * 0.75 = 37.5 -> 38 points (spec Section 5.2)
    assert calculate_reward_points("repair", verification_tier=2) == 38


def test_reward_points_all_tiers_and_budget_cap() -> None:
    assert calculate_reward_points("cold_wash", verification_tier=1) == 3  # 10 * 0.25 = 2.5 -> 3
    assert calculate_reward_points("cold_wash", verification_tier=3) == 10
    assert calculate_reward_points("repair", verification_tier=3, remaining_brand_budget_points=25) == 25


def test_monthly_co2e_cap_enforcement() -> None:
    awarded, capped = apply_monthly_co2e_cap("cold_wash", 10.0, 20.0)
    assert awarded == 5.0
    assert capped is True


def test_factor_registry_loads_versions_and_publishes_new_immutable_version() -> None:
    reg = load_default_registry()
    assert reg.latest_version == "v2026.1"
    assert reg.get("grid:IN", "v2025.4") == 0.72
    assert reg.get("grid:IN", "v2026.1") == 0.70
    reg.publish_version("v2026.2", {"grid:IN": 0.68}, note="Q4 CEA update")
    assert reg.get("grid:IN", "v2026.1") == 0.70
    assert reg.get("grid:IN", "v2026.2") == 0.68


def test_engine_evaluate_pins_factor_version() -> None:
    engine = EmissionEngine()
    res_old = engine.evaluate(
        ActionInput(
            action="cold_wash",
            verification_tier=2,
            region="IN",
            kwh_hot=1.25,
            kwh_cold=0.68,
            factor_version="v2025.4",
        )
    )
    res_new = engine.evaluate(
        ActionInput(
            action="cold_wash",
            verification_tier=2,
            region="IN",
            kwh_hot=1.25,
            kwh_cold=0.68,
            factor_version="v2026.1",
        )
    )
    assert res_old.factor_version == "v2025.4"
    assert res_new.factor_version == "v2026.1"
    assert res_old.co2e_kg > res_new.co2e_kg
    assert res_new.points == 8  # 10 * 0.75 = 7.5 -> 8


def test_engine_evaluate_invalid_tier_raises() -> None:
    engine = EmissionEngine()
    with pytest.raises(ValueError):
        engine.evaluate(ActionInput(action="repair", embodied_co2e=18.5, verification_tier=99))
