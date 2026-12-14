"use client";

import React, { useEffect, useState } from "react";
import { AdminShell } from "@/components/AdminShell";
import { useGreenLoop } from "@/lib/greenloop-context";

export default function BrandRewardSettingsPage() {
  const { actor, brands, saveRewardSettings } = useGreenLoop();
  const brand = brands.find((b) => b.id === actor?.brandId) || brands[0];

  const [budget, setBudget] = useState(brand?.monthly_points_budget ?? 0);
  const [cap, setCap] = useState(brand?.monthly_user_co2e_cap ?? 0);
  const [pauseOnBudget, setPauseOnBudget] = useState(brand?.pause_rewards_on_budget ?? true);
  const [saved, setSaved] = useState(false);

  useEffect(() => {
    if (brand) {
      setBudget(brand.monthly_points_budget);
      setCap(brand.monthly_user_co2e_cap);
      setPauseOnBudget(brand.pause_rewards_on_budget);
    }
  }, [brand]);

  const handleSave = async (e: React.FormEvent) => {
    e.preventDefault();
    await saveRewardSettings({
      monthly_points_budget: Number(budget),
      monthly_user_co2e_cap: Number(cap),
      pause_rewards_on_budget: pauseOnBudget,
    });
    setSaved(true);
    setTimeout(() => setSaved(false), 2500);
  };

  return (
    <AdminShell
      portal="brand"
      title="Reward settings"
      subtitle="Points budget, monthly CO2e caps, and discount rules"
    >
      {saved && (
        <div className="rounded-xl bg-success-container text-on-success-container px-4 py-3 font-label text-[13px] font-semibold">
          Reward settings updated.
        </div>
      )}

      <form onSubmit={handleSave} className="rounded-2xl bg-light-surface-container-lowest border border-light-outline-variant p-6 max-w-2xl flex flex-col gap-5">
        <label className="flex flex-col gap-1.5">
          <span className="font-label text-[14px] font-semibold">Monthly points budget</span>
          <input
            type="number"
            min={0}
            value={budget}
            onChange={(e) => setBudget(Number(e.target.value))}
            className="rounded-xl bg-light-surface-container-low border border-light-outline-variant px-3.5 py-2.5 font-mono text-[14px]"
          />
          <span className="font-label text-[12px] text-light-on-surface-variant">
            Tier multipliers: Tier 1 (0.25×) • Tier 2 (0.75×) • Tier 3 (1.00×)
          </span>
        </label>

        <label className="flex flex-col gap-1.5">
          <span className="font-label text-[14px] font-semibold">Monthly cap per user (kg CO2e)</span>
          <input
            type="number"
            min={1}
            value={cap}
            onChange={(e) => setCap(Number(e.target.value))}
            className="rounded-xl bg-light-surface-container-low border border-light-outline-variant px-3.5 py-2.5 font-mono text-[14px]"
          />
        </label>

        <label className="flex items-start justify-between gap-4 p-4 rounded-xl bg-light-surface-container-low border border-light-outline-variant cursor-pointer">
          <div>
            <p className="font-title text-[15px] font-semibold">Pause rewards when budget is reached</p>
            <p className="font-body text-[13px] text-light-on-surface-variant">
              Actions still log verified CO2e, but points pause until the next billing cycle.
            </p>
          </div>
          <input
            type="checkbox"
            checked={pauseOnBudget}
            onChange={(e) => setPauseOnBudget(e.target.checked)}
            className="h-5 w-5 accent-light-primary mt-1"
          />
        </label>

        <div className="flex justify-end">
          <button
            type="submit"
            disabled={!brand}
            className="px-6 py-2.5 rounded-full bg-light-primary text-light-on-primary font-label text-[14px] font-semibold hover:bg-light-primary-container disabled:opacity-50"
          >
            Save settings
          </button>
        </div>
      </form>
    </AdminShell>
  );
}
