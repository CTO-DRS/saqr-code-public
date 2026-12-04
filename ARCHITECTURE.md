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
│   └── settings/      مجموعات الإعدادات حسب الميزة (AgentPrefs، GitPrefs، EditorPrefs، McpPrefs…): واجهة لكل ميزة، ينفّذها SettingsStore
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
│   ├── components/    كل مكوّن تستخدمه ميزتان أو أكثر، ملف لكل مسؤولية: SaqrCard، Inputs، ListRows، Chips،
│   │                  StatusIndicators، Modifiers، FalconMark، SaqrSheet، SettingsBlocks، PaywallDialog، BatteryDialog، ErrorText
│   │   └── buttons/   عائلة الأزرار الوحيدة: SaqrButton و SaqrIconButton
│   └── layout/        ContentWidth / Capped
├── shared/
│   ├── settings/      SettingsKeys — عقد مفاتيح صفحات الإعدادات بين الميزات والتنقّل
│   └── util/          أدوات بلا واجهة (toast)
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
| `AgentSessionGuards` | آداب المساعد (0.2.12): أدوات السؤال للقراءة فقط، اقرأ قبل التعديل، لغة البطاقات، مكابح التصعيد (المنطق النقي في `routing/TurnIntent` و`EditGuard` و`RunBrake` و`UserLanguage`) |
| `McpConnections` | متعاون حقيقي: اتصالات MCP (HTTP + stdio) وأدواتها لكل دور |
| `ChatItem` · `ChatTypes` · `SystemPrompt` | نماذج المحادثة، FileChange/PlanItem/Rewind، موجّه النظام |

قاعدة: حالة جديدة تُضاف في `AgentSession` (`internal`)، وسلوك جديد في ملف المسؤولية المناسب — لا تُعِد تضخيم الصنف.

## كمبيوتر صقر: النافذة الحية · Cloud computer window (`features/home` + `core/agent/cloud`)

| الملف | المسؤولية |
|---|---|
| `core/agent/cloud/CloudHub` · `CloudControl` | الآلة المشتركة وقفل القيادة (مستخدم أو وكيل)، `View` الحية (الأمر، النقرة `Mark`، `needsYou`) |
| `core/agent/cloud/CloudWindow` | منطق نقي: لمسة → بكسل سطح المكتب وعكسه، إيقاع الصور، شريط الزمن، التمرير بالأسهم |
| `core/agent/cloud/CloudExtras` | منطق نقي: عين الصقر، الصوت، «صقر يحتاجك»، المرسى، الحافظة، أرقام اللوحة |
| `core/agent/cloud/CloudPopup` (0.2.13) | منطق نقي: هندسة النافذة المنبثقة (التقييد، السحب، تغيير الحجم 4:3، الالتصاق بالحواف والزوايا)، حفظ المكان، الفقاعة، قاعدة الفتح التلقائي |
| `core/agent/cloud/CloudInput` (0.2.13) | منطق نقي: لمس/لوحة لمس، مؤشر نسبي، إيماءات الإصبعين، حدود السحب، المفاتيح المثبّتة، الاختصارات، لوحة مفاتيح وفأرة موصولتان |
| `core/agent/cloud/CloudVitals` (0.2.13) | منطق نقي: جودة الاتصال، إعدادات سرعة التحديث، حارس الدقائق (80%)، حارس الخمول، تسمية خطوة صقر وأثر نقراته |
| `core/agent/cloud/CloudScreen` (0.2.14) | منطق نقي: إعدادات جودة الصورة (JPEG/WebP، الجودة، المقاس، حد البايتات) ومقاسات سطح المكتب (الآلة، الجوال بالعرض/بالطول، تلقائي) داخل أقصى مقاس للآلة |
| `core/agent/cloud/CloudPointer` (0.2.14) | منطق نقي: عمليات المؤشر الحقيقي (تحريك، ضغط/إفلات، عجلة) وترميزها، دمج التحريكات، حالة السحب، تحويل العجلة والإصبعين إلى دورات |
| `core/agent/cloud/CloudTransfer` (0.2.14) | منطق نقي: تقسيم الملفات، التقدم والسرعة والوقت المتبقي، أسماء ومسارات آمنة داخل مجلد المنزل |
| `core/agent/cloud/CloudReplay` (0.2.14) | تخزين إعادة الجلسة في الجوال (صور + تسميات لكل جلسة) بحد حجم وحد صور ومسح |
| `services/cloud/MachineAgent` (0.2.14) | مساعد الآلة (بايثون: Pillow + XTest + xrandr) يُثبَّت عبر مسار التنفيذ؛ الصور والمؤشر والمقاس والملفات والإيقاف والقدرات |
| `services/cloud/CloudFiles` (0.2.14) | نقل الملفات بين الجوال والآلة: رفع بقطع عبر مسار الضغط الموجود، تنزيل بشرائح متوازية، تحقق SHA-256 |
| `features/home/ui/screens/CloudFilesUi` · `CloudReplayUi` (0.2.14) | ورقة «ملفات الآلة» (تصفح، رفع، تنزيل، تقدم) وورقة «إعادة الجلسة» (قائمة الجلسات، شريط زمني، حد التخزين) |
| `features/home/ui/screens/CloudWindowUi` | `WindowFeed`/`LiveWindows` (صورة واحدة لكل آلة، الإيقاع، الخمول، الاستهلاك)، البطاقة، الترويسة وقائمة ⋮، ملء الشاشة الغامر، الإضافات |
| `features/home/ui/screens/CloudDesktopView` (0.2.13) | الصورة الحية وكل الإيماءات ولوحة المفاتيح/الفأرة الموصولة والطبقات (الأثر، التسمية، المؤشر، الخمول، الحالة الفارغة) |
| `features/home/ui/screens/CloudPopupUi` (0.2.13) | النافذة المنبثقة وشريطها والفقاعة والفتح التلقائي وعرض صورة داخل صورة |
| `features/home/ui/components/CloudKeyboard` · `CloudVitalsChips` (0.2.13) | لوحة المفاتيح (مثبّتة + اختصارات + سطر كتابة) وورقتها السفلية؛ شريحة الاتصال وشريحة الدقائق المتبقية |

