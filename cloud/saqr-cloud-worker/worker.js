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
// cloud/saqr-desk.sh, base64 (regenerate when the script changes)
const DESK = "IyEvYmluL2Jhc2gKIyBTYXFyIGNsb3VkIGRlc2t0b3AgbWFrZW92ZXIgKGlkZW1wb3RlbnQpLiBSdW5zIGFzIHRoZSBkZXNrdG9wIHVzZXIgYWZ0ZXIgY3Uvc3RhcnQuClY9MTsgTT0iJEhPTUUvLnNhcXItZGVzayI7IFsgIiQoY2F0ICRNIDI+L2Rldi9udWxsKSIgPSAiZG9uZSRWIiBdICYmIGV4aXQgMApleHBvcnQgRElTUExBWT06MCBIT01FPSR7SE9NRTotL2hvbWUvZGF5dG9uYX0KIyB0YWxrIHRvIHRoZSBkZXNrdG9wJ3Mgb3duIHNlc3Npb24gYnVzICh0aGUgb2xkZXN0IG9uZSksIG5ldmVyIGFuIGF1dG9sYXVuY2hlZCBzZWNvbmQgYnVzCkI9JChscyAtdHIgL3RtcC9kYnVzLSogMj4vZGV2L251bGwgfCBoZWFkIC0xKTsgWyAtbiAiJEIiIF0gJiYgZXhwb3J0IERCVVNfU0VTU0lPTl9CVVNfQUREUkVTUz0idW5peDpwYXRoPSRCIgpmb3IgaSBpbiAkKHNlcSAxIDIwKTsgZG8gcGdyZXAgLXggeGZzZXR0aW5nc2QgPi9kZXYvbnVsbCAmJiBwZ3JlcCAteCB4ZmNlNC1wYW5lbCA+L2Rldi9udWxsICYmIGJyZWFrOyBzbGVlcCAxOyBkb25lCnEoKXsgeGZjb25mLXF1ZXJ5IC1jICIkMSIgLXAgIiQyIiAtLWNyZWF0ZSAtdCAiJDMiIC1zICIkNCIgMj4vZGV2L251bGw7IH0KbWtkaXIgLXAgfi8ubG9jYWwvc2hhcmUvc2FxciB+Ly5sb2NhbC9zaGFyZS94ZmNlNC9oZWxwZXJzIH4vLmNvbmZpZy94ZmNlNCB+Ly5jb25maWcvYXV0b3N0YXJ0CiMgLS0tIDEuIGluc3RhbnQ6IHdhbGxwYXBlciwgZGFyayB0aGVtZSwgYnJvd3NlciBmaXgsIGtleWJvYXJkCmNhdCA+IH4vLmxvY2FsL3NoYXJlL3NhcXIvd2FsbC5zdmcgPDwnU1ZHJwo8c3ZnIHhtbG5zPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwL3N2ZyIgd2lkdGg9IjE5MjAiIGhlaWdodD0iMTIwMCIgdmlld0JveD0iMCAwIDE5MjAgMTIwMCI+CjxkZWZzPgo8cmFkaWFsR3JhZGllbnQgaWQ9ImcxIiBjeD0iNzglIiBjeT0iMTglIiByPSI3MCUiPjxzdG9wIG9mZnNldD0iMCIgc3RvcC1jb2xvcj0iIzFGNkY2OCIgc3RvcC1vcGFjaXR5PSIuNTUiLz48c3RvcCBvZmZzZXQ9IjEiIHN0b3AtY29sb3I9IiMwQTBCMEQiIHN0b3Atb3BhY2l0eT0iMCIvPjwvcmFkaWFsR3JhZGllbnQ+CjxyYWRpYWxHcmFkaWVudCBpZD0iZzIiIGN4PSIxMiUiIGN5PSI5MiUiIHI9IjYwJSI+PHN0b3Agb2Zmc2V0PSIwIiBzdG9wLWNvbG9yPSIjM0IzRjhGIiBzdG9wLW9wYWNpdHk9Ii4zNSIvPjxzdG9wIG9mZnNldD0iMSIgc3RvcC1jb2xvcj0iIzBBMEIwRCIgc3RvcC1vcGFjaXR5PSIwIi8+PC9yYWRpYWxHcmFkaWVudD4KPGxpbmVhckdyYWRpZW50IGlkPSJiIiB4MT0iMCIgeTE9IjAiIHgyPSIwIiB5Mj0iMSI+PHN0b3Agb2Zmc2V0PSIwIiBzdG9wLWNvbG9yPSIjMEQwRjEyIi8+PHN0b3Agb2Zmc2V0PSIxIiBzdG9wLWNvbG9yPSIjMDcwODBBIi8+PC9saW5lYXJHcmFkaWVudD4KPC9kZWZzPgo8cmVjdCB3aWR0aD0iMTkyMCIgaGVpZ2h0PSIxMjAwIiBmaWxsPSJ1cmwoI2IpIi8+PHJlY3Qgd2lkdGg9IjE5MjAiIGhlaWdodD0iMTIwMCIgZmlsbD0idXJsKCNnMSkiLz48cmVjdCB3aWR0aD0iMTkyMCIgaGVpZ2h0PSIxMjAwIiBmaWxsPSJ1cmwoI2cyKSIvPgo8ZyBmaWxsPSJub25lIiBzdHJva2U9IiMzRkM3QjgiIHN0cm9rZS1vcGFjaXR5PSIuMTAiIHN0cm9rZS13aWR0aD0iMiI+CjxjaXJjbGUgY3g9IjE1MDAiIGN5PSIyMjAiIHI9IjI2MCIvPjxjaXJjbGUgY3g9IjE1MDAiIGN5PSIyMjAiIHI9IjQyMCIvPjxjaXJjbGUgY3g9IjE1MDAiIGN5PSIyMjAiIHI9IjYwMCIvPjwvZz4KPGcgdHJhbnNmb3JtPSJ0cmFuc2xhdGUoOTYwIDY0MCkiIGZpbGw9IiNFREVFRjAiIGZpbGwtb3BhY2l0eT0iLjA3IiBmb250LWZhbWlseT0iTm90byBTYW5zIEFyYWJpYywgRGVqYVZ1IFNhbnMiIHRleHQtYW5jaG9yPSJtaWRkbGUiPgo8dGV4dCBmb250LXNpemU9IjIyMCIgZm9udC13ZWlnaHQ9IjcwMCI+2LXZgtixPC90ZXh0Pjx0ZXh0IHk9IjkwIiBmb250LXNpemU9IjQwIiBsZXR0ZXItc3BhY2luZz0iMTgiPlNBUVIgQ0xPVUQ8L3RleHQ+PC9nPgo8L3N2Zz4KU1ZHCmZvciBtb24gaW4gJCh4ZmNvbmYtcXVlcnkgLWMgeGZjZTQtZGVza3RvcCAtbCB8IGdyZXAgLUUgIi9sYXN0LWltYWdlJHwvaW1hZ2UtcGF0aCQiKTsgZG8gcSB4ZmNlNC1kZXNrdG9wICIkbW9uIiBzdHJpbmcgIiRIT01FLy5sb2NhbC9zaGFyZS9zYXFyL3dhbGwuc3ZnIjsgZG9uZQpmb3IgcCBpbiAkKHhmY29uZi1xdWVyeSAtYyB4ZmNlNC1kZXNrdG9wIC1sIHwgZ3JlcCAtRSAiL2ltYWdlLXN0eWxlJCIpOyBkbyBxIHhmY2U0LWRlc2t0b3AgIiRwIiBpbnQgNTsgZG9uZQpmb3IgbW9uIGluICQoeHJhbmRyIC0tbGlzdG1vbml0b3JzIDI+L2Rldi9udWxsIHwgYXdrICJOUj4xe3ByaW50IFwkTkZ9Iikgc2NyZWVuIDA7IGRvIGZvciB3IGluIDAgMSAyIDM7IGRvCiAgcSB4ZmNlNC1kZXNrdG9wIC9iYWNrZHJvcC9zY3JlZW4wL21vbml0b3IkbW9uL3dvcmtzcGFjZSR3L2xhc3QtaW1hZ2Ugc3RyaW5nICIkSE9NRS8ubG9jYWwvc2hhcmUvc2Fxci93YWxsLnN2ZyIKICBxIHhmY2U0LWRlc2t0b3AgL2JhY2tkcm9wL3NjcmVlbjAvbW9uaXRvciRtb24vd29ya3NwYWNlJHcvaW1hZ2Utc3R5bGUgaW50IDUKICBxIHhmY2U0LWRlc2t0b3AgL2JhY2tkcm9wL3NjcmVlbjAvbW9uaXRvciRtb24vd29ya3NwYWNlJHcvY29sb3Itc3R5bGUgaW50IDAKZG9uZTsgZG9uZQpxIHhmY2U0LWRlc2t0b3AgL2Rlc2t0b3AtaWNvbnMvc3R5bGUgaW50IDAKcSB4c2V0dGluZ3MgL05ldC9UaGVtZU5hbWUgc3RyaW5nIEFkd2FpdGEtZGFyawpxIHhzZXR0aW5ncyAvR3RrL0ZvbnROYW1lIHN0cmluZyAiRGVqYVZ1IFNhbnMgMTAiCnEgeHNldHRpbmdzIC9YZnQvQW50aWFsaWFzIGludCAxOyBxIHhzZXR0aW5ncyAvWGZ0L0hpbnRTdHlsZSBzdHJpbmcgaGludHNsaWdodDsgcSB4c2V0dGluZ3MgL1hmdC9SR0JBIHN0cmluZyByZ2IKcSB4ZndtNCAvZ2VuZXJhbC90aGVtZSBzdHJpbmcgRGVmYXVsdC14aGRwaQpxIHhmd200IC9nZW5lcmFsL3RpdGxlX2ZvbnQgc3RyaW5nICJEZWphVnUgU2FucyBCb2xkIDEwIgpxIHhmd200IC9nZW5lcmFsL3VzZV9jb21wb3NpdGluZyBib29sIHRydWUKcSB4ZndtNCAvZ2VuZXJhbC9zaG93X2ZyYW1lX3NoYWRvdyBib29sIHRydWUKcSB4ZndtNCAvZ2VuZXJhbC9idXR0b25fbGF5b3V0IHN0cmluZyAiT3xITUMiCiMgYnJvd3NlcjogQ2hyb21pdW0sIGRhcmssIG5vIGZpcnN0LXJ1biwgd29ya3MgaW4gdGhlIGNvbnRhaW5lcgpjYXQgPiB+Ly5sb2NhbC9zaGFyZS94ZmNlNC9oZWxwZXJzL3NhcXItY2hyb21pdW0uZGVza3RvcCA8PCdEJwpbRGVza3RvcCBFbnRyeV0KTm9EaXNwbGF5PXRydWUKVmVyc2lvbj0xLjAKRW5jb2Rpbmc9VVRGLTgKVHlwZT1YLVhGQ0UtSGVscGVyClgtWEZDRS1DYXRlZ29yeT1XZWJCcm93c2VyClgtWEZDRS1Db21tYW5kc1dpdGhQYXJhbWV0ZXI9Y2hyb21pdW0gLS1uby1zYW5kYm94IC0tbm8tZmlyc3QtcnVuIC0tcGFzc3dvcmQtc3RvcmU9YmFzaWMgLS10ZXN0LXR5cGUgLS1kaXNhYmxlLXF1aWMgLS1zdGFydC1tYXhpbWl6ZWQgLS1mb3JjZS1kYXJrLW1vZGUgLS1lbmFibGUtZmVhdHVyZXM9V2ViVUlEYXJrTW9kZSAiJXMiCkljb249Y2hyb21pdW0KTmFtZT1DaHJvbWl1bQpYLVhGQ0UtQ29tbWFuZHM9Y2hyb21pdW0gLS1uby1zYW5kYm94IC0tbm8tZmlyc3QtcnVuIC0tcGFzc3dvcmQtc3RvcmU9YmFzaWMgLS10ZXN0LXR5cGUgLS1kaXNhYmxlLXF1aWMgLS1zdGFydC1tYXhpbWl6ZWQgLS1mb3JjZS1kYXJrLW1vZGUgLS1lbmFibGUtZmVhdHVyZXM9V2ViVUlEYXJrTW9kZQpECnByaW50ZiAnV2ViQnJvd3Nlcj1zYXFyLWNocm9taXVtXG5UZXJtaW5hbEVtdWxhdG9yPXhmY2U0LXRlcm1pbmFsXG5GaWxlTWFuYWdlcj10aHVuYXJcbicgPiB+Ly5jb25maWcveGZjZTQvaGVscGVycy5yYwplY2hvICdleHBvcnQgQ0hST01JVU1fRkxBR1M9IiRDSFJPTUlVTV9GTEFHUyAtLW5vLXNhbmRib3ggLS1uby1maXJzdC1ydW4gLS1wYXNzd29yZC1zdG9yZT1iYXNpYyAtLXRlc3QtdHlwZSAtLWRpc2FibGUtcXVpYyAtLXN0YXJ0LW1heGltaXplZCAtLWZvcmNlLWRhcmstbW9kZSAtLWVuYWJsZS1mZWF0dXJlcz1XZWJVSURhcmtNb2RlIicgfCBzdWRvIHRlZSAvZXRjL2Nocm9taXVtLmQvc2FxciA+L2Rldi9udWxsCnhkZy1zZXR0aW5ncyBzZXQgZGVmYXVsdC13ZWItYnJvd3NlciBjaHJvbWl1bS5kZXNrdG9wIDI+L2Rldi9udWxsCiMgc3RhcnQgcGFnZTogdGhlIHNpdGVzIHRoaXMgbWFjaGluZSBjYW4gcmVhY2ggKGZyZWUgY2xvdWQgdGllciA9IGRldmVsb3BlciBhbmQgQUkgc2l0ZXMgb25seSkKY2F0ID4gfi8ubG9jYWwvc2hhcmUvc2Fxci9zdGFydC5odG1sIDw8J0gnCjwhZG9jdHlwZSBodG1sPjxodG1sIGRpcj0icnRsIiBsYW5nPSJhciI+PG1ldGEgY2hhcnNldD0idXRmLTgiPjx0aXRsZT7YtdmC2LE8L3RpdGxlPgo8c3R5bGU+Ym9keXttYXJnaW46MDttaW4taGVpZ2h0OjEwMHZoO2JhY2tncm91bmQ6cmFkaWFsLWdyYWRpZW50KDEyMDBweCA2MDBweCBhdCA4MCUgMCwjMTI0MDNiLCMwYTBiMGQgNjAlKTtjb2xvcjojZWRlZWYwO2ZvbnQtZmFtaWx5OiJOb3RvIFNhbnMgQXJhYmljIiwiTm90byBTYW5zIixzYW5zLXNlcmlmO2Rpc3BsYXk6ZmxleDtmbGV4LWRpcmVjdGlvbjpjb2x1bW47YWxpZ24taXRlbXM6Y2VudGVyfQpoMXtmb250LXNpemU6NTZweDttYXJnaW46NjRweCAwIDRweH1we2NvbG9yOiNhNGFhYjM7bWFyZ2luOjAgMCAzMnB4fQpmb3Jte3dpZHRoOm1pbig2NDBweCw5MCUpfWlucHV0e3dpZHRoOjEwMCU7Ym94LXNpemluZzpib3JkZXItYm94O3BhZGRpbmc6MTZweCAyMnB4O2JvcmRlci1yYWRpdXM6MTZweDtib3JkZXI6MXB4IHNvbGlkICMyYTJmMzY7YmFja2dyb3VuZDojMTQxNzFiO2NvbG9yOiNlZGVlZjA7Zm9udC1zaXplOjE4cHg7b3V0bGluZTpub25lfQouZ3tkaXNwbGF5OmdyaWQ7Z3JpZC10ZW1wbGF0ZS1jb2x1bW5zOnJlcGVhdCg0LDFmcik7Z2FwOjE0cHg7d2lkdGg6bWluKDcyMHB4LDkyJSk7bWFyZ2luLXRvcDoyOHB4fQphe2Rpc3BsYXk6YmxvY2s7cGFkZGluZzoxOHB4IDEwcHg7Ym9yZGVyLXJhZGl1czoxNnB4O2JhY2tncm91bmQ6IzE0MTcxYmNjO2JvcmRlcjoxcHggc29saWQgIzIzMjgzMDtjb2xvcjojZWRlZWYwO3RleHQtZGVjb3JhdGlvbjpub25lO3RleHQtYWxpZ246Y2VudGVyO2ZvbnQtc2l6ZToxNXB4fWE6aG92ZXJ7Ym9yZGVyLWNvbG9yOiMzZmM3Yjh9CnNtYWxse2NvbG9yOiM2YjcyODA7bWFyZ2luOjM2cHggMH08L3N0eWxlPgo8aDE+2LXZgtixPC9oMT48cD7Zg9mF2KjZitmI2KrYsdmDINin2YTYs9it2KfYqNmKPC9wPgo8Zm9ybSBvbnN1Ym1pdD0idmFyIHY9dGhpcy5xLnZhbHVlLnRyaW0oKTtsb2NhdGlvbi5ocmVmPS9eXFMrXC5cUyskLy50ZXN0KHYpPyh2Lm1hdGNoKC9eaHR0cHM/Oi8pP3Y6J2h0dHBzOi8vJyt2KTonaHR0cHM6Ly9naXRodWIuY29tL3NlYXJjaD9xPScrZW5jb2RlVVJJQ29tcG9uZW50KHYpO3JldHVybiBmYWxzZSI+PGlucHV0IG5hbWU9InEiIHBsYWNlaG9sZGVyPSLYp9mD2KrYqCDYudmG2YjYp9mG2KfZi+KApiDZhdir2YQgZ2l0aHViLmNvbSIgYXV0b2ZvY3VzPjwvZm9ybT4KPGRpdiBjbGFzcz0iZyI+PGEgaHJlZj0iaHR0cHM6Ly9naXRodWIuY29tIj5HaXRIdWI8L2E+PGEgaHJlZj0iaHR0cHM6Ly9odWdnaW5nZmFjZS5jbyI+SHVnZ2luZyBGYWNlPC9hPjxhIGhyZWY9Imh0dHBzOi8vZ2VtaW5pLmdvb2dsZS5jb20iPkdlbWluaTwvYT48YSBocmVmPSJodHRwczovL2NoYXRncHQuY29tIj5DaGF0R1BUPC9hPgo8YSBocmVmPSJodHRwczovL2NsYXVkZS5haSI+Q2xhdWRlPC9hPjxhIGhyZWY9Imh0dHBzOi8vd2ViLndoYXRzYXBwLmNvbSI+V2hhdHNBcHA8L2E+PGEgaHJlZj0iaHR0cHM6Ly93d3cuZmlnbWEuY29tIj5GaWdtYTwvYT48YSBocmVmPSJodHRwczovL3ZlcmNlbC5jb20iPlZlcmNlbDwvYT4KPGEgaHJlZj0iaHR0cHM6Ly9zdXBhYmFzZS5jb20iPlN1cGFiYXNlPC9hPjxhIGhyZWY9Imh0dHBzOi8vb3BlbnJvdXRlci5haSI+T3BlblJvdXRlcjwvYT48YSBocmVmPSJodHRwczovL3B5cGkub3JnIj5QeVBJPC9hPjxhIGhyZWY9Imh0dHBzOi8vYWlzdHVkaW8uZ29vZ2xlLmNvbSI+QUkgU3R1ZGlvPC9hPjwvZGl2Pgo8c21hbGw+RnJlZSBjbG91ZDogZGV2ZWxvcGVyIGFuZCBBSSBzaXRlcyBvbmx5LiBGdWxsIHdlYiBuZWVkcyBhIGhpZ2hlciBjbG91ZCB0aWVyLjwvc21hbGw+PC9odG1sPgpICnN1ZG8gbWtkaXIgLXAgL2V0Yy9jaHJvbWl1bS9wb2xpY2llcy9tYW5hZ2VkCnByaW50ZiAneyJIb21lcGFnZUxvY2F0aW9uIjoiZmlsZTovLyVzLy5sb2NhbC9zaGFyZS9zYXFyL3N0YXJ0Lmh0bWwiLCJIb21lcGFnZUlzTmV3VGFiUGFnZSI6ZmFsc2UsIlJlc3RvcmVPblN0YXJ0dXAiOjQsIlJlc3RvcmVPblN0YXJ0dXBVUkxzIjpbImZpbGU6Ly8lcy8ubG9jYWwvc2hhcmUvc2Fxci9zdGFydC5odG1sIl0sIk5ld1RhYlBhZ2VMb2NhdGlvbiI6ImZpbGU6Ly8lcy8ubG9jYWwvc2hhcmUvc2Fxci9zdGFydC5odG1sIiwiU2hvd0hvbWVCdXR0b24iOnRydWUsIkRlZmF1bHRCcm93c2VyU2V0dGluZ0VuYWJsZWQiOmZhbHNlLCJCcm93c2VyU2lnbmluIjowLCJQcm9tb3Rpb25hbFRhYnNFbmFibGVkIjpmYWxzZX1cbicgIiRIT01FIiAiJEhPTUUiICIkSE9NRSIgfCBzdWRvIHRlZSAvZXRjL2Nocm9taXVtL3BvbGljaWVzL21hbmFnZWQvc2Fxci5qc29uID4vZGV2L251bGwKc2V0eGtibWFwIC1sYXlvdXQgdXMsYXIgLW9wdGlvbiBncnA6YWx0X3NoaWZ0X3RvZ2dsZSAyPi9kZXYvbnVsbApxIGtleWJvYXJkLWxheW91dCAvRGVmYXVsdC9Ya2JEaXNhYmxlIGJvb2wgZmFsc2U7IHEga2V5Ym9hcmQtbGF5b3V0IC9EZWZhdWx0L1hrYkxheW91dCBzdHJpbmcgInVzLGFyIjsgcSBrZXlib2FyZC1sYXlvdXQgL0RlZmF1bHQvWGtiT3B0aW9ucy9Hcm91cCBzdHJpbmcgZ3JwOmFsdF9zaGlmdF90b2dnbGUKcSB4ZmNlNC10ZXJtaW5hbCAvY29sb3ItdXNlLXRoZW1lIGJvb2wgZmFsc2UKIyAtLS0gMi4gdG9wIGJhcjogc2xpbSwgZGFyazsgdGhlIGJvdHRvbSBsYXVuY2hlciBiYXIgZ2l2ZXMgd2F5IHRvIGEgZG9jawpxIHhmY2U0LXBhbmVsIC9wYW5lbHMvcGFuZWwtMS9zaXplIHVpbnQgMzAKcSB4ZmNlNC1wYW5lbCAvcGFuZWxzL3BhbmVsLTEvaWNvbi1zaXplIHVpbnQgMTgKcSB4ZmNlNC1wYW5lbCAvcGFuZWxzL3BhbmVsLTEvYmFja2dyb3VuZC1zdHlsZSB1aW50IDEKcSB4ZmNlNC1wYW5lbCAvcGFuZWxzL3BhbmVsLTEvYmFja2dyb3VuZC1yZ2JhIHN0cmluZyAicmdiYSgxMCwxMSwxMywwLjgyKSIgMj4vZGV2L251bGwKeGZjb25mLXF1ZXJ5IC1jIHhmY2U0LXBhbmVsIC1wIC9wYW5lbHMvcGFuZWwtMS9iYWNrZ3JvdW5kLXJnYmEgLXQgZG91YmxlIC1zIDAuMDM5IC10IGRvdWJsZSAtcyAwLjA0MyAtdCBkb3VibGUgLXMgMC4wNTEgLXQgZG91YmxlIC1zIDAuODUgLS1jcmVhdGUgMj4vZGV2L251bGwKcSB4ZmNlNC1wYW5lbCAvcGFuZWxzL2RhcmstbW9kZSBib29sIHRydWUKZWNobyAiZG9uZS1pbnN0YW50IiA+ICIkTSIKeGZkZXNrdG9wIC0tcmVsb2FkID4vZGV2L251bGwgMj4mMSAmCiMgLS0tIDMuIGJhY2tncm91bmQ6IG1vZGVybiB0aGVtZSwgaWNvbnMsIEFyYWJpYyBmb250cywgZG9jawooCmV4cG9ydCBERUJJQU5fRlJPTlRFTkQ9bm9uaW50ZXJhY3RpdmUKc3VkbyBhcHQtZ2V0IHVwZGF0ZSAtcXEgPi9kZXYvbnVsbCAyPiYxCmluc3QoKXsgZm9yIHQgaW4gMSAyIDM7IGRvIHN1ZG8gYXB0LWdldCBpbnN0YWxsIC15IC1xcSAtLW5vLWluc3RhbGwtcmVjb21tZW5kcyAiJEAiID4vZGV2L251bGwgMj4mMSAmJiByZXR1cm4gMDsgc2xlZXAgMzsgZG9uZTsgcmV0dXJuIDE7IH0KaW5zdCBhcmMtdGhlbWUgcGFwaXJ1cy1pY29uLXRoZW1lOyBpbnN0IHBsYW5rOyBpbnN0IGZvbnRzLW5vdG8tY29yZSBmb250cy1ub3RvLXVpLWNvcmUKaWYgWyAtZCAvdXNyL3NoYXJlL3RoZW1lcy9BcmMtRGFyayBdOyB0aGVuCiAgcSB4c2V0dGluZ3MgL05ldC9UaGVtZU5hbWUgc3RyaW5nIEFyYy1EYXJrOyBxIHhmd200IC9nZW5lcmFsL3RoZW1lIHN0cmluZyBBcmMtRGFyawpmaQpbIC1kIC91c3Ivc2hhcmUvaWNvbnMvUGFwaXJ1cy1EYXJrIF0gJiYgcSB4c2V0dGluZ3MgL05ldC9JY29uVGhlbWVOYW1lIHN0cmluZyBQYXBpcnVzLURhcmsKaWYgZmMtbGlzdCB8IGdyZXAgLXEgIk5vdG8gU2FucyI7IHRoZW4KICBxIHhzZXR0aW5ncyAvR3RrL0ZvbnROYW1lIHN0cmluZyAiTm90byBTYW5zIDEwIjsgcSB4ZndtNCAvZ2VuZXJhbC90aXRsZV9mb250IHN0cmluZyAiTm90byBTYW5zIEJvbGQgMTAiCmZpCmlmIGNvbW1hbmQgLXYgcGxhbmsgPi9kZXYvbnVsbDsgdGhlbgogIEw9fi8uY29uZmlnL3BsYW5rL2RvY2sxL2xhdW5jaGVyczsgbWtkaXIgLXAgJEwKICBmb3IgYSBpbiBjaHJvbWl1bSB4ZmNlNC10ZXJtaW5hbCB0aHVuYXIgb3JnLnhmY2UubW91c2VwYWQgeGZjZS1zZXR0aW5ncy1tYW5hZ2VyOyBkbwogICAgZj0vdXNyL3NoYXJlL2FwcGxpY2F0aW9ucy8kYS5kZXNrdG9wOyBbIC1mICRmIF0gfHwgY29udGludWUKICAgIHByaW50ZiAnW1BsYW5rRG9ja0l0ZW1QcmVmZXJlbmNlc11cbkxhdW5jaGVyPWZpbGU6Ly8lc1xuJyAiJGYiID4gJEwvJGEuZG9ja2l0ZW0KICBkb25lCiAgcHJpbnRmICdbRGVza3RvcCBFbnRyeV1cblR5cGU9QXBwbGljYXRpb25cbk5hbWU9UGxhbmtcbkV4ZWM9cGxhbmtcbicgPiB+Ly5jb25maWcvYXV0b3N0YXJ0L3BsYW5rLmRlc2t0b3AKICAjIGRyb3AgdGhlIG9sZCBib3R0b20gYmFyLCBrZWVwIHRoZSB0b3AgYmFyCiAgeGZjb25mLXF1ZXJ5IC1jIHhmY2U0LXBhbmVsIC1wIC9wYW5lbHMgLXQgaW50IC1zIDEgLWEgMj4vZGV2L251bGwKICB4ZmNlNC1wYW5lbCAtciA+L2Rldi9udWxsIDI+JjEgJgogIHNsZWVwIDEKICBnc2V0dGluZ3Mgc2V0IG5ldC5sYXVuY2hwYWQucGxhbmsuZG9jay5zZXR0aW5nczovbmV0L2xhdW5jaHBhZC9wbGFuay9kb2Nrcy9kb2NrMS8gdGhlbWUgVHJhbnNwYXJlbnQgMj4vZGV2L251bGwKICBnc2V0dGluZ3Mgc2V0IG5ldC5sYXVuY2hwYWQucGxhbmsuZG9jay5zZXR0aW5nczovbmV0L2xhdW5jaHBhZC9wbGFuay9kb2Nrcy9kb2NrMS8gaWNvbi1zaXplIDQ0IDI+L2Rldi9udWxsCiAgZ3NldHRpbmdzIHNldCBuZXQubGF1bmNocGFkLnBsYW5rLmRvY2suc2V0dGluZ3M6L25ldC9sYXVuY2hwYWQvcGxhbmsvZG9ja3MvZG9jazEvIHpvb20tZW5hYmxlZCB0cnVlIDI+L2Rldi9udWxsCiAgZ3NldHRpbmdzIHNldCBuZXQubGF1bmNocGFkLnBsYW5rLmRvY2suc2V0dGluZ3M6L25ldC9sYXVuY2hwYWQvcGxhbmsvZG9ja3MvZG9jazEvIHpvb20tcGVyY2VudCAxMzAgMj4vZGV2L251bGwKICBzZXRzaWQgcGxhbmsgPi9kZXYvbnVsbCAyPiYxIDwgL2Rldi9udWxsICYKZmkKeGZkZXNrdG9wIC0tcmVsb2FkID4vZGV2L251bGwgMj4mMQplY2hvICJkb25lJFYiID4gIiRNIgopID4vZGV2L251bGwgMj4mMSA8IC9kZXYvbnVsbCAmCmRpc293biAyPi9kZXYvbnVsbAplY2hvIFNBUVJfREVTS19TVEFSVEVECg==";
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
    // maintenance token (secret TEST_TOKEN, delete it to disable): behaves like one paired install
    else if (env.TEST_TOKEN && tok === env.TEST_TOKEN) { inst = "maint-test-install-01"; tier = "c1"; }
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
    const m = url.pathname.match(/^\/s\/([A-Za-z0-9_-]+)\/(zip|exec|caps|stop|start|live)$/);
    try {
      if (req.method === "POST" && url.pathname === "/open") {
        if (tier === "i1") {
          const a = await cnt(env, "open:i:" + inst, 1, LIM.opensPerInstall);
          if (!a.ok) return json({ error: "daily limit", detail: "Free cloud machines per day used up on this install. Try again tomorrow." }, 429);
          const g = await cnt(env, "open:g", 1, LIM.opensGlobal);
          if (!g.ok) return json({ error: "daily limit", detail: "The free cloud is at capacity for today. Try again tomorrow." }, 429);
        }
        const body = { labels: { app: "saqr-code", owner: inst || "owner" }, autoStopInterval: 5, autoDeleteInterval: 15, ttlMinutes: 45 };
        // open installs keep the developer-only egress list; the owner and paired installs get the whole web (2026-12-04)
        if (tier === "i1") body.domainAllowList = EGRESS;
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
        if (cu[2] === "start" && r.ok) {
          // the Saqr desktop look (dark theme, icons, dock, Arabic fonts, a working browser); idempotent, returns at once
          await tbFetch(env, base, "/process/execute", { method: "POST", headers: { "content-type": "application/json" }, body: JSON.stringify({ command: `sh -c ${JSON.stringify("echo " + DESK + " | base64 -d | bash")}`, timeout: 60 }) }).catch(() => {});
        }
        return new Response(await r.text(), { status: r.status, headers: { "content-type": "application/json" } });
      }
      // 2026-12-04: real pause — the app stops the whole Daytona machine (no clock running) and starts it again.
      if (m && m[2] === "caps" && req.method === "GET") {
        // machines made before 2026-12-04 are ephemeral (deleted when stopped): they cannot pause
        const g = await dt(env, `/sandbox/${m[1]}`);
        const sb = g.ok ? await g.json() : {};
        return json({ routes: (Number(sb.autoDeleteInterval) === 0 ? [] : ["stop", "start"]).concat(["live"]) });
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
      // 2026-12-04: live desktop video. The machine already runs noVNC on port 6080; hand out a signed, short-lived
      // preview link the app opens in a WebView (vnc.html, autoconnect, view-only unless asked).
      if (m && m[2] === "live" && req.method === "GET") {
        const r = await dt(env, `/sandbox/${m[1]}/ports/6080/signed-preview-url?expiresInSeconds=1800`);
        if (!r.ok) return json({ error: "live " + r.status, detail: (await r.text()).slice(0, 300) }, 502);
        const b = await r.json();
        const base = String(b.url || "").replace(/\/$/, "");
        if (!base) return json({ error: "live: no url" }, 502);
        const view = url.searchParams.get("control") === "1" ? "false" : "true";
        return json({ url: base + "/vnc.html?autoconnect=true&resize=scale&reconnect=true&show_dot=true&view_only=" + view, expiresInSeconds: 1800 });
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
