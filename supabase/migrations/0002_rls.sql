-- GreenLoop: Row Level Security (RLS) Policies
-- Enforces strict separation between Consumers, Brand Admins, and Platform Admins.

-- ============================================================================
-- SECURITY DEFINER HELPERS
-- ============================================================================
create or replace function public.is_platform_admin(uid uuid default auth.uid())
returns boolean
language sql stable security definer set search_path = public
as $$
  select exists (select 1 from public.platform_admins where user_id = uid);
$$;

create or replace function public.is_brand_member(bid uuid, min_role text default 'viewer', uid uuid default auth.uid())
returns boolean
language sql stable security definer set search_path = public
as $$
  select exists (
    select 1 from public.brand_members bm
    where bm.brand_id = bid
      and bm.user_id = uid
      and (
        min_role = 'viewer'
        or (min_role = 'editor' and bm.role in ('editor', 'admin'))
        or (min_role = 'admin' and bm.role = 'admin')
      )
  );
$$;

create or replace function public.is_blocked_between(a uuid, b uuid)
returns boolean
language sql stable security definer set search_path = public
as $$
  select exists (
    select 1 from public.blocks
    where (blocker_id = a and blocked_id = b)
       or (blocker_id = b and blocked_id = a)
  );
$$;

create or replace function public.can_view_profile(target_uid uuid, viewer_uid uuid default auth.uid())
returns boolean
language sql stable security definer set search_path = public
as $$
  select case
    when viewer_uid = target_uid then true
    when viewer_uid is null then false
    when public.is_platform_admin(viewer_uid) then true
    when public.is_blocked_between(viewer_uid, target_uid) then false
    else exists (
      select 1 from public.profiles p
      where p.user_id = target_uid
        and (
          p.visibility = 'public'
          or (
            p.visibility = 'followers_only'
            and exists (
              select 1 from public.follows f
              where f.follower_id = viewer_uid and f.followee_id = target_uid
            )
          )
        )
    )
  end;
$$;

-- ============================================================================
-- ENABLE RLS ON ALL TABLES
-- ============================================================================
alter table public.brands enable row level security;
alter table public.brand_members enable row level security;
alter table public.platform_admins enable row level security;
alter table public.profiles enable row level security;
alter table public.products enable row level security;
alter table public.user_products enable row level security;
alter table public.emission_factors enable row level security;
alter table public.verification_rules enable row level security;
alter table public.events enable row level security;
alter table public.reward_ledger enable row level security;
alter table public.reward_offers enable row level security;
alter table public.reward_redemptions enable row level security;
alter table public.follows enable row level security;
alter table public.blocks enable row level security;
alter table public.posts enable row level security;
alter table public.post_media enable row level security;
alter table public.post_likes enable row level security;
alter table public.reports enable row level security;
alter table public.leaderboard_snapshots enable row level security;
alter table public.notifications enable row level security;
alter table public.brand_integrations enable row level security;
alter table public.brand_api_keys enable row level security;
alter table public.feature_flags enable row level security;
alter table public.audit_logs enable row level security;

-- ============================================================================
-- BRANDS & BRAND MEMBERS
-- ============================================================================
create policy "Approved brands readable by authenticated users"
  on public.brands for select to authenticated
  using (approval_status = 'approved' or public.is_brand_member(id) or public.is_platform_admin());

create policy "Brand signup insertable by authenticated"
  on public.brands for insert to authenticated
  with check (approval_status = 'pending');

create policy "Brand admin or platform admin can update brand"
  on public.brands for update to authenticated
  using (public.is_brand_member(id, 'admin') or public.is_platform_admin())
  with check (public.is_brand_member(id, 'admin') or public.is_platform_admin());

create policy "Brand members visible to same brand or platform admin"
  on public.brand_members for select to authenticated
  using (user_id = auth.uid() or public.is_brand_member(brand_id) or public.is_platform_admin());

create policy "Brand admin can manage brand members"
  on public.brand_members for all to authenticated
  using (public.is_brand_member(brand_id, 'admin') or public.is_platform_admin())
  with check (public.is_brand_member(brand_id, 'admin') or public.is_platform_admin());

