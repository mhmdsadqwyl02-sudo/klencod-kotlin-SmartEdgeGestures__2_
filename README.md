# Smart Edge Gestures – مشروع Android (Kotlin + Jetpack Compose)

> **الحالة / Status:** المشروع **لم يُجمَّع ولم يُجرَّب** على جهاز أو محاكي (لم تتوفر أدوات Android هنا).
> قد تظهر أخطاء تجميع صغيرة عند أول بناء. This project has **not been compiled or run on a device**; expect to fix a few small build errors on first build.

## التشغيل / Run
1. افتح المجلد في **Android Studio (Koala 2024.1+)** ← انتظر Gradle Sync (يحتاج إنترنت أول مرة).
   إن اشتكى من الـ wrapper: نفّذ مرة واحدة `gradle wrapper --gradle-version 8.7` أو اترك Android Studio ينزّل Gradle 8.7.
2. شغّل على جهاز حقيقي (الحد الأدنى Android 7.0 / API 24).
3. من الشاشة الرئيسية: **تفعيل** ← فعّل الخدمة في إعدادات إمكانية الوصول (على Android 13+ قد تحتاج «السماح بالإعدادات المقيّدة» من معلومات التطبيق).

بناء APK: `Build ▸ Build APK(s)` أو `gradle assembleDebug` ← `app/build/outputs/apk/debug/app-debug.apk`.
بدون كمبيوتر: ارفع المشروع إلى GitHub وشغّل workflow **Build debug APK** (`.github/workflows/build.yml`) ثم نزّل الـ APK من Artifacts.

## الميزات / Features
- قبضتان (يمين/يسار): العرض، الطول، الموضع، الحساسية، الاهتزاز، اللون، الشفافية، إخفاء المؤشر.
- 6 إيماءات لكل قبضة: رجوع، رئيسية، أخيرة، إشعارات، إعدادات سريعة، مشغّل سريع، مسجل شاشة، لقطة (9+)، مصباح، صوت، فتح تطبيق، إعدادات، قفل (9+).
- مشغّل سريع (نافذة تراكب): ترتيب الأزرار، الأعمدة/الصفوف، الحجم، الشفافية، شريط الصوت (والسطوع إن مُنح الإذن).
- مسجل شاشة: MediaProjection + إشعار + بلاطة Quick Settings + قائمة التسجيلات (تشغيل/مشاركة/حذف).
- عربي/إنجليزي (RTL كامل)، داكن/فاتح/تلقائي، نسخ احتياطي JSON (يقبل ملف نموذج الويب)، استعادة الافتراضيات.

## حدود معروفة / Known limits (بصراحة)
- **صوت الوسائط الداخلي غير منفّذ** (يتطلب AudioPlaybackCapture + MediaCodec/MediaMuxer). الخيار يتحول إلى «بدون صوت»/«ميكروفون».
- Wi-Fi وبيانات الجوال والبلوتوث والوضع الليلي تفتح لوحات إعدادات النظام (أندرويد لا يسمح بالتبديل المباشر).
- زر الإيقاف العائم أثناء التسجيل غير موجود: الإيقاف من الإشعار أو بلاطة الإعدادات السريعة.
- أيقونة بلاطة Quick Settings تُضاف يدوياً من المستخدم (لا يمكن للتطبيق إضافتها).
- قد تتعارض منطقة القبضة مع إيماءة الرجوع في بعض الأجهزة: قلّل العرض أو غيّر الموضع.
- لا يوجد: نسخ احتياطي ZIP، تتبع «سرعة الاستجابة» (الحقل محفوظ فقط)، اختبارات آلية، توقيع Release، ProGuard.
- الحد الأدنى API 24 (النموذج الأصلي ذكر Android 5).

## الهيكل / Layout
```
app/src/main/java/com/smartedge/gestures/
  MainActivity.kt, SettingsViewModel.kt, Haptics.kt
  GestureAccessibilityService.kt   القبضتان + تنفيذ الإجراءات
  panel/QuickPanel.kt              المشغّل السريع (Views)
  data/Settings.kt                 النموذج + JSON + التخزين
  recorder/                        RecordSetupActivity, ScreenRecorderService, RecorderTileService, Recordings
  ui/                              شاشات Compose
```
