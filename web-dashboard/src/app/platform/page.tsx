"use client";

import React, { useState } from "react";
import { AdminShell } from "@/components/AdminShell";
import { useGreenLoop } from "@/lib/greenloop-context";

export default function PlatformFraudQueuePage() {
  const { queue, reviewEvent } = useGreenLoop();
  const [filter, setFilter] = useState<"all" | "duplicate" | "velocity">("all");
  const [modal, setModal] = useState<{ eventGroupId: string; code: string; decision: "verified" | "rejected" } | null>(null);
  const [reason, setReason] = useState("");

  const flagged = queue.filter((q) => q.status === "flagged");
  const filtered = flagged.filter((q) => {
    if (filter === "duplicate") return (q.flag_reason || "").toLowerCase().includes("duplicate");
    if (filter === "velocity") return (q.flag_reason || "").toLowerCase().includes("velocity");
    return true;
  });

  const dupCount = flagged.filter((q) => (q.flag_reason || "").toLowerCase().includes("duplicate")).length;
  const velCount = flagged.filter((q) => (q.flag_reason || "").toLowerCase().includes("velocity")).length;

  const handleConfirm = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!modal || !reason.trim()) return;
    await reviewEvent(modal.eventGroupId, modal.decision, reason.trim(), false);
    setModal(null);
    setReason("");
  };

  return (
    <AdminShell
      portal="platform"
      title="Fraud & duplicate-proof queue"
      subtitle="Platform Super Admin • Trust & Safety Operations"
    >
      <section className="grid grid-cols-1 sm:grid-cols-3 gap-4">
        <article className="rounded-2xl bg-light-surface-container-lowest border border-light-outline-variant p-4">
          <span className="font-label text-[12px] text-light-on-surface-variant">Flagged events open</span>
          <p className="font-display text-[32px] font-bold mt-1">{flagged.length}</p>
          <span className="font-label text-[12px] text-light-error">Requires logged reason</span>
        </article>
        <article className="rounded-2xl bg-light-surface-container-lowest border border-light-outline-variant p-4">
          <span className="font-label text-[12px] text-light-on-surface-variant">Duplicate photo hash</span>
          <p className="font-display text-[32px] font-bold mt-1">{dupCount}</p>
          <span className="font-label text-[12px] text-light-on-surface-variant">SHA-256 exact match</span>
        </article>
        <article className="rounded-2xl bg-light-surface-container-lowest border border-light-outline-variant p-4">
          <span className="font-label text-[12px] text-light-on-surface-variant">Velocity triggers</span>
          <p className="font-display text-[32px] font-bold mt-1">{velCount}</p>
          <span className="font-label text-[12px] text-light-on-surface-variant">&gt;3 actions/day or 30d repeat</span>
        </article>
      </section>

      <div className="flex flex-wrap gap-2">
        {[
          { id: "all", label: `All (${flagged.length})` },
          { id: "duplicate", label: `Duplicate hash (${dupCount})` },
          { id: "velocity", label: `Velocity / repeat (${velCount})` },
        ].map((tab) => (
          <button
            key={tab.id}
            type="button"
            onClick={() => setFilter(tab.id as "all" | "duplicate" | "velocity")}
            className={`px-4 py-2 rounded-full font-label text-[13px] font-semibold ${
              filter === tab.id
                ? "bg-light-primary text-light-on-primary"
                : "bg-light-surface-container text-light-on-surface-variant hover:bg-light-surface-container-high"
            }`}
          >
            {tab.label}
          </button>
        ))}
      </div>

      <div className="flex flex-col gap-3">
        {filtered.length === 0 ? (
          <div className="rounded-2xl bg-light-surface-container-lowest border border-light-outline-variant p-8 text-center text-light-on-surface-variant">
            No open flagged events in this filter.
          </div>
        ) : (
          filtered.map((item) => (
            <article key={item.event_id} className="rounded-2xl bg-light-surface-container-lowest border border-light-outline-variant p-5 flex flex-wrap items-center justify-between gap-4">
              <div className="flex flex-col gap-1">
                <div className="flex items-center gap-2">
                  <span className="px-2.5 py-0.5 rounded-full bg-warning-container text-on-warning-container font-label text-[12px] font-semibold">
                    {item.flag_reason || "Flagged"}
                  </span>
                  <span className="font-mono text-[12px] text-light-on-surface-variant">{item.event_code}</span>
                </div>
                <h2 className="font-headline text-[16px] font-semibold">
                  {item.brand_name} • {item.product_name} ({item.action_type.replace("_", " ")})
                </h2>
                <p className="font-mono text-[12px] text-light-on-surface-variant">
                  SHA-256: {item.proof_sha256 || "n/a"} • {item.co2e_saved_kg} kg CO2e
                </p>
              </div>
              <div className="flex items-center gap-2">
                <button
                  type="button"
                  onClick={() => setModal({ eventGroupId: item.event_group_id, code: item.event_code, decision: "rejected" })}
                  className="px-4 py-2 rounded-full border border-light-outline-variant text-light-error font-label text-[13px] font-semibold hover:bg-light-error-container"
                >
                  Reject
                </button>
                <button
                  type="button"
                  onClick={() => setModal({ eventGroupId: item.event_group_id, code: item.event_code, decision: "verified" })}
                  className="px-4 py-2 rounded-full bg-light-primary text-light-on-primary font-label text-[13px] font-semibold hover:bg-light-primary-container"
                >
                  Clear &amp; verify
                </button>
              </div>
            </article>
          ))
        )}
      </div>

      {modal && (
        <div className="fixed inset-0 bg-black/40 flex items-center justify-center p-4 z-50">
          <form onSubmit={handleConfirm} className="bg-light-surface-container-lowest rounded-2xl p-6 max-w-md w-full border border-light-outline-variant flex flex-col gap-4">
            <h3 className="font-headline text-[18px] font-semibold">
              {modal.decision === "verified" ? "Clear & verify" : "Reject"} {modal.code}
            </h3>
            <p className="text-[13px] text-light-on-surface-variant">
              Platform admin decisions require a logged reason in the immutable audit log.
            </p>
            <textarea
              required
              rows={3}
              placeholder="Enter logged audit reason..."
              value={reason}
              onChange={(e) => setReason(e.target.value)}
              className="rounded-xl bg-light-surface-container-low border border-light-outline-variant p-3 text-[14px]"
            />
            <div className="flex justify-end gap-2">
              <button type="button" onClick={() => setModal(null)} className="px-4 py-2 rounded-full border border-light-outline-variant text-[13px] font-semibold">Cancel</button>
              <button type="submit" className="px-4 py-2 rounded-full bg-light-primary text-light-on-primary text-[13px] font-semibold">
                Confirm &amp; log
              </button>
            </div>
          </form>
        </div>
      )}
    </AdminShell>
  );
}
