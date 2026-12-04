// Saqr cloud proxy: a thin, free-tier Cloudflare Worker in front of Daytona.
// Secrets: DAYTONA_KEY (Daytona API key), PROXY_TOKEN (shared with the app).
// Routes: POST /open, PUT /s/:id/zip, POST /s/:id/exec, GET /s/:id/caps, POST /s/:id/stop|start, DELETE /s/:id
import { handleChat } from "./ai.js";
const API = "https://app.daytona.io/api";
const json = (o, s = 200) => new Response(JSON.stringify(o), { status: s, headers: { "content-type": "application/json" } });
const dt = (env, path, init = {}) => fetch(API + path, { ...init, headers: { authorization: "Bearer " + env.DAYTONA_KEY, ...(init.headers || {}) } });
async function sigOf(env, msg) {
  const k = await crypto.subtle.importKey("raw", new TextEncoder().encode(env.PROXY_TOKEN), { name: "HMAC", hash: "SHA-256" }, false, ["sign"]);
  const b = new Uint8Array(await crypto.subtle.sign("HMAC", k, new TextEncoder().encode(msg)));
  return btoa(String.fromCharCode(...b)).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/, "").slice(0, 32);
}
const sig = (env, id) => sigOf(env, "ai:" + id);
const csig = (env, id) => sigOf(env, "cloud:" + id);
const revoked = (env, id) => String(env.REVOKED || "").split(",").map((x) => x.trim()).includes(id);
const sleep = (ms) => new Promise((r) => setTimeout(r, ms));
const EGRESS = "pypi.org,files.pythonhosted.org,registry.npmjs.org,github.com,codeload.github.com,repo.maven.apache.org,plugins.gradle.org,services.gradle.org,crates.io,static.crates.io,index.crates.io,proxy.golang.org,deb.debian.org";

async function toolbox(env, id) {
  const r = await dt(env, `/sandbox/${id}/toolbox-proxy-url`);
  if (!r.ok) throw new Error("toolbox url " + r.status);
  const b = await r.json();
  return `${String(b.url).replace(/\/$/, "")}/${id}`;
}
const tbFetch = (env, base, path, init = {}) => fetch(base + path, { ...init, headers: { authorization: "Bearer " + env.DAYTONA_KEY, ...(init.headers || {}) } });

// Daily counters. One tiny Durable Object per (key, day); the day is part of the name so old ones simply go quiet.
export class Quota {
  constructor(state) { this.s = state.storage; }
  async fetch(req) {
    const { add, limit } = await req.json();
    const n = (await this.s.get("n")) || 0;
    if (n + add > limit) return json({ ok: false, used: n });
    if (add) await this.s.put("n", n + add);
    return json({ ok: true, used: n + add });
  }
}
const today = () => new Date().toISOString().slice(0, 10);
const cnt = async (env, key, add, limit) => {
  const st = env.QUOTA.get(env.QUOTA.idFromName(key + ":" + today()));
  return (await st.fetch("https://q/", { method: "POST", body: JSON.stringify({ add, limit }) })).json();
};
const LIM = { regPerIp: 10, opensPerInstall: 3, opensGlobal: 60, secInstall: 1200, secGlobal: 6000 };

