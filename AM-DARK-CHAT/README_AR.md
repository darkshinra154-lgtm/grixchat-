# AM-DARK-CHAT — دليل الإعداد والبنية (Supabase + Android Java/XML)

تطبيق مراسلة فوري أصلي لنظام أندرويد مبني بالكامل بلغة **Java** وواجهات **XML**، مصمم ليعمل مباشرة عبر **Supabase** مع تخزين محلي مؤقت عبر `SQLiteOpenHelper` وواجهة عربية **RTL** داكنة افتراضياً.

> **تنبيه شفاف بخصوص المصدر المرجعي (`grixchat-safe-for-ai-studio.zip`):**
> لم يكن ملف الأرشيف المذكور مرفقاً فعلياً داخل مساحة العمل، لذا تم فحص المعلومات العامة لمستودع `BansifyOfficial/grixchat` وإعادة تصميم وبناء التدفقات والمخطط والسياسات الأمنية من الصفر بلغة Java/XML وتوافق كامل مع CodeAssist دون نقل أي شيفرات React/Vite أو أسرار.

---

## 1. جدول التحويل المعماري (GrixChat Reference -> AM-DARK-CHAT Native Android)

| الوظيفة | المرجع في GrixChat (Web/PWA) | إعادة التنفيذ في AM-DARK-CHAT (Java/XML) | القرار المعماري |
| :--- | :--- | :--- | :--- |
| تسجيل الدخول والتسجيل وOTP | Supabase Auth (`supabase-js`) | `SupabaseAuthService.java` (GoTrue REST `/auth/v1/*`) + `SignInActivity`, `SignUpActivity`, `OtpVerificationActivity`, `ForgotPasswordActivity` | مُحتفظ به مع تشفير الجلسات محلياً بـ Android KeyStore AES-GCM |
| تسجيل الدخول الاجتماعي OAuth | أزرار Google/GitHub/Apple/X/Facebook | `CustomTabsIntent` + `PkceUtils.java` + Deep Link `amdarkchat://auth-callback` | مُعاد تصميمه؛ يعرض تنبيه إعداد إذا لم يُفعّل المزود في Supabase |
| المحادثات الفردية والمجموعات | جداول المحادثات والرسائل + Realtime | `ChatRepository.java`, `SupabaseRestService.java`, `SupabaseRealtimeClient.java` (WebSocket Phoenix Channels) + `SQLiteOpenHelper` | مُحتفظ به مع Outbox محلي و`client_msg_id` لمنع التكرار |
| الوسائط والقصص 24 ساعة | Supabase Storage + Stories | `PickVisualMedia` (Photo Picker بدون صلاحيات تخزين) + `OpenDocument` + Camera `FileProvider` + `stories` (TTL 24h) + `cleanup-expired` Edge Function | مُعاد تصميمه ليتوافق مع سياسات Google Play |
| القنوات والمجتمعات | Channels / Communities | `CommunitiesFragment.java`, `ChannelDetailActivity.java` + جداول `communities`, `channels` | مُحتفظ به ومربوط بقاعدة البيانات |
| المكالمات | WebRTC / Dialing | `CallActivity.java` + `CallForegroundService.java` + إشارات Realtime Broadcast + دالة `livekit-token` | طبقة الإشارات وسجل المكالمات منفذة؛ ربط مكتبة وسائط WebRTC AAR اختياري في Gradle |
| أدوات المطور / Grix AI / GitHub Browser | مكونات ويب إضافية | غير منقولة في الإصدار الأساسي | مستبعدة لعدم صلتها بأساس تطبيق المراسلة |

---

## 2. إعداد قاعدة بيانات Supabase من الصفر

1. أنشئ مشروعاً جديداً على [Supabase](https://supabase.com).
2. افتح **SQL Editor** ونفّذ الملفين بالترتيب:
   - `supabase/migrations/001_initial_schema.sql`
   - `supabase/migrations/002_functions_rls_storage.sql`
3. تأكد من تفعيل **Row Level Security (RLS)** (مفعلة تلقائياً في الملف الثاني).
4. في **Authentication -> Providers**:
   - فعّل **Email** مع خيار تأكيد البريد برمز OTP (`Confirm email`).
   - فعّل موفري OAuth المطلوبين (Google / GitHub / Apple / Twitter / Facebook) وأضف رابط إعادة التوجيه:
     `amdarkchat://auth-callback`
5. لنشر دالات الخادم (**Edge Functions**) عبر Supabase CLI:
   ```bash
   supabase functions deploy cleanup-expired
   supabase functions deploy send-push
   supabase functions deploy livekit-token
   ```
   وضع أسرار الخادم (`FCM_PROJECT_ID`, `FCM_OAUTH_ACCESS_TOKEN`, `LIVEKIT_API_KEY`, `LIVEKIT_API_SECRET`) في **Supabase Secrets** فقط — **لا تضعها داخل تطبيق Android أبداً**.

---

## 3. أين تضع مفاتيح الاتصال بأمان؟

- **المفتاح الوحيد المسموح بوضعه في التطبيق** هو:
  - `SUPABASE_URL`
  - `SUPABASE_ANON_KEY` (المفتاح العام القابل للنشر)
- يمكنك ضبطهما بطريقتين:
  1. مباشرة من داخل التطبيق عبر شاشة **إعداد اتصال Supabase** (`SupabaseConfigActivity`) عند أول تشغيل.
  2. أو في ملف `.env` / `config.properties` (يُقرأ وقت البناء إلى `BuildConfig`).
- **ممنوع منعاً باتاً** وضع `service_role` key أو مفاتيح FCM/LiveKit/Gemini الخاصة داخل APK أو Git.

---

## 4. ملاحظة أمنية صريحة حول التشفير (E2EE)

- الاتصال بين التطبيق وSupabase محمي بـ **TLS (HTTPS/WSS)** وسياسات **RLS** في PostgreSQL، والرموز محمية محلياً عبر **Android KeyStore AES-256-GCM**، وقفل التطبيق يستخدم **PBKDF2WithHmacSHA256** و**BiometricPrompt**.
- **التشفير الطرفي (E2EE) غير مفعّل في هذا الإصدار** لأنه يتطلب دمج بروتوكول مدقق مثل Signal Protocol (`libsignal-client`) وتدوير مفاتيح الأجهزة، وهو غير مضمّن كاعتماد إجباري للحفاظ على توافق البناء في CodeAssist. يوضح التطبيق ذلك صراحةً داخل شاشة الإعدادات.
