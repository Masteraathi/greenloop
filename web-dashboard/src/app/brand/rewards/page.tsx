'use client';

import { useEffect, useState } from 'react';
import { BrandShell } from '@/components/BrandShell';
import { apiFetch } from '@/lib/api';

export default function BrandRewardSettingsPage() {
  const [budget, setBudget] = useState(50000);
  const [maxPerUser, setMaxPerUser] = useState(500);
  const [spent, setSpent] = useState(0);
  const [saved, setSaved] = useState(false);

  useEffect(() => {
    apiFetch<{
      monthly_budget_points: number;
      points_spent_this_month: number;
      reward_settings: { max_points_per_user_month?: number };
    }>('/brand/settings')
      .then((res) => {
        setBudget(res.monthly_budget_points);
        setSpent(res.points_spent_this_month);
        if (res.reward_settings?.max_points_per_user_month) {
          setMaxPerUser(res.reward_settings.max_points_per_user_month);
        }
      })
      .catch(() => {});
  }, []);

  async function save(e: React.FormEvent) {
    e.preventDefault();
    setSaved(false);
    await apiFetch('/brand/reward-settings', {
      method: 'PUT',
      body: JSON.stringify({
        settings: { monthly_budget_points: budget, max_points_per_user_month: maxPerUser },
      }),
    });
    setSaved(true);
  }

  return (
    <BrandShell title="Reward settings" subtitle="Monthly points budget, caps, and tier multipliers">
      {saved && (
        <div className="rounded-xl bg-success-container text-on-success-container px-4 py-3 text-sm font-label">
          Updated monthly reward budget & caps.
        </div>
      )}
      <form
        onSubmit={save}
        className="rounded-xl bg-light-surface-container-lowest border border-light-outline-variant p-6 flex flex-col gap-5 max-w-xl"
      >
        <div className="text-sm text-light-on-surface-variant">
          Spent this month: <span className="font-mono font-semibold text-light-on-surface">{spent} pts</span>
        </div>
        <label className="flex flex-col gap-1">
          <span className="text-xs font-label font-semibold">Monthly points budget</span>
          <input
            type="number"
            value={budget}
            onChange={(e) => setBudget(Number(e.target.value))}
            className="rounded-md border border-light-outline-variant bg-light-surface-container-low px-3 py-2 font-mono text-sm"
          />
        </label>
        <label className="flex flex-col gap-1">
          <span className="text-xs font-label font-semibold">Max points per consumer / month</span>
          <input
            type="number"
            value={maxPerUser}
            onChange={(e) => setMaxPerUser(Number(e.target.value))}
            className="rounded-md border border-light-outline-variant bg-light-surface-container-low px-3 py-2 font-mono text-sm"
          />
        </label>
        <button
          type="submit"
          className="w-fit px-6 py-2.5 rounded-full bg-light-primary text-light-on-primary font-label text-sm font-semibold"
        >
          Save reward settings
        </button>
      </form>
    </BrandShell>
  );
}
