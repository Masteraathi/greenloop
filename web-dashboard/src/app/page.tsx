'use client';

import { useRouter } from 'next/navigation';
import { useState } from 'react';
import { loginWeb } from '@/lib/api';

export default function HomePage() {
  const router = useRouter();
  const [identifier, setIdentifier] = useState('brand@ecohome.io');
  const [password, setPassword] = useState('greenloop123');
  const [error, setError] = useState<string | null>(null);
  const [loading, setLoading] = useState(false);

  async function handleSignIn(targetEmail: string, targetPath: string) {
    setError(null);
    setLoading(true);
    try {
      await loginWeb(targetEmail, password);
      router.push(targetPath);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Login failed');
    } finally {
      setLoading(false);
    }
  }

  return (
    <div className="min-h-screen bg-light-surface flex flex-col items-center justify-center px-6 py-12">
      <div className="w-full max-w-3xl flex flex-col gap-8">
        <header className="flex items-center justify-between">
          <div>
            <h1 className="font-headline text-3xl font-bold text-light-primary">GreenLoop Web Portals</h1>
            <p className="font-body text-sm text-light-on-surface-variant mt-1">
              Select a workspace portal or sign in with your staff / admin credentials.
            </p>
          </div>
          <span className="px-3 py-1 rounded-full bg-success-container text-on-success-container font-mono text-xs">
            API Connected
          </span>
        </header>

        {error && (
          <div className="rounded-xl bg-light-error-container text-light-on-error-container px-4 py-3 text-sm font-label">
            {error}
          </div>
        )}

        <div className="grid grid-cols-1 md:grid-cols-2 gap-6">
          <section className="rounded-xl bg-light-surface-container-lowest border border-light-outline-variant p-6 flex flex-col justify-between gap-4 shadow-sm">
            <div>
              <span className="inline-flex items-center gap-1.5 px-2.5 py-1 rounded-full bg-light-surface-container text-xs font-label text-light-primary">
                <span className="material-symbols-outlined text-sm">storefront</span>
                Brand / Organisation Admin (10 Screens)
              </span>
              <h2 className="font-headline text-xl font-semibold mt-3">EcoHome Appliances</h2>
              <p className="text-sm text-light-on-surface-variant mt-1">
                Verify customer proofs, manage QR product catalogue, export Scope 3 Cat 11 & 12 ESG reports, and configure rules.
              </p>
            </div>
            <button
              type="button"
              disabled={loading}
              onClick={() => handleSignIn('brand@ecohome.io', '/brand')}
              className="w-full py-2.5 px-5 rounded-full bg-light-primary text-light-on-primary font-label text-sm font-semibold hover:bg-light-primary-container"
            >
              Enter Brand Admin Portal
            </button>
          </section>

          <section className="rounded-xl bg-light-surface-container-lowest border border-light-outline-variant p-6 flex flex-col justify-between gap-4 shadow-sm">
            <div>
              <span className="inline-flex items-center gap-1.5 px-2.5 py-1 rounded-full bg-light-secondary-container text-xs font-label text-light-on-secondary-container">
                <span className="material-symbols-outlined text-sm">admin_panel_settings</span>
                Platform Internal Admin (7 Screens)
              </span>
              <h2 className="font-headline text-xl font-semibold mt-3">GreenLoop Operations</h2>
              <p className="text-sm text-light-on-surface-variant mt-1">
                Review fraud & duplicate-hash queues, publish versioned emission factors, moderate reports, and audit logs.
              </p>
            </div>
            <button
              type="button"
              disabled={loading}
              onClick={() => handleSignIn('aarav@greenloop.io', '/platform')}
              className="w-full py-2.5 px-5 rounded-full bg-light-secondary text-light-on-secondary font-label text-sm font-semibold hover:opacity-90"
            >
              Enter Platform Admin Portal
            </button>
          </section>
        </div>

        <section className="rounded-xl bg-light-surface-container-low border border-light-outline-variant p-5 flex flex-wrap items-end gap-4">
          <label className="flex-1 min-w-[200px] flex flex-col gap-1">
            <span className="text-xs font-label font-semibold">Custom Email</span>
            <input
              value={identifier}
              onChange={(e) => setIdentifier(e.target.value)}
              className="rounded-md border border-light-outline-variant bg-light-surface-container-lowest px-3 py-2 text-sm"
            />
          </label>
          <label className="w-48 flex flex-col gap-1">
            <span className="text-xs font-label font-semibold">Password</span>
            <input
              type="password"
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              className="rounded-md border border-light-outline-variant bg-light-surface-container-lowest px-3 py-2 text-sm"
            />
          </label>
          <button
            type="button"
            disabled={loading}
            onClick={async () => {
              setError(null);
              setLoading(true);
              try {
                const s = await loginWeb(identifier, password);
                router.push(s.role === 'platform_admin' ? '/platform' : '/brand');
              } catch (err) {
                setError(err instanceof Error ? err.message : 'Login failed');
              } finally {
                setLoading(false);
              }
            }}
            className="px-5 py-2.5 rounded-full border border-light-outline-variant bg-light-surface-container-lowest text-light-primary font-label text-sm font-semibold"
          >
            Sign in
          </button>
        </section>
      </div>
    </div>
  );
}
