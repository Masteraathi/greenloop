"use client";

import React, { useState } from "react";
import { AdminShell } from "@/components/AdminShell";
import { useGreenLoop } from "@/lib/greenloop-context";

const CATEGORIES = ["All categories", "Emission factor", "Fraud decision", "Moderation", "Feature flag", "Brand approval"];

export default function PlatformAuditLogPage() {
  const { auditLogs } = useGreenLoop();
  const [category, setCategory] = useState("All categories");

  const filtered = category === "All categories" ? auditLogs : auditLogs.filter((l) => l.category === category);

  return (
    <AdminShell
      portal="platform"
      title="Audit log viewer"
      subtitle="Platform Super Admin • Who Changed What and When"
    >
      <div className="flex flex-wrap gap-2">
        {CATEGORIES.map((cat) => (
          <button
            key={cat}
            type="button"
            onClick={() => setCategory(cat)}
            className={`px-4 py-1.5 rounded-full font-label text-[13px] font-semibold ${
              category === cat
                ? "bg-light-primary text-light-on-primary"
                : "bg-light-surface-container text-light-on-surface-variant hover:bg-light-surface-container-high"
            }`}
          >
            {cat}
          </button>
        ))}
      </div>

      <section className="rounded-2xl bg-light-surface-container-lowest border border-light-outline-variant overflow-hidden">
        <table className="w-full text-left border-collapse">
          <thead>
            <tr className="bg-light-surface-container-low border-b border-light-outline-variant font-label text-[12px] text-light-on-surface-variant">
              <th className="p-3.5">Timestamp (UTC)</th>
              <th className="p-3.5">Actor</th>
              <th className="p-3.5">Action</th>
              <th className="p-3.5">Target</th>
              <th className="p-3.5">Change summary &amp; reason</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-light-outline-variant text-[13px]">
            {filtered.map((log) => (
              <tr key={log.id}>
                <td className="p-3.5 font-mono text-[12px] text-light-on-surface-variant">
                  {log.created_at.replace("T", " ").slice(0, 19)}
                </td>
                <td className="p-3.5 font-semibold">{log.actor_label}</td>
                <td className="p-3.5 font-mono text-[12px]">{log.category}</td>
                <td className="p-3.5 font-mono text-[12px]">{log.target}</td>
                <td className="p-3.5">
                  <span className="font-semibold text-light-on-surface">{log.change_summary}</span>
                  {log.reason && <span className="block text-[12px] text-light-on-surface-variant">Reason: {log.reason}</span>}
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </section>
    </AdminShell>
  );
}
