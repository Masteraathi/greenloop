import { createClient } from "https://esm.sh/@supabase/supabase-js@2";

const securityHeaders = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, x-client-info, apikey, content-type",
  "X-Content-Type-Options": "nosniff",
  "Cache-Control": "no-store",
};

const EMAIL_RE = /^[^\s@]{1,64}@[^\s@]{1,253}\.[^\s@]{2,}$/;

function sanitizeDisplayName(value: unknown, fallbackEmail: string): string {
  const raw = String(value || fallbackEmail.split("@")[0] || "Member");
  return raw.replace(/[<>&"'`\u0000-\u001F\u007F]/g, "").trim().slice(0, 80) || "Member";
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
    const { email, password, display_name } = await req.json();
    const cleanEmail = String(email || "").trim().toLowerCase();
    const cleanPassword = String(password || "");

    if (!EMAIL_RE.test(cleanEmail) || cleanEmail.length > 254 || cleanPassword.length < 6 || cleanPassword.length > 128) {
      return new Response(
        JSON.stringify({ error: "Provide a valid email and a password between 6 and 128 characters." }),
        { status: 400, headers: { ...securityHeaders, "Content-Type": "application/json" } }
      );
    }

    const supabaseUrl = Deno.env.get("SUPABASE_URL")!;
    const serviceRoleKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")!;
    const adminClient = createClient(supabaseUrl, serviceRoleKey);

    const { data, error } = await adminClient.auth.admin.createUser({
      email: cleanEmail,
      password: cleanPassword,
      email_confirm: true,
      user_metadata: {
        display_name: sanitizeDisplayName(display_name, cleanEmail),
      },
    });

    if (error) {
      const status = error.message.toLowerCase().includes("already") ? 409 : 400;
      return new Response(JSON.stringify({ error: error.message }), {
        status,
        headers: { ...securityHeaders, "Content-Type": "application/json" },
      });
    }

    return new Response(
      JSON.stringify({ user: { id: data.user.id, email: data.user.email } }),
      { headers: { ...securityHeaders, "Content-Type": "application/json" } }
    );
  } catch (err) {
    return new Response(JSON.stringify({ error: (err as Error).message }), {
      status: 500,
      headers: { ...securityHeaders, "Content-Type": "application/json" },
    });
  }
});