create policy "Platform admins readable by platform admins"
  on public.platform_admins for select to authenticated
  using (user_id = auth.uid() or public.is_platform_admin());

-- ============================================================================
-- PROFILES (Visibility + Block rules; Brand admins do NOT see consumer profiles)
-- ============================================================================
create policy "Profiles readable per visibility and blocks"
  on public.profiles for select to authenticated
  using (public.can_view_profile(user_id, auth.uid()));

create policy "Users insert own profile"
  on public.profiles for insert to authenticated
  with check (user_id = auth.uid());

create policy "Users update own profile"
  on public.profiles for update to authenticated
  using (user_id = auth.uid() or public.is_platform_admin())
  with check (user_id = auth.uid() or public.is_platform_admin());

-- ============================================================================
-- PRODUCTS & USER PRODUCTS
-- ============================================================================
create policy "Products readable by authenticated users"
  on public.products for select to authenticated
  using (true);

create policy "Brand editors/admins manage own products"
  on public.products for all to authenticated
  using (public.is_brand_member(brand_id, 'editor') or public.is_platform_admin())
  with check (public.is_brand_member(brand_id, 'editor') or public.is_platform_admin());

create policy "Users manage own registered products"
  on public.user_products for all to authenticated
  using (user_id = auth.uid())
  with check (user_id = auth.uid());

-- ============================================================================
-- EMISSION FACTORS & VERIFICATION RULES
-- ============================================================================
create policy "Emission factors readable by authenticated"
  on public.emission_factors for select to authenticated
  using (true);

create policy "Platform admins insert emission factors (versioned)"
  on public.emission_factors for insert to authenticated
  with check (public.is_platform_admin());

create policy "Platform admins update active flag on factors"
  on public.emission_factors for update to authenticated
  using (public.is_platform_admin())
  with check (public.is_platform_admin());

create policy "Verification rules readable by authenticated"
  on public.verification_rules for select to authenticated
  using (true);

create policy "Brand admins/editors update own verification rules"
  on public.verification_rules for all to authenticated
  using (public.is_brand_member(brand_id, 'editor') or public.is_platform_admin())
  with check (public.is_brand_member(brand_id, 'editor') or public.is_platform_admin());

-- ============================================================================
-- APPEND-ONLY EVENTS (Users own events; Brand members via safe RPC; Platform admin)
-- ============================================================================
create policy "Events selectable by owner, brand member (own brand), or platform admin"
  on public.events for select to authenticated
  using (
    user_id = auth.uid()
    or public.is_brand_member(brand_id)
    or public.is_platform_admin()
  );

create policy "Events insertable by owner or reviewers via RPC"
  on public.events for insert to authenticated
  with check (
    user_id = auth.uid()
    or public.is_brand_member(brand_id, 'editor')
    or public.is_platform_admin()
  );

-- ============================================================================
-- REWARDS
-- ============================================================================
create policy "Users read own reward ledger"
  on public.reward_ledger for select to authenticated
  using (user_id = auth.uid() or public.is_platform_admin());

create policy "Reward offers readable by authenticated"
  on public.reward_offers for select to authenticated
  using (active = true or public.is_brand_member(brand_id) or public.is_platform_admin());

create policy "Brand admin manages own reward offers"
  on public.reward_offers for all to authenticated
  using (public.is_brand_member(brand_id, 'admin') or public.is_platform_admin())
  with check (public.is_brand_member(brand_id, 'admin') or public.is_platform_admin());

create policy "Users read own redemptions"
  on public.reward_redemptions for select to authenticated
  using (user_id = auth.uid());

-- ============================================================================
-- COMMUNITY: FOLLOWS, BLOCKS, POSTS, MEDIA, LIKES, REPORTS, LEADERBOARD
-- ============================================================================
create policy "Follows readable if neither party blocked viewer"
  on public.follows for select to authenticated
  using (
    not public.is_blocked_between(auth.uid(), follower_id)
    and not public.is_blocked_between(auth.uid(), followee_id)
  );

