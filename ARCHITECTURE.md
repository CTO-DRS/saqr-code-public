# بنية صقر كود · Saqr Code Architecture

> المصدر: `app/src/main/java/com/ctodrs/saqrcode/` — وحدة Gradle واحدة (`:app`)، Kotlin + Jetpack Compose.
> اسم كل package يطابق مسار مجلده دائمًا.

## الشجرة

```text
com.ctodrs.saqrcode
├── MainActivity · SaqrApp · OAuthCallbackActivity · PairActivity   ← هوية التطبيق (مذكورة في الـManifest؛ لا تُنقل)
├── navigation/        Routes (أسماء الوجهات) + SaqrNavHost (التنقّل بين الشاشات)
├── core/
│   └── agent/         محرّك الوكيل: AgentSession، الأدوات، السياسات، الفريق، الموجّه، الذاكرة (memory/)، المهارات (skills/)
├── data/              التخزين والمستودعات: SettingsStore، SecureStore، المشاريع، الحسابات، القوالب، المزامنة، النسخ الاحتياطي
├── services/          التكاملات الخارجية وعملاء الـAPI
│   ├── ai/            LlmClient، Providers، Sse، FreeAi
│   ├── mcp/           McpClient، McpOAuth، McpStdio
│   ├── web/           WebTools (بحث وجلب الويب)
│   ├── git/           GitService (JGit)، GitHub/Forge API، PR، حل التعارضات، CloudBuild
│   ├── cloud/         الأجهزة السحابية ومزوّدوها
│   ├── device/        التحكم بالجهاز (Shizuku، النوايا، logcat)
│   ├── ondevice/      البناء على الجهاز: SDK، التوقيع، التحقق من APK
│   ├── terminal/      بيئة Linux (proot) والطرفية واستخراج الأرشيف
│   ├── billing/       الخطط والصلاحيات وPlay Billing
│   ├── payments/      Moyasar وترميز التراخيص
│   └── ci/            مراقبة CI
├── service/           مكوّنات Android المسجّلة في الـManifest (Service، Tile، Widget، Receivers، الإشعارات)
├── designsystem/
│   ├── theme/         Color، Type، Dimens (Sp/Radius/Motion)، Theme، حزم الثيمات، اللمس
│   ├── icons/         Lucide، أيقونات العلامات وأنواع الملفات
│   ├── components/    مكوّنات أساسية قابلة لإعادة الاستخدام (SaqrCard، الحقول، القوائم…)
│   │   └── buttons/   عائلة الأزرار الوحيدة: SaqrButton و SaqrIconButton
│   └── layout/        ContentWidth / Capped
├── shared/
│   ├── components/    عناصر مشتركة خاصة بالتطبيق (CommandPalette، ErrorText)
│   └── util/          أدوات نقية (QrCode)
└── features/<feature>/
    ├── ui/screens/    شاشة واحدة لكل ملف (رقيقة: تجمع الأقسام فقط)
    ├── ui/sections/   أقسام الشاشة (أجزاء كبيرة منها)
    ├── ui/components/ مكوّنات الميزة: بطاقات، صفوف، أزرار خاصة بها
    ├── ui/bars/       أشرطة الميزة: علوية/سفلية، أدوات، تبويبات، بحث، إدخال
    ├── ui/dialogs/    الحوارات
    ├── ui/sheets/     الأوراق السفلية
    ├── ui/settings/   إعدادات الميزة: screens/ + sections/ (+ حالة الربط بالتخزين)
    ├── presentation/  حالة الواجهة وحاملات الحالة (UiState، SettingsUi، Controller)
    ├── domain/        منطق نقي قابل للاختبار
    └── data/          وصول خاص بالميزة إلى المنصة/البيانات
```

الميزات: `accounts`، `billing` (Paywall)، `build`، `chat`، `coach`، `developer`، `editor`، `git`، `home`، `ide`، `onboarding`، `settings`، `terminal`.

