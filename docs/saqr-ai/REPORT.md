# SAQR AI — تقرير التنفيذ

المرجع: [`SPEC.md`](SPEC.md) (الأمر الهندسي، 2026-12-02). الخطة المرحلية في القسم 11 من الأمر، وملاحظات التصميم في [`DESIGN-NOTES.md`](DESIGN-NOTES.md).
آخر تحديث: 2026-12-02 · الإصدار الحالي: **0.2.2 (versionCode 141)**.

| المرحلة | الحالة | الإصدار | المرشّح (CI) | الخاص | العام | الإصدار على GitHub |
|---|---|---|---|---|---|---|
| 1 — الرؤية والمتابعة | ✅ منجزة | 0.1.99 / 138 | `5e5d1e4` | `342f681` | `db585da` | `v0.1.99-debug` |
| 2 — التوجيه الذكي | ✅ منجزة | 0.2.0 / 139 | `c080e44` (run 46820245498) | `93bab52` | `a1f3e72` | `v0.2.0-debug` |
| 3 — الدمج والتفويض | ✅ منجزة | 0.2.1 / 140 | `64edcee` (run 46824684837) | `118420b` | `647ee4c` | `v0.2.1-debug` |
| 4 — DESIGNER و ANALYST | ✅ منجزة | 0.2.2 / 141 | `404b0e9` (run 46827623033) | `7d270cf` | `bebec60` | `v0.2.2-debug` |
| 5 — CloudHub وملكية التحكم | ✅ منجزة | 0.2.3 / 142 | `e72a247` (run 46872000419) | `7b684d2` | `c6163f0` | `v0.2.3-debug` |
| 6 — ذاكرة الأدوار والسجل الكامل | ✅ منجزة | 0.2.6 / 145 | `2500523` (run 47015284641) | انظر السجل | انظر السجل | `v0.2.6-debug` |

قواعد مطبّقة في كل مرحلة: لا مكتبات جديدة، لا LangGraph، لا إعادة كتابة ولا حذف، مفاتيح التخزين وصيغ البيانات القديمة كما هي، versionCode يرتفع فقط، كل تغيير Kotlin يمرّ بفرع مرشّح ثم CI أخضر ثم الدمج في الفرعين الرئيسيين (ADR-0002). لا يوجد بناء Android محلي؛ CI هو البوابة. **لم يُجرَ أي اختبار على الهاتف لهذه المراحل حتى الآن.**

---

## مطابقة الخطة مع الكود قبل البدء

موجود فعلاً واستُخدم كما هو: `Chief` و`ChiefRunner` و`TaskGraph` و`TeamCollab` و`AgentRoles` (12 دوراً) و`AgentRuntime` و`AgentRuns`/`RunInfo` و`TaskState` و`MemoryBank` و`ContextCompactor` و`CloudWorkspace` و`SafetyPolicy` و`CommandPolicy` و`OwnerGuard` و`DesertMode`، وجلسة `.saqr-chat` (صقر شات) وأداة `app_control` بإجرائها `handoff`.
غير موجود (بُني جديداً): طبقة الأحداث، حالات الوكلاء العشر، `CapabilityRouter`، `Delegation`، `TaskLedger`، دورا المصمّم والمحلّل، `RoleScope`. لا يوجد LangGraph في المشروع.

---

## المرحلة 1 — الرؤية والمتابعة (0.1.99)

**جديد:** `core/agent/orchestra/`
- `AgentState`: الحالات العشر (Idle, Thinking, Planning, Working, WaitingApproval, WaitingAgent, Paused, Completed, Failed, Recovering) واشتقاقها من نشاط التشغيل وانتظاره.
- `SaqrEvent` + `SaqrEventLog`: TaskStarted, AgentAssigned, StepUpdated, PlanUpdated, ApprovalRequired, CloudStateChanged, TaskCompleted, TaskFailed, TaskPaused, TaskResumed — كلها تحمل معرّف المهمة ومعرّف التفويض.
- `AgentBoard`: مختزِل نقي يحوّل الأحداث إلى لوحة حالة للواجهة.

