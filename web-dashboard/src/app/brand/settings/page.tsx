'use client';

import { useEffect, useState } from 'react';
import { BrandShell } from '@/components/BrandShell';
import { apiFetch } from '@/lib/api';

export default function BrandSettingsBillingPage() {
  const [name, setName] = useState('');
  const [contactEmail, setContactEmail] = useState('');
  const [tier, setTier] = useState('Enterprise ESG');
  const [saved, setSaved] = useState(false);

  useEffect(() => {
    apiFetch<{ name: string; contact_email: string; subscription_tier: string }>('/brand/settings')
      .then((res) => {
        setName(res.name);
        setContactEmail(res.contact_email);
        setTier(res.subscription_tier);
      })
      .catch(() => {});
  }, []);

  async function save(e: React.FormEvent) {
    e.preventDefault();
    setSaved(false);
    await apiFetch('/brand/billing', {
      method: 'PUT',
      body: JSON.stringify({ name, contact_email: contactEmail, subscription_tier: tier }),
    });
    setSaved(true);
  }

  return (
    <BrandShell title="Settings & billing" subtitle="Company profile and ESG subscription plan">
      {saved && (
        <div className="rounded-xl bg-success-container text-on-success-container px-4 py-3 text-sm font-label">
          Company profile & billing plan updated.
        </div>
      )}
      <form
        onSubmit={save}
        className="rounded-xl bg-light-surface-container-lowest border border-light-outline-variant p-6 flex flex-col gap-4 max-w-xl"
      >
        <label className="flex flex-col gap-1">
          <span className="text-xs font-label font-semibold">Organisation Name</span>
          <input
            value={name}
            onChange={(e) => setName(e.target.value)}
            className="rounded-md border border-light-outline-variant bg-light-surface-container-low px-3 py-2 text-sm"
          />
        </label>
        <label className="flex flex-col gap-1">
          <span className="text-xs font-label font-semibold">Billing & ESG Contact Email</span>
          <input
            type="email"
            value={contactEmail}
            onChange={(e) => setContactEmail(e.target.value)}
            className="rounded-md border border-light-outline-variant bg-light-surface-container-low px-3 py-2 text-sm"
          />
        </label>
        <label className="flex flex-col gap-1">
          <span className="text-xs font-label font-semibold">Subscription Plan</span>
          <select
            value={tier}
            onChange={(e) => setTier(e.target.value)}
            className="rounded-md border border-light-outline-variant bg-light-surface-container-low px-3 py-2 text-sm"
          >
            <option>Starter Circularity</option>
            <option>Growth ESG</option>
            <option>Enterprise ESG</option>
          </select>
        </label>
        <button
          type="submit"
          className="w-fit px-6 py-2.5 rounded-full bg-light-primary text-light-on-primary font-label text-sm font-semibold"
        >
          Save changes
        </button>
      </form>
    </BrandShell>
  );
}
