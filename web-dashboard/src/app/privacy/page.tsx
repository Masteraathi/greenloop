import { LegalDocumentShell, LegalSection } from "@/components/LegalDocumentShell";

const sections: LegalSection[] = [
  {
    title: "Data We Collect & Why",
    body: [
      "Consumer accounts store your email address, display name, handle, optional bio, visibility preferences, registered product IDs, and eco-action records (cold wash, repair, slow delivery, or end-of-life return) required to compute verified CO2e impact and reward points.",
      "Brand Admin and Platform Admin accounts store organization membership, role permissions (viewer, editor, admin, or platform super admin), and immutable administrative audit records.",
    ],
  },
  {
    title: "EXIF & GPS Metadata Stripping on Proof Media",
    body: [
      "Before any Tier 2 or Tier 3 proof image leaves the Android app, GreenLoop strips EXIF camera metadata, device identifiers, and GPS coordinates locally on-device and computes a SHA-256 fingerprint solely for duplicate-submission fraud prevention.",
      "Uploaded proof files reside in private Supabase Storage buckets protected by strict per-user and role-scoped authorization checks.",
    ],
  },
  {
    title: "Strict Tenant Isolation & Zero Consumer PII for Brands",
    body: [
      "PostgreSQL Row Level Security (RLS) enforces hard separation across roles. Brand Admins only receive aggregated Scope 3 impact totals, verification queue metadata, and product-level metrics—never consumer email addresses, phone numbers, handles, or community posts.",
      "Consumer profiles default to Private visibility. You control whether your profile is Private, Followers-only, or Public, and whether you opt in to monthly leaderboards.",
    ],
  },
  {
    title: "Encrypted Transport & Live WebSocket Updates",
    body: [
      "All REST, RPC, authentication, and real-time WebSocket traffic travels exclusively over TLS-encrypted HTTPS and WSS channels. Real-time updates enforce the same Row Level Security policies tied to your authenticated session token.",
    ],
  },
  {
    title: "Your Rights (GDPR & DPDP): Export & Deletion",
    body: [
      "You can export a complete machine-readable JSON archive of your profile, verified actions, rewards, and impact data anytime inside Privacy Settings.",
      "Deleting your account permanently erases your authentication credentials, personal profile, session tokens, and private uploaded media across proofs, post-media, and avatar storage buckets.",
    ],
  },
];

export default function PrivacyPolicyPage() {
  return (
    <LegalDocumentShell
      badge="GDPR & DPDP Compliant"
      title="Privacy Policy"
      updatedAt="December 2026"
      summary="GreenLoop collects the minimum data needed to verify real-world sustainability actions, issue rewards, and generate auditable Scope 3 metrics while protecting individual identity by default."
      sections={sections}
      activePage="privacy"
    />
  );
}
