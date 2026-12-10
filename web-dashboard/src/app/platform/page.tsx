'use client';

import { useCallback, useEffect, useState } from 'react';
import { PlatformShell } from '@/components/PlatformShell';
import { API_BASE, apiFetch } from '@/lib/api';

interface FraudItem {
  event_id: string;
  user_ref: string;
  product_name: string;
  action_type: string;
  flag_reason: string;
  sha256_hash: string | null;
  signed_url: string | null;
  created_at: string;
}

export default function PlatformFraudQueuePage() {
  const [items, setItems] = useState<FraudItem[]>([]);
  const [reason, setReason] = useState('');
  const [notice, setNotice] = useState<string | null>(null);

  const load = useCallback(async () => {
    const res = await apiFetch<{ items: FraudItem[] }>('/admin/fraud-queue');
    setItems(res.items);
  }, []);

  useEffect(() => {
    load().catch((e) => setNotice(e instanceof Error ? e.message : 'Failed to load queue'));
  }, [load]);

  async function resolve(eventId: string, decision: 'approve' | 'reject') {
    if (!reason.trim()) {
      setNotice('Please enter an audit reason before resolving.');
      return;
    }
    await apiFetch(`/admin/fraud-queue/${eventId}`, {
      method: 'POST',
      body: JSON.stringify({ decision, reason }),
    });
    setReason('');
    setNotice(`Resolved flagged event (${decision}) and logged in audit trail.`);
    await load();
  }

  return (
    <PlatformShell
      title="Fraud & duplicate-proof queue"
      subtitle="Platform Super Admin • Velocity limits & SHA-256 duplicate proof hash review"
    >
      {notice && (
        <div className="rounded-xl bg-light-secondary-container text-light-on-secondary-container px-4 py-3 text-sm font-label">
          {notice}
        </div>
      )}

      <div className="rounded-xl bg-light-surface-container-low border border-light-outline-variant p-4 flex items-center gap-3">
        <span className="text-xs font-label font-semibold shrink-0">Logged audit reason:</span>
        <input
          value={reason}
          onChange={(e) => setReason(e.target.value)}
          placeholder="e.g. Confirmed duplicate stock photo submitted across two accounts"
          className="flex-1 rounded-md border border-light-outline-variant bg-light-surface-container-lowest px-3 py-2 text-sm"
        />
      </div>

      <div className="flex flex-col gap-4">
        {items.length === 0 ? (
          <div className="rounded-xl bg-light-surface-container-lowest border border-light-outline-variant p-6 text-sm text-light-on-surface-variant">
            No flagged events in the fraud queue.
          </div>
        ) : (
          items.map((item) => (
            <article
              key={item.event_id}
              className="rounded-xl bg-light-surface-container-lowest border border-light-outline-variant p-5 flex flex-col md:flex-row items-start md:items-center justify-between gap-4"
            >
              <div className="flex flex-col gap-1">
                <div className="flex items-center gap-2">
                  <span className="px-2.5 py-0.5 rounded-full bg-warning-container text-on-warning-container font-mono text-xs">
                    Flagged
                  </span>
                  <span className="font-headline font-semibold">{item.flag_reason}</span>
                </div>
                <div className="text-xs text-light-on-surface-variant">
                  {item.user_ref} • {item.product_name} ({item.action_type})
                </div>
                {item.sha256_hash && (
                  <div className="font-mono text-xs text-light-on-surface-variant">SHA-256: {item.sha256_hash}</div>
                )}
              </div>

              <div className="flex items-center gap-3 shrink-0">
                {item.signed_url && (
                  <img
                    src={`${API_BASE}${item.signed_url}`}
                    alt="Flagged proof"
                    className="w-14 h-14 rounded-md object-cover border border-light-outline-variant"
                  />
                )}
                <button
                  type="button"
                  onClick={() => resolve(item.event_id, 'approve')}
                  className="px-4 py-2 rounded-full border border-light-outline-variant text-light-primary font-label text-xs font-semibold"
                >
                  Clear & verify
                </button>
                <button
                  type="button"
                  onClick={() => resolve(item.event_id, 'reject')}
                  className="px-4 py-2 rounded-full bg-light-error text-light-on-error font-label text-xs font-semibold"
                >
                  Reject fraud
                </button>
              </div>
            </article>
          ))
        )}
      </div>
    </PlatformShell>
  );
}