## محرّك الوكيل `core/agent`

`AgentSession` واجهة رقيقة: تملك الحالة (عناصر المحادثة، السجل، عدّادات التشغيل، النطاق `scope`) وتعرض الـAPI العامة (send، stop، الجلسات، الموافقات، ask_user). السلوك موزّع على ملفات بمسؤولية واحدة، كلها دوال امتداد `internal` على `AgentSession` في نفس الحزمة:

| الملف | المسؤولية |
|---|---|
| `AgentSessionTurns` | دورة الدور: بدء/إنهاء التشغيل، إعادة الإرسال، إشعار وضع الصحراء |
| `AgentSessionLoop` | حلقة الوكيل المنفرد + بوابة الاكتمال |
| `AgentSessionModelCalls` | عميل النموذج وخطوة البث مع إعادة المحاولة والتحويل |
| `AgentSessionRouting` | Falcon Router والموجّه الذكي ونماذج الأدوار |
| `AgentSessionContext` | إعادة بناء السجل، القص، الضغط |
| `AgentSessionToolDispatch` / `AgentSessionToolExecution` | توزيع الأدوات (دفعات الملفات، التوازي، الصفوف) / تنفيذها |
| `AgentSessionDeviceTools` / `AgentSessionGitTools` | السحابة والجهاز / git push·commit·tag بموافقة |
| `AgentSessionPlanning` / `AgentSessionReview` | المخطِّط ووضع الخطة أولًا / المراجِع وفحوصه |
| `AgentSessionTeam` / `AgentSessionTeamRoles` | تنسيق وضع الرئيس / حلقات العامل والقارئ والحكم |
| `AgentSessionMemory` / `AgentSessionSkills` | الذاكرة والملخص والدروس / المهارات المثبّتة |
| `AgentSessionRunState` / `AgentSessionBudgets` | سجل المهمة والإحصاءات والتدقيق والاستهلاك / الميزانيات وسقف الإنفاق |
| `AgentSessionUserWaits` / `AgentSessionPersistence` | انتظار المستخدم / حفظ واستعادة الجلسة |
| `McpConnections` | متعاون حقيقي: اتصالات MCP (HTTP + stdio) وأدواتها لكل دور |
| `ChatItem` · `ChatTypes` · `SystemPrompt` | نماذج المحادثة، FileChange/PlanItem/Rewind، موجّه النظام |

قاعدة: حالة جديدة تُضاف في `AgentSession` (`internal`)، وسلوك جديد في ملف المسؤولية المناسب — لا تُعِد تضخيم الصنف.

## طبقة الواجهة: كل شيء في مكانه

- **الشاشة رقيقة:** `ui/screens/<Name>Screen.kt` يربط الحالة ويجمع الأقسام؛ ما يكبر يُنقل إلى `ui/sections/`. مثال: `IdeScreen` = إطار + درج + أجزاء، وأقسامه `IdeAgentPane` و`IdeVoice` و`IdeOverlays` فوق حامل الحالة `IdeUiState`.
- **ما يستخدمه قسمان أو أكثر يخرج من الميزة:** مكوّنات عامة إلى `designsystem/components` (الأزرار `SaqrButton`/`SaqrIconButton`، `SaqrCard`، `ListRow`، `Group`، `SaqrSheet`، هيكل صفحات الإعدادات `SettingsPage`/`SettingsLinkGroup`)، وعناصر التطبيق المشتركة إلى `shared/components` (`PaywallDialog`، `BatteryDialog`، `CommandPalette`).
- **الإعدادات موزّعة على أصحابها:** كل ميزة تملك شاشات إعداداتها في `features/<x>/ui/settings/` ومسارها `settings:<key>` (المفاتيح في `shared/settings/SettingsKeys`):
  - `chat`: `ai` (لوحة الذكاء والوكيل) ← `ai/models` النماذج والاستخدام، `ai/agent` سلوك الوكيل، `ai/tools` MCP والمهارات، `ai/voice` الصوت، `ai/cloud` السحابة والجهاز.
  - `editor` المحرر، `build` البناء على الجهاز، `git` حساب GitHub ومزامنة المستودع، `billing` الاشتراك.
  - `settings` (على مستوى التطبيق فقط): `appearance` المظهر واللغة، `about` الدليل وحول والمطوّر.
