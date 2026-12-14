"use client";

import Link from "next/link";
import React from "react";
import { AdminShell } from "@/components/AdminShell";
import { useGreenLoop } from "@/lib/greenloop-context";

export default function BrandDashboardPage() {
  const { actor, brands, products, queue, verifiedStats } = useGreenLoop();
  const brand = brands.find((b) => b.id === actor?.brandId) || brands[0];
  const pendingItems = queue.filter((q) => q.status === "pending" || q.status === "flagged").slice(0, 4);
  const budgetPct = brand?.monthly_points_budget
    ? Math.min(100, Math.round((verifiedStats.rewardSpend / brand.monthly_points_budget) * 100))
    : 0;

  const totalActionCount =
    verifiedStats.actionCounts.cold_wash +
    verifiedStats.actionCounts.repair +
    verifiedStats.actionCounts.slow_delivery +
    verifiedStats.actionCounts.return;
  const pctWidth = (n: number) => (totalActionCount > 0 ? Math.round((n / totalActionCount) * 100) : 0);

  const actionRows = [
    { label: "Cold wash", count: verifiedStats.actionCounts.cold_wash, color: "bg-light-primary" },
    { label: "Repair", count: verifiedStats.actionCounts.repair, color: "bg-light-secondary" },
    { label: "Slow delivery", count: verifiedStats.actionCounts.slow_delivery, color: "bg-light-primary/60" },
    { label: "Return / recycle", count: verifiedStats.actionCounts.return, color: "bg-light-tertiary" },
  ];

  return (
    <AdminShell
      portal="brand"
      title="Brand dashboard"
      subtitle={`${brand?.name || actor?.brandName || "Organization"} • Live Supabase Ledger`}
      headerAction={
        <Link
          href="/brand/esg"
          className="px-4 py-2 rounded-full bg-light-primary text-light-on-primary font-label text-[14px] font-semibold hover:bg-light-primary-container transition-colors"
        >
          Export ESG report
        </Link>
      }
    >
      <section className="grid grid-cols-1 md:grid-cols-3 gap-4">
        <article className="rounded-2xl bg-light-primary-container text-light-on-primary-container p-5 shadow-sm flex flex-col gap-1">
          <span className="font-label text-[12px] font-medium opacity-90">Verified CO2e saved</span>
          <span className="font-display text-[40px] leading-[44px] font-bold tabular-nums">
            {verifiedStats.co2eKg.toLocaleString()} kg
          </span>
          <span className="font-label text-[12px] font-medium opacity-90">
            Across {totalActionCount} verified events
          </span>
        </article>

        <article className="rounded-2xl bg-light-surface-container-lowest p-5 border border-light-outline-variant shadow-sm flex flex-col gap-1">
          <span className="font-label text-[12px] font-medium text-light-on-surface-variant">
            Active users (aggregated)
          </span>
          <span className="font-display text-[40px] leading-[44px] font-bold text-light-on-surface tabular-nums">
            {verifiedStats.activeUsers}
          </span>
          <span className="font-label text-[12px] font-medium text-success">
            Across {products.filter((p) => !brand || p.brand_id === brand.id).length} product SKUs
          </span>
        </article>

        <article className="rounded-2xl bg-light-surface-container-lowest p-5 border border-light-outline-variant shadow-sm flex flex-col gap-1">
          <span className="font-label text-[12px] font-medium text-light-on-surface-variant">Reward spend (MTD)</span>
          <span className="font-display text-[40px] leading-[44px] font-bold text-light-on-surface tabular-nums">
            {verifiedStats.rewardSpend.toLocaleString()}
          </span>
          <span className="font-label text-[12px] font-medium text-light-secondary">
            Points issued ({budgetPct}% of monthly cap)
          </span>
        </article>
      </section>

      <section className="grid grid-cols-1 lg:grid-cols-2 gap-4">
        <article className="rounded-2xl bg-light-surface-container-lowest p-6 border border-light-outline-variant flex flex-col gap-4">
          <h2 className="font-headline text-[18px] font-semibold text-light-on-surface">
            Verified events by action
          </h2>
          <div className="flex flex-col gap-3">
            {actionRows.map((row) => (
              <div key={row.label} className="flex flex-col gap-1">
                <div className="flex justify-between text-[14px]">
                  <span className="font-title font-medium text-light-on-surface">{row.label}</span>
                  <span className="font-mono text-[12px] text-light-on-surface tabular-nums">
                    {row.count} events
                  </span>
                </div>
                <div className="w-full h-2.5 rounded-full bg-light-surface-container overflow-hidden">
                  <div className={`h-2.5 rounded-full ${row.color}`} style={{ width: `${pctWidth(row.count)}%` }} />
                </div>
              </div>
            ))}
          </div>
        </article>

        <article className="rounded-2xl bg-light-surface-container-lowest p-6 border border-light-outline-variant flex flex-col justify-between gap-4">
          <div className="flex flex-col gap-3">
            <div className="flex items-center justify-between">
              <h2 className="font-headline text-[18px] font-semibold text-light-on-surface">
                Pending verification
              </h2>
              <Link href="/brand/verify" className="font-label text-[14px] font-semibold text-light-primary hover:underline">
                Open queue
              </Link>
            </div>
            <div className="divide-y divide-light-outline-variant border border-light-outline-variant rounded-xl overflow-hidden">
              {pendingItems.length === 0 ? (
                <div className="p-4 text-[14px] text-light-on-surface-variant">All queued proofs reviewed.</div>
              ) : (
                pendingItems.map((item) => (
                  <div key={item.event_id} className="p-3 flex items-center justify-between bg-light-surface-container-lowest">
                    <span className="font-title text-[15px] font-semibold text-light-on-surface">
                      {item.action_type.replace("_", " ")} • {item.product_name}
                    </span>
                    <span
                      className={`px-2.5 py-0.5 rounded-full font-label text-[12px] font-medium ${
                        item.status === "flagged"
                          ? "bg-warning-container text-on-warning-container"
                          : "bg-success-container text-on-success-container"
                      }`}
                    >
                      {item.status === "flagged" ? "Needs review" : "Proof OK"}
                    </span>
                  </div>
                ))
              )}
            </div>
          </div>
          <p className="font-label text-[12px] text-light-on-surface-variant">
            Append-only Supabase events ledger
          </p>
        </article>
      </section>
    </AdminShell>
  );
}