**معدّل:** `RunInfo` (taskId, agent, stepTitle, delegationId, progress, recovering + state/key؛ كلها بقيم افتراضية)، `RunHooks.onTask/onAgent/onGraph`، `RunEffect.Emit` → `AgentRuntime.events/board`، بطاقة `AgentStatusCard` داخل المحادثة (الوكيل، الحالة، الخطوة، التقدم، مخطط الخطوات).
**السلوك:** لم يتغير التنفيذ؛ الطبقة تقرأ فقط.
**الاختبارات:** `SaqrAiPhase1Test`، `ScreenshotTestAgentStatus`. CI أخضر.
**قيد معروف:** RunInfo واحد لكل مشروع، فمع الأدوار المتوازية تُنسب StepUpdated لآخر دور (PlanUpdated يصحّح الحالة لكل دور).

## المرحلة 2 — التوجيه الذكي (0.2.0)

**معدّل:** `core/agent/Chief.kt` — `Intent` اكتسب `modelChoice` وخمس نوايا جديدة: CHAT, APP_CONTROL, CLOUD, DESIGN, ANALYSIS (`modelChoice = false`؛ المصنّف القديم والنموذج الرخيص لم يتغيرا). `Chief.select` يعيّن لها الفرق (DESIGN → المطوّر + المراجع، ANALYSIS → الباحث، مؤقتاً حتى المرحلة 4).
**جديد:** `core/agent/routing/CapabilityRouter.kt` (Kotlin خالص): `Route` = النية، القدرة، مكان التنفيذ (الأم/المشروع/السحابة)، المشروع، الأدوار، الموافقة (APP_CARD, COST, DESTRUCTIVE)، سؤال توضيح واحد عند الغموض (ANSWER_OR_CHANGE, EXPLAIN_OR_FIX, WHICH_PROJECT, NO_SIGNAL) مع `answer()` → `Pick`.
**الاختبارات:** `SaqrAiPhase2Test` (17 حالة عربية وإنجليزية تشمل الغموض). CI أخضر.
**ملاحظة لم تُعدَّل:** الجذر «طبق» في `Chief.classify` يطابق «التطبيق»، فيُعامَل «لماذا يتعطل التطبيق؟» كإصلاح بدل سؤال «أشرح أم أصلح؟». الإصلاح سطر واحد ينتظر إذن المالك.

## المرحلة 3 — الدمج والتفويض (0.2.1)

**جديد:** `core/agent/delegation/`
- `Delegation.kt`: معرّف فريد، الجلسة الأم والمشروع، الهدف والمتطلبات والقيود، النية والأدوار، الحالة (QUEUED, RUNNING, WAITING_APPROVAL, PAUSED, INTERRUPTED, COMPLETED, FAILED, CANCELLED)، الوكيل/الخطوة/التقدم، سجل الموافقات، النتيجة والخطأ، المحاولات و`epoch`. `DelegationMachine` يرفض أي انتقال غير مسموح.
- `TaskLedger.kt`: سجل دائم `files/agent/ledger.json` (مُرقَّم الإصدار، كتابة ذرّية عبر ملف مؤقت ثم إعادة تسمية، ملف تالف يُحفظ جانباً ولا يُسقط التطبيق). منع التكرار بمفتاح (المشروع + الهدف المطبَّع: حالة الأحرف، المسافات، التشكيل، أشكال الألف). الاستعادة بعد إعادة التشغيل: كل تفويض حيّ يصبح INTERRUPTED ولا يُستأنف إلا بطلب. تقليم إلى 200 مدخل دون حذف أي مهمة غير منتهية.
- `Delegator.kt`: يبدأ جلسة المشروع بموجز مركّز (لا سجل المحادثة الأم)، ويربط ذلك الدور فقط بالتفويض، ويعكس الانتظار والتقدم والنتيجة. تفويض واحد لكل مشروع في وقت واحد والباقي في طابور بالترتيب. إيقاف، استئناف، إعادة محاولة، إلغاء. التقارير من محاولة قديمة (epoch) تُتجاهل، ودور بدأه المستخدم نفسه لا يُحسب تفويضاً.
- `DelegationView.kt`: ما تعرضه البطاقات وما تتيحه حسب الحالة.
- `routing/RouteHint.kt`: قرار الموجّه كسطر للنموذج في المحادثة الأم (فوّض، أو اسأل أي مشروع، أو أكّد العمل المدمّر).
- `service/DelegationPort.kt`: الطرف الحقيقي = جلسة المشروع نفسها (`Workspace.get(project).agent`) في الخلفية دون فتح شاشتها؛ موافقاتها وفريقها وTaskState ومحادثتها هي العادية وتبقى متاحة من المشاريع.
- `features/chat/ui/components/DelegationCards.kt`: بطاقات التفويض في محادثة SAQR AI.

