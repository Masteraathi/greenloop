'use client';

import { useCallback, useEffect, useState } from 'react';
import { BrandShell } from '@/components/BrandShell';
import { API_BASE, apiFetch } from '@/lib/api';

interface QueueItem {
  event_id: string;
  anon_consumer_ref: string;
  product_name: string;
  qr_code: string;
  action_type: string;
  status: string;
  verification_tier: number;
  co2e_kg: number;
  points_awarded: number;
  proof_hash: string | null;
  proof_signed_url: string | null;
  created_at: string;
}

export default function BrandVerifyPage() {
  const [items, setItems] = useState<QueueItem[]>([]);
  const [selected, setSelected] = useState<QueueItem | null>(null);
  const [reason, setReason] = useState('');
  const [message, setMessage] = useState<string | null>(null);

  const load = useCallback(async () => {
    const res = await apiFetch<{ items: QueueItem[] }>('/brand/verification-queue');
    setItems(res.items);
    setSelected((prev) => res.items.find((i) => i.event_id === prev?.event_id) || res.items[0] || null);
  }, []);

  useEffect(() => {
    load().catch((e) => setMessage(e instanceof Error ? e.message : 'Failed to load queue'));
  }, [load]);

  async function decide(decision: 'approve' | 'reject') {
    if (!selected) return;
    await apiFetch(`/brand/verification-queue/${selected.event_id}`, {
      method: 'POST',
      body: JSON.stringify({ decision, reason }),
    });
    setMessage(decision === 'approve' ? 'Confirmed as Tier 3 brand-verified.' : 'Event rejected and points reversed.');
    setReason('');
    await load();
  }

  return (
    <BrandShell
      title="Verification queue"
      subtitle="Approve (Tier 3) or reject consumer proofs via expiring signed URLs"
    >
      {message && (
        <div className="rounded-xl bg-success-container text-on-success-container px-4 py-3 text-sm font-label">
          {message}
        </div>
      )}

      <div className="grid grid-cols-1 lg:grid-cols-5 gap-6">
        <section className="lg:col-span-2 rounded-xl bg-light-surface-container-lowest border border-light-outline-variant divide-y divide-light-outline-variant overflow-hidden">
          {items.length === 0 ? (
            <div className="p-6 text-sm text-light-on-surface-variant">No events awaiting Tier 3 review.</div>
          ) : (
            items.map((item) => (
              <button
                key={item.event_id}
                type="button"
                onClick={() => setSelected(item)}
                className={`w-full text-left p-4 flex items-center justify-between hover:bg-light-surface-container-low ${
                  selected?.event_id === item.event_id ? 'bg-light-surface-container' : ''
                }`}
              >
                <div>
                  <div className="font-title text-sm font-semibold">{item.product_name}</div>
                  <div className="text-xs text-light-on-surface-variant">
                    {item.anon_consumer_ref} • {item.action_type} • Tier {item.verification_tier}
                  </div>
                </div>
                <span className="px-2.5 py-0.5 rounded-full bg-warning-container text-on-warning-container font-mono text-xs">
                  {item.status}
                </span>
              </button>
            ))
          )}
        </section>

        <section className="lg:col-span-3 rounded-xl bg-light-surface-container-lowest border border-light-outline-variant p-6 flex flex-col gap-4">
          <h2 className="font-headline text-lg font-semibold">Proof preview</h2>
          {selected ? (
            <>
              <div className="grid grid-cols-2 gap-3 text-sm">
                <div>
                  <span className="text-xs text-light-on-surface-variant block">Consumer ref</span>
                  <span className="font-mono font-semibold">{selected.anon_consumer_ref}</span>
                </div>
                <div>
                  <span className="text-xs text-light-on-surface-variant block">Current CO2e / Points</span>
                  <span className="font-mono font-semibold">
                    {selected.co2e_kg.toFixed(3)} kg • {selected.points_awarded} pts
                  </span>
                </div>
              </div>

              {selected.proof_signed_url ? (
                <div className="rounded-lg bg-light-surface-container-low border border-light-outline-variant p-3">
                  <img
                    src={`${API_BASE}${selected.proof_signed_url}`}
                    alt="Consumer proof"
                    className="max-h-64 rounded-md object-contain mx-auto"
                  />
                  {selected.proof_hash && (
                    <div className="font-mono text-xs text-light-on-surface-variant mt-2 break-all">
                      SHA-256: {selected.proof_hash}
                    </div>
                  )}
                </div>
              ) : (
                <div className="rounded-lg bg-light-surface-container-low p-4 text-sm text-light-on-surface-variant">
                  No media proof uploaded yet (self-reported / pending).
                </div>
              )}

              <input
                type="text"
                value={reason}
                onChange={(e) => setReason(e.target.value)}
                placeholder="Optional note or required rejection reason"
                className="rounded-md border border-light-outline-variant bg-light-surface-container-low px-3 py-2 text-sm"
              />

              <div className="flex items-center gap-3">
                <button
                  type="button"
                  onClick={() => decide('approve')}
                  className="px-5 py-2.5 rounded-full bg-light-primary text-light-on-primary font-label text-sm font-semibold"
                >
                  Approve (Tier 3)
                </button>
                <button
                  type="button"
                  onClick={() => decide('reject')}
                  className="px-5 py-2.5 rounded-full bg-light-error-container text-light-on-error-container font-label text-sm font-semibold"
                >
                  Reject
                </button>
              </div>
            </>
          ) : (
            <p className="text-sm text-light-on-surface-variant">Select an item from the queue.</p>
          )}
        </section>
      </div>
    </BrandShell>
  );
}