export default {
  async fetch(req, env) {
    const url = new URL(req.url);
    // Open registration: hands out a per-install token that only unlocks /ai (never the cloud sandbox).
    if (req.method === "POST" && url.pathname === "/register") {
      if (!env.PROXY_TOKEN || env.AI_DISABLED === "1") return json({ error: "unavailable" }, 503);
      let inst = ""; try { inst = String((await req.json()).install || ""); } catch {}
      inst = inst.replace(/[^A-Za-z0-9_-]/g, "").slice(0, 48);
      if (inst.length < 16) return json({ error: "bad install id" }, 400);
      if (env.QUOTA) {
        const ip = req.headers.get("cf-connecting-ip") || "x";
        const r = await cnt(env, "reg:" + ip, 1, LIM.regPerIp);
        if (!r.ok) return json({ error: "too many registrations from this network today" }, 429);
      }
      return json({ token: "i1." + inst + "." + (await sig(env, inst)) });
    }
    // Owner pairing: a 15-minute code (minted by the owner) is swapped for a cloud-capable per-install token.
    if (req.method === "GET" && url.pathname.startsWith("/p/")) {
      const code = url.pathname.slice(3).replace(/[^A-Za-z0-9_.-]/g, "");
      const html = `<!doctype html><meta charset=utf-8><meta name=viewport content="width=device-width,initial-scale=1"><title>Saqr</title><body style="font-family:sans-serif;background:#0A0B0D;color:#EDEEF0;text-align:center;padding:48px 24px"><h2>ربط صقر بالحاسوب السحابي</h2><p>Pair Saqr with your cloud computer</p><p><a href="saqr://pair?code=${code}" style="display:inline-block;background:#3FC7B8;color:#04201D;padding:16px 32px;border-radius:14px;font-size:20px;text-decoration:none;font-weight:bold">فتح صقر · Open Saqr</a></p><p style="color:#A4AAB3">The code expires 15 minutes after it was made.</p>`;
      return new Response(html, { headers: { "content-type": "text/html; charset=utf-8", "cache-control": "no-store" } });
    }
    if (req.method === "POST" && url.pathname === "/pair") {
      if (!env.PROXY_TOKEN || env.AI_DISABLED === "1") return json({ error: "unavailable" }, 503);
      let code = "", inst = ""; try { const b = await req.json(); code = String(b.code || ""); inst = String(b.install || ""); } catch {}
      inst = inst.replace(/[^A-Za-z0-9_-]/g, "").slice(0, 48);
      const [pfx, exp, sg] = code.split(".");
      if (inst.length < 16 || pfx !== "p1" || !exp || !sg || sg !== (await sigOf(env, "pair:" + exp))) return json({ error: "bad code" }, 400);
      if (Date.now() > Number(exp)) return json({ error: "expired" }, 410);
      if (revoked(env, inst)) return json({ error: "revoked" }, 403);
      return json({ token: "c1." + inst + "." + (await csig(env, inst)) });
    }
    const bearer = (req.headers.get("authorization") || "").replace(/^Bearer /, "");
    const tok = req.headers.get("x-saqr-token") || bearer;
    const isAi = url.pathname === "/ai/chat" || url.pathname === "/ai/v1/chat/completions";
    const isCloud = url.pathname === "/open" || url.pathname.startsWith("/s/");
    let inst = "", tier = "i1";
    if (env.PROXY_TOKEN && tok === env.PROXY_TOKEN) { tier = "owner"; }
    else if (env.PROXY_TOKEN && tok.startsWith("c1.")) {
      const [, id, sg] = tok.split(".");
      if (!id || !sg || sg !== (await csig(env, id)) || revoked(env, id) || env.CLOUD_DISABLED === "1") return json({ error: "unauthorized" }, 401);
      inst = id; tier = "c1";
    }
    else if ((isAi || isCloud) && env.PROXY_TOKEN && tok.startsWith("i1.")) {
      const [, id, sg] = tok.split(".");
      if (!id || !sg || sg !== (await sig(env, id))) return json({ error: "unauthorized" }, 401);
      if (isCloud && (revoked(env, id) || env.CLOUD_DISABLED === "1")) return json({ error: "unauthorized" }, 401);
      if (isCloud && !env.QUOTA) return json({ error: "cloud limits unavailable" }, 503);
      inst = id;
    } else return json({ error: "unauthorized" }, 401);
    if (req.method === "POST" && url.pathname === "/pair/mint") {
      if (tok !== env.PROXY_TOKEN) return json({ error: "owner only" }, 403);
      const exp = String(Date.now() + 15 * 60 * 1000);
      const code = "p1." + exp + "." + (await sigOf(env, "pair:" + exp));
      return json({ code, url: url.origin + "/p/" + code, expires_in_min: 15 });
    }
    if (req.method === "POST" && (url.pathname === "/ai/chat" || url.pathname === "/ai/v1/chat/completions")) return handleChat(req, env, inst);
    const m = url.pathname.match(/^\/s\/([A-Za-z0-9_-]+)\/(zip|exec|caps|stop|start)$/);
    try {
      if (req.method === "POST" && url.pathname === "/open") {
        if (tier === "i1") {
          const a = await cnt(env, "open:i:" + inst, 1, LIM.opensPerInstall);
          if (!a.ok) return json({ error: "daily limit", detail: "Free cloud machines per day used up on this install. Try again tomorrow." }, 429);
          const g = await cnt(env, "open:g", 1, LIM.opensGlobal);
          if (!g.ok) return json({ error: "daily limit", detail: "The free cloud is at capacity for today. Try again tomorrow." }, 429);
        }
        const body = { labels: { app: "saqr-code", owner: inst || "owner" }, autoStopInterval: 5, autoDeleteInterval: 15, ttlMinutes: 45, domainAllowList: EGRESS };
        let r = await dt(env, "/sandbox", { method: "POST", headers: { "content-type": "application/json" }, body: JSON.stringify(body) });
        if (!r.ok) { // egress list not allowed on this tier: retry without it
          delete body.domainAllowList;
          r = await dt(env, "/sandbox", { method: "POST", headers: { "content-type": "application/json" }, body: JSON.stringify(body) });
        }
        if (!r.ok) return json({ error: "create " + r.status, detail: (await r.text()).slice(0, 300) }, 502);
        const sb = await r.json();
        let state = sb.state;
        for (let i = 0; i < 25 && state !== "started"; i++) {
          await sleep(1500);
          const g = await dt(env, `/sandbox/${sb.id}`);
          if (g.ok) state = (await g.json()).state;
          if (state === "error" || state === "build_failed") return json({ error: "state " + state }, 502);
        }
        return json({ id: sb.id, state });
      }
      const cu = url.pathname.match(/^\/s\/([A-Za-z0-9_-]+)\/cu\/(start|status|screenshot|look|mouse\/click|keyboard\/type|keyboard\/key)$/);
      const sbId = (cu && cu[1]) || (m && m[1]) || ((url.pathname.match(/^\/s\/([A-Za-z0-9_-]+)$/) || [])[1]);
      if (sbId && tier !== "owner") {
        const g = await dt(env, `/sandbox/${sbId}`);
        const lab = g.ok ? ((await g.json()).labels || {}) : {};
        if (lab.owner !== inst) return json({ error: "not your machine" }, 403);
      }
      if (cu) {
        // Live desktop: only these calls are forwarded. Each one is charged 3 seconds against the free allowance.
        if (tier === "i1") {
          const u = await cnt(env, "sec:i:" + inst, 3, LIM.secInstall), g = await cnt(env, "sec:g", 3, LIM.secGlobal);
          if (!u.ok || !g.ok) return json({ error: "daily limit", detail: "The free cloud minutes for today are used up. Try again tomorrow." }, 429);
        }
        const base = await toolbox(env, cu[1]);
        if (cu[2] === "look") {
          // Text-only models cannot see: a free vision model describes the screen and lists clickable things with x,y.
          if (req.method !== "POST" || !env.GEMINI_KEY) return json({ error: "unavailable" }, 405);
          let ask = ""; try { ask = String((await req.json()).ask || "").slice(0, 500); } catch {}
          const sr = await tbFetch(env, base, "/computeruse/screenshot");
          if (!sr.ok) return json({ error: "screenshot " + sr.status }, 502);
          const shot = (await sr.json()).screenshot;
          const prompt = "This is a 1024x768 screenshot of a Linux desktop. Describe what is on screen briefly, then list the clickable elements (buttons, links, fields, icons) as: label (x,y) using pixel coordinates of their centers. " + (ask ? "Focus on: " + ask : "");
          const vr = await fetch("https://generativelanguage.googleapis.com/v1beta/openai/chat/completions", { method: "POST", headers: { "content-type": "application/json", authorization: "Bearer " + env.GEMINI_KEY }, body: JSON.stringify({ model: "gemini-flash-lite-latest", max_tokens: 900, messages: [{ role: "user", content: [{ type: "text", text: prompt }, { type: "image_url", image_url: { url: "data:image/png;base64," + shot } }] }] }) });
          if (!vr.ok) return json({ error: "vision " + vr.status }, 502);
          const text = ((await vr.json()).choices || [{}])[0].message?.content || "";
          return json({ description: String(text).slice(0, 4000) });
        }
        const isGet = cu[2] === "status" || cu[2] === "screenshot";
        if (isGet !== (req.method === "GET")) return json({ error: "bad method" }, 405);
        const init = isGet ? {} : { method: "POST", headers: { "content-type": "application/json" }, body: cu[2] === "start" ? undefined : await req.text() };
        const r = await tbFetch(env, base, "/computeruse/" + cu[2], init);
        return new Response(await r.text(), { status: r.status, headers: { "content-type": "application/json" } });
      }
      // 2026-12-04: real pause — the app stops the whole Daytona machine (no clock running) and starts it again.
      if (m && m[2] === "caps" && req.method === "GET") {
        // machines made before 2026-12-04 are ephemeral (deleted when stopped): they cannot pause
        const g = await dt(env, `/sandbox/${m[1]}`);
        const sb = g.ok ? await g.json() : {};
        return json({ routes: Number(sb.autoDeleteInterval) === 0 ? [] : ["stop", "start"] });
      }
      if (m && req.method === "POST" && (m[2] === "stop" || m[2] === "start")) {
        // Machines are made with autoDeleteInterval 15: a stopped (paused) machine is kept 15 minutes, then deleted.
        // The 45-minute TTL still applies whatever the state.
        const r = await dt(env, `/sandbox/${m[1]}/${m[2]}`, { method: "POST" });
        if (!r.ok && r.status !== 409) return json({ error: m[2] + " " + r.status, detail: (await r.text()).slice(0, 300) }, 502);
        const want = m[2] === "start" ? "started" : "stopped";
        let state = "";
        for (let i = 0; i < 30 && state !== want; i++) {
          const g = await dt(env, `/sandbox/${m[1]}`);
          if (g.ok) state = (await g.json()).state;
          if (state === "error" || state === "build_failed") return json({ error: "state " + state }, 502);
          if (state !== want) await sleep(1500);
        }
        return state === want ? json({ ok: true, state }) : json({ error: "timeout", state }, 504);
      }
      if (m && req.method === "PUT" && m[2] === "zip") {
        const base = await toolbox(env, m[1]);
        const r = await tbFetch(env, base, "/files/upload-v2?path=" + encodeURIComponent("/tmp/snap.zip"), { method: "POST", headers: { "content-type": "application/octet-stream" }, body: req.body });
        return json({ ok: r.ok, status: r.status }, r.ok ? 200 : 502);
      }
      if (m && req.method === "POST" && m[2] === "exec") {
        let { command, timeout } = await req.json();
        if (tier === "i1") {
          const u = await cnt(env, "sec:i:" + inst, 0, 1e12), g = await cnt(env, "sec:g", 0, 1e12);
          const left = Math.min(LIM.secInstall - u.used, LIM.secGlobal - g.used);
          if (left <= 5) return json({ error: "daily limit", detail: "The free cloud minutes for today are used up. Try again tomorrow." }, 429);
          timeout = Math.min(Number(timeout) || 120, left);
        }
        const t0 = Date.now();
        const base = await toolbox(env, m[1]);
        const r = await tbFetch(env, base, "/process/execute", { method: "POST", headers: { "content-type": "application/json" }, body: JSON.stringify({ command: `sh -c ${JSON.stringify(command)}`, timeout: Math.min(Number(timeout) || 120, 600) }) });
        if (tier === "i1") { const s = Math.max(1, Math.ceil((Date.now() - t0) / 1000)); await cnt(env, "sec:i:" + inst, s, 1e12); await cnt(env, "sec:g", s, 1e12); }
        if (r.status === 408) return json({ exit: 124, output: "", timedOut: true });
        if (!r.ok) return json({ error: "exec " + r.status, detail: (await r.text()).slice(0, 300) }, 502);
        const b = await r.json();
        return json({ exit: b.exitCode ?? 0, output: String(b.result ?? "").slice(-60000), timedOut: false });
      }
      const d = url.pathname.match(/^\/s\/([A-Za-z0-9_-]+)$/);
      if (d && req.method === "DELETE") {
        const r = await dt(env, `/sandbox/${d[1]}`, { method: "DELETE" });
        return json({ ok: r.ok || r.status === 404 });
      }
      return json({ error: "not found" }, 404);
    } catch (e) {
      return json({ error: String(e && e.message || e) }, 500);
    }
  },
};
