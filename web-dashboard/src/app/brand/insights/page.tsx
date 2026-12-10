'use client';

import { useEffect, useState } from 'react';
import { BrandShell } from '@/components/BrandShell';
import { apiFetch } from '@/lib/api';

interface InsightsData {
  total_events: number;
  verified_by_tier: Record<string, number>;
  repeat_care_rate: number;
  note: string;
}

export default function BrandInsightsPage() {
  const [data, setData] = useState<InsightsData | null>(null);

  useEffect(() => {
    apiFetch<InsightsData>('/brand/consumer-insights').then(setData).catch(() => {});
  }, []);

  return (
    <BrandShell title="Consumer insights" subtitle="Strictly aggregated circularity engagement metrics">
      {data && (
        <>
          <div className="rounded-xl bg-light-surface-container p-4 border border-light-outline-variant text-xs text-light-on-surface-variant">
            {data.note}
          </div>
          <div className="grid grid-cols-1 md:grid-cols-4 gap-4">
            <div className="rounded-xl bg-light-surface-container-lowest border border-light-outline-variant p-5">
              <span className="text-xs text-light-on-surface-variant">Total logged events</span>
              <div className="font-mono text-2xl font-semibold mt-2">{data.total_events}</div>
            </div>
            <div className="rounded-xl bg-light-surface-container-lowest border border-light-outline-variant p-5">
              <span className="text-xs text-light-on-surface-variant">Tier 1 (Self-reported)</span>
              <div className="font-mono text-2xl font-semibold mt-2">{data.verified_by_tier['1'] || 0}</div>
            </div>
            <div className="rounded-xl bg-light-surface-container-lowest border border-light-outline-variant p-5">
              <span className="text-xs text-light-on-surface-variant">Tier 2 (Proof checked)</span>
              <div className="font-mono text-2xl font-semibold mt-2">{data.verified_by_tier['2'] || 0}</div>
            </div>
            <div className="rounded-xl bg-light-surface-container-lowest border border-light-outline-variant p-5">
              <span className="text-xs text-light-on-surface-variant">Tier 3 (Brand confirmed)</span>
              <div className="font-mono text-2xl font-semibold text-success mt-2">
                {data.verified_by_tier['3'] || 0}
              </div>
            </div>
          </div>
        </>
      )}
    </BrandShell>
  );
}
