'use client';

import { PortalShell, NavItem } from './PortalShell';

const PLATFORM_NAV: NavItem[] = [
  { href: '/platform', label: 'Fraud Queue', icon: 'gpp_maybe' },
  { href: '/platform/factors', label: 'Emission Factors', icon: 'tune' },
  { href: '/platform/moderation', label: 'Moderation', icon: 'flag' },
  { href: '/platform/brands', label: 'Brand Approval', icon: 'verified_user' },
  { href: '/platform/audit', label: 'Audit Log', icon: 'history' },
  { href: '/platform/health', label: 'Platform Health', icon: 'monitoring' },
  { href: '/platform/flags', label: 'Feature Flags', icon: 'toggle_on' },
];

export function PlatformShell({
  title,
  subtitle,
  headerRight,
  children,
}: {
  title: string;
  subtitle: string;
  headerRight?: React.ReactNode;
  children: React.ReactNode;
}) {
  return (
    <PortalShell
      portalLabel="Platform Admin"
      guardrailNote="All admin actions require a logged reason and are recorded in the immutable audit log."
      guardrailIcon="admin_panel_settings"
      navItems={PLATFORM_NAV}
      title={title}
      subtitle={subtitle}
      headerRight={headerRight}
    >
      {children}
    </PortalShell>
  );
}
