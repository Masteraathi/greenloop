"use client";

import React, { useState } from "react";
import { AdminShell } from "@/components/AdminShell";
import { useGreenLoop } from "@/lib/greenloop-context";
import { BrandRole } from "@/lib/types";

export default function BrandTeamPage() {
  const { members, inviteMember, actor } = useGreenLoop();
  const [showInvite, setShowInvite] = useState(false);
  const [form, setForm] = useState({ email: "", display_name: "", department: "Sustainability", role: "editor" as BrandRole });

  const handleInvite = async (e: React.FormEvent) => {
    e.preventDefault();
    await inviteMember(form);
    setShowInvite(false);
    setForm({ email: "", display_name: "", department: "Sustainability", role: "editor" });
  };

  return (
    <AdminShell
      portal="brand"
      title="Login & team management"
      subtitle={`${actor?.brandName || "Organization"} • Role-based access`}
      headerAction={
        <button
          type="button"
          onClick={() => setShowInvite(true)}
          className="px-4 py-2 rounded-full bg-light-primary text-light-on-primary font-label text-[13px] font-semibold hover:bg-light-primary-container"
        >
          + Invite staff
        </button>
      }
    >
      <section className="rounded-2xl bg-light-surface-container-lowest border border-light-outline-variant p-6 flex flex-col gap-4">
        <div>
          <h2 className="font-headline text-[18px] font-semibold">Team members</h2>
          <p className="text-[13px] text-light-on-surface-variant">Assign viewer, editor, or admin permissions. Staff accounts never access consumer PII.</p>
        </div>

        <div className="divide-y divide-light-outline-variant border border-light-outline-variant rounded-xl overflow-hidden">
          {members.map((m) => (
            <div key={m.id} className="p-4 flex items-center justify-between bg-light-surface-container-lowest">
              <div>
                <p className="font-title text-[15px] font-semibold text-light-on-surface">{m.display_name}</p>
                <p className="font-label text-[12px] text-light-on-surface-variant">{m.email} • {m.department}</p>
              </div>
              <span className="px-3 py-1 rounded-full bg-light-surface-container font-label text-[12px] font-semibold uppercase text-light-on-surface">
                {m.role}
              </span>
            </div>
          ))}
        </div>
      </section>

      {showInvite && (
        <div className="fixed inset-0 bg-black/40 flex items-center justify-center p-4 z-50">
          <form onSubmit={handleInvite} className="bg-light-surface-container-lowest rounded-2xl p-6 max-w-md w-full border border-light-outline-variant flex flex-col gap-4">
            <h3 className="font-headline text-[18px] font-semibold">Invite brand staff</h3>
            <input required placeholder="Full name" value={form.display_name} onChange={(e) => setForm({ ...form, display_name: e.target.value })} className="rounded-xl bg-light-surface-container-low border border-light-outline-variant px-3.5 py-2 text-[14px]" />
            <input required type="email" placeholder="Company email" value={form.email} onChange={(e) => setForm({ ...form, email: e.target.value })} className="rounded-xl bg-light-surface-container-low border border-light-outline-variant px-3.5 py-2 text-[14px]" />
            <div className="grid grid-cols-2 gap-3">
              <input placeholder="Department" value={form.department} onChange={(e) => setForm({ ...form, department: e.target.value })} className="rounded-xl bg-light-surface-container-low border border-light-outline-variant px-3.5 py-2 text-[14px]" />
              <select value={form.role} onChange={(e) => setForm({ ...form, role: e.target.value as BrandRole })} className="rounded-xl bg-light-surface-container-low border border-light-outline-variant px-3.5 py-2 text-[14px]">
                <option value="viewer">Viewer</option>
                <option value="editor">Editor</option>
                <option value="admin">Admin</option>
              </select>
            </div>
            <div className="flex justify-end gap-2">
              <button type="button" onClick={() => setShowInvite(false)} className="px-4 py-2 rounded-full border border-light-outline-variant text-[13px] font-semibold">Cancel</button>
              <button type="submit" className="px-4 py-2 rounded-full bg-light-primary text-light-on-primary text-[13px] font-semibold">Send invite</button>
            </div>
          </form>
        </div>
      )}
    </AdminShell>
  );
}
