"use client";

import React, { useState } from "react";
import { AdminShell } from "@/components/AdminShell";
import { useGreenLoop } from "@/lib/greenloop-context";

export default function BrandVerificationQueuePage() {
  const { queue, reviewEvent } = useGreenLoop();
  const [selectedId, setSelectedId] = useState<string>(queue[0]?.event_group_id || "");
  const [rejectReason, setRejectReason] = useState("");
  const [showRejectModal, setShowRejectModal] = useState(false);
  const [toast, setToast] = useState<string | null>(null);

  const visibleQueue = queue.filter((q) => q.status === "pending" || q.status === "flagged");
  const selected = queue.find((q) => q.event_group_id === selectedId) || visibleQueue[0] || queue[0];

  const handleApprove = async () => {
    if (!selected) return;
    await reviewEvent(selected.event_group_id, "verified", "Tier 3 brand confirmation", true);
    setToast(`${selected.event_code} confirmed at Tier 3 (1.00×)`);
  };

  const handleReject = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!selected || !rejectReason.trim()) return;
    await reviewEvent(selected.event_group_id, "rejected", rejectReason.trim(), false);
    setShowRejectModal(false);
    setRejectReason("");
    setToast(`${selected.event_code} rejected with reason logged`);
  };

  return (
    <AdminShell
      portal="brand"
      title="Verification queue"
      subtitle="Review EXIF-stripped proof photos for Tier 3 confirmation"
      headerAction={
        selected && (selected.status === "pending" || selected.status === "flagged") ? (
          <div className="flex items-center gap-2">
            <button
              type="button"
              onClick={() => setShowRejectModal(true)}
              className="px-4 py-2 rounded-full border border-light-outline-variant bg-light-surface-container-lowest text-light-error font-label text-[13px] font-semibold hover:bg-light-error-container"
            >
              Reject with reason
            </button>
            <button
              type="button"
              onClick={handleApprove}
              className="px-4 py-2 rounded-full bg-light-primary text-light-on-primary font-label text-[13px] font-semibold hover:bg-light-primary-container"
            >
              Approve selected
            </button>
          </div>
        ) : null
      }
    >
      {toast && (
        <div className="rounded-xl bg-success-container text-on-success-container px-4 py-3 font-label text-[13px] font-semibold flex items-center justify-between">
          <span>{toast}</span>
          <button type="button" onClick={() => setToast(null)} className="underline">Dismiss</button>
        </div>
      )}

      <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
        <div className="lg:col-span-2 rounded-2xl bg-light-surface-container-lowest border border-light-outline-variant overflow-hidden">
          <table className="w-full text-left border-collapse">
            <thead>
              <tr className="bg-light-surface-container-low border-b border-light-outline-variant font-label text-[12px] text-light-on-surface-variant">
                <th className="p-3.5">Event</th>
                <th className="p-3.5">Product</th>
                <th className="p-3.5">Hash check</th>
                <th className="p-3.5">Est. CO2e</th>
                <th className="p-3.5">Status</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-light-outline-variant text-[14px]">
              {queue.map((item) => {
                const isSelected = selected?.event_group_id === item.event_group_id;
                return (
                  <tr
                    key={item.event_id}
                    onClick={() => setSelectedId(item.event_group_id)}
                    className={`cursor-pointer transition-colors ${
                      isSelected ? "bg-light-surface-container" : "hover:bg-light-surface-container-low"
                    }`}
                  >
                    <td className="p-3.5 font-semibold text-light-on-surface">
                      <span className="capitalize">{item.action_type.replace("_", " ")}</span>{" "}
                      <span className="font-mono text-[12px] text-light-on-surface-variant">{item.event_code}</span>
                    </td>
                    <td className="p-3.5 text-light-on-surface">{item.product_name}</td>
                    <td className="p-3.5">
                      <span
                        className={`px-2.5 py-0.5 rounded-full font-label text-[12px] font-medium ${
                          item.status === "flagged"
                            ? "bg-warning-container text-on-warning-container"
                            : "bg-success-container text-on-success-container"
                        }`}
                      >
                        {item.status === "flagged" ? "Needs review" : "Proof OK"}
                      </span>
                    </td>
                    <td className="p-3.5 font-mono text-[13px] tabular-nums">{item.co2e_saved_kg} kg</td>
                    <td className="p-3.5 font-label text-[12px] uppercase font-semibold text-light-on-surface-variant">
                      {item.status}
                    </td>
                  </tr>
                );
              })}
            </tbody>
          </table>
        </div>

        <aside className="rounded-2xl bg-light-surface-container-lowest border border-light-outline-variant p-5 flex flex-col gap-4">
          <div className="flex items-center justify-between">
            <h2 className="font-headline text-[18px] font-semibold text-light-on-surface">Proof preview</h2>
            <span className="font-mono text-[12px] text-light-on-surface-variant">{selected?.event_code}</span>
          </div>

          {selected ? (
            <>
              <div className="rounded-xl bg-light-surface-container-low border border-light-outline-variant p-4 flex flex-col items-center justify-center text-center gap-2 min-h-[160px]">
                <span className="material-symbols-outlined text-[40px] text-light-primary">verified_user</span>
                <span className="font-label text-[13px] font-semibold text-light-on-surface">
                  EXIF &amp; GPS metadata stripped on device
                </span>
                <span className="font-mono text-[11px] text-light-on-surface-variant break-all">
                  SHA-256: {selected.proof_sha256 || "n/a"}
                </span>
              </div>

              <div className="flex flex-col gap-2 text-[13px]">
                <div className="flex justify-between">
                  <span className="text-light-on-surface-variant">Product SKU</span>
                  <span className="font-mono font-medium">{selected.product_sku}</span>
                </div>
                <div className="flex justify-between">
                  <span className="text-light-on-surface-variant">Current Tier</span>
                  <span className="font-semibold">Tier {selected.tier}</span>
                </div>
                <div className="flex justify-between">
                  <span className="text-light-on-surface-variant">Calculated CO2e</span>
                  <span className="font-mono font-semibold text-success">{selected.co2e_saved_kg} kg</span>
                </div>
                {selected.flag_reason && (
                  <div className="rounded-xl bg-warning-container text-on-warning-container p-3 text-[12px] font-medium mt-1">
                    {selected.flag_reason}
                  </div>
                )}
              </div>
            </>
          ) : (
            <p className="text-[14px] text-light-on-surface-variant">Select an event to inspect proof metadata.</p>
          )}
        </aside>
      </div>

      {showRejectModal && (
        <div className="fixed inset-0 bg-black/40 flex items-center justify-center p-4 z-50">
          <form onSubmit={handleReject} className="bg-light-surface-container-lowest rounded-2xl p-6 max-w-md w-full border border-light-outline-variant flex flex-col gap-4">
            <h3 className="font-headline text-[18px] font-semibold">Reject proof {selected?.event_code}</h3>
            <textarea
              required
              rows={3}
              placeholder="Explain why the proof was rejected (shown to consumer)..."
              value={rejectReason}
              onChange={(e) => setRejectReason(e.target.value)}
              className="w-full rounded-xl bg-light-surface-container-low border border-light-outline-variant p-3 text-[14px]"
            />
            <div className="flex justify-end gap-2">
              <button type="button" onClick={() => setShowRejectModal(false)} className="px-4 py-2 rounded-full border border-light-outline-variant text-[13px] font-semibold">
                Cancel
              </button>
              <button type="submit" className="px-4 py-2 rounded-full bg-light-error text-light-on-error text-[13px] font-semibold">
                Confirm reject
              </button>
            </div>
          </form>
        </div>
      )}
    </AdminShell>
  );
}
