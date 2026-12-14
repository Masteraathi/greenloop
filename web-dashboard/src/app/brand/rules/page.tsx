"use client";

import React, { useEffect, useState } from "react";
import { AdminShell } from "@/components/AdminShell";
import { useGreenLoop } from "@/lib/greenloop-context";

export default function BrandVerificationRulesPage() {
  const { rules, saveVerificationRules } = useGreenLoop();
  const [draft, setDraft] = useState(rules);
  const [saved, setSaved] = useState(false);

  useEffect(() => {
    setDraft(rules);
  }, [rules]);

  const handleSave = async () => {
    await saveVerificationRules(draft);
    setSaved(true);
    setTimeout(() => setSaved(false), 2500);
  };

  return (
    <AdminShell
      portal="brand"
      title="Verification rules"
      subtitle="Configure proof requirements per consumer action"
      headerAction={
        draft.length > 0 ? (
          <button
            type="button"
            onClick={handleSave}
            className="px-5 py-2 rounded-full bg-light-primary text-light-on-primary font-label text-[13px] font-semibold hover:bg-light-primary-container"
          >
            Save rules
          </button>
        ) : undefined
      }
    >
      {saved && (
        <div className="rounded-xl bg-success-container text-on-success-container px-4 py-3 font-label text-[13px] font-semibold">
          Verification rules saved.
        </div>
      )}

      {draft.length === 0 ? (
        <div className="rounded-2xl bg-light-surface-container-lowest border border-light-outline-variant p-8 text-center text-light-on-surface-variant">
          No verification rules configured yet.
        </div>
      ) : (
        <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
          {draft.map((rule, idx) => (
            <article key={rule.id} className="rounded-2xl bg-light-surface-container-lowest border border-light-outline-variant p-5 flex flex-col gap-4">
              <div className="flex items-center justify-between">
                <h2 className="font-headline text-[18px] font-semibold capitalize">
                  {rule.action_type.replace("_", " ")}
                </h2>
                <span className="px-3 py-1 rounded-full bg-success-container text-on-success-container font-mono text-[12px] font-semibold">
                  {rule.base_points} base pts
                </span>
              </div>

              <label className="flex flex-col gap-1.5">
                <span className="font-label text-[13px] font-semibold text-light-on-surface-variant">Base points</span>
                <input
                  type="number"
                  min={0}
                  value={rule.base_points}
                  onChange={(e) => {
                    const next = [...draft];
                    next[idx] = { ...rule, base_points: Number(e.target.value) };
                    setDraft(next);
                  }}
                  className="rounded-xl bg-light-surface-container-low border border-light-outline-variant px-3.5 py-2 text-[14px] font-mono"
                />
              </label>

              <label className="flex flex-col gap-1.5">
                <span className="font-label text-[13px] font-semibold text-light-on-surface-variant">Required proof</span>
                <input
                  type="text"
                  value={rule.required_proof}
                  onChange={(e) => {
                    const next = [...draft];
                    next[idx] = { ...rule, required_proof: e.target.value };
                    setDraft(next);
                  }}
                  className="rounded-xl bg-light-surface-container-low border border-light-outline-variant px-3.5 py-2 text-[14px]"
                />
              </label>

              <label className="flex items-center justify-between pt-1 cursor-pointer">
                <span className="font-label text-[13px] text-light-on-surface">Auto Tier-2 SHA-256 hash check</span>
                <input
                  type="checkbox"
                  checked={rule.auto_tier2_hash_check}
                  onChange={(e) => {
                    const next = [...draft];
                    next[idx] = { ...rule, auto_tier2_hash_check: e.target.checked };
                    setDraft(next);
                  }}
                  className="h-4 w-4 accent-light-primary"
                />
              </label>
            </article>
          ))}
        </div>
      )}
    </AdminShell>
  );
}
