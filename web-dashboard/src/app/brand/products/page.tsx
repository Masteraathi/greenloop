"use client";

import Link from "next/link";
import QRCode from "qrcode";
import React, { useState } from "react";
import { AdminShell } from "@/components/AdminShell";
import { useGreenLoop } from "@/lib/greenloop-context";

export default function BrandProductCataloguePage() {
  const { products, addProduct } = useGreenLoop();
  const [showAdd, setShowAdd] = useState(false);
  const [qrModal, setQrModal] = useState<{ name: string; sku: string; dataUrl: string } | null>(null);
  const [form, setForm] = useState({
    name: "",
    sku: "",
    category: "Appliances",
    primary_materials: "",
    embodied_co2e_kg: 120,
    description: "",
  });

  const handleOpenQr = async (name: string, sku: string) => {
    const dataUrl = await QRCode.toDataURL(`greenloop://product/${sku}`, {
      width: 240,
      margin: 2,
      color: { dark: "#293711", light: "#FBF9F3" },
    });
    setQrModal({ name, sku, dataUrl });
  };

  const handleCreate = async (e: React.FormEvent) => {
    e.preventDefault();
    await addProduct({
      name: form.name,
      sku: form.sku,
      category: form.category,
      primary_materials: form.primary_materials || "Recycled Aluminium & ABS",
      embodied_co2e_kg: Number(form.embodied_co2e_kg),
      description: form.description || "Modular product registered with GreenLoop QR.",
    });
    setShowAdd(false);
    setForm({ name: "", sku: "", category: "Appliances", primary_materials: "", embodied_co2e_kg: 120, description: "" });
  };

  return (
    <AdminShell
      portal="brand"
      title="Product catalogue"
      subtitle="Manage SKUs, repair guides, and QR / NFC tags"
      headerAction={
        <div className="flex items-center gap-2">
          <Link
            href="/brand/guides"
            className="px-4 py-2 rounded-full border border-light-outline-variant bg-light-surface-container-lowest font-label text-[13px] font-semibold hover:bg-light-surface-container"
          >
            Error &amp; disposal guides
          </Link>
          <button
            type="button"
            onClick={() => products[0] && handleOpenQr(products[0].name, products[0].sku)}
            className="px-4 py-2 rounded-full border border-light-outline-variant bg-light-surface-container-lowest font-label text-[13px] font-semibold hover:bg-light-surface-container"
          >
            Generate QR codes
          </button>
          <button
            type="button"
            onClick={() => setShowAdd(true)}
            className="px-4 py-2 rounded-full bg-light-primary text-light-on-primary font-label text-[13px] font-semibold hover:bg-light-primary-container"
          >
            + Add product
          </button>
        </div>
      }
    >
      <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-4">
        {products.map((prod) => (
          <article key={prod.id} className="rounded-2xl bg-light-surface-container-lowest border border-light-outline-variant p-5 flex flex-col justify-between gap-4">
            <div className="flex flex-col gap-2">
              <div className="flex items-center justify-between">
                <span className="px-2.5 py-0.5 rounded-full bg-light-surface-container text-light-on-surface-variant font-label text-[12px] font-medium">
                  {prod.category}
                </span>
                <span className="font-mono text-[12px] text-light-on-surface-variant">{prod.sku}</span>
              </div>
              <h2 className="font-headline text-[18px] font-semibold text-light-on-surface">{prod.name}</h2>
              <p className="font-body text-[13px] text-light-on-surface-variant">{prod.description}</p>
            </div>

            <div className="flex flex-col gap-3 pt-2 border-t border-light-outline-variant">
              <div className="flex justify-between font-mono text-[12px] text-light-on-surface-variant">
                <span>{prod.embodied_co2e_kg} kg embodied CO2e</span>
                <span>{prod.qr_scan_count} QR scans</span>
              </div>
              <div className="flex gap-2">
                <button
                  type="button"
                  onClick={() => handleOpenQr(prod.name, prod.sku)}
                  className="flex-1 py-2 rounded-full bg-light-surface-container hover:bg-light-surface-container-high font-label text-[13px] font-semibold text-light-primary flex items-center justify-center gap-1.5"
                >
                  <span className="material-symbols-outlined text-[18px]">qr_code_2</span>
                  QR label
                </button>
                <Link
                  href="/brand/guides"
                  className="py-2 px-3.5 rounded-full border border-light-outline-variant hover:bg-light-surface-container font-label text-[13px] font-semibold text-light-on-surface flex items-center justify-center gap-1"
                >
                  <span className="material-symbols-outlined text-[16px]">build_circle</span>
                  Guides
                </Link>
              </div>
            </div>
          </article>
        ))}
      </div>

      {showAdd && (
        <div className="fixed inset-0 bg-black/40 flex items-center justify-center p-4 z-50">
          <form onSubmit={handleCreate} className="bg-light-surface-container-lowest rounded-2xl p-6 max-w-md w-full border border-light-outline-variant flex flex-col gap-4">
            <h3 className="font-headline text-[18px] font-semibold">Add product SKU</h3>
            <input required placeholder="Product name (e.g. Induction Hob H4)" value={form.name} onChange={(e) => setForm({ ...form, name: e.target.value })} className="rounded-xl bg-light-surface-container-low border border-light-outline-variant px-3.5 py-2 text-[14px]" />
            <input required placeholder="SKU / QR code (e.g. GL-IH-H4)" value={form.sku} onChange={(e) => setForm({ ...form, sku: e.target.value.toUpperCase() })} className="rounded-xl bg-light-surface-container-low border border-light-outline-variant px-3.5 py-2 text-[14px] font-mono" />
            <div className="grid grid-cols-2 gap-3">
              <input placeholder="Category" value={form.category} onChange={(e) => setForm({ ...form, category: e.target.value })} className="rounded-xl bg-light-surface-container-low border border-light-outline-variant px-3.5 py-2 text-[14px]" />
              <input type="number" min={1} placeholder="Embodied CO2e (kg)" value={form.embodied_co2e_kg} onChange={(e) => setForm({ ...form, embodied_co2e_kg: Number(e.target.value) })} className="rounded-xl bg-light-surface-container-low border border-light-outline-variant px-3.5 py-2 text-[14px]" />
            </div>
            <input placeholder="Primary materials" value={form.primary_materials} onChange={(e) => setForm({ ...form, primary_materials: e.target.value })} className="rounded-xl bg-light-surface-container-low border border-light-outline-variant px-3.5 py-2 text-[14px]" />
            <textarea rows={2} placeholder="Repair & lifecycle description" value={form.description} onChange={(e) => setForm({ ...form, description: e.target.value })} className="rounded-xl bg-light-surface-container-low border border-light-outline-variant px-3.5 py-2 text-[14px]" />
            <div className="flex justify-end gap-2">
              <button type="button" onClick={() => setShowAdd(false)} className="px-4 py-2 rounded-full border border-light-outline-variant text-[13px] font-semibold">Cancel</button>
              <button type="submit" className="px-4 py-2 rounded-full bg-light-primary text-light-on-primary text-[13px] font-semibold">Create SKU</button>
            </div>
          </form>
        </div>
      )}

      {qrModal && (
        <div className="fixed inset-0 bg-black/40 flex items-center justify-center p-4 z-50">
          <div className="bg-light-surface-container-lowest rounded-2xl p-6 max-w-sm w-full border border-light-outline-variant flex flex-col items-center gap-4 text-center">
            <h3 className="font-headline text-[18px] font-semibold">{qrModal.name}</h3>
            <img src={qrModal.dataUrl} alt={`QR code for ${qrModal.sku}`} className="w-52 h-52 rounded-xl border border-light-outline-variant" />
            <span className="font-mono text-[13px] px-3 py-1 rounded-full bg-light-surface-container">{qrModal.sku}</span>
            <div className="flex gap-2 w-full">
              <a download={`${qrModal.sku}.png`} href={qrModal.dataUrl} className="flex-1 py-2.5 rounded-full bg-light-primary text-light-on-primary font-label text-[13px] font-semibold">
                Download PNG
              </a>
              <button type="button" onClick={() => setQrModal(null)} className="px-4 py-2.5 rounded-full border border-light-outline-variant font-label text-[13px] font-semibold">
                Close
              </button>
            </div>
          </div>
        </div>
      )}
    </AdminShell>
  );
}
