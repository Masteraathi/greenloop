'use client';

import { useEffect, useState } from 'react';
import { PlatformShell } from '@/components/PlatformShell';
import { apiFetch } from '@/lib/api';

interface AuditRow {
  id: string;
  actor_role: string;
  action: string;
  target_type: string;
  target_id: string;
  reason: string;
  created_at: string;
}

export default function PlatformAuditLogPage() {
  const [items, setItems] = useState<AuditRow[]>([]);

  useEffect(() => {
    apiFetch<{ items: AuditRow[] }>('/admin/audit-logs')
      .then((res) => setItems(res.items))
      .catch(() => {});
  }, []);

  return (
    <PlatformShell title="Audit log viewer" subtitle="Immutable log of all platform admin data and settings changes">
      <section className="rounded-xl bg-light-surface-container-lowest border border-light-outline-variant overflow-hidden">
        <table className="w-full text-left border-collapse">
          <thead className="bg-light-surface-container-low border-b border-light-outline-variant">
            <tr>
              <th className="p-4 text-xs font-label text-light-on-surface-variant">Action</th>
              <th className="p-4 text-xs font-label text-light-on-surface-variant">Target</th>
              <th className="p-4 text-xs font-label text-light-on-surface-variant">Logged reason</th>
              <th className="p-4 text-xs font-label text-light-on-surface-variant">Timestamp</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-light-outline-variant">
            {items.map((l) => (
              <tr key={l.id}>
                <td className="p-4 font-mono text-xs font-semibold">{l.action}</td>
                <td className="p-4 font-mono text-xs text-light-on-surface-variant">
                  {l.target_type}: {l.target_id}
                </td>
                <td className="p-4 text-sm">{l.reason}</td>
                <td className="p-4 font-mono text-xs text-light-on-surface-variant">
                  {new Date(l.created_at).toLocaleString()}
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </section>
    </PlatformShell>
  );
}
