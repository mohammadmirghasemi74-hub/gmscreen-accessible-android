<div align="center">
  <img src="app/src/main/res/mipmap-xxxhdpi/ic_launcher.png" alt="GM Screen Accessible for Android Logo" width="96" height="96" />
  <h1>GM Screen Accessible for Android</h1>
  <p><strong>Accessible Android Client for G-MScreen / ALi SAT&gt;IP Satellite Receivers (MediaStar, StarSat, Geant, Viark, etc.)</strong></p>
  <p>
    <a href="https://github.com/mohammadmirghasemi74-hub/gmscreen-accessible-android/releases"><img src="https://img.shields.io/github/v/release/mohammadmirghasemi74-hub/gmscreen-accessible-android?label=Latest%20Release&amp;style=for-the-badge" alt="Latest Release" /></a>
    <a href="https://github.com/mohammadmirghasemi74-hub/gmscreen-accessible-android/releases"><img src="https://img.shields.io/github/downloads/mohammadmirghasemi74-hub/gmscreen-accessible-android/total?label=Downloads&amp;style=for-the-badge" alt="Total Downloads" /></a>
    <a href="https://github.com/mohammadmirghasemi74-hub/gmscreen-accessible-android/stargazers"><img src="https://img.shields.io/github/stars/mohammadmirghasemi74-hub/gmscreen-accessible-android?style=for-the-badge" alt="GitHub Stars" /></a>
    <a href="LICENSE"><img src="https://img.shields.io/github/license/mohammadmirghasemi74-hub/gmscreen-accessible-android?style=for-the-badge" alt="License" /></a>
  </p>
</div>

