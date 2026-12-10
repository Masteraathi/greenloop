'use client';

import { useCallback, useEffect, useState } from 'react';
import { BrandShell } from '@/components/BrandShell';
import { apiFetch } from '@/lib/api';

interface IntegrationItem {
  id: string;
  provider: string;
  api_key_prefix: string;
  status: string;
  webhook_url: string | null;
}

export default function BrandIntegrationsPage() {
  const [items, setItems] = useState<IntegrationItem[]>([]);
  const [provider, setProvider] = useState('SAP ERP');
  const [webhookUrl, setWebhookUrl] = useState('https://erp.ecohome.io/greenloop-hook');
  const [newKey, setNewKey] = useState<string | null>(null);

  const load = useCallback(async () => {
    const res = await apiFetch<{ integrations: IntegrationItem[] }>('/brand/settings');
    setItems(res.integrations || []);
  }, []);

  useEffect(() => {
    load().catch(() => {});
  }, [load]);

  async function addKey(e: React.FormEvent) {
    e.preventDefault();
    const res = await apiFetch<{ api_key: string }>('/brand/integrations', {
      method: 'POST',
      body: JSON.stringify({ provider, webhook_url: webhookUrl }),
    });
    setNewKey(res.api_key);
    await load();
  }

  return (
    <BrandShell title="Integrations & API keys" subtitle="Connect Shopify, CRM, or SAP ERP for verified event sync">
      {newKey && (
        <div className="rounded-xl bg-success-container text-on-success-container p-4 text-sm font-mono">
          Generated API key (copy now, shown once): {newKey}
        </div>
      )}

      <form
        onSubmit={addKey}
        className="rounded-xl bg-light-surface-container-lowest border border-light-outline-variant p-5 flex flex-wrap gap-3 items-end"
      >
        <label className="flex flex-col gap-1">
          <span className="text-xs font-label font-semibold">Connector</span>
          <select
            value={provider}
            onChange={(e) => setProvider(e.target.value)}
            className="rounded-md border border-light-outline-variant bg-light-surface-container-low px-3 py-2 text-sm"
          >
            <option>Shopify</option>
            <option>SAP ERP</option>
            <option>Salesforce CRM</option>
          </select>
        </label>
        <label className="flex-1 min-w-[240px] flex flex-col gap-1">
          <span className="text-xs font-label font-semibold">Webhook URL</span>
          <input
            value={webhookUrl}
            onChange={(e) => setWebhookUrl(e.target.value)}
            className="rounded-md border border-light-outline-variant bg-light-surface-container-low px-3 py-2 text-sm"
          />
        </label>
        <button
          type="submit"
          className="px-5 py-2.5 rounded-full bg-light-primary text-light-on-primary font-label text-sm font-semibold"
        >
          Create API key
        </button>
      </form>

      <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
        {items.map((i) => (
          <div
            key={i.id}
            className="rounded-xl bg-light-surface-container-lowest border border-light-outline-variant p-5 flex items-center justify-between"
          >
            <div>
              <div className="font-headline font-semibold">{i.provider}</div>
              <div className="font-mono text-xs text-light-on-surface-variant mt-1">{i.api_key_prefix}••••••••</div>
              {i.webhook_url && <div className="text-xs text-light-on-surface-variant mt-1">{i.webhook_url}</div>}
            </div>
            <span className="px-2.5 py-0.5 rounded-full bg-success-container text-on-success-container text-xs font-label">
              {i.status}
            </span>
          </div>
        ))}
      </div>
    </BrandShell>
  );
}
