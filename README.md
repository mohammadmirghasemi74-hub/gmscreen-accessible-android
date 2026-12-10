<div align="center">
  <img src="app/src/main/res/drawable/studio_emblem.png" alt="GM Screen Accessible for Android Studio Emblem" width="112" height="112" />
  <h1>GM Screen Accessible for Android (v2.4.0)</h1>
  <p><strong>Trilingual Studio &amp; Accessible Android Client for G-MScreen / ALi SAT&gt;IP Satellite Receivers (English • العربية • فارسی)</strong></p>
  <p><em>Designed for both Sighted Users (3 Studio Themes, Telemetry Pills, Channel Studio Dock) and Blind / Low-Vision Users (100% TalkBack &amp; Jieshuo Screen-Reader Support + Isolated Trilingual Voice AI)</em></p>
  <p>
    <a href="https://github.com/mohammadmirghasemi74-hub/gmscreen-accessible-android/releases"><img src="https://img.shields.io/github/v/release/mohammadmirghasemi74-hub/gmscreen-accessible-android?label=Latest%20Release&amp;style=for-the-badge" alt="Latest Release" /></a>
    <a href="https://github.com/mohammadmirghasemi74-hub/gmscreen-accessible-android/releases"><img src="https://img.shields.io/github/downloads/mohammadmirghasemi74-hub/gmscreen-accessible-android/total?label=Downloads&amp;style=for-the-badge" alt="Total Downloads" /></a>
    <a href="https://github.com/mohammadmirghasemi74-hub/gmscreen-accessible-android/stargazers"><img src="https://img.shields.io/github/stars/mohammadmirghasemi74-hub/gmscreen-accessible-android?style=for-the-badge" alt="GitHub Stars" /></a>
    <a href="LICENSE"><img src="https://img.shields.io/github/license/mohammadmirghasemi74-hub/gmscreen-accessible-android?style=for-the-badge" alt="License" /></a>
  </p>
</div>

