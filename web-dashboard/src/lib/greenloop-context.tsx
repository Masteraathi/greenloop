"use client";

import React, { createContext, useCallback, useContext, useEffect, useMemo, useRef, useState } from "react";
import { getSupabaseClient, isSupabaseConfigured } from "./supabase";
import {
  ActionType,
  AuditLogEntry,
  Brand,
  BrandApiKey,
  BrandApprovalStatus,
  BrandEsgReport,
  BrandIntegration,
  BrandMember,
  BrandRole,
  CareGuide,
  CareRecommendedAction,
  CareSeverity,
  CareStep,
  EmissionFactor,
  EventStatus,
  FeatureFlag,
  ModerationReport,
  PlatformHealthMetrics,
  Product,
  ReportStatus,
  VerificationQueueItem,
  VerificationRule,
} from "./types";

export interface SessionActor {
  mode: "brand" | "platform";
  email: string;
  displayName: string;
  roleLabel: string;
  brandId: string;
  brandName: string;
  usingSupabase: boolean;
}

export type RealtimeStatus = "connecting" | "live" | "offline";

interface GreenLoopState {
  authChecked: boolean;
  realtimeStatus: RealtimeStatus;
  lastLiveSyncAt: string | null;
  actor: SessionActor | null;
  brands: Brand[];
  members: BrandMember[];
  products: Product[];
  careGuides: CareGuide[];
  queue: VerificationQueueItem[];
  rules: VerificationRule[];
  factors: EmissionFactor[];
  reports: ModerationReport[];
  auditLogs: AuditLogEntry[];
  flags: FeatureFlag[];
  integrations: BrandIntegration[];
  apiKeys: BrandApiKey[];
  verifiedStats: {
    co2eKg: number;
    activeUsers: number;
    rewardSpend: number;
    actionCounts: Record<ActionType, number>;
  };
  esgReport: BrandEsgReport | null;
  platformHealth: PlatformHealthMetrics | null;
}

interface GreenLoopContextValue extends GreenLoopState {
  supabaseReady: boolean;
  signInBrand: (email: string, password: string) => Promise<void>;
  signInPlatform: (email: string, password: string) => Promise<void>;
  signOut: () => Promise<void>;
  reviewEvent: (eventGroupId: string, decision: EventStatus, reason?: string, confirmTier3?: boolean) => Promise<void>;
  addProduct: (input: { name: string; sku: string; category: string; primary_materials: string; embodied_co2e_kg: number; description: string }) => Promise<void>;
  inviteMember: (input: { email: string; display_name: string; department: string; role: BrandRole }) => Promise<void>;
  saveVerificationRules: (rules: VerificationRule[]) => Promise<void>;
  saveCareGuide: (input: {
    id?: string;
    product_id: string | null;
    error_code: string;
    issue_title: string;
    appliance_category: string;
    severity: CareSeverity;
    recommended_action: CareRecommendedAction;
    symptoms: string;
    safety_warning: string;
    repair_steps: CareStep[];
    disposal_steps: CareStep[];
    ai_keywords: string[];
    is_active: boolean;
  }) => Promise<void>;
  deleteCareGuide: (id: string) => Promise<void>;
  saveRewardSettings: (patch: { monthly_points_budget: number; monthly_user_co2e_cap: number; pause_rewards_on_budget: boolean }) => Promise<void>;
  saveBrandProfile: (patch: { name: string; esg_contact_email: string; domain: string }) => Promise<void>;
  toggleIntegration: (id: string) => Promise<void>;
  generateApiKey: (label: string) => Promise<string>;
  publishFactorVersion: (newVersion: string, updatedFactors: EmissionFactor[], reason: string) => Promise<void>;
  resolveReport: (reportId: string, action: ReportStatus, note: string) => Promise<void>;
  reviewBrand: (brandId: string, decision: BrandApprovalStatus, reason: string) => Promise<void>;
  toggleFlag: (flagId: string, enabled: boolean) => Promise<void>;
  exportEsgCsv: () => Promise<string>;
}

