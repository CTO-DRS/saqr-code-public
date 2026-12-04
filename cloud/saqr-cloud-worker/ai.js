// Multi-provider free-tier AI router with automatic failover.
// POST /ai/chat  (OpenAI-compatible body). Providers are used in order; a provider is
// skipped when its key is absent or it is cooling down after a 429/5xx.
// Per-install daily quota uses KV (binding KV, optional); kill switch: env.AI_DISABLED="1".
export const PROVIDERS = [
  // maxTok = rough request size the provider's free tier can take per call (Groq free is 8000 tokens per minute per model).
  { id: "groq", base: "https://api.groq.com/openai/v1", key: "GROQ_KEY", model: "openai/gpt-oss-120b", train: false, maxTok: 6000 },
  { id: "groq-20b", base: "https://api.groq.com/openai/v1", key: "GROQ_KEY", model: "openai/gpt-oss-20b", train: false, maxTok: 6000 },
  { id: "groq-qwen", base: "https://api.groq.com/openai/v1", key: "GROQ_KEY", model: "qwen/qwen3.8-27b", train: false, maxTok: 6000 },
  { id: "workers-ai", kind: "cf", model: "@cf/meta/llama-3.3-70b-instruct-fp8-fast", train: false, maxTok: 20000 },
  { id: "gemini", base: "https://generativelanguage.googleapis.com/v1beta/openai", key: "GEMINI_KEY", model: "gemini-flash-lite-latest", train: true },
  { id: "gemini-3-flash", base: "https://generativelanguage.googleapis.com/v1beta/openai", key: "GEMINI_KEY", model: "gemini-3-flash-preview", train: true },
  { id: "gemini-3-lite", base: "https://generativelanguage.googleapis.com/v1beta/openai", key: "GEMINI_KEY", model: "gemini-3.1-flash-lite", train: true },
  { id: "nvidia", base: "https://integrate.api.nvidia.com/v1", key: "NVIDIA_KEY", model: "meta/llama-3.3-70b-instruct", train: false },
  { id: "sambanova", base: "https://api.sambanova.ai/v1", key: "SAMBANOVA_KEY", model: "Meta-Llama-3.3-70B-Instruct", train: false },
  { id: "cohere", base: "https://api.cohere.ai/compatibility/v1", key: "COHERE_KEY", model: "command-r-plus", train: false },
  { id: "openrouter", base: "https://openrouter.ai/api/v1", key: "OPENROUTER_KEY", model: "meta-llama/llama-3.3-70b-instruct:free", train: false },
];
const DAILY_LIMIT = 200; // requests per install per day
const COOLDOWN_S = 120;
const j = (o, s = 200, h = {}) => new Response(JSON.stringify(o), { status: s, headers: { "content-type": "application/json", ...h } });

export function estTokens(body) { return Math.ceil(JSON.stringify(body || {}).length / 3); }