[English](#-english) | [فارسی (`README.fa.md`)](README.fa.md) | [العربية (`README.ar.md`)](README.ar.md) | [Official Web Page](https://mohammadmirghasemi74-hub.github.io/gmscreen-accessible-android/) | [Download APK v2.4.0](https://github.com/mohammadmirghasemi74-hub/gmscreen-accessible-android/releases) | [Discussions](https://github.com/mohammadmirghasemi74-hub/gmscreen-accessible-android/discussions) | [Privacy Policy](PRIVACY.md) | [Changelog](CHANGELOG.md) | [Windows Version](https://github.com/mohammadmirghasemi74-hub/gmscreen-accessible-windows)

---

<a name="-english"></a>
## English

**GM Screen Accessible for Android** is a complete, accessible, and studio-grade controller for **G-MScreen / SAT>IP satellite receivers** (`MediaStar`, `StarSat`, `Geant`, `Viark`, `Tiger`, `Zhennet`, `HiDevice`). Built from the ground up for **blind and low-vision users** (**TalkBack**, **Jieshuo**, Samsung Screen Reader) and upgraded in **v2.4.0** with a **Broadcast Studio UI** and **100% Trilingual Localization (`English`, `Arabic RTL`, `Persian RTL`)**.

### Key Highlights (v2.4.0)
- **Full Trilingual Experience (English Default, Arabic RTL, Persian RTL):** Live UI switching in **General Settings** without dropping your active STB connection or stream, complete with dynamic LTR/RTL mirroring, multi-locale TTS (`en-US`, `ar-SA`, `fa-IR`), and localized in-app manuals.
- **Broadcast Studio UI + 3 Themes:** Choose between **Dark Studio** (default), **Daylight Light**, and **OLED Pure Black** with a live telemetry header, Now Playing Spotlight card, color-coded tactile Remote Control, and a quick-action **Channel Studio Dock** (`Play Video`, `Audio Stream`, `Record Video`, `Record Audio`, `EPG`, `Channel Info`).
- **Accessibility First (`TalkBack` & `Jieshuo`):** Semantic content descriptions everywhere, fixed-focus Remote Control (prevents focus jumps), decorative telemetry marked non-focusable, and **individual show/hide toggles in Accessibility Settings** for every Channel Studio Dock button.
- **Isolated Trilingual Voice AI (5,000+ Channels):** Dedicated English, Arabic, and Persian voice command packs, custom channel aliases, fuzzy Double Metaphone + Arabic/Persian phonetic matching, direct spoken channel numbers (`1–5000+`), and automatic channel list sync.
- **Live Streaming & Synchronized Recording:** RTSP (`554`) + RTP/UDP (`MPEG-TS`) local relay into **Jetpack Media3 ExoPlayer** with background audio playback, `MediaStyle` controls (only when backgrounded), triple recording modes (Phone Video, Phone Audio, STB USB Flash) with synchronized stateful buttons, compact Stop notifications, Android 8–17 storage permissions, and Notification Settings.
- **Complete Receiver Control:** Auto Wi-Fi discovery (`UDP 25860`), Power/Mute/Restart with real standby awareness, EPG auto-announcements, satellite filters, parental PIN & locks, sleep timer, hardware backup, M3U playlists, and Word/TXT/HTML/JSON exports.

### Download & Installation
Go to the **[Releases](https://github.com/mohammadmirghasemi74-hub/gmscreen-accessible-android/releases)** page and download `GMScreen_Accessible_v2.4.0.apk`.

### Credits & Transparency
- **Creator, Accessibility Designer, Product Owner & Lead Tester:** Mohammad Mirghasemi
- **Code Implementation:** Developed with AI assistance (**Google Antigravity**) under the architecture direction and real-hardware testing of Mohammad Mirghasemi.
- **Windows Companion App:** [GM Screen Windows Accessible](https://github.com/mohammadmirghasemi74-hub/gmscreen-accessible-windows)

---

<a name="-فارسی"></a>
## فارسی

**GM Screen Accessible (نسخهٔ دسترس‌پذیر اندروید ۲.۴.۰)** یک بازطراحی کامل، زیبا و استودیویی از کلاینت رسیورهای ماهواره‌ای (**G-MScreen / SAT>IP**) است که هم برای **کاربران بینا** (با طراحی مدرن استودیویی، ۳ تم جذاب و نوار ابزار سریع) و هم به‌صورت تخصصی برای **کاربران نابینا و کم‌بینا** (**TalkBack** و **Jieshuo**) به **۳ زبان فارسی، عربی و انگلیسی** ساخته شده است.

### ویژگی‌های کلیدی (نسخه ۲.۴.۰)
* **پشتیبانی کامل از ۳ زبان (انگلیسی پیش‌فرض، عربی RTL و فارسی RTL):** تغییر فوری زبان از **تنظیمات عمومی (General Settings)** بدون قطع ارتباط با رسیور یا پخش زنده، همراه با پشتیبانی کامل TTS و راهنماهای سه‌زبانه.
* **ظاهر استودیویی و ۳ تم اختصاصی:** **تم تاریک استودیویی (Dark Studio)**، **تم روشن (Daylight Light)** و **تم تمام‌مشکی OLED (Pure Black)** به همراه نوار وضعیت زنده، کارت شبکه در حال پخش و **نوار سریع کانال‌ها (Channel Studio Dock)**.
* **کنترل کامل دسترس‌پذیری:** تمام دکمه‌های جدید نوار کانال‌ها (`پخش ویدیو`، `پخش صوتی`، `ضبط ویدیو`، `ضبط صوتی`، `EPG` و `مشخصات`) در **تنظیمات دسترس‌پذیری** به‌صورت تک‌تک قابل نمایش یا مخفی‌سازی هستند؛ ریموت کنترل بدون پرش فوکوس و اعلام صوتی دقیق.
* **دستیار صوتی سه‌زبانه و ۵۰۰۰+ کانال:** فرامین صوتی مجزا برای فارسی، عربی و انگلیسی، تشخیص هوشمند فونتیک و شماره کانال‌ها تا ۵۰۰۰+ شبکه، و همگام‌سازی خودکار کانال‌های رسیور.
* **پخش زنده و ضبط سه‌گانهٔ وضعیت‌دار:** پخش تصویر تمام‌صفحه و پخش صوتی در پس‌زمینه با **Media3 ExoPlayer**، ضبط صوتی/تصویری روی گوشی و فلش رسیور با دکمه‌های همگام و اعلان دارای دکمهٔ توقف اجباری.

### دانلود و نصب
از بخش **[Releases](https://github.com/mohammadmirghasemi74-hub/gmscreen-accessible-android/releases)** فایل `GMScreen_Accessible_v2.4.0.apk` را دریافت و نصب کنید.

---

<a name="-العربية"></a>
## العربية

**GM Screen Accessible للأندرويد (الإصدار 2.4.0 — جي ام سكرين للمكفوفين والمبصرين)** هو تطبيق شامل ومجاني للتحكم بأجهزة استقبال الستالايت (**بروتوكول G-MScreen / SAT>IP** مثل MediaStar وStarSat وGeant وViark)، مصمم ليناسب **المبصرين** (بواجهة استوديو حديثة و3 سمات بصرية) و**المكفوفين وضعاف البصر** بتوافق كامل مع قارئات الشاشة **TalkBack** و**Jieshuo** وبدعم **3 لغات: الإنجليزية والعربية (RTL) والفارسية (RTL)**.

### أبرز الميزات (الإصدار 2.4.0)
* **دعم كامل لـ 3 لغات (الإنجليزية افتراضياً، العربية RTL، الفارسية RTL):** التبديل الفوري من **الإعدادات العامة** دون قطع الاتصال بالرسيفر أو البث المباشر.
* **واجهة استوديو بصرية مع 3 سمات:** الوضع الداكن الاستوديوي (**Dark Studio**)، الوضع الفاتح النهاري (**Daylight Light**)، والوضع الأسود النقي (**OLED Pure Black**)، مع شريط الحالة المباشر وبطاقة القناة الحالية وشريط إجراءات القنوات السريع.
* **تخصيص إمكانية الوصول بالكامل:** يمكن إظهار أو إخفاء كل زر جديد في شريط القنوات (`فيديو`، `صوت`، `تسجيل فيديو`، `تسجيل صوت`، `EPG`، `معلومات`) بشكل مستقل من **إعدادات إمكانية الوصول**، مع ثبات التركيز في الريموت.
* **مساعد صوتي ثلاثي اللغات مع 5000+ قناة:** أوامر صوتية مستقلة تماماً لكل لغة، مطابقة صوتية ذكية لأسماء وأرقام القنوات حتى 5000+ قناة ومزامنة تلقائية.
* **بث مباشر وتسجيل متزامن:** تشغيل الفيديو والصوت في الخلفية عبر **Media3 ExoPlayer** مع تسجيل الصوت والفيديو على الهاتف أو فلاشة الرسيفر وإشعارات حية مزودة بزر إيقاف فوري.

### التحميل والتثبيت
قم بتحميل ملف `GMScreen_Accessible_v2.4.0.apk` مباشرة من صفحة **[Releases](https://github.com/mohammadmirghasemi74-hub/gmscreen-accessible-android/releases)**.