**معدّل:**
- `app_control handoff` صار تفويضاً دائماً في الخلفية بدل القفز إلى شاشة المشروع (يبقى المسار القديم احتياطياً).
- مخطط الأداة: `handoff` و`improve_app` لم يكونا في قائمة الإجراءات (خلل سابق) وأُضيفا مع `project, request, requirements[], constraints[]`.
- `AgentRuntime`: `delegator` و`delegations`، وربط `delegationId` بالتشغيل ليصل إلى الأحداث، و`parentNote` (تلميح الموجّه + التفويضات المنتهية تُبلَّغ مرة واحدة حتى بعد إعادة التشغيل).
- `AgentRuns.bind`، `RunHooks.parentNote`، `AgentSession.send` (يضيف الملاحظة)، قواعد `ChatSpace` للتثبيتات الجديدة.

**الاختبارات:** `SaqrAiPhase3Test` (19 اختباراً بجلسة فرعية وهمية): المسار الكامل مع موافقة، منع التكرار، حماية المحاولة الحية والتقارير القديمة، دور المستخدم لا يُحسب، الطابور، الاستعادة بعد إغلاق التطبيق دون فقد الموافقات، الإيقاف والاستئناف، الفشل وإعادة المحاولة والإلغاء، رفض ما ليس مشروعاً، ملف تالف وحفظ كل الحقول، الانتقالات الممنوعة، التقليم، الإبلاغ مرة واحدة، البطاقات، تلميح الموجّه، وصول `delegationId` إلى الأحداث، و`app_control`.

**CI (run 46824684837):** اختبارات الوحدة + assembleDebug → BUILD SUCCESSFUL، R8 ناجح، Lint ناجح. خطوة اللقطات الاختيارية: 57 اختباراً، فشلان قديمان في `ScreenshotTest.editor/files` (يحتاج `SaqrApp.instance`) كما في المراحل السابقة.

**حدود هذه المرحلة:**
- إجراء `handoff` نفسه ما زال يعرض بطاقة موافقة APP في المحادثة الأم.
- أسئلة `ask_user` داخل المشروع تُجاب من المشروع (زر «افتح المشروع»)؛ بطاقات الموافقة العادية تُقرَّر من المحادثة الأم مباشرة.
- ملف `.saqr-chat/AGENTS.md` القديم لا يُعاد كتابته؛ تلميح الموجّه يحمل القاعدة.
- لا توجد لقطة شاشة آلية لبطاقات التفويض بعد.

---

## المرحلة 4 — المصمّم والمحلّل وعزل الصلاحيات (0.2.2)

**دوران جديدان (أصبحت الأدوار 14):**
- **المصمّم `DESIGNER`** (منفّذ، بعد المطوّر): الواجهة وتجربة المستخدم والألوان والخطوط والمسافات والأيقونات والحركة وإمكانية الوصول وصحة الاتجاه من اليمين لليسار. أدواته: القراءة، التعديل، `git_diff`، `lint_project`، `ask_user`. لا أوامر، لا حذف، لا commit/push، لا سحابة، لا متصفح، لا app_control، لا MCP.
- **المحلّل `ANALYST`** (قارئ، بعد الباحث): تحليل الكود والسجلات والأخطاء والبيانات والتاريخ بالدليل (ملف وسطر أو رابط لكل نتيجة، مع فصل الحقيقة عن الاستنتاج). أدواته: القراءة، `git_*` للقراءة، الويب. للقراءة فقط.

**جديد:** `core/agent/RoleScope.kt` (Kotlin خالص) — صلاحيات فوق قائمة أدوات كل دور:
- `forbiddenTools`: أدوات الآثار الجانبية لا تصل أبداً إلى المصمّم أو المحلّل، حتى لو أضافتها مهارة.
- `isInterfacePath` و`writeRefusal`: المصمّم يكتب ملفات الواجهة فقط (`ui/` و`theme/` و`components/` و`screens/` و`res/values|drawable|layout` وCSS/HTML/SVG). ممنوع دائماً: CI، ملفات البناء، الـ Manifest، المفاتيح، `release/`، `.env`، ونواة الوكيل `core/agent/`. المحلّل لا يكتب شيئاً.
- `promptLine`: كل دور يُبلَّغ بصلاحياته في تعليماته.

