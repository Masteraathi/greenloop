'use client';

import { useEffect, useState } from 'react';
import { PlatformShell } from '@/components/PlatformShell';
import { apiFetch } from '@/lib/api';

interface HealthData {
  total_consumers: number;
  total_brands: number;
  verified_events: number;
  flagged_events: number;
  total_points_issued: number;
  api_p95_ms: number;
  error_rate_pct: number;
}

export default function PlatformHealthPage() {
  const [data, setData] = useState<HealthData | null>(null);

  useEffect(() => {
    apiFetch<HealthData>('/admin/health').then(setData).catch(() => {});
  }, []);

  return (
    <PlatformShell title="Platform health" subtitle="Active consumers, API latency, error rates, and reward cost">
      {data && (
        <div className="grid grid-cols-1 md:grid-cols-3 gap-4">
          <div className="rounded-xl bg-light-surface-container-lowest border border-light-outline-variant p-5">
            <span className="text-xs text-light-on-surface-variant">Active consumers</span>
            <div className="font-mono text-2xl font-semibold mt-2">{data.total_consumers}</div>
          </div>
          <div className="rounded-xl bg-light-surface-container-lowest border border-light-outline-variant p-5">
            <span className="text-xs text-light-on-surface-variant">Registered brands</span>
            <div className="font-mono text-2xl font-semibold mt-2">{data.total_brands}</div>
          </div>
          <div className="rounded-xl bg-light-surface-container-lowest border border-light-outline-variant p-5">
            <span className="text-xs text-light-on-surface-variant">Total reward points issued</span>
            <div className="font-mono text-2xl font-semibold text-success mt-2">{data.total_points_issued} pts</div>
          </div>
          <div className="rounded-xl bg-light-surface-container-lowest border border-light-outline-variant p-5">
            <span className="text-xs text-light-on-surface-variant">Core service latency (p95)</span>
            <div className="font-mono text-2xl font-semibold mt-2">{data.api_p95_ms} ms</div>
          </div>
          <div className="rounded-xl bg-light-surface-container-lowest border border-light-outline-variant p-5">
            <span className="text-xs text-light-on-surface-variant">Error rate</span>
            <div className="font-mono text-2xl font-semibold mt-2">{data.error_rate_pct}%</div>
          </div>
          <div className="rounded-xl bg-light-surface-container-lowest border border-light-outline-variant p-5">
            <span className="text-xs text-light-on-surface-variant">Flagged / Verified events</span>
            <div className="font-mono text-2xl font-semibold mt-2">
              {data.flagged_events} / {data.verified_events}
            </div>
          </div>
        </div>
      )}
    </PlatformShell>
  );
}