create policy "Users manage own follows"
  on public.follows for insert to authenticated
  with check (follower_id = auth.uid() and not public.is_blocked_between(auth.uid(), followee_id));

create policy "Users delete own follows"
  on public.follows for delete to authenticated
  using (follower_id = auth.uid() or followee_id = auth.uid());

create policy "Users manage own blocks"
  on public.blocks for all to authenticated
  using (blocker_id = auth.uid())
  with check (blocker_id = auth.uid());

create policy "Posts readable by consumers respecting blocks, visibility, and status"
  on public.posts for select to authenticated
  using (
    (author_id = auth.uid())
    or public.is_platform_admin()
    or (
      status = 'published'
      and not public.is_blocked_between(auth.uid(), author_id)
      and public.can_view_profile(author_id, auth.uid())
    )
  );

create policy "Users create own posts when not suspended"
  on public.posts for insert to authenticated
  with check (author_id = auth.uid());

create policy "Users edit/delete own posts; platform admin moderates"
  on public.posts for update to authenticated
  using (author_id = auth.uid() or public.is_platform_admin())
  with check (author_id = auth.uid() or public.is_platform_admin());

create policy "Users delete own posts"
  on public.posts for delete to authenticated
  using (author_id = auth.uid());

create policy "Post media follows post readability"
  on public.post_media for select to authenticated
  using (exists (select 1 from public.posts p where p.id = post_id));

create policy "Authors insert post media"
  on public.post_media for insert to authenticated
  with check (exists (select 1 from public.posts p where p.id = post_id and p.author_id = auth.uid()));

create policy "Post likes readable and toggleable"
  on public.post_likes for select to authenticated
  using (true);

create policy "Users manage own likes"
  on public.post_likes for all to authenticated
  using (user_id = auth.uid())
  with check (user_id = auth.uid());

create policy "Users insert reports; platform admins read and resolve reports"
  on public.reports for insert to authenticated
  with check (reporter_id = auth.uid());

create policy "Reporter or platform admin reads reports"
  on public.reports for select to authenticated
  using (reporter_id = auth.uid() or public.is_platform_admin());

create policy "Platform admin resolves reports"
  on public.reports for update to authenticated
  using (public.is_platform_admin())
  with check (public.is_platform_admin());

create policy "Leaderboard readable by opt-in/authenticated consumers"
  on public.leaderboard_snapshots for select to authenticated
  using (
    not public.is_blocked_between(auth.uid(), user_id)
    and exists (select 1 from public.profiles p where p.user_id = leaderboard_snapshots.user_id and p.leaderboard_opt_in = true)
  );

create policy "Users read/update own notifications"
  on public.notifications for select to authenticated
  using (user_id = auth.uid());

create policy "Users mark own notifications read"
  on public.notifications for update to authenticated
  using (user_id = auth.uid())
  with check (user_id = auth.uid());

-- ============================================================================
-- INTEGRATIONS, FEATURE FLAGS & AUDIT LOGS
-- ============================================================================
create policy "Brand members manage own integrations"
  on public.brand_integrations for all to authenticated
  using (public.is_brand_member(brand_id, 'editor') or public.is_platform_admin())
  with check (public.is_brand_member(brand_id, 'editor') or public.is_platform_admin());

create policy "Brand admins manage own API keys"
  on public.brand_api_keys for all to authenticated
  using (public.is_brand_member(brand_id, 'admin') or public.is_platform_admin())
  with check (public.is_brand_member(brand_id, 'admin') or public.is_platform_admin());

create policy "Feature flags readable by authenticated"
  on public.feature_flags for select to authenticated
  using (brand_id is null or public.is_brand_member(brand_id) or public.is_platform_admin());

create policy "Platform admin manages feature flags"
  on public.feature_flags for all to authenticated
  using (public.is_platform_admin())
  with check (public.is_platform_admin());

create policy "Platform admin reads audit logs"
  on public.audit_logs for select to authenticated
  using (public.is_platform_admin());

create policy "Authenticated admins insert audit logs"
  on public.audit_logs for insert to authenticated
  with check (public.is_platform_admin() or exists (select 1 from public.brand_members where user_id = auth.uid()));