**معدّل:**
- `AgentSessionToolDispatch.executeTools`: يُطبَّق `writeRefusal` على كل كتابة وعلى طرفَي النقل قبل أي بطاقة موافقة، ويُسجَّل الرفض BLOCKED في سجل التدقيق.
- `AgentRoles.allows` يحترم `forbiddenTools`.
- `Chief.select`: التصميم → المصمّم + المراجع (المطوّر إن أُوقف المصمّم)؛ التحليل → المحلّل (الباحث إن أُوقف). `defaultGraph` بعناوين خاصة.
- `CapabilityRouter.teamIntent` يستخدمه فريق المشروع: تغيير واضح بإشارات تصميم → المصمّم، سؤال/بحث واضح بإشارات تحليل → المحلّل. الطلبات الغامضة تبقى على مسارها القديم.
- الإعدادات ← فريق الوكلاء: الدوران قابلان للإيقاف بأسماء ووصف عربي وإنجليزي.

**الاختبارات:** `SaqrAiPhase4Test` (9 اختبارات): أدوات المصمّم والمحلّل، بقاء أدوات الأدوار القديمة، الإيقاف وتعليمات الصلاحيات، مسارات الواجهة (9 مقبولة و13 مرفوضة)، الرفض لكل دور، التوظيف والبدائل، المخططات الافتراضية، و`teamIntent`. عُدِّل اختباران قديمان ليتوافقا مع المرحلة: `V016FeaturesTest` (12 → 14 دوراً) و`SaqrAiPhase2Test` (كان يتوقّع المطوّر/الباحث «حتى المرحلة 4»).
**CI (run 46827623033):** اختبارات الوحدة + البناء ناجحة، R8 ناجح، Lint ناجح. خطوة اللقطات: 57 اختباراً، الفشلان القديمان نفسهما.

**حدود هذه المرحلة:**
- طلب تصميم يحتاج منطقاً أيضاً: المصمّم يذكر الجزء المنطقي في تقريره ولا تُضاف خطوة للمطوّر تلقائياً.
- المحلّل لا يُنشئ PDF بنفسه (`make_document` له أثر جانبي)؛ المحادثة الأم تفعل ذلك.
- العزل مُطبَّق داخل فريق الوكلاء؛ الحلقة الكلاسيكية (بلا دور) لم تتغير.

---

## المرحلة 5 — الكمبيوتر السحابي المشترك وملكية التحكم (0.2.3)

**ملفات جديدة**
- `core/agent/cloud/CloudControl.kt` (نقي): عقد تحكم (Lease) لكل كمبيوتر مع رقم حقبة (epoch) يرتفع مع كل استلام أو تسليم أو إلغاء، فلا تعود أي عملية قديمة للتحكم. المستخدم يستلم فوراً (`takeByUser`) والوكيل يُستبَق. الوكيل لا يستلم إلا إذا كان دوره يملك أدوات السحابة (الحلقة العادية والمطوّر فقط؛ لا الباحث ولا المراجع ولا المصمّم ولا المحلّل ولا المختبِر ولا النشر). مهلة الوكيل دقيقتان والمستخدم عشر دقائق، مع تجديد وإرجاع وتسليم وإلغاء. كل عملية تُسجَّل (acquired, renewed, released, handed_over, preempted, expired, revoked, stopped, denied).
- `core/agent/cloud/CloudHub.kt`: مورد مشترك داخل `AgentRuntime`؛ `CloudWorkspace` واحد لكل مشروع بدل نسخة لكل جلسة، وحالة حيّة (الحالة، المتحكّم ودوره، الأمر الحالي، وقت البدء، آخر المخرجات بعد إخفاء الأسرار، آخر وصف لسطح المكتب)، مع إيقاف الأمر الجاري وأوامر المستخدم أثناء تحكّمه. يبث `SaqrEvent.CloudStateChanged`.
- `features/chat/ui/components/CloudHubCard.kt` (+ `CloudHubLabels` النقي) و`features/ide/ui/sections/CloudHubPane.kt`: بطاقة «كمبيوتر صقر» بأزرار استلم التحكم، أعِد التحكم، أوقف، شغّل.
- اختبار `SaqrAiPhase5Test` (10 اختبارات).

