-- GreenLoop: Server-Side Domain Logic, Formulas, Anti-Fraud, Triggers & RPCs
-- Implements Sections 3, 4.2, and 5 of GreenLoop Project Structure (v3)

-- ============================================================================
-- 1. APPEND-ONLY ENFORCEMENT FOR EVENTS AND AUDIT LOGS
-- ============================================================================
create or replace function public.prevent_mutation()
returns trigger
language plpgsql
set search_path = public
as $$
begin
  raise exception 'Table % is append-only; updates and deletes are forbidden', tg_table_name;
end;
$$;

drop trigger if exists trg_events_append_only on public.events;
create trigger trg_events_append_only
  before update or delete on public.events
  for each row execute function public.prevent_mutation();

drop trigger if exists trg_audit_logs_append_only on public.audit_logs;
create trigger trg_audit_logs_append_only
  before update or delete on public.audit_logs
  for each row execute function public.prevent_mutation();

-- ============================================================================
-- 2. ANTI-SPAM FOLLOW LIMIT (MAX 500 FOLLOWS PER DAY) & BLOCK CLEANUP
-- ============================================================================
create or replace function public.enforce_follow_rules()
returns trigger
language plpgsql security definer set search_path = public
as $$
declare
  daily_count integer;
begin
  if public.is_blocked_between(new.follower_id, new.followee_id) then
    raise exception 'Cannot follow a blocked user';
  end if;

  select count(*) into daily_count
  from public.follows
  where follower_id = new.follower_id
    and created_at >= date_trunc('day', now());

  if daily_count >= 500 then
    raise exception 'Daily follow limit of 500 reached';
  end if;

  insert into public.notifications (user_id, kind, title, body, ref_id)
  select
    new.followee_id,
    'follow',
    coalesce((select display_name from public.profiles where user_id = new.follower_id), 'Someone') || ' started following you',
    '',
    new.follower_id;

  return new;
end;
$$;

drop trigger if exists trg_follows_enforce on public.follows;
create trigger trg_follows_enforce
  before insert on public.follows
  for each row execute function public.enforce_follow_rules();

create or replace function public.cleanup_follows_on_block()
returns trigger
language plpgsql security definer set search_path = public
as $$
begin
  delete from public.follows
  where (follower_id = new.blocker_id and followee_id = new.blocked_id)
     or (follower_id = new.blocked_id and followee_id = new.blocker_id);
  return new;
end;
$$;

drop trigger if exists trg_block_cleanup on public.blocks;
create trigger trg_block_cleanup
  after insert on public.blocks
  for each row execute function public.cleanup_follows_on_block();

-- ============================================================================
-- 3. AUTO-FILTER & MODERATION ON POSTS / HANDLES
-- ============================================================================
create or replace function public.contains_blocked_words(txt text)
returns boolean
language sql immutable
set search_path = public
as $$
  select lower(coalesce(txt, '')) ~ '(free crypto|guaranteed 1000kg|spam_link|scam_offer|buy followers|fake proof)';
$$;

create or replace function public.moderate_new_post()
returns trigger
language plpgsql security definer set search_path = public
as $$
declare
  susp_until timestamptz;
begin
  select suspended_until into susp_until
  from public.profiles where user_id = new.author_id;

  if susp_until is not null and susp_until > now() then
    raise exception 'Posting suspended until % due to repeat upheld reports', susp_until;
  end if;

  if new.original_text is null then
    new.original_text := new.text;
  end if;

  if public.contains_blocked_words(new.text) then
    new.status := 'hidden';
  end if;

  return new;
end;
$$;

drop trigger if exists trg_posts_before_insert on public.posts;
create trigger trg_posts_before_insert
  before insert on public.posts
  for each row execute function public.moderate_new_post();

create or replace function public.enqueue_auto_filtered_post()
returns trigger
language plpgsql security definer set search_path = public
as $$
begin
  if new.status = 'hidden' then
    insert into public.reports (reporter_id, target_type, target_id, reason, status)
    values (null, 'post', new.id, 'Auto-filter word match on publish', 'pending');
  end if;
  return new;
end;
$$;

