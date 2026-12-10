import { LegalDocumentShell, LegalSection } from "@/components/LegalDocumentShell";

const sections: LegalSection[] = [
  {
    title: "Acceptance & Eligibility",
    body: [
      "By creating a GreenLoop account or signing in to the Brand Admin or Platform Admin portal, you agree to these Terms & Conditions and our Privacy Policy.",
      "You are responsible for safeguarding your login credentials, API keys, and any actions taken under your authenticated session.",
    ],
  },
  {
    title: "Verified Sustainability Actions & Proof Integrity",
    body: [
      "Only genuine product care actions (cold wash, repair, slow delivery, or circular return/recycle) performed on eligible registered products qualify for CO2e calculation and reward points.",
      "All avoided CO2e calculations and point awards are determined server-side using active versioned emission factors. Duplicate proof hashes, automated velocity anomalies (>3 actions/day or repeat 30-day submissions), or blurred/manipulated images are automatically flagged for review.",
    ],
  },
  {
    title: "Points, Budgets & Reward Redemptions",
    body: [
      "GreenLoop points have no monetary or cash value and may only be redeemed for active partner reward offers listed in the app.",
      "Awards are subject to each Brand's configured monthly points budget and monthly per-user CO2e cap. Append-only ledger entries cannot be altered once recorded; adjustments occur exclusively through corrective review records.",
    ],
  },
  {
    title: "Brand & Platform Governance Obligations",
    body: [
      "Brand Admins must review Tier 2 and Tier 3 proof submissions fairly, protect issued API keys, and export GHG Protocol Scope 3 Category 11 and Category 12 reports strictly for legitimate ESG reporting.",
      "Platform Admins are accountable for emission factor versioning, fraud triage, brand onboarding approvals, feature flag changes, and content moderation. Every Platform Admin decision requires a documented reason recorded in the immutable audit log.",
    ],
  },
  {
    title: "Community Standards & Enforcement",
    body: [
      "Community posts must remain truthful and free from spam, harassment, or fraudulent impact claims. Automated filters hold suspicious posts for moderation review.",
      "Accounts accumulating three upheld moderation strikes within 90 days are automatically suspended from posting for 30 days.",
    ],
  },
  {
    title: "Security, Anti-Tampering & Prohibited Conduct",
    body: [
      "You may not attempt SQL or query filter injection, modify client application state to escalate roles, probe unauthorized endpoints, scrape private data, reverse engineer protected release binaries, or bypass Row Level Security controls.",
      "GreenLoop reserves the right to revoke tokens, suspend offending accounts, and block compromised clients to protect platform integrity.",
    ],
  },
];

export default function TermsAndConditionsPage() {
  return (
    <LegalDocumentShell
      badge="Platform Terms"
      title="Terms & Conditions"
      updatedAt="December 2026"
      summary="These terms govern participation in the GreenLoop sustainability rewards network as well as Brand Admin ESG workflows and Platform Admin Trust & Safety operations."
      sections={sections}
      activePage="terms"
    />
  );
}
