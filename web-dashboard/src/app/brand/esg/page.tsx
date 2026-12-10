'use client';

import { useEffect, useState } from 'react';
import { BrandShell } from '@/components/BrandShell';
import { apiFetch, downloadExport } from '@/lib/api';

interface EsgReportData {
  brand_name: string;
  period: string;
  factor_version: string;
  audit_status: string;
  rows: {
    category: string;
    verified_actions: number;
    avoided_co2e_kg: number;
    methodology: string;
  }[];
}

export default function BrandEsgPage() {
  const [report, setReport] = useState<EsgReportData | null>(null);

  useEffect(() => {
    apiFetch<EsgReportData>('/brand/esg-report').then(setReport).catch(() => {});
  }, []);

  return (
    <BrandShell
      title="ESG report"
      subtitle="Scope 3 Category 11 (Use of sold products) & Category 12 (End-of-life)"
      headerRight={
        <div className="flex items-center gap-3">
          <button
            type="button"
            onClick={() => downloadExport('/brand/esg-report/export?format=csv', 'greenloop-esg-report.csv')}
            className="px-5 py-2 rounded-full bg-light-surface-container-lowest border border-light-outline-variant text-light-primary font-label text-sm font-semibold"
          >
            Export CSV
          </button>
          <button
            type="button"
            onClick={() => downloadExport('/brand/esg-report/export?format=pdf', 'greenloop-esg-report.pdf')}
            className="px-5 py-2 rounded-full bg-light-primary text-light-on-primary font-label text-sm font-semibold"
          >
            Export PDF
          </button>
        </div>
      }
    >
      {report && (
        <>
          <section className="rounded-xl bg-light-surface-container-lowest p-6 border border-light-outline-variant grid grid-cols-1 md:grid-cols-3 gap-6">
            <div>
              <span className="text-xs text-light-on-surface-variant block">Reporting period</span>
              <span className="font-title text-lg font-semibold">{report.period}</span>
            </div>
            <div>
              <span className="text-xs text-light-on-surface-variant block">Emission factor version</span>
              <span className="font-mono text-lg font-semibold">{report.factor_version}</span>
            </div>
            <div>
              <span className="text-xs text-light-on-surface-variant block">Audit status</span>
              <span className="inline-flex mt-1 px-3 py-0.5 rounded-full bg-success-container text-on-success-container font-label text-xs">
                {report.audit_status}
              </span>
            </div>
          </section>

          <section className="rounded-xl bg-light-surface-container-lowest border border-light-outline-variant overflow-hidden">
            <table className="w-full text-left border-collapse">
              <thead className="bg-light-surface-container-low border-b border-light-outline-variant">
                <tr>
                  <th className="p-4 text-xs font-label text-light-on-surface-variant">Scope 3 Category</th>
                  <th className="p-4 text-xs font-label text-light-on-surface-variant">Verified Actions</th>
                  <th className="p-4 text-xs font-label text-light-on-surface-variant">Avoided CO2e</th>
                  <th className="p-4 text-xs font-label text-light-on-surface-variant">Methodology</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-light-outline-variant">
                {report.rows.map((r) => (
                  <tr key={r.category}>
                    <td className="p-4 font-title font-semibold">{r.category}</td>
                    <td className="p-4 font-mono text-sm tabular-nums">{r.verified_actions}</td>
                    <td className="p-4 font-mono text-sm text-success tabular-nums">
                      {r.avoided_co2e_kg.toFixed(3)} kg
                    </td>
                    <td className="p-4 text-sm text-light-on-surface-variant">{r.methodology}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </section>
        </>
      )}
    </BrandShell>
  );
}
