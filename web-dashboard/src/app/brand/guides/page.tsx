"use client";

import React, { useMemo, useState } from "react";
import { AdminShell } from "@/components/AdminShell";
import { useGreenLoop } from "@/lib/greenloop-context";
import { CareGuide, CareRecommendedAction, CareSeverity, CareStep } from "@/lib/types";

interface GuideDraft {
  id?: string;
  product_id: string;
  error_code: string;
  issue_title: string;
  appliance_category: string;
  severity: CareSeverity;
  recommended_action: CareRecommendedAction;
  symptoms: string;
  safety_warning: string;
  ai_keywords_text: string;
  is_active: boolean;
  repair_steps: CareStep[];
  disposal_steps: CareStep[];
}

function emptyDraft(defaultProductId: string, defaultCategory: string): GuideDraft {
  return {
    product_id: defaultProductId,
    error_code: "",
    issue_title: "",
    appliance_category: defaultCategory || "Appliances",
    severity: "moderate",
    recommended_action: "repair",
    symptoms: "",
    safety_warning: "Unplug appliance from mains power and allow components to cool before inspection.",
    ai_keywords_text: "",
    is_active: true,
    repair_steps: [{ step: 1, title: "", detail: "" }],
    disposal_steps: [{ step: 1, title: "", detail: "" }],
  };
}

