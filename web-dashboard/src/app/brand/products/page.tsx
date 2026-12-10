'use client';

import { useCallback, useEffect, useState } from 'react';
import { BrandShell } from '@/components/BrandShell';
import { apiFetch } from '@/lib/api';

interface ProductItem {
  id: string;
  qr_code: string;
  name: string;
  category: string;
  material_info: string;
  embodied_co2e: number;
  qr_svg_data_url: string;
}

export default function BrandProductsPage() {
  const [items, setItems] = useState<ProductItem[]>([]);
  const [qrCode, setQrCode] = useState('');
  const [name, setName] = useState('');
  const [category, setCategory] = useState('Appliances');
  const [embodied, setEmbodied] = useState('22.0');
  const [materialInfo, setMaterialInfo] = useState('');
  const [error, setError] = useState<string | null>(null);

  const load = useCallback(async () => {
    const res = await apiFetch<{ items: ProductItem[] }>('/brand/products');
    setItems(res.items);
  }, []);

  useEffect(() => {
    load().catch((e) => setError(e instanceof Error ? e.message : 'Failed to load products'));
  }, [load]);

  async function addProduct(e: React.FormEvent) {
    e.preventDefault();
    setError(null);
    try {
      await apiFetch('/brand/products', {
        method: 'POST',
        body: JSON.stringify({
          qr_code: qrCode,
          name,
          category,
          material_info: materialInfo,
          embodied_co2e: parseFloat(embodied) || 18.5,
        }),
      });
      setQrCode('');
      setName('');
      setMaterialInfo('');
      await load();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to create product');
    }
  }

  return (
    <BrandShell title="Product catalogue" subtitle="Register products and download printable GreenLoop QR labels">
      {error && (
        <div className="rounded-xl bg-light-error-container text-light-on-error-container p-4 text-sm">{error}</div>
      )}

      <form
        onSubmit={addProduct}
        className="rounded-xl bg-light-surface-container-lowest border border-light-outline-variant p-6 grid grid-cols-1 md:grid-cols-5 gap-3 items-end"
      >
        <label className="flex flex-col gap-1">
          <span className="text-xs font-label font-semibold">QR Code</span>
          <input
            required
            placeholder="GL-DR-900"
            value={qrCode}
            onChange={(e) => setQrCode(e.target.value)}
            className="rounded-md border border-light-outline-variant bg-light-surface-container-low px-3 py-2 font-mono text-sm"
          />
        </label>
        <label className="flex flex-col gap-1 md:col-span-2">
          <span className="text-xs font-label font-semibold">Product Name</span>
          <input
            required
            placeholder="Heat Pump Dryer D900"
            value={name}
            onChange={(e) => setName(e.target.value)}
            className="rounded-md border border-light-outline-variant bg-light-surface-container-low px-3 py-2 text-sm"
          />
        </label>
        <label className="flex flex-col gap-1">
          <span className="text-xs font-label font-semibold">Embodied CO2e (kg)</span>
          <input
            type="number"
            step="0.1"
            value={embodied}
            onChange={(e) => setEmbodied(e.target.value)}
            className="rounded-md border border-light-outline-variant bg-light-surface-container-low px-3 py-2 font-mono text-sm"
          />
        </label>
        <button
          type="submit"
          className="px-4 py-2.5 rounded-full bg-light-primary text-light-on-primary font-label text-sm font-semibold"
        >
          Add product + QR
        </button>
        <label className="flex flex-col gap-1">
          <span className="text-xs font-label font-semibold">Category</span>
          <input
            value={category}
            onChange={(e) => setCategory(e.target.value)}
            className="rounded-md border border-light-outline-variant bg-light-surface-container-low px-3 py-2 text-sm"
          />
        </label>
        <label className="flex flex-col gap-1 md:col-span-4">
          <span className="text-xs font-label font-semibold">Material & repairability info</span>
          <input
            placeholder="Recycled aluminum chassis, modular pump"
            value={materialInfo}
            onChange={(e) => setMaterialInfo(e.target.value)}
            className="rounded-md border border-light-outline-variant bg-light-surface-container-low px-3 py-2 text-sm"
          />
        </label>
      </form>

      <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
        {items.map((p) => (
          <article
            key={p.id}
            className="rounded-xl bg-light-surface-container-lowest border border-light-outline-variant p-5 flex items-center justify-between gap-4"
          >
            <div className="flex flex-col gap-1">
              <span className="font-mono text-xs px-2.5 py-0.5 w-fit rounded-full bg-light-surface-container">
                {p.qr_code}
              </span>
              <h2 className="font-headline text-lg font-semibold">{p.name}</h2>
              <p className="text-xs text-light-on-surface-variant">
                {p.category} • Embodied {p.embodied_co2e} kg CO2e
              </p>
              <p className="text-xs text-light-on-surface-variant">{p.material_info}</p>
            </div>
            <div className="flex flex-col items-center gap-2 shrink-0">
              <img
                src={p.qr_svg_data_url}
                alt={`QR for ${p.qr_code}`}
                className="w-24 h-24 rounded-md border border-light-outline-variant bg-white p-1"
              />
              <a
                href={p.qr_svg_data_url}
                download={`${p.qr_code}.svg`}
                className="text-xs font-label text-light-primary underline"
              >
                Download QR SVG
              </a>
            </div>
          </article>
        ))}
      </div>
    </BrandShell>
  );
}
