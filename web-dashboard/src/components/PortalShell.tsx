'use client';

import Link from 'next/link';
import { usePathname, useRouter } from 'next/navigation';
import { clearSession, getStoredSession } from '@/lib/api';
import { useEffect, useState } from 'react';

export interface NavItem {
  href: string;
  label: string;
  icon: string;
  badge?: number | string;
}

interface PortalShellProps {
  portalLabel: string;
  guardrailNote: string;
  guardrailIcon: string;
  navItems: NavItem[];
  title: string;
  subtitle: string;
  headerRight?: React.ReactNode;
  children: React.ReactNode;
}

const LOGO_SVG =
  'data:image/svg+xml;base64,PHN2ZyB4bWxucz0iaHR0cDovL3d3dy53My5vcmcvMjAwMC9zdmciIHZpZXdCb3g9IjYwIDQgMzYwIDM1NiIgcm9sZT0iaW1nIiBhcmlhLWxhYmVsPSJHcmVlbkxvb3AgbG9nbyBtYXJrIj48cmVjdCB4PSI2MCIgeT0iNCIgd2lkdGg9IjM2MCIgaGVpZ2h0PSIzNTYiIHJ4PSIxODAiIGZpbGw9IiNGNEVGRTMiLz48ZyB0cmFuc2Zvcm09InRyYW5zbGF0ZSg0MCwwKSI+PHBhdGggZmlsbD0ibm9uZSIgc3Ryb2tlPSIjMUU1QjNFIiBzdHJva2Utd2lkdGg9IjI0IiBzdHJva2UtbGluZWNhcD0icm91bmQiIGQ9Ik0yNjAgOTYgQTEyMCAxMjAgMCAxIDEgMTQwIDk2Ii8+PGcgdHJhbnNsYXRlKDI0MCw5NikiPjxwYXRoIGQ9Ik0wIDAgQy0zMiAtMjAgLTM0IC01NiAwIC04MiBDMzQgLTU2IDMyIC0yMCAwIDAgWiIgZmlsbD0iIzZEQkU1QSIvPjxwYXRoIGZpbGw9Im5vbmUiIHN0cm9rZT0iI0Y0RUZFMiIgc3Ryb2tlLXdpZHRoPSI0IiBzdHJva2UtbGluZWNhcD0icm91bmQiIGQ9Ik0wIC00IEwwIC02MCIvPjwvZz48L2c+PC9zdmc+';

export function PortalShell({
  portalLabel,
  guardrailNote,
  guardrailIcon,
  navItems,
  title,
  subtitle,
  headerRight,
  children,
}: PortalShellProps) {
  const pathname = usePathname();
  const router = useRouter();
  const [userLabel, setUserLabel] = useState<string>('Signed out');

  useEffect(() => {
    const s = getStoredSession();
    if (s?.display_name) setUserLabel(s.display_name);
    else if (s?.role) setUserLabel(s.role);
  }, []);

  return (
    <div className="min-h-screen flex bg-light-surface text-light-on-surface">
      <aside className="w-64 min-h-screen bg-light-surface-container-low border-r border-light-outline-variant p-4 flex flex-col justify-between shrink-0">
        <div className="flex flex-col gap-6">
          <Link href="/" className="flex items-center gap-2 px-2 pt-1">
            <img
              src={LOGO_SVG}
              alt="GreenLoop logo"
              className="w-9 h-9 rounded-full object-contain border border-light-outline-variant"
            />
            <div className="flex flex-col">
              <span className="font-headline text-base font-semibold text-light-on-surface">GreenLoop</span>
              <span className="font-label text-xs text-light-on-surface-variant">{portalLabel}</span>
            </div>
          </Link>

          <nav aria-label={`${portalLabel} navigation`} className="flex flex-col gap-1">
            {navItems.map((item) => {
              const active = pathname === item.href;
              return (
                <Link
                  key={item.href}
                  href={item.href}
                  className={
                    active
                      ? 'flex items-center justify-between px-3 py-2.5 rounded-md bg-light-primary text-light-on-primary font-label text-sm font-semibold'
                      : 'flex items-center justify-between px-3 py-2.5 rounded-md text-light-on-surface-variant hover:bg-light-surface-container font-label text-sm font-medium'
                  }
                >
                  <span className="flex items-center gap-3">
                    <span className="material-symbols-outlined text-base" aria-hidden="true">
                      {item.icon}
                    </span>
                    <span>{item.label}</span>
                  </span>
                  {item.badge !== undefined && (
                    <span className="px-2 py-0.5 rounded-full bg-light-secondary-container text-light-on-secondary-container font-mono text-xs">
                      {item.badge}
                    </span>
                  )}
                </Link>
              );
            })}
          </nav>
        </div>

        <div className="flex flex-col gap-3">
          <div className="rounded-md bg-light-surface-container p-3 border border-light-outline-variant flex items-start gap-2">
            <span className="material-symbols-outlined text-base text-light-primary shrink-0" aria-hidden="true">
              {guardrailIcon}
            </span>
            <span className="font-label text-xs text-light-on-surface-variant">{guardrailNote}</span>
          </div>
          <button
            type="button"
            onClick={() => {
              clearSession();
              router.push('/');
            }}
            className="text-left px-3 py-2 rounded-md text-xs font-label text-light-on-surface-variant hover:bg-light-surface-container"
          >
            Switch portal / Sign out ({userLabel})
          </button>
        </div>
      </aside>

      <div className="flex-1 flex flex-col min-w-0">
        <header className="px-8 py-4 border-b border-light-outline-variant bg-light-surface flex items-center justify-between gap-4">
          <div className="flex flex-col">
            <h1 className="font-headline text-[22px] leading-[28px] font-semibold text-light-on-surface">{title}</h1>
            <span className="font-label text-xs text-light-on-surface-variant">{subtitle}</span>
          </div>
          <div className="flex items-center gap-3">{headerRight}</div>
        </header>

        <main className="p-8 flex flex-col gap-6 max-w-6xl">{children}</main>
      </div>
    </div>
  );
}
