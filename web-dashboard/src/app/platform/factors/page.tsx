'use client';

import { useCallback, useEffect, useState } from 'react';
import { PlatformShell } from '@/components/PlatformShell';
import { apiFetch } from '@/lib/api';

interface FactorRow {
  factor_key: string;
  scope_unit: string;
  value: number;
  version: string;
  note: string;
}

interface FactorHistory {
  version: string;
  release_note: string;
  created_by: string;
  is_active: boolean;
  created_at: string;
}

export default function PlatformFactorsPage() {
  const [activeVersion, setActiveVersion] = useState('v2026.1');
  const [factors, setFactors] = useState<FactorRow[]>([]);
  const [history, setHistory] = useState<FactorHistory[]>([]);
  const [edits, setEdits] = useState<Record<string, string>>({});
  const [newVersion, setNewVersion] = useState('v2026.2');
  const [note, setNote] = useState('');
  const [toast, setToast] = useState<string | null>(null);

  const load = useCallback(async () => {
    const res = await apiFetch<{
      active_version: string;
      factors: FactorRow[];
      history: FactorHistory[];
    }>('/admin/emission-factors');
    setActiveVersion(res.active_version);
    setFactors(res.factors);
    setHistory(res.history);
    const map: Record<string, string> = {};
    for (const f of res.factors) map[f.factor_key] = String(f.value);
    setEdits(map);
  }, []);

  useEffect(() => {
    load().catch(() => {});
  }, [load]);

  async function publish() {
    const updates: Record<string, number> = {};
    for (const [k, v] of Object.entries(edits)) {
      const n = parseFloat(v);
      if (!Number.isNaN(n)) updates[k] = n;
    }
    await apiFetch('/admin/emission-factors', {
      method: 'POST',
      body: JSON.stringify({
        version: newVersion,
        updates,
        release_note: note || `Published ${newVersion}`,
      }),
    });
    setToast(`Published ${newVersion} and recorded in the audit log.`);
    setNote('');
    await load();
  }

  return (
    <PlatformShell
      title="Emission factor manager"
      subtitle="Platform Super Admin • Versioned CO2e Calculation Constants"
      headerRight={
        <span className="px-3 py-1.5 rounded-full bg-success-container text-on-success-container font-mono text-xs">
          Active: {activeVersion}
        </span>
      }
    >
      {toast && (
        <div className="rounded-xl bg-success-container text-on-success-container px-5 py-3 text-sm font-label">
          {toast}
        </div>
      )}

      <section className="rounded-xl bg-light-surface-container-lowest border border-light-outline-variant overflow-hidden">
        <div className="px-6 py-4 border-b border-light-outline-variant">
          <h2 className="font-headline text-lg font-semibold">Active factor table</h2>
          <p className="text-sm text-light-on-surface-variant">
            Publish updates as a new immutable version; historical ESG reports remain pinned.
          </p>
        </div>

        <table className="w-full text-left border-collapse">
          <thead className="border-b border-light-outline-variant bg-light-surface-container-low">
            <tr>
              <th className="py-3 px-6 text-xs font-label text-light-on-surface-variant">Factor key</th>
              <th className="py-3 px-6 text-xs font-label text-light-on-surface-variant">Scope / Unit</th>
              <th className="py-3 px-6 text-xs font-label text-light-on-surface-variant">Current value</th>
              <th className="py-3 px-6 text-xs font-label text-light-on-surface-variant">New value</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-light-outline-variant">
            {factors.map((f) => (
              <tr key={f.factor_key}>
                <td className="py-3 px-6 font-mono text-xs">{f.factor_key}</td>
                <td className="py-3 px-6 text-sm text-light-on-surface-variant">{f.scope_unit}</td>
                <td className="py-3 px-6 font-mono text-xs tabular-nums">{f.value}</td>
                <td className="py-3 px-6">
                  <input
                    value={edits[f.factor_key] ?? ''}
                    onChange={(e) => setEdits((prev) => ({ ...prev, [f.factor_key]: e.target.value }))}
                    className="w-28 rounded-lg border border-light-outline bg-light-surface px-2.5 py-1.5 font-mono text-xs"
                  />
                </td>
              </tr>
            ))}
          </tbody>
        </table>

        <div className="px-6 py-4 bg-light-surface-container-low border-t border-light-outline-variant flex flex-wrap items-center gap-3">
          <input
            value={newVersion}
            onChange={(e) => setNewVersion(e.target.value)}
            placeholder="v2026.2"
            className="w-28 rounded-lg border border-light-outline bg-light-surface px-3 py-2 font-mono text-sm"
          />
          <input
            value={note}
            onChange={(e) => setNote(e.target.value)}
            placeholder="Release note (required for audit log)"
            className="flex-1 min-w-[240px] rounded-lg border border-light-outline bg-light-surface px-3 py-2 text-sm"
          />
          <button
            type="button"
            onClick={publish}
            className="px-5 py-2.5 rounded-full bg-light-primary text-light-on-primary font-label text-sm font-semibold"
          >
            Save as new version
          </button>
        </div>
      </section>

      <section className="rounded-xl bg-light-surface-container-lowest p-6 border border-light-outline-variant">
        <h2 className="font-headline text-lg font-semibold mb-3">Version history</h2>
        <div className="divide-y divide-light-outline-variant">
          {history.map((h) => (
            <div key={h.version} className="py-3 flex items-center justify-between gap-4">
              <div className="flex items-center gap-3">
                <span className="px-2.5 py-0.5 rounded-full bg-light-surface-container font-mono text-xs">
                  {h.version}
                </span>
                <span className="text-sm">{h.release_note}</span>
              </div>
              <span className="font-mono text-xs text-light-on-surface-variant">{h.created_by}</span>
            </div>
          ))}
        </div>
      </section>
    </PlatformShell>
  );
}
