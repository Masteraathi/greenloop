drop policy if exists "Brand members visible to same brand or platform admin" on public.brand_members;
drop policy if exists "Brand admin can manage brand members" on public.brand_members;
create policy "Brand members visible to same brand or platform admin"
  on public.brand_members for select to authenticated
  using (user_id = (select auth.uid()) or public.is_brand_member(brand_id) or public.is_platform_admin());
create policy "Brand admin inserts brand members"
  on public.brand_members for insert to authenticated
  with check (public.is_brand_member(brand_id, 'admin') or public.is_platform_admin());
create policy "Brand admin updates brand members"
  on public.brand_members for update to authenticated
  using (public.is_brand_member(brand_id, 'admin') or public.is_platform_admin())
  with check (public.is_brand_member(brand_id, 'admin') or public.is_platform_admin());
create policy "Brand admin deletes brand members"
  on public.brand_members for delete to authenticated
  using (public.is_brand_member(brand_id, 'admin') or public.is_platform_admin());

drop policy if exists "Platform admins readable by platform admins" on public.platform_admins;
create policy "Platform admins readable by platform admins"
  on public.platform_admins for select to authenticated
  using (user_id = (select auth.uid()) or public.is_platform_admin());

drop policy if exists "Profiles readable per visibility and blocks" on public.profiles;
drop policy if exists "Users insert own profile" on public.profiles;
drop policy if exists "Users update own profile" on public.profiles;
create policy "Profiles readable per visibility and blocks"
  on public.profiles for select to authenticated
  using (public.can_view_profile(user_id, (select auth.uid())));
create policy "Users insert own profile"
  on public.profiles for insert to authenticated
  with check (user_id = (select auth.uid()));
create policy "Users update own profile"
  on public.profiles for update to authenticated
  using (user_id = (select auth.uid()) or public.is_platform_admin())
  with check (user_id = (select auth.uid()) or public.is_platform_admin());

drop policy if exists "Brand editors/admins manage own products" on public.products;
create policy "Brand editors/admins insert own products"
  on public.products for insert to authenticated
  with check (public.is_brand_member(brand_id, 'editor') or public.is_platform_admin());
create policy "Brand editors/admins update own products"
  on public.products for update to authenticated
  using (public.is_brand_member(brand_id, 'editor') or public.is_platform_admin())
  with check (public.is_brand_member(brand_id, 'editor') or public.is_platform_admin());
create policy "Brand editors/admins delete own products"
  on public.products for delete to authenticated
  using (public.is_brand_member(brand_id, 'editor') or public.is_platform_admin());

drop policy if exists "Users manage own registered products" on public.user_products;
create policy "Users manage own registered products"
  on public.user_products for all to authenticated
  using (user_id = (select auth.uid()))
  with check (user_id = (select auth.uid()));

drop policy if exists "Brand admins/editors update own verification rules" on public.verification_rules;
create policy "Brand admins/editors insert own verification rules"
  on public.verification_rules for insert to authenticated
  with check (public.is_brand_member(brand_id, 'editor') or public.is_platform_admin());
create policy "Brand admins/editors update own verification rules"
  on public.verification_rules for update to authenticated
  using (public.is_brand_member(brand_id, 'editor') or public.is_platform_admin())
  with check (public.is_brand_member(brand_id, 'editor') or public.is_platform_admin());
create policy "Brand admins/editors delete own verification rules"
  on public.verification_rules for delete to authenticated
  using (public.is_brand_member(brand_id, 'editor') or public.is_platform_admin());

drop policy if exists "Events selectable by owner, brand member (own brand), or platform admin" on public.events;
drop policy if exists "Events insertable by owner or reviewers via RPC" on public.events;
create policy "Events selectable by owner, brand member (own brand), or platform admin"
  on public.events for select to authenticated
  using (user_id = (select auth.uid()) or public.is_brand_member(brand_id) or public.is_platform_admin());
create policy "Events insertable by owner or reviewers via RPC"
  on public.events for insert to authenticated
  with check (user_id = (select auth.uid()) or public.is_brand_member(brand_id, 'editor') or public.is_platform_admin());

drop policy if exists "Users read own reward ledger" on public.reward_ledger;
create policy "Users read own reward ledger"
  on public.reward_ledger for select to authenticated
  using (user_id = (select auth.uid()) or public.is_platform_admin());

drop policy if exists "Brand admin manages own reward offers" on public.reward_offers;
create policy "Brand admin inserts own reward offers"
  on public.reward_offers for insert to authenticated
  with check (public.is_brand_member(brand_id, 'admin') or public.is_platform_admin());
create policy "Brand admin updates own reward offers"
  on public.reward_offers for update to authenticated
  using (public.is_brand_member(brand_id, 'admin') or public.is_platform_admin())
  with check (public.is_brand_member(brand_id, 'admin') or public.is_platform_admin());
create policy "Brand admin deletes own reward offers"
  on public.reward_offers for delete to authenticated
  using (public.is_brand_member(brand_id, 'admin') or public.is_platform_admin());

drop policy if exists "Users read own redemptions" on public.reward_redemptions;
create policy "Users read own redemptions"
  on public.reward_redemptions for select to authenticated
  using (user_id = (select auth.uid()));

drop policy if exists "Follows readable if neither party blocked viewer" on public.follows;
drop policy if exists "Users manage own follows" on public.follows;
drop policy if exists "Users delete own follows" on public.follows;
create policy "Follows readable if neither party blocked viewer"
  on public.follows for select to authenticated
  using (not public.is_blocked_between((select auth.uid()), follower_id) and not public.is_blocked_between((select auth.uid()), followee_id));