drop trigger if exists trg_posts_after_insert on public.posts;
create trigger trg_posts_after_insert
  after insert on public.posts
  for each row execute function public.enqueue_auto_filtered_post();

-- ============================================================================
-- 4. CARBON AVOIDED EMISSIONS FORMULA (Section 5.1)
-- ============================================================================
create or replace function public.calculate_avoided_co2e(
  p_action public.action_type,
  p_embodied_co2e numeric,
  p_inputs jsonb,
  out co2e_kg numeric,
  out factor_ver text
)
language plpgsql stable security definer set search_path = public
as $$
declare
  v_grid numeric := 0.70;
  v_repair_share numeric := 0.15;
  v_fast_factor numeric := 0.21;
  v_slow_factor numeric := 0.06;
  v_virgin numeric := 3.20;
  v_recycled numeric := 0.90;
  v_raw numeric := 0;
  v_kwh_hot numeric;
  v_kwh_cold numeric;
  v_weight numeric;
  v_distance numeric;
  v_recovered numeric;
begin
  select coalesce(max(version), 'v2026.1') into factor_ver
  from public.emission_factors where is_active = true;

  select coalesce((select value from public.emission_factors where factor_key = 'grid:IN' and is_active = true limit 1), 0.70) into v_grid;
  select coalesce((select value from public.emission_factors where factor_key = 'repair:share_default' and is_active = true limit 1), 0.15) into v_repair_share;
  select coalesce((select value from public.emission_factors where factor_key = 'transport:fast_air_van' and is_active = true limit 1), 0.21) into v_fast_factor;
  select coalesce((select value from public.emission_factors where factor_key = 'transport:slow_rail_sea' and is_active = true limit 1), 0.06) into v_slow_factor;
  select coalesce((select value from public.emission_factors where factor_key = 'material:virgin_avg' and is_active = true limit 1), 3.20) into v_virgin;
  select coalesce((select value from public.emission_factors where factor_key = 'material:recycled_avg' and is_active = true limit 1), 0.90) into v_recycled;

  if p_action = 'cold_wash' then
    v_kwh_hot := coalesce((p_inputs->>'kwh_hot')::numeric, 1.40);
    v_kwh_cold := coalesce((p_inputs->>'kwh_cold')::numeric, 0.35);
    v_raw := (v_kwh_hot - v_kwh_cold) * v_grid;
  elsif p_action = 'repair' then
    v_repair_share := coalesce((p_inputs->>'repair_share')::numeric, v_repair_share);
    v_raw := coalesce(p_embodied_co2e, 0) * (1 - v_repair_share) * 0.034; -- amortized lifecycle saving
    -- If explicit direct embodied calculation mode is requested:
    if (p_inputs->>'full_embodied_mode')::boolean is true then
      v_raw := coalesce(p_embodied_co2e, 0) * (1 - v_repair_share);
    end if;
  elsif p_action = 'slow_delivery' then
    v_weight := coalesce((p_inputs->>'weight_kg')::numeric, 12.0);
    v_distance := coalesce((p_inputs->>'distance_km')::numeric, 450.0);
    v_raw := (v_weight / 1000.0 * v_distance) * (v_fast_factor - v_slow_factor);
  elsif p_action = 'return' then
    v_recovered := coalesce((p_inputs->>'recovered_kg')::numeric, 6.3);
    v_raw := v_recovered * (v_virgin - v_recycled);
  end if;

  co2e_kg := round(greatest(0::numeric, v_raw), 3);
end;
$$;

-- ============================================================================
-- 5. SUBMIT ACTION EVENT RPC (Consumer app -> Backend calculation + anti-fraud)
-- ============================================================================
create or replace function public.submit_action_event(
  p_product_id uuid,
  p_action_type public.action_type,
  p_tier integer,
  p_proof_storage_key text default null,
  p_proof_sha256 text default null,
  p_proof_mime text default null,
  p_proof_is_blurred boolean default false,
  p_inputs jsonb default '{}'::jsonb
)
returns public.events
language plpgsql security definer set search_path = public
as $$
declare
  v_uid uuid := auth.uid();
  v_prod public.products%rowtype;
  v_brand public.brands%rowtype;
  v_rule public.verification_rules%rowtype;
  v_co2e numeric;
  v_factor_ver text;
  v_base_pts integer;
  v_mult numeric;
  v_pts integer;
  v_status public.event_status := 'pending';
  v_flag_reason text := null;
  v_dup_count integer := 0;
  v_daily_count integer := 0;
  v_repeat_prod integer := 0;
  v_month_co2e numeric := 0;
  v_brand_spent integer := 0;
  v_code text;
  v_inserted public.events%rowtype;
