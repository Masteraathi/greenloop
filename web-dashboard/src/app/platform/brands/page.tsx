"use client";

import React, { useState } from "react";
import { AdminShell } from "@/components/AdminShell";
import { useGreenLoop } from "@/lib/greenloop-context";

export default function PlatformBrandApprovalPage() {
  const { brands, reviewBrand } = useGreenLoop();
  const [reason, setReason] = useState("");

  const pending = brands.filter((b) => b.approval_status === "pending");
  const approved = brands.filter((b) => b.approval_status === "approved");

  return (
    <AdminShell
      portal="platform"
      title="Brand approval"
      subtitle="Platform Super Admin • Organization Onboarding Verification"
    >
      <section className="grid grid-cols-1 md:grid-cols-3 gap-4">
        <div className="rounded-2xl bg-light-surface-container-lowest border border-light-outline-variant p-5">
          <span className="font-label text-[12px] text-light-on-surface-variant">Pending verification</span>
          <p className="font-display text-[32px] font-bold mt-1">{pending.length}</p>
          <span className="font-label text-[12px] text-light-secondary">Awaiting KYC / domain check</span>
        </div>
        <div className="rounded-2xl bg-light-surface-container-lowest border border-light-outline-variant p-5">
          <span className="font-label text-[12px] text-light-on-surface-variant">Approved brands</span>
          <p className="font-display text-[32px] font-bold text-success mt-1">{approved.length}</p>
          <span className="font-label text-[12px] text-light-on-surface-variant">Active QR &amp; ESG tenants</span>
        </div>
        <div className="rounded-2xl bg-light-surface-container-lowest border border-light-outline-variant p-5">
          <span className="font-label text-[12px] text-light-on-surface-variant">Rejected / incomplete</span>
          <p className="font-display text-[32px] font-bold mt-1">{brands.filter((b) => b.approval_status === "rejected").length}</p>
          <span className="font-label text-[12px] text-light-on-surface-variant">Last 90 days</span>
        </div>
      </section>

      <section className="rounded-2xl bg-light-surface-container-lowest border border-light-outline-variant p-6 flex flex-col gap-4">
        <h2 className="font-headline text-[18px] font-semibold">Pending brand sign-ups</h2>
        {pending.length === 0 ? (
          <p className="text-[14px] text-light-on-surface-variant">No pending brand sign-ups.</p>
        ) : (
          pending.map((b) => (
            <div key={b.id} className="rounded-xl bg-light-surface-container-low border border-light-outline-variant p-4 flex flex-wrap items-center justify-between gap-4">
              <div>
                <div className="flex items-center gap-2">
                  <span className="font-headline text-[16px] font-semibold">{b.name}</span>
                  <span className="px-2.5 py-0.5 rounded-full bg-success-container text-on-success-container font-label text-[11px] font-semibold">
                    GST &amp; DNS verified
                  </span>
                </div>
                <p className="font-label text-[12px] text-light-on-surface-variant mt-1">
                  Domain: {b.domain} • {b.country} • Plan: {b.plan} • Contact: {b.esg_contact_email}
                </p>
              </div>
              <div className="flex items-center gap-2">
                <input
                  value={reason}
                  onChange={(e) => setReason(e.target.value)}
                  className="rounded-xl bg-light-surface-container-lowest border border-light-outline-variant px-3 py-1.5 text-[12px]"
                  placeholder="Approval note"
                />
                <button type="button" disabled={!reason.trim()} onClick={() => reviewBrand(b.id, "rejected", reason.trim())} className="px-4 py-2 rounded-full border border-light-outline-variant text-light-error font-label text-[13px] font-semibold disabled:opacity-50">
                  Reject
                </button>
                <button type="button" disabled={!reason.trim()} onClick={() => reviewBrand(b.id, "approved", reason.trim())} className="px-4 py-2 rounded-full bg-light-primary text-light-on-primary font-label text-[13px] font-semibold disabled:opacity-50">
                  Approve tenant
                </button>
              </div>
            </div>
          ))
        )}
      </section>

      <section className="rounded-2xl bg-light-surface-container-lowest border border-light-outline-variant p-6 flex flex-col gap-3">
        <h2 className="font-headline text-[18px] font-semibold">Recently approved brands</h2>
        <div className="divide-y divide-light-outline-variant border border-light-outline-variant rounded-xl overflow-hidden">
          {approved.map((b) => (
            <div key={b.id} className="p-3.5 flex items-center justify-between">
              <div>
                <p className="font-title font-semibold text-[14px]">{b.name}</p>
                <p className="font-label text-[12px] text-light-on-surface-variant">{b.domain} • {b.plan}</p>
              </div>
              <span className="px-2.5 py-0.5 rounded-full bg-success-container text-on-success-container font-label text-[12px] font-semibold">Approved</span>
            </div>
          ))}
        </div>
      </section>
    </AdminShell>
  );
}