**ملفات معدّلة**: `AgentSessionDeviceTools.runCloud` (يمرّ بالمركز ويرفض قبل بطاقة الموافقة إن كان المستخدم يتحكّم أو الدور لا يسمح)، `AgentSessionTurns` (نهاية الدور → `hub.endTurn`)، `RunHooks.cloudHub`، `AgentRuntime`، `IdeAgentPane` (البطاقة في محادثة المشروع، وكل الأجهزة في محادثة SAQR AI)، `SaqrComputer`، `CloudWorkspace.redactLine`.

**ما بقي كما هو**: الحد اليومي، مهلة الأمر، الإغلاق بعد خمس دقائق خمول، وقاعدة «لا يبقى جهاز بعد انتهاء الدور» إلا إذا كان المستخدم يتحكّم (ويبقى إغلاق الخمول سارياً).

**الاختبارات**: متحكّم واحد وتجديد العقد؛ استلام المستخدم وعدم عودة العقود القديمة؛ صلاحيات الأدوار؛ انتهاء المهلة؛ التسليم والإلغاء؛ جهاز مشترك ومخرجات حيّة مخفية الأسرار؛ وصول الاستلام للوكيل عند أقرب نقطة آمنة؛ الإيقاف؛ الإغلاق عند نهاية الدور وبعد الخمول؛ نصوص البطاقة. خطوة اختبارات الوحدة في CI نجحت (وهي تشغّل كل الاختبارات ومنها هذا الملف)، وR8 وLint نجحا. خطوة اللقطات: 57 اختباراً، فشل الاثنان القديمان نفسهما (`ScreenshotTest` editor/files).

**حدود**: «لقطة سطح المكتب» نصية (وصف look)، لأن الخادم لا يعيد صورة. المستخدم يتحكّم فقط في جهاز فتحه وكيل. الإيقاف يعتمد على استجابة المزوّد للإلغاء. لم يُجرَّب على الهاتف.

## المرحلة 6 — ذاكرة الأدوار والخط الزمني للمهام (0.2.6)

ملاحظة الإصدار: رقما 0.2.4 و0.2.5 استُخدما لتحديثين منفصلين (مزود CrowLLM وإعادة المحاولة عند انقطاع البث)، لذا صدرت هذه المرحلة باسم 0.2.6 / 145.

**الذاكرة — ثلاث طبقات:**
1. ذاكرة المستخدم العامة (كما هي).
2. ذاكرة المشروع المشتركة `.saqr/memory.json` بنفس الصيغة، يقرؤها كل دور كما كان.
3. ذاكرة خاصة لكل دور في `.saqr/roles/<role>.json` عبر `core/agent/memory/RoleMemory.kt` وبنفس فئة `MemoryBank` (لا نظام تخزين جديد).

- يدخل بلوك ذاكرة الدور في موجّه ذلك الدور فقط؛ لا يراه القائد ولا الأدوار الأخرى (`canRead`).
- يكتب الدور ذاكرته دون أداة أو صلاحية جديدة: حتى سطرين `ROLE_NOTE: مفتاح — درس` في آخر تقريره، تُحفظ في مساحته وتُحذف من التقرير قبل أن يصل للقائد.
- الأسرار مرفوضة (الأنماط + مفاتيح المستخدم الحقيقية). القائد والمخطِّط بلا مساحة.

**TaskLedger والخط الزمني:**
- `delegation/Timeline.kt` و`Mark`: كل تفويض يحمل خطاً زمنياً (إنشاء، محاولة، حالة، دور، خطوة، طلب موافقة، حسمها، نتيجة، خطأ، توقف بإغلاق التطبيق) حتى 40 علامة، داخل `ledger.json` نفسه (الصيغة v2، وملفات v1 تُقرأ كما هي).
- دوال جديدة: `history(project)` و`needsAttention()`.
- بطاقة التفويض تعرض الخط الزمني مطوياً.