[English](#-english) | [فارسی (`README.fa.md`)](README.fa.md) | [العربية (`README.ar.md`)](README.ar.md) | [Official Web Page](https://mohammadmirghasemi74-hub.github.io/gmscreen-accessible-android/) | [Download APK Releases](https://github.com/mohammadmirghasemi74-hub/gmscreen-accessible-android/releases) | [Discussions](https://github.com/mohammadmirghasemi74-hub/gmscreen-accessible-android/discussions) | [Privacy Policy](PRIVACY.md) | [Changelog](CHANGELOG.md) | [Windows Version](https://github.com/mohammadmirghasemi74-hub/gmscreen-accessible-windows)

---

<a name="-english"></a>
## English

> **Language Notice:** Currently, the application's user interface, TalkBack/TTS announcements, and Voice Control commands are **in Persian (Farsi) only**. Full English and Arabic localization is planned for future releases, and translation contributions are welcome!

**GM Screen Accessible for Android** is a ground-up accessible redesign of the G-MScreen protocol client for Android, built specifically for **blind and visually impaired users** with full support for **TalkBack**, **Jieshuo (Commentary Screen Reader)**, and Samsung Screen Reader.

### Key Highlights
- **100% Screen-Reader Friendly UI:** Clear semantic labels, large high-contrast touch targets, fixed-focus remote control (no accidental focus jumps when tapping repeatedly), and smart TalkBack/TTS coordination.
- **Live Video & Background Audio Streaming:** Custom RTSP (`554`) + RTP/UDP (`0x47` MPEG-TS) + local HTTP relay fed into **Jetpack Media3 / ExoPlayer**, allowing continuous background audio playback with `MediaStyle` notification controls (`Pause/Resume`, `Close Audio`) shown only when backgrounded.
- **Triple Recording Modes with Stateful Buttons:**
  - Record live audio or video directly onto phone storage (`Android 8–17` runtime + All Files media permissions).
  - Trigger/stop USB flash recording directly on the satellite receiver.
  - Synchronized stateful Start/Stop buttons across every screen + live elapsed time & mandatory Stop button in collapsed notifications + start/completion alerts.
- **Smart Voice Control:** Voice channel switching, fuzzy channel matching, receiver remote keys, power/mute/restart, and backup/timer shortcuts.
- **Full Receiver Hardware Control:** Auto-discovery via UDP `25860`, TCP `20000` protocol (`Power`, `Mute`, `Restart` with standby awareness, `EPG` announcements, satellite filter, parental lock, sleep timer, and full channel/playlist backup).

### Supported Hardware
MediaStar (e.g., MS-4030, 4030 PRO), StarSat, Geant, Viark, ABcom Cryptobox, and other ALi / GX / Montage satellite receivers supporting the **G-MScreen** network server (TCP port `20000` & SAT>IP port `554`).

### Download & Installation
Go to the **[Releases](https://github.com/mohammadmirghasemi74-hub/gmscreen-accessible-android/releases)** page and download the latest `GMScreen_Accessible_v*.apk` file.

### Building from Source
1. Open the project in Android Studio or build with `./gradlew assembleRelease`.
2. For signed releases, provide `KEYSTORE_PATH`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, and `KEY_PASSWORD` via environment variables (or GitHub Repository Secrets in `.github/workflows/build.yml`).

### Credits & Transparency
- **Creator, Accessibility Designer, Product Owner & Lead Tester:** Mohammad Mirghasemi
- **Code Implementation:** Developed with AI assistance (**Google Antigravity**) under the direction, architecture decisions, and real-hardware testing of Mohammad Mirghasemi.
- **Related Desktop Project:** [GM Screen Windows Accessible](https://github.com/mohammadmirghasemi74-hub/gmscreen-accessible-windows)

---

<a name="-فارسی"></a>
## فارسی

**GM Screen Accessible (نسخهٔ دسترس‌پذیر اندروید / جی ام اسکرین ویژه نابینایان)** یک بازطراحی کامل، مستقل و استاندارد از کلاینت رسیورهای ماهواره‌ای (**پروتکل G-MScreen / SAT>IP**) است که به‌طور اختصاصی برای **کاربران نابینا و کم‌بینا** (کنترل رسیور با گوشی و صفحه‌خوان **تاک‌بک / TalkBack** و **جی‌شیاو**) ساخته شده است.

### ویژگی‌های کلیدی
* **سازگاری کامل با صفحه‌خوان‌ها:** طراحی ویژه برای **TalkBack (تاک بک)**، **جی‌شیاو (Jieshuo)** و صفحه‌خوان سامسونگ، همراه با ریموت کنترل بدون پرش فوکوس (Fixed-Focus).
* **پخش زندهٔ تصویر تمام‌صفحه و پخش صوتی در پس‌زمینه:** بدون نیاز به FFmpeg سنگین؛ انتقال جریان مستقیم رسیور به **Media3 ExoPlayer** با ادامهٔ پخش صدا در پس‌زمینه و نمایش دکمه‌های کنترل پخش فقط هنگام رفتن به پس‌زمینه.
* **ضبط سه‌گانه با دکمه‌های وضعیت‌دار و اعلان زنده:** ضبط صوتی روی گوشی، ضبط تصویری روی گوشی و ضبط روی فلش رسیور با دکمه‌های همگام‌سازی‌شدهٔ شروع/توقف، تایمر زنده و دکمهٔ توقف اجباری در نوار اعلان‌ها، به‌همراه تنظیمات کامل مدیریت اعلان‌ها و مجوزهای واقعی اندروید ۸ تا ۱۷.
* **دستیار صوتی هوشمند:** تعویض کانال با نام یا شماره، کنترل ولوم، پاور، بی‌صدا، ری‌استارت، ضبط و بکاپ.
* **مدیریت کامل رسیور:** جستجوی خودکار رسیور در شبکه، خواندن خودکار EPG (برنامهٔ فعلی و بعدی)، فیلتر ماهواره، تایمر خواب، قفل والدین و خروجی کامل از برنامه.

### رسیورهای سازگار
انواع رسیورهای **مدیااستار (MediaStar)**، **استارست (StarSat)**، **ژئانت (Geant)**، **ویارک (Viark)** و سایر رسیورهای مبتنی بر پردازنده‌های ALi / GX دارای سرور G-MScreen.

### دانلود نسخهٔ آمادهٔ نصب (APK)
از بخش **[Releases](https://github.com/mohammadmirghasemi74-hub/gmscreen-accessible-android/releases)** آخرین فایل `GMScreen_Accessible_v*.apk` را دانلود و نصب کنید.

### سازنده و شفافیت توسعه
* **طراح، ایده‌پرداز، تستر ارشد و مدیر پروژه:** محمد میرقاسمی (Mohammad Mirghasemi)
* **پیاده‌سازی و برنامه‌نویسی:** توسعه با کمک هوش مصنوعی (**Google Antigravity**) با هدایت، طراحی کاربردی و آزمایش مداوم محمد میرقاسمی.
* **نسخهٔ بومی ویندوز:** [GM Screen Windows Accessible](https://github.com/mohammadmirghasemi74-hub/gmscreen-accessible-windows)

---

<a name="-العربية"></a>
## العربية

> **تنبيه هام حول اللغة:** حالياً، واجهة التطبيق، الإعلانات الصوتية لقارئ الشاشة، والأوامر الصوتية متوفرة **باللغة الفارسية فقط**. نعمل على إضافة اللغتين العربية والإنجليزية في التحديثات القادمة.

**GM Screen Accessible للأندرويد (جي ام سكرين للمكفوفين)** هو إعادة تصميم شاملة ومتوافقة بالكامل مع معايير إمكانية الوصول لتطبيق التحكم بأجهزة استقبال الستالايت (**تطبيق رسيفر للمكفوفين — بروتوكول G-MScreen / SAT>IP**)، صُمم خصيصاً **للمكفوفين وضعاف البصر** مع دعم كامل لقارئات الشاشة **TalkBack** و**Jieshuo**.

### الميزات الرئيسية
* **واجهة متوافقة 100% مع قارئات الشاشة:** تسميات صوتية واضحة، أزرار كبيرة عالية التباين، وجهاز تحكم عن بُعد بثبات التركيز (Fixed-Focus) لمنع قفز المؤشر.
* **بث مباشر للفيديو وتشغيل صوتي في الخلفية:** بث مباشر عبر محرك **Media3 ExoPlayer** مع استمرار تشغيل الصوت في الخلفية وظهور أزرار التحكم في الإشعارات عند الخروج للتطبيق في الخلفية فقط.
* **التسجيل الذكي المتزامن:** تسجيل الصوت أو الفيديو على الهاتف (مع صلاحيات أندرويد 8 إلى 17) أو التسجيل مباشرة على فلاشة الرسيفر، مع أزرار بدء/إيقاف متزامنة وإشعارات حية تحتوي على زر الإيقاف الفوري وتفاصيل المدة والحجم.
* **مساعد صوتي ذكي:** تغيير القنوات بالاسم أو الرقم، التحكم بالصوت، التشغيل/الإيقاف، كتم الصوت، إعادة التشغيل، والتسجيل.
* **تحكم كامل بالرسيفر:** البحث التلقائي في الشبكة المحلية، قراءة دليل البرامج (EPG)، فلترة الأقمار، مؤقت النوم، القفل الأبوي، والنسخ الاحتياطي للقنوات.

### الأجهزة المدعومة
أجهزة **MediaStar** و**StarSat** و**Geant** و**Viark** وكافة رسيفرات معالج ALi / GX التي تدعم خدمة G-MScreen على الشبكة المحلية.

### التحميل والتثبيت
انتقل إلى صفحة **[Releases](https://github.com/mohammadmirghasemi74-hub/gmscreen-accessible-android/releases)** لتحميل أحدث ملف `APK` وتثبيته مباشرة.

### المطور والشفافية
* **المصمم، صاحب الفكرة، المختبر الرئيسي ومدير المشروع:** محمد ميرقاسمي (Mohammad Mirghasemi)
* **تطوير وكتابة الكود:** بمساعدة الذكاء الاصطناعي (**Google Antigravity**) تحت إشراف واختبار محمد ميرقاسمي.
* **إصدار الويندوز الأصلي:** [GM Screen Windows Accessible](https://github.com/mohammadmirghasemi74-hub/gmscreen-accessible-windows)
