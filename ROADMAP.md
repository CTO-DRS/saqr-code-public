# خارطة طريق صقر كود · Saqr Code Roadmap

> **النجمة الشمالية:** «من فكرة تُقال بالعربية إلى تطبيق على المتجر — كل شيء من جيبك.»
> The north star: from an idea spoken in Arabic to a store-published app — entirely from your pocket.

- **نقطة الانطلاق:** 0.11.0 (شُحنت نوفمبر 2026: خطط بالريال، Play Billing، مويسر، MCP عبر stdio).
- **الأفق:** أربعة إصدارات حتى 1.0 (ديسمبر 2026 ← أبريل 2027)، بإيقاع 4–6 أسابيع لكل إصدار.
- **الحوكمة:** هذه الوثيقة مصدر الاتجاه وتُحدَّث في نفس الـ commit الخاص بكل إصدار؛ تفاصيل تنفيذ الإصدار الجاري في [docs/PLAN.md](docs/PLAN.md)، والتاريخ الكامل في [CHANGELOG.md](CHANGELOG.md).

---

## 0 · الطريق من 0.1.17 إلى 1.0 (محدّث 27 نوفمبر 2026)

> ترقيم الشحن الفعلي صار 0.1.x (versionCode يرتفع دائمًا)؛ أسماء الإصدارات أدناه (v0.12...v1.0) هي مراحل المحتوى لا أرقام النسخ. الإصدار 1.0 يُعلن فقط بعد اكتمال بوابات الموجة ج.
> Shipping versions are 0.1.x (versionCode always rising); the v0.12..v1.0 names below are content phases, not version numbers. 1.0 is declared only after the Wave C gates pass.

**الحالة / Status (0.1.17, versionCode 56, 616 tests green):** plan mode, notifications, PR review/merge/undo from the phone, Gulf-dialect voice commands, model duel (/compare), live cost + daily cap, live preview, nested AGENTS.md, learning mode (/learn). Test suite stable (JVM fork every 40 classes). Performance review found no hot spot.

**Shipped since 0.1.17 / مُنجز:** 0.1.18 plain-words errors · 0.1.19 light-theme contrast (WCAG AA) · 0.1.20 TalkBack labels + 48dp targets · 0.1.21 file:line diagnostics digest in the self-fix loop + privacy page · 0.1.22 merge-conflict resolver · 0.1.23 Sentinel morning digest · 0.1.24 Quick Settings tile · 0.1.25 home-screen widget. · 0.1.26 first-run tips + FAQ · 0.1.27 large-text layout · 0.1.28 git stash · 0.1.29 git cherry-pick · audited as already shipped and tested: Material You accent (DynamicAccent), haptics tokens, visual editor v1 (element picker, computed-style chips, edit sheet to the agent), sync via the user's own repo, image attachments with per-model vision, multi-file change preview in approval cards · 0.1.30 local crash report · 0.1.31 upload-gating rule · 0.1.32 settings search · 0.1.33 chat backup · 0.1.34 perf baselines · 0.1.35 agent scenario tests (wire layer) · 0.1.36 chat keyboard shortcuts · 0.1.37 tablet content width · 0.1.38 blame engine · 0.1.39 accessibility pass · 0.1.40 blame sheet · 0.1.41 clearer provider errors · 0.1.42 model seam · 0.1.43 loop tests · 0.1.44 approval and stop tests · 0.1.45 per-reply caption · 0.1.46 in-app user guide · 0.1.47 resume test · 0.1.48 template checks · 0.1.49 file history · 0.1.50 long-chat guard · 0.1.51 pending-approval restart test
**0.2.12 (Dec 2026):** assistant manners — questions answered not acted on, cards in the user's language, read-before-edit, run brake (`V0212Test`, `V0212LoopTest`).
**0.2.13 (Dec 2026):** cloud computer — full-width screen with Fit/Fill, fixed header, floating popup window (snap, resize, remembered place, bubble, immersive full screen, PiP, auto-open), trackpad mode and two-finger gestures, sticky modifiers and shortcuts, hardware keyboard/mouse, Saqr's click trail and step caption, link quality and refresh presets, minutes and idle guards (`V0213Test`). Gaps: resolution/quality presets and real pointer move/drag/wheel need new proxy routes.
**0.2.14 (Dec 2026):** cloud computer made real through a machine-side helper over the existing exec route — JPEG/WebP quality presets with Auto, desktop resolution presets (machine, phone landscape/portrait, Auto), real pointer move, drag and wheel, true latency, real pause (desktop SIGSTOP; provider stop/start ready for when the proxy lists it), «turn off, keep files», file transfer both ways with progress, session replay (`V0214Test`). Gaps: no frame streaming route; desktop capped at the proxy's Xvfb 1024×768.
**Open, needs the owner / مفتوح عند المالك:** Play Console account and pricing; stable-signing approval per release; device matrix and device QA of 0.1.20 to 0.1.29; gallery PR merge; GitHub Actions budget on the private repo (currently $0 with no card). **Open, autonomous / مفتوح ذاتيًا:** git blame in the editor (low impact, deferred).

### الموجة أ · الموثوقية والصقل / Wave A: reliability and polish (autonomous, first)
1. Crash/ANR hardening: error and offline states on every network path, cancel-safe agent runs, process-death restore tests for sessions and tasks.
2. Release-build smoke: R8 minified release assembled and verified in CI-less local script (keep rules, reflection, WebView, billing); APK verify step in release recipe.
3. Accessibility pass: TalkBack order, 48dp targets, contrast audit of both themes, font-scale 200% layouts, RTL mirror audit with screenshots.
4. Startup and memory: measured baselines (timing tests), lazy init of terminal/MCP/voice, session list paging for 500+ sessions.
5. In-app help and first-run: guided first project in Arabic, contextual tips, an examples gallery of prompts.
6. Docs: bilingual README refresh, privacy policy page, FAQ, security model write-up.

### الموجة ب · القدرات / Wave B: capabilities (highest impact first)
1. Agent quality: stronger edit tools (multi-file refactor with preview), diagnostics-aware fix loop (compiler/lint output into context), test-runner integration with pass/fail summaries, auto-resume after interruption.
2. Git: merge-conflict resolver UI, stash/cherry-pick, blame in editor.
3. Sentinel (scheduled local tasks): nightly tests, morning digest notification.
4. Home-screen widget and Quick Tile for the running task.
5. Dynamic color (Material You) option, motion tokens and haptics.
6. Visual editor v1: live color/spacing/text edits from the preview mapped to code.
7. Community gallery: templates pulled from the public saqr-gallery repo (first PR awaiting owner merge).
8. Sync via the user's own private repo (settings, themes, commands), no central server.
9. Image-to-UI and screenshot-driven fixes through the active vision-capable model.

