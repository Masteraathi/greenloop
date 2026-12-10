import { createClient } from "https://esm.sh/@supabase/supabase-js@2";

const securityHeaders = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, x-client-info, apikey, content-type",
  "X-Content-Type-Options": "nosniff",
  "Cache-Control": "no-store",
};

const UUID_RE = /^[0-9a-f]{8}-[0-9a-f]{4}-[1-5][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/i;

interface CareStep {
  step: number;
  title: string;
  detail: string;
}

interface CareGuideRow {
  id: string;
  product_id: string | null;
  error_code: string;
  issue_title: string;
  appliance_category: string;
  severity: "low" | "moderate" | "critical_dispose";
  recommended_action: "repair" | "service_center" | "proper_dispose";
  symptoms: string;
  safety_warning: string;
  repair_steps: CareStep[];
  disposal_steps: CareStep[];
  ai_keywords: string[];
}

function cleanText(val: unknown, maxLen: number): string {
  return String(val ?? "")
    .replace(/[\u0000-\u0008\u000B\u000C\u000E-\u001F\u007F]/g, "")
    .trim()
    .slice(0, maxLen);
}

function defaultDisposalForCategory(category: string, productName: string): CareStep[] {
  const cat = category.toLowerCase();
  if (cat.includes("electronic") || cat.includes("laptop")) {
    return [
      { step: 1, title: "Back up & factory wipe storage", detail: `Erase personal data on ${productName} before disposal.` },
      { step: 2, title: "Isolate lithium battery terminals", detail: "Do not puncture or crush battery packs; cover terminals with non-conductive tape." },
      { step: 3, title: "Certified e-waste drop-off", detail: "Take to an authorized R2/WEEE electronics recycler (never municipal trash) and log Return in GreenLoop." },
    ];
  }
  if (cat.includes("appliance")) {
    return [
      { step: 1, title: "Unplug & discharge safely", detail: `Disconnect ${productName} from mains power and allow 20 minutes for internal capacitors to discharge; drain any water or defrost frost.` },
      { step: 2, title: "Keep sealed circuits intact", detail: "Do not cut sealed refrigerant copper lines, crack PCBs, or vent compressor gases." },
      { step: 3, title: "Authorized WEEE appliance pickup", detail: "Schedule brand take-back or certified WEEE large-appliance recycling so metals, copper, and plastics are safely recovered." },
    ];
  }
  return [
    { step: 1, title: "Clean & empty item", detail: `Wash or wipe ${productName} and remove detachable accessories.` },
    { step: 2, title: "Partner take-back / material recovery", detail: "Deliver to a brand circular take-back bin or certified material recycler." },
  ];
}

function scoreGuide(guide: CareGuideRow, query: string, errorCodeInput: string, productId: string): number {
  let score = 0;
  const normCode = errorCodeInput.trim().toLowerCase();
  const guideCode = guide.error_code.toLowerCase();
  if (guide.product_id === productId) score += 20;
  if (normCode && guideCode === normCode) score += 120;
  else if (normCode && guideCode.includes(normCode)) score += 70;

  const q = `${query} ${normCode}`.toLowerCase();
  if (q.includes(guideCode)) score += 90;
  for (const kw of guide.ai_keywords || []) {
    if (kw && q.includes(kw.toLowerCase())) score += 28;
  }
  for (const word of q.split(/[^a-z0-9]+/).filter((w) => w.length >= 3)) {
    if (guide.issue_title.toLowerCase().includes(word)) score += 14;
    if (guide.symptoms.toLowerCase().includes(word)) score += 8;
  }
  return score;
}

function fallbackDiagnosis(
  productName: string,
  category: string,
  query: string,
  errorCodeInput: string,
  guides: CareGuideRow[],
  productId: string
) {
  const ranked = [...guides]
    .map((g) => ({ guide: g, score: scoreGuide(g, query, errorCodeInput, productId) }))
    .sort((a, b) => b.score - a.score);

  const best = ranked[0];
  const criticalSignals = /(smoke|spark|fire|burn|burnt|swollen|bulg|melt|shock|breaker|trip|chemical smell|gas leak|dispose|throw away|recycle)/i;
  const wantsDispose = criticalSignals.test(`${query} ${errorCodeInput}`);

  if (best && best.score >= 30) {
    const g = best.guide;
    const finalAction = wantsDispose && g.severity === "critical_dispose" ? "proper_dispose" : g.recommended_action;
    const finalSeverity = wantsDispose && g.severity !== "critical_dispose" && /(smoke|spark|burn|swollen|shock)/i.test(query)
      ? "critical_dispose"
      : g.severity;

    return {
      source: "brand-knowledge-ai",
      matched_guide_id: g.id,
      error_code: g.error_code,
      diagnosis: `${g.issue_title}: ${g.symptoms}`,
      severity: finalSeverity,
      recommended_action: finalSeverity === "critical_dispose" ? "proper_dispose" : finalAction,
      safety_warning:
        g.safety_warning ||
        "Unplug from mains power and allow electrical components to cool before inspecting or transporting.",
      repair_steps: Array.isArray(g.repair_steps) ? g.repair_steps : [],
      disposal_steps:
        Array.isArray(g.disposal_steps) && g.disposal_steps.length > 0
          ? g.disposal_steps
          : defaultDisposalForCategory(category, productName),
    };
  }

  const isCritical = wantsDispose;
  return {
    source: "brand-knowledge-ai",
    matched_guide_id: null,
    error_code: errorCodeInput || (isCritical ? "HAZARD" : "GENERAL"),
    diagnosis: isCritical
      ? `Potential electrical or thermal hazard detected on ${productName}. Stop use immediately and follow proper certified e-waste disposal steps.`
      : `Symptom assessment for ${productName}: "${query || errorCodeInput}". Start with safe visual inspection and basic maintenance before deciding on service or recycling.`,
    severity: isCritical ? "critical_dispose" : "moderate",
    recommended_action: isCritical ? "proper_dispose" : "repair",
    safety_warning: isCritical
      ? "DO NOT plug back in, open sealed cooling/battery housings, or place damaged electronics into household trash."
      : "Unplug mains power and wear dry insulated gloves before checking filters, vents, cables, or fuses.",
    repair_steps: isCritical
      ? [
          { step: 1, title: "Isolate power & let cool", detail: "Disconnect wall plug or switch off breaker and keep appliance on a non-flammable surface for 30 minutes." },
          { step: 2, title: "Request authorized diagnostics", detail: "Do not run DIY internal high-voltage repairs; schedule certified repair or move to proper e-waste disposal." },
        ]
      : [
          { step: 1, title: "Power reset & cable inspection", detail: "Switch off and unplug for 60 seconds; inspect plug prongs, cord insulation, and wall socket." },
          { step: 2, title: "Clear vents, seals, and filters", detail: "Remove lint, dust buildup, or food/debris from intake filters, fans, or door gaskets." },
          { step: 3, title: "Verify or escalate to service", detail: "Run a short diagnostic cycle; if the fault persists, log Service Center review or follow proper e-waste disposal below." },
        ],
    disposal_steps: defaultDisposalForCategory(category, productName),
  };
}

async function tryGeminiDiagnosis(
  apiKey: string,
  productName: string,
  category: string,
  query: string,
  errorCodeInput: string,
  guides: CareGuideRow[]
) {
  const prompt = [
    `You are GreenLoop's Appliance & Product Repair and Proper E-Waste Disposal Assistant.`,
    `Product: ${productName} (${category})`,
    `User error code input: "${errorCodeInput || "none"}"`,
    `User problem description: "${query || "none"}"`,
    `Brand Admin Official Guides JSON: ${JSON.stringify(guides.slice(0, 12))}`,
    `Task: Match the closest Brand Admin guide if applicable, prioritize user electrical/battery safety, tell the consumer clearly what the problem is, whether to repair/use service center/properly dispose, and provide numbered repair_steps and disposal_steps (always include proper WEEE/battery/refrigerant disposal instructions).`,
    `Respond strictly as JSON matching keys: matched_guide_id (string|null), error_code (string), diagnosis (string), severity ("low"|"moderate"|"critical_dispose"), recommended_action ("repair"|"service_center"|"proper_dispose"), safety_warning (string), repair_steps (array of {step,title,detail}), disposal_steps (array of {step,title,detail}).`,
  ].join("\n");

  const res = await fetch(
    `https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent?key=${encodeURIComponent(apiKey)}`,
    {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({
        contents: [{ role: "user", parts: [{ text: prompt }] }],
        generationConfig: { responseMimeType: "application/json", temperature: 0.2 },
      }),
    }
  );
  if (!res.ok) return null;
  const body = await res.json();
  const text = body?.candidates?.[0]?.content?.parts?.[0]?.text;
  if (!text) return null;
  const parsed = JSON.parse(text);
  return { source: "gemini-2.5-flash", ...parsed };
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

    const body = await req.json();
    const productId = cleanText(body.productId, 64);
    const problemText = cleanText(body.problemText, 600);
    const errorCode = cleanText(body.errorCode, 40).toUpperCase();

    if (!UUID_RE.test(productId)) {
      return new Response(JSON.stringify({ error: "Valid productId required" }), {
        status: 400,
        headers: { ...securityHeaders, "Content-Type": "application/json" },
      });
    }
    if (!problemText && !errorCode) {
      return new Response(JSON.stringify({ error: "Describe the issue or enter an error code" }), {
        status: 400,
        headers: { ...securityHeaders, "Content-Type": "application/json" },
      });
    }

    const supabaseUrl = Deno.env.get("SUPABASE_URL")!;
    const anonKey = Deno.env.get("SUPABASE_ANON_KEY")!;
    const client = createClient(supabaseUrl, anonKey, {
      global: { headers: { Authorization: authHeader } },
    });

    const { data: product, error: prodErr } = await client
      .from("products")
      .select("id, brand_id, name, category")
      .eq("id", productId)
      .maybeSingle();

    if (prodErr || !product) {
      return new Response(JSON.stringify({ error: "Product not found" }), {
        status: 404,
        headers: { ...securityHeaders, "Content-Type": "application/json" },
      });
    }

    const { data: guides } = await client
      .from("product_care_guides")
      .select("*")
      .eq("brand_id", product.brand_id)
      .eq("is_active", true);

    const guideRows = ((guides || []) as CareGuideRow[]).filter(
      (g) => !g.product_id || g.product_id === product.id
    );

    const geminiKey = Deno.env.get("GEMINI_API_KEY");
    let result = null;
    if (geminiKey) {
      try {
        result = await tryGeminiDiagnosis(geminiKey, product.name, product.category, problemText, errorCode, guideRows);
      } catch {
        result = null;
      }
    }

    if (!result) {
      result = fallbackDiagnosis(product.name, product.category, problemText, errorCode, guideRows, product.id);
    }

    return new Response(JSON.stringify({ product_id: product.id, product_name: product.name, ...result }), {
      headers: { ...securityHeaders, "Content-Type": "application/json" },
    });
  } catch (err) {
    return new Response(JSON.stringify({ error: (err as Error).message }), {
      status: 400,
      headers: { ...securityHeaders, "Content-Type": "application/json" },
    });
  }
});
