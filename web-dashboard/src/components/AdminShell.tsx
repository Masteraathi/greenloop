"use client";

import Link from "next/link";
import { usePathname, useRouter } from "next/navigation";
import React from "react";
import { useGreenLoop } from "@/lib/greenloop-context";

export function GreenLoopLogoMark({ className = "w-9 h-9" }: { className?: string }) {
  return (
    <svg viewBox="60 4 360 356" className={`${className} rounded-full border border-light-outline-variant shrink-0`} aria-label="GreenLoop logo">
      <rect x="60" y="4" width="360" height="356" rx="180" fill="#F4EFE3" />
      <g transform="translate(40,0)">
        <path fill="none" stroke="#1E5B3E" strokeWidth="24" strokeLinecap="round" d="M260 96 A120 120 0 1 1 140 96" />
        <g transform="translate(240,96)">
          <path d="M0 0 C-32 -20 -34 -56 0 -82 C34 -56 32 -20 0 0 Z" fill="#6DBE5A" />
          <path fill="none" stroke="#F4EFE3" strokeWidth="4" strokeLinecap="round" d="M0 -4 L0 -60" />
        </g>
      </g>
    </svg>
  );
}

interface NavItem {
  href: string;
  label: string;
  icon: string;
  badge?: number;
}

export function AdminShell({
  portal,
  title,
  subtitle,
  headerAction,
  children,
}: {
  portal: "brand" | "platform";
  title: string;
  subtitle: string;
  headerAction?: React.ReactNode;
  children: React.ReactNode;
}) {
  const pathname = usePathname();
  const router = useRouter();
  const { authChecked, actor, queue, reports, brands, realtimeStatus, lastLiveSyncAt, signOut } = useGreenLoop();

  const handleLogout = async () => {
    await signOut();
    router.push("/");
  };

  if (!authChecked) {
    return (
      <div className="min-h-screen bg-light-surface flex items-center justify-center p-6 font-label text-[14px] text-light-on-surface-variant">
        Checking session...
      </div>
    );
  }

  if (!actor || actor.mode !== portal) {
    return (
      <div className="min-h-screen bg-light-surface flex items-center justify-center p-6">
        <div className="max-w-md w-full rounded-2xl bg-light-surface-container-lowest border border-light-outline-variant p-8 flex flex-col items-center text-center gap-4">
          <GreenLoopLogoMark className="w-12 h-12" />
          <h1 className="font-headline text-[20px] font-semibold text-light-on-surface">
            {portal === "brand" ? "Brand Admin sign-in required" : "Platform Admin sign-in required"}
          </h1>
          <p className="font-body text-[14px] text-light-on-surface-variant">
            Sign in with an authorized account to view live Supabase data for this portal.
          </p>
          <Link
            href="/"
            className="w-full py-2.5 px-6 rounded-full bg-light-primary text-light-on-primary font-label text-[14px] font-semibold hover:bg-light-primary-container transition-colors"
          >
            Go to sign in
          </Link>
        </div>
      </div>
    );
  }

  const pendingVerifyCount = queue.filter((q) => q.status === "pending" || q.status === "flagged").length;
  const openFraudCount = queue.filter((q) => q.status === "flagged").length;
  const openReportsCount = reports.filter((r) => r.status === "pending").length;
  const pendingBrandsCount = brands.filter((b) => b.approval_status === "pending").length;

  const brandNav: NavItem[] = [
    { href: "/brand", label: "Dashboard", icon: "dashboard" },
    { href: "/brand/verify", label: "Verify", icon: "fact_check", badge: pendingVerifyCount },
    { href: "/brand/products", label: "Products", icon: "inventory_2" },
    { href: "/brand/guides", label: "Repair & Disposal", icon: "build_circle" },
    { href: "/brand/esg", label: "ESG Reports", icon: "assessment" },
    { href: "/brand/rules", label: "Verification Rules", icon: "rule" },
    { href: "/brand/rewards", label: "Reward Settings", icon: "stars" },
    { href: "/brand/insights", label: "Consumer Insights", icon: "insights" },
    { href: "/brand/integrations", label: "Integrations", icon: "hub" },
    { href: "/brand/team", label: "Team & Login", icon: "group" },
    { href: "/brand/settings", label: "Settings & Billing", icon: "settings" },
  ];

  const platformNav: NavItem[] = [
    { href: "/platform", label: "Fraud Queue", icon: "gpp_maybe", badge: openFraudCount },
    { href: "/platform/factors", label: "Emission Factors", icon: "tune" },
    { href: "/platform/moderation", label: "Moderation", icon: "flag", badge: openReportsCount },
    { href: "/platform/brands", label: "Brand Approval", icon: "verified_user", badge: pendingBrandsCount },
    { href: "/platform/audit", label: "Audit Log", icon: "history" },
    { href: "/platform/health", label: "Platform Health", icon: "monitoring" },
    { href: "/platform/flags", label: "Feature Flags", icon: "toggle_on" },
  ];

  const navItems = portal === "brand" ? brandNav : platformNav;

  return (
    <div className="min-h-screen flex bg-light-surface">
      <aside className="w-64 min-h-screen bg-light-surface-container-low border-r border-light-outline-variant p-4 flex flex-col justify-between shrink-0">
        <div className="flex flex-col gap-5">
          <Link href="/" className="flex items-center gap-2.5 px-2 pt-1">
            <GreenLoopLogoMark />
            <div className="flex flex-col">
              <span className="font-headline text-[16px] font-semibold text-light-on-surface leading-tight">GreenLoop</span>
              <span className="font-label text-[12px] font-medium text-light-on-surface-variant">
                {portal === "brand" ? "Brand Admin" : "Platform Admin"}
              </span>
            </div>
          </Link>

          <nav aria-label={`${portal} navigation`} className="flex flex-col gap-1">
            {navItems.map((item) => {
              const active = pathname === item.href || pathname === `${item.href}/`;
              return (
                <Link
                  key={item.href}
                  href={item.href}
                  className={`flex items-center justify-between px-3 py-2.5 rounded-xl font-label text-[14px] font-semibold transition-colors ${
                    active
                      ? "bg-light-primary text-light-on-primary"
                      : "text-light-on-surface-variant hover:bg-light-surface-container"
                  }`}
                >
                  <span className="flex items-center gap-3">
                    <span className={`material-symbols-outlined text-[18px] ${active ? "material-symbols-filled" : ""}`}>
                      {item.icon}
                    </span>
                    <span>{item.label}</span>
                  </span>
                  {typeof item.badge === "number" && item.badge > 0 && (
                    <span
                      className={`px-2 py-0.5 rounded-full font-mono text-[12px] font-medium ${
                        active
                          ? "bg-light-primary-container text-light-on-primary-container"
                          : "bg-light-secondary-container text-light-on-secondary-container"
                      }`}
                    >
                      {item.badge}
                    </span>
                  )}
                </Link>
              );
            })}
          </nav>
        </div>

        <div className="flex flex-col gap-3">
          <div className="rounded-xl bg-light-surface-container p-3 border border-light-outline-variant flex items-start gap-2">
            <span className="material-symbols-outlined text-[18px] text-light-primary shrink-0">
              {portal === "brand" ? "shield_lock" : "admin_panel_settings"}
            </span>
            <span className="font-label text-[12px] text-light-on-surface-variant leading-snug">
              {portal === "brand"
                ? "Aggregated data only. Individual customer PII is never exposed."
                : "All admin decisions are recorded in the immutable audit log."}
            </span>
          </div>

          <div className="flex items-center justify-between px-2 text-[12px] font-label text-light-on-surface-variant">
            <span
              className="flex items-center gap-1.5"
              title={lastLiveSyncAt ? `Last synced ${new Date(lastLiveSyncAt).toLocaleTimeString()}` : "Realtime WebSocket status"}
            >
              <span
                className={`w-2 h-2 rounded-full ${
                  realtimeStatus === "live"
                    ? "bg-success animate-pulse"
                    : realtimeStatus === "connecting"
                    ? "bg-amber-500 animate-pulse"
                    : "bg-light-outline"
                }`}
              />
              {realtimeStatus === "live"
                ? "Live WebSocket"
                : realtimeStatus === "connecting"
                ? "Connecting WS..."
                : "Offline"}
            </span>
            <button
              type="button"
              onClick={handleLogout}
              className="inline-flex items-center gap-1 text-light-error hover:underline font-semibold"
            >
              <span className="material-symbols-outlined text-[15px]">logout</span>
              Log out
            </button>
          </div>

          <div className="flex items-center justify-between px-2 pt-1 border-t border-light-outline-variant text-[11px] font-label text-light-on-surface-variant">
            <Link href="/privacy" className="hover:text-light-on-surface hover:underline">
              Privacy Policy
            </Link>
            <Link href="/terms" className="hover:text-light-on-surface hover:underline">
              Terms &amp; Conditions
            </Link>
          </div>
        </div>
      </aside>

      <div className="flex-1 flex flex-col min-w-0">
        <header className="px-8 py-4 border-b border-light-outline-variant bg-light-surface flex flex-wrap items-center justify-between gap-4 no-print">
          <div className="flex flex-col">
            <h1 className="font-headline text-[22px] font-semibold text-light-on-surface">{title}</h1>
            <span className="font-label text-[12px] font-medium text-light-on-surface-variant">{subtitle}</span>
          </div>
          <div className="flex items-center gap-3">
            {headerAction}
            <span
              className="inline-flex items-center gap-2 px-3.5 py-1.5 rounded-full bg-light-surface-container border border-light-outline-variant font-label text-[12px] font-medium text-light-on-surface"
              title={lastLiveSyncAt ? `Live WebSocket (${realtimeStatus}) • synced ${new Date(lastLiveSyncAt).toLocaleTimeString()}` : undefined}
            >
              <span
                className={`w-2 h-2 rounded-full ${
                  realtimeStatus === "live"
                    ? "bg-success animate-pulse"
                    : realtimeStatus === "connecting"
                    ? "bg-amber-500 animate-pulse"
                    : "bg-light-outline"
                }`}
              />
              <span>
                {actor.displayName} • {actor.roleLabel}
              </span>
            </span>
            <button
              type="button"
              onClick={handleLogout}
              className="inline-flex items-center gap-1.5 px-3.5 py-1.5 rounded-full border border-light-outline-variant bg-light-surface-container-lowest font-label text-[12px] font-semibold text-light-error hover:bg-light-error-container transition-colors"
            >
              <span className="material-symbols-outlined text-[16px]">logout</span>
              <span>Log out</span>
            </button>
          </div>
        </header>

        <main className="p-8 flex flex-col gap-6 max-w-6xl w-full">{children}</main>
      </div>
    </div>
  );
}
