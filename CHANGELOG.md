# Changelog — GM Screen Accessible (Android)

## [v2.4.0] - 2026-12-10
- **Full Trilingual Localization (English Default, Arabic RTL, Persian RTL):** Translated all 18 XML layouts, 247 string resources, 1,214 dynamic Kotlin strings (`I18nEn` / `I18nAr`), TalkBack announcements, TTS engine locale (`en-US`, `ar-SA`, `fa-IR`), background notifications, and HTML manuals (`help`, `voice_help`, `about`) without dropping active STB connections or streams when switching languages.
- **Studio UI & 3 Visual Themes:** Added Dark Studio (default), Daylight Crisp Light, and OLED Pure Black (`ThemeHelper.kt`) alongside a live Studio Hero Bar + telemetry pills (`importantForAccessibility="noHideDescendants"`), Now Playing Spotlight card, 6-button Channel Studio Dock, custom 3D emblem/banner artwork, and color-coded RCU keys.
- **Separated General & Accessibility Settings (`SettingsFragment`):** Added **0. General Settings** (Language & Visual Theme) while keeping screen-reader options cleanly in **Accessibility Settings** — including 6 individual show/hide toggles for every Studio Dock button (`Play Video`, `Audio Stream`, `Record Video`, `Record Audio`, `EPG`, `Info`).
- **Isolated Trilingual Voice AI & 5,000+ Channels:** Split voice command JSON storage, wake-words, custom channel aliases, and disabled action sets strictly by language (`_{lang}.json`). Upgraded `ChannelMatcher` with pure-Kotlin Double Metaphone, Arabic/Persian phonetic skeletons, trilingual spoken number parsing (`1..5000+`), and raised channel sync ceiling to `5,000+`.

## [v2.3.60] - 2026-12-09
- Updated About screen (`about.htm`) with accurate version (`2.3.60`), project details, and transparent AI-assisted development attribution alongside Mohammad Mirghasemi.
- Secured release signing pipeline via GitHub Secrets (`KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`) and added `.gitignore`, `LICENSE` (MIT), trilingual `README` (`EN`/`FA`/`AR`), `PRIVACY.md`, `SECURITY.md`, and GitHub Pages site.

## [v2.3.59] - 2026-12-02
- Fixed audio playback crash and stabilized continuous background audio playback (`AudioStreamPlayer`, `WAKE_MODE_NETWORK`).
- Restricted background audio controls notification (`MediaStyle`: Pause/Resume, Close Audio) to background state only.
- Added live stateful Start/Stop recording buttons synchronized across all screens and compact notifications with mandatory Stop action and completion reports.
- Added **Notifications Settings** screen (`SettingsFragment`) with master toggle and 7 individual notification toggles.
- Implemented complete Exit cleanup (stops audio, flushes/closes recordings, stops TTS, disconnects receiver, clears all notifications).
- Fixed Power, Mute, and Restart standby detection and suppressed false disconnect/reconnect alarms matching Windows reference behavior.
- Added two-step runtime + All Files Access storage/media permissions across Android 8–17 for both recording and viewing recordings.
- Split Quick Access phone recording into separate stateful Audio and Video buttons, enabled fullscreen landscape video, improved EPG announcements, real STB control settings, and voice command handlers.