const STORAGE_KEY = "greenloop_admin_session_v3";
const UUID_RE = /^[0-9a-f]{8}-[0-9a-f]{4}-[1-5][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/i;

function assertUuid(value: string, label: string): string {
  const clean = value.trim();
  if (!UUID_RE.test(clean)) {
    throw new Error(`Invalid ${label} identifier.`);
  }
  return clean;
}

function sanitizeText(value: string, maxLen: number): string {
  return value.replace(/[\u0000-\u0008\u000B\u000C\u000E-\u001F\u007F]/g, "").trim().slice(0, maxLen);
}

function sanitizeCsvCell(value: unknown): string {
  const raw = String(value ?? "").replace(/[\u0000-\u0008\u000B\u000C\u000E-\u001F]/g, "");
  const safe = /^[=+\-@\t\r]/.test(raw) ? `'${raw}` : raw;
  return `"${safe.replace(/"/g, '""')}"`;
}

function generateSecureApiToken(): string {
  const bytes = new Uint8Array(18);
  crypto.getRandomValues(bytes);
  const hex = Array.from(bytes)
    .map((b) => b.toString(16).padStart(2, "0"))
    .join("");
  return `gl_live_${hex}`;
}

const defaultState: GreenLoopState = {
  authChecked: false,
  realtimeStatus: "offline",
  lastLiveSyncAt: null,
  actor: null,
  brands: [],
  members: [],
  products: [],
  careGuides: [],
  queue: [],
  rules: [],
  factors: [],
  reports: [],
  auditLogs: [],
  flags: [],
  integrations: [],
  apiKeys: [],
  verifiedStats: {
    co2eKg: 0,
    activeUsers: 0,
    rewardSpend: 0,
    actionCounts: {
      cold_wash: 0,
      repair: 0,
      slow_delivery: 0,
      return: 0,
    },
  },
  esgReport: null,
  platformHealth: null,
};

const GreenLoopContext = createContext<GreenLoopContextValue | null>(null);

async function sha256Hex(value: string): Promise<string> {
  const bytes = new TextEncoder().encode(value);
  const digest = await crypto.subtle.digest("SHA-256", bytes);
  return Array.from(new Uint8Array(digest))
    .map((b) => b.toString(16).padStart(2, "0"))
    .join("");
}

export function GreenLoopProvider({ children }: { children: React.ReactNode }) {
  const [state, setState] = useState<GreenLoopState>(defaultState);

  const syncFromSupabase = useCallback(async (mode: "brand" | "platform", email: string) => {
    const sb = getSupabaseClient();
    if (!sb) throw new Error("Supabase environment is not configured.");

    const { data: userData } = await sb.auth.getUser();
    const uid = userData.user?.id;
    if (!uid) throw new Error("Active session required.");

    let displayName = email.split("@")[0] || "Admin";
    let roleLabel = mode === "brand" ? "Admin" : "Super Admin";
    let brandId = "";

    if (mode === "brand") {
      const { data: myMembership } = await sb
        .from("brand_members")
        .select("brand_id, display_name, role")
        .eq("user_id", uid)
        .limit(1)
        .maybeSingle();
      if (!myMembership) {
        await sb.auth.signOut();
        throw new Error("This account does not have Brand Admin access.");
      }
      brandId = myMembership.brand_id;
      displayName = myMembership.display_name || displayName;
      roleLabel = String(myMembership.role || "admin").replace(/^\w/, (c) => c.toUpperCase());
    } else {
      const { data: plat } = await sb
        .from("platform_admins")
        .select("display_name, title")
        .eq("user_id", uid)
        .maybeSingle();
      if (!plat) {
        await sb.auth.signOut();
        throw new Error("This account does not have Platform Super Admin privileges.");
      }
      displayName = plat.display_name || displayName;
      roleLabel = plat.title || roleLabel;
    }

    const [
      { data: brands },
      { data: products },
      { data: careGuides },
      { data: factors },
      { data: flags },
      { data: rules },
      { data: members },
      { data: integrations },
      { data: apiKeys },
    ] = await Promise.all([
      sb.from("brands").select("*").order("created_at", { ascending: false }),
      sb.from("products").select("*").order("created_at", { ascending: false }),
      sb.from("product_care_guides").select("*").order("updated_at", { ascending: false }),
      sb.from("emission_factors").select("*").eq("is_active", true),
      sb.from("feature_flags").select("*").order("flag_key"),
      sb.from("verification_rules").select("*"),
      sb.from("brand_members").select("*").order("created_at", { ascending: true }),
      sb.from("brand_integrations").select("*").order("provider"),
      sb.from("brand_api_keys").select("id, brand_id, label, key_prefix, created_at").order("created_at", { ascending: false }),
    ]);

    const brandList = (brands as Brand[]) || [];
    const activeBrand = brandList.find((b) => b.id === brandId) || brandList.find((b) => b.approval_status === "approved") || brandList[0];
    if (activeBrand && !brandId) brandId = activeBrand.id;
    const brandName = activeBrand?.name || (mode === "platform" ? "GreenLoop Platform" : "");

    let queueItems: VerificationQueueItem[] = [];
    let summaryJson: {
      verified_co2e_kg?: number;
      active_users?: number;
      reward_spend?: number;
      actions?: Array<{ action_type: ActionType; count: number }>;
    } | null = null;
    let esgReportData: BrandEsgReport | null = null;
    let platformHealthData: PlatformHealthMetrics | null = null;

    if (mode === "brand" && brandId) {
      const [{ data: q }, { data: sum }, { data: esg }] = await Promise.all([
        sb.rpc("get_brand_verification_queue", { p_brand_id: brandId }),
        sb.rpc("get_brand_dashboard_summary", { p_brand_id: brandId }),
        sb.rpc("get_brand_esg_report", { p_brand_id: brandId }),
      ]);
      if (Array.isArray(q)) {
        queueItems = q.map((item) => ({ ...item, brand_id: brandId, brand_name: brandName }));
      }
      if (sum && typeof sum === "object") summaryJson = sum;
      if (esg && typeof esg === "object") esgReportData = esg as BrandEsgReport;
    } else if (mode === "platform") {
      const [{ data: fq }, { data: health }] = await Promise.all([
        sb.rpc("get_platform_fraud_queue"),
        sb.rpc("get_platform_health"),
      ]);
      if (Array.isArray(fq)) {
        queueItems = fq.map((item) => ({ ...item, brand_id: brandId, tier: 2, proof_storage_key: null, product_sku: item.event_code }));
      }
      if (health && typeof health === "object") {
        platformHealthData = health as PlatformHealthMetrics;
      }
    }

    const { data: audit } =
      mode === "platform"
        ? await sb.from("audit_logs").select("*").order("created_at", { ascending: false }).limit(50)
        : { data: null };
    const { data: reps } =
      mode === "platform"
        ? await sb.from("reports").select("*").order("created_at", { ascending: false })
        : { data: null };

    const actionCounts: Record<ActionType, number> = {
      cold_wash: 0,
      repair: 0,
      slow_delivery: 0,
      return: 0,
    };
    if (summaryJson?.actions) {
      for (const a of summaryJson.actions) {
        if (a.action_type in actionCounts) {
          actionCounts[a.action_type] = Number(a.count || 0);
        }
      }
    }

    const formattedIntegrations: BrandIntegration[] = Array.isArray(integrations)
      ? integrations.map((i) => ({
          ...i,
          label: i.provider === "shopify" ? "Shopify Checkout" : i.provider === "sap_erp" ? "SAP ERP & Inventory" : i.provider,
        }))
      : [];

    const formattedReports: ModerationReport[] = Array.isArray(reps)
      ? reps.map((r) => ({
          id: r.id,
          report_code: r.report_code,
          target_type: r.target_type,
          target_id: r.target_id,
          target_summary: r.resolution_note || `${r.target_type} target ${String(r.target_id).slice(0, 8)}`,
          author_handle: "@consumer",
          strikes_90d: r.status === "upheld" ? 1 : 0,
          reason: r.reason,
          status: r.status,
          created_at: r.created_at,
        }))
      : [];

    const nextActor: SessionActor = {
      mode,
      email,
      displayName,
      roleLabel,
      brandId,
      brandName,
      usingSupabase: true,
    };
    try {
      localStorage.setItem(STORAGE_KEY, JSON.stringify({ mode }));
    } catch {
      // Ignore storage errors
    }

    setState((prev) => ({
      ...prev,
      authChecked: true,
      lastLiveSyncAt: new Date().toISOString(),
      actor: nextActor,
      brands: brandList,
      members: (members as BrandMember[]) || [],
      products: (products as Product[]) || [],
      careGuides: (careGuides as CareGuide[]) || [],
      factors: (factors as EmissionFactor[]) || [],
      flags: (flags as FeatureFlag[]) || [],
      rules: (rules as VerificationRule[]) || [],
      integrations: formattedIntegrations,
      apiKeys: (apiKeys as BrandApiKey[]) || [],
      queue: queueItems,
      auditLogs: (audit as AuditLogEntry[]) || [],
      reports: mode === "platform" ? formattedReports : [],
      verifiedStats: {
        co2eKg: Number(summaryJson?.verified_co2e_kg ?? 0),
        activeUsers: Number(summaryJson?.active_users ?? 0),
        rewardSpend: Number(summaryJson?.reward_spend ?? 0),
        actionCounts,
      },
      esgReport: esgReportData,
      platformHealth: platformHealthData,
    }));
  }, []);

  const syncInFlightRef = useRef(false);
  const debounceTimerRef = useRef<ReturnType<typeof setTimeout> | null>(null);

  useEffect(() => {
    const sb = getSupabaseClient();
    const actor = state.actor;
    if (!sb || !actor || !actor.usingSupabase) {
      return;
    }

    let disposed = false;
    setState((prev) => ({ ...prev, realtimeStatus: "connecting" }));

    const scheduleSync = () => {
      if (disposed) return;
      if (debounceTimerRef.current) clearTimeout(debounceTimerRef.current);
      debounceTimerRef.current = setTimeout(async () => {
        if (disposed || syncInFlightRef.current) return;
        syncInFlightRef.current = true;
        try {
          await syncFromSupabase(actor.mode, actor.email);
        } catch {
          // Preserve existing UI snapshot if transient sync fails
        } finally {
          syncInFlightRef.current = false;
        }
      }, 350);
    };

    const channelName =
      actor.mode === "brand" && actor.brandId
        ? `greenloop-brand-${actor.brandId}`
        : "greenloop-platform-live";

    const channel = sb.channel(channelName);

    if (actor.mode === "brand" && actor.brandId) {
      channel
        .on(
          "postgres_changes",
          { event: "*", schema: "public", table: "events", filter: `brand_id=eq.${actor.brandId}` },
          scheduleSync
        )
        .on(
          "postgres_changes",
          { event: "*", schema: "public", table: "products", filter: `brand_id=eq.${actor.brandId}` },
          scheduleSync
        )
        .on(
          "postgres_changes",
          { event: "*", schema: "public", table: "brands", filter: `id=eq.${actor.brandId}` },
          scheduleSync
        )
        .on(
          "postgres_changes",
          { event: "*", schema: "public", table: "reward_offers", filter: `brand_id=eq.${actor.brandId}` },
          scheduleSync
        )
        .on(
          "postgres_changes",
          { event: "*", schema: "public", table: "product_care_guides", filter: `brand_id=eq.${actor.brandId}` },
          scheduleSync
        );
    } else if (actor.mode === "platform") {
      channel
        .on("postgres_changes", { event: "*", schema: "public", table: "events" }, scheduleSync)
        .on("postgres_changes", { event: "*", schema: "public", table: "reports" }, scheduleSync)
        .on("postgres_changes", { event: "*", schema: "public", table: "brands" }, scheduleSync)
        .on("postgres_changes", { event: "*", schema: "public", table: "emission_factors" }, scheduleSync)
        .on("postgres_changes", { event: "*", schema: "public", table: "feature_flags" }, scheduleSync)
        .on("postgres_changes", { event: "*", schema: "public", table: "audit_logs" }, scheduleSync);
    }

    const setupSubscription = async () => {
      const { data: sessData } = await sb.auth.getSession();
      if (sessData.session?.access_token) {
        sb.realtime.setAuth(sessData.session.access_token);
      }
      if (disposed) return;
      channel.subscribe((status) => {
        if (disposed) return;
        if (status === "SUBSCRIBED") {
          setState((prev) => ({ ...prev, realtimeStatus: "live" }));
        } else if (status === "CHANNEL_ERROR" || status === "TIMED_OUT" || status === "CLOSED") {
          setState((prev) => ({ ...prev, realtimeStatus: "offline" }));
        }
      });
    };

    void setupSubscription();

    return () => {
      disposed = true;
      if (debounceTimerRef.current) {
        clearTimeout(debounceTimerRef.current);
        debounceTimerRef.current = null;
      }
      void sb.removeChannel(channel);
    };
  }, [state.actor?.mode, state.actor?.brandId, state.actor?.email, state.actor?.usingSupabase, syncFromSupabase]);

  useEffect(() => {
    const restore = async () => {
      const sb = getSupabaseClient();
      if (!sb) {
        setState((prev) => ({ ...prev, authChecked: true }));
        return;
      }
      const { data } = await sb.auth.getSession();
      const email = data.session?.user?.email;
      if (!email) {
        setState({ ...defaultState, authChecked: true });
        return;
      }
      let mode: "brand" | "platform" = "brand";
      try {
        const raw = localStorage.getItem(STORAGE_KEY);
        if (raw) {
          const parsed = JSON.parse(raw) as { mode?: "brand" | "platform" };
          if (parsed.mode === "platform" || parsed.mode === "brand") mode = parsed.mode;
        }
      } catch {
        // Ignore
      }
      try {
        await syncFromSupabase(mode, email);
      } catch {
        setState({ ...defaultState, authChecked: true });
      }
    };
    void restore();

    const sb = getSupabaseClient();
    const { data: authSub } = sb
      ? sb.auth.onAuthStateChange((event) => {
          if (event === "SIGNED_OUT") {
            setState({ ...defaultState, authChecked: true });
          }
        })
      : { data: null };

    const handleStorage = (ev: StorageEvent) => {
      if (!ev.key || ev.key === STORAGE_KEY || ev.key.includes("auth-token")) {
        void restore();
      }
    };
    window.addEventListener("storage", handleStorage);

    if (typeof window !== "undefined" && window.self !== window.top) {
      try {
        window.top?.location.replace(window.location.href);
      } catch {
        setState({ ...defaultState, authChecked: true });
      }
    }

    return () => {
      authSub?.subscription.unsubscribe();
      window.removeEventListener("storage", handleStorage);
    };
  }, [syncFromSupabase]);

  const signInBrand = async (email: string, password: string) => {
    const sb = getSupabaseClient();
    if (!sb) throw new Error("Supabase is not configured.");
    const { error } = await sb.auth.signInWithPassword({ email: email.trim(), password });
    if (error) throw new Error(error.message);
    await syncFromSupabase("brand", email.trim());
  };

  const signInPlatform = async (email: string, password: string) => {
    const sb = getSupabaseClient();
    if (!sb) throw new Error("Supabase is not configured.");
    const { error } = await sb.auth.signInWithPassword({ email: email.trim(), password });
    if (error) throw new Error(error.message);
    await syncFromSupabase("platform", email.trim());
  };

  const signOut = async () => {
    const sb = getSupabaseClient();
    if (sb) await sb.auth.signOut();
    try {
      localStorage.removeItem(STORAGE_KEY);
    } catch {
      // Ignore
    }
    setState({ ...defaultState, authChecked: true });
  };

  const reviewEvent = async (eventGroupId: string, decision: EventStatus, reason?: string, confirmTier3 = true) => {
    const sb = getSupabaseClient();
    if (!sb || !state.actor) throw new Error("Sign in required.");
    const cleanGroupId = assertUuid(eventGroupId, "event group");
    const cleanReason = reason ? sanitizeText(reason, 500) : null;
    const { error } = await sb.rpc("review_event", {
      p_event_group_id: cleanGroupId,
      p_decision: decision,
      p_reason: cleanReason,
      p_confirm_tier3: confirmTier3,
    });
    if (error) throw new Error(error.message);
    await syncFromSupabase(state.actor.mode, state.actor.email);
  };

  const addProduct = async (input: { name: string; sku: string; category: string; primary_materials: string; embodied_co2e_kg: number; description: string }) => {
    const sb = getSupabaseClient();
    if (!sb || !state.actor?.brandId) throw new Error("Sign in required.");
    const cleanSku = sanitizeText(input.sku, 64).toUpperCase();
    const { error } = await sb.from("products").insert({
      brand_id: assertUuid(state.actor.brandId, "brand"),
      sku: cleanSku,
      qr_code: cleanSku,
      name: sanitizeText(input.name, 160),
      category: sanitizeText(input.category, 80),
      primary_materials: sanitizeText(input.primary_materials, 200),
      embodied_co2e_kg: Math.max(0.1, Number(input.embodied_co2e_kg) || 1),
      description: sanitizeText(input.description, 1000),
    });
    if (error) throw new Error(error.message);
    await syncFromSupabase(state.actor.mode, state.actor.email);
  };

  const inviteMember = async (input: { email: string; display_name: string; department: string; role: BrandRole }) => {
    const sb = getSupabaseClient();
    if (!sb || !state.actor?.brandId) throw new Error("Sign in required.");
    const { error } = await sb.from("brand_members").insert({
      brand_id: assertUuid(state.actor.brandId, "brand"),
      email: sanitizeText(input.email, 254).toLowerCase(),
      display_name: sanitizeText(input.display_name, 100),
      department: sanitizeText(input.department, 80),
      role: input.role,
    });
    if (error) throw new Error(error.message);
    await syncFromSupabase(state.actor.mode, state.actor.email);
  };

  const saveVerificationRules = async (rules: VerificationRule[]) => {
    const sb = getSupabaseClient();
    if (!sb || !state.actor) throw new Error("Sign in required.");
    for (const r of rules) {
      const { error } = await sb
        .from("verification_rules")
        .update({
          base_points: r.base_points,
          required_proof: r.required_proof,
          auto_tier2_hash_check: r.auto_tier2_hash_check,
        })
        .eq("id", r.id);
      if (error) throw new Error(error.message);
    }
    await syncFromSupabase(state.actor.mode, state.actor.email);
  };

  const saveCareGuide = async (input: {
    id?: string;
    product_id: string | null;
    error_code: string;
    issue_title: string;
    appliance_category: string;
    severity: CareSeverity;
    recommended_action: CareRecommendedAction;
    symptoms: string;
    safety_warning: string;
    repair_steps: CareStep[];
    disposal_steps: CareStep[];
    ai_keywords: string[];
    is_active: boolean;
  }) => {
    const sb = getSupabaseClient();
    if (!sb || !state.actor?.brandId) throw new Error("Sign in required.");
    const { data: userData } = await sb.auth.getUser();
    const uid = userData.user?.id || null;
    const brandUuid = assertUuid(state.actor.brandId, "brand");
    const productUuid = input.product_id ? assertUuid(input.product_id, "product") : null;

    const cleanRepair = input.repair_steps
      .filter((s) => s.title.trim())
      .map((s, idx) => ({
        step: idx + 1,
        title: sanitizeText(s.title, 140),
        detail: sanitizeText(s.detail, 500),
      }));
    const cleanDisposal = input.disposal_steps
      .filter((s) => s.title.trim())
      .map((s, idx) => ({
        step: idx + 1,
        title: sanitizeText(s.title, 140),
        detail: sanitizeText(s.detail, 500),
      }));

    const payload = {
      brand_id: brandUuid,
      product_id: productUuid,
      error_code: sanitizeText(input.error_code, 40).toUpperCase(),
      issue_title: sanitizeText(input.issue_title, 160),
      appliance_category: sanitizeText(input.appliance_category, 60) || "Appliances",
      severity: input.severity,
      recommended_action: input.recommended_action,
      symptoms: sanitizeText(input.symptoms, 800),
      safety_warning: sanitizeText(input.safety_warning, 600),
      repair_steps: cleanRepair,
      disposal_steps: cleanDisposal,
      ai_keywords: input.ai_keywords.map((k) => sanitizeText(k, 40).toLowerCase()).filter(Boolean),
      is_active: Boolean(input.is_active),
      updated_by: uid,
      updated_at: new Date().toISOString(),
    };

    if (input.id) {
      const guideUuid = assertUuid(input.id, "care guide");
      const { error } = await sb.from("product_care_guides").update(payload).eq("id", guideUuid);
      if (error) throw new Error(error.message);
    } else {
      const { error } = await sb.from("product_care_guides").insert(payload);
      if (error) throw new Error(error.message);
    }
    await syncFromSupabase(state.actor.mode, state.actor.email);
  };

  const deleteCareGuide = async (id: string) => {
    const sb = getSupabaseClient();
    if (!sb || !state.actor) throw new Error("Sign in required.");
    const guideUuid = assertUuid(id, "care guide");
    const { error } = await sb.from("product_care_guides").delete().eq("id", guideUuid);
    if (error) throw new Error(error.message);
    await syncFromSupabase(state.actor.mode, state.actor.email);
  };

  const saveRewardSettings = async (patch: { monthly_points_budget: number; monthly_user_co2e_cap: number; pause_rewards_on_budget: boolean }) => {
    const sb = getSupabaseClient();
    if (!sb || !state.actor?.brandId) throw new Error("Sign in required.");
    const { error } = await sb.from("brands").update(patch).eq("id", state.actor.brandId);
    if (error) throw new Error(error.message);
    await syncFromSupabase(state.actor.mode, state.actor.email);
  };

  const saveBrandProfile = async (patch: { name: string; esg_contact_email: string; domain: string }) => {
    const sb = getSupabaseClient();
    if (!sb || !state.actor?.brandId) throw new Error("Sign in required.");
    const { error } = await sb.from("brands").update(patch).eq("id", state.actor.brandId);
    if (error) throw new Error(error.message);
    await syncFromSupabase(state.actor.mode, state.actor.email);
  };

  const toggleIntegration = async (id: string) => {
    const sb = getSupabaseClient();
    if (!sb || !state.actor) throw new Error("Sign in required.");
    const current = state.integrations.find((i) => i.id === id);
    if (!current) return;
    const nextStatus = current.status === "connected" ? "available" : "connected";
    const { error } = await sb.from("brand_integrations").update({ status: nextStatus }).eq("id", id);
    if (error) throw new Error(error.message);
    await syncFromSupabase(state.actor.mode, state.actor.email);
  };

  const generateApiKey = async (label: string) => {
    const sb = getSupabaseClient();
    if (!sb || !state.actor?.brandId) throw new Error("Sign in required.");
    const raw = generateSecureApiToken();
    const prefix = `${raw.slice(0, 12)}••••••${raw.slice(-4)}`;
    const keyHash = await sha256Hex(raw);
    const { error } = await sb
      .from("brand_api_keys")
      .insert({
        brand_id: assertUuid(state.actor.brandId, "brand"),
        label: sanitizeText(label, 80) || "Production API key",
        key_prefix: prefix,
        key_hash: keyHash,
      });
    if (error) throw new Error(error.message);
    await syncFromSupabase(state.actor.mode, state.actor.email);
    return raw;
  };

  const publishFactorVersion = async (newVersion: string, updatedFactors: EmissionFactor[], reason: string) => {
    const sb = getSupabaseClient();
    if (!sb || !state.actor) throw new Error("Sign in required.");
    const { error } = await sb.rpc("publish_emission_factor_version", {
      p_new_version: sanitizeText(newVersion, 40),
      p_factors: updatedFactors.map((f) => ({
        factor_key: sanitizeText(f.factor_key, 80),
        label: sanitizeText(f.label, 120),
        scope_unit: sanitizeText(f.scope_unit, 80),
        value: Number(f.value),
      })),
      p_reason: sanitizeText(reason, 500),
    });
    if (error) throw new Error(error.message);
    await syncFromSupabase(state.actor.mode, state.actor.email);
  };

  const resolveReport = async (reportId: string, action: ReportStatus, note: string) => {
    const sb = getSupabaseClient();
    if (!sb || !state.actor) throw new Error("Sign in required.");
    const { error } = await sb.rpc("resolve_moderation_report", {
      p_report_id: assertUuid(reportId, "report"),
      p_action: action,
      p_note: sanitizeText(note, 500),
    });
    if (error) throw new Error(error.message);
    await syncFromSupabase(state.actor.mode, state.actor.email);
  };

  const reviewBrand = async (brandId: string, decision: BrandApprovalStatus, reason: string) => {
    const sb = getSupabaseClient();
    if (!sb || !state.actor) throw new Error("Sign in required.");
    const { error } = await sb.rpc("review_brand_application", {
      p_brand_id: assertUuid(brandId, "brand"),
      p_decision: decision,
      p_reason: sanitizeText(reason, 500),
    });
    if (error) throw new Error(error.message);
    await syncFromSupabase(state.actor.mode, state.actor.email);
  };

  const toggleFlag = async (flagId: string, enabled: boolean) => {
    const sb = getSupabaseClient();
    if (!sb || !state.actor) throw new Error("Sign in required.");
    const { error } = await sb.rpc("toggle_feature_flag", {
      p_flag_id: assertUuid(flagId, "feature flag"),
      p_enabled: Boolean(enabled),
      p_reason: "Platform admin toggle",
    });
    if (error) throw new Error(error.message);
    await syncFromSupabase(state.actor.mode, state.actor.email);
  };

  const exportEsgCsv = async (): Promise<string> => {
    const sb = getSupabaseClient();
    if (!sb || !state.actor?.brandId) throw new Error("Sign in required.");
    const { data: sessionData } = await sb.auth.getSession();
    const token = sessionData.session?.access_token;
    const baseUrl = process.env.NEXT_PUBLIC_SUPABASE_URL;
    const anonKey = process.env.NEXT_PUBLIC_SUPABASE_ANON_KEY;
    if (token && baseUrl && anonKey) {
      const res = await fetch(`${baseUrl}/functions/v1/esg-export`, {
        method: "POST",
        headers: {
          "Content-Type": "application/json",
          apikey: anonKey,
          Authorization: `Bearer ${token}`,
        },
        body: JSON.stringify({
          brandId: state.actor.brandId,
          start: state.esgReport?.period_start || new Date(new Date().getFullYear(), 0, 1).toISOString(),
          end: new Date().toISOString(),
        }),
      });
      if (res.ok) return await res.text();
    }

    const categories = state.esgReport?.categories || [];
    const rows = [
      ["Scope 3 Category", "Actions", "Verified Actions", "Avoided CO2e (kg)", "Methodology", "Factor Version"],
      ...categories.map((c) => [
        c.category,
        c.actions_label,
        String(c.verified_actions),
        String(c.avoided_co2e_kg),
        c.methodology,
        state.esgReport?.factor_version || "v2026.1",
      ]),
    ];
    return rows.map((r) => r.map(sanitizeCsvCell).join(",")).join("\n");
  };

  const value = useMemo<GreenLoopContextValue>(
    () => ({
      ...state,
      supabaseReady: isSupabaseConfigured,
      signInBrand,
      signInPlatform,
      signOut,
      reviewEvent,
      addProduct,
      inviteMember,
      saveVerificationRules,
      saveCareGuide,
      deleteCareGuide,
      saveRewardSettings,
      saveBrandProfile,
      toggleIntegration,
      generateApiKey,
      publishFactorVersion,
      resolveReport,
      reviewBrand,
      toggleFlag,
      exportEsgCsv,
    }),
    [state]
  );

  return <GreenLoopContext.Provider value={value}>{children}</GreenLoopContext.Provider>;
}

export function useGreenLoop() {
  const ctx = useContext(GreenLoopContext);
  if (!ctx) throw new Error("useGreenLoop must be used within GreenLoopProvider");
  return ctx;
}