begin
  if v_uid is null then
    raise exception 'Authentication required';
  end if;

  select * into v_prod from public.products where id = p_product_id;
  if not found then
    raise exception 'Product not found';
  end if;

  select * into v_brand from public.brands where id = v_prod.brand_id;

  -- Ensure product is registered to consumer's My Products
  insert into public.user_products (user_id, product_id, registered_via)
  values (v_uid, p_product_id, 'QR')
  on conflict (user_id, product_id) do nothing;

  -- Increment QR scan counter
  update public.products set qr_scan_count = qr_scan_count + 1 where id = p_product_id;

  -- Calculate avoided CO2e server-side
  select co2e_kg, factor_ver into v_co2e, v_factor_ver
  from public.calculate_avoided_co2e(p_action_type, v_prod.embodied_co2e_kg, p_inputs);

  -- Lookup brand verification rule
  select * into v_rule from public.verification_rules
  where brand_id = v_prod.brand_id and action_type = p_action_type;

  v_base_pts := coalesce(v_rule.base_points,
    case p_action_type
      when 'repair' then 50
      when 'return' then 20
      when 'cold_wash' then 10
      when 'slow_delivery' then 5
    end
  );

  v_mult := case p_tier
    when 1 then 0.25
    when 2 then 0.75
    when 3 then 1.00
    else 0.25
  end;

  v_pts := round(v_base_pts * v_mult);

  -- Anti-Fraud Checks (Section 5.4)
  -- 1. Duplicate proof SHA-256 hash
  if p_proof_sha256 is not null and length(trim(p_proof_sha256)) > 0 then
    select count(*) into v_dup_count
    from public.latest_events
    where proof_sha256 = p_proof_sha256
      and status in ('pending', 'verified', 'flagged');
    if v_dup_count > 0 then
      v_status := 'flagged';
      v_flag_reason := 'Duplicate proof SHA-256 hash detected';
    end if;
  end if;

  -- 2. Velocity rule: > 3 actions/day OR same product logged twice in 30 days
  if v_status <> 'flagged' then
    select count(*) into v_daily_count
    from public.latest_events
    where user_id = v_uid
      and created_at >= date_trunc('day', now())
      and status in ('pending', 'verified');

    select count(*) into v_repeat_prod
    from public.latest_events
    where user_id = v_uid
      and product_id = p_product_id
      and action_type = p_action_type
      and created_at >= now() - interval '30 days'
      and status in ('pending', 'verified');

    if v_daily_count >= 3 then
      v_status := 'flagged';
      v_flag_reason := 'Velocity trigger: more than 3 actions in 24h';
    elsif v_repeat_prod >= 1 then
      v_status := 'flagged';
      v_flag_reason := 'Velocity trigger: same product action logged within 30 days';
    end if;
  end if;

  -- 3. Monthly cap per user per action (kg CO2e)
  select coalesce(sum(co2e_saved_kg), 0) into v_month_co2e
  from public.latest_events
  where user_id = v_uid
    and action_type = p_action_type
    and status = 'verified'
    and created_at >= date_trunc('month', now());

  if (v_month_co2e + v_co2e) > coalesce(v_brand.monthly_user_co2e_cap, 50) then
    v_co2e := greatest(0, coalesce(v_brand.monthly_user_co2e_cap, 50) - v_month_co2e);
  end if;

  -- 4. Brand monthly reward budget cap
  select coalesce(sum(points_awarded), 0) into v_brand_spent
  from public.latest_events
  where brand_id = v_prod.brand_id
    and status = 'verified'
    and created_at >= date_trunc('month', now());

  if v_brand.pause_rewards_on_budget and (v_brand_spent + v_pts) > v_brand.monthly_points_budget then
    v_pts := greatest(0, v_brand.monthly_points_budget - v_brand_spent);
  end if;

  -- Auto-verify Tier 1 self-reported (no proof) or auto-tier2 if rule allows & not flagged
  if v_status = 'pending' and p_tier = 1 then
    v_status := 'verified';
  end if;

  v_code := '#GL-' || floor(1000 + random() * 8999)::int::text;

  insert into public.events (
    event_code, user_id, brand_id, product_id, action_type, tier, status,
    flag_reason, proof_storage_key, proof_sha256, proof_mime, proof_is_blurred,
    co2e_saved_kg, factor_version, points_awarded, inputs_json
  )
  values (
    v_code, v_uid, v_prod.brand_id, p_product_id, p_action_type, p_tier, v_status,
    v_flag_reason, p_proof_storage_key, p_proof_sha256, p_proof_mime, p_proof_is_blurred,
    v_co2e, v_factor_ver,
    case when v_status = 'verified' then v_pts else 0 end,
    p_inputs
  )
  returning * into v_inserted;

  if v_status = 'verified' and v_pts > 0 then
    insert into public.reward_ledger (user_id, brand_id, event_id, points_delta, description)
    values (v_uid, v_prod.brand_id, v_inserted.id, v_pts, initcap(replace(p_action_type::text, '_', ' ')) || ' • ' || v_prod.name);
  end if;

  if v_status = 'flagged' then
    insert into public.notifications (user_id, kind, title, body, ref_id)
    values (v_uid, 'warning', v_prod.name || ' proof flagged for review', coalesce(v_flag_reason, 'Needs clearer proof'), v_inserted.id);
  end if;

  return v_inserted;
