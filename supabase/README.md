# GreenLoop Supabase Backend

## Contents
- `migrations/0001_schema.sql`: Core tables (`brands`, `brand_members`, `platform_admins`, `profiles`, `products`, `user_products`, `emission_factors`, `verification_rules`, append-only `events` + `latest_events` view, `reward_ledger`, `reward_offers`, `reward_redemptions`, `follows`, `blocks`, `posts`, `post_media`, `post_likes`, `reports`, `leaderboard_snapshots`, `notifications`, `brand_integrations`, `brand_api_keys`, `feature_flags`, append-only `audit_logs`).
- `migrations/0002_rls.sql`: Strict Row Level Security isolating Consumers, Brand Admins (no PII, no community posts), and Platform Admins.
- `migrations/0003_functions_and_triggers.sql`: Server-side CO2e formulas (`calculate_avoided_co2e`), `submit_action_event` with SHA-256 duplicate & velocity anti-fraud checks, `review_event` append-only correction rows, `resolve_moderation_report` (with 3-strikes-in-90d 30-day suspension), `compute_monthly_leaderboard`, `get_brand_dashboard_summary`, `redeem_reward_offer`, and `export_my_data`.
- `migrations/0004_storage.sql`: Private `proofs` and `post-media` buckets + `avatars` bucket.
- `migrations/0005_platform_and_community_rpcs.sql`: `get_consumer_feed`, `get_brand_esg_report`, `get_platform_fraud_queue`, `publish_emission_factor_version`, `review_brand_application`, `toggle_feature_flag`, `get_platform_health`.
- `migrations/0006_security_grants.sql` – `0010_security_hardening.sql`: Function grants, InitPlan RLS & indexes, auto-profile trigger, Supabase Realtime publication, and strict input/bounds hardening.
- `functions/`: Deno Edge Functions (`delete-account`, `esg-export`, `signup`).
