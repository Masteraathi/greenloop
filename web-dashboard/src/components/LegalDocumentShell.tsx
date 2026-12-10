"use client";

import Link from "next/link";
import React from "react";
import { GreenLoopLogoMark } from "@/components/AdminShell";

export interface LegalSection {
  title: string;
  body: string[];
}

export function LegalDocumentShell({
  badge,
  title,
  updatedAt,
  summary,
  sections,
  activePage,
}: {
  badge: string;
  title: string;
  updatedAt: string;
  summary: string;
  sections: LegalSection[];
  activePage: "privacy" | "terms";
}) {
  return (
    <div className="min-h-screen bg-light-surface flex flex-col justify-between p-6 md:p-10">
      <header className="max-w-4xl w-full mx-auto flex flex-wrap items-center justify-between gap-4 pb-6 border-b border-light-outline-variant">
        <Link href="/" className="flex items-center gap-3">
          <GreenLoopLogoMark className="w-10 h-10" />
          <div>
            <span className="font-headline text-[20px] font-semibold text-light-on-surface block leading-tight">
              GreenLoop
            </span>
            <span className="font-label text-[12px] text-light-on-surface-variant">
              Privacy, Compliance &amp; Platform Governance
            </span>
          </div>
        </Link>

        <nav aria-label="Legal navigation" className="flex items-center gap-2">
          <Link
            href="/privacy"
            className={`px-3.5 py-1.5 rounded-full font-label text-[13px] font-semibold border transition-colors ${
              activePage === "privacy"
                ? "bg-light-primary text-light-on-primary border-light-primary"
                : "bg-light-surface-container-lowest text-light-on-surface-variant border-light-outline-variant hover:text-light-on-surface"
            }`}
          >
            Privacy Policy
          </Link>
          <Link
            href="/terms"
            className={`px-3.5 py-1.5 rounded-full font-label text-[13px] font-semibold border transition-colors ${
              activePage === "terms"
                ? "bg-light-primary text-light-on-primary border-light-primary"
                : "bg-light-surface-container-lowest text-light-on-surface-variant border-light-outline-variant hover:text-light-on-surface"
            }`}
          >
            Terms &amp; Conditions
          </Link>
          <Link
            href="/"
            className="px-3.5 py-1.5 rounded-full font-label text-[13px] font-semibold bg-light-surface-container text-light-on-surface hover:bg-light-surface-container-high transition-colors"
          >
            Back to Portal
          </Link>
        </nav>
      </header>

      <main className="max-w-4xl w-full mx-auto my-8 flex flex-col gap-6">
        <div className="rounded-2xl bg-light-surface-container-lowest border border-light-outline-variant p-6 md:p-8 flex flex-col gap-3">
          <span className="inline-flex w-fit items-center gap-1.5 px-3 py-1 rounded-full bg-success-container text-on-success-container font-label text-[12px] font-semibold">
            {badge}
          </span>
          <h1 className="font-display text-[30px] md:text-[34px] leading-tight font-bold text-light-on-surface">
            {title}
          </h1>
          <p className="font-mono text-[12px] text-light-on-surface-variant">Last updated: {updatedAt}</p>
          <p className="font-body text-[15px] leading-relaxed text-light-on-surface-variant">{summary}</p>
        </div>

        <div className="flex flex-col gap-4">
          {sections.map((section, idx) => (
            <section
              key={section.title}
              className="rounded-2xl bg-light-surface-container-lowest border border-light-outline-variant p-6 flex flex-col gap-2.5"
            >
              <h2 className="font-headline text-[18px] font-semibold text-light-on-surface">
                {idx + 1}. {section.title}
              </h2>
              {section.body.map((paragraph, pIdx) => (
                <p key={pIdx} className="font-body text-[14px] leading-relaxed text-light-on-surface-variant">
                  {paragraph}
                </p>
              ))}
            </section>
          ))}
        </div>
      </main>

      <footer className="max-w-4xl w-full mx-auto pt-6 border-t border-light-outline-variant flex flex-wrap items-center justify-between gap-3 text-[12px] font-label text-light-on-surface-variant">
        <span>GreenLoop Platform • Verified Sustainability &amp; Scope 3 Operations</span>
        <div className="flex items-center gap-4">
          <Link href="/privacy" className="hover:text-light-on-surface underline-offset-2 hover:underline">
            Privacy Policy
          </Link>
          <Link href="/terms" className="hover:text-light-on-surface underline-offset-2 hover:underline">
            Terms &amp; Conditions
          </Link>
          <Link href="/" className="hover:text-light-on-surface underline-offset-2 hover:underline">
            Admin Sign In
          </Link>
        </div>
      </footer>
    </div>
  );
}