end;
$$;

-- ============================================================================
-- 6. BRAND / PLATFORM ADMIN EVENT REVIEW RPC (Append-Only Correction Row)
-- ============================================================================
create or replace function public.review_event(
  p_event_group_id uuid,
  p_decision public.event_status, -- 'verified' or 'rejected' or 'flagged'
  p_reason text default null,
  p_confirm_tier3 boolean default false
)
returns public.events
language plpgsql security definer set search_path = public
as $$
declare
  v_uid uuid := auth.uid();
  v_prev public.events%rowtype;
  v_rule public.verification_rules%rowtype;
  v_new_tier integer;
  v_base_pts integer;
  v_mult numeric;
  v_pts integer;
  v_inserted public.events%rowtype;
  v_is_plat boolean;
begin
  v_is_plat := public.is_platform_admin(v_uid);

  select * into v_prev
  from public.latest_events
  where event_group_id = p_event_group_id;

  if not found then
    raise exception 'Event group not found';
  end if;

  if not v_is_plat and not public.is_brand_member(v_prev.brand_id, 'editor', v_uid) then
    raise exception 'Permission denied to review event';
  end if;

  if v_is_plat and (p_reason is null or length(trim(p_reason)) < 3) then
    raise exception 'Platform admin decisions require a logged reason';
  end if;

  v_new_tier := case when p_confirm_tier3 and p_decision = 'verified' then 3 else v_prev.tier end;

  select * into v_rule from public.verification_rules
  where brand_id = v_prev.brand_id and action_type = v_prev.action_type;

  v_base_pts := coalesce(v_rule.base_points,
    case v_prev.action_type
      when 'repair' then 50
      when 'return' then 20
      when 'cold_wash' then 10
      when 'slow_delivery' then 5
    end
  );
  v_mult := case v_new_tier when 1 then 0.25 when 2 then 0.75 else 1.00 end;
  v_pts := case when p_decision = 'verified' then round(v_base_pts * v_mult) else 0 end;

  -- Append a new immutable ledger entry referencing supersedes_event_id
  insert into public.events (
    event_group_id, supersedes_event_id, event_code, user_id, brand_id, product_id,
    action_type, tier, status, flag_reason, rejection_reason,
    proof_storage_key, proof_sha256, proof_mime, proof_is_blurred,
    co2e_saved_kg, factor_version, points_awarded, inputs_json,
    reviewed_by, reviewed_at
  )
  values (
    v_prev.event_group_id, v_prev.id, v_prev.event_code, v_prev.user_id, v_prev.brand_id, v_prev.product_id,
    v_prev.action_type, v_new_tier, p_decision,
    case when p_decision = 'flagged' then coalesce(p_reason, v_prev.flag_reason) else null end,
    case when p_decision = 'rejected' then coalesce(p_reason, 'Rejected by reviewer') else null end,
    v_prev.proof_storage_key, v_prev.proof_sha256, v_prev.proof_mime, v_prev.proof_is_blurred,
    v_prev.co2e_saved_kg, v_prev.factor_version, v_pts, v_prev.inputs_json,
    v_uid, now()
  )
  returning * into v_inserted;

  -- Award delta points if transitioning to verified
  if p_decision = 'verified' and v_pts > coalesce(v_prev.points_awarded, 0) then
    insert into public.reward_ledger (user_id, brand_id, event_id, points_delta, description)
    values (
      v_prev.user_id,
      v_prev.brand_id,
      v_inserted.id,
      v_pts - coalesce(v_prev.points_awarded, 0),
      initcap(replace(v_prev.action_type::text, '_', ' ')) || ' (verified • Tier ' || v_new_tier || ')'
    );

    insert into public.notifications (user_id, kind, title, body, ref_id)
    values (
      v_prev.user_id,
      'verified',
      initcap(replace(v_prev.action_type::text, '_', ' ')) || ' proof verified (+' || (v_pts - coalesce(v_prev.points_awarded, 0)) || ' pts)',
      'Your ' || v_prev.event_code || ' submission is verified.',
      v_inserted.id
    );
  elsif p_decision in ('rejected', 'flagged') then
    insert into public.notifications (user_id, kind, title, body, ref_id)
    values (
      v_prev.user_id,
      case when p_decision = 'rejected' then 'rejected' else 'warning' end,
      v_prev.event_code || ' proof ' || p_decision::text,
      coalesce(p_reason, 'Please upload clearer proof.'),
      v_inserted.id
    );
  end if;

  if v_is_plat then
    insert into public.audit_logs (actor_id, actor_label, category, action, target, change_summary, reason)
    values (
      v_uid,
      coalesce((select display_name from public.platform_admins where user_id = v_uid), 'Platform Admin'),
      'Fraud decision',
      'event.' || p_decision::text,
      v_prev.event_code,
      'Status ' || v_prev.status::text || ' -> ' || p_decision::text,
      coalesce(p_reason, '')
    );
  end if;

  return v_inserted;
