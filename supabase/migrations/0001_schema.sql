-- GreenLoop: Full Supabase Schema (v3)
-- Covers Consumer App (25 screens), Brand Admin (10 screens), Platform Admin (7 screens)

create extension if not exists pgcrypto with schema extensions;
create extension if not exists pg_trgm with schema extensions;

-- ============================================================================
-- ENUMS
-- ============================================================================
do $$ begin
  create type public.profile_visibility as enum ('private', 'followers_only', 'public');
exception when duplicate_object then null; end $$;

do $$ begin
  create type public.brand_role as enum ('viewer', 'editor', 'admin');
exception when duplicate_object then null; end $$;

do $$ begin
  create type public.brand_approval_status as enum ('pending', 'approved', 'rejected');
exception when duplicate_object then null; end $$;

do $$ begin
  create type public.action_type as enum ('repair', 'return', 'cold_wash', 'slow_delivery');
exception when duplicate_object then null; end $$;

do $$ begin
  create type public.event_status as enum ('pending', 'verified', 'flagged', 'rejected');
exception when duplicate_object then null; end $$;

do $$ begin
  create type public.post_status as enum ('published', 'hidden', 'removed');
exception when duplicate_object then null; end $$;

do $$ begin
  create type public.report_target_type as enum ('post', 'profile', 'event');
exception when duplicate_object then null; end $$;

do $$ begin
  create type public.report_status as enum ('pending', 'upheld', 'dismissed', 'warned', 'restored');
exception when duplicate_object then null; end $$;

-- ============================================================================
-- TENANTS & ROLES
-- ============================================================================
create table if not exists public.brands (
  id uuid primary key default gen_random_uuid(),
  name text not null,
  slug text not null unique,
  domain text not null,
  tax_id text,
  country text not null default 'India',
  esg_contact_email text not null,
  plan text not null default 'Growth Plan',
  monthly_fee_inr integer not null default 24000,
  monthly_points_budget integer not null default 5000,
  monthly_user_co2e_cap numeric(10,3) not null default 50.000,
  pause_rewards_on_budget boolean not null default true,
  approval_status public.brand_approval_status not null default 'pending',
  rejection_note text,
  approved_at timestamptz,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);

create table if not exists public.brand_members (
  id uuid primary key default gen_random_uuid(),
  brand_id uuid not null references public.brands(id) on delete cascade,
  user_id uuid references auth.users(id) on delete cascade,
  email text not null,
  display_name text not null,
  department text default 'Sustainability',
  role public.brand_role not null default 'viewer',
  invited_by uuid references auth.users(id),
  created_at timestamptz not null default now(),
  unique(brand_id, email)
);

create table if not exists public.platform_admins (
  user_id uuid primary key references auth.users(id) on delete cascade,
  email text not null unique,
  display_name text not null,
  title text not null default 'Super Admin',
  created_at timestamptz not null default now()
);

-- ============================================================================
-- CONSUMER PROFILES & PRIVACY (v3 Section 3 & 4.1)
-- ============================================================================
create table if not exists public.profiles (
  user_id uuid primary key references auth.users(id) on delete cascade,
  handle text unique not null check (handle ~ '^[a-z0-9_]{3,30}$'),
  display_name text not null,
  bio text default '',
  photo_url text,
  visibility public.profile_visibility not null default 'private',
  consent_proof_storage boolean not null default false,
  consent_public_profile boolean not null default false,
  consent_aggregated_brand_stats boolean not null default true,
  leaderboard_opt_in boolean not null default false,
  auto_blur_media boolean not null default true,
  strike_count_90d integer not null default 0,
  suspended_until timestamptz,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);

-- ============================================================================
-- PRODUCTS & OWNED LIFECYCLE
-- ============================================================================
create table if not exists public.products (
  id uuid primary key default gen_random_uuid(),
  brand_id uuid not null references public.brands(id) on delete cascade,
  sku text not null,
  qr_code text not null unique,
  name text not null,
  category text not null,
  description text not null default '',
  primary_materials text not null default '',
  embodied_co2e_kg numeric(10,3) not null check (embodied_co2e_kg >= 0),
  repair_guide jsonb not null default '[]'::jsonb,
  qr_scan_count integer not null default 0,
  created_at timestamptz not null default now(),
  unique(brand_id, sku)
);

