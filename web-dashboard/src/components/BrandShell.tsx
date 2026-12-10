'use client';

import { PortalShell, NavItem } from './PortalShell';

const BRAND_NAV: NavItem[] = [
  { href: '/brand', label: 'Dashboard', icon: 'dashboard' },
  { href: '/brand/verify', label: 'Verify', icon: 'fact_check' },
  { href: '/brand/products', label: 'Products', icon: 'inventory_2' },
  { href: '/brand/esg', label: 'ESG Reports', icon: 'assessment' },
  { href: '/brand/rules', label: 'Verification Rules', icon: 'rule' },
  { href: '/brand/rewards', label: 'Reward Settings', icon: 'stars' },
  { href: '/brand/insights', label: 'Consumer Insights', icon: 'insights' },
  { href: '/brand/integrations', label: 'Integrations', icon: 'hub' },
  { href: '/brand/team', label: 'Team & Login', icon: 'group' },
  { href: '/brand/settings', label: 'Settings & Billing', icon: 'settings' },
];

export function BrandShell({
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
      portalLabel="Brand Admin"
      guardrailNote="Aggregated data only. Individual customer PII is never exposed."
      guardrailIcon="shield_lock"
      navItems={BRAND_NAV}
      title={title}
      subtitle={subtitle}
      headerRight={headerRight}
    >
      {children}
    </PortalShell>
  );
}