end;
$$;

-- ============================================================================
-- 7. MODERATION RESOLUTION RPC (Section 3.3 Repeat Offender Rule)
-- ============================================================================
create or replace function public.resolve_moderation_report(
  p_report_id uuid,
  p_action public.report_status, -- 'upheld' | 'dismissed' | 'warned' | 'restored'
  p_note text
)
returns public.reports
language plpgsql security definer set search_path = public
as $$
declare
  v_uid uuid := auth.uid();
  v_rep public.reports%rowtype;
  v_author_id uuid;
  v_upheld_90d integer;
begin
  if not public.is_platform_admin(v_uid) then
    raise exception 'Platform admin required';
  end if;
  if p_note is null or length(trim(p_note)) < 3 then
    raise exception 'Moderation decision requires a logged reason';
  end if;

  update public.reports
  set status = p_action,
      resolved_by = v_uid,
      resolution_note = p_note,
      resolved_at = now()
  where id = p_report_id
  returning * into v_rep;

  if v_rep.target_type = 'post' then
    select author_id into v_author_id from public.posts where id = v_rep.target_id;
    if p_action = 'upheld' then
      update public.posts set status = 'removed' where id = v_rep.target_id;
    elsif p_action = 'restored' then
      update public.posts set status = 'published' where id = v_rep.target_id;
    end if;
  elsif v_rep.target_type = 'profile' then
    v_author_id := v_rep.target_id;
  end if;

  -- Repeat offenders: 3 upheld reports in 90 days suspends posting for 30 days
  if p_action = 'upheld' and v_author_id is not null then
    select count(*) into v_upheld_90d
    from public.reports r
    left join public.posts p on r.target_type = 'post' and r.target_id = p.id
    where r.status = 'upheld'
      and r.resolved_at >= now() - interval '90 days'
      and (
        (r.target_type = 'profile' and r.target_id = v_author_id)
        or (r.target_type = 'post' and p.author_id = v_author_id)
      );

    update public.profiles
    set strike_count_90d = v_upheld_90d,
        suspended_until = case when v_upheld_90d >= 3 then now() + interval '30 days' else suspended_until end
    where user_id = v_author_id;
  end if;

  insert into public.audit_logs (actor_id, actor_label, category, action, target, change_summary, reason)
  values (
    v_uid,
    coalesce((select display_name from public.platform_admins where user_id = v_uid), 'Platform Admin'),
    'Moderation',
    'report.' || p_action::text,
    v_rep.report_code,
    'Target ' || v_rep.target_type::text || ' marked ' || p_action::text,
    p_note
  );

  return v_rep;