**الاختبارات:** `SaqrAiPhase6Test` (9): استخراج الملاحظات وحذفها، عزل المساحات، رفض الأسرار، بقاء `memory.json` القديم كما هو بايتاً ببايت، تعليمات الدور، تسجيل الخط الزمني وبقاؤه بعد إعادة التشغيل، ترقية دفتر v1، الحد الأقصى والترميز، النصوص.

**الحدود:** أدوار الحكم (المراجع، الأمن) لا تلتقط ملاحظات بعد. لم يُجرَّب على الهاتف.

## مشكلات معروفة ومفتوحة
- لا اختبار على الهاتف منذ 0.1.90.
- فحص المالك يعتمد على `settings.githubUser` الذي يمكن للوكيل تغييره.
- مقترح «طوّر صقر» لغير المالك (issue معبّأ مسبقاً) لم يُجرَّب على الهاتف.
- مفتاح Ed25519 الخاص لم يُضَف بعد إلى `keys.tar.enc`.
- أرقام الوسوم القديمة (`v0.19.x`) لا تتطابق مع versionName.
- رمز GitHub الشخصي ظهر في المحادثة سابقاً: يُنصح بتدويره.

## إضافة بعد المراحل — 0.2.7/146: شاشة سجل المهام

- `core/agent/delegation/TaskLog.kt` (منطق نقي): فلاتر «تحتاجك / جارية / منتهية / الكل» مع العدد، وبحث يتجاهل الهمزات والتشكيل، ويفتح تلقائياً على ما يحتاج المستخدم.
- `features/tasks/ui/TaskLogScreen.kt` (المسار `settings:tasks`): كل تفويضات الدفتر ببطاقاتها وخطها الزمني وأزرارها (موافقة، فتح، إيقاف، استئناف، إعادة، إلغاء). تُفتح من بطاقة في «كمبيوتر صقر» أو عبر `app_control` الشاشة `tasks`.
- لا مخزن جديد؛ تقرأ نفس `ledger.json`.
- اختبارات `TaskLogTest` (4). المرشّح `d01d781`، CI run 47017932535 نجح (اختبارات الوحدة، R8، Lint). الإصدار `v0.2.7-debug`. لم تُجرَّب على الهاتف.

## إضافة بعد المراحل — 0.2.8/147: «الأفق» (غرفة واحدة)

- **الشريط السفلي تبويبان فقط:** «صقر شات» و«كمبيوتر صقر». شاشتا «صقر كود» و«مشاريع صقر» لم تُحذفا، انتقلتا إلى غرفة القيادة؛ المساران `tab:code` و`tab:projects` و`app_control` تفتحها هناك.
- **شريط الأفق** فوق صقر شات (`features/home/ui/screens/HorizonUi.kt`): حلقة حيّة لكل مشروع؛ تمتلئ بالتقدم، ومذنّب يدور حين يعمل بلا خطة، ونبض بلون الثيم (لا ذهبي) حين ينتظرك، وأحمر عند التعثر، وأخضر عند الانتهاء، مع كلمة تحت الحلقة. الترتيب: ما يحتاجك أولاً. لمسة = تثبيت المشروع للمحادثة (يصل للوكيل الأب كتلميح توجيه)، ضغطة مطوّلة = فتحه، «تلقائي» = صقر يختار.
- **غرفة القيادة:** اسحب الأفق للأسفل أو المس مقبضه: تحية حسب الوقت وسطر يلخّص ما يحتاجك، وأقسام المشاريع · المعرض · المهام (مع عدد ما يحتاجك) · المجدولة. اسحب للأعلى أو زر الرجوع للعودة.
- **قوس الصقر:** ضغطة مطوّلة على تبويب الشات ثم انزلاق إلى إجراء (مشروع جديد، المعرض، المهام، المجدولة، الكمبيوتر) مع اهتزاز عند المرور، أو اترك ثم المس.
- **المنطق النقي:** `core/agent/orchestra/Horizon.kt` (`rings` و`headline` و`badge` و`focusLine`). لا مخزن ولا مكتبة جديدة. `AppNav.focus` و`AppNav.room` حالة في الذاكرة فقط.
- **الاختبارات:** `HorizonTest` (5). المرشّح `65ff131`، CI run 47023258334 نجح (اختبارات الوحدة، R8، Lint). محاولتان قبلها فشلتا في الترجمة (استيرادات) وأُصلحتا. لم يُجرَّب على الهاتف.
- **الحدود:** حذف مهمة مجدولة من الغرفة غير متاح بعد (عبر المحادثة). قائمة المشاريع في الأفق حتى 12 حلقة.


