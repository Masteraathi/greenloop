-- GreenLoop: Enable Supabase Realtime Postgres Changes publication
-- Adds live tables for Admin Queues (Brand & Platform) and Consumer Feed/Status.

do $$
declare
  tbl text;
  realtime_tables text[] := array[
    'events',
    'products',
    'brands',
    'reports',
    'audit_logs',
    'emission_factors',
    'feature_flags',
    'posts',
    'post_likes',
    'notifications',
    'reward_ledger',
    'reward_offers',
    'follows'
  ];
begin
  foreach tbl in array realtime_tables
  loop
    if not exists (
      select 1
      from pg_publication_tables
      where pubname = 'supabase_realtime'
        and schemaname = 'public'
        and tablename = tbl
    ) then
      execute format('alter publication supabase_realtime add table public.%I', tbl);
    end if;
  end loop;
end $$;
