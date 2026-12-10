'use client';

import { useCallback, useEffect, useState } from 'react';
import { BrandShell } from '@/components/BrandShell';
import { apiFetch } from '@/lib/api';

interface TeamMember {
  id: string;
  email: string;
  full_name: string;
  role: string;
}

export default function BrandTeamPage() {
  const [members, setMembers] = useState<TeamMember[]>([]);
  const [email, setEmail] = useState('');
  const [fullName, setFullName] = useState('');
  const [role, setRole] = useState('brand_viewer');
  const [msg, setMsg] = useState<string | null>(null);

  const load = useCallback(async () => {
    const res = await apiFetch<{ items: TeamMember[] }>('/brand/team');
    setMembers(res.items);
  }, []);

  useEffect(() => {
    load().catch(() => {});
  }, [load]);

  async function invite(e: React.FormEvent) {
    e.preventDefault();
    setMsg(null);
    await apiFetch('/brand/team', {
      method: 'POST',
      body: JSON.stringify({ email, full_name: fullName, role }),
    });
    setEmail('');
    setFullName('');
    setMsg('Staff member added.');
    await load();
  }

  return (
    <BrandShell title="Login & team management" subtitle="Staff roles: viewer, editor, and admin">
      {msg && (
        <div className="rounded-xl bg-success-container text-on-success-container px-4 py-3 text-sm font-label">
          {msg}
        </div>
      )}
      <form
        onSubmit={invite}
        className="rounded-xl bg-light-surface-container-lowest border border-light-outline-variant p-5 flex flex-wrap gap-3 items-end"
      >
        <label className="flex-1 min-w-[200px] flex flex-col gap-1">
          <span className="text-xs font-label font-semibold">Staff email</span>
          <input
            type="email"
            required
            value={email}
            onChange={(e) => setEmail(e.target.value)}
            placeholder="analyst@ecohome.io"
            className="rounded-md border border-light-outline-variant bg-light-surface-container-low px-3 py-2 text-sm"
          />
        </label>
        <label className="flex-1 min-w-[180px] flex flex-col gap-1">
          <span className="text-xs font-label font-semibold">Name</span>
          <input
            required
            value={fullName}
            onChange={(e) => setFullName(e.target.value)}
            placeholder="Sonia"
            className="rounded-md border border-light-outline-variant bg-light-surface-container-low px-3 py-2 text-sm"
          />
        </label>
        <label className="flex flex-col gap-1">
          <span className="text-xs font-label font-semibold">Role</span>
          <select
            value={role}
            onChange={(e) => setRole(e.target.value)}
            className="rounded-md border border-light-outline-variant bg-light-surface-container-low px-3 py-2 text-sm"
          >
            <option value="brand_viewer">Viewer</option>
            <option value="brand_editor">Editor</option>
            <option value="brand_admin">Admin</option>
          </select>
        </label>
        <button
          type="submit"
          className="px-5 py-2.5 rounded-full bg-light-primary text-light-on-primary font-label text-sm font-semibold"
        >
          Add staff
        </button>
      </form>

      <section className="rounded-xl bg-light-surface-container-lowest border border-light-outline-variant divide-y divide-light-outline-variant">
        {members.map((m) => (
          <div key={m.id} className="p-4 flex items-center justify-between">
            <div>
              <div className="font-title font-semibold">{m.full_name || m.email}</div>
              <div className="text-xs text-light-on-surface-variant">{m.email}</div>
            </div>
            <span className="px-3 py-1 rounded-full bg-light-surface-container font-mono text-xs">{m.role}</span>
          </div>
        ))}
      </section>
    </BrandShell>
  );
}
