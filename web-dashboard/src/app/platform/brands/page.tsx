'use client';

import { useCallback, useEffect, useState } from 'react';
import { PlatformShell } from '@/components/PlatformShell';
import { apiFetch } from '@/lib/api';

interface BrandRow {
  id: string;
  name: string;
  slug: string;
  status: string;
  contact_email: string;
  subscription_tier: string;
}

export default function PlatformBrandApprovalPage() {
  const [brands, setBrands] = useState<BrandRow[]>([]);
  const [reason, setReason] = useState('KYB verification passed');

  const load = useCallback(async () => {
    const res = await apiFetch<{ items: BrandRow[] }>('/admin/brands');
    setBrands(res.items);
  }, []);

  useEffect(() => {
    load().catch(() => {});
  }, [load]);

  async function decide(brandId: string, status: 'approved' | 'suspended') {
    await apiFetch(`/admin/brands/${brandId}/decision`, {
      method: 'POST',
      body: JSON.stringify({ status, reason }),
    });
    await load();
  }

  return (
    <PlatformShell title="Brand approval" subtitle="Verify and approve new brand sign-ups">
      <div className="rounded-xl bg-light-surface-container-low border border-light-outline-variant p-4 flex items-center gap-3">
        <span className="text-xs font-label font-semibold">Decision reason:</span>
        <input
          value={reason}
          onChange={(e) => setReason(e.target.value)}
          className="flex-1 rounded-md border border-light-outline-variant bg-light-surface-container-lowest px-3 py-2 text-sm"
        />
      </div>

      <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
        {brands.map((b) => (
          <article
            key={b.id}
            className="rounded-xl bg-light-surface-container-lowest border border-light-outline-variant p-5 flex flex-col gap-3"
          >
            <div className="flex items-center justify-between">
              <h2 className="font-headline text-lg font-semibold">{b.name}</h2>
              <span className="px-2.5 py-0.5 rounded-full bg-light-surface-container font-mono text-xs">
                {b.status}
              </span>
            </div>
            <div className="text-xs text-light-on-surface-variant">
              {b.contact_email} • {b.subscription_tier}
            </div>
            <div className="flex items-center gap-2">
              <button
                type="button"
                onClick={() => decide(b.id, 'approved')}
                className="px-4 py-1.5 rounded-full bg-light-primary text-light-on-primary text-xs font-label font-semibold"
              >
                Approve
              </button>
              <button
                type="button"
                onClick={() => decide(b.id, 'suspended')}
                className="px-4 py-1.5 rounded-full bg-light-error-container text-light-on-error-container text-xs font-label font-semibold"
              >
                Suspend
              </button>
            </div>
          </article>
        ))}
      </div>
    </PlatformShell>
  );
}
