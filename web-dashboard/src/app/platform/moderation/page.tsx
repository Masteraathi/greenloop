'use client';

import { useCallback, useEffect, useState } from 'react';
import { PlatformShell } from '@/components/PlatformShell';
import { apiFetch } from '@/lib/api';

interface ReportRow {
  id: string;
  target_type: string;
  target_id: string;
  reason: string;
  status: string;
  created_at: string;
}

export default function PlatformModerationPage() {
  const [reports, setReports] = useState<ReportRow[]>([]);
  const [auditReason, setAuditReason] = useState('Reviewed reported content per community rules');
  const [msg, setMsg] = useState<string | null>(null);

  const load = useCallback(async () => {
    const res = await apiFetch<{ reports: ReportRow[] }>('/admin/moderation-queue');
    setReports(res.reports);
  }, []);

  useEffect(() => {
    load().catch(() => {});
  }, [load]);

  async function act(reportId: string, action: 'remove' | 'warn' | 'restore' | 'suspend') {
    await apiFetch(`/admin/moderation-queue/${reportId}`, {
      method: 'POST',
      body: JSON.stringify({ action, reason: auditReason }),
    });
    setMsg(`Applied moderation action '${action}' and logged reason.`);
    await load();
  }

  return (
    <PlatformShell
      title="Content moderation queue"
      subtitle="Review reported posts & profiles (3 upheld reports in 90 days = 30-day suspend)"
    >
      {msg && (
        <div className="rounded-xl bg-success-container text-on-success-container px-4 py-3 text-sm font-label">
          {msg}
        </div>
      )}

      <div className="rounded-xl bg-light-surface-container-low border border-light-outline-variant p-4 flex items-center gap-3">
        <span className="text-xs font-label font-semibold">Moderation reason:</span>
        <input
          value={auditReason}
          onChange={(e) => setAuditReason(e.target.value)}
          className="flex-1 rounded-md border border-light-outline-variant bg-light-surface-container-lowest px-3 py-2 text-sm"
        />
      </div>

      <div className="flex flex-col gap-3">
        {reports.map((r) => (
          <div
            key={r.id}
            className="rounded-xl bg-light-surface-container-lowest border border-light-outline-variant p-5 flex flex-wrap items-center justify-between gap-4"
          >
            <div>
              <div className="flex items-center gap-2">
                <span className="px-2 py-0.5 rounded-full bg-light-surface-container font-mono text-xs">
                  {r.target_type}
                </span>
                <span className="font-title font-semibold">{r.reason}</span>
              </div>
              <div className="font-mono text-xs text-light-on-surface-variant mt-1">
                Target: {r.target_id} • Status: {r.status}
              </div>
            </div>
            <div className="flex items-center gap-2">
              <button
                type="button"
                onClick={() => act(r.id, 'restore')}
                className="px-3.5 py-1.5 rounded-full border border-light-outline-variant text-xs font-label font-semibold"
              >
                Restore
              </button>
              <button
                type="button"
                onClick={() => act(r.id, 'warn')}
                className="px-3.5 py-1.5 rounded-full bg-warning-container text-on-warning-container text-xs font-label font-semibold"
              >
                Warn
              </button>
              <button
                type="button"
                onClick={() => act(r.id, 'remove')}
                className="px-3.5 py-1.5 rounded-full bg-light-error-container text-light-on-error-container text-xs font-label font-semibold"
              >
                Remove
              </button>
              <button
                type="button"
                onClick={() => act(r.id, 'suspend')}
                className="px-3.5 py-1.5 rounded-full bg-light-error text-light-on-error text-xs font-label font-semibold"
              >
                Suspend 30d
              </button>
            </div>
          </div>
        ))}
      </div>
    </PlatformShell>
  );
}
