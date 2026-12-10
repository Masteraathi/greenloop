-- GreenLoop: Auto-create public.profiles on auth.users signup (0008)
-- Ensures email-confirmed users always have a valid profile row on first sign-in.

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

  insert into public.profiles (user_id, handle, display_name, visibility)
  values (new.id, v_handle, v_display_name, 'private')
  on conflict (user_id) do nothing;

  return new;
end;
$$;

revoke execute on function public.handle_new_auth_user() from public, anon, authenticated;

drop trigger if exists on_auth_user_created on auth.users;
create trigger on_auth_user_created
  after insert on auth.users
  for each row execute function public.handle_new_auth_user();

-- Backfill any existing confirmed/pending non-admin auth.users missing a profile row
insert into public.profiles (user_id, handle, display_name, visibility)
select
  u.id,
  left(
    case
      when length(regexp_replace(lower(split_part(coalesce(u.email, 'member'), '@', 1)), '[^a-z0-9_]', '', 'g')) >= 3
      then regexp_replace(lower(split_part(coalesce(u.email, 'member'), '@', 1)), '[^a-z0-9_]', '', 'g')
      else 'member'
    end,
    21
  ) || '_' || left(replace(u.id::text, '-', ''), 8),
  coalesce(
    nullif(trim(u.raw_user_meta_data->>'display_name'), ''),
    initcap(replace(split_part(coalesce(u.email, 'Member'), '@', 1), '.', ' '))
  ),
  'private'
from auth.users u
left join public.profiles p on p.user_id = u.id
left join public.platform_admins pa on pa.user_id = u.id
where p.user_id is null
  and pa.user_id is null
on conflict (user_id) do nothing;
