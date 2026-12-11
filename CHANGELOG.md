# Changelog — GM Screen Accessible (Android)

## [v2.5.3] - 2026-12-11
- **Calibrated Receiver Volume Scale (`stbMaxVolume`, Default 25 Steps):** Added configurable receiver volume step ceiling (`25` default verified on MediaStar `MS-4030 PRO`, plus `30`, `32`, `35`, `50`, `100`, and Custom `5–200`) across Quick Access and Accessibility settings, complete with inline calibration tips and a direct **User Manual** button.
- **FIFO Queued Volume Control & Zero Drift:** Replaced job cancellation with a sequential `Channel<VolumeCommand>` FIFO queue so rapid `+`/`-` taps, TalkBack swipes, `ACTION_SET_PROGRESS`, and manual SeekBar drags never drop key presses. Reaching `0` reliably sends `stbMaxVolume + 5` `VOL_DOWN` presses so `0 -> 1` always lands on the quietest level (`1`). Single volume presses from Remote/Voice tabs stay synchronized automatically.
- **Trilingual Calibration Guides:** Added dedicated step-by-step volume calibration instructions (visual TV bar check & blind upward/downward press-counting methods) to [help.htm](app/src/main/assets/help/help.htm), [help_en.htm](app/src/main/assets/help/help_en.htm), and [help_ar.htm](app/src/main/assets/help/help_ar.htm).

## [v2.5.2] - 2026-12-10
- **Universal Receiver USB Backup + Auto-Exit:** Added multi-model USB `.sdx` backup support (MediaStar/StarSat ALi, StarSat Hyper/Geant Classic, Tiger Yellow Upload, GX/Mini, Universal/Sunplus) with automatic timed `EXIT` presses at completion to return directly to live TV playback.
- **True Fullscreen Landscape Playback & Orientation Respect:** Video player respects device rotation lock, supports edge-to-edge `RESIZE_MODE_FILL` in landscape with 3s/4s auto-hiding corner controls, and preserves orientation cleanly.
- **M3U & Multi-Format Channel Export Polish:** Improved M3U playlist creation, satellite grouping, and non-intrusive exports (`DOCX`, `TXT`, `HTML`, `JSON`).

## [v2.4.0] - 2026-12-10
- **Full Trilingual Localization (English Default, Arabic RTL, Persian RTL):** Translated all 18 XML layouts, 247 string resources, 1,214 dynamic Kotlin strings (`I18nEn` / `I18nAr`), TalkBack announcements, TTS engine locale (`en-US`, `ar-SA`, `fa-IR`), background notifications, and HTML manuals (`help`, `voice_help`, `about`) without dropping active STB connections or streams when switching languages.
- **Studio UI & 3 Visual Themes:** Added Dark Studio (default), Daylight Crisp Light, and OLED Pure Black (`ThemeHelper.kt`) alongside a live Studio Hero Bar + telemetry pills (`importantForAccessibility="noHideDescendants"`), Now Playing Spotlight card, 6-button Channel Studio Dock, custom 3D emblem/banner artwork, and color-coded RCU keys.
- **Separated General & Accessibility Settings (`SettingsFragment`):** Added **General Settings** while keeping screen-reader options cleanly in **Accessibility Settings** — including individual show/hide toggles for every Channel Studio Dock button.
- **Isolated Trilingual Voice AI & 5,000+ Channels:** Split voice command JSON storage, wake-words, custom channel aliases, and disabled action sets strictly by language (`_{lang}.json`). Upgraded `ChannelMatcher` with pure-Kotlin Double Metaphone, Arabic/Persian phonetic skeletons, trilingual spoken number parsing (`1..5000+`), and raised channel sync ceiling to `5,000+`.

## [v2.3.60] - 2026-12-09
- Updated About screen (`about.htm`) with transparent AI-assisted development attribution alongside Mohammad Mirghasemi, secured release signing pipeline, MIT `LICENSE`, trilingual READMEs, `PRIVACY.md`, `SECURITY.md`, and GitHub Pages site.

## [v2.3.59] - 2026-12-02
- Stabilized continuous background audio playback (`Media3 ExoPlayer`, `WAKE_MODE_NETWORK`), stateful Start/Stop recording buttons across all screens & compact notifications, Notifications Settings, full Exit cleanup, Power/Mute/Restart standby detection, Android 8–17 storage permissions, and Quick Access split recording controls.
