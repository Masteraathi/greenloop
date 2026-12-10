-- GreenLoop Initial Database Seed Data (development setup)

do $$
declare
  u_aathi uuid := '11111111-1111-4111-8111-111111111111';
  u_priya uuid := '22222222-2222-4222-8222-222222222222';
  u_ravi  uuid := '33333333-3333-4333-8333-333333333333';
  u_aarav uuid := '44444444-4444-4444-8444-444444444444';

  b_nordic uuid := 'aaaa1111-1111-4111-8111-111111111111';
  b_eco    uuid := 'aaaa2222-2222-4222-8222-222222222222';
  b_kineti uuid := 'aaaa3333-3333-4333-8333-333333333333';
  b_solar  uuid := 'aaaa4444-4444-4444-8444-444444444444';

  p_x200   uuid := 'bbbb1111-1111-4111-8111-111111111111';
  p_l14    uuid := 'bbbb2222-2222-4222-8222-222222222222';
  p_f300   uuid := 'bbbb3333-3333-4333-8333-333333333333';
  p_jacket uuid := 'bbbb4444-4444-4444-8444-444444444444';

  e_a1 uuid := 'cccc1111-1111-4111-8111-111111111111';
  e_a2 uuid := 'cccc2222-2222-4222-8222-222222222222';
  e_a3 uuid := 'cccc3333-3333-4333-8333-333333333333';
  e_p1 uuid := 'cccc4444-4444-4444-8444-444444444444';
  e_p2 uuid := 'cccc5555-5555-4555-8555-555555555555';
  e_r1 uuid := 'cccc6666-6666-4666-8666-666666666666';
  e_flag uuid := 'cccc7777-7777-4777-8777-777777777777';

  post_1 uuid := 'dddd1111-1111-4111-8111-111111111111';
  post_2 uuid := 'dddd2222-2222-4222-8222-222222222222';
  post_3 uuid := 'dddd3333-3333-4333-8333-333333333333';