create table if not exists public.user_products (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references auth.users(id) on delete cascade,
  product_id uuid not null references public.products(id) on delete cascade,
  registered_via text not null default 'QR',
  registered_at timestamptz not null default now(),
  unique(user_id, product_id)
);

-- ============================================================================
-- EMISSION FACTORS (VERSIONED) & BRAND VERIFICATION RULES
-- ============================================================================
create table if not exists public.emission_factors (
  id uuid primary key default gen_random_uuid(),
  factor_key text not null,
  label text not null,
  scope_unit text not null,
  value numeric(12,6) not null,
  version text not null,
  is_active boolean not null default true,
  created_by uuid references auth.users(id),
  created_at timestamptz not null default now(),
  unique(factor_key, version)
);

create table if not exists public.verification_rules (
  id uuid primary key default gen_random_uuid(),
  brand_id uuid not null references public.brands(id) on delete cascade,
  action_type public.action_type not null,
  base_points integer not null check (base_points >= 0),
  required_proof text not null default 'Photo with hash check',
  auto_tier2_hash_check boolean not null default true,
  require_brand_tier3 boolean not null default false,
  updated_at timestamptz not null default now(),
  unique(brand_id, action_type)
);

-- ============================================================================
-- APPEND-ONLY EVENTS LEDGER (v3 Section 4.2: Corrections are new entries)
-- ============================================================================
create table if not exists public.events (
  id uuid primary key default gen_random_uuid(),
  event_group_id uuid not null default gen_random_uuid(),
  supersedes_event_id uuid references public.events(id),
  event_code text not null,
  user_id uuid not null references auth.users(id) on delete cascade,
  brand_id uuid not null references public.brands(id) on delete cascade,
  product_id uuid not null references public.products(id) on delete cascade,
  action_type public.action_type not null,
  tier integer not null check (tier in (1, 2, 3)),
  status public.event_status not null default 'pending',
  flag_reason text,
  rejection_reason text,
  proof_storage_key text,
  proof_sha256 text,
  proof_mime text,
  proof_is_blurred boolean not null default false,
  co2e_saved_kg numeric(10,3) not null default 0.000,
  factor_version text not null default 'v2026.1',
  points_awarded integer not null default 0,
  inputs_json jsonb not null default '{}'::jsonb,
  reviewed_by uuid references auth.users(id),
  reviewed_at timestamptz,
  created_at timestamptz not null default now()
);

create index if not exists idx_events_group_created on public.events (event_group_id, created_at desc);
create index if not exists idx_events_user on public.events (user_id, created_at desc);
create index if not exists idx_events_brand on public.events (brand_id, created_at desc);
create index if not exists idx_events_sha256 on public.events (proof_sha256) where proof_sha256 is not null;

-- Latest state per logical event_group_id (security_invoker so RLS on events applies)
create or replace view public.latest_events
with (security_invoker = true) as
select distinct on (e.event_group_id)
  e.*
from public.events e
order by e.event_group_id, e.created_at desc, e.id desc;

-- ============================================================================
-- REWARDS LEDGER & REDEMPTION CATALOG
-- ============================================================================
create table if not exists public.reward_ledger (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references auth.users(id) on delete cascade,
  brand_id uuid references public.brands(id) on delete set null,
  event_id uuid references public.events(id) on delete set null,
  points_delta integer not null,
  description text not null,
  created_at timestamptz not null default now()
);

create table if not exists public.reward_offers (
  id uuid primary key default gen_random_uuid(),
  brand_id uuid references public.brands(id) on delete cascade,
  title text not null,
  subtitle text not null,
  points_cost integer not null check (points_cost > 0),
  active boolean not null default true,
  created_at timestamptz not null default now()
);

create table if not exists public.reward_redemptions (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references auth.users(id) on delete cascade,
  offer_id uuid not null references public.reward_offers(id) on delete cascade,
  points_spent integer not null,
  voucher_code text not null,
  created_at timestamptz not null default now()
);

-- ============================================================================
-- COMMUNITY: FOLLOWS, BLOCKS, POSTS, MEDIA, LIKES, REPORTS, LEADERBOARD
-- ============================================================================
create table if not exists public.follows (
  follower_id uuid not null references auth.users(id) on delete cascade,
  followee_id uuid not null references auth.users(id) on delete cascade,
  created_at timestamptz not null default now(),
  primary key (follower_id, followee_id),
  check (follower_id <> followee_id)
);