## v0.2.9 / 148 — «النافذة» (the cloud computer you can see and touch)

**Files:** `core/agent/cloud/CloudWindow.kt` (new, pure: touch→desktop mapping, frame pacing, rewind filmstrip, scroll keys, key bar), `features/home/ui/screens/CloudWindowUi.kt` (new: live feed shared per machine, card, floating mini window, full-screen landscape), `core/agent/cloud/CloudHub.kt` (`userDesktop`, `frame`, `Mark`, `agentCall(point=)`), `services/cloud/CloudWorkspace.kt` (`frame()` never opens a machine), `services/cloud/CloudDesktop.kt` (`DesktopCapable.frame`, `parseFrame`), `ProxyCloudProvider.kt` (GET `cu/screenshot`), `AgentSessionDeviceTools.kt` (click point), `AppNav` (`windowFloat`, `windowFull`), `MainShell.kt`, `SaqrComputer.kt`, strings `window_*` (en + ar).

**Features:** real desktop picture; tap/double-tap/long-press = click/double/right click; vertical swipe = scroll via arrow keys; pinch zoom + pan; Saqr's clicks ripple in the theme colour with a caption; take / hand back on the window; rewind (24 distinct frames); smart key bar + type line + paste from phone; floating window over every tab; full screen landscape.

**Verified against the live proxy (probe install, 2026-12-03):** `GET /s/:id/cu/screenshot` → `{"screenshot": base64 PNG}` ≈ 115 KB, 1024×768. POST is refused (`bad method`). No compressed, scroll, move or drag routes.

**Tests:** `CloudWindowTest` (5) inside the green unit-test step of candidate `90da618` (run 47031339356). First candidate `e4c0674` failed only `V0102TouchTargetGuardTest` (32dp icon buttons), fixed with `minimumInteractiveComponentSize`.

**Result:** private `eb1ef26`, public `ccea049`, release `v0.2.9-debug` (id 467240538, APK 18,343,449 bytes). Not phone-tested.

**Limits:** not video; frames cost cloud seconds (pacing 0.7 s after an action, 3 s while running, 4→20 s back-off when unchanged, none in background). Scroll is keys, not a wheel. Only machines an agent opened are shown.


## v0.2.10 / 149 — «النافذة» extras (items 6–12)

**Files:** `core/agent/cloud/CloudExtras.kt` (new, pure), `features/home/ui/screens/CloudWindowUi.kt` (ExtrasBar, EyeAskDialog, EyeAnswer, NeedsYouBanner, MachinePanel, WindowShots), `core/agent/cloud/CloudHub.kt` (`userLook`, `needsYou`, `openedAt`, `NEEDS_USER`, `userRun(label=)`), `service/Notifs.kt` (`cloudNeedsYou`), `service/AgentRuntime.kt` (posts it), `MainActivity.kt` (`EXTRA_WINDOW` → full window), `res/xml/file_paths.xml` (`window/`), 32 strings (en + ar).

