"use client";

import React from "react";
import { AdminShell } from "@/components/AdminShell";
import { useGreenLoop } from "@/lib/greenloop-context";

export default function PlatformHealthPage() {
  const { brands, queue, reports, platformHealth } = useGreenLoop();
  const approvedBrands = platformHealth?.approved_brands ?? brands.filter((b) => b.approval_status === "approved").length;
  const pendingBrands = platformHealth?.pending_brands ?? brands.filter((b) => b.approval_status === "pending").length;
  const openFraud = platformHealth?.open_fraud_queue ?? queue.filter((q) => q.status === "flagged").length;
  const openReports = platformHealth?.open_moderation_queue ?? reports.filter((r) => r.status === "pending").length;

  return (
    <AdminShell
      portal="platform"
      title="Platform health"
      subtitle="Platform Super Admin • Live Supabase Operational Telemetry"
    >
      <section className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
        <article className="rounded-2xl bg-light-surface-container-lowest border border-light-outline-variant p-5">
          <span className="font-label text-[12px] text-light-on-surface-variant">Registered profiles</span>
          <p className="font-display text-[32px] font-bold mt-1">
            {(platformHealth?.total_users ?? 0).toLocaleString()}
          </p>
          <span className="font-label text-[12px] text-success">Live Supabase profiles</span>
        </article>
        <article className="rounded-2xl bg-light-surface-container-lowest border border-light-outline-variant p-5">
          <span className="font-label text-[12px] text-light-on-surface-variant">Verified events (MTD)</span>
          <p className="font-display text-[32px] font-bold text-success mt-1">
            {(platformHealth?.verified_events_mtd ?? 0).toLocaleString()}
          </p>
          <span className="font-label text-[12px] text-light-on-surface-variant">Month-to-date</span>
        </article>
        <article className="rounded-2xl bg-light-surface-container-lowest border border-light-outline-variant p-5">
          <span className="font-label text-[12px] text-light-on-surface-variant">Reward points (MTD)</span>
          <p className="font-display text-[32px] font-bold mt-1">
            {(platformHealth?.reward_points_mtd ?? 0).toLocaleString()} pts
          </p>
          <span className="font-label text-[12px] text-light-on-surface-variant">Across {approvedBrands} approved brands</span>
        </article>
        <article className="rounded-2xl bg-light-surface-container-lowest border border-light-outline-variant p-5">
          <span className="font-label text-[12px] text-light-on-surface-variant">Open queues</span>
          <p className="font-display text-[32px] font-bold mt-1">{openFraud + openReports}</p>
          <span className="font-label text-[12px] text-light-on-surface-variant">
            {openFraud} fraud • {openReports} moderation
          </span>
        </article>
      </section>

      <section className="rounded-2xl bg-light-surface-container-lowest border border-light-outline-variant p-6 flex flex-col gap-3">
        <h2 className="font-headline text-[18px] font-semibold">Tenant &amp; queue breakdown</h2>
        <div className="divide-y divide-light-outline-variant border border-light-outline-variant rounded-xl">
          <div className="p-3.5 flex items-center justify-between text-[14px]">
            <span className="font-medium">Approved brand tenants</span>
            <span className="font-mono text-[13px] text-success">{approvedBrands}</span>
          </div>
          <div className="p-3.5 flex items-center justify-between text-[14px]">
            <span className="font-medium">Pending brand applications</span>
            <span className="font-mono text-[13px]">{pendingBrands}</span>
          </div>
          <div className="p-3.5 flex items-center justify-between text-[14px]">
            <span className="font-medium">Open fraud &amp; duplicate proof items</span>
            <span className="font-mono text-[13px]">{openFraud}</span>
          </div>
          <div className="p-3.5 flex items-center justify-between text-[14px]">
            <span className="font-medium">Pending moderation reports</span>
            <span className="font-mono text-[13px]">{openReports}</span>
          </div>
        </div>
      </section>
    </AdminShell>
  );
}