create table if not exists public.blocks (
  blocker_id uuid not null references auth.users(id) on delete cascade,
  blocked_id uuid not null references auth.users(id) on delete cascade,
  created_at timestamptz not null default now(),
  primary key (blocker_id, blocked_id),
  check (blocker_id <> blocked_id)
);

create table if not exists public.posts (
  id uuid primary key default gen_random_uuid(),
  author_id uuid not null references auth.users(id) on delete cascade,
  text text not null,
  original_text text,
  event_id uuid references public.events(id) on delete set null,
  status public.post_status not null default 'published',
  edited_at timestamptz,
  created_at timestamptz not null default now()
);

create table if not exists public.post_media (
  id uuid primary key default gen_random_uuid(),
  post_id uuid not null references public.posts(id) on delete cascade,
  storage_key text not null,
  hash text not null,
  is_blurred boolean not null default false,
  created_at timestamptz not null default now()
);

create table if not exists public.post_likes (
  post_id uuid not null references public.posts(id) on delete cascade,
  user_id uuid not null references auth.users(id) on delete cascade,
  created_at timestamptz not null default now(),
  primary key (post_id, user_id)
);

create table if not exists public.reports (
  id uuid primary key default gen_random_uuid(),
  report_code text not null default ('REP-' || floor(100 + random()*899)::int::text),
  reporter_id uuid references auth.users(id) on delete set null,
  target_type public.report_target_type not null,
  target_id uuid not null,
  reason text not null,
  status public.report_status not null default 'pending',
  resolved_by uuid references auth.users(id),
  resolution_note text,
  created_at timestamptz not null default now(),
  resolved_at timestamptz
);

create table if not exists public.leaderboard_snapshots (
  period text not null, -- e.g. '2026-12'
  user_id uuid not null references auth.users(id) on delete cascade,
  score numeric(10,3) not null,
  verified_count integer not null default 0,
  rank integer not null,
  computed_at timestamptz not null default now(),
  primary key (period, user_id)
);

create table if not exists public.notifications (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references auth.users(id) on delete cascade,
  kind text not null, -- 'verified' | 'follow' | 'warning' | 'rejected'
  title text not null,
  body text not null default '',
  ref_id uuid,
  is_read boolean not null default false,
  created_at timestamptz not null default now()
);

-- ============================================================================
-- INTEGRATIONS, FEATURE FLAGS & IMMUTABLE AUDIT LOG
-- ============================================================================
create table if not exists public.brand_integrations (
  id uuid primary key default gen_random_uuid(),
  brand_id uuid not null references public.brands(id) on delete cascade,
  provider text not null, -- 'shopify' | 'sap_erp' | 'crm_webhook'
  status text not null default 'available', -- 'connected' | 'available'
  config_summary text not null default '',
  updated_at timestamptz not null default now(),
  unique(brand_id, provider)
);

create table if not exists public.brand_api_keys (
  id uuid primary key default gen_random_uuid(),
  brand_id uuid not null references public.brands(id) on delete cascade,
  label text not null default 'Production API key',
  key_prefix text not null,
  key_hash text not null,
  last_used_at timestamptz,
  revoked_at timestamptz,
  created_at timestamptz not null default now()
);

create table if not exists public.feature_flags (
  id uuid primary key default gen_random_uuid(),
  flag_key text not null,
  name text not null,
  description text not null,
  brand_id uuid references public.brands(id) on delete cascade,
  enabled boolean not null default true,
  updated_by uuid references auth.users(id),
  updated_at timestamptz not null default now(),
  unique(flag_key, brand_id)
);

create table if not exists public.audit_logs (
  id uuid primary key default gen_random_uuid(),
  actor_id uuid references auth.users(id) on delete set null,
  actor_label text not null,
  category text not null, -- 'Emission factor' | 'Fraud decision' | 'Moderation' | 'Feature flag' | 'Brand approval' | 'Data access'
  action text not null,
  target text not null,
  change_summary text not null,
  reason text not null default '',
  created_at timestamptz not null default now()
);
