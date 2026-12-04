# saqr-cloud Worker

The source of the deployed proxy, pulled from Cloudflare on 2026-12-04 (it was in no repo before).

Routes: `POST /register`, `POST /open`, `PUT /s/:id/zip`, `POST /s/:id/exec`, `/s/:id/cu/*`, `DELETE /s/:id`, AI chat routes, and since 2026-12-04:

- `GET /s/:id/caps` → `{"routes":["stop","start"]}` (empty for old ephemeral machines)
- `POST /s/:id/stop` / `POST /s/:id/start` → Daytona sandbox stop/start, waits for the state, `{"ok":true,"state":…}`

Same token and ownership checks as the other `/s/:id` routes. Machines are created with `autoDeleteInterval: 15` (was 0, which deleted a machine the moment it stopped), so a paused machine is kept 15 minutes; the 45-minute TTL is unchanged.

Verified live 2026-12-04: file written, stop, start, file still there, desktop restarted.

Deploy: `wrangler deploy` with a Workers-edit token, or the Cloudflare API multipart upload keeping secret bindings (`keep_bindings: ["secret_text"]`).
