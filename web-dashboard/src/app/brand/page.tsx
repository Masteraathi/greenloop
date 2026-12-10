'use client';

import Link from 'next/link';
import { useEffect, useState } from 'react';
import { BrandShell } from '@/components/BrandShell';
import { apiFetch } from '@/lib/api';

interface BrandDashboardData {
  brand: { id: string; name: string; status: string; subscription_tier: string };
  verified_co2e_kg: number;
  verified_events_count: number;
  active_users: number;
  monthly_budget_points: number;
  points_spent_this_month: number;
  pending_verification_count: number;
  by_action: { action_type: string; count: number; co2e_kg: number }[];
}

export default function BrandDashboardPage() {
  const [data, setData] = useState<BrandDashboardData | null>(null);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    apiFetch<BrandDashboardData>('/brand/dashboard')
      .then(setData)
      .catch((e) => setError(e instanceof Error ? e.message : 'Failed to load dashboard'));
  }, []);

  return (
    <BrandShell
      title="Brand dashboard"
      subtitle={data ? `${data.brand.name} • ${data.brand.subscription_tier}` : 'Aggregated sustainability performance'}
      headerRight={
        <Link
          href="/brand/esg"
          className="px-4 py-2 rounded-full bg-light-primary text-light-on-primary font-label text-sm font-semibold"
        >
          Export ESG Report
        </Link>
      }
    >
      {error && (
        <div className="rounded-xl bg-light-error-container text-light-on-error-container p-4 text-sm">
          {error} — Sign in via <Link href="/" className="underline font-semibold">Portal Home</Link>.
        </div>
      )}

      {data && (
        <>
          <section className="grid grid-cols-1 md:grid-cols-4 gap-4">
            <div className="rounded-xl bg-light-surface-container-lowest p-5 border border-light-outline-variant">
              <span className="text-xs font-label text-light-on-surface-variant">Verified CO2e avoided</span>
              <div className="font-mono text-2xl font-semibold text-success mt-2 tabular-nums">
                {data.verified_co2e_kg.toFixed(3)} kg
              </div>
              <span className="text-xs text-light-on-surface-variant">{data.verified_events_count} verified events</span>
            </div>

            <div className="rounded-xl bg-light-surface-container-lowest p-5 border border-light-outline-variant">
              <span className="text-xs font-label text-light-on-surface-variant">Active consumers</span>
              <div className="font-mono text-2xl font-semibold mt-2 tabular-nums">{data.active_users}</div>
              <span className="text-xs text-light-on-surface-variant">Anonymized distinct users</span>
            </div>

            <div className="rounded-xl bg-light-surface-container-lowest p-5 border border-light-outline-variant">
              <span className="text-xs font-label text-light-on-surface-variant">Reward spend (month)</span>
              <div className="font-mono text-2xl font-semibold mt-2 tabular-nums">
                {data.points_spent_this_month.toLocaleString()} pts
              </div>
              <span className="text-xs text-light-on-surface-variant">
                of {data.monthly_budget_points.toLocaleString()} pts budget
              </span>
            </div>

            <div className="rounded-xl bg-light-surface-container-lowest p-5 border border-light-outline-variant">
              <span className="text-xs font-label text-light-on-surface-variant">Pending verification</span>
              <div className="font-mono text-2xl font-semibold text-warning mt-2 tabular-nums">
                {data.pending_verification_count}
              </div>
              <Link href="/brand/verify" className="text-xs font-label text-light-primary underline">
                Open verification queue
              </Link>
            </div>
          </section>

          <section className="rounded-xl bg-light-surface-container-lowest border border-light-outline-variant p-6">
            <h2 className="font-headline text-lg font-semibold mb-4">Verified events by action</h2>
            <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
              {data.by_action.map((row) => (
                <div
                  key={row.action_type}
                  className="rounded-lg bg-light-surface-container-low p-4 border border-light-outline-variant flex items-center justify-between"
                >
                  <div>
                    <div className="font-title font-semibold capitalize">{row.action_type.replace('_', ' ')}</div>
                    <div className="text-xs text-light-on-surface-variant">{row.count} verified actions</div>
                  </div>
                  <div className="font-mono text-base font-semibold text-success tabular-nums">
                    {row.co2e_kg.toFixed(3)} kg CO2e
                  </div>
                </div>
              ))}
            </div>
          </section>
        </>
      )}
    </BrandShell>
  );
}
