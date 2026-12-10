// Cloudflare Worker proxy for the AI RPG app. Talks to OpenAI (default) or Venice AI.
// Secrets:  wrangler secret put OPENAI_API_KEY   (or VENICE_API_KEY if PROVIDER = "venice")
//           wrangler secret put APP_TOKEN        (any long random string; the app sends it)
// Vars (wrangler.toml): PROVIDER, CHAT_MODEL, IMAGE_MODEL, IMAGE_QUALITY
// Routes: POST /turn (JSON reply), POST /turn-stream (live text), POST /image ({prompt, size?})

const PROVIDERS = {
  openai: { base: "https://api.openai.com/v1", key: env => env.OPENAI_API_KEY },
  venice: { base: "https://api.venice.ai/api/v1", key: env => env.VENICE_API_KEY }
};
const provider = env => (env.PROVIDER || "openai").toLowerCase() === "venice" ? "venice" : "openai";

// Pull the first {...} JSON object out of a reply, in case the model adds extra text or code fences.
function extractJson(text) {
  const cleaned = text.replace(/```json|```/g, "").trim();
  const start = cleaned.indexOf("{");
  const end = cleaned.lastIndexOf("}");
  if (start === -1 || end === -1) throw new Error("no JSON in reply");
  return JSON.parse(cleaned.slice(start, end + 1));
}

async function call(env, path, payload) {
  const p = PROVIDERS[provider(env)];
  return fetch(`${p.base}${path}`, {
    method: "POST",
    headers: { "Authorization": `Bearer ${p.key(env)}`, "Content-Type": "application/json" },
    body: JSON.stringify(payload)
  });
}

function chatPayload(env, messages, extra = {}) {
  const base = { model: env.CHAT_MODEL, messages, response_format: { type: "json_object" }, ...extra };
  if (provider(env) === "venice") {
    base.temperature = 0.9;
    base.venice_parameters = { include_venice_system_prompt: env.KEEP_VENICE_PROMPT !== "false" };
  }
  return base;
}

function imagePayload(env, prompt, size) {
  const ok = ["1024x1024", "1024x1536", "1536x1024"];
  const s = ok.includes(size) ? size : "1024x1024";
  if (provider(env) === "venice") return { model: env.IMAGE_MODEL, prompt, size: s, n: 1 };
  return { model: env.IMAGE_MODEL, prompt, size: s, n: 1, quality: env.IMAGE_QUALITY || "medium" };
}

export default {
  async fetch(req, env) {
    if (req.method !== "POST") return new Response("POST only", { status: 405 });
    if (req.headers.get("X-App-Token") !== env.APP_TOKEN) return new Response("unauthorized", { status: 401 });

    const url = new URL(req.url);
    const body = await req.json();

    if (url.pathname === "/turn") {
      // Try up to 2 times in case the model returns malformed JSON.
      for (let attempt = 0; attempt < 2; attempt++) {
        const r = await call(env, "/chat/completions", chatPayload(env, body.messages));
        if (!r.ok) return new Response(await r.text(), { status: r.status });
        const j = await r.json();
        try {
          return Response.json(extractJson(j.choices[0].message.content));
        } catch (e) { /* retry */ }
      }
      return new Response("model returned invalid JSON", { status: 502 });
    }

    if (url.pathname === "/turn-stream") {
      // Pass the server-sent events straight through; the app assembles and parses the JSON.
      const r = await call(env, "/chat/completions", chatPayload(env, body.messages, { stream: true }));
      if (!r.ok) return new Response(await r.text(), { status: r.status });
      return new Response(r.body, {
        headers: { "Content-Type": "text/event-stream", "Cache-Control": "no-cache" }
      });
    }

    if (url.pathname === "/image") {
      const r = await call(env, "/images/generations", imagePayload(env, body.prompt, body.size));
      if (!r.ok) {
        // Pass the reason back (for example a content-policy refusal) so the app can show it.
        const err = await r.text();
        return Response.json({ url: null, error: err.slice(0, 300) });
      }
      const j = await r.json();
      const item = j.data?.[0];
      // OpenAI GPT Image models return base64 PNG; Venice may return a URL or base64 webp.
      const mime = provider(env) === "venice" ? "image/webp" : "image/png";
      const out = item?.url ?? (item?.b64_json ? `data:${mime};base64,${item.b64_json}` : null);
      return Response.json({ url: out });
    }

    return new Response("not found", { status: 404 });
  }
};