- **الوصول من الميزة نفسها:** زر الإعدادات في شريط IDE العلوي يفتح إعدادات الجزء الحالي (`paneSettingsKey`)، و«الحاسوب السحابي» في الدرج يفتح `ai/cloud`، و«إدارة المزودين» في المحادثة يفتح `ai/models`. شاشة الإعدادات العامة قصيرة: بحث + المظهر + اختصارات لإعدادات كل ميزة + المساعدة/حول.
- **التنقل:** `SaqrNavHost` يحفظ مكدّس رجوع لصفحات `settings:*` (Back يعود إلى حيث فُتحت، وحالة IDE محفوظة في `Workspace`). مفاتيح التفضيلات لم تتغير.

## قواعد الطبقات

1. **الاتجاه:** `features → core / services / data / designsystem / shared`. لا يستورد `core` أو `services` أو `data` أو `designsystem` أو `shared` شيئًا من `features`. الاستثناء الوحيد: طبقة غلاف التطبيق (`MainActivity`، `navigation/`، `service/`) تجمع الميزات، فمثلًا `service/AgentService` يستخدم `features/ide/presentation/Workspace`.
2. **الواجهة رقيقة:** ملفات `ui/` تعرض الحالة وتستدعي الإجراءات فقط؛ القرار في `presentation/` أو `domain/` أو `core/`.
3. **الميزات لا تعرف تفاصيل بعضها:** التواصل عبر `navigation/` أو عبر واجهات/نماذج عامة صغيرة (مثل `Workspace` و`Pane` في `features/ide/presentation`).
4. **نظام التصميم أولًا:** الألوان والخطوط والمسافات من `designsystem/theme` (`Saqr.colors`، `Saqr.type`، `Sp`، `Radius`) — لا قيم سحرية جديدة.
   - **الأزرار عائلة واحدة** في `designsystem/components/buttons`: `SaqrButton(text, onClick, …, variant, size)` بمتغيّرات `ButtonVariant` = `Primary` (تدرّج ذهبي) · `Secondary` (سطح مرفوع بحدّ) · `Text` (بلا حاوية) · `Sheet`/`SheetPrimary` (لوحة المطوّر الثابتة)، و`SaqrIconButton(icon, contentDescription, onClick, …)` بمتغيّرات `IconButtonVariant` = `Glass` · `Ghost` · `Bar` · `Header` · `Tool`؛ والحجم `ButtonSize.Small|Medium`. القياسات من `ButtonDimens` والألوان الثابتة من `ButtonPalette`. لا أغلفة أزرار داخل الميزات — أضف متغيّرًا هنا بدلًا من ذلك.
5. **حقن الاعتماديات:** `SaqrApp` هو حاوية DI يدوية خفيفة (`settings`، `secure`، `projects`، `linux`، `builds`). لا Hilt.
6. **ثوابت لا تتغير:** `applicationId`/`namespace` = `com.ctodrs.saqrcode`، أسماء مكوّنات الـManifest، مفاتيح التفضيلات، أسماء الملفات المحفوظة، وقيم `Routes` (محفوظة عبر `rememberSaveable`).
7. **منطق نقي أولًا، العربية أولًا، والأفعال الخطرة تحتاج موافقة** — كما في الإصدارات السابقة.

## إضافة ميزة جديدة