**Features:** 6 «عين الصقر» circle-to-ask · 7 voice over the screen (keys, «اكتب …», or an instruction to the project's Saqr) · 8 "Saqr needs you" (sign-in, code, robot check, decision) banner + notification · 9 app dock (Chromium, terminal, files, project folder) · 10 machine clipboard → phone · 11 save frame to Pictures/Saqr, share frame, share the rewind strip · 12 machine panel (quota ring, uptime, driver, frames, watching minutes left).

**Verified on a live machine (probe, 2026-12-03):** image has chromium, xfce4-terminal, thunar, xdg-open on Xvfb :0 (1024×768, xfce); no xdotool, xclip or xsel. The proxy's exec path loses `$VAR`, so dock and clipboard commands go as `echo <base64> | base64 -d | bash`.

**Tests:** `CloudExtrasTest` (6) in candidate `9197581`, run 47033784601 green. First candidate failed to compile (`Lucide.Share` → `Share2`). The opt-in screenshot step still fails only the old `editor`/`files`.

**Result:** private `01c7275`, public `7cd1c04`, release `v0.2.10-debug` (id 467253348, APK 18,392,693 bytes). Not phone-tested.

**Limits:** needs-you comes only from Saqr's own `look` text, so it can miss or over-flag. Clipboard installs `xclip` with apt on first use (untested on the machine). Saving to the gallery needs Android 10+; older phones get the share sheet. The "clip" is a set of frames, not a video.


## 0.2.11 / 150 — كمبيوتري السحابي (2026-12-03)

**Why:** on the phone, «كمبيوتر صقر» looked unchanged after 0.2.9/0.2.10, because the live window only appeared once an agent had opened a machine.

**Features:** always-visible start card «كمبيوتري السحابي» (one tap opens a user-driven machine with an empty work folder, window appears in place; «أطفئ» in its header; idle close after 5 min). Schedules room: pause / resume / run now / delete (two taps). Falcon arc «تحدّث» (speech → Saqr Chat). «الصق في الآلة» (phone clipboard → machine clipboard via xclip). `AppNav.promptTick` so an open chat takes a queued prompt.

**Files:** `service/MyComputer.kt` (new), `CloudWindowUi.kt` (MyComputerStart, power button, clip push chip), `HorizonUi.kt` (SchedulesBody actions, SchedChip), `MainShell.kt` (voice arc action), `Schedules.kt` (`ScheduleStore.remove`, `setEnabled`; format unchanged), `CloudExtras.clipWrite`, `AppNav`, `IdeScreen`, 17 strings en+ar, `V0211Test`.

**Tests:** CI run 47058126246 green (first candidate failed my own test assumption: an un-run one-off may resume; test corrected). Live machine check 2026-12-03: xclip installs on first use, write-then-read of Arabic text round-tripped. Not phone-tested.

**Release:** `v0.2.11-debug` id 467396015, APK 18,417,241 B, public `2dfa4e4`, private `7b55f13`. Note: the v0.2.11 public push briefly added `.github/workflows/ci.yml`; removed in `2dfa4e4`.


## 0.2.12 / 151 — آداب المساعد (2026-12-03)

**Why:** the user typed only «هل تستطيع بناء تتطبيق». The agent opened an English ask_user card, cut 18 lines from the existing index.html, created script.js, ran `node script.js` on browser JS, asked (in English) to install Node, ran `apk add nodejs` without Linux, asked to install Linux, then used `phone_do settings` and kept looping.

**Features:** questions answered not acted on (read-only tools enforced, no plan-first/team/Chief/delegation; `CapabilityRouter` answers capability questions in the parent chat); ask_user cards bounced once when an Arabic chat gets a card with no Arabic; localized phone/device/cloud approval cards; read-before-edit and an approval card for >30% rewrites or deletes; `node` refused on browser JS (`node --check` allowed); without Linux, Linux-only commands are refused with one localized notice; two failing run/install commands in a row → one tool-less summary step; phone_do and app_control `system` only for phone requests; «How to work» prompt rewritten.

**Files:** `core/agent/routing/TurnIntent.kt` (TurnIntent, PhoneIntent), `RunBrake.kt`, `EditGuard.kt`, `UserLanguage.kt`, `AgentSessionGuards.kt` (new); `AgentSession`, `AgentSessionLoop`, `AgentSessionToolDispatch`, `AgentSessionToolExecution`, `AgentSessionTeamRoles`, `AgentSessionDeviceTools`, `AgentSessionRunState`, `AgentSessionPersistence`, `AgentSessionTurns`, `AskUser`, `ChatItem` (ActionKind PHONE/DEVICE/CLOUD, Notice GUARD), `SystemPrompt`, `CapabilityRouter`, `ApprovalCard`, `NoticeCard`, 9 strings en+ar. Tests `V0212Test` (12), `V0212LoopTest` (8); `V0165CloudLoopTest` follows the new cloud card.

**Tests:** CI run 47091107001 green on the first candidate: 1046 tests, 0 failures, 1 skipped (baseline 1026); Kotlin warnings 19 = baseline. APK artifact `saqr-debug-apk`. Not phone-tested.

**Limits:** the classifier is rule-based; an unusual phrasing of a polite request may be read as a question (the model then asks one question) and an unusual question may run as a task. Read-before-edit adds one read_file step on files the agent has not seen this session. No release or public-mirror push for this version.