end;
$$;

-- ============================================================================
-- 8. MONTHLY LEADERBOARD SNAPSHOT JOB (Section 5.3)
-- ============================================================================
create or replace function public.compute_monthly_leaderboard(p_period text default to_char(now(), 'YYYY-MM'))
returns integer
language plpgsql security definer set search_path = public
as $$
declare
  v_start timestamptz := to_timestamp(p_period || '-01', 'YYYY-MM-DD');
  v_end timestamptz := (to_timestamp(p_period || '-01', 'YYYY-MM-DD') + interval '1 month');
  v_rows integer;
begin
  delete from public.leaderboard_snapshots where period = p_period;

  with eligible as (
    select
      le.user_id,
      sum(le.co2e_saved_kg) as score,
      count(*) as verified_count,
      max(le.created_at) as last_verified_at
    from public.latest_events le
    join public.profiles pr on pr.user_id = le.user_id
    where pr.leaderboard_opt_in = true
      and le.status = 'verified'
      and le.created_at >= v_start
      and le.created_at < v_end
      and not exists (
        select 1 from public.latest_events fl
        where fl.user_id = le.user_id and fl.status = 'flagged'
      )
    group by le.user_id
    having count(*) >= 2
  ),
  ranked as (
    select
      user_id,
      round(score, 3) as score,
      verified_count,
      row_number() over (order by score desc, last_verified_at asc) as rnk
    from eligible
  )
  insert into public.leaderboard_snapshots (period, user_id, score, verified_count, rank, computed_at)
  select p_period, user_id, score, verified_count, rnk, now()
  from ranked;

  get diagnostics v_rows = row_count;
  return v_rows;
end;
$$;

-- ============================================================================
-- 9. PRIVACY-SAFE AGGREGATED BRAND RPCS (No consumer PII ever returned)
-- ============================================================================
create or replace function public.get_brand_dashboard_summary(p_brand_id uuid)
returns jsonb
language plpgsql stable security definer set search_path = public
as $$
declare
  v_uid uuid := auth.uid();
  v_total_co2e numeric;
  v_active_users integer;
  v_sku_count integer;
  v_points_spent integer;
  v_budget integer;
  v_actions jsonb;
begin
  if not public.is_brand_member(p_brand_id, 'viewer', v_uid) and not public.is_platform_admin(v_uid) then
    raise exception 'Access denied';
  end if;

  select coalesce(sum(co2e_saved_kg), 0), count(distinct user_id)
  into v_total_co2e, v_active_users
  from public.latest_events
  where brand_id = p_brand_id and status = 'verified';

  select count(*) into v_sku_count from public.products where brand_id = p_brand_id;

  select coalesce(sum(points_awarded), 0) into v_points_spent
  from public.latest_events
  where brand_id = p_brand_id
    and status = 'verified'
    and created_at >= date_trunc('month', now());

  select monthly_points_budget into v_budget from public.brands where id = p_brand_id;

  select coalesce(jsonb_agg(jsonb_build_object(
    'action_type', action_type,
    'count', cnt,
    'co2e_kg', co2e
  )), '[]'::jsonb)
  into v_actions
  from (
    select action_type, count(*) as cnt, round(sum(co2e_saved_kg), 3) as co2e
    from public.latest_events
    where brand_id = p_brand_id and status = 'verified'
    group by action_type
  ) t;

  return jsonb_build_object(
    'verified_co2e_kg', round(v_total_co2e, 1),
    'active_users', v_active_users,
    'sku_count', v_sku_count,
    'reward_spend', v_points_spent,
    'monthly_budget', coalesce(v_budget, 5000),
    'actions', v_actions
  );
