"use client";

import React, { useState } from "react";
import { AdminShell } from "@/components/AdminShell";
import { useGreenLoop } from "@/lib/greenloop-context";

export default function PlatformFeatureFlagsPage() {
  const { brands, flags, toggleFlag } = useGreenLoop();
  const [selectedBrandId, setSelectedBrandId] = useState<string>("all");
  const [banner, setBanner] = useState<string | null>(null);

  const visibleFlags =
    selectedBrandId === "all"
      ? flags
      : flags.filter((f) => f.brand_id === null || f.brand_id === selectedBrandId);

  return (
    <AdminShell
      portal="platform"
      title="Feature flags"
      subtitle="Platform Super Admin • Per-Brand Capability Rollout"
    >
      {banner && (
        <div className="rounded-xl bg-success-container text-on-success-container px-4 py-3 font-label text-[13px] font-semibold">
          {banner}
        </div>
      )}

      <div className="flex flex-wrap gap-2">
        <button
          type="button"
          onClick={() => setSelectedBrandId("all")}
          className={`px-4 py-1.5 rounded-full font-label text-[13px] font-semibold ${
            selectedBrandId === "all" ? "bg-light-primary text-light-on-primary" : "bg-light-surface-container text-light-on-surface-variant"
          }`}
        >
          All {brands.length} brands
        </button>
        {brands.filter((b) => b.approval_status === "approved").map((b) => (
          <button
            key={b.id}
            type="button"
            onClick={() => setSelectedBrandId(b.id)}
            className={`px-4 py-1.5 rounded-full font-label text-[13px] font-semibold ${
              selectedBrandId === b.id ? "bg-light-primary text-light-on-primary" : "bg-light-surface-container text-light-on-surface-variant"
            }`}
          >
            {b.name}
          </button>
        ))}
      </div>

      <div className="flex flex-col gap-3">
        {visibleFlags.map((flag) => (
          <article key={flag.id} className="rounded-2xl bg-light-surface-container-lowest border border-light-outline-variant p-5 flex items-center justify-between gap-4">
            <div>
              <div className="flex items-center gap-2">
                <h2 className="font-headline text-[16px] font-semibold">{flag.name}</h2>
                <span className="font-mono text-[12px] px-2.5 py-0.5 rounded-full bg-light-surface-container">{flag.flag_key}</span>
              </div>
              <p className="text-[13px] text-light-on-surface-variant mt-1">{flag.description}</p>
            </div>
            <button
              type="button"
              onClick={async () => {
                await toggleFlag(flag.id, !flag.enabled);
                setBanner("Feature flag updated and logged.");
              }}
              className={`px-4 py-2 rounded-full font-label text-[13px] font-semibold ${
                flag.enabled
                  ? "bg-success-container text-on-success-container"
                  : "bg-light-surface-container text-light-on-surface-variant"
              }`}
            >
              {flag.enabled ? "ON" : "OFF"}
            </button>
          </article>
        ))}
      </div>
    </AdminShell>
  );
}