export default function BrandCareGuidesPage() {
  const { actor, products, careGuides, saveCareGuide, deleteCareGuide } = useGreenLoop();
  const [selectedProductFilter, setSelectedProductFilter] = useState<string>("all");
  const [searchTerm, setSearchTerm] = useState("");
  const [draft, setDraft] = useState<GuideDraft | null>(null);
  const [saving, setSaving] = useState(false);
  const [feedback, setFeedback] = useState<string | null>(null);

  const brandProducts = useMemo(
    () => (actor?.brandId ? products.filter((p) => p.brand_id === actor.brandId) : products),
    [products, actor?.brandId]
  );

  const brandGuides = useMemo(() => {
    const owned = actor?.brandId ? careGuides.filter((g) => g.brand_id === actor.brandId) : careGuides;
    return owned.filter((g) => {
      if (selectedProductFilter !== "all" && g.product_id !== selectedProductFilter) return false;
      if (searchTerm.trim()) {
        const q = searchTerm.toLowerCase();
        const hay = `${g.error_code} ${g.issue_title} ${g.symptoms} ${g.ai_keywords.join(" ")}`.toLowerCase();
        if (!hay.includes(q)) return false;
      }
      return true;
    });
  }, [careGuides, actor?.brandId, selectedProductFilter, searchTerm]);

  const productNameFor = (productId: string | null) => {
    if (!productId) return "All brand appliances";
    return products.find((p) => p.id === productId)?.name || "Registered product";
  };

  const openCreateModal = () => {
    const firstProd = brandProducts[0];
    setFeedback(null);
    setDraft(emptyDraft(firstProd?.id || "", firstProd?.category || "Appliances"));
  };

  const openEditModal = (guide: CareGuide) => {
    setFeedback(null);
    setDraft({
      id: guide.id,
      product_id: guide.product_id || "",
      error_code: guide.error_code,
      issue_title: guide.issue_title,
      appliance_category: guide.appliance_category,
      severity: guide.severity,
      recommended_action: guide.recommended_action,
      symptoms: guide.symptoms,
      safety_warning: guide.safety_warning,
      ai_keywords_text: (guide.ai_keywords || []).join(", "),
      is_active: guide.is_active,
      repair_steps: guide.repair_steps?.length ? guide.repair_steps.map((s) => ({ ...s })) : [{ step: 1, title: "", detail: "" }],
      disposal_steps: guide.disposal_steps?.length ? guide.disposal_steps.map((s) => ({ ...s })) : [{ step: 1, title: "", detail: "" }],
    });
  };

  const updateStepList = (
    listKey: "repair_steps" | "disposal_steps",
    idx: number,
    field: "title" | "detail",
    value: string
  ) => {
    if (!draft) return;
    const next = draft[listKey].map((item, i) => (i === idx ? { ...item, [field]: value } : item));
    setDraft({ ...draft, [listKey]: next });
  };

  const addStepRow = (listKey: "repair_steps" | "disposal_steps") => {
    if (!draft) return;
    setDraft({
      ...draft,
      [listKey]: [...draft[listKey], { step: draft[listKey].length + 1, title: "", detail: "" }],
    });
  };

  const removeStepRow = (listKey: "repair_steps" | "disposal_steps", idx: number) => {
    if (!draft || draft[listKey].length <= 1) return;
    setDraft({
      ...draft,
      [listKey]: draft[listKey].filter((_, i) => i !== idx).map((s, i) => ({ ...s, step: i + 1 })),
    });
  };

  const handleSave = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!draft) return;
    setSaving(true);
    setFeedback(null);
    try {
      await saveCareGuide({
        id: draft.id,
        product_id: draft.product_id || null,
        error_code: draft.error_code,
        issue_title: draft.issue_title,
        appliance_category: draft.appliance_category,
        severity: draft.severity,
        recommended_action: draft.recommended_action,
        symptoms: draft.symptoms,
        safety_warning: draft.safety_warning,
        repair_steps: draft.repair_steps,
        disposal_steps: draft.disposal_steps,
        ai_keywords: draft.ai_keywords_text
          .split(",")
          .map((k) => k.trim().toLowerCase())
          .filter(Boolean),
        is_active: draft.is_active,
      });
      setDraft(null);
      setFeedback("Saved! Changes sync live to the Consumer AI Repair & Disposal Assistant.");
    } catch (err) {
      setFeedback((err as Error).message);
    } finally {
      setSaving(false);
    }
  };

  return (
    <AdminShell
      portal="brand"
      title="Repair & proper disposal guides"
      subtitle="Add appliance error types, step-by-step error recovery, and safe WEEE e-waste disposal instructions for AI consumer diagnosis"
      headerAction={
        <button
          type="button"
          onClick={openCreateModal}
          className="px-4 py-2 rounded-full bg-light-primary text-light-on-primary font-label text-[13px] font-semibold hover:bg-light-primary-container"
        >
          + Add error type &amp; steps
        </button>
      }
    >
      {feedback && (
        <div className="rounded-xl bg-success-container text-on-success-container px-4 py-3 text-[13px] font-medium">
          {feedback}
        </div>
      )}

      <div className="flex flex-wrap items-center gap-3">
        <select
          aria-label="Filter by product"
          value={selectedProductFilter}
          onChange={(e) => setSelectedProductFilter(e.target.value)}
          className="rounded-xl bg-light-surface-container-lowest border border-light-outline-variant px-3.5 py-2 text-[14px]"
        >
          <option value="all">All brand products ({brandGuides.length})</option>
          {brandProducts.map((p) => (
            <option key={p.id} value={p.id}>
              {p.name} ({p.sku})
            </option>
          ))}
        </select>

        <input
          type="search"
          placeholder="Search error code, symptom, or keyword..."
          value={searchTerm}
          onChange={(e) => setSearchTerm(e.target.value)}
          className="flex-1 min-w-[240px] rounded-xl bg-light-surface-container-lowest border border-light-outline-variant px-3.5 py-2 text-[14px]"
        />
      </div>

      {brandGuides.length === 0 ? (
        <div className="rounded-2xl bg-light-surface-container-lowest border border-light-outline-variant p-8 text-center flex flex-col items-center gap-3">
          <span className="material-symbols-outlined text-[36px] text-light-primary">build_circle</span>
          <h2 className="font-headline text-[18px] font-semibold">No repair &amp; disposal guides match this filter</h2>
          <p className="font-body text-[14px] text-light-on-surface-variant max-w-md">
            Add fault codes, diagnostic symptoms, recovery steps, and e-waste disposal instructions so the Consumer AI Assistant gives instant guidance.
          </p>
        </div>
      ) : (
        <div className="grid grid-cols-1 lg:grid-cols-2 gap-5">
          {brandGuides.map((g) => (
            <article
              key={g.id}
              className="rounded-2xl bg-light-surface-container-lowest border border-light-outline-variant p-5 flex flex-col gap-4"
            >
              <div className="flex flex-wrap items-start justify-between gap-2">
                <div className="flex flex-col gap-1">
                  <div className="flex flex-wrap items-center gap-2">
                    <span className="px-2.5 py-0.5 rounded-full bg-light-surface-container font-mono text-[12px] font-semibold text-light-on-surface">
                      {g.error_code}
                    </span>
                    <span
                      className={`px-2.5 py-0.5 rounded-full font-label text-[11px] font-semibold ${
                        g.severity === "critical_dispose"
                          ? "bg-light-error-container text-light-on-error-container"
                          : g.severity === "moderate"
                          ? "bg-amber-100 text-amber-900"
                          : "bg-success-container text-on-success-container"
                      }`}
                    >
                      {g.severity === "critical_dispose"
                        ? "Hazard • Proper Dispose"
                        : g.severity === "moderate"
                        ? "Moderate Fault"
                        : "DIY Low"}
                    </span>
                    <span className="px-2.5 py-0.5 rounded-full bg-light-surface-container-low border border-light-outline-variant font-label text-[11px] text-light-on-surface-variant">
                      {productNameFor(g.product_id)}
                    </span>
                  </div>
                  <h2 className="font-headline text-[18px] font-semibold text-light-on-surface mt-1">{g.issue_title}</h2>
                </div>

                <div className="flex items-center gap-1.5">
                  <button
                    type="button"
                    onClick={() => openEditModal(g)}
                    className="px-3 py-1.5 rounded-full border border-light-outline-variant hover:bg-light-surface-container font-label text-[12px] font-semibold"
                  >
                    Edit
                  </button>
                  <button
                    type="button"
                    onClick={() => void deleteCareGuide(g.id)}
                    className="px-3 py-1.5 rounded-full border border-light-outline-variant hover:bg-light-error-container text-light-error font-label text-[12px] font-semibold"
                  >
                    Delete
                  </button>
                </div>
              </div>

              <p className="font-body text-[13px] text-light-on-surface-variant">{g.symptoms}</p>

              {g.safety_warning && (
                <div className="rounded-xl bg-light-error-container/50 border border-light-outline-variant px-3.5 py-2.5 text-[12px] text-light-on-surface">
                  <strong className="font-semibold">Safety warning:</strong> {g.safety_warning}
                </div>
              )}

              <div className="grid grid-cols-1 md:grid-cols-2 gap-3 pt-1 border-t border-light-outline-variant">
                <div>
                  <h3 className="font-label text-[12px] font-semibold text-light-primary mb-1.5">
                    Repair / Error Recovery ({g.repair_steps?.length || 0} steps)
                  </h3>
                  <ol className="flex flex-col gap-1.5 text-[12px] text-light-on-surface-variant list-decimal pl-4">
                    {(g.repair_steps || []).map((s) => (
                      <li key={s.step}>
                        <span className="font-semibold text-light-on-surface">{s.title}:</span> {s.detail}
                      </li>
                    ))}
                  </ol>
                </div>

                <div>
                  <h3 className="font-label text-[12px] font-semibold text-light-secondary mb-1.5">
                    Proper Disposal / E-Waste ({g.disposal_steps?.length || 0} steps)
                  </h3>
                  <ol className="flex flex-col gap-1.5 text-[12px] text-light-on-surface-variant list-decimal pl-4">
                    {(g.disposal_steps || []).map((s) => (
                      <li key={s.step}>
                        <span className="font-semibold text-light-on-surface">{s.title}:</span> {s.detail}
                      </li>
                    ))}
                  </ol>
                </div>
              </div>

              {g.ai_keywords?.length > 0 && (
                <div className="flex flex-wrap gap-1.5 pt-2 border-t border-light-outline-variant">
                  <span className="font-label text-[11px] text-light-on-surface-variant mr-1">AI match keywords:</span>
                  {g.ai_keywords.map((kw) => (
                    <span key={kw} className="px-2 py-0.5 rounded-full bg-light-surface-container font-mono text-[11px]">
                      {kw}
                    </span>
                  ))}
                </div>
              )}
            </article>
          ))}
        </div>
      )}

      {draft && (
        <div className="fixed inset-0 bg-black/45 flex items-center justify-center p-4 z-50 overflow-y-auto">
          <form
            onSubmit={handleSave}
            className="bg-light-surface-container-lowest rounded-2xl p-6 max-w-2xl w-full border border-light-outline-variant flex flex-col gap-4 my-8 max-h-[90vh] overflow-y-auto"
          >
            <div className="flex items-center justify-between">
              <h3 className="font-headline text-[18px] font-semibold">
                {draft.id ? `Edit ${draft.error_code} guide` : "Add appliance error type & recovery/disposal steps"}
              </h3>
              <button
                type="button"
                onClick={() => setDraft(null)}
                className="px-3 py-1 rounded-full border border-light-outline-variant text-[12px] font-semibold"
              >
                Close
              </button>
            </div>

            <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
              <label className="flex flex-col gap-1 text-[12px] font-label font-semibold">
                Product / Appliance
                <select
                  value={draft.product_id}
                  onChange={(e) => {
                    const prod = brandProducts.find((p) => p.id === e.target.value);
                    setDraft({
                      ...draft,
                      product_id: e.target.value,
                      appliance_category: prod?.category || draft.appliance_category,
                    });
                  }}
                  className="rounded-xl bg-light-surface-container-low border border-light-outline-variant px-3 py-2 text-[14px] font-normal"
                >
                  <option value="">All brand appliances</option>
                  {brandProducts.map((p) => (
                    <option key={p.id} value={p.id}>
                      {p.name} ({p.sku})
                    </option>
                  ))}
                </select>
              </label>

              <label className="flex flex-col gap-1 text-[12px] font-label font-semibold">
                Error code / Type ID
                <input
                  required
                  placeholder="e.g. E14, BAT-SWL, CMP-REF"
                  value={draft.error_code}
                  onChange={(e) => setDraft({ ...draft, error_code: e.target.value.toUpperCase() })}
                  className="rounded-xl bg-light-surface-container-low border border-light-outline-variant px-3 py-2 text-[14px] font-mono font-normal"
                />
              </label>
            </div>

            <label className="flex flex-col gap-1 text-[12px] font-label font-semibold">
              Problem / Error Title
              <input
                required
                placeholder="e.g. Drain Pump Blockage or Swollen Li-Ion Battery"
                value={draft.issue_title}
                onChange={(e) => setDraft({ ...draft, issue_title: e.target.value })}
                className="rounded-xl bg-light-surface-container-low border border-light-outline-variant px-3 py-2 text-[14px] font-normal"
              />
            </label>

            <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
              <label className="flex flex-col gap-1 text-[12px] font-label font-semibold">
                Severity level
                <select
                  value={draft.severity}
                  onChange={(e) => setDraft({ ...draft, severity: e.target.value as CareSeverity })}
                  className="rounded-xl bg-light-surface-container-low border border-light-outline-variant px-3 py-2 text-[14px] font-normal"
                >
                  <option value="low">Low (DIY safe repair)</option>
                  <option value="moderate">Moderate (Repair or inspect)</option>
                  <option value="critical_dispose">Critical / Hazard (Proper E-Waste Disposal)</option>
                </select>
              </label>

              <label className="flex flex-col gap-1 text-[12px] font-label font-semibold">
                Recommended path
                <select
                  value={draft.recommended_action}
                  onChange={(e) => setDraft({ ...draft, recommended_action: e.target.value as CareRecommendedAction })}
                  className="rounded-xl bg-light-surface-container-low border border-light-outline-variant px-3 py-2 text-[14px] font-normal"
                >
                  <option value="repair">Step-by-step Repair</option>
                  <option value="service_center">Authorized Service Center</option>
                  <option value="proper_dispose">Proper E-Waste Disposal / Return</option>
                </select>
              </label>
            </div>

            <label className="flex flex-col gap-1 text-[12px] font-label font-semibold">
              Symptoms &amp; description
              <textarea
                required
                rows={2}
                placeholder="Describe what the user sees or hears..."
                value={draft.symptoms}
                onChange={(e) => setDraft({ ...draft, symptoms: e.target.value })}
                className="rounded-xl bg-light-surface-container-low border border-light-outline-variant px-3 py-2 text-[14px] font-normal"
              />
            </label>

            <label className="flex flex-col gap-1 text-[12px] font-label font-semibold">
              Electrical / Handling Safety Warning
              <input
                placeholder="e.g. Unplug power, wait 20 minutes for capacitors to discharge..."
                value={draft.safety_warning}
                onChange={(e) => setDraft({ ...draft, safety_warning: e.target.value })}
                className="rounded-xl bg-light-surface-container-low border border-light-outline-variant px-3 py-2 text-[14px] font-normal"
              />
            </label>

            <label className="flex flex-col gap-1 text-[12px] font-label font-semibold">
              AI Trigger Keywords (comma-separated)
              <input
                placeholder="e.g. drain, pump, not spinning, water leak"
                value={draft.ai_keywords_text}
                onChange={(e) => setDraft({ ...draft, ai_keywords_text: e.target.value })}
                className="rounded-xl bg-light-surface-container-low border border-light-outline-variant px-3 py-2 text-[14px] font-normal"
              />
            </label>

            <div className="flex flex-col gap-2 p-3 rounded-xl bg-light-surface-container-low border border-light-outline-variant">
              <div className="flex items-center justify-between">
                <span className="font-label text-[13px] font-semibold text-light-primary">
                  Repair &amp; Error Recovery Steps
                </span>
                <button
                  type="button"
                  onClick={() => addStepRow("repair_steps")}
                  className="text-[12px] font-semibold text-light-primary hover:underline"
                >
                  + Add repair step
                </button>
              </div>
              {draft.repair_steps.map((s, idx) => (
                <div key={idx} className="flex flex-col sm:flex-row gap-2 items-start">
                  <input
                    required
                    placeholder={`Step ${idx + 1} title`}
                    value={s.title}
                    onChange={(e) => updateStepList("repair_steps", idx, "title", e.target.value)}
                    className="sm:w-1/3 w-full rounded-lg bg-light-surface-container-lowest border border-light-outline-variant px-2.5 py-1.5 text-[13px]"
                  />
                  <input
                    required
                    placeholder="Detailed recovery instructions..."
                    value={s.detail}
                    onChange={(e) => updateStepList("repair_steps", idx, "detail", e.target.value)}
                    className="flex-1 w-full rounded-lg bg-light-surface-container-lowest border border-light-outline-variant px-2.5 py-1.5 text-[13px]"
                  />
                  {draft.repair_steps.length > 1 && (
                    <button
                      type="button"
                      onClick={() => removeStepRow("repair_steps", idx)}
                      className="text-[12px] text-light-error px-2 py-1.5 font-semibold"
                    >
                      Remove
                    </button>
                  )}
                </div>
              ))}
            </div>

            <div className="flex flex-col gap-2 p-3 rounded-xl bg-light-surface-container-low border border-light-outline-variant">
              <div className="flex items-center justify-between">
                <span className="font-label text-[13px] font-semibold text-light-secondary">
                  Proper E-Waste &amp; Appliance Disposal Steps
                </span>
                <button
                  type="button"
                  onClick={() => addStepRow("disposal_steps")}
                  className="text-[12px] font-semibold text-light-secondary hover:underline"
                >
                  + Add disposal step
                </button>
              </div>
              {draft.disposal_steps.map((s, idx) => (
                <div key={idx} className="flex flex-col sm:flex-row gap-2 items-start">
                  <input
                    required
                    placeholder={`Step ${idx + 1} title`}
                    value={s.title}
                    onChange={(e) => updateStepList("disposal_steps", idx, "title", e.target.value)}
                    className="sm:w-1/3 w-full rounded-lg bg-light-surface-container-lowest border border-light-outline-variant px-2.5 py-1.5 text-[13px]"
                  />
                  <input
                    required
                    placeholder="Detailed WEEE / battery / safe disposal instructions..."
                    value={s.detail}
                    onChange={(e) => updateStepList("disposal_steps", idx, "detail", e.target.value)}
                    className="flex-1 w-full rounded-lg bg-light-surface-container-lowest border border-light-outline-variant px-2.5 py-1.5 text-[13px]"
                  />
                  {draft.disposal_steps.length > 1 && (
                    <button
                      type="button"
                      onClick={() => removeStepRow("disposal_steps", idx)}
                      className="text-[12px] text-light-error px-2 py-1.5 font-semibold"
                    >
                      Remove
                    </button>
                  )}
                </div>
              ))}
            </div>

            <div className="flex items-center justify-between pt-2">
              <label className="flex items-center gap-2 text-[13px] font-label">
                <input
                  type="checkbox"
                  checked={draft.is_active}
                  onChange={(e) => setDraft({ ...draft, is_active: e.target.checked })}
                />
                Publish guide to Consumer AI Assistant
              </label>

              <div className="flex gap-2">
                <button
                  type="button"
                  onClick={() => setDraft(null)}
                  className="px-4 py-2 rounded-full border border-light-outline-variant text-[13px] font-semibold"
                >
                  Cancel
                </button>
                <button
                  type="submit"
                  disabled={saving}
                  className="px-5 py-2 rounded-full bg-light-primary text-light-on-primary text-[13px] font-semibold disabled:opacity-60"
                >
                  {saving ? "Saving..." : "Save error & steps"}
                </button>
              </div>
            </div>
          </form>
        </div>
      )}
    </AdminShell>
  );
}
