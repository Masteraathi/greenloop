"use client";

import React, { useState } from "react";
import { AdminShell } from "@/components/AdminShell";
import { useGreenLoop } from "@/lib/greenloop-context";

export default function BrandIntegrationsPage() {
  const { integrations, apiKeys, toggleIntegration, generateApiKey } = useGreenLoop();
  const [newKeyValue, setNewKeyValue] = useState<string | null>(null);

  const handleCreateKey = async () => {
    const raw = await generateApiKey("Production API key");
    setNewKeyValue(raw);
  };

  return (
    <AdminShell
      portal="brand"
      title="Integrations & API keys"
      subtitle="Connect Shopify, ERP, or CRM webhooks"
      headerAction={
        <button
          type="button"
          onClick={handleCreateKey}
          className="px-4 py-2 rounded-full bg-light-primary text-light-on-primary font-label text-[13px] font-semibold hover:bg-light-primary-container"
        >
          + Generate API key
        </button>
      }
    >
      {newKeyValue && (
        <div className="rounded-xl bg-success-container text-on-success-container p-4 flex items-center justify-between gap-4">
          <div>
            <p className="font-label text-[13px] font-semibold">New API key created (copy now — shown once)</p>
            <p className="font-mono text-[14px] mt-0.5">{newKeyValue}</p>
          </div>
          <button type="button" onClick={() => setNewKeyValue(null)} className="font-label text-[13px] underline">
            Dismiss
          </button>
        </div>
      )}

      <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
        {integrations.map((item) => (
          <article key={item.id} className="rounded-2xl bg-light-surface-container-lowest border border-light-outline-variant p-5 flex flex-col justify-between gap-4">
            <div>
              <div className="flex items-center justify-between">
                <h2 className="font-headline text-[18px] font-semibold">{item.label}</h2>
                <span
                  className={`px-2.5 py-0.5 rounded-full font-label text-[12px] font-semibold ${
                    item.status === "connected"
                      ? "bg-success-container text-on-success-container"
                      : "bg-light-surface-container text-light-on-surface-variant"
                  }`}
                >
                  {item.status === "connected" ? "Connected" : "Available"}
                </span>
              </div>
              <p className="font-body text-[14px] text-light-on-surface-variant mt-2">{item.config_summary}</p>
            </div>
            <button
              type="button"
              onClick={() => toggleIntegration(item.id)}
              className="w-fit px-4 py-2 rounded-full border border-light-outline-variant font-label text-[13px] font-semibold hover:bg-light-surface-container"
            >
              {item.status === "connected" ? "Disconnect" : "Connect"}
            </button>
          </article>
        ))}
      </div>

      <section className="rounded-2xl bg-light-surface-container-lowest border border-light-outline-variant p-6 flex flex-col gap-3">
        <h2 className="font-headline text-[18px] font-semibold">API Keys</h2>
        <div className="divide-y divide-light-outline-variant border border-light-outline-variant rounded-xl overflow-hidden">
          {apiKeys.map((k) => (
            <div key={k.id} className="p-4 flex items-center justify-between">
              <div>
                <p className="font-title font-semibold text-[15px]">{k.label}</p>
                <p className="font-mono text-[13px] text-light-on-surface-variant">{k.key_prefix}</p>
              </div>
              <button
                type="button"
                onClick={handleCreateKey}
                className="px-3.5 py-1.5 rounded-full border border-light-outline-variant font-label text-[12px] font-semibold hover:bg-light-surface-container"
              >
                Rotate key
              </button>
            </div>
          ))}
        </div>
      </section>
    </AdminShell>
  );
}
