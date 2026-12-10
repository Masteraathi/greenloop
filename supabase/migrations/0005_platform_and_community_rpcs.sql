-- GreenLoop: Community Feed, Platform Admin, and ESG Reporting RPCs

-- ============================================================================
-- 1. PULL-BASED CONSUMER FEED (Verified posts first, newest first; likes != rank)
-- ============================================================================
create or replace function public.get_consumer_feed(
  p_limit integer default 20,
  p_offset integer default 0,
  p_mode text default 'following' -- 'following' | 'discover'
)
returns table (
  post_id uuid,
  author_id uuid,
  author_display_name text,
  author_handle text,
  author_photo_url text,
  author_has_badge boolean,
  text text,
  edited_at timestamptz,
  created_at timestamptz,
  event_id uuid,
  is_verified_post boolean,
  linked_action_type public.action_type,
  linked_product_name text,
  linked_co2e_kg numeric,
  media_storage_key text,
  like_count bigint,
  liked_by_me boolean
)
language plpgsql stable security definer set search_path = public
as $$
declare
  v_uid uuid := auth.uid();
begin
  return query
  select
    p.id as post_id,
    p.author_id,
    pr.display_name,
    pr.handle,
    pr.photo_url,
    public.has_verified_badge(p.author_id) as author_has_badge,
    p.text,
    p.edited_at,
    p.created_at,
    p.event_id,
    (le.id is not null and le.status = 'verified') as is_verified_post,
    le.action_type as linked_action_type,
    prod.name as linked_product_name,
    le.co2e_saved_kg as linked_co2e_kg,
    (select pm.storage_key from public.post_media pm where pm.post_id = p.id limit 1) as media_storage_key,
    (select count(*) from public.post_likes pl where pl.post_id = p.id) as like_count,
    exists(select 1 from public.post_likes pl where pl.post_id = p.id and pl.user_id = v_uid) as liked_by_me
  from public.posts p
  join public.profiles pr on pr.user_id = p.author_id
  left join public.events le on le.id = p.event_id
  left join public.products prod on prod.id = le.product_id
  where p.status = 'published'
    and not public.is_blocked_between(v_uid, p.author_id)
    and public.can_view_profile(p.author_id, v_uid)
    and (
      p_mode = 'discover'
      or p.author_id = v_uid
      or exists (select 1 from public.follows f where f.follower_id = v_uid and f.followee_id = p.author_id)
    )
  order by
    (case when le.id is not null and le.status = 'verified' then 0 else 1 end) asc,
    p.created_at desc
  limit p_limit offset p_offset;
end;
$$;

-- ============================================================================
-- 2. BRAND ESG REPORT (Scope 3 Category 11 & Category 12)
-- ============================================================================
create or replace function public.get_brand_esg_report(
  p_brand_id uuid,
  p_start timestamptz default date_trunc('quarter', now()),
  p_end timestamptz default now()
)
returns jsonb
language plpgsql stable security definer set search_path = public
as $$
declare
  v_cat11_count integer;
  v_cat11_co2e numeric;
  v_cat12_count integer;
  v_cat12_co2e numeric;
  v_factor_ver text;
begin
  if not public.is_brand_member(p_brand_id, 'viewer', auth.uid()) and not public.is_platform_admin(auth.uid()) then
    raise exception 'Access denied';
  end if;

  select count(*), coalesce(sum(co2e_saved_kg), 0)
  into v_cat11_count, v_cat11_co2e
  from public.latest_events
  where brand_id = p_brand_id
    and status = 'verified'
    and action_type in ('cold_wash', 'slow_delivery', 'repair')
    and created_at between p_start and p_end;

  select count(*), coalesce(sum(co2e_saved_kg), 0)
  into v_cat12_count, v_cat12_co2e
  from public.latest_events
  where brand_id = p_brand_id
    and status = 'verified'
    and action_type = 'return'
    and created_at between p_start and p_end;

  select coalesce(max(factor_version), 'v2026.1') into v_factor_ver
  from public.latest_events where brand_id = p_brand_id;

  return jsonb_build_object(
    'period_start', p_start,
    'period_end', p_end,
    'factor_version', v_factor_ver,
    'audit_status', 'Verified events only',
    'categories', jsonb_build_array(
      jsonb_build_object(
        'category', 'Cat 11 • Use of sold products',
        'actions_label', 'Cold wash, Repair, Slow delivery',
        'verified_actions', v_cat11_count,
        'avoided_co2e_kg', round(v_cat11_co2e, 3),
        'methodology', 'GHG Protocol Scope 3 Cat 11 (verified Tier 1-3)'
      ),
      jsonb_build_object(
        'category', 'Cat 12 • End-of-life treatment',
        'actions_label', 'Return / recycle',
        'verified_actions', v_cat12_count,
        'avoided_co2e_kg', round(v_cat12_co2e, 3),
        'methodology', 'GHG Protocol Scope 3 Cat 12 (virgin vs recycled factor)'
      )
    )
  );
end;
$$;

