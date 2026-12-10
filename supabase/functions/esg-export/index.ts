import { createClient } from "https://esm.sh/@supabase/supabase-js@2";

const securityHeaders = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, x-client-info, apikey, content-type",
  "X-Content-Type-Options": "nosniff",
  "Cache-Control": "no-store",
};

const UUID_RE = /^[0-9a-f]{8}-[0-9a-f]{4}-[1-5][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/i;

function sanitizeCsvCell(value: unknown): string {
  const raw = String(value ?? "").replace(/[\u0000-\u0008\u000B\u000C\u000E-\u001F]/g, "");
  const safe = /^[=+\-@\t\r]/.test(raw) ? `'${raw}` : raw;
  return `"${safe.replace(/"/g, '""')}"`;
}

Deno.serve(async (req) => {
  if (req.method === "OPTIONS") {
    return new Response("ok", { headers: securityHeaders });
  }
  if (req.method !== "POST") {
    return new Response(JSON.stringify({ error: "Method not allowed" }), {
      status: 405,
      headers: { ...securityHeaders, "Content-Type": "application/json" },
    });
  }

  try {
    const authHeader = req.headers.get("Authorization") || "";
    if (!authHeader.startsWith("Bearer ")) {
      return new Response(JSON.stringify({ error: "Missing Authorization header" }), {
        status: 401,
        headers: { ...securityHeaders, "Content-Type": "application/json" },
      });
    }

    const { brandId, start, end } = await req.json();
    if (typeof brandId !== "string" || !UUID_RE.test(brandId)) {
      return new Response(JSON.stringify({ error: "Invalid brandId" }), {
        status: 400,
        headers: { ...securityHeaders, "Content-Type": "application/json" },
      });
    }

    const startDate = new Date(String(start || ""));
    const endDate = new Date(String(end || ""));
    if (Number.isNaN(startDate.getTime()) || Number.isNaN(endDate.getTime())) {
      return new Response(JSON.stringify({ error: "Invalid date range" }), {
        status: 400,
        headers: { ...securityHeaders, "Content-Type": "application/json" },
      });
    }

    const supabaseUrl = Deno.env.get("SUPABASE_URL")!;
    const anonKey = Deno.env.get("SUPABASE_ANON_KEY")!;

    const client = createClient(supabaseUrl, anonKey, {
      global: { headers: { Authorization: authHeader } },
    });

    const { data, error } = await client.rpc("get_brand_esg_report", {
      p_brand_id: brandId,
      p_start: startDate.toISOString(),
      p_end: endDate.toISOString(),
    });
    if (error) throw error;

    const rows = [
      ["Scope 3 Category", "Actions", "Verified Actions", "Avoided CO2e (kg)", "Methodology", "Factor Version"],
      ...(data.categories || []).map((c: Record<string, unknown>) => [
        c.category,
        c.actions_label,
        c.verified_actions,
        c.avoided_co2e_kg,
        c.methodology,
        data.factor_version,
      ]),
    ];

    const csv = rows.map((r) => r.map(sanitizeCsvCell).join(",")).join("\n");

    return new Response(csv, {
      headers: {
        ...securityHeaders,
        "Content-Type": "text/csv; charset=utf-8",
        "Content-Disposition": 'attachment; filename="greenloop-esg-report.csv"',
      },
    });
  } catch (err) {
    return new Response(JSON.stringify({ error: (err as Error).message }), {
      status: 400,
      headers: { ...securityHeaders, "Content-Type": "application/json" },
    });
  }
});
