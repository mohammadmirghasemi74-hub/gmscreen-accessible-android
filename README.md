<div align="center">
  <img src="app/src/main/res/drawable/studio_emblem.png" alt="GM Screen Studio Accessible for Android 3D Logo" width="128" height="128" />
  <h1>GM Screen Studio Accessible for Android (v2.5.6)</h1>
  <p><strong>Universal Android Broadcast Studio for G-MScreen / ALi SAT&gt;IP Satellite Receivers — Crafted Equally for Sighted Users &amp; Blind / Low-Vision Screen-Reader Users</strong></p>
  <p><strong>Fully Native in English (Default) &bull; العربية (Arabic RTL) &bull; فارسی (Persian RTL) &bull; 3 Studio Visual Themes (Dark / Light / OLED)</strong></p>
  <p>
    <a href="https://github.com/mohammadmirghasemi74-hub/gmscreen-accessible-android/releases/latest"><img src="https://img.shields.io/github/v/release/mohammadmirghasemi74-hub/gmscreen-accessible-android?label=Latest%20Release&amp;style=for-the-badge&amp;color=0284C7" alt="Latest Release" /></a>
    <a href="https://github.com/mohammadmirghasemi74-hub/gmscreen-accessible-android/releases"><img src="https://img.shields.io/github/downloads/mohammadmirghasemi74-hub/gmscreen-accessible-android/total?label=Downloads&amp;style=for-the-badge&amp;color=059669" alt="Total Downloads" /></a>
    <a href="https://github.com/mohammadmirghasemi74-hub/gmscreen-accessible-android/stargazers"><img src="https://img.shields.io/github/stars/mohammadmirghasemi74-hub/gmscreen-accessible-android?style=for-the-badge&amp;color=7C3AED" alt="GitHub Stars" /></a>
    <a href="LICENSE"><img src="https://img.shields.io/github/license/mohammadmirghasemi74-hub/gmscreen-accessible-android?style=for-the-badge&amp;color=334155" alt="MIT License" /></a>
  </p>
  <p>
    <img src="https://img.shields.io/badge/Android-7.0%20to%2015%2B-3DDC84?style=flat-square&amp;logo=android" alt="Android 7.0 to 15+" />
    <img src="https://img.shields.io/badge/Accessibility-TalkBack%20%7C%20Jieshuo%20%7C%20Samsung%20TTS-10B981?style=flat-square" alt="TalkBack Jieshuo Samsung TTS Accessible" />
    <img src="https://img.shields.io/badge/Languages-English%20%7C%20%D8%A7%D9%84%D8%B9%D8%B1%D8%A8%D9%8A%D8%A9%20%7C%20%D9%81%D8%A7%D8%B1%D8%B3%DB%8C-38BDF8?style=flat-square" alt="Trilingual Support EN AR FA" />
    <img src="https://img.shields.io/badge/UI%20Themes-Dark%20%7C%20Light%20%7C%20OLED-6D28D9?style=flat-square" alt="Dark Light and OLED Themes" />
  </p>
</div>

