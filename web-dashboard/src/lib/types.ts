export type ActionType = "repair" | "return" | "cold_wash" | "slow_delivery";
export type EventStatus = "pending" | "verified" | "flagged" | "rejected";
export type BrandRole = "viewer" | "editor" | "admin";
export type BrandApprovalStatus = "pending" | "approved" | "rejected";
export type ReportStatus = "pending" | "upheld" | "dismissed" | "warned" | "restored";

export interface Brand {
  id: string;
  name: string;
  slug: string;
  domain: string;
  tax_id: string;
  country: string;
  esg_contact_email: string;
  plan: string;
  monthly_fee_inr: number;
  monthly_points_budget: number;
  monthly_user_co2e_cap: number;
  pause_rewards_on_budget: boolean;
  approval_status: BrandApprovalStatus;
  created_at: string;
}

export interface BrandMember {
  id: string;
  brand_id: string;
  email: string;
  display_name: string;
  department: string;
  role: BrandRole;
}

export interface Product {
  id: string;
  brand_id: string;
  sku: string;
  qr_code: string;
  name: string;
  category: string;
  description: string;
  primary_materials: string;
  embodied_co2e_kg: number;
  repair_guide: Array<{ step: number; title: string; minutes: number }>;
  qr_scan_count: number;
}

export interface VerificationQueueItem {
  event_id: string;
  event_group_id: string;
  event_code: string;
  brand_id: string;
  brand_name: string;
  action_type: ActionType;
  product_name: string;
  product_sku: string;
  tier: number;
  status: EventStatus;
  proof_sha256: string | null;
  proof_storage_key: string | null;
  co2e_saved_kg: number;
  flag_reason: string | null;
  created_at: string;
}

export interface VerificationRule {
  id: string;
  brand_id: string;
  action_type: ActionType;
  base_points: number;
  required_proof: string;
  auto_tier2_hash_check: boolean;
}

export interface EmissionFactor {
  id: string;
  factor_key: string;
  label: string;
  scope_unit: string;
  value: number;
  version: string;
  is_active: boolean;
}

export interface ModerationReport {
  id: string;
  report_code: string;
  target_type: "post" | "profile" | "event";
  target_id: string;
  target_summary: string;
  author_handle: string;
  strikes_90d: number;
  reason: string;
  status: ReportStatus;
  created_at: string;
}

export interface AuditLogEntry {
  id: string;
  actor_label: string;
  category: string;
  action: string;
  target: string;
  change_summary: string;
  reason: string;
  created_at: string;
}

export interface FeatureFlag {
  id: string;
  flag_key: string;
  name: string;
  description: string;
  brand_id: string | null;
  enabled: boolean;
}

export interface BrandIntegration {
  id: string;
  brand_id: string;
  provider: string;
  label: string;
  status: "connected" | "available";
  config_summary: string;
}

export interface BrandApiKey {
  id: string;
  brand_id: string;
  label: string;
  key_prefix: string;
  created_at: string;
}

export interface BrandEsgCategory {
  category: string;
  actions_label: string;
  verified_actions: number;
  avoided_co2e_kg: number;
  methodology: string;
}

export interface BrandEsgReport {
  period_start: string;
  period_end: string;
  factor_version: string;
  audit_status: string;
  categories: BrandEsgCategory[];
}

export interface PlatformHealthMetrics {
  total_users: number;
  approved_brands: number;
  pending_brands: number;
  open_fraud_queue: number;
  open_moderation_queue: number;
  verified_events_mtd: number;
  reward_points_mtd: number;
}

export type CareSeverity = "low" | "moderate" | "critical_dispose";
export type CareRecommendedAction = "repair" | "service_center" | "proper_dispose";

export interface CareStep {
  step: number;
  title: string;
  detail: string;
}

export interface CareGuide {
  id: string;
  brand_id: string;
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
  updated_at: string;
}
