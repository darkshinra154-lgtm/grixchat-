# دليل البناء والتشغيل في CodeAssist (CODEASSIST_BUILD_GUIDE.md)

هذا الدليل يشرح خطوة بخطوة كيفية استيراد مجلد **`AM-DARK-CHAT`** (أو ملف **`AM-DARK-CHAT.zip`**) داخل تطبيق **CodeAssist** على هاتف Android وبناء ملف **APK** بدون كمبيوتر.

---

## 1. مواصفات التوافق مع CodeAssist

- **اللغة:** Java 8 (`JavaVersion.VERSION_1_8`) + واجهات XML تقليدية.
- **عدد الوحدات (Modules):** وحدة واحدة (`:app`).
- **المعالجات (Annotation Processors):** **لا يوجد** (بدون KSP، بدون KAPT، بدون Hilt، بدون Room، بدون Compose).
- **التخزين المحلي:** `android.database.sqlite.SQLiteOpenHelper` مدمج في Android SDK.
- **SDK المستهدف:**
  - `minSdk = 24` (Android 7.0+)
  - `compileSdk = 34` (متوفر في بيئات CodeAssist الحديثة؛ يمكن رفعه إلى `35` أو `36` حسب SDK المثبت على هاتفك).
  - `targetSdk = 34`

---

## 2. جدول الاعتماديات وإصداراتها

| المكتبة | الإصدار | الغرض | التوافق مع CodeAssist |
| :--- | :--- | :--- | :--- |
| `androidx.appcompat:appcompat` | `1.7.0` | دعم AppCompatActivity وRTL والوضع الليلي | نعم (Google Maven) |
| `com.google.android.material:material` | `1.12.0` | مكونات Material (Buttons, Chips, TextInput, BottomNav, FAB) | نعم (Google Maven) |
| `androidx.constraintlayout:constraintlayout` | `2.1.4` | تخطيطات متجاوبة | نعم (Google Maven) |
| `androidx.recyclerview:recyclerview` | `1.3.2` | قوائم المحادثات والرسائل والحالات | نعم (Google Maven) |
| `androidx.swiperefreshlayout:swiperefreshlayout` | `1.1.0` | السحب للتحديث في القوائم | نعم (Google Maven) |
| `androidx.viewpager2:viewpager2` | `1.1.0` | التبديل بين تبويبات الرئيسية | نعم (Google Maven) |
| `androidx.browser:browser` | `1.8.0` | Chrome Custom Tabs لتسجيل الدخول OAuth PKCE | نعم (Google Maven) |
| `androidx.biometric:biometric` | `1.1.0` | قفل التطبيق والمحادثات بالبصمة | نعم (Google Maven) |
| `com.squareup.okhttp3:okhttp` | `4.12.0` | طلبات Supabase REST/Auth/Storage وWebSocket Realtime | نعم (Maven Central) |

> **ملاحظة:** تم تجنّب إضافة مكتبات WebRTC AAR الثقيلة في التبعيات الإجبارية لأن كثيراً من حزم WebRTC Native تتطلب مستودعات خارجية أو تتجاوز حدود الذاكرة في CodeAssist على الهاتف. تم عزل طبقة الإشارات في `CallActivity` + `SupabaseRealtimeClient`، وإذا توفرت حزمة `io.getstream:stream-webrtc-android:1.1.3` في بيئتك يمكنك إضافتها في `app/build.gradle`.

---

## 3. خطوات فتح المشروع وبناء APK في CodeAssist

1. انسخ ملف `AM-DARK-CHAT.zip` إلى ذاكرة الهاتف وفك ضغطه في مجلد مثل `/storage/emulated/0/CodeAssistProjects/AM-DARK-CHAT`.
2. افتح تطبيق **CodeAssist** واختر **Open / Import Gradle Project**.
3. حدد مجلد `AM-DARK-CHAT` (الذي يحتوي على `settings.gradle` و`build.gradle`).
4. تأكد في CodeAssist من تحميل **Android SDK Platform 34** (أو غيّر `compileSdk` و`targetSdk` في `app/build.gradle` ليطابق النسخة المثبتة لديك).
5. (اختياري) أنشئ ملف `config.properties` من `config.properties.example` أو اتركه واضبط رابط Supabase والمفتاح العام لاحقاً من داخل شاشة الإعدادات في التطبيق.
6. اضغط **Sync / Build APK** وانتظر انتهاء التحميل والبناء، ثم ثبّت الـ APK الناتج.

> **ملاحظة أمان التوافق:** لم يتم تشغيل CodeAssist الفعلي على هاتف داخل بيئة الخادم السحابية الحالية (تم التحقق من البناء هنا عبر Gradle Android SDK + Robolectric JVM tests)، لذا راجع إعداد `compileSdk` في CodeAssist إذا كان SDK المتاح على هاتفك إصداراً أقدم.