1. أنشئ `features/<name>/` بالمجلدات التي تحتاجها فقط (`ui/screens` غالبًا + `presentation`).
2. ضع الشاشة في `ui/screens/<Name>Screen.kt` وحالتها في `presentation/<Name>UiState.kt`.
3. المنطق القابل للاختبار في `domain/`، والتكامل الخارجي الجديد في `services/<area>/`.
4. أضف وجهة في `navigation/Routes.kt` وفرعًا في `SaqrNavHost`.
5. النصوص في `res/values/strings.xml` و`res/values-ar/strings.xml`.
6. اختبار JVM في `app/src/test/java/com/ctodrs/saqrcode/` (يُفضّل مطابقة مسار الـpackage).

## الاختبارات والتحقق

`./gradlew testDebugUnitTest lintDebug assembleDebug` — نفس ما يشغّله `.github/workflows/ci.yml`.
اختبارات الإصدارات (`V0xx…Test`) تبقى في الحزمة الجذرية لأنها تغطي عدة طبقات؛ الاختبارات أحادية الهدف موضوعة بجوار حزمتها (مثل `services/git/GitTest`).

---

## English summary

- **Single Gradle module**, feature-first packages; every package matches its folder.
- `core/agent` = the agent engine (domain core). `AgentSession` is a thin facade that owns state + public API; behaviour lives in single-responsibility `AgentSession*.kt` files (internal extensions: Turns, Loop, ModelCalls, Routing, Context, ToolDispatch, ToolExecution, DeviceTools, GitTools, Planning, Review, Team, TeamRoles, Memory, Skills, RunState, Budgets, UserWaits, Persistence) plus the `McpConnections` collaborator; `ChatItem`, `ChatTypes`, `SystemPrompt` hold the chat model and prompt. `services/*` = external integrations and API clients. `data/` = persistence and repositories. `service/` = Android manifest components (names frozen).
- `designsystem/` = theme tokens (Color, Type, Dimens), icons and base components. Buttons are one family in `designsystem/components/buttons`: `SaqrButton` (`ButtonVariant` Primary · Secondary · Text · Sheet · SheetPrimary) and `SaqrIconButton` (`IconButtonVariant` Glass · Ghost · Bar · Header · Tool), each with `ButtonSize` Small | Medium, sized by `ButtonDimens` and coloured from `Saqr.colors` / `ButtonPalette`; features never define their own button wrappers. `shared/` = app-specific shared UI and pure utilities.
- `features/<f>/{ui/screens, ui/sections, ui/components, ui/bars, ui/dialogs, ui/sheets, ui/settings, presentation, domain, data}`; one thin screen per file, big parts in `ui/sections`. Anything used by 2+ features lives in `designsystem/components` (generic) or `shared/components` (app-specific).
- **Settings live with their feature:** each feature owns `ui/settings/{screens,sections}` reached by route `settings:<key>` (`shared/settings/SettingsKeys`): chat → `ai`, `ai/models|agent|tools|voice|cloud`; `editor`, `build`, `git`, `billing`; the global Settings screen keeps only app-wide items (`appearance`, `about`) plus shortcuts. The IDE top bar's settings button opens the current pane's settings. Preference keys are unchanged.
- `navigation/` owns routing (`Routes`, `SaqrNavHost`); route strings are persisted and must not change.
- Dependency rule: features may use core/services/data/designsystem/shared; never the reverse. Only the app shell (MainActivity, navigation/, service/) composes features (e.g. service/AgentService uses features/ide/presentation/Workspace). DI is manual via `SaqrApp`.
- **Add a feature:** create `features/<name>/`, screen in `ui/screens`, state in `presentation`, pure logic in `domain`, a route in `navigation/Routes.kt` + a branch in `SaqrNavHost`, bilingual strings, and a JVM test.

---

## العملية · Process

قواعد العمل اليومية في [CONTRIBUTING.md](CONTRIBUTING.md) وسجل القرارات المعمارية في [docs/DECISIONS/](docs/DECISIONS/).
Day-to-day working gates live in [CONTRIBUTING.md](CONTRIBUTING.md); impactful decisions are logged in [docs/DECISIONS/](docs/DECISIONS/).
