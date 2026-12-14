"use client";

import React, { useEffect, useState } from "react";
import { AdminShell } from "@/components/AdminShell";
import { useGreenLoop } from "@/lib/greenloop-context";

export default function BrandSettingsBillingPage() {
  const { actor, brands, saveBrandProfile } = useGreenLoop();
  const brand = brands.find((b) => b.id === actor?.brandId) || brands[0];

  const [name, setName] = useState(brand?.name || "");
  const [esgEmail, setEsgEmail] = useState(brand?.esg_contact_email || "");
  const [domain, setDomain] = useState(brand?.domain || "");
  const [saved, setSaved] = useState(false);

  useEffect(() => {
    if (brand) {
      setName(brand.name);
      setEsgEmail(brand.esg_contact_email);
      setDomain(brand.domain);
    }
  }, [brand]);

  const handleSave = async (e: React.FormEvent) => {
    e.preventDefault();
    await saveBrandProfile({ name, esg_contact_email: esgEmail, domain });
    setSaved(true);
    setTimeout(() => setSaved(false), 2500);
  };

  return (
    <AdminShell
      portal="brand"
      title="Settings & billing"
      subtitle="Company profile and GreenLoop subscription"
    >
      {saved && (
        <div className="rounded-xl bg-success-container text-on-success-container px-4 py-3 font-label text-[13px] font-semibold">
          Company profile saved.
        </div>
      )}

      <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
        <form onSubmit={handleSave} className="rounded-2xl bg-light-surface-container-lowest border border-light-outline-variant p-6 flex flex-col gap-4">
          <h2 className="font-headline text-[18px] font-semibold">Company profile</h2>
          <label className="flex flex-col gap-1.5">
            <span className="font-label text-[13px] font-semibold">Organization name</span>
            <input value={name} onChange={(e) => setName(e.target.value)} className="rounded-xl bg-light-surface-container-low border border-light-outline-variant px-3.5 py-2 text-[14px]" />
          </label>
          <label className="flex flex-col gap-1.5">
            <span className="font-label text-[13px] font-semibold">ESG reporting contact</span>
            <input type="email" value={esgEmail} onChange={(e) => setEsgEmail(e.target.value)} className="rounded-xl bg-light-surface-container-low border border-light-outline-variant px-3.5 py-2 text-[14px]" />
          </label>
          <label className="flex flex-col gap-1.5">
            <span className="font-label text-[13px] font-semibold">Verified corporate domain</span>
            <input value={domain} onChange={(e) => setDomain(e.target.value)} className="rounded-xl bg-light-surface-container-low border border-light-outline-variant px-3.5 py-2 text-[14px] font-mono" />
          </label>
          <button type="submit" disabled={!brand} className="w-fit px-5 py-2.5 rounded-full bg-light-primary text-light-on-primary font-label text-[13px] font-semibold hover:bg-light-primary-container disabled:opacity-50">
            Save profile
          </button>
        </form>

        <section className="rounded-2xl bg-light-surface-container-lowest border border-light-outline-variant p-6 flex flex-col justify-between gap-4">
          <div>
            <h2 className="font-headline text-[18px] font-semibold">Subscription</h2>
            <p className="font-title text-[16px] font-semibold text-light-primary mt-3">
              {brand ? `${brand.plan} • ₹${brand.monthly_fee_inr.toLocaleString()} / mo` : "No active plan loaded"}
            </p>
            <p className="font-body text-[14px] text-light-on-surface-variant mt-1">
              Includes QR lifecycle tracking &amp; Scope 3 PDF/CSV exports.
            </p>
          </div>
          <button
            type="button"
            onClick={() => window.print()}
            className="w-fit px-4 py-2 rounded-full border border-light-outline-variant font-label text-[13px] font-semibold hover:bg-light-surface-container"
          >
            Download invoices
          </button>
        </section>
      </div>
    </AdminShell>
  );
}