### الموجة ج · الإطلاق / Wave C: launch gates for 1.0
1. Field numbers from a real device matrix (needs the owner's devices; QA list accumulates from his notes).
2. Stable-signed releases with the new release key (needs his vault approval each time the password is used).
3. Google Play Console account, store listing, screenshots, demo video, pricing: owner decisions (paid account), prepared by us as drafts.
4. Crash-free >= 99.5% on closed beta; zero user data collected.

### الموجة د · الجودة العميقة / Wave D: depth and trust (autonomous, from the 0.1.30 audit)
Audit basis: 36.6k lines of Kotlin, 80 test classes, release build not minified, no crash visibility, no agent regression suite, no startup baseline.
1. **Crash visibility (0.1.30, shipped):** local crash recorder with a share-or-clear card; makes the crash-free gate measurable with no telemetry.
2. **(0.1.35 shipped the wire-layer half; the whole-loop harness needs AgentSession to take an injectable LLM and env, then scenarios for edit, fix-loop, approval, cancel, resume) Agent regression suite:** scripted-LLM scenario tests (edit, fix-loop, approval, cancel, resume) so prompt or tool changes cannot silently break the loop.
3. **(already shipped in Majlis, audited 0.1.32) Session export:** share a finished session as Markdown (prompts, plan, changed files, summary), secrets scrubbed.
4. **(0.1.32, shipped) Settings search:** one search box over the 2k-line settings screen.
5. **(0.1.34, shipped; startup audited, already lazy) Performance baselines:** cold-start and first-message timing tests with budgets; lazy init of terminal, MCP and voice.
6. **Release hardening:** enable R8 (keep rules already written) behind a CI build plus startup smoke; ships only after the owner's device QA passes. Needs a device, so parked until QA.
7. **(0.1.31, shipped) Prompt-injection hardening:** tests that web and MCP tool output cannot trigger approvals or secret reads; extends the existing SafetyPolicy tests.
8. **(0.1.33, shipped; settings part already existed in sync) Backup and restore:** one-tap encrypted export of sessions and settings to a file, complementing repo sync.

**Rule:** every item ships with tests, EN+AR strings, a bilingual CHANGELOG entry and a mirrored public release; the order inside each wave follows impact, and this section is updated in the same commit as each release.

### الموجة هـ · الصقل والوصول / Wave E: polish and reach (autonomous, from the 0.1.35 audit)
Audit basis: hardware-keyboard shortcuts exist only inside the code editor; no large-screen layout (no window size classes); git blame still missing; no contributor map.
1. **(0.1.35, shipped with this plan) Contributor map:** `docs/ARCHITECTURE.md`.
2. **(0.1.36, shipped) Keyboard shortcuts:** Ctrl+Enter to send, Ctrl+F in chat search, Esc to stop, for external keyboards and tablets (pure key-mapping, tested).
3. **(0.1.37 shipped the width cap for Home, Settings, Accounts, Plans, onboarding; the two-pane project screen is still open) Large-screen layout:** two-pane chat plus preview or editor on tablets and foldables (window size classes).
4. **Git blame in the editor:** (0.1.38 engine, 0.1.40 editor sheet, shipped).
5. **(0.1.39, shipped) Accessibility pass** on the newest screens (settings search, chat backup, crash card): TalkBack order, 200% font, contrast.
6. **Per-turn cost summary** (shipped 0.1.45 as the per-reply caption; see Wave F item 4).
7. **Whole-loop agent harness:** make `AgentSession` take an injectable model and environment, then scenario tests for edit, fix-loop, approval, cancel and resume.


### الموجة و · الاعتمادية والعمق / Wave F: reliability and depth (autonomous, from the 0.1.40 audit)
Audit basis: the agent loop (AgentSession) cannot be tested end to end because it takes Android-bound stores; provider errors cover 7 kinds but not wrong-model or context-overflow; the project screen is single-pane on tablets; there is no Arabic user guide inside the app.
1. **(0.1.41, shipped) Provider error coverage:** wrong model name and context-too-long explained in plain words, tested.
2. **(0.1.42, shipped) Agent loop seam:** put the model client behind a small interface with the current client as default, so the loop runs in a JVM test with a fake model (behaviour unchanged).
3. **(0.1.43 plain reply, read-only tool call, provider failure; 0.1.44 stop, reject and approve; 0.1.47 resume. Shipped) Whole-loop scenario tests** (Wave E item 7): edit, fix-loop, approval, cancel, resume.
4. **(0.1.45, shipped) Per-reply cost caption** under each answer (tokens and cost, `~` when estimated).
5. **Two-pane project screen** on tablets and foldables.
6. **(0.1.46, shipped) User guide inside the app** (6 topics, EN+AR), in Settings and found by Settings search.

### الموجة ز · العمق اليومي / Wave G: daily-use depth (autonomous, from the 0.1.46 audit)
Audit basis: the agent loop now has scenario tests for reply, tool call, failure, stop, reject and approve; resume after a kill was untested. Project templates exist (web, Python, Node, Compose, IME) but their scaffolds have no integrity tests. Git has blame and stash but no per-file history. The chat list and editor have no recorded performance guard for very long chats.
1. **(0.1.47, shipped) Resume scenario test:** kill mid-turn, reopen, resume.
2. **(0.1.48, shipped) Template integrity tests:** every template scaffolds its entry file, a README and a .gitignore, with no unresolved placeholders, tested on a temp directory.
3. **(0.1.49, shipped) File history:** `git log` for the open file, listed under the blame rows in the same sheet.
4. **(0.1.50, shipped) Long-chat guard:** audited (keys already stable, one-pass filter); added 2,000-item tests for keys, filtering and save/load.
5. **(0.1.51, shipped as a test) Approval card survives a restart:** audit what a restored session shows for a pending file or command approval, then test and fix.

---

### الموجة ح · الأمان والمتانة / Wave H: secrets and error paths (autonomous, from the 0.1.52 audit)
Audit basis: unit coverage is broad (every subsystem has tests under a feature-named class). Gaps found by reading error paths: provider error bodies reached the chat, the model and logs unredacted. Remaining no-device work is error-path hygiene; layout work (Wave F item 5) waits for device QA.
1. **(0.1.52, shipped) Provider error redaction:** scrub the API key from every LlmException; tests.
2. **(0.1.53, shipped) Run-failure notice and side lines:** the top-level turn failure notice, the reviewer-failed line and the router failover audit line use raw `e.message`; route them through `AuditLog.redact` with the GitHub token and the provider key (non-LLM exceptions, such as git or network errors, can carry credentials in URLs); test.
3. **(0.1.54, shipped) Settings export audit** (found stdio MCP env values synced in plain text; names only now, local values kept on apply). Original scope: confirm chat backup and any exported log never include keys; add a test that scans an export of a settings fixture holding fake keys.

---

### الموجة ط · الأسرار في التصدير والمزامنة / Wave I: secrets in exports (autonomous, from the 0.1.54 audit)
Audit basis: Wave H found secrets reaching synced settings through free-text fields. Wave I walks every other free-text field that leaves the device.
1. **(0.1.55, shipped) MCP server URLs:** credential-looking query values are blanked in sync and refilled locally on apply.
2. **(audited, no change) Packs and skills sync:** audit `packsJson` and exported skill bundles for pasted keys; scan with the same redactor and warn at export.
3. **(0.1.56, shipped) Crash report redaction** (was git tokens only; now the full redactor). Original scope: share and crash text: audit the crash card, shared logs and the "copy error" action for unredacted provider text.
4. Chat backup: audited, encrypted with the user's passphrase, no change.

---

### الموجة ي · الصدق والمتانة / Wave J: honest failure states (autonomous, from the 0.1.57 audit)
Audit basis: step, time, cost and concurrency settings are all clamped; GitHub error paths carry no tokens; the one silent degradation found is the plain-prefs fallback when the keystore fails.
1. **(0.1.57, shipped) Unencrypted-keys notice** in Settings when the keystore fell back to plain prefs.
2. **(0.1.58, shipped for sync; backup restore already reports added and skipped) Other silent fallbacks:** list every `runCatching { ... }.getOrNull()` that hides a user-visible failure (sync apply, backup restore, skill install) and surface a notice where the user would otherwise think it worked.
3. **(device QA) Two-pane tablet project screen** (Wave F item 5).

---

### الموجة ك · الموثوقية مع المزودين / Wave K: provider reliability (autonomous, from the 0.1.59 audit)
Audit basis: ErrorExplainer and LlmRetry only understood errors that carry an HTTP code; streams fail mid-reply without one.
1. **(0.1.59, shipped) Mid-stream busy and rate-limit errors** classified and retried once.
2. **(0.1.60, shipped as a test) Partial reply on stream failure:** check what the chat shows when a stream dies after some text; keep the partial text and offer retry instead of dropping it; test with a fake client.
3. **(0.1.61, shipped) Model list failures:** the model picker's fetch error path (listModels) should say why (auth, offline) using ErrorExplainer.

---

### الموجة ل · لا فشل صامت / Wave L: no silent failures (autonomous, from the 0.1.62 audit)
Audit basis: grep of every user-visible `message` use in ui/. Only null-message failures were silent (project create, GitHub sign-in); provider and Accounts paths already redact.
1. **(0.1.62, shipped) `errorLine` helper** used by project create, sign-in and device flow.
2. **(next) IDE model duel and build pane:** confirm the duel side error and build failures also use `errorLine` and never show a blank card.

---

### الموجة م · أدوات تحرير أقوى / Wave M: sharper agent edits (autonomous, from the 0.1.62 review of the tool set)
Basis: the agent has one-snippet edit_file only; on weak connections and small models, failed matches and repeated calls are the main cost.
1. **(0.1.63, shipped) `multi_edit_file`** (atomic, ordered) and indentation-tolerant unique matching in `edit_file`.
2. **(0.1.64, shipped) `move_file` tool** with the same approval plan (delete plus create), so refactors stop needing delete + write.
3. **(0.1.88, shipped) read_file with symbol outline** for large files: a truncated read ends with a `line| declaration` map (Kotlin/Java, Python, JS/TS) so the agent picks the right range.

---

### الموجة ن · الحاسوب السحابي / Wave N: cloud workspace (owner request, 28 Nov)
Plan: provider interface + fake provider, then Daytona behind a free token proxy (Cloudflare Workers free tier). Provider key never in the APK. No card, no paid plan.
1. **(0.1.65, shipped) Core:** `cloud_run` / `cloud_test` / `cloud_sync`, snapshot with secret filter, daily cap, per-command timeout, kill at turn end, approval on first use, off by default.
2. **(0.1.66, shipped) Daytona provider + token proxy:** Cloudflare Worker (free tier) in front of Daytona; key stays in the Worker.
3. **(0.1.66 partial) Settings:** switch + token field. **Next:** live meter, daily minutes field, result card with log tail.
4. **(phase 2, owner request) Live desktop:** "show the computer". `/desktop` proxy route starts Daytona's desktop (noVNC), WebView viewer, then desktop tools (`cloud_screenshot`, `cloud_click`, `cloud_type`, `cloud_key`) so the owner watches Saqr work in real time.
5. **(phase 3, owner request) Secrets vault:** Keystore-backed encrypted entries managed by the user (logins, passwords, tokens). Injected into cloud runs as env vars through the proxy, never returned in output (the secret filter also scrubs these values), same approval plan, never shown in chat.
6. **(later) Preview URLs, APK artifact download, persistent workspaces.**

---

## 1 · الرؤية والمبادئ الحاكمة

صقر كود ليس «تطبيق محادثة مع ذكاء اصطناعي»؛ هو **استوديو برمجة متنقل كامل**: وكيل يخطط ويبرمج ويراجع، يبني APK موقّعًا على الجهاز، ينشر على المستودعات، ويحترم مفاتيح المستخدم وبياناته. هذه الخارطة — مرسومة من جديد بالكامل — تجعله خلال أربعة إصدارات **أجمل مظهرًا، أعمق ذكاءً، أوسع تكاملًا، ومتجرًا حقيقيًا على Play**.

| # | المبدأ | معناه عمليًا |
|---|---|---|
| 1 | **عربي أولًا** | كل شاشة ونص ومخرَج مساعد بالعربية أولًا وإنجليزية كاملة؛ RTL أساس التصميم لا ترجمة تُركَّب عليه |
| 2 | **مفاتيحك وبياناتك عندك** | BYOK بلا خادم مركزي يجمع البيانات؛ أي مزامنة تمر عبر مستودع المستخدم نفسه لا سحابتنا |
| 3 | **يعمل حيث يعمل المستخدم** | هاتف 4GB يبني قالب Lite؛ الوضع الصحراوي للشبكة الضعيفة والحرارة المرتفعة والبطارية المنخفضة |
| 4 | **صدق مع المستخدم** | كل حد مجاني يفتح شرحًا وسعرًا واضحين بدل الفشل الصامت؛ أرقام ميدانية منشورة لا وعود تسويقية |
| 5 | **جودة قبل عدد الميزات** | كل ميزة باختبارات وثنائية اللغة في نفس الـ commit؛ إصدار متين واحد خير من خمسة هشّة |

## 2 · نقطة الانطلاق: تقييم 0.11.0 بصدق

| المحور | النضج | المُنجز | الفجوة نحو 1.0 |
|---|---|---|---|
| نواة الوكيل | 85% | فريق (مخطط ← مبرمج ← مراجع)، ضغط سياق، كاشف حلقات، أدوات ويب وجودة، جلسات دائمة، تشغيل خلفي | ذاكرة طويلة المدى، فهرس مشروع، موجّه نماذج |
| البناء على الجهاز | 80% | Debian + JDK 17 + SDK داخل proot، تنزيلات مثبتة SHA-256 قابلة للاستئناف، مرايا aapt2، إصدار موقّع، تحقق توقيع، إدارة مخزون | إثبات ميداني على شرائح متنوعة ونشر الأرقام |
| الواجهة والتجربة | 65% | نظام Falcon (ذهبي × جرافيتي، ثيمان، Plex Arabic)، محرر 12 لغة، معاينة وانتقاء عناصر | هوية غير مكتملة، بلا ثيمات ولا لوحة أوامر ولا شاشة رئيسية حية |
| المنصة والتكاملات | 92% | GitHub/GitLab/Gitea مع MR/PR وDevice Flow، MCP (HTTP + stdio) بأدوات مُدارة مع OAuth (PKCE)، حزم مهارات `.saqrpack`، بناء سحابي BYOC على مستودع المستخدم، معرض مجتمع على مستودع عام، مزامنة مشفرة عبر مستودع المستخدم الخاص | — |
| العمل والتوزيع | 60% | خطط ريال، Play Billing PBL 8، مويسر، رموز `SQ1.`، بوابات صادقة | Play Console، قوائم المتاجر، التوثيق والفيديو |

**ثلاث فجوات تحكم ترتيب الإصدارات:** (أ) البناء ممتاز في الكود وغير مثبت ميدانيًا؛ (ب) الوكيل بلا ذاكرة؛ (ج) الهوية البصرية لم تكتمل. لذلك رُتّبت الخارطة: **مظهر ← عقل ← أجنحة ← انقضاض.**

## 3 · المحاور الستة ونجم كل محور

| المحور | الجملة النجمية | مؤشر القياس |
|---|---|---|
| الهوية والتجربة | «أجمل أداة برمجة عربية على الهاتف» | الوصول لأي أداة في ≤ نقرتين، ومظهر يُلهم الثقة من أول شاشة |
| العقل | «وكيل يتذكّر، يُوجّه، ويوازن التكلفة» | توفير ≥ 25% من تكلفة الجولة المركبة مع ثبات جودة المراجعة |
| البناء والشحن | «من الكود إلى APK موقّع، موثوقًا في الميدان» | نجاح بناء ميداني ≥ 90% عبر مصفوفة الأجهزة |
| المنصة | «يقرب الهاتف من بيئة سطح المكتب» | MCP كامل + حزم مهارات + بناء سحابي اختياري |
| العمل | «متجر حقيقي يحقق أول إيراد» | نشر على Play + تحويل مدفوع ≥ 2% في أول شهرين |
| الثقة | «آمن وخصوصي ومستقر» | crash-free ≥ 99.5%، وصفر بيانات تُجمع عن المستخدم |

---

## 4 · خارطة الإصدارات

### v0.12 «ريش جديدة» — الهوية والتجربة (ديسمبر 2026 · 4–5 أسابيع)

الإصدار الذي يُكمل المظهر: نظام تصميم 2.0، ثيمات توليدية، لوحة أوامر، وشاشة رئيسية حية.

| الميزة | الوصف | معيار القبول | أولوية |
|---|---|---|---|
| توكنات التصميم 2.0 ✓ شُحنت في 0.12 | إكمال منظومة SaqrColors بتوكنات حركة ونصف قطر وظلال وطباعة، وثيم «ليل» OLED أسود نقي + حزم مخصصة تُشتق منها لوحة كاملة | تبديل الثيمات فوري بلا إعادة تشغيل (داكن/فاتح/OLED/مخصص/نظام)، ولا لون جديد خارج التوكنات في مسار الثيمات | P0 |
| ديناميكي Material You | على أندرويد 12+ يبني خيار «لون النظام» لوحة من خلفية المستخدم مع بقاء الذهب لمسة ثانوية | خيار يعمل على 12+ ويتجاهل بأمان على الإصدارات الأقدم | P1 |
| استوديو الثيمات v1 ✓ شُحنت في 0.12 (من كلمة المزاج؛ من صورة متبقٍ) | توليد ثيم كامل من كلمة مزاج عبر النموذج النشط، معاينة حية، حفظ وتصدير/استيراد JSON، وستّ حزم جاهزة | ثيم من كلمة المزاج خلال ثوانٍ، و6 حزم جاهزة (نجد، تهامة، البحر، الوادي، عُمان، الأندلس) — الصورة تبقى للإصدار التالي | P0 |
| لوحة الأوامر العربية ✓ شُحنت في 0.12 | بحث موحد من أي تبويب: ملفات، أوامر شرطة، إعدادات، جلسات، أدوات MCP | أول نتيجة في ≤ 100ms على مشروع من 500 ملف، وتفهم المرادفات العربية وصيغ الهمزات | P0 |
| الشاشة الرئيسية الحية ✓ شُحنت في 0.12 (البناء والفرع؛ الجلسة النشطة عبر اللوحة) | لوحة مشاريع: لكل مشروع آخر بناء وحالته، فرع git، وحجم مخزون البناء | تحديث لحظي والانتقال للبناء أو الجلسة بنقرة | P1 |
| لمسات المحرر ✓ شُحنت في 0.12 | حجم خط قابل للضبط (12–20sp)، التفاف أسطر قابل للتبديل، شريط أدوات المحرر (خط أكبر/أصغر + التفاف) | تُطبَّق فورًا وتُحفظ في الإعدادات | P1 |
| حركة ولمس | توكنات حركة (انقضاض/ارتفاع/رفرفة)، انتقالات مشتركة بين التبويبات، لمس اهتزازي للنجاح والخطأ | سلاسة 60fps، واحترام «تقليل الحركة» من النظام | P1 |
| الأرقام الميدانية الأولى | مصفوفة أجهزة (Snapdragon وMediaTek، 4–8GB) عبر خطوات التجهيز والبناء والنشر في README | جدول أزمنة وأحجام وذاكرة وبطارية لجهازين على الأقل | P0 |

**خارج النطاق صراحةً في 0.12:** تحرير بصري للواجهات، بناء سحابي، مزامنة — لها إصداراتها.

### v0.13 «عقل الصقر» — الذكاء الأعمق (يناير 2027 · 5 أسابيع)

| الميزة | الوصف | معيار القبول | أولوية |
|---|---|---|---|
| بنك الذاكرة | ملف ذاكرة حي لكل مشروع: قرارات، أسلوب المستخدم، أخطاء تعلمها، تفضيلات؛ يتحديث بعد كل جولة ويُدار من لوحة ويُحقن في السياق | «استخدم GetX دائمًا» تُقال في جلسة قديمة تُطبَّق تلقائيًا في جلسة جديدة | P0 |
| فهرس المشروع | فهرس رموز محلي (دوال/فئات/ملفات) + قصاصات سياق تلقائية قبل كل جولة + تضمينات اختيارية عبر مزوّد المستخدم بكاش محلي | «أين الدالة X؟» يعيد الملف والسطر بلا مسح يدوي | P0 |
| موجّه النماذج | توجيه تلقائي حسب الخطوة: المخطط ← نموذج رخيص، الكود ← الأقوى، المراجعة ← متوسط، مع تقدير توفير ظاهر | توفير ≥ 25% مع بقاء جودة المراجعة، وقابل للتعطيل | P1 |
| مدرّب صقر | وضع تعليمي للمبتدئين: كل دفعة تعديلات تُشرح بالعربية المبسطة مع «لماذا هذا الاختيار؟» | مفتاح في الإعدادات وبطاقة شرح بعد كل دفعة | P1 |
| صوت بلا يدين | جلسة صوتية كاملة: استماع مستمر، قراءة الفروقات، موافقة صوتية («وافق» / «ارفض») | إتمام جولة من الطلب إلى الموافقة صوتيًا بالعربية | P2 |
| وضع صحراوي | توفير البطارية والشبكة والحرارة: ضغط سياق أعلى، تعطيل الصور، تأجيل التنزيلات الكبيرة للواي فاي، إيقاف مؤقت عند الحرارة | يُفعَّل تلقائيًا عند بطارية < 20% أو حرارة مرتفعة، ويظهر في شريط الحالة | P2 |

### v0.14 «أجنحة مفتوحة» — المنصة والتكامل (فبراير 2027 · 5 أسابيع)

| الميزة | الوصف | معيار القبول | أولوية |
|---|---|---|---|
| MCP عبر OAuth | دخول PKCE لخوادم MCP المحمية من الإعدادات | ربط خادم يتطلب OAuth واكتشاف أدواته كاملة | P1 |
| حزم المهارات | حزمة `.saqrpack` تنصب قالبًا وأوامر مخصصة وقواعد AGENTS.md وأدوات مفضلة بنقرة | تثبيت حزمة «Flask» يضف قالبًا وأوامرًا جاهزة في ≤ 5 ثوانٍ | P0 |
| بناء سحابي اختياري (BYOC) | للهواتف الضعيفة: تشغيل البناء على GitHub Actions في مستودع المستخدم نفسه، وإعادة APK للمعاينة والتثبيت داخل التطبيق | بناء قالب Compose سحابيًا في ≤ 15 دقيقة مع سجل مباشر | P1 |
| مزامنة عبر المستودع | تصدير/استيراد الإعدادات والثيمات والأوامر المخصصة عبر ملف أو مستودع خاص مشفر — بلا خادم مركزي | إعداد جهاز ثانٍ في ≤ دقيقتين | P2 |
| صقر الحارس | مهام مجدولة محلية: اختبارات ليلية، تقرير صباحي بإشعار، مراقبة فروقات مستودع المستخدم | مهمة مجدولة تعمل في وقتها ويصل تقريرها | P2 |
| ويجت وبلاطة | ويجت حالة المهمة الجارية على الشاشة الرئيسية + Quick Tile لتشغيل/إيقاف الوكيل | تحديث لحظي وإيقاف بنقرة | P2 |
| معرض المجتمع | معرض قوالب ومشاريع عربية يُسحب من مستودع GitHub عام، والمساهمة عبر PR | تصفح وتثبيت قالب من المعرض بنقرة | P1 |
| استوديو بصري v1 | توسيع انتقاء العناصر إلى تحرير مباشر (لون، مسافة، نص) من المعاينة يُترجم بدقة إلى الكود | تعديل لون/مسافة من المعاينة يعدّل السطر الصحيح | P2 |

### v0.15 «النواة المستقلة» — Autonomous Core (المرحلة 2 · نوفمبر 2026)

| الميزة | الوصف | معيار القبول | أولوية |
|---|---|---|---|
| سجل الأدوات | درجة خطورة ومهلة وسياسة إعادة لكل أداة؛ رفض أي اسم خارج السجل | المواصفات التي يراها النموذج مطابقة حرفياً، واسم مجهول يُرفض | P0 |
| بوابة الإنهاء | في وضع الفريق: فحص واختبارات قبل إنهاء مهمة غيّرت ملفات، والإخفاق يعود للمبرمج (جولتان) | لا «تم» بلا فحص فعلي؛ الحالة تُعلَن بصدق | P0 |
| سياسة أوامر متدرجة | الأوامر عالية الخطورة تنتظر بطاقة موافقة فوق قائمة الحظر | تمويه `r''m -r` يُكتشف؛ الوكيل لا يوافق على نفسه | P0 |
| حارس الحلقات v2 | دورات A-B-A-B، تكرار نفس الخطأ، سلاسل بلا تقدم | تنبيه ثم إيقاف | P1 |
| قراءات متوازية | أدوات القراءة الآمنة حتى ٣ معاً بمهلة لكلٍّ | النتائج بترتيبها الأصلي | P1 |
| مرونة النموذج | إعادة محاولة ثم نموذج بديل من مزوّدات المستخدم المُعدّة | لا افتراض لمفتاح غير موجود | P1 |
| حالة المهمة والميزانيات | ‎.saqr/tasks لكل مهمة، وحدود خطوات/دقائق/تكلفة | الاستئناف يستعيد الخطة والخطوة والتكلفة | P1 |
| سجل التدقيق والمحتوى غير الموثوق | ‎.saqr/audit.jsonl محجوب الأسرار، وتغليف مخرجات الويب وMCP | لا أسرار في السجل؛ التغليف لا يُكسر من داخل المحتوى | P1 |

### v0.16 «فريق الوكلاء» — Agent Team & Orchestration (المرحلة 3 · نوفمبر 2026)

| الميزة | الوصف | معيار القبول | أولوية | الحالة |
|---|---|---|---|---|
| سجل الأدوار | ١٢ دوراً بأدوات مسموحة وفئة نموذج وحد خطوات | أدوات المراجع/الأمن/الباحث للقراءة فقط؛ git_push يبقى بموافقة | P0 | ✅ |
| القائد | تصنيف بالقواعد أولاً، واختيار أقل عدد من الأدوار مع السبب | سؤال بلا فريق؛ تعديل صغير = مطوّر + مراجع | P0 | ✅ |
| مخطط المهام | أدوار واعتماديات، كشف الحلقات، الترتيب، الجاهز، نسبة التقدم | يُحفظ في ملف المهمة ويُستأنف؛ الخطط القديمة تُقرأ | P0 | ✅ |
| التنفيذ والسياق | ترتيب الاعتماديات، توازي قراءة ≤٢ خلف مفتاح، سياق محدود لكل دور | لا يرى أي دور المحادثة كاملة | P1 | ✅ |
| التعاون | مراجعة ← صاحب العمل ← المصحّح ← المستخدم؛ إعادة إسناد بعد فشلين؛ كشف التعارض | السيناريو ٦: مخطّط + مطوّر + مراجع يتعاونون (اختبار بنموذج وهمي) | P1 | ✅ |
| تكلفة الأدوار | تكلفة كل دور وتقدير قبل البدء | لا تخمين لسعر مجهول | P1 | ✅ |

**ما بعدها (المرحلة 4):** ذاكرة طويلة عبر المشاريع باسترجاع بالصلة وسجل «خطأ ← إصلاح»، وتوزيع ديناميكي حسب أداء كل نموذج في الأدوار، وإصدارات وصلاحيات لحزم المعرض.

### v0.17 «محرك الذاكرة والموجّه» — Memory Engine & Model Router (المرحلة 4 · نوفمبر 2026)

| الميزة | الوصف | معيار القبول | أولوية | الحالة |
|---|---|---|---|---|
| ذاكرة بثلاث طبقات | الجلسة (ملخّص متجدّد)، المشروع (إدخالات بأنواع وملفات ومصدر)، طويلة المدى (تفضيلات عبر المشاريع) | ملف الذاكرة القديم يُحمَّل؛ لا تسرّب بين المشاريع؛ الطبقة العامة مُطفأة افتراضياً | P0 | ✅ |
| دروس «خطأ ← حل» | التقاط تلقائي عند تحوّل الفحص من فشل إلى نجاح، بلا تكرار، وعرضها على المصحِّح | نفس الخطأ بأرقام أسطر مختلفة = درس واحد | P1 | ✅ |
| استرجاع بالصلة | BM25 على الجهاز مع تطبيع العربية، أهم K بدل الكل | بلا مكتبات تضمين؛ الإيقاف = السلوك القديم | P1 | ✅ |
| حارس الأسرار | على كل طبقة، بالأنماط وبمفاتيح المستخدم الفعلية | اختبارات تزرع أسراراً في كل طبقة | P0 | ✅ |
| الموجّه الذكي | جدول قدرات، توجيه حسب الفئة والقدرة والسياق والتوفّر، مراجِع مستقل | المزوّد بلا مفتاح مستبعد؛ الإيقاف = موجّه الصقر كما هو | P0 | ✅ |
| سلسلة البدائل | بديل المستخدم أولاً ثم مزوّدات أخرى | السيناريو ١٢: تعطّل المزوّد ← التحوّل للبديل (اختبار بعميل وهمي) | P0 | ✅ |
| سقف الإنفاق والتقدير | سقف يومي/شهري يوقف بإشعار، تقدير بأسعار حقيقية كنطاق | لا تخمين لسعر مجهول | P1 | ✅ |

**ما بعدها:** تضمينات المزوّد الاختيارية للاسترجاع، توجيه حسب أداء النماذج الفعلي، إضافة الإعدادات الجديدة إلى قائمة المزامنة، واختبار ميداني للموجّه والذاكرة مع مزوّدين حقيقيين.

### v0.18 «مهارات صقر» — Agent Skills & Gallery (المرحلة 5 · نوفمبر 2026)

| الميزة | الوصف | معيار القبول | أولوية | الحالة |
|---|---|---|---|---|
| قسم المهارات في الحزمة | `skills` اختياري في ‎.saqrpack (الإصدار 2 للحزم ذات المهارات فقط) | الحزم القديمة وفهرس المعرض القديم يُقرآن ويُثبّتان كما هما | P0 | ✅ |
| مدير المهارات | تثبيت، تحديث بفرق السجل، حذف، تفعيل، تصدير/استيراد، خاصة، بحث عربي، فئات، تقييم واستخدام | مسار تحقق واحد لكل المصادر | P0 | ✅ |
| فحص الأمان والبصمة | حقن الأوامر، الأسرار، العناوين الداخلية، المحارف المخفية، الحجم، SHA-256 عند التثبيت والتحديث | رفض صادق بالسبب؛ HIGH لا تُمنح أبداً | P0 | ✅ |
| دمج الوكيل | ‎`$id` يدوياً، وBM25 تلقائياً (مُطفأ افتراضياً) مع سبب في التدقيق، وغلاف «بيانات» وتقاطع مع أدوات الدور | السيناريو ١١: مهارة من المعرض تُثبَّت وتُقيَّد وتُستخدم في دور | P0 | ✅ |
| المعرض | حقول اختيارية (إصدار، بصمة، صلاحيات، تقييم للعرض، سجل، عدد مهارات)، «تحديث متاح»، ترخيص MIT ومدقق CI في مستودع المعرض | الفهرس القديم يعمل؛ المدقق يعكس قواعد التطبيق | P1 | ✅ |

**ما بعدها (انتقلت إلى v0.19):** إدراج المهارات في المزامنة المشفّرة، اختبار ميداني للمدير والإرفاق مع مزوّدين حقيقيين، ومهارات مجتمعية إضافية عبر طلبات الدمج.

### v0.19 «المزامنة الكاملة» — Full Sync & Field Proof (المرحلة 6 · نوفمبر 2026)

| الميزة | الوصف | معيار القبول | أولوية | الحالة |
|---|---|---|---|---|
| مزامنة مفاتيح النواة والفريق والذاكرة والمهارات | 27 مفتاحًا سلوكيًا وحدّيًا في اللقطة المشفّرة؛ لا أسرار | جهاز ثانٍ يحصل على الإعدادات نفسها؛ لقطة أقدم لا تغيّر القيم؛ القيم التالفة تُتجاهل | P1 | ✅ |
| مهارات في المزامنة | نصوص المهارات المثبّتة داخل اللقطة المشفّرة | حدّ حجم + إعادة فحص SkillSafety عند التطبيق | P2 | ☐ |
| تضمينات اختيارية | تضمينات المزوّد للاسترجاع بدل BM25 فقط | مُطفأة افتراضيًا والإيقاف = السلوك الحالي | P2 | ☐ |
| توجيه بالأداء | تعلّم أداء النماذج الفعلي في الأدوار | قرار مدقَّق وقابل للإيقاف | P2 | ☐ |
| اختبار ميداني | جهاز حقيقي ومزوّدان | قائمة فحص منشورة | P0 | ☐ |

### v1.0 «الانقضاض» — الإطلاق الرسمي (مارس–أبريل 2027 · 4 أسابيع)

| الميزة | الوصف | معيار القبول | أولوية |
|---|---|---|---|
| إثبات ميداني نهائي | مصفوفة موسعة (≥ 5 أجهزة، شريحتان) عبر كل مسارات البناء حتى الإصدار الموقّع | جدول أرقام منشور في README ونجاح ≥ 90% | P0 |
| إطلاق Google Play | منتجات بلاي مربوطة، صفحة مويسر عامة، إفصاح بيانات ومحتوى الذكاء الاصطناعي، قوائم AR/EN بلقطات | قبول التطبيق ونشره مع الشراء داخل التطبيق | P0 |
| أداء واستقرار | بداية باردة ≤ 1.5 ثانية على جهاز متوسط، صفر مخالفات StrictMode، تتبع أعطال وإصلاح | crash-free ≥ 99.5% في التجربة المغلقة | P0 |
| تدقيق أمني | مراجعة نهائية: تخزين المفاتيح، سياسة الأوامر، SSRF، مسارات الملفات، شبكة MCP | تقرير تدقيق داخلي مع إصلاح كل بند حرِج | P0 |
| توثيق وإطلاق | دليل «أول تطبيق من هاتفك في 10 دقائق» + 3 فيديوهات قصيرة + صفحة تعريف بسيطة | الدليل يُتبع حتى نهايته فينتج APK يعمل | P1 |
| ترحيب جديد | onboarding من 3 خطوات: اللغة والثيم والمزوّد، مع عينة جاهزة للتجربة الفورية | مستخدم جديد يصل أول رد من الوكيل في ≤ 3 دقائق | P1 |

---

## 5 · الإبداعات الموقّعة · Signature innovations

عشر أفكار جديدة كليًا في هذه الخارطة، تميّز صقر كود عن كل أداة برمجة متنقلة:

1. **استوديو الثيمات · Theme Studio** (0.12) — المشكلة: ثيمات أدوات المطورين ثابتة ومملة. الفكرة: صورة أو كلمة مزاج («غروب على الكورنيش») تتحول عبر النموذج إلى توكنات لونية كاملة متوافقة مع نظام الصقر، بمعاينة حية وتصدير ومشاركة. لماذا مميزة: أول مولّد ثيمات داخل بيئة تطوير متنقلة، ويبني على بنية التوكنات الموجودة. 
2. **بنك الذاكرة · Memory Bank** (0.13) — المشكلة: كل جلسة تبدأ من صفر والمستخدم يعيد شرح مشروعه. الفكرة: ذاكرة حية تتحديث تلقائيًا بعد كل جولة، يراها المستخدم ويعدلها، وتُحقن بذكاء في السياق. لماذا: تحوّل الوكيل من سائلٍ عابر إلى زميلٍ يعرفك.
3. **موجّه النماذج · Falcon Router** (0.13) — المشكلة: استخدام النموذج الأغلى لكل خطوة يرفع الفاتورة بلا داعٍ. الفكرة: توجيه تلقائي حسب نوع الخطوة مع تقدير توفير ظاهر في ورقة الاستخدام. لماذا: «صدق التكلفة» مبدأ أصيل في صقر، وميزة تنافسية حقيقية.
4. **لوحة الأوامر العربية · ⌘K بالعربي** (0.12) — المشكلة: التنقل في بيئة متعددة التبويبات بطيء. الفكرة: لوحة موحدة تفهم العربية والمرادفات («فتح الملفات»، «شغّل الاختبارات») وتنطلق من أي مكان.
5. **الوضع الصحراوي · Desert Mode** (0.13) — المشكلة: البناء والوكيل يستهلكان بطارية وبيانات على الشبكات الضعيفة وفي الحرارة. الفكرة: نمط كامل للترشيد يُفعَّل تلقائيًا ويُوضح للمستخدم، ويتماشى مع مقاومة الحرارة في البناء.
6. **مدرّب صقر · Saqr Coach** (0.13) — المشكلة: المبتدئ العربي يأخذ الكود جاهزًا بلا فهم. الفكرة: وضع تعليمي يشرح كل دفعة بالعربية المبسطة ويسأل سؤالًا يحفّز الفهم. لماذا: صقر لا يبرمج عنك فقط، بل يعلمك.
7. **الاستوديو البصري · Visual Studio للجوال** (0.14) — المشكلة: تعديل الواجهة يتطلب إلمامًا بالكود. الفكرة: تحرير مباشر للون والمسافة والنص من المعاينة، يُترجم بدقة إلى الكود. لماذا: يبني على انتقاء العناصر الموجود ويغلق فجوة «الصنعة البصرية».
8. **صقر الحارس · Guardian Jobs** (0.14) — المشكلة: المهام الروتينية (اختبارات، مراجعة فروقات) تتطلب فتح التطبيق. الفكرة: مهام مجدولة محلية تعمل في الخلفية وتصل تقاريرها بإشعار. لماذا: أول خطوة نحو «وكيل يعمل حتى وأنت نائم».
9. **حزم المهارات · Skill Packs** (0.14) — المشكلة: كل مطور يعيد تهيئة الأنماط نفسها. الفكرة: حزمة واحدة تنصب قالبًا وأوامر وقواعد وأدوات، وتُشارك مجتمعيًا عبر المعرض. لماذا: يجعل صقر منصة يبنيها مجتمعه لا فريق واحد.
10. **البناء السحابي الاختياري · BYOC** (0.14) — المشكلة: الهواتف الضعيفة لا تحمل Gradle. الفكرة: خيار يشغّل البناء على Actions مستودع المستخدم نفسه (مفتاحه ومستودعه، لا سحابتنا) ويعيد APK للتثبيت من التطبيق. لماذا: يوسع دعم الأجهزة دون كسر مبدأ الخصوصية إطلاقًا.

---

## 6 · المظهر: نظام تصميم «صقر 2.0»

الجمال هنا ليس زينة؛ هو أداة ثقة: مطور يفتح صقرًا أمام عميله فيفاخر. النظام يتوسع من الأساس الموجود (ذهبي `#E9B44C` × جرافيتي `#0A0B0D`، Plex Arabic، JetBrains Mono) بدل استبداله.

### 6.1 الرمز واللغة البصرية
- الصقر الهندسي المبسط (الأيقونة الحالية) يتحول إلى لغة: **زاوية انقضاض 20°** أساس ميلان العناصر الديناميكية (حبة التقدم، مؤشر البث)، **ريشة ذهبية** خطًا فاصلًا في البطاقات الكبيرة، ومونوجرام للفراغات الفارغة.
- قاعدة الذهب: ≤ 10% من أي شاشة — الذهب توقيعٌ يُقتصد، لا خلفية تُلبس.

### 6.2 المنظومة اللونية

| الثيم | الخلفية | النص | اللمسة الذهبية | الاستخدام |
|---|---|---|---|---|
| **غسق** (داكن افتراضي) | `#0A0B0D` جرافيتي | `#EDEEF0` | `#E9B44C` | الموجود ويبقى الأساس |
| **فجر** (فاتح) | `#F4F1EA` عاجي دافئ | `#1C1B18` | `#B07B24` ذهب أعمق للتباين | النهار، تباين AA كامل |
| **ليل** (OLED) | `#000000` | `#E8E9EB` | `#F0C568` أفتح | شاشات OLED وبطارية |
| **ديناميكي** (Material You) | من خلفية النظام | من النظام | الذهب ثانويًا | أندرويد 12+ |
| **ثيمات المجتمع** | تُولَّد من استوديو الثيمات وتُصدَّر/تُستورد JSON | — | — | نجد، تهامة، البحر، الوادي، عُمان، الأندلس |

كل الألوان عبر التوكنات (surface1–3، حدود، حالات، فارق ملوّن، طرفية) — لا لون واحد مكتوب داخل شاشة خارج `Theme.kt`.

### 6.3 الطباعة
- الأساس IBM Plex Sans Arabic بمقياس موحد: 34/28 عنوانًا، 20 فرعي، 16 جسمًا، 14 ثانوي، 12 شارة؛ ارتفاع سطر 1.6 للعربية ومسافات حرف مضبوطة للعناوين.
- JetBrains Mono للمُعرّفات والكود بأرقام تبويبية؛ حجم خط المحرر 12–20sp من إعدادات المستخدم.

### 6.4 الحركة واللمس
- توكنات ثلاثة: **انقضاض** (دخول سريع 220ms بمنحنى حاد)، **ارتفاع** (خروج/رفع 160ms)، **رفرفة** (تغذية راجعة 80ms).
- انتقالات shared-axis بين التبويبات، نبض هادئ لحبة التقدم أثناء العمل، واهتزاز دلالي: نقرة مزدوجة عند نجاح البناء، نبضة قصيرة عند الخطأ.
- احترام «تقليل الحركة» من النظام + مفتاح داخل التطبيق.

### 6.5 المكوّنات والأنماط
- بطاقات موحدة (نصف قطر 14dp وظل نظيف)، شارات حالة دلالية، skeleton loaders بدل دوائر التحميل في القوائم، فارق كود بتباين أعلى وترويسة ملف أوضح، شريط علوي زجاجي بضبابية حقيقية، وأيقونات Lucide موحدة 20/24dp.

### 6.6 RTL والوصولية
- كل شاشة تُصمَّم مرآةً أصلًا؛ الكود دائمًا LTR حتى داخل الواجهة العربية.
- تباين ≥ 4.5:1، أهداف لمس ≥ 48dp، تكبير خط حتى 200%، تسميات TalkBack عربية كاملة، ودعم الحركة المخفضة.

### 6.7 البداية والرئيسية
- شاشة بداية جديدة بحركة رفرفة الصقر، ثم الرئيسية الحية: بطاقات مشاريع لحظية، زر «جلسة جديدة» بارز، وشريط حالة المهمة الخلفية — أول ما يراه المستخدم هو الخطوة التالية، لا قائمة إعدادات.

---

## 7 · شريط الجودة والمؤشرات

**شريط الجودة لكل إصدار (غير قابل للتفاوض):** اختبارات وحدة لكل ميزة (نمط `V0xFeaturesTest`)، سلاسل ثنائية اللغة في نفس الـ commit، `lint` بلا أخطاء، حجم APK ≤ 12MB، وتحديث README وCHANGELOG وROADMAP مع commit الإصدار.

| المؤشر | الآن | الهدف عند 1.0 |
|---|---|---|
| نجاح البناء الميداني | غير مقيس | ≥ 90% |
| تجهيز كامل للبناء (هاتف 6GB) | غير مقيس | ≤ 30 دقيقة |
| البداية الباردة | غير مقيس | ≤ 1.5 ثانية |
| حجم APK | 10.8MB | ≤ 12MB |
| توفير التكلفة (موجّه + ذاكرة) | — | ≥ 25% |
| الجلسات بلا أعطال crash-free | غير مقيس | ≥ 99.5% |
| تقييم المتجر | — | ≥ 4.4 |
| تحويل مدفوع | — | ≥ 2% في أول شهرين |

## 8 · المخاطر وكيف نتحاوط

| الخطر | الأثر | التخفيف |
|---|---|---|
| تفاوت الشرائح والذاكرة (3–4GB، MediaTek) | فشل بناء لدى شريحة كبيرة من المستخدمين | قالب Lite بلا اعتماديات، حد أدنى معلن للبناء الكامل، وضع صحراوي، بناء سحابي اختياري للضعيف |
| الحرارة والبطارية أثناء البناء الطويل | إسقاط البناء من النظام في منتصفه | مراقبة حرارة مع إيقاف مؤقت، استئناف تنزيلات، توقيت البناء الافتراضي على الشحن |
| سياسات Google Play للذكاء الاصطناعي | تأخير أو رفض النشر | إفصاح مبكر، فلترة مدخلات ومخرجات، خيار تعطيل أدوات الويب، مراجعة السياسات قبل التقديم |
| تضخم نطاق مطوّر واحد | تأخر الإصدارات وهشاشتها | نطاق معلن صراحة لكل إصدار مع «خارج النطاق»، قطعُ نطاقٍ يُعلن بدل كسر الجودة |
| تقلّب مزودي الذكاء الاصطناعي | انقطاع تجربة المستخدم | تعدد المزودين، نقطة نهاية متوافقة مع OpenAI مخصصة، وأدوات MCP المحلية بديل بلا سحابة |

## 9 · ما بعد 1.0 (الأفق البعيد)

- رفيق Wear: متابعة المهمة والرد السريع من الساعة.
- سوق إضافات مفتوح وAPI عام يتيح لتطبيقات أخرى تشغيل صقرًا كمحرّك.
- ذكاء محلي تجريبي (نماذج 1–3B داخل الطرفية) متى نضج الأداء على arm64، بخيار تنزيل صريح وفحص ذاكرة.
- غرف عمل تعاونية: مشاركة جلسة ومشروع عبر مستودع مشترك بين أعضاء الفريق.
- «صقر أكاديمي»: دورات ووثائق تعليمية عربية من الصفر إلى النشر.

## 10 · حوكمة الخارطة

- هذه الوثيقة مصدر الاتجاه الوحيد؛ `docs/PLAN.md` يحمل تفاصيل تنفيذ الإصدار الجاري فقط ويُفتح من جديد عند كل شحن.
- لا بند ينتقل بين الإصدارات دون مراجعة؛ ما يُقطع من النطاق يُعلن «خارج النطاق» ولا يُخفى.
- علامة ✓ تُضاف أمام كل بند شُحن في نفس commit الإصدار، كما في سجل 0.7–0.11 السابق.

## Autonomous agent track / مسار الوكيل المستقل (added 0.1.69)

Question from the owner: can Saqr do everything the Instinct agent does? Honest answer, in priority order.

**Already in Saqr:** coding loop (read, edit, diff, approve), run_command and run_tests on the phone, git and GitHub tools, MCP servers, skills and packs, memory, team mode, plan and self-fix loop, Sentinel digest, desert mode, budgets and caps, Free AI with failover, cloud computer (cloud_run, cloud_test, cloud_sync) with a one-tap owner pairing.

**What the cloud computer, live desktop, vault and background tasks unlock (build in this order):**
1. **Long runs that survive the phone (done in 0.1.73: background job plus poll, 40 min cap; push notification on done still to do).** Run a task on the cloud computer while the phone is off: start, poll, resume, push a notification on done or on a blocker. Needs: a job id in the Worker, a status route, a foreground-safe poller in the app. Limit: Daytona free credits, so each job has a hard time cap.
2. **Scheduled and background tasks (first one done in 0.1.77: quiet CI watch via AlarmManager; more watchers later).** Recurring checks (CI status, price, inbox of a repo) as local WorkManager jobs with a trigger condition and a quiet default. Phone must allow background work.
3. **Release pipeline tool.** One approved flow: commit, mirror, wait for CI, publish the APK, verify the download, report. The user taps approve once per release. Keys never leave the device or the vault.
4. **Secrets vault (phase 3, done in 0.1.78 as cloud secrets: env injection, redaction, names only to the model).** Per-project secrets stored encrypted on the phone, injected into cloud runs as environment variables, never uploaded to a repo, never shown to the model. Human approval for first use of each secret.
5. **Live desktop (phase 2). Feasibility TESTED 2026-11-28 on the free Daytona tier:** computeruse/start, screenshot (1024x768 PNG as base64), mouse/click, keyboard/type and display/info all work (sandbox deleted after). Still to build: Worker route to forward these, an agent tool, and showing screenshots to the model (needs a vision-capable provider). A cloud desktop the agent can see and drive (screenshots plus click and type), with the user able to watch and take over. Used for sites with no API. Needs the Daytona computer-use API; test that first.
6. **Browser tool.** The agent opens pages in the cloud desktop, reads them, fills forms. Sign-in only with a vault login the user added, never by guessing or by asking for passwords in chat.
7. **Accounts and API keys for free tiers.** The agent can sign up through the browser for services that need only an email or Google sign-in, store the key in the vault and report it. Stops at any card, phone code or captcha and asks the human.
8. **GitHub management.** Branches, PRs, issues, releases and CI reads through the user's own token, with approval for anything that publishes or deletes.
9. **Progress reporting.** A running status feed per task with commit ranges, test counts and the APK link.

**Stays human or impossible (by design):** paying, adding a card, raising spending limits or enabling pay-as-you-go; phone or SMS codes and device taps; captchas; signing in to someone else's account or acting as another person; anything that needs the user's identity documents; publishing to stores under the owner's account without his approval each time; device QA on real hardware (the cloud machine is Linux, not his phone); and silent actions the user did not approve. Mistral and Cerebras free API access sits behind billing, so they stay out.

**Guardrails for every item above:** approval card for the first use per chat, daily caps, a kill switch in Settings, audit log, no secrets in prompts, and an honest "I could not do this" instead of a guess.

## ADB Control Center track / مركز التحكم ADB (inside Saqr, added 0.1.71)

The owner's spec (14:24, wamid ...QTUyQzBB...) adapted to Saqr's real stack: one Gradle module, Kotlin, Compose, SettingsStore and SecureStore instead of Room, CI-only builds (no local compile, no device). Package `device/`; screens live under a new "Device control" entry.

| Phase | Scope | Status |
|---|---|---|
| 1 Core | Command engine, risk classes (safe, sensitive, dangerous), audit log, engine interface, local shell and Root engines, tests | 0.1.71 (this commit) |
| 2 Local ADB | Shizuku status, permission and read-only diagnostics page (0.1.72). Still to do: the Shizuku UserService engine that actually runs commands (`Shizuku.newProcess` is not public API on current Shizuku) | status page 0.1.72, engine next |
| 3 Root | Magisk/KernelSU detection, user-approved root session, never the default engine | planned |
| 4 Remote ADB | Wireless Debugging pairing and connect through a maintained ADB protocol library (dadb 2.0.0 is on Maven Central; pairing support must be checked first), multi-device registry, stored credentials encrypted | planned, needs a real second device to verify |
| 5 Device management | Apps (list, info, permissions), files, services, device info screens | planned |
| 6 Intelligence | Agent tool `device_run` with approval cards (0.1.75 done). Crash finder done in 0.1.76 | mostly done |
| 7 Automation | Command sequences, schedules (WorkManager), plugin API, saved command files | planned |
| 8 Release | Security tests, Android version matrix, APK | planned |

Feasibility notes: Shizuku itself is on Maven Central (dev.rikka.shizuku 13.1.5) and fits. It controls only the local phone; each remote phone needs its own ADB session. Root exists only on rooted devices. USB ADB needs USB host mode and a second device. None of the Shizuku, Root or wireless parts can be tested in CI: they compile and unit-test the logic, and the real behaviour needs a device (owner QA). The spec's module tree (core/, engines/, features/) becomes packages inside the one app module to keep CI fast; splitting into Gradle modules is possible later.

**0.1.79 cloud pairing is automatic:** the proxy now accepts the per-install Free AI token on cloud routes with server-side limits (Durable Object counters: 20 min and 3 machines per install per day, 60 machines and 100 min per day overall, 10 registrations per IP per day) and machine ownership checks. Owner pairing links still work for bigger limits.

**0.1.81 live desktop built:** Worker routes /s/:id/cu/* (start, status, screenshot, look, click, type, key; ownership-checked and charged 3 s each) plus the agent tool cloud_desktop. Vision for text-only models comes from a Worker-side Gemini description. Known limit: described coordinates are approximate.

**0.1.83 prompt queue:** PromptQueue (max 5) in AgentSession; drains after a DONE outcome only, cleared on stop/error/desert mode. Competitor gap review (codepick.dev mobile AI coding guide, 2026): the durable need is agent continuity away from the desk (approvals, push, diff review, task queue). Next: push notification on cloud/long-run completion, diff review polish, release-pipeline approval-card publish step (never uses keys), reliability pass.

**0.1.84 release publish step:** release_tag (HIGH risk, approval card, tag only, no force, existing tags never moved). Cloud-run completion notice needs no work: runs live inside the turn, so the finished notification covers it.

**0.1.85 from first device screenshot:** cloud_test errored on a lone app.js project (no test setup) and the model ran `apk add` on a Debian machine. Fixed with a syntax-check fallback and a corrected tool description (Debian, apt with sudo, Java absent).

**0.1.85 greeting bug:** "مرحبا" alone made the agent edit files. Fix: SmallTalk gate runs pure-greeting turns with zero tools, plus a conversation-first rule in the system prompt.

**0.1.88 symbol outline (Wave M.3):** truncated read_file results now carry a regex-based symbol map with line numbers (core/agent/SymbolOutline.kt, V0187OutlineTest). No parser, no dependency.

**0.1.87 full feature-first restructure (owner stream, integrated and CI-verified):** the owner restructured the whole app feature-first on the private repo: core/agent (AgentSession split into single-responsibility files), services/*, features/<f>/ui/{screens,sections,components,bars,dialogs,sheets,settings}, designsystem/, shared/, navigation/; feature-owned settings with routes; root ARCHITECTURE.md map. Includes his earlier repairs (release-signing gate, ArchivePathGuard, SecureStore hardening, ArchiveExtractionSecurityTest). Shipped with the AEA adoption docs (CONTRIBUTING.md gates, docs/DECISIONS ADR log). His intermediate ui/features reorg on the mirror is superseded by this layout. Next: reliability pass and diff review polish on the new structure.

**0.1.88 unified button family (owner stream):** designsystem/components/buttons holds SaqrButton and SaqrIconButton (variants and Small/Medium sizes on ButtonDimens/ButtonPalette tokens); every base and per-feature button wrapper was replaced and deleted. Not unified on purpose: composer mic/send, terminal extra keys, drawer rows, chips, dialog TextButtons.

**0.1.86 DigitalOman-inspired phone commands (own code):** studied digitaloman.ai (public page): fixed-rule phone commands, write into a text box, read screen, Mimic record/replay, offline on-device Llama. Built phone_do (intent-based, approval each) and screen_read (uiautomator via Shizuku). Not built: on-device model (size and no device QA), Mimic record/replay and floating bubble (need an AccessibilityService; revisit with device testing), type-into-box (device_run input text covers it).