export function pickProviders(env, cool, tok = 0) {
  return PROVIDERS.filter((p) => (!p.maxTok || tok <= p.maxTok) && (p.kind === "cf" ? !!env.AI : !!env[p.key]) && !cool.has(p.id) && env["OFF_" + p.id.toUpperCase().replace(/-/g, "_")] !== "1");
}
export async function quotaOk(env, install) {
  if (!env.KV || !install) return true;
  const k = `q:${install}:${new Date().toISOString().slice(0, 10)}`;
  const n = Number(await env.KV.get(k)) || 0;
  if (n >= DAILY_LIMIT) return false;
  await env.KV.put(k, String(n + 1), { expirationTtl: 172800 });
  return true;
}
async function cooling(env) {
  const s = new Set();
  if (!env.KV) return s;
  for (const p of PROVIDERS) if (await env.KV.get("cool:" + p.id)) s.add(p.id);
  return s;
}
// Convert Workers AI SSE ({"response":"..."}) into OpenAI chat.completion.chunk SSE.
export function cfToOpenAiSse(stream) {
  const dec = new TextDecoder(), enc = new TextEncoder();
  let buf = "";
  const chunk = (t) => enc.encode("data: " + JSON.stringify({ object: "chat.completion.chunk", choices: [{ index: 0, delta: { content: t }, finish_reason: null }] }) + "\n\n");
  return stream.pipeThrough(new TransformStream({
    transform(c, ctl) {
      buf += dec.decode(c, { stream: true });
      let i;
      while ((i = buf.indexOf("\n")) >= 0) {
        const line = buf.slice(0, i).trim(); buf = buf.slice(i + 1);
        if (!line.startsWith("data:")) continue;
        const d = line.slice(5).trim();
        if (d === "[DONE]") continue;
        try { const t = JSON.parse(d).response; if (t) ctl.enqueue(chunk(t)); } catch {}
      }
    },
    flush(ctl) { ctl.enqueue(enc.encode("data: " + JSON.stringify({ object: "chat.completion.chunk", choices: [{ index: 0, delta: {}, finish_reason: "stop" }] }) + "\n\ndata: [DONE]\n\n")); },
  }));
}
// Gemini 3 wants a thought_signature on every earlier tool call, which other providers never produced: send the history as plain text.
export function flattenTools(body) {
  const names = {};
  const messages = body.messages.map((m) => {
    if (m.role === "assistant" && m.tool_calls) {
      m.tool_calls.forEach((t) => { names[t.id] = t.function.name; });
      return { role: "assistant", content: (m.content || "") + m.tool_calls.map((t) => `\n[called tool ${t.function.name} ${t.function.arguments}]`).join("") };
    }
    if (m.role === "tool") return { role: "user", content: `[tool result for ${names[m.tool_call_id] || "tool"}]\n${m.content}` };
    return m;
  });
  return { ...body, messages };
}
function safeJson(a) { try { return typeof a === "string" ? JSON.parse(a || "{}") : a || {}; } catch { return {}; } }
export async function handleChat(req, env, inst) {
  if (env.AI_DISABLED === "1") return j({ error: "ai disabled" }, 503);
  const install = inst || (req.headers.get("x-saqr-install") || "").slice(0, 64).replace(/[^A-Za-z0-9_-]/g, "");
  if (!(await quotaOk(env, install))) return j({ error: "daily quota reached" }, 429);
  let body; try { body = await req.json(); } catch { return j({ error: "bad json" }, 400); }
  if (!body.max_tokens && !body.max_completion_tokens) body.max_tokens = 4096;
  const tok = estTokens(body);
  const tried = [];
  const hint = req.headers.get("x-saqr-only");
  const cands = pickProviders(env, await cooling(env), tok).filter((x) => !hint || x.id === hint);
  for (let round = 0; round < 2; round++) {
   if (round === 1) { if (!tried.some((t) => /:429$/.test(t)) || hint) break; await new Promise((r) => setTimeout(r, 4000)); tried.push("retry"); }
   for (const p of cands) {
    if (round === 1 && !tried.some((t) => t === p.id + ":429")) continue;
    try {
      let r;
      if (p.kind === "cf") {
        if (body.tools && body.tools.length) {
          const msgs = body.messages.map((m) => (m.role === "assistant" && m.content == null ? { ...m, content: "" } : m));
          const out = await env.AI.run(p.model, { messages: msgs, tools: body.tools, max_tokens: body.max_tokens || 2048 });
          const calls = (out.tool_calls || []).map((t, i) => ({ index: i, id: "call_" + Math.random().toString(36).slice(2, 11), type: "function", function: { name: t.name, arguments: typeof t.arguments === "string" ? t.arguments : JSON.stringify(t.arguments || {}) } }));
          if (!calls.length && !out.response) throw new Error("empty");
          const enc = new TextEncoder();
          const ch = (delta, fr) => "data: " + JSON.stringify({ object: "chat.completion.chunk", choices: [{ index: 0, delta, finish_reason: fr }] }) + "\n\n";
          const sse = ch(calls.length ? { tool_calls: calls } : { content: out.response || "" }, null) + ch({}, calls.length ? "tool_calls" : "stop") + "data: [DONE]\n\n";
          if (!body.stream) return j({ id: "cf", object: "chat.completion", model: p.model, choices: [{ index: 0, message: { role: "assistant", content: out.response || null, tool_calls: calls.length ? calls : undefined }, finish_reason: calls.length ? "tool_calls" : "stop" }] }, 200, { "x-saqr-provider": p.id, "x-saqr-train": "0" });
          return new Response(enc.encode(sse), { status: 200, headers: { "content-type": "text/event-stream", "x-saqr-provider": p.id, "x-saqr-train": "0" } });
        }
        if (body.stream) {
          const st = await env.AI.run(p.model, { messages: body.messages, max_tokens: body.max_tokens || 2048, stream: true });
          return new Response(cfToOpenAiSse(st), { status: 200, headers: { "content-type": "text/event-stream", "x-saqr-provider": p.id, "x-saqr-train": "0" } });
        }
        const out = await env.AI.run(p.model, { messages: body.messages, max_tokens: body.max_tokens || 1024 });
        const text = out.response ?? "";
        return j({ id: "cf", object: "chat.completion", model: p.model, choices: [{ index: 0, message: { role: "assistant", content: text }, finish_reason: "stop" }] }, 200, { "x-saqr-provider": p.id, "x-saqr-train": "0" });
      }
      r = await fetch(p.base + "/chat/completions", { method: "POST", headers: { "content-type": "application/json", authorization: "Bearer " + env[p.key] }, body: JSON.stringify({ ...(p.id.startsWith("gemini") ? flattenTools(body) : body), model: p.model }), signal: AbortSignal.timeout(20000) });
      if (r.status === 429 || r.status >= 500 || r.status === 404 || r.status === 401 || r.status === 400 || r.status === 403 || r.status === 402) {
        tried.push(p.id + ":" + r.status + (hint ? " " + (await r.text()).slice(0, 300) : ""));
        if (env.KV) await env.KV.put("cool:" + p.id, "1", { expirationTtl: r.status === 429 ? COOLDOWN_S : 600 });
        continue;
      }
      const h = new Headers(r.headers); h.set("x-saqr-provider", p.id); h.set("x-saqr-train", p.train ? "1" : "0");
      return new Response(r.body, { status: r.status, headers: h });
    } catch (e) { tried.push(p.id + ":err" + (hint ? " " + String(e && e.message).slice(0, 200) : "")); }
   }
  }
  return j({ error: "all providers busy", tried, est_tokens: tok }, 503);
}
