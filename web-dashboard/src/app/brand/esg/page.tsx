"use client";

import React from "react";
import { AdminShell } from "@/components/AdminShell";
import { useGreenLoop } from "@/lib/greenloop-context";

export default function BrandEsgReportPage() {
  const { esgReport, exportEsgCsv } = useGreenLoop();

  const rows = esgReport?.categories?.length
    ? esgReport.categories.map((c) => ({
        category: c.category,
        actions: `${c.verified_actions} (${c.actions_label})`,
        co2e: `${c.avoided_co2e_kg} kg`,
        methodology: c.methodology,
      }))
    : [];

  const periodLabel =
    esgReport?.period_start && esgReport?.period_end
      ? `${esgReport.period_start.slice(0, 10)} to ${esgReport.period_end.slice(0, 10)}`
      : "Current quarter";

  const handleExportCsv = async () => {
    const csv = await exportEsgCsv();
    const blob = new Blob([csv], { type: "text/csv;charset=utf-8;" });
    const url = URL.createObjectURL(blob);
    const a = document.createElement("a");
    a.href = url;
    a.download = "greenloop-scope3-esg-report.csv";
    a.click();
    URL.revokeObjectURL(url);
  };

  return (
    <AdminShell
      portal="brand"
      title="ESG report"
      subtitle="Scope 3 Category 11 (Use of sold products) & Category 12 (End-of-life)"
      headerAction={
        <div className="flex items-center gap-2">
          <button
            type="button"
            onClick={handleExportCsv}
            className="px-4 py-2 rounded-full border border-light-outline-variant bg-light-surface-container-lowest font-label text-[13px] font-semibold hover:bg-light-surface-container"
          >
            Export CSV
          </button>
          <button
            type="button"
            onClick={() => window.print()}
            className="px-4 py-2 rounded-full bg-light-primary text-light-on-primary font-label text-[13px] font-semibold hover:bg-light-primary-container"
          >
            Export PDF
          </button>
        </div>
      }
    >
      <section className="grid grid-cols-1 md:grid-cols-3 gap-4">
        <div className="rounded-2xl bg-light-surface-container-lowest p-5 border border-light-outline-variant">
          <span className="font-label text-[12px] text-light-on-surface-variant">Reporting period</span>
          <p className="font-headline text-[18px] font-semibold mt-1">{periodLabel}</p>
        </div>
        <div className="rounded-2xl bg-light-surface-container-lowest p-5 border border-light-outline-variant">
          <span className="font-label text-[12px] text-light-on-surface-variant">Emission factor version</span>
          <p className="font-mono text-[18px] font-semibold mt-1">{esgReport?.factor_version || "—"}</p>
        </div>
        <div className="rounded-2xl bg-success-container text-on-success-container p-5">
          <span className="font-label text-[12px]">Audit status</span>
          <p className="font-headline text-[18px] font-semibold mt-1">{esgReport?.audit_status || "Verified events only"}</p>
        </div>
      </section>

      <section className="rounded-2xl bg-light-surface-container-lowest border border-light-outline-variant overflow-hidden">
        <table className="w-full text-left border-collapse">
          <thead>
            <tr className="bg-light-surface-container-low border-b border-light-outline-variant font-label text-[12px] text-light-on-surface-variant">
              <th className="p-4">Scope 3 Category</th>
              <th className="p-4">Verified Actions</th>
              <th className="p-4">Avoided CO2e</th>
              <th className="p-4">Methodology</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-light-outline-variant text-[14px]">
            {rows.length === 0 ? (
              <tr>
                <td colSpan={4} className="p-6 text-center text-light-on-surface-variant">
                  No verified ESG report rows yet for this period.
                </td>
              </tr>
            ) : (
              rows.map((r) => (
                <tr key={r.category}>
                  <td className="p-4 font-semibold text-light-on-surface">{r.category}</td>
                  <td className="p-4 font-mono text-[13px]">{r.actions}</td>
                  <td className="p-4 font-mono text-[14px] font-semibold text-success">{r.co2e}</td>
                  <td className="p-4 text-light-on-surface-variant">{r.methodology}</td>
                </tr>
              ))
            )}
          </tbody>
        </table>
      </section>
    </AdminShell>
  );
}