[English](#-english) | [فارسی (`README.fa.md`)](README.fa.md) | [العربية (`README.ar.md`)](README.ar.md) | [Official Web Page](https://mohammadmirghasemi74-hub.github.io/gmscreen-accessible-android/) | [Download APK v2.5.6](https://github.com/mohammadmirghasemi74-hub/gmscreen-accessible-android/releases/latest) | [Discussions](https://github.com/mohammadmirghasemi74-hub/gmscreen-accessible-android/discussions) | [Privacy Policy](PRIVACY.md) | [Changelog](CHANGELOG.md) | [Windows Companion](https://github.com/mohammadmirghasemi74-hub/gmscreen-accessible-windows)

---

<a name="-english"></a>
## English — Universal Accessible & Visual Android Studio

**GM Screen Studio Accessible for Android** is a complete, redesigned, open-source Android client for **G-MScreen / ALi SAT&gt;IP satellite receivers** (`MediaStar`, `StarSat`, `Geant`, `Viark`, `Tiger`, `Zhennet`, `HiDevice`).

Version **2.5.6** is built equally for **both communities**:
- **For Sighted Users:** A modern Kotlin Broadcast Studio interface with custom 3D receiver hardware artwork, live connection telemetry pills, a Now-Playing Spotlight card, color-coded Remote Control, **true edge-to-edge Fullscreen Landscape live video** (`RESIZE_MODE_FILL` with 4-second auto-hiding corner controls), and **3 instant themes** (**Dark Studio**, **Daylight Light**, **Pure OLED Black**).
- **For Blind &amp; Low-Vision Users:** Uncompromised **100% TalkBack &amp; Jieshuo first accessibility**—semantic descriptions everywhere, fixed-focus Remote Control (prevents focus jumps), non-focusable decorative headers, Bluetooth audio separation, and **individual show/hide toggles in Accessibility Settings** for every Channel Studio Dock button (`Play Video`, `Audio Stream`, `Record Video`, `Record Audio`, `EPG`, `Channel Info`, `Recordings`, `Refresh`, `Voice Mic`, `First/Last Channel`).
- **Full Trilingual Experience (Zero-Drop Live Switch):** English (default on fresh install), **Arabic (`العربية`)** RTL, and **Persian (`فارسی`)** RTL—switching live in **General Settings** without dropping your active STB TCP session, stream, or channel list, backed by multi-locale TTS (`en-US`, `ar-SA`, `fa-IR`), trilingual HTML guides, and isolated **Voice AI**.

---

### Visual Interface Showcase (v2.5.6)

| Smart STB Discovery &amp; Studio Header | Channels Spotlight &amp; Studio Dock |
| :---: | :---: |
| <img src="docs/screenshots/connect_dark.png" alt="GM Screen Android Connection tab with 3D receiver banner, Studio header, and Wi-Fi discovery" width="320" /> | <img src="docs/screenshots/channels_dark.png" alt="GM Screen Android Channels tab showing connected status, Now Playing spotlight card, and channel list" width="320" /> |

| Calibrated Quick Access Panel | Receiver Volume Calibration | Structured Settings Categories |
| :---: | :---: | :---: |
| <img src="docs/screenshots/quick_access_dark.png" alt="Quick Access dialog with 25-step calibrated volume slider and stateful recording buttons" width="260" /> | <img src="docs/screenshots/volume_calibration_dark.png" alt="Receiver Max Volume Steps calibration dialog with presets 25, 30, 32, 35, 50, 100 and guide link" width="260" /> | <img src="docs/screenshots/settings_dark.png" alt="Numbered 13-item Settings menu supporting General, Quick Access, Accessibility, and Guides" width="260" /> |

---

### Standout Capabilities (v2.5.6)

1. **Calibrated Receiver Volume Control (1-Step, 5%, 10% + Configurable Ceiling):**
   - **Configurable `stbMaxVolume` (`25` default for MediaStar `MS-4030 PRO`, plus `30`, `32`, `35`, `50`, `100`, or custom `5–200`):** Handles every ALi/G-MScreen model accurately, with inline step-finding instructions and a full calibration guide inside the **User Manual**.
   - **FIFO Queued Hardware Dispatch:** Rapid `+`/`-` button presses, TalkBack gestures, `ACTION_SET_PROGRESS`, and SeekBar drags queue sequentially without cancelling keys or drifting out of sync. Reaching `0` guarantees complete silence (`stbMaxVolume + 5` steps down).
2. **True Fullscreen Landscape &amp; Portrait Video (`Media3 ExoPlayer`):**
   - Respects the device's system rotation lock while letting sighted users choose **Portrait** (`RESIZE_MODE_FIT`) or **True Fullscreen Landscape** (`RESIZE_MODE_FILL`, edge-to-edge across display cutouts with 3s/4s auto-hiding `Close` &amp; `Record` buttons).
   - Continuous **background audio-only playback** (`WAKE_MODE_NETWORK`) with `MediaStyle` notification controls shown only when backgrounded.
3. **Isolated Trilingual Voice AI (5,000+ Channels):**
   - Isolated per-language voice command storage (`EN` / `AR` / `FA`), pure-Kotlin phonetic fuzzy matching (**Double Metaphone** + Arabic/Persian skeleton normalization), spoken channel numbers (`1–5000+`), automatic channel list sync, and **voice-activated app language switching** ("Switch to English" / "زبان برنامه فارسی" / "اللغة العربية").
4. **Triple Synchronized Recording &amp; Universal USB STB Backup:**
   - Record on phone (**MP4** video / **AAC/MP3** audio) or trigger **STB USB flash recording** with synchronized stateful buttons, compact notifications (`Stop` button + duration/size), and **precision wall-clock scheduled recording timers** (with 18s pre-wake, `WakeLock`, smart current-channel/time auto-jump pickers, and verified hardware standby auto power-off).
   - Multi-brand USB `.sdx` hardware backup (MediaStar/StarSat ALi, StarSat Hyper/Geant Classic, Tiger Yellow Upload, GX/Mini, Universal/Sunplus) with automatic timed `EXIT` presses to return to live TV, plus M3U playlist builder and `DOCX` / `TXT` / `HTML` / `JSON` exports.

---

### Supported Receivers
MediaStar (`MS-4030 PRO`, Forever/ALi series), StarSat, Geant, Viark, Tiger, Zhennet, HiDevice, and other **ALi / GX / Montage** satellite set-top boxes supporting **G-MScreen** (`TCP 20000`, `UDP 25860`, SAT&gt;IP `RTSP 554`).

### Download &amp; Install
1. Open **[Latest Release (v2.5.6)](https://github.com/mohammadmirghasemi74-hub/gmscreen-accessible-android/releases/latest)**.
2. Download **`GMScreen_Accessible_v2.5.6.apk`** and install on Android `7.0+` (`minSdk 24`, `targetSdk 34`).

### Building from Source (Developers)
- Built with Kotlin `1.9.22`, Android Gradle Plugin, `compileSdk 34`, Jetpack Media3 ExoPlayer, Material 3, and Google Play / AndroidX Accessibility APIs.
- Run `./gradlew assembleRelease` (configure keystore via `KEYSTORE_PATH` / `KEYSTORE_PASSWORD` or GitHub Actions Secrets).

### Credits &amp; Transparency
- **Creator, Accessibility Designer, Product Owner &amp; Lead Tester:** **Mohammad Mirghasemi** (`محمد میرقاسمی`)
- **Code Implementation:** Developed with AI assistance (**Google Antigravity**) under the architecture direction and real-hardware testing of Mohammad Mirghasemi.
- **License:** [MIT License](LICENSE)
- **Windows Companion App:** [GM Screen Studio Accessible for Windows](https://github.com/mohammadmirghasemi74-hub/gmscreen-accessible-windows)
