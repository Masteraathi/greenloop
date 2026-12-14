"use client";

import React, { useEffect, useState } from "react";
import { AdminShell } from "@/components/AdminShell";
import { useGreenLoop } from "@/lib/greenloop-context";

export default function PlatformEmissionFactorsPage() {
  const { factors, publishFactorVersion } = useGreenLoop();
  const [draft, setDraft] = useState(factors);
  const [nextVersion, setNextVersion] = useState("");
  const [reason, setReason] = useState("");
  const [savedMsg, setSavedMsg] = useState<string | null>(null);

  useEffect(() => {
    setDraft(factors);
  }, [factors]);

  const handlePublish = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!reason.trim() || !nextVersion.trim()) return;
    await publishFactorVersion(nextVersion.trim(), draft, reason.trim());
    setSavedMsg(`Published ${nextVersion.trim()} and recorded in immutable audit log.`);
    setNextVersion("");
    setReason("");
  };

  return (
    <AdminShell
      portal="platform"
      title="Emission factor manager"
      subtitle={`Platform Super Admin • Versioned CO2e Calculation Constants • Active: ${factors[0]?.version || "—"}`}
    >
      {savedMsg && (
        <div className="rounded-xl bg-success-container text-on-success-container px-4 py-3 font-label text-[13px] font-semibold">
          {savedMsg}
        </div>
      )}

      <form onSubmit={handlePublish} className="rounded-2xl bg-light-surface-container-lowest border border-light-outline-variant p-6 flex flex-col gap-5">
        <div>
          <h2 className="font-headline text-[18px] font-semibold">Active factor table</h2>
          <p className="text-[13px] text-light-on-surface-variant">
            Edit values below and publish as a new version. Existing verified events remain pinned to their original version.
          </p>
        </div>

        <div className="overflow-x-auto border border-light-outline-variant rounded-xl">
          <table className="w-full text-left border-collapse">
            <thead>
              <tr className="bg-light-surface-container-low border-b border-light-outline-variant font-label text-[12px] text-light-on-surface-variant">
                <th className="p-3.5">Factor key</th>
                <th className="p-3.5">Scope / Unit</th>
                <th className="p-3.5">Current value</th>
                <th className="p-3.5">Version</th>
                <th className="p-3.5">New value</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-light-outline-variant text-[14px]">
              {draft.length === 0 ? (
                <tr>
                  <td colSpan={5} className="p-6 text-center text-light-on-surface-variant">
                    No active emission factors found.
                  </td>
                </tr>
              ) : (
                draft.map((f, idx) => (
                  <tr key={f.id}>
                    <td className="p-3.5">
                      <span className="font-mono font-semibold text-light-on-surface block">{f.factor_key}</span>
                      <span className="text-[12px] text-light-on-surface-variant">{f.label}</span>
                    </td>
                    <td className="p-3.5 text-light-on-surface-variant">{f.scope_unit}</td>
                    <td className="p-3.5 font-mono">{factors[idx]?.value}</td>
                    <td className="p-3.5 font-mono text-[12px]">{f.version}</td>
                    <td className="p-3.5">
                      <input
                        type="number"
                        step="0.001"
                        value={f.value}
                        onChange={(e) => {
                          const next = [...draft];
                          next[idx] = { ...f, value: Number(e.target.value) };
                          setDraft(next);
                        }}
                        className="w-28 rounded-xl bg-light-surface-container-low border border-light-outline-variant px-3 py-1.5 font-mono text-[13px]"
                      />
                    </td>
                  </tr>
                ))
              )}
            </tbody>
          </table>
        </div>

        <div className="grid grid-cols-1 md:grid-cols-3 gap-4 items-end">
          <label className="flex flex-col gap-1.5">
            <span className="font-label text-[13px] font-semibold">New version tag</span>
            <input required placeholder="e.g. v2026.2" value={nextVersion} onChange={(e) => setNextVersion(e.target.value)} className="rounded-xl bg-light-surface-container-low border border-light-outline-variant px-3.5 py-2 font-mono text-[14px]" />
          </label>
          <label className="flex flex-col gap-1.5 md:col-span-2">
            <span className="font-label text-[13px] font-semibold">Audit reason (mandatory)</span>
            <input required placeholder="Explain factor update source..." value={reason} onChange={(e) => setReason(e.target.value)} className="rounded-xl bg-light-surface-container-low border border-light-outline-variant px-3.5 py-2 text-[14px]" />
          </label>
        </div>

        <div className="flex justify-end">
          <button type="submit" disabled={draft.length === 0} className="px-6 py-2.5 rounded-full bg-light-primary text-light-on-primary font-label text-[14px] font-semibold hover:bg-light-primary-container disabled:opacity-50">
            Publish versioned factor set
          </button>
        </div>
      </form>
    </AdminShell>
  );
}
