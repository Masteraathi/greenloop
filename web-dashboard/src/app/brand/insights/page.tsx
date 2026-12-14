"use client";

import React from "react";
import { AdminShell } from "@/components/AdminShell";
import { useGreenLoop } from "@/lib/greenloop-context";

export default function BrandConsumerInsightsPage() {
  const { actor, products, queue, verifiedStats } = useGreenLoop();
  const brandProducts = products.filter((p) => !actor?.brandId || p.brand_id === actor.brandId);
  const totalScans = brandProducts.reduce((sum, p) => sum + (p.qr_scan_count || 0), 0);
  const totalVerified =
    verifiedStats.actionCounts.cold_wash +
    verifiedStats.actionCounts.repair +
    verifiedStats.actionCounts.slow_delivery +
    verifiedStats.actionCounts.return;
  const topAction = [
    { label: "Cold wash", count: verifiedStats.actionCounts.cold_wash },
    { label: "Repair", count: verifiedStats.actionCounts.repair },
    { label: "Slow delivery", count: verifiedStats.actionCounts.slow_delivery },
    { label: "Return", count: verifiedStats.actionCounts.return },
  ].sort((a, b) => b.count - a.count)[0];

  const insights = [
    {
      label: "Active consumers (aggregated)",
      value: String(verifiedStats.activeUsers),
      detail: `${totalVerified} total verified actions`,
      tone: "text-success",
    },
    {
      label: "Total QR scans",
      value: totalScans.toLocaleString(),
      detail: `Across ${brandProducts.length} registered SKUs`,
      tone: "text-light-primary",
    },
    {
      label: "Top verified action",
      value: totalVerified > 0 ? topAction.label : "—",
      detail: totalVerified > 0 ? `${topAction.count} verified events` : "No verified events yet",
      tone: "text-light-secondary",
    },
  ];

  return (
    <AdminShell
      portal="brand"
      title="Consumer insights"
      subtitle="Aggregated engagement metrics only • No individual user details"
    >
      <section className="grid grid-cols-1 md:grid-cols-3 gap-4">
        {insights.map((item) => (
          <article key={item.label} className="rounded-2xl bg-light-surface-container-lowest border border-light-outline-variant p-5 flex flex-col gap-1">
            <span className="font-label text-[12px] text-light-on-surface-variant">{item.label}</span>
            <span className={`font-display text-[36px] leading-[40px] font-bold ${item.tone}`}>{item.value}</span>
            <span className="font-label text-[12px] text-light-on-surface-variant">{item.detail}</span>
          </article>
        ))}
      </section>

      <section className="rounded-2xl bg-light-surface-container-lowest border border-light-outline-variant p-6 flex flex-col gap-4">
        <h2 className="font-headline text-[18px] font-semibold">Privacy-Preserving Cohort Breakdown</h2>
        <p className="text-[14px] text-light-on-surface-variant">
          All engagement metrics are computed in Supabase via security-definer aggregation RPCs. Individual consumer handles, emails, phone numbers, and community posts are strictly isolated by Row Level Security.
        </p>
        <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
          <div className="rounded-xl bg-light-surface-container-low p-4 border border-light-outline-variant">
            <p className="font-title font-semibold text-[15px]">Open verification queue</p>
            <p className="font-mono text-[13px] mt-2 text-light-on-surface-variant">
              {queue.filter((q) => q.status === "pending" || q.status === "flagged").length} proofs awaiting review
            </p>
          </div>
          <div className="rounded-xl bg-light-surface-container-low p-4 border border-light-outline-variant">
            <p className="font-title font-semibold text-[15px]">Verified CO2e avoided</p>
            <p className="font-mono text-[13px] mt-2 text-light-on-surface-variant">
              {verifiedStats.co2eKg.toLocaleString()} kg CO2e
            </p>
          </div>
        </div>
      </section>
    </AdminShell>
  );
}
