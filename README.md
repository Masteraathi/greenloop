# GreenLoop — Consumer Mobile, Brand & Platform Admin, and Supabase Backend

Verified sustainability action tracking, EXIF-stripped proof review, Scope 3 ESG reporting, and Trust & Safety operations powered by Supabase.

## Repository Structure
- `supabase/` — PostgreSQL schema (`0001_schema.sql` through `0010_security_hardening.sql`), strict Row Level Security, server-side CO2e & anti-fraud RPCs, storage policies, and Deno Edge Functions (`delete-account`, `esg-export`, `signup`)
- `web-dashboard/` — Next.js 15 + Tailwind CSS + Supabase web app for Brand Admin (`/brand/*`), Platform Admin (`/platform/*`), Privacy Policy (`/privacy`), and Terms & Conditions (`/terms`) deployed on Cloudflare Workers
- `android-app/` — Kotlin + Jetpack Compose + Material 3 + Hilt + Room + Paging 3 + CameraX + ML Kit + ExifInterface + WorkManager consumer Android app with live Supabase Realtime WebSocket updates

## Setup
### 1. Supabase Backend
1. Link or run Supabase (`supabase start` or hosted project).
2. Apply migrations in `supabase/migrations/` (`0001` through `0010`).
3. Deploy Edge Functions (`delete-account`, `esg-export`, `signup`).

### 2. Web Admin Portal
```bash
cd web-dashboard
cp .env.example .env.local   # fill NEXT_PUBLIC_SUPABASE_URL & NEXT_PUBLIC_SUPABASE_ANON_KEY
npm install
npm run build
```

### 3. Kotlin Android Consumer App
1. Configure `SUPABASE_URL` and `SUPABASE_ANON_KEY` in `android-app/local.properties`.
2. Build debug or minified release APK via Gradle (`assembleDebug` / `assembleRelease`).
