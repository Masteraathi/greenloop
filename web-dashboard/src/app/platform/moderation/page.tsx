"use client";

import React, { useState } from "react";
import { AdminShell } from "@/components/AdminShell";
import { useGreenLoop } from "@/lib/greenloop-context";
import { ReportStatus } from "@/lib/types";

export default function PlatformModerationPage() {
  const { reports, resolveReport } = useGreenLoop();
  const [modal, setModal] = useState<{ id: string; code: string; action: ReportStatus } | null>(null);
  const [note, setNote] = useState("");

  const handleConfirm = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!modal || !note.trim()) return;
    await resolveReport(modal.id, modal.action, note.trim());
    setModal(null);
    setNote("");
  };

  return (
    <AdminShell
      portal="platform"
      title="Content moderation queue"
      subtitle="Platform Super Admin • Community Posts & Profile Reports"
    >
      <div className="rounded-2xl bg-warning-container text-on-warning-container p-4 font-label text-[13px] font-semibold flex items-center gap-2.5">
        <span className="material-symbols-outlined text-[20px]">gavel</span>
        <span>Repeat-offender rule: Users with 3 upheld reports in 90 days are automatically suspended for 30 days.</span>
      </div>

      <div className="flex flex-col gap-4">
        {reports.map((rep) => (
          <article key={rep.id} className="rounded-2xl bg-light-surface-container-lowest border border-light-outline-variant p-5 flex flex-col gap-3">
            <div className="flex flex-wrap items-center justify-between gap-2">
              <div className="flex items-center gap-2">
                <span className="font-mono text-[12px] font-semibold px-2.5 py-0.5 rounded-full bg-light-surface-container">{rep.report_code}</span>
                <span className="font-title font-semibold text-[15px]">{rep.reason}</span>
                <span className="px-2.5 py-0.5 rounded-full bg-warning-container text-on-warning-container font-mono text-[12px]">
                  {rep.strikes_90d} / 3 strikes (90d)
                </span>
              </div>
              <span className="font-label text-[12px] uppercase font-semibold text-light-on-surface-variant">{rep.status}</span>
            </div>

            <p className="rounded-xl bg-light-surface-container-low p-3.5 text-[14px] text-light-on-surface border border-light-outline-variant">
              “{rep.target_summary}” <span className="font-mono text-[12px] text-light-on-surface-variant ml-2">{rep.author_handle}</span>
            </p>

            {rep.status === "pending" && (
              <div className="flex flex-wrap gap-2 justify-end">
                <button type="button" onClick={() => setModal({ id: rep.id, code: rep.report_code, action: "restored" })} className="px-4 py-1.5 rounded-full border border-light-outline-variant font-label text-[13px] font-semibold hover:bg-light-surface-container">
                  Restore
                </button>
                <button type="button" onClick={() => setModal({ id: rep.id, code: rep.report_code, action: "warned" })} className="px-4 py-1.5 rounded-full border border-light-outline-variant text-light-secondary font-label text-[13px] font-semibold hover:bg-warning-container">
                  Warn user
                </button>
                <button type="button" onClick={() => setModal({ id: rep.id, code: rep.report_code, action: "upheld" })} className="px-4 py-1.5 rounded-full bg-light-error text-light-on-error font-label text-[13px] font-semibold">
                  Remove &amp; uphold strike
                </button>
              </div>
            )}
          </article>
        ))}
      </div>

      {modal && (
        <div className="fixed inset-0 bg-black/40 flex items-center justify-center p-4 z-50">
          <form onSubmit={handleConfirm} className="bg-light-surface-container-lowest rounded-2xl p-6 max-w-md w-full border border-light-outline-variant flex flex-col gap-4">
            <h3 className="font-headline text-[18px] font-semibold">Resolve {modal.code} ({modal.action})</h3>
            <textarea required rows={3} placeholder="Enter moderation decision note..." value={note} onChange={(e) => setNote(e.target.value)} className="rounded-xl bg-light-surface-container-low border border-light-outline-variant p-3 text-[14px]" />
            <div className="flex justify-end gap-2">
              <button type="button" onClick={() => setModal(null)} className="px-4 py-2 rounded-full border border-light-outline-variant text-[13px] font-semibold">Cancel</button>
              <button type="submit" className="px-4 py-2 rounded-full bg-light-primary text-light-on-primary text-[13px] font-semibold">Submit</button>
            </div>
          </form>
        </div>
      )}
    </AdminShell>
  );
}
