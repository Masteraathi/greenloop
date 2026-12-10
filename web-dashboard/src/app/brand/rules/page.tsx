'use client';

import { useEffect, useState } from 'react';
import { BrandShell } from '@/components/BrandShell';
import { apiFetch } from '@/lib/api';

export default function BrandRulesPage() {
  const [rules, setRules] = useState<Record<string, Record<string, unknown>>>({
    repair: { require_photo: true, allow_self_report: true },
    return_recycle: { require_photo: true, require_dropoff_receipt: true },
    cold_wash: { require_photo: false, max_daily: 2 },
    slow_delivery: { require_photo: false },
  });
  const [saved, setSaved] = useState(false);

  useEffect(() => {
    apiFetch<{ verification_rules: Record<string, Record<string, unknown>> }>('/brand/settings')
      .then((res) => {
        if (res.verification_rules && Object.keys(res.verification_rules).length > 0) {
          setRules(res.verification_rules);
        }
      })
      .catch(() => {});
  }, []);

  async function save() {
    setSaved(false);
    await apiFetch('/brand/verification-rules', {
      method: 'PUT',
      body: JSON.stringify({ settings: rules }),
    });
    setSaved(true);
  }

  return (
    <BrandShell title="Verification rules" subtitle="Configure proof requirements per circular action">
      {saved && (
        <div className="rounded-xl bg-success-container text-on-success-container px-4 py-3 text-sm font-label">
          Saved verification rules.
        </div>
      )}
      <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
        {Object.entries(rules).map(([action, cfg]) => (
          <section
            key={action}
            className="rounded-xl bg-light-surface-container-lowest border border-light-outline-variant p-5 flex flex-col gap-3"
          >
            <h2 className="font-headline text-lg font-semibold capitalize">{action.replace('_', ' / ')}</h2>
            <label className="flex items-center justify-between text-sm">
              <span>Require photo / video proof for Tier 2</span>
              <input
                type="checkbox"
                checked={Boolean(cfg.require_photo)}
                onChange={(e) =>
                  setRules((prev) => ({
                    ...prev,
                    [action]: { ...prev[action], require_photo: e.target.checked },
                  }))
                }
                className="rounded text-light-primary"
              />
            </label>
          </section>
        ))}
      </div>
      <div>
        <button
          type="button"
          onClick={save}
          className="px-6 py-2.5 rounded-full bg-light-primary text-light-on-primary font-label text-sm font-semibold"
        >
          Save rules
        </button>
      </div>
    </BrandShell>
  );
}
