import type { Metadata } from "next";
import "./globals.css";
import { GreenLoopProvider } from "@/lib/greenloop-context";

export const metadata: Metadata = {
  title: "GreenLoop — Brand & Platform Admin",
  description: "Sustainability verification, Scope 3 ESG reporting, and Trust & Safety operations powered by Supabase.",
};

export default function RootLayout({ children }: Readonly<{ children: React.ReactNode }>) {
  return (
    <html lang="en">
      <head>
        <link
          href="https://fonts.googleapis.com/css2?family=DM+Sans:wght@400;500;600&family=IBM+Plex+Mono:wght@500;600&family=Outfit:wght@600;700&display=swap"
          rel="stylesheet"
        />
        <link
          href="https://fonts.googleapis.com/css2?family=Material+Symbols+Outlined:wght,FILL@100..700,0..1&display=block"
          rel="stylesheet"
        />
      </head>
      <body className="bg-light-surface text-light-on-surface font-body antialiased">
        <GreenLoopProvider>{children}</GreenLoopProvider>
      </body>
    </html>
  );
}
