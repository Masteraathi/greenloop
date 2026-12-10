-- GreenLoop: Database Input Bounds & Security Hardening
-- 1. Enforce strict platform-admin check and YYYY-MM format in compute_monthly_leaderboard.
-- 2. Add bounded length constraints on user-controlled text columns.

create or replace function public.compute_monthly_leaderboard(p_period text default to_char(now(), 'YYYY-MM'))
returns integer
language plpgsql security definer set search_path = public
as $$
declare
  v_uid uuid := auth.uid();
  v_start timestamptz;
  v_end timestamptz;
  v_rows integer;
begin
  if v_uid is null or not public.is_platform_admin(v_uid) then
    raise exception 'Platform admin required to recompute leaderboard';
  end if;

  if p_period is null or p_period !~ '^\d{4}-(0[1-9]|1[0-2])$' then
    raise exception 'Invalid leaderboard period format (expected YYYY-MM)';
  end if;

  v_start := to_timestamp(p_period || '-01', 'YYYY-MM-DD');
  v_end := (v_start + interval '1 month');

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

do $$
begin
  if not exists (select 1 from pg_constraint where conname = 'chk_profiles_display_name_len') then
    alter table public.profiles add constraint chk_profiles_display_name_len check (char_length(display_name) <= 100);
  end if;
  if not exists (select 1 from pg_constraint where conname = 'chk_profiles_bio_len') then
    alter table public.profiles add constraint chk_profiles_bio_len check (char_length(bio) <= 500);
  end if;
  if not exists (select 1 from pg_constraint where conname = 'chk_posts_text_len') then
    alter table public.posts add constraint chk_posts_text_len check (char_length(text) between 1 and 2000);
  end if;
  if not exists (select 1 from pg_constraint where conname = 'chk_reports_reason_len') then
    alter table public.reports add constraint chk_reports_reason_len check (char_length(reason) between 3 and 500);
  end if;
  if not exists (select 1 from pg_constraint where conname = 'chk_products_name_len') then
    alter table public.products add constraint chk_products_name_len check (char_length(name) between 1 and 160);
  end if;
end $$;
