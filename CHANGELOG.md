# Changelog — GM Screen Accessible (Android)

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