-- ============================================================================
-- 3. PLATFORM ADMIN RPCS (Fraud Queue, Emission Factors, Brand Approval, Flags)
-- ============================================================================
create or replace function public.get_platform_fraud_queue()
returns table (
  event_id uuid,
  event_group_id uuid,
  event_code text,
  brand_name text,
  product_name text,
  action_type public.action_type,
  status public.event_status,
  flag_reason text,
  proof_sha256 text,
  co2e_saved_kg numeric,
  created_at timestamptz
)
language plpgsql stable security definer set search_path = public
as $$
begin
  if not public.is_platform_admin(auth.uid()) then
    raise exception 'Platform admin required';
  end if;

  return query
  select
    le.id, le.event_group_id, le.event_code,
    b.name, p.name, le.action_type, le.status,
    le.flag_reason, le.proof_sha256, le.co2e_saved_kg, le.created_at
  from public.latest_events le
  join public.brands b on b.id = le.brand_id
  join public.products p on p.id = le.product_id
  where le.status = 'flagged'
  order by le.created_at desc;
end;
$$;

create or replace function public.publish_emission_factor_version(
  p_new_version text,
  p_factors jsonb, -- array of { factor_key, label, scope_unit, value }
  p_reason text
)
returns text
language plpgsql security definer set search_path = public
as $$
declare
  v_uid uuid := auth.uid();
  v_item jsonb;
begin
  if not public.is_platform_admin(v_uid) then
    raise exception 'Platform admin required';
  end if;
  if p_reason is null or length(trim(p_reason)) < 3 then
    raise exception 'Reason required for emission factor update';
  end if;

  update public.emission_factors set is_active = false where is_active = true;

  for v_item in select * from jsonb_array_elements(p_factors) loop
    insert into public.emission_factors (factor_key, label, scope_unit, value, version, is_active, created_by)
    values (
      v_item->>'factor_key',
      v_item->>'label',
      v_item->>'scope_unit',
      (v_item->>'value')::numeric,
      p_new_version,
      true,
      v_uid
    );
  end loop;

  insert into public.audit_logs (actor_id, actor_label, category, action, target, change_summary, reason)
  values (
    v_uid,
    coalesce((select display_name from public.platform_admins where user_id = v_uid), 'Platform Admin'),
    'Emission factor',
    'factors.publish_version',
    p_new_version,
    'Published factor set ' || p_new_version,
    p_reason
  );

  return p_new_version;
end;
$$;

create or replace function public.review_brand_application(
  p_brand_id uuid,
  p_decision public.brand_approval_status,
  p_reason text
)
returns public.brands
language plpgsql security definer set search_path = public
as $$
declare
  v_uid uuid := auth.uid();
  v_brand public.brands%rowtype;
begin
  if not public.is_platform_admin(v_uid) then
    raise exception 'Platform admin required';
  end if;

  update public.brands
  set approval_status = p_decision,
      rejection_note = case when p_decision = 'rejected' then p_reason else null end,
      approved_at = case when p_decision = 'approved' then now() else approved_at end,
      updated_at = now()
  where id = p_brand_id
  returning * into v_brand;

  insert into public.audit_logs (actor_id, actor_label, category, action, target, change_summary, reason)
  values (
    v_uid,
    coalesce((select display_name from public.platform_admins where user_id = v_uid), 'Platform Admin'),
    'Brand approval',
    'brand.' || p_decision::text,
    v_brand.name,
    'Brand status set to ' || p_decision::text,
    coalesce(p_reason, '')
  );

  return v_brand;
end;
$$;

create or replace function public.toggle_feature_flag(
  p_flag_id uuid,
  p_enabled boolean,
  p_reason text default 'Admin toggle'
)
returns public.feature_flags
language plpgsql security definer set search_path = public
as $$
declare
  v_uid uuid := auth.uid();
  v_flag public.feature_flags%rowtype;
begin
  if not public.is_platform_admin(v_uid) then
    raise exception 'Platform admin required';
  end if;

  update public.feature_flags
  set enabled = p_enabled, updated_by = v_uid, updated_at = now()
  where id = p_flag_id
  returning * into v_flag;

  insert into public.audit_logs (actor_id, actor_label, category, action, target, change_summary, reason)
  values (
    v_uid,
    coalesce((select display_name from public.platform_admins where user_id = v_uid), 'Platform Admin'),
    'Feature flag',
    'flag.toggle',
    v_flag.flag_key,
    v_flag.flag_key || ' -> ' || p_enabled::text,
    p_reason
  );

  return v_flag;
end;
$$;

create or replace function public.get_platform_health()
returns jsonb
language plpgsql stable security definer set search_path = public
as $$
begin
  if not public.is_platform_admin(auth.uid()) then
    raise exception 'Platform admin required';
  end if;

  return jsonb_build_object(
    'total_users', (select count(*) from public.profiles),
    'approved_brands', (select count(*) from public.brands where approval_status = 'approved'),
    'pending_brands', (select count(*) from public.brands where approval_status = 'pending'),
    'open_fraud_queue', (select count(*) from public.latest_events where status = 'flagged'),
    'open_moderation_queue', (select count(*) from public.reports where status = 'pending'),
    'verified_events_mtd', (select count(*) from public.latest_events where status = 'verified' and created_at >= date_trunc('month', now())),
    'reward_points_mtd', (select coalesce(sum(points_awarded), 0) from public.latest_events where status = 'verified' and created_at >= date_trunc('month', now()))
  );
end;
$$;
