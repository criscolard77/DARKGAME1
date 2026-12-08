// Cloudflare Worker proxy for Venice AI.
// Secrets:  wrangler secret put VENICE_API_KEY
//           wrangler secret put APP_TOKEN        (any long random string; the app sends it)
// Vars (wrangler.toml): CHAT_MODEL, IMAGE_MODEL  (pick IDs from Venice's models list)
// Routes: POST /turn (JSON reply), POST /turn-stream (live text), POST /image

const BASE = "https://api.venice.ai/api/v1";

// Pull the first {...} JSON object out of a reply, in case the model adds extra text or code fences.
function extractJson(text) {
  const cleaned = text.replace(/```json|```/g, "").trim();
  const start = cleaned.indexOf("{");
  const end = cleaned.lastIndexOf("}");
  if (start === -1 || end === -1) throw new Error("no JSON in reply");
  return JSON.parse(cleaned.slice(start, end + 1));
}

async function venice(env, path, payload) {
  return fetch(`${BASE}${path}`, {
    method: "POST",
    headers: { "Authorization": `Bearer ${env.VENICE_API_KEY}`, "Content-Type": "application/json" },
    body: JSON.stringify(payload)
  });
}

function chatPayload(env, messages, extra = {}) {
  return {
    model: env.CHAT_MODEL,
    messages,
    temperature: 0.9,
    response_format: { type: "json_object" },   // remove if your chosen model rejects it
    venice_parameters: {
      // true = keep Venice's default (uncensored-leaning) system prompt in front of yours.
      include_venice_system_prompt: env.KEEP_VENICE_PROMPT !== "false"
    },
    ...extra
  };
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
        const r = await venice(env, "/chat/completions", chatPayload(env, body.messages));
        if (!r.ok) return new Response(await r.text(), { status: r.status });
        const j = await r.json();
        try {
          return Response.json(extractJson(j.choices[0].message.content));
        } catch (e) { /* retry */ }
      }
      return new Response("model returned invalid JSON", { status: 502 });
    }

    if (url.pathname === "/turn-stream") {
      // Pass Venice's server-sent events straight through; the app assembles and parses the JSON.
      const r = await venice(env, "/chat/completions", chatPayload(env, body.messages, { stream: true }));
      if (!r.ok) return new Response(await r.text(), { status: r.status });
      return new Response(r.body, {
        headers: { "Content-Type": "text/event-stream", "Cache-Control": "no-cache" }
      });
    }

    if (url.pathname === "/image") {
      const r = await venice(env, "/images/generations", {
        model: env.IMAGE_MODEL,
        prompt: body.prompt,
        size: "1024x1024",
        n: 1
      });
      if (!r.ok) return Response.json({ url: null });
      const j = await r.json();
      const item = j.data?.[0];
      // Venice may return a hosted URL or base64; the app accepts either as a Coil-loadable string.
      const out = item?.url ?? (item?.b64_json ? `data:image/webp;base64,${item.b64_json}` : null);
      return Response.json({ url: out });
    }

    return new Response("not found", { status: 404 });
  }
};