السطح الذي يستضيف الحوارات وورقة المفاتيح واحد فقط (`hostOf`: ملء الشاشة ← المنبثقة ← البطاقة). حالة النافذة في `AppNav` (`windowFloat`، `windowMode`، `windowFull`، `windowDismissed`، `pip`)، ومفاتيح الإعدادات الجديدة في `CloudDevicePrefs` (`cloud_window_*`). `MainActivity` يدخل وضع صورة داخل صورة عند المغادرة إذا كانت النافذة ظاهرة.

## طبقة الواجهة: كل شيء في مكانه

- **الشاشة رقيقة:** `ui/screens/<Name>Screen.kt` يربط الحالة ويجمع الأقسام؛ ما يكبر يُنقل إلى `ui/sections/`. مثال: `IdeScreen` = إطار + درج + أجزاء، وأقسامه `IdeAgentPane` و`IdeVoice` و`IdeOverlays` فوق حامل الحالة `IdeUiState`.
- **ما تستخدمه ميزتان أو أكثر يخرج إلى `designsystem/components`** (الأزرار، `SaqrCard`، `ListRow`، `Group`، `SaqrSheet`، `SettingsPage`/`SettingsLinkGroup`، `PaywallDialog`، `BatteryDialog`، `errorLine`). ما تستخدمه ميزة واحدة يبقى داخلها (مثل لوحة الأوامر في `ide`، وQR في `developer`).
- **ملف لكل مسؤولية:** الملفات الكبيرة قُسّمت (`SettingsStore` ← 16 واجهة في `data/settings/` بنفس الـAPI ونفس مفاتيح التخزين؛ `Composer` ← `Composer`/`ComposerButtons`/`ListeningBar`/`SlashPopup`؛ مثلًا `ChatRows` ← `ChatRow`/`ToolRows`/`ApprovalCard`/`NoticeCard`/`ReviewCard`؛ `SkillsSettings` ← `SkillsUi`/`SkillsSection`/`SkillsSheet`/`SkillDetails`/`SkillInstallDialogs`/`NewSkillDialog`؛ `GitDialogs` ← `PromptDialogs`/`PullRequestDialogs`/`DiffViewerDialog`/`ConflictDialog`).

### الإعدادات السياقية · Contextual settings

كل ميزة تملك إعداداتها في `features/<x>/ui/settings/{screens,sections}` وتفتحها من شريطها. المسار `settings:<key>` والمفاتيح في `shared/settings/SettingsKeys` (قيمها محفوظة في المسارات — لا تُغيَّر):

| المفتاح | الشاشة | المالك | يُفتح من |
|---|---|---|---|
| `ai` ← `ai/models` · `ai/agent` · `ai/tools` · `ai/voice` · `ai/cloud` | لوحة الذكاء وصفحاتها الفرعية | `chat` | ⚙ شريط الوكيل، «إدارة المزودين»، الدرج (السحابة) |
| `editor` | المحرر | `editor` | ⚙ شريط الملفات |
| `terminal` | الطرفية | `terminal` | ⚙ شريط الطرفية |
| `git` | GitHub والمزامنة | `git` | ⚙ شريط Git |
| `build` | البناء على الجهاز | `build` | ⚙ شريط البناء |
| `billing` | الاشتراك والتراخيص | `billing` | صفحة الخطط |
| `appearance` · `language` · `privacy` · `about` | المظهر · اللغة · الخصوصية · حول | `settings` | الإعدادات العامة فقط |