end;
$$;

create or replace function public.get_brand_verification_queue(p_brand_id uuid)
returns table (
  event_id uuid,
  event_group_id uuid,
  event_code text,
  action_type public.action_type,
  product_name text,
  product_sku text,
  tier integer,
  status public.event_status,
  proof_sha256 text,
  proof_storage_key text,
  co2e_saved_kg numeric,
  flag_reason text,
  created_at timestamptz
)
language plpgsql stable security definer set search_path = public
as $$
begin
  if not public.is_brand_member(p_brand_id, 'viewer', auth.uid()) and not public.is_platform_admin(auth.uid()) then
    raise exception 'Access denied';
  end if;

  return query
  select
    le.id, le.event_group_id, le.event_code, le.action_type,
    p.name, p.sku, le.tier, le.status, le.proof_sha256,
    le.proof_storage_key, le.co2e_saved_kg, le.flag_reason, le.created_at
  from public.latest_events le
  join public.products p on p.id = le.product_id
  where le.brand_id = p_brand_id
    and le.status in ('pending', 'flagged')
  order by le.created_at desc;
end;
$$;

-- ============================================================================
-- 10. CONSUMER REWARD REDEMPTION & GDPR/DPDP EXPORT / DELETE
-- ============================================================================
create or replace function public.redeem_reward_offer(p_offer_id uuid)
returns public.reward_redemptions
language plpgsql security definer set search_path = public, extensions
as $$
declare
  v_uid uuid := auth.uid();
  v_offer public.reward_offers%rowtype;
  v_balance integer;
  v_code text;
  v_redemption public.reward_redemptions%rowtype;
begin
  if v_uid is null then raise exception 'Authentication required'; end if;
  select * into v_offer from public.reward_offers where id = p_offer_id and active = true;
  if not found then raise exception 'Offer unavailable'; end if;

  select coalesce(sum(points_delta), 0) into v_balance
  from public.reward_ledger where user_id = v_uid;

  if v_balance < v_offer.points_cost then
    raise exception 'Insufficient points balance';
  end if;

  v_code := 'GL-' || upper(substr(encode(gen_random_bytes(4), 'hex'), 1, 8));

  insert into public.reward_redemptions (user_id, offer_id, points_spent, voucher_code)
  values (v_uid, p_offer_id, v_offer.points_cost, v_code)
  returning * into v_redemption;

  insert into public.reward_ledger (user_id, brand_id, points_delta, description)
  values (v_uid, v_offer.brand_id, -v_offer.points_cost, 'Redeemed: ' || v_offer.title);

  return v_redemption;
end;
$$;

create or replace function public.export_my_data()
returns jsonb
language plpgsql stable security definer set search_path = public
as $$
declare
  v_uid uuid := auth.uid();
begin
  if v_uid is null then raise exception 'Authentication required'; end if;
  return jsonb_build_object(
    'exported_at', now(),
    'profile', (select to_jsonb(p) from public.profiles p where p.user_id = v_uid),
    'products', (select coalesce(jsonb_agg(to_jsonb(up)), '[]'::jsonb) from public.user_products up where up.user_id = v_uid),
    'events', (select coalesce(jsonb_agg(to_jsonb(le)), '[]'::jsonb) from public.latest_events le where le.user_id = v_uid),
    'rewards', (select coalesce(jsonb_agg(to_jsonb(rl)), '[]'::jsonb) from public.reward_ledger rl where rl.user_id = v_uid),
    'posts', (select coalesce(jsonb_agg(to_jsonb(po)), '[]'::jsonb) from public.posts po where po.author_id = v_uid)
  );
end;
$$;

create or replace function public.has_verified_badge(p_user_id uuid)
returns boolean
language sql stable security definer set search_path = public
as $$
  select (
    (select count(*) from public.latest_events where user_id = p_user_id and tier in (2, 3) and status = 'verified') >= 3
    and coalesce((select strike_count_90d from public.profiles where user_id = p_user_id), 0) = 0
  );
$$;