create policy "Users manage own follows"
  on public.follows for insert to authenticated
  with check (follower_id = (select auth.uid()) and not public.is_blocked_between((select auth.uid()), followee_id));
create policy "Users delete own follows"
  on public.follows for delete to authenticated
  using (follower_id = (select auth.uid()) or followee_id = (select auth.uid()));

drop policy if exists "Users manage own blocks" on public.blocks;
create policy "Users manage own blocks"
  on public.blocks for all to authenticated
  using (blocker_id = (select auth.uid()))
  with check (blocker_id = (select auth.uid()));

drop policy if exists "Posts readable by consumers respecting blocks, visibility, and status" on public.posts;
drop policy if exists "Users create own posts when not suspended" on public.posts;
drop policy if exists "Users edit/delete own posts; platform admin moderates" on public.posts;
drop policy if exists "Users delete own posts" on public.posts;
create policy "Posts readable by consumers respecting blocks, visibility, and status"
  on public.posts for select to authenticated
  using (
    (author_id = (select auth.uid()))
    or public.is_platform_admin()
    or (
      status = 'published'
      and not public.is_blocked_between((select auth.uid()), author_id)
      and public.can_view_profile(author_id, (select auth.uid()))
    )
  );
create policy "Users create own posts when not suspended"
  on public.posts for insert to authenticated
  with check (author_id = (select auth.uid()));
create policy "Users edit/delete own posts; platform admin moderates"
  on public.posts for update to authenticated
  using (author_id = (select auth.uid()) or public.is_platform_admin())
  with check (author_id = (select auth.uid()) or public.is_platform_admin());
create policy "Users delete own posts"
  on public.posts for delete to authenticated
  using (author_id = (select auth.uid()));

drop policy if exists "Authors insert post media" on public.post_media;
create policy "Authors insert post media"
  on public.post_media for insert to authenticated
  with check (exists (select 1 from public.posts p where p.id = post_id and p.author_id = (select auth.uid())));

drop policy if exists "Users manage own likes" on public.post_likes;
create policy "Users insert own likes"
  on public.post_likes for insert to authenticated
  with check (user_id = (select auth.uid()));
create policy "Users delete own likes"
  on public.post_likes for delete to authenticated
  using (user_id = (select auth.uid()));

drop policy if exists "Users insert reports; platform admins read and resolve reports" on public.reports;
drop policy if exists "Reporter or platform admin reads reports" on public.reports;
create policy "Users insert reports; platform admins read and resolve reports"
  on public.reports for insert to authenticated
  with check (reporter_id = (select auth.uid()));
create policy "Reporter or platform admin reads reports"
  on public.reports for select to authenticated
  using (reporter_id = (select auth.uid()) or public.is_platform_admin());

drop policy if exists "Leaderboard readable by opt-in/authenticated consumers" on public.leaderboard_snapshots;
create policy "Leaderboard readable by opt-in/authenticated consumers"
  on public.leaderboard_snapshots for select to authenticated
  using (
    not public.is_blocked_between((select auth.uid()), user_id)
    and exists (select 1 from public.profiles p where p.user_id = leaderboard_snapshots.user_id and p.leaderboard_opt_in = true)
  );

drop policy if exists "Users read/update own notifications" on public.notifications;
drop policy if exists "Users mark own notifications read" on public.notifications;
create policy "Users read/update own notifications"
  on public.notifications for select to authenticated
  using (user_id = (select auth.uid()));
create policy "Users mark own notifications read"
  on public.notifications for update to authenticated
  using (user_id = (select auth.uid()))
  with check (user_id = (select auth.uid()));

drop policy if exists "Platform admin manages feature flags" on public.feature_flags;
create policy "Platform admin inserts feature flags"
  on public.feature_flags for insert to authenticated
  with check (public.is_platform_admin());
create policy "Platform admin updates feature flags"
  on public.feature_flags for update to authenticated
  using (public.is_platform_admin())
  with check (public.is_platform_admin());
create policy "Platform admin deletes feature flags"
  on public.feature_flags for delete to authenticated
  using (public.is_platform_admin());

drop policy if exists "Authenticated admins insert audit logs" on public.audit_logs;
create policy "Authenticated admins insert audit logs"
  on public.audit_logs for insert to authenticated
  with check (public.is_platform_admin() or exists (select 1 from public.brand_members where user_id = (select auth.uid())));

create index if not exists idx_audit_logs_actor on public.audit_logs (actor_id);
create index if not exists idx_blocks_blocked on public.blocks (blocked_id);
create index if not exists idx_brand_api_keys_brand on public.brand_api_keys (brand_id);
create index if not exists idx_brand_members_user on public.brand_members (user_id);
create index if not exists idx_follows_followee on public.follows (followee_id);
create index if not exists idx_notifications_user on public.notifications (user_id, created_at desc);
create index if not exists idx_post_likes_user on public.post_likes (user_id);
create index if not exists idx_post_media_post on public.post_media (post_id);
create index if not exists idx_posts_author on public.posts (author_id, created_at desc);
create index if not exists idx_reward_ledger_user on public.reward_ledger (user_id, created_at desc);
create index if not exists idx_reward_offers_brand on public.reward_offers (brand_id);
create index if not exists idx_reward_redemptions_user on public.reward_redemptions (user_id);
create index if not exists idx_user_products_product on public.user_products (product_id);
