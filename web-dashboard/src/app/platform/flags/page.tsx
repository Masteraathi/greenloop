'use client';

import { useCallback, useEffect, useState } from 'react';
import { PlatformShell } from '@/components/PlatformShell';
import { apiFetch } from '@/lib/api';

interface FlagRow {
  id: string;
  brand_id: string | null;
  flag_key: string;
  enabled: boolean;
  description: string;
  updated_by: string | null;
}

export default function PlatformFlagsPage() {
  const [flags, setFlags] = useState<FlagRow[]>([]);
  const [reason, setReason] = useState('Per-brand feature rollout update');

  const load = useCallback(async () => {
    const res = await apiFetch<{ items: FlagRow[] }>('/admin/feature-flags');
    setFlags(res.items);
  }, []);

  useEffect(() => {
    load().catch(() => {});
  }, [load]);

  async function toggle(f: FlagRow) {
    await apiFetch('/admin/feature-flags', {
      method: 'PUT',
      body: JSON.stringify({
        brand_id: f.brand_id,
        flag_key: f.flag_key,
        enabled: !f.enabled,
        description: f.description,
        reason,
      }),
    });
    await load();
  }

  return (
    <PlatformShell title="Feature flags" subtitle="Turn platform capabilities on or off per brand">
      <div className="rounded-xl bg-light-surface-container-low border border-light-outline-variant p-4 flex items-center gap-3">
        <span className="text-xs font-label font-semibold">Change reason:</span>
        <input
          value={reason}
          onChange={(e) => setReason(e.target.value)}
          className="flex-1 rounded-md border border-light-outline-variant bg-light-surface-container-lowest px-3 py-2 text-sm"
        />
      </div>

      <div className="rounded-xl bg-light-surface-container-lowest border border-light-outline-variant divide-y divide-light-outline-variant">
        {flags.map((f) => (
          <div key={f.id} className="p-5 flex items-center justify-between gap-4">
            <div>
              <div className="font-mono text-sm font-semibold">{f.flag_key}</div>
              <div className="text-xs text-light-on-surface-variant">{f.description}</div>
            </div>
            <button
              type="button"
              onClick={() => toggle(f)}
              className={`px-4 py-1.5 rounded-full font-label text-xs font-semibold ${
                f.enabled
                  ? 'bg-success-container text-on-success-container'
                  : 'bg-light-surface-container text-light-on-surface-variant'
              }`}
            >
              {f.enabled ? 'Enabled' : 'Disabled'}
            </button>
          </div>
        ))}
      </div>
    </PlatformShell>
  );
}