- **الإعدادات العامة قصيرة:** بحث + «التطبيق» (المظهر، اللغة، الخصوصية) + «الميزات» (اختصار لكل صفحة ميزة + الحسابات) + «المساعدة» (المدرّب، حول). لا صفحة تجمع الأقسام.
- **لوحة الأوامر** تفتح صفحة الميزة مباشرة (`PaletteItem.key` = مفتاح `SettingsKeys`).
- **الاختبار:** `V0169SettingsHubTest` يتأكد أن كل قسم قديم له مالك واحد، وأن كل مفتاح قابل للوصول، وأن كل جزء في IDE يفتح إعداداته.
- **التنقل:** `SaqrNavHost` يحفظ مكدّس رجوع لصفحات `settings:*`؛ Back يعود إلى حيث فُتحت. مفاتيح التفضيلات لم تتغير.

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
- `core/agent` = the agent engine (domain core). `AgentSession` is a thin facade that owns state + public API; behaviour lives in single-responsibility `AgentSession*.kt` files (internal extensions: Turns, Loop, ModelCalls, Routing, Context, ToolDispatch, ToolExecution, DeviceTools, GitTools, Planning, Review, Team, TeamRoles, Memory, Skills, RunState, Budgets, UserWaits, Persistence, Guards) plus the `McpConnections` collaborator; `ChatItem`, `ChatTypes`, `SystemPrompt` hold the chat model and prompt. `services/*` = external integrations and API clients. `data/` = persistence and repositories. `service/` = Android manifest components (names frozen).
- `designsystem/` = theme tokens (Color, Type, Dimens), icons and base components. Buttons are one family in `designsystem/components/buttons`: `SaqrButton` (`ButtonVariant` Primary · Secondary · Text · Sheet · SheetPrimary) and `SaqrIconButton` (`IconButtonVariant` Glass · Ghost · Bar · Header · Tool), each with `ButtonSize` Small | Medium, sized by `ButtonDimens` and coloured from `Saqr.colors` / `ButtonPalette`; features never define their own button wrappers. `shared/` = app-specific shared UI and pure utilities.
- `features/<f>/{ui/screens, ui/sections, ui/components, ui/bars, ui/dialogs, ui/sheets, ui/settings, presentation, domain, data}`; one thin screen per file, big parts in `ui/sections`. Anything used by 2+ features lives in `designsystem/components`; `shared/` keeps only `SettingsKeys` and `toast`. Each feature owns its settings (`settings:<key>`, opened from its own bar); global Settings = appearance, language, privacy, about + shortcuts.
- **Settings live with their feature:** each feature owns `ui/settings/{screens,sections}` reached by route `settings:<key>` (`shared/settings/SettingsKeys`): chat → `ai`, `ai/models|agent|tools|voice|cloud`; `editor`, `build`, `git`, `billing`; the global Settings screen keeps only app-wide items (`appearance`, `about`) plus shortcuts. The IDE top bar's settings button opens the current pane's settings. Preference keys are unchanged.
- **Cloud computer window:** pure logic in `core/agent/cloud` (`CloudWindow`, `CloudExtras`, since 0.2.13 `CloudPopup` geometry/auto-open, `CloudInput` touch/trackpad/keys, `CloudVitals` link/presets/guards/caption, and since 0.2.14 `CloudScreen` quality/resolution, `CloudPointer` real pointer, `CloudTransfer` transfer maths, `CloudReplay` replay storage); the machine side is `services/cloud/MachineAgent` (a helper installed on each machine through the exec route) and `CloudFiles`, reached through `CloudWorkspace.onMachine` and `CloudHub` (`frameAs`, `caps`, `userPointer`, `userResolution`, `ping`, `pause`, `files`); UI in `features/home/ui/screens` (`CloudWindowUi` feed+card+full screen, `CloudDesktopView` picture+gestures+overlays, `CloudPopupUi` popup+bubble+auto-open+PiP, `CloudFilesUi` files sheet, `CloudReplayUi` replay sheet) and `features/home/ui/components` (`CloudKeyboard`, `CloudVitalsChips`).
- `navigation/` owns routing (`Routes`, `SaqrNavHost`); route strings are persisted and must not change.
- Dependency rule: features may use core/services/data/designsystem/shared; never the reverse. Only the app shell (MainActivity, navigation/, service/) composes features (e.g. service/AgentService uses features/ide/presentation/Workspace). DI is manual via `SaqrApp`.
- **Add a feature:** create `features/<name>/`, screen in `ui/screens`, state in `presentation`, pure logic in `domain`, a route in `navigation/Routes.kt` + a branch in `SaqrNavHost`, bilingual strings, and a JVM test.

---

## العملية · Process

قواعد العمل اليومية في [CONTRIBUTING.md](CONTRIBUTING.md) وسجل القرارات المعمارية في [docs/DECISIONS/](docs/DECISIONS/).
Day-to-day working gates live in [CONTRIBUTING.md](CONTRIBUTING.md); impactful decisions are logged in [docs/DECISIONS/](docs/DECISIONS/).
