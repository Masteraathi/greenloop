"use client";

import Link from "next/link";
import { useRouter } from "next/navigation";
import React, { useState } from "react";
import { GreenLoopLogoMark } from "@/components/AdminShell";
import { useGreenLoop } from "@/lib/greenloop-context";

export default function PortalHomePage() {
  const router = useRouter();
  const { signInBrand, signInPlatform, supabaseReady } = useGreenLoop();

  const [role, setRole] = useState<"brand" | "platform">("brand");
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [error, setError] = useState<string | null>(null);
  const [loading, setLoading] = useState(false);

  const switchRole = (next: "brand" | "platform") => {
    setRole(next);
    setError(null);
  };

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setError(null);
    setLoading(true);
    try {
      if (role === "brand") {
        await signInBrand(email, password);
        router.push("/brand");
      } else {
        await signInPlatform(email, password);
        router.push("/platform");
      }
    } catch (err) {
      setError((err as Error).message);
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="min-h-screen bg-light-surface flex flex-col justify-between p-6 md:p-12">
      <header className="max-w-5xl w-full mx-auto flex items-center justify-between">
        <div className="flex items-center gap-3">
          <GreenLoopLogoMark className="w-10 h-10" />
          <div>
            <span className="font-headline text-[22px] font-semibold text-light-on-surface block leading-tight">
              GreenLoop
            </span>
            <span className="font-label text-[12px] text-light-on-surface-variant">
              Verified Sustainability &amp; Scope 3 Operations
            </span>
          </div>
        </div>
        <span className="inline-flex items-center gap-2 px-3 py-1.5 rounded-full bg-light-surface-container border border-light-outline-variant font-label text-[12px] text-light-on-surface-variant">
          <span className={`w-2 h-2 rounded-full ${supabaseReady ? "bg-success" : "bg-light-error"}`} />
          {supabaseReady ? "Supabase Connected" : "Supabase Not Configured"}
        </span>
      </header>

      <main className="max-w-5xl w-full mx-auto my-10 grid grid-cols-1 lg:grid-cols-2 gap-8 items-center">
        <section className="flex flex-col gap-5">
          <span className="inline-flex w-fit items-center gap-1.5 px-3 py-1 rounded-full bg-success-container text-on-success-container font-label text-[12px] font-semibold">
            <span className="material-symbols-outlined text-[16px]">verified</span>
            Supabase-Backed Admin Console
          </span>
          <h1 className="font-display text-[36px] md:text-[40px] leading-[44px] tracking-tight font-bold text-light-on-surface">
            Turn verified product care into auditable Scope 3 impact
          </h1>
          <p className="font-body text-[16px] leading-6 text-light-on-surface-variant">
            Manage product QR catalogues, review EXIF-stripped Tier 3 proof, export GHG Protocol Scope 3 Category 11 &amp; 12 reports, and operate platform trust &amp; safety queues.
          </p>

          <div className="grid grid-cols-1 sm:grid-cols-2 gap-4 pt-2">
            <div className="rounded-xl bg-light-surface-container-low p-4 border border-light-outline-variant">
              <div className="flex items-center gap-2 font-headline text-[16px] font-semibold text-light-on-surface mb-1">
                <span className="material-symbols-outlined text-light-primary text-[20px]">storefront</span>
                Brand / Org Admin
              </div>
              <p className="font-body text-[13px] text-light-on-surface-variant">
                Aggregated CO2e KPIs, Tier 3 proof queue, QR minting &amp; ESG exports. Zero consumer PII.
              </p>
            </div>
            <div className="rounded-xl bg-light-surface-container-low p-4 border border-light-outline-variant">
              <div className="flex items-center gap-2 font-headline text-[16px] font-semibold text-light-on-surface mb-1">
                <span className="material-symbols-outlined text-light-secondary text-[20px]">admin_panel_settings</span>
                Platform Admin
              </div>
              <p className="font-body text-[13px] text-light-on-surface-variant">
                Fraud &amp; SHA-256 queue, versioned emission factors, moderation &amp; immutable audit logs.
              </p>
            </div>
          </div>
        </section>

        <section className="rounded-2xl bg-light-surface-container-lowest p-6 md:p-8 border border-light-outline-variant shadow-sm flex flex-col gap-5">
          <div className="grid grid-cols-2 gap-1 p-1 rounded-full bg-light-surface-container">
            <button
              type="button"
              onClick={() => switchRole("brand")}
              className={`py-2.5 px-4 rounded-full font-label text-[14px] font-semibold transition-colors ${
                role === "brand"
                  ? "bg-light-primary text-light-on-primary shadow-sm"
                  : "text-light-on-surface-variant hover:text-light-on-surface"
              }`}
            >
              Brand Admin
            </button>
            <button
              type="button"
              onClick={() => switchRole("platform")}
              className={`py-2.5 px-4 rounded-full font-label text-[14px] font-semibold transition-colors ${
                role === "platform"
                  ? "bg-light-primary text-light-on-primary shadow-sm"
                  : "text-light-on-surface-variant hover:text-light-on-surface"
              }`}
            >
              Platform Admin
            </button>
          </div>

          <form onSubmit={handleSubmit} className="flex flex-col gap-4">
            <label className="flex flex-col gap-1.5">
              <span className="font-label text-[14px] font-semibold text-light-on-surface">
                {role === "brand" ? "Work email" : "Internal GreenLoop email"}
              </span>
              <input
                type="email"
                required
                placeholder={role === "brand" ? "admin@yourbrand.com" : "admin@greenloop.internal"}
                value={email}
                onChange={(e) => setEmail(e.target.value)}
                className="w-full rounded-xl bg-light-surface-container-low border border-light-outline-variant px-3.5 py-2.5 text-[14px] focus:outline-none focus:border-light-primary"
              />
            </label>

            <label className="flex flex-col gap-1.5">
              <span className="font-label text-[14px] font-semibold text-light-on-surface">Password</span>
              <input
                type="password"
                required
                placeholder="Enter password"
                value={password}
                onChange={(e) => setPassword(e.target.value)}
                className="w-full rounded-xl bg-light-surface-container-low border border-light-outline-variant px-3.5 py-2.5 text-[14px] focus:outline-none focus:border-light-primary"
              />
            </label>

            {error && (
              <div className="rounded-xl bg-light-error-container text-light-on-error-container px-3.5 py-2.5 text-[13px] font-medium">
                {error}
              </div>
            )}

            <button
              type="submit"
              disabled={loading || !email.trim() || !password}
              className="w-full inline-flex items-center justify-center gap-2 px-6 py-3 rounded-full bg-light-primary text-light-on-primary font-label text-[14px] font-semibold hover:bg-light-primary-container transition-colors disabled:opacity-60"
            >
              <span>
                {loading
                  ? "Signing in..."
                  : role === "brand"
                  ? "Sign in to Brand Admin"
                  : "Sign in to Platform Admin"}
              </span>
              <span className="material-symbols-outlined text-[18px]">arrow_forward</span>
            </button>
          </form>

          <p className="font-label text-[12px] text-light-on-surface-variant flex items-center gap-1.5">
            <span className="material-symbols-outlined text-[16px] text-light-primary">lock</span>
            Row-Level Security enforces role boundaries across all Supabase queries.
          </p>
        </section>
      </main>

      <footer className="max-w-5xl w-full mx-auto flex flex-wrap items-center justify-between gap-3 text-[12px] font-label text-light-on-surface-variant">
        <span>GreenLoop • Consumer Mobile + Brand Admin + Platform Admin</span>
        <div className="flex items-center gap-4">
          <Link href="/privacy" className="hover:text-light-on-surface underline-offset-2 hover:underline">
            Privacy Policy
          </Link>
          <Link href="/terms" className="hover:text-light-on-surface underline-offset-2 hover:underline">
            Terms &amp; Conditions
          </Link>
          <span>Live Supabase Backend</span>
        </div>
      </footer>
    </div>
  );
}
