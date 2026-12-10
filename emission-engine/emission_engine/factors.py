"""Versioned emission factor loading and lookup."""

from __future__ import annotations

import csv
from dataclasses import dataclass
from pathlib import Path
from typing import Mapping


@dataclass(frozen=True)
class FactorRecord:
    """Single immutable emission factor entry for a specific version."""

    version: str
    factor_key: str
    scope_unit: str
    value: float
    note: str = ""


class FactorRegistry:
    """In-memory registry of versioned emission factors."""

    def __init__(self, records: list[FactorRecord]) -> None:
        self._by_version: dict[str, dict[str, FactorRecord]] = {}
        self._version_order: list[str] = []
        for rec in records:
            if rec.version not in self._by_version:
                self._by_version[rec.version] = {}
                self._version_order.append(rec.version)
            self._by_version[rec.version][rec.factor_key] = rec

    @property
    def versions(self) -> list[str]:
        """Return all known factor versions in load order."""
        return list(self._version_order)

    @property
    def latest_version(self) -> str:
        """Return the most recently loaded factor version."""
        if not self._version_order:
            raise ValueError("No emission factor versions loaded")
        return self._version_order[-1]

    def get(self, factor_key: str, version: str | None = None) -> float:
        """Return the numeric factor value for `factor_key` at `version`."""
        ver = version or self.latest_version
        if ver not in self._by_version:
            raise KeyError(f"Unknown emission factor version: {ver}")
        factors = self._by_version[ver]
        if factor_key not in factors:
            raise KeyError(f"Factor '{factor_key}' not found in version '{ver}'")
        return factors[factor_key].value

    def list_version(self, version: str | None = None) -> dict[str, FactorRecord]:
        """Return all factor records for the given (or latest) version."""
        ver = version or self.latest_version
        if ver not in self._by_version:
            raise KeyError(f"Unknown emission factor version: {ver}")
        return dict(self._by_version[ver])

    def publish_version(
        self,
        new_version: str,
        updates: Mapping[str, float],
        base_version: str | None = None,
        note: str = "",
    ) -> dict[str, FactorRecord]:
        """Create an immutable new factor version cloned from `base_version` with `updates`."""
        if new_version in self._by_version:
            raise ValueError(f"Factor version '{new_version}' already exists")
        base = self.list_version(base_version)
        new_records: dict[str, FactorRecord] = {}
        for key, rec in base.items():
            val = float(updates[key]) if key in updates else rec.value
            new_records[key] = FactorRecord(
                version=new_version,
                factor_key=key,
                scope_unit=rec.scope_unit,
                value=val,
                note=note or rec.note,
            )
        for key, val in updates.items():
            if key not in new_records:
                new_records[key] = FactorRecord(
                    version=new_version,
                    factor_key=key,
                    scope_unit="custom",
                    value=float(val),
                    note=note,
                )
        self._by_version[new_version] = new_records
        self._version_order.append(new_version)
        return dict(new_records)


def load_default_registry(csv_path: Path | None = None) -> FactorRegistry:
    """Load the bundled `emission_factors.csv` into a `FactorRegistry`."""
    target = csv_path or (Path(__file__).resolve().parent / "data" / "emission_factors.csv")
    records: list[FactorRecord] = []
    with target.open("r", encoding="utf-8", newline="") as handle:
        reader = csv.DictReader(handle)
        for row in reader:
            records.append(
                FactorRecord(
                    version=row["version"].strip(),
                    factor_key=row["factor_key"].strip(),
                    scope_unit=row["scope_unit"].strip(),
                    value=float(row["value"]),
                    note=row.get("note", "").strip(),
                )
            )
    return FactorRegistry(records)