begin
  -- Auth users
  insert into auth.users (
    id, instance_id, aud, role, email, encrypted_password, email_confirmed_at,
    confirmation_token, recovery_token, email_change_token_new, email_change,
    raw_app_meta_data, raw_user_meta_data, created_at, updated_at
  )
  values
    (u_aathi, '00000000-0000-0000-0000-000000000000', 'authenticated', 'authenticated', 'aathi@greenloop.app', extensions.crypt('GreenLoop123!', extensions.gen_salt('bf')), now(), '', '', '', '', '{"provider":"email","providers":["email"]}', '{"display_name":"Aathi"}', now(), now()),
    (u_priya, '00000000-0000-0000-0000-000000000000', 'authenticated', 'authenticated', 'priya@nordichome.example', extensions.crypt('GreenLoop123!', extensions.gen_salt('bf')), now(), '', '', '', '', '{"provider":"email","providers":["email"]}', '{"display_name":"Priya"}', now(), now()),
    (u_ravi,  '00000000-0000-0000-0000-000000000000', 'authenticated', 'authenticated', 'ravi@greenloop.app', extensions.crypt('GreenLoop123!', extensions.gen_salt('bf')), now(), '', '', '', '', '{"provider":"email","providers":["email"]}', '{"display_name":"Ravi"}', now(), now()),
    (u_aarav, '00000000-0000-0000-0000-000000000000', 'authenticated', 'authenticated', 'aarav@greenloop.internal', extensions.crypt('GreenLoop123!', extensions.gen_salt('bf')), now(), '', '', '', '', '{"provider":"email","providers":["email"]}', '{"display_name":"Aarav"}', now(), now())
  on conflict (id) do nothing;

  insert into auth.identities (provider_id, user_id, identity_data, provider, last_sign_in_at, created_at, updated_at)
  values
    (u_aathi::text, u_aathi, jsonb_build_object('sub', u_aathi::text, 'email', 'aathi@greenloop.app', 'email_verified', true, 'phone_verified', false), 'email', now(), now(), now()),
    (u_priya::text, u_priya, jsonb_build_object('sub', u_priya::text, 'email', 'priya@nordichome.example', 'email_verified', true, 'phone_verified', false), 'email', now(), now(), now()),
    (u_ravi::text,  u_ravi,  jsonb_build_object('sub', u_ravi::text,  'email', 'ravi@greenloop.app', 'email_verified', true, 'phone_verified', false), 'email', now(), now(), now()),
    (u_aarav::text, u_aarav, jsonb_build_object('sub', u_aarav::text, 'email', 'aarav@greenloop.internal', 'email_verified', true, 'phone_verified', false), 'email', now(), now(), now())
  on conflict do nothing;

  -- Brands
  insert into public.brands (id, name, slug, domain, tax_id, country, esg_contact_email, plan, monthly_fee_inr, monthly_points_budget, monthly_user_co2e_cap, approval_status, approved_at)
  values
    (b_nordic, 'NordicHome Appliances', 'nordichome', 'nordichome.example', '29AABCN1234F1Z5', 'India', 'esg@nordichome.example', 'Growth Plan', 24000, 5000, 50.000, 'approved', now() - interval '90 days'),
    (b_eco,    'EcoThread Apparel',     'ecothread',  'ecothread.example',  '27AABCE5678G1Z2', 'India', 'impact@ecothread.example', 'Growth Plan', 24000, 4000, 35.000, 'approved', now() - interval '60 days'),
    (b_kineti, 'KinetiCycle',           'kineticycle','kineticycle.example','07AABCK9012H1Z8', 'India', 'sustainability@kineticycle.example', 'Enterprise', 48000, 10000, 80.000, 'approved', now() - interval '45 days'),
    (b_solar,  'Solarix Home Energy',   'solarix',    'solarix.example',    '29AABCS3456J1Z1', 'India', 'compliance@solarix.example', 'Enterprise', 48000, 8000, 100.000, 'pending', null)
  on conflict (id) do nothing;

  -- Brand Members & Platform Admin
  insert into public.brand_members (brand_id, user_id, email, display_name, department, role)
  values
    (b_nordic, u_priya, 'priya@nordichome.example', 'Priya Nair', 'Sustainability', 'admin'),
    (b_nordic, null, 'meera@nordichome.example', 'Meera Rao', 'Supply Chain', 'editor'),
    (b_nordic, null, 'dev@nordichome.example', 'Dev Kulkarni', 'Finance & ESG', 'viewer')
  on conflict (brand_id, email) do nothing;

  insert into public.platform_admins (user_id, email, display_name, title)
  values (u_aarav, 'aarav@greenloop.internal', 'Aarav', 'Super Admin')
  on conflict (user_id) do nothing;

  -- Consumer Profiles
  insert into public.profiles (user_id, handle, display_name, bio, visibility, consent_proof_storage, consent_public_profile, consent_aggregated_brand_stats, leaderboard_opt_in)
  values
    (u_aathi, 'aathi', 'Aathi', 'Repairing home appliances and logging cold washes in Bengaluru.', 'followers_only', true, true, true, true),
    (u_priya, 'priya', 'Priya', 'Repair-first home electronics enthusiast.', 'public', true, true, true, true),
    (u_ravi,  'ravi',  'Ravi',  'DIY repairs & slow delivery advocate.', 'public', true, true, true, true)
  on conflict (user_id) do nothing;

  -- Products
  insert into public.products (id, brand_id, sku, qr_code, name, category, description, primary_materials, embodied_co2e_kg, repair_guide, qr_scan_count)
  values
    (p_x200, b_nordic, 'GL-WM-X200', 'GL-WM-X200', 'Washing Machine X200', 'Appliances', 'Front-load 8 kg unit • Modular drum & replaceable door seal.', 'Steel & ABS', 284.000,
     '[{"step":1,"title":"Replace rubber door gasket","minutes":15},{"step":2,"title":"Clean drain pump filter","minutes":10},{"step":3,"title":"Reset inlet valve sensor","minutes":12}]'::jsonb, 420),
    (p_l14, b_nordic, 'GL-LT-L14', 'GL-LT-L14', 'Laptop L14', 'Electronics', 'Modular 14-inch business laptop with tool-free battery & fan access.', 'Recycled Aluminium', 196.000,
     '[{"step":1,"title":"Replace thermal paste & fan assembly","minutes":20},{"step":2,"title":"Swap battery pack","minutes":10}]'::jsonb, 218),
    (p_f300, b_nordic, 'GL-FR-F300', 'GL-FR-F300', 'Fridge F300', 'Appliances', 'Modular compressor & eco-mode telemetry unit.', 'Steel & Bio-foam', 340.000,
     '[{"step":1,"title":"Clean condenser coils","minutes":15},{"step":2,"title":"Replace door magnetic seal","minutes":12}]'::jsonb, 154),
    (p_jacket, b_eco, 'GL-ET-J10', 'GL-ET-J10', 'Alpine Shell Jacket', 'Apparel', 'PFC-free recycled ripstop shell with repairable zipper.', 'Recycled Nylon', 28.000,
     '[{"step":1,"title":"Patch ripstop tear","minutes":10},{"step":2,"title":"Re-wax water-repellent layer","minutes":20}]'::jsonb, 310)
  on conflict (id) do nothing;

  insert into public.user_products (user_id, product_id, registered_via)
  values
    (u_aathi, p_x200, 'QR'),
    (u_aathi, p_l14, 'QR'),
    (u_priya, p_l14, 'QR'),
    (u_ravi,  p_x200, 'QR')
  on conflict (user_id, product_id) do nothing;

  -- Emission Factors v2026.1
  insert into public.emission_factors (factor_key, label, scope_unit, value, version, is_active, created_by)
  values
    ('grid:IN', 'India electricity grid', 'kg CO2e / kWh', 0.700000, 'v2026.1', true, u_aarav),
    ('repair:share_default', 'Default repair embodied share', 'ratio (0-1)', 0.150000, 'v2026.1', true, u_aarav),
    ('transport:fast_air_van', 'Fast air/van freight', 'kg CO2e / t-km', 0.210000, 'v2026.1', true, u_aarav),
    ('transport:slow_rail_sea', 'Slow rail/sea freight', 'kg CO2e / t-km', 0.060000, 'v2026.1', true, u_aarav),
    ('material:virgin_avg', 'Virgin material factor', 'kg CO2e / kg', 3.200000, 'v2026.1', true, u_aarav),
    ('material:recycled_avg', 'Recycled material factor', 'kg CO2e / kg', 0.900000, 'v2026.1', true, u_aarav)
  on conflict (factor_key, version) do nothing;

  -- Brand Verification Rules
  insert into public.verification_rules (brand_id, action_type, base_points, required_proof, auto_tier2_hash_check)
  values
    (b_nordic, 'repair', 50, 'Photo or 30s video + brand review', true),
    (b_nordic, 'return', 20, 'Drop-off receipt photo + serial check', true),
    (b_nordic, 'cold_wash', 10, 'Cycle display photo with hash check', true),
    (b_nordic, 'slow_delivery', 5, 'Checkout webhook / order confirmation', true)
  on conflict (brand_id, action_type) do nothing;

  -- Events (append-only seed)
  insert into public.events (id, event_group_id, event_code, user_id, brand_id, product_id, action_type, tier, status, flag_reason, proof_sha256, co2e_saved_kg, factor_version, points_awarded, created_at)
  values
    (e_a1, e_a1, '#GL-4075', u_aathi, b_nordic, p_x200, 'cold_wash', 2, 'verified', null, 'sha256_cw_4075_unique', 4.200, 'v2026.1', 8, now() - interval '3 days'),
    (e_a2, e_a2, '#GL-4081', u_aathi, b_nordic, p_x200, 'repair',    2, 'verified', null, 'sha256_rp_4081_unique', 8.200, 'v2026.1', 38, now() - interval '1 day'),
    (e_a3, e_a3, '#GL-4079', u_aathi, b_nordic, p_l14,  'return',    2, 'flagged',  'Serial label blurry in photo', 'sha256_rt_4079_blurry', 14.500, 'v2026.1', 0, now() - interval '2 days'),
    (e_p1, e_p1, '#GL-4062', u_priya, b_nordic, p_l14,  'repair',    3, 'verified', null, 'sha256_priya_4062', 14.500, 'v2026.1', 50, now() - interval '2 days'),
    (e_p2, e_p2, '#GL-4068', u_priya, b_nordic, p_x200, 'cold_wash', 2, 'verified', null, 'sha256_priya_4068', 27.500, 'v2026.1', 8, now() - interval '5 hours'),
    (e_r1, e_r1, '#GL-4051', u_ravi,  b_nordic, p_x200, 'repair',    2, 'verified', null, 'sha256_ravi_4051', 31.000, 'v2026.1', 38, now() - interval '4 days'),
    (e_flag, e_flag, '#GL-4090', u_ravi, b_nordic, p_x200, 'cold_wash', 2, 'flagged', 'Duplicate photo hash (SHA-256: 8f9a...c21d)', '8f9a77e011223344c21d', 0.735, 'v2026.1', 0, now() - interval '30 minutes')
  on conflict (id) do nothing;

  -- Reward Ledger & Offers
  insert into public.reward_ledger (user_id, brand_id, event_id, points_delta, description)
  values
    (u_aathi, b_nordic, e_a1, 8, 'Cold wash (verified) • 30°C cycle • Tier 2'),
    (u_aathi, b_nordic, e_a2, 38, 'Repair (verified) • Washing Machine X200 • Tier 2'),
    (u_aathi, b_nordic, null, 434, 'Prior verified sustainability actions');

  insert into public.reward_offers (brand_id, title, subtitle, points_cost, active)
  values
    (b_nordic, '₹500 Repair Voucher', 'Valid on official repair kits & gaskets', 300, true),
    (b_nordic, '15% Off Refurbished', 'Partner brand store discount', 450, true),
    (b_nordic, 'Free Appliance Tune-Up', 'Certified technician home inspection', 600, true);

  -- Follows
  insert into public.follows (follower_id, followee_id)
  values
    (u_aathi, u_priya),
    (u_priya, u_aathi),
    (u_aathi, u_ravi)
  on conflict do nothing;

  -- Posts
  insert into public.posts (id, author_id, text, original_text, event_id, status, created_at)
  values
    (post_1, u_priya, 'Cold wash saved 0.4 kg CO2e on my morning cycle. Quick and effortless!', 'Cold wash saved 0.4 kg CO2e on my morning cycle. Quick and effortless!', e_p2, 'published', now() - interval '2 hours'),
    (post_2, u_priya, 'Replaced the thermal paste and fan assembly on my Laptop L14 instead of upgrading. Runs quiet and cool again.', 'Replaced the thermal paste and fan assembly on my Laptop L14 instead of upgrading. Runs quiet and cool again.', e_p1, 'published', now() - interval '2 days'),
    (post_3, u_ravi,  'Good first repair! Replaced the drain filter using the step-by-step guide.', 'Good first repair! Replaced the drain filter using the step-by-step guide.', null, 'published', now() - interval '5 hours')
  on conflict (id) do nothing;

  insert into public.post_likes (post_id, user_id)
  values (post_2, u_aathi), (post_2, u_ravi)
  on conflict do nothing;

  -- Moderation Reports
  insert into public.reports (report_code, reporter_id, target_type, target_id, reason, status)
  values
    ('REP-312', u_ravi, 'post', post_3, 'Misleading CO2e or repair claim', 'pending');

  -- Notifications
  insert into public.notifications (user_id, kind, title, body, created_at)
  values
    (u_aathi, 'verified', 'Cold wash proof verified (+8 pts)', 'Your Washing Machine X200 cycle was verified.', now()),
    (u_aathi, 'follow',   'Priya started following you', '', now()),
    (u_aathi, 'warning',  'Laptop L14 return needs clearer photo', 'Serial label blurry in photo — re-upload to unlock points.', now());

  -- Brand Integrations & API Keys
  insert into public.brand_integrations (brand_id, provider, status, config_summary)
  values
    (b_nordic, 'shopify', 'connected', 'Syncs slow-delivery checkout selections automatically. Webhook active.'),
    (b_nordic, 'sap_erp', 'available', 'Import SKU embodied carbon and spare-parts inventory.')
  on conflict (brand_id, provider) do nothing;

  insert into public.brand_api_keys (brand_id, label, key_prefix, key_hash)
  values (b_nordic, 'Production API key', 'gl_live_98a2••••••4c1f', encode(extensions.digest('demo_secret', 'sha256'), 'hex'));

  -- Feature Flags
  insert into public.feature_flags (flag_key, name, description, brand_id, enabled)
  values
    ('community_feed_v2', 'Community feed', 'Allow consumers to share verified repair & reuse posts for this brand.', null, true),
    ('nfc_tag_verification', 'NFC tags', 'Enable tap-to-verify NFC product tags alongside QR scanning.', b_nordic, true),
    ('auto_tier2_hash', 'Auto Tier-2 hash verify', 'Automatically verify Tier 2 photo proofs that pass SHA-256 uniqueness.', b_nordic, true)
  on conflict (flag_key, brand_id) do nothing;

  -- Audit Logs
  insert into public.audit_logs (actor_id, actor_label, category, action, target, change_summary, reason)
  values
    (u_aarav, 'Aarav (Super Admin)', 'Emission factor', 'factors.publish_version', 'grid:IN', '0.72 -> 0.70 (v2026.1)', 'Annual CEA India grid update'),
    (u_aarav, 'Aarav (Super Admin)', 'Brand approval', 'brand.approved', 'KinetiCycle', 'Tenant activated for QR minting', 'GST & DNS verified');

  -- Compute initial leaderboard snapshot
  perform public.compute_monthly_leaderboard(to_char(now(), 'YYYY-MM'));
end $$;
