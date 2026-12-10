-- GreenLoop: Unique Case-Insensitive Usernames, 14-Day Edit Cooldown, and Profile Search RPC

alter table public.profiles
  add column if not exists handle_updated_at timestamptz not null default now(),
  add column if not exists handle_customized boolean not null default false;

-- Existing profiles retain created_at as baseline handle_updated_at and are marked initialized
update public.profiles
set handle_updated_at = coalesce(created_at, now()),
    handle_customized = true
where handle_customized = false;

create unique index if not exists idx_profiles_handle_lower_unique
  on public.profiles (lower(handle));

-- Ensure newly signed-up auth users start with handle_customized = false so ProfileSetupScreen
-- can choose their first handle cleanly, then 14-day cooldown applies afterward.
create or replace function public.handle_new_auth_user()
returns trigger
language plpgsql security definer set search_path = public
as $$
declare
  v_raw_handle text;
  v_handle text;
  v_display_name text;
begin
  v_raw_handle := regexp_replace(lower(split_part(coalesce(new.email, 'user'), '@', 1)), '[^a-z0-9_]', '', 'g');
  if length(v_raw_handle) < 3 then
    v_raw_handle := 'member';
  end if;
  v_handle := left(v_raw_handle, 21) || '_' || left(replace(new.id::text, '-', ''), 8);
  v_display_name := coalesce(
    nullif(trim(new.raw_user_meta_data->>'display_name'), ''),
    initcap(replace(split_part(coalesce(new.email, 'Member'), '@', 1), '.', ' '))
  );

  insert into public.profiles (user_id, handle, display_name, visibility, handle_updated_at, handle_customized)
  values (new.id, v_handle, v_display_name, 'private', now(), false)
  on conflict (user_id) do nothing;

  return new;
end;
$$;

revoke execute on function public.handle_new_auth_user() from public, anon, authenticated;

create or replace function public.enforce_profile_handle_rules()
returns trigger
language plpgsql security definer set search_path = public
as $$
declare
  v_next_eligible timestamptz;
begin
  new.handle := lower(trim(coalesce(new.handle, '')));
  if new.handle !~ '^[a-z0-9_]{3,30}$' then
    raise exception 'Username must be 3-30 lowercase letters, numbers, or underscores';
  end if;

  if exists (
    select 1 from public.profiles p
    where lower(p.handle) = new.handle
      and p.user_id <> new.user_id
  ) then
    raise exception 'Username @% is already taken. Please choose another.', new.handle;
  end if;

  if tg_op = 'UPDATE' then
    new.updated_at := now();
    if new.handle is distinct from old.handle then
      v_next_eligible := coalesce(old.handle_updated_at, old.created_at) + interval '14 days';
      if old.handle_customized = true and now() < v_next_eligible then
        raise exception 'Username can only be changed every 14 days (next editable on %)',
          to_char(v_next_eligible at time zone 'UTC', 'YYYY-MM-DD');
      end if;
      new.handle_updated_at := now();
      new.handle_customized := true;
    elsif old.handle_customized = false and new.display_name is distinct from old.display_name then
      -- First onboarding save without changing generated handle still locks initial username
      new.handle_updated_at := now();
      new.handle_customized := true;
    end if;
  end if;

  return new;
end;
$$;

revoke execute on function public.enforce_profile_handle_rules() from public, anon, authenticated;

drop trigger if exists trg_profiles_handle_rules on public.profiles;
create trigger trg_profiles_handle_rules
  before insert or update on public.profiles
  for each row execute function public.enforce_profile_handle_rules();

create or replace function public.search_consumer_profiles(p_query text default '')
returns table (
  user_id uuid,
  display_name text,
  handle text,
  bio text,
  visibility public.profile_visibility,
  followers_count bigint,
  is_following boolean,
  is_follower boolean,
  has_verified_badge boolean
)
language plpgsql stable security definer set search_path = public
as $$
declare
  v_uid uuid := auth.uid();
  v_q text := lower(trim(coalesce(p_query, '')));
begin
  if v_uid is null then
    raise exception 'Authentication required';
  end if;

  return query
  select
    p.user_id,
    p.display_name,
    p.handle,
    coalesce(p.bio, ''),
    p.visibility,
    (select count(*) from public.follows f where f.followee_id = p.user_id) as followers_count,
    exists(select 1 from public.follows f where f.follower_id = v_uid and f.followee_id = p.user_id) as is_following,
    exists(select 1 from public.follows f where f.follower_id = p.user_id and f.followee_id = v_uid) as is_follower,
    public.has_verified_badge(p.user_id) as has_verified_badge
  from public.profiles p
  where p.user_id <> v_uid
    and public.can_view_profile(p.user_id, v_uid)
    and (
      v_q = ''
      or lower(p.handle) like '%' || v_q || '%'
      or lower(p.display_name) like '%' || v_q || '%'
    )
  order by
    case when lower(p.handle) = v_q then 0 when lower(p.handle) like v_q || '%' then 1 else 2 end,
    p.display_name asc
  limit 25;
end;
$$;

revoke execute on function public.search_consumer_profiles(text) from public, anon;
grant execute on function public.search_consumer_profiles(text) to authenticated;
