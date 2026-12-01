# إعادة تنظيم الطبقة العرضية

## الهدف والنطاق

أُعيد ترتيب مواضع ملفات المصدر داخل `app/src/main/java/com/ctodrs/saqrcode/ui` إلى شجرة Feature-First أوضح. لم تتغير محتويات ملفات Kotlin، ولا `package` declarations أو imports أو أسماء الموارد أو السلوك أو الـnamespace أو الاختبارات.

ما زال المشروع Gradle أحادي الوحدة (`app`). هذه مرحلة تنظيم لمواضع المصدر، وليست فصل Gradle modules أو إعادة تصميم شاملة، ولا تدّعي استقلالًا صارمًا بين الطبقات أو اكتمال Clean Architecture.

## البنية الحالية

```text
ui/
├── features/
│   ├── accounts/       # AccountsScreen
│   ├── agent/          # CoachSheet
│   ├── build/          # BuildPane
│   ├── chat/           # تجربة ومكونات المحادثة
│   ├── developer/      # أدوات ومكونات المطور
│   ├── editor/         # المحرر واختيار العناصر وBlameSheet
│   ├── git/            # GitScreen
│   ├── home/           # HomeScreen
│   ├── ide/            # IdeScreen وPanes وWorkspace
│   ├── onboarding/     # OnboardingScreen
│   ├── settings/       # الشاشات والإعدادات
│   └── terminal/       # TerminalScreen
└── shared/
    ├── components/    # عناصر عرض مشتركة وCommandPalette وQrCode
    ├── layout/        # ContentWidth
    ├── icons/         # Brands وIcons وLucide
    └── theme/         # الثيم والألوان واللمس ولوحات الصور
```

احتفظت الملفات بأسماء الحزم الحالية عمدًا؛ لذلك قد لا تطابق أسماء المجلدات package جديدة في هذه المرحلة.

## حدود الطبقات

- **Features:** شاشات وتجميعات الواجهة الخاصة بمساحات المنتج.
- **Shared:** مكونات العرض العامة والتخطيط والأيقونات والثيم؛ لا يوضع فيه منطق المجال.
- **Core:** لا يوجد مسار مستقل جديد بعد؛ المفاهيم الأساسية موزعة في packages المشروع الحالية.
- **Data:** تبقى في packages البيانات القائمة، دون تغيير.
- **Domain:** لم تُنشأ حدود Domain شكلية؛ يبقى المنطق في مواضعه الحالية.
- **Services:** الخدمات والتكاملات والوكيل تبقى في packages القائمة خارج الواجهة.
- **Routing:** التوجيه الحالي لم يتغير.
- **Design System:** أصول الثيم والأيقونات والمكونات المشتركة موجودة حاليًا تحت `ui/shared`.
- **Testing:** ملفات الاختبار لم تُنقل ولم تتغير. لم تُشغّل اختبارات Android أو Gradle في هذه المرحلة.

## التحقق والتطور

أظهر جرد الملفات 56 ملف Kotlin قبل النقل وبعده، وكل ملف موجود مرة واحدة ومحتواه مطابق بايتًا ببايت حسب SHA-256. لم تتغير ملفات Kotlin؛ لذا بقيت الحزم والاستيرادات كما كانت. فشل فحص مهام Gradle offline قبل تهيئة المشروع لأن artifact الخاص بـ Android Gradle Plugin 8.7.3 غير موجود في الكاش المحلي. لم يُنفّذ بناء أو اختبار Android.

التطوير اللاحق المقترح: تثبيت ملاك كل feature واختبار اعتمادياتها، فصل Data/Domain/Services عبر عقود واضحة عند وجود حاجة، ثم دراسة تقسيم Gradle إلى modules بعد توفر build قابل للتحقق ومبرر صيانة.