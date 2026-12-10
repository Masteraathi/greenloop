create or replace function public.compute_monthly_leaderboard(p_period text default to_char(now(), 'YYYY-MM'))
returns integer
language plpgsql security definer set search_path = public
as $$
declare
  v_uid uuid := auth.uid();
  v_start timestamptz := to_timestamp(p_period || '-01', 'YYYY-MM-DD');
  v_end timestamptz := (to_timestamp(p_period || '-01', 'YYYY-MM-DD') + interval '1 month');
  v_rows integer;
begin
  if v_uid is not null and not public.is_platform_admin(v_uid) then
    raise exception 'Platform admin required to recompute leaderboard';
  end if;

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

revoke execute on function public.calculate_avoided_co2e(public.action_type, numeric, jsonb) from public, anon;
revoke execute on function public.can_view_profile(uuid, uuid) from public, anon;
revoke execute on function public.cleanup_follows_on_block() from public, anon, authenticated;
revoke execute on function public.compute_monthly_leaderboard(text) from public, anon;
revoke execute on function public.enforce_follow_rules() from public, anon, authenticated;
revoke execute on function public.enqueue_auto_filtered_post() from public, anon, authenticated;
revoke execute on function public.export_my_data() from public, anon;
revoke execute on function public.get_brand_dashboard_summary(uuid) from public, anon;
revoke execute on function public.get_brand_esg_report(uuid, timestamptz, timestamptz) from public, anon;
revoke execute on function public.get_brand_verification_queue(uuid) from public, anon;
revoke execute on function public.get_consumer_feed(integer, integer, text) from public, anon;
revoke execute on function public.get_platform_fraud_queue() from public, anon;
revoke execute on function public.get_platform_health() from public, anon;
revoke execute on function public.has_verified_badge(uuid) from public, anon;
revoke execute on function public.is_blocked_between(uuid, uuid) from public, anon;
revoke execute on function public.is_brand_member(uuid, text, uuid) from public, anon;
revoke execute on function public.is_platform_admin(uuid) from public, anon;
revoke execute on function public.moderate_new_post() from public, anon, authenticated;
revoke execute on function public.prevent_mutation() from public, anon, authenticated;
revoke execute on function public.publish_emission_factor_version(text, jsonb, text) from public, anon;
revoke execute on function public.redeem_reward_offer(uuid) from public, anon;
revoke execute on function public.resolve_moderation_report(uuid, public.report_status, text) from public, anon;
revoke execute on function public.review_brand_application(uuid, public.brand_approval_status, text) from public, anon;
revoke execute on function public.review_event(uuid, public.event_status, text, boolean) from public, anon;
revoke execute on function public.submit_action_event(uuid, public.action_type, integer, text, text, text, boolean, jsonb) from public, anon;
revoke execute on function public.toggle_feature_flag(uuid, boolean, text) from public, anon;
