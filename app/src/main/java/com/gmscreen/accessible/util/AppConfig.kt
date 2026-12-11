package com.gmscreen.accessible.util

import com.gmscreen.accessible.util.I18n
import android.content.Context
import android.content.SharedPreferences

class AppConfig(context: Context) {
    private val prefs: SharedPreferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    companion object {
        private const val PREFS_NAME = "gmscreen_accessible_prefs"
        private const val KEY_LAST_IP = "last_connected_ip"
        private const val KEY_KEEP_GLOBAL_NUM = "keep_global_channel_num_on_filter"
        private const val KEY_HAPTIC_ENABLED = "haptic_feedback_enabled"
        private const val KEY_SOUND_ENABLED = "sound_cues_enabled"
        private const val KEY_AUTO_ANNOUNCE = "auto_announce_channel"
        private const val KEY_AUDIO_REC_FORMAT = "audio_rec_format"
        private const val KEY_AUDIO_REC_BITRATE = "audio_rec_bitrate"
        private const val KEY_AUDIO_REC_SAMPLERATE = "audio_rec_samplerate"
        private const val KEY_AUDIO_REC_CHANNELS = "audio_rec_channels"
        private const val KEY_VIDEO_REC_FORMAT = "video_rec_format"
        private const val KEY_VIDEO_REC_QUALITY = "video_rec_quality"
        private const val KEY_REC_NAMING_PATTERN = "rec_naming_pattern"
        private const val KEY_AUTO_ANNOUNCE_EPG = "auto_announce_epg"
        private const val KEY_EPG_ANNOUNCE_DETAIL = "epg_announce_detail"
        private const val KEY_SHOW_RECORDINGS_IN_CHANNELS = "show_recordings_in_channels"
        private const val KEY_SHOW_REFRESH_IN_CHANNELS = "show_refresh_in_channels"
        private const val KEY_SHOW_MIC_IN_CHANNELS = "show_mic_in_channels"
        private const val KEY_PARENTAL_PIN = "parental_pin"
        private const val KEY_SLEEP_TIMER = "sleep_timer"
        private const val KEY_POWER_MODE = "power_mode"
        private const val KEY_VIDEO_LANDSCAPE = "video_landscape_orientation"
        private const val KEY_CUSTOM_REC_DIR = "custom_rec_dir"
        private const val KEY_SHOW_JUMP_FIRST = "show_jump_to_first_channel"
        private const val KEY_SHOW_JUMP_LAST = "show_jump_to_last_channel"
        private const val KEY_SCREEN_LOCK = "screen_lock"
        private const val KEY_SETTINGS_LOCK = "settings_lock"
        private const val KEY_EDIT_CHANNEL_LOCK = "edit_channel_lock"
        private const val KEY_INSTALLATION_LOCK = "installation_lock"
        private const val KEY_AGE_RATING = "age_rating"
        private const val KEY_SEPARATE_AUDIO_BLUETOOTH = "separate_audio_bluetooth"
        private const val KEY_REC_COUNTER = "recording_counter"
        private const val KEY_BACKUP_METHOD = "backup_method"
        private const val KEY_BACKGROUND_ANNOUNCE_EPG = "background_announce_epg"
        private const val KEY_GESTURE_STATUS_ENABLED = "gesture_status_enabled"
        private const val KEY_GESTURE_STATUS_TYPE = "gesture_status_type"
        private const val KEY_AUTO_SELECT_CURRENT_SAT = "auto_select_current_satellite"
        private const val KEY_HAS_ASKED_STORAGE_PERMISSION = "has_asked_storage_permission"
        private const val KEY_HAS_ASKED_ALL_FILES_PERMISSION = "has_asked_all_files_permission"
        private const val KEY_NOTIF_MASTER = "notif_master_enabled"
        private const val KEY_NOTIF_PHONE_AUDIO_START = "notif_phone_audio_start_enabled"
        private const val KEY_NOTIF_PHONE_AUDIO_END = "notif_phone_audio_end_enabled"
        private const val KEY_NOTIF_PHONE_VIDEO_START = "notif_phone_video_start_enabled"
        private const val KEY_NOTIF_PHONE_VIDEO_END = "notif_phone_video_end_enabled"
        private const val KEY_NOTIF_STB_START = "notif_stb_start_enabled"
        private const val KEY_NOTIF_STB_END = "notif_stb_end_enabled"
        private const val KEY_NOTIF_BG_AUDIO_CONTROLS = "notif_bg_audio_controls_enabled"
        private const val KEY_GESTURE_VIDEO_CLOSE = "gesture_video_close"
        private const val KEY_GESTURE_VIDEO_RECORD = "gesture_video_record"
        private const val KEY_SHOW_VIDEO_ONSCREEN_BUTTONS = "show_video_onscreen_buttons"
        private const val KEY_QUICK_ACCESS_ENABLED = "quick_access_enabled"
        private const val KEY_QUICK_ACCESS_ITEMS = "quick_access_items"
        private const val KEY_STB_VOLUME = "stb_volume"
        private const val KEY_STB_VOLUME_LEVEL = "stb_volume_level"
        private const val KEY_STB_MAX_VOLUME = "stb_max_volume"
        private const val KEY_STB_VOLUME_STEP = "stb_volume_step"
        private const val KEY_SHOW_VOLUME_STEP_BUTTONS = "show_volume_step_buttons"

        const val DEFAULT_STB_MAX_VOLUME = 25
        const val MIN_STB_MAX_VOLUME = 5
        const val MAX_STB_MAX_VOLUME = 200

        fun hardwareLevelToPercent(level: Int, maxSteps: Int = DEFAULT_STB_MAX_VOLUME): Int {
            val safeMax = maxSteps.coerceIn(MIN_STB_MAX_VOLUME, MAX_STB_MAX_VOLUME)
            val clamped = level.coerceIn(0, safeMax)
            if (clamped == 0) return 0
            if (clamped == safeMax) return 100
            return Math.round(clamped * 100.0 / safeMax.toDouble()).toInt().coerceIn(1, 99)
        }

        fun percentToHardwareLevel(pct: Int, maxSteps: Int = DEFAULT_STB_MAX_VOLUME): Int {
            val safeMax = maxSteps.coerceIn(MIN_STB_MAX_VOLUME, MAX_STB_MAX_VOLUME)
            val clamped = pct.coerceIn(0, 100)
            if (clamped == 0) return 0
            if (clamped == 100) return safeMax
            return kotlin.math.ceil(clamped * safeMax.toDouble() / 100.0 - 0.5).toInt()
                .coerceIn(1, safeMax - 1)
        }
        private const val KEY_APP_LANGUAGE = "app_language"
        private const val KEY_APP_THEME = "app_theme"
        private const val KEY_SHOW_PLAY_VIDEO_BTN = "show_play_video_in_channels"
        private const val KEY_SHOW_PLAY_AUDIO_BTN = "show_play_audio_in_channels"
        private const val KEY_SHOW_REC_VIDEO_BTN = "show_record_video_in_channels"
        private const val KEY_SHOW_REC_AUDIO_BTN = "show_record_audio_in_channels"
        private const val KEY_SHOW_EPG_BTN = "show_epg_in_channels"
        private const val KEY_SHOW_INFO_BTN = "show_channel_info_in_channels"
        private const val KEY_WAKE_WORD_EN = "wake_word_custom_en"
        private const val KEY_WAKE_WORD_AR = "wake_word_custom_ar"
        private const val KEY_WAKE_WORD_FA = "wake_word_custom_fa"
    }

    var appLanguage: String
        get() = prefs.getString(KEY_APP_LANGUAGE, "en") ?: "en"
        set(value) = prefs.edit().putString(KEY_APP_LANGUAGE, value).apply()

    var appTheme: String
        get() = prefs.getString(KEY_APP_THEME, "dark") ?: "dark"
        set(value) = prefs.edit().putString(KEY_APP_THEME, value).apply()

    var showPlayVideoInChannels: Boolean
        get() = prefs.getBoolean(KEY_SHOW_PLAY_VIDEO_BTN, true)
        set(value) = prefs.edit().putBoolean(KEY_SHOW_PLAY_VIDEO_BTN, value).apply()

    var showPlayAudioInChannels: Boolean
        get() = prefs.getBoolean(KEY_SHOW_PLAY_AUDIO_BTN, true)
        set(value) = prefs.edit().putBoolean(KEY_SHOW_PLAY_AUDIO_BTN, value).apply()

    var showRecordVideoInChannels: Boolean
        get() = prefs.getBoolean(KEY_SHOW_REC_VIDEO_BTN, true)
        set(value) = prefs.edit().putBoolean(KEY_SHOW_REC_VIDEO_BTN, value).apply()

    var showRecordAudioInChannels: Boolean
        get() = prefs.getBoolean(KEY_SHOW_REC_AUDIO_BTN, true)
        set(value) = prefs.edit().putBoolean(KEY_SHOW_REC_AUDIO_BTN, value).apply()

    var showEpgInChannels: Boolean
        get() = prefs.getBoolean(KEY_SHOW_EPG_BTN, true)
        set(value) = prefs.edit().putBoolean(KEY_SHOW_EPG_BTN, value).apply()

    var showChannelInfoInChannels: Boolean
        get() = prefs.getBoolean(KEY_SHOW_INFO_BTN, true)
        set(value) = prefs.edit().putBoolean(KEY_SHOW_INFO_BTN, value).apply()

    fun getCustomWakeWord(lang: String = appLanguage): String {
        return when (lang) {
            "en" -> prefs.getString(KEY_WAKE_WORD_EN, "hey device") ?: "hey device"
            "ar" -> prefs.getString(KEY_WAKE_WORD_AR, I18n.t("مرحبا جهاز")) ?: I18n.t("مرحبا جهاز")
            else -> prefs.getString(KEY_WAKE_WORD_FA, I18n.t("های دیوایس")) ?: I18n.t("های دیوایس")
        }
    }

    fun setCustomWakeWord(value: String, lang: String = appLanguage) {
        val k = when (lang) {
            "en" -> KEY_WAKE_WORD_EN
            "ar" -> KEY_WAKE_WORD_AR
            else -> KEY_WAKE_WORD_FA
        }
        prefs.edit().putString(k, value).apply()
    }

    var gestureStatusEnabled: Boolean
        get() = prefs.getBoolean(KEY_GESTURE_STATUS_ENABLED, true)
        set(value) = prefs.edit().putBoolean(KEY_GESTURE_STATUS_ENABLED, value).apply()

    var gestureStatusType: String
        get() = prefs.getString(KEY_GESTURE_STATUS_TYPE, "2_fingers_1_tap") ?: "2_fingers_1_tap"
        set(value) = prefs.edit().putString(KEY_GESTURE_STATUS_TYPE, value).apply()

    var gestureVideoClose: String
        get() = prefs.getString(KEY_GESTURE_VIDEO_CLOSE, "2_taps") ?: "2_taps"
        set(value) = prefs.edit().putString(KEY_GESTURE_VIDEO_CLOSE, value).apply()

    var gestureVideoRecord: String
        get() = prefs.getString(KEY_GESTURE_VIDEO_RECORD, "3_taps") ?: "3_taps"
        set(value) = prefs.edit().putString(KEY_GESTURE_VIDEO_RECORD, value).apply()

    var showVideoOnscreenButtons: Boolean
        get() = prefs.getBoolean(KEY_SHOW_VIDEO_ONSCREEN_BUTTONS, true)
        set(value) = prefs.edit().putBoolean(KEY_SHOW_VIDEO_ONSCREEN_BUTTONS, value).apply()

    var backgroundAnnounceEpg: Boolean
        get() = prefs.getBoolean(KEY_BACKGROUND_ANNOUNCE_EPG, false)
        set(value) = prefs.edit().putBoolean(KEY_BACKGROUND_ANNOUNCE_EPG, value).apply()

    var backupMethod: String
        get() = prefs.getString(KEY_BACKUP_METHOD, "auto") ?: "auto"
        set(value) = prefs.edit().putString(KEY_BACKUP_METHOD, value).apply()

    var lastConnectedIp: String
        get() = prefs.getString(KEY_LAST_IP, "") ?: ""
        set(value) = prefs.edit().putString(KEY_LAST_IP, value).apply()

    var keepGlobalChannelNum: Boolean
        get() = prefs.getBoolean(KEY_KEEP_GLOBAL_NUM, false)
        set(value) = prefs.edit().putBoolean(KEY_KEEP_GLOBAL_NUM, value).apply()

    var hapticFeedbackEnabled: Boolean
        get() = prefs.getBoolean(KEY_HAPTIC_ENABLED, true)
        set(value) = prefs.edit().putBoolean(KEY_HAPTIC_ENABLED, value).apply()

    var soundCuesEnabled: Boolean
        get() = prefs.getBoolean(KEY_SOUND_ENABLED, true)
        set(value) = prefs.edit().putBoolean(KEY_SOUND_ENABLED, value).apply()

    var autoAnnounceChannel: Boolean
        get() = prefs.getBoolean(KEY_AUTO_ANNOUNCE, true)
        set(value) = prefs.edit().putBoolean(KEY_AUTO_ANNOUNCE, value).apply()

    var showRecordingsInChannels: Boolean
        get() = prefs.getBoolean(KEY_SHOW_RECORDINGS_IN_CHANNELS, true)
        set(value) = prefs.edit().putBoolean(KEY_SHOW_RECORDINGS_IN_CHANNELS, value).apply()

    var showRefreshInChannels: Boolean
        get() = prefs.getBoolean(KEY_SHOW_REFRESH_IN_CHANNELS, true)
        set(value) = prefs.edit().putBoolean(KEY_SHOW_REFRESH_IN_CHANNELS, value).apply()

    var showMicInChannels: Boolean
        get() = prefs.getBoolean(KEY_SHOW_MIC_IN_CHANNELS, true)
        set(value) = prefs.edit().putBoolean(KEY_SHOW_MIC_IN_CHANNELS, value).apply()

    var audioRecFormat: String
        get() = prefs.getString(KEY_AUDIO_REC_FORMAT, "mp3") ?: "mp3"
        set(value) = prefs.edit().putString(KEY_AUDIO_REC_FORMAT, value).apply()

    var audioRecBitrate: String
        get() = prefs.getString(KEY_AUDIO_REC_BITRATE, "128k") ?: "128k"
        set(value) = prefs.edit().putString(KEY_AUDIO_REC_BITRATE, value).apply()

    var audioRecSampleRate: String
        get() = prefs.getString(KEY_AUDIO_REC_SAMPLERATE, "auto") ?: "auto"
        set(value) = prefs.edit().putString(KEY_AUDIO_REC_SAMPLERATE, value).apply()

    var audioRecChannels: String
        get() = prefs.getString(KEY_AUDIO_REC_CHANNELS, "stereo") ?: "stereo"
        set(value) = prefs.edit().putString(KEY_AUDIO_REC_CHANNELS, value).apply()

    var videoRecFormat: String
        get() = prefs.getString(KEY_VIDEO_REC_FORMAT, "mp4") ?: "mp4"
        set(value) = prefs.edit().putString(KEY_VIDEO_REC_FORMAT, value).apply()

    var videoRecQuality: String
        get() = prefs.getString(KEY_VIDEO_REC_QUALITY, "copy") ?: "copy"
        set(value) = prefs.edit().putString(KEY_VIDEO_REC_QUALITY, value).apply()

    var recNamingPattern: String
        get() = prefs.getString(KEY_REC_NAMING_PATTERN, "jalali_numeric") ?: "jalali_numeric"
        set(value) = prefs.edit().putString(KEY_REC_NAMING_PATTERN, value).apply()

    var autoAnnounceEpg: Boolean
        get() = prefs.getBoolean(KEY_AUTO_ANNOUNCE_EPG, true)
        set(value) = prefs.edit().putBoolean(KEY_AUTO_ANNOUNCE_EPG, value).apply()

    var epgAnnounceDetail: Int
        get() = prefs.getInt(KEY_EPG_ANNOUNCE_DETAIL, 2)
        set(value) = prefs.edit().putInt(KEY_EPG_ANNOUNCE_DETAIL, value).apply()

    var parentalPin: String
        get() = prefs.getString(KEY_PARENTAL_PIN, "0000") ?: "0000"
        set(value) = prefs.edit().putString(KEY_PARENTAL_PIN, value).apply()

    var autoSelectCurrentSatellite: Boolean
        get() = prefs.getBoolean(KEY_AUTO_SELECT_CURRENT_SAT, false)
        set(value) = prefs.edit().putBoolean(KEY_AUTO_SELECT_CURRENT_SAT, value).apply()

    var hasAskedStoragePermission: Boolean
        get() = prefs.getBoolean(KEY_HAS_ASKED_STORAGE_PERMISSION, false)
        set(value) = prefs.edit().putBoolean(KEY_HAS_ASKED_STORAGE_PERMISSION, value).apply()

    var hasAskedAllFilesPermission: Boolean
        get() = prefs.getBoolean(KEY_HAS_ASKED_ALL_FILES_PERMISSION, false)
        set(value) = prefs.edit().putBoolean(KEY_HAS_ASKED_ALL_FILES_PERMISSION, value).apply()

    var notificationsMasterEnabled: Boolean
        get() = prefs.getBoolean(KEY_NOTIF_MASTER, true)
        set(value) = prefs.edit().putBoolean(KEY_NOTIF_MASTER, value).apply()

    var notifPhoneAudioStartEnabled: Boolean
        get() = prefs.getBoolean(KEY_NOTIF_PHONE_AUDIO_START, true)
        set(value) = prefs.edit().putBoolean(KEY_NOTIF_PHONE_AUDIO_START, value).apply()

    var notifPhoneAudioEndEnabled: Boolean
        get() = prefs.getBoolean(KEY_NOTIF_PHONE_AUDIO_END, true)
        set(value) = prefs.edit().putBoolean(KEY_NOTIF_PHONE_AUDIO_END, value).apply()

    var notifPhoneVideoStartEnabled: Boolean
        get() = prefs.getBoolean(KEY_NOTIF_PHONE_VIDEO_START, true)
        set(value) = prefs.edit().putBoolean(KEY_NOTIF_PHONE_VIDEO_START, value).apply()

    var notifPhoneVideoEndEnabled: Boolean
        get() = prefs.getBoolean(KEY_NOTIF_PHONE_VIDEO_END, true)
        set(value) = prefs.edit().putBoolean(KEY_NOTIF_PHONE_VIDEO_END, value).apply()

    var notifStbStartEnabled: Boolean
        get() = prefs.getBoolean(KEY_NOTIF_STB_START, true)
        set(value) = prefs.edit().putBoolean(KEY_NOTIF_STB_START, value).apply()

    var notifStbEndEnabled: Boolean
        get() = prefs.getBoolean(KEY_NOTIF_STB_END, true)
        set(value) = prefs.edit().putBoolean(KEY_NOTIF_STB_END, value).apply()

    var notifBackgroundAudioControlsEnabled: Boolean
        get() = prefs.getBoolean(KEY_NOTIF_BG_AUDIO_CONTROLS, true)
        set(value) = prefs.edit().putBoolean(KEY_NOTIF_BG_AUDIO_CONTROLS, value).apply()

    var sleepTimerMinutes: Int
        get() = prefs.getInt(KEY_SLEEP_TIMER, 0)
        set(value) = prefs.edit().putInt(KEY_SLEEP_TIMER, value).apply()

    var powerMode: Int
        get() = prefs.getInt(KEY_POWER_MODE, 1)
        set(value) = prefs.edit().putInt(KEY_POWER_MODE, value).apply()

    var videoLandscapeOrientation: Boolean
        get() = prefs.getBoolean(KEY_VIDEO_LANDSCAPE, false)
        set(value) = prefs.edit().putBoolean(KEY_VIDEO_LANDSCAPE, value).apply()

    var customRecordingsDir: String
        get() = prefs.getString(KEY_CUSTOM_REC_DIR, "") ?: ""
        set(value) = prefs.edit().putString(KEY_CUSTOM_REC_DIR, value).apply()

    var showJumpToFirstChannel: Boolean
        get() = prefs.getBoolean(KEY_SHOW_JUMP_FIRST, false)
        set(value) = prefs.edit().putBoolean(KEY_SHOW_JUMP_FIRST, value).apply()

    var showJumpToLastChannel: Boolean
        get() = prefs.getBoolean(KEY_SHOW_JUMP_LAST, false)
        set(value) = prefs.edit().putBoolean(KEY_SHOW_JUMP_LAST, value).apply()

    var screenLock: Boolean
        get() = prefs.getBoolean(KEY_SCREEN_LOCK, false)
        set(value) = prefs.edit().putBoolean(KEY_SCREEN_LOCK, value).apply()

    var settingsLock: Boolean
        get() = prefs.getBoolean(KEY_SETTINGS_LOCK, false)
        set(value) = prefs.edit().putBoolean(KEY_SETTINGS_LOCK, value).apply()

    var editChannelLock: Boolean
        get() = prefs.getBoolean(KEY_EDIT_CHANNEL_LOCK, false)
        set(value) = prefs.edit().putBoolean(KEY_EDIT_CHANNEL_LOCK, value).apply()

    var installationLock: Boolean
        get() = prefs.getBoolean(KEY_INSTALLATION_LOCK, false)
        set(value) = prefs.edit().putBoolean(KEY_INSTALLATION_LOCK, value).apply()

    var ageRating: Int
        get() = prefs.getInt(KEY_AGE_RATING, 0)
        set(value) = prefs.edit().putInt(KEY_AGE_RATING, value).apply()

    var separateAudioToBluetooth: Boolean
        get() = prefs.getBoolean(KEY_SEPARATE_AUDIO_BLUETOOTH, false)
        set(value) = prefs.edit().putBoolean(KEY_SEPARATE_AUDIO_BLUETOOTH, value).apply()

    var recordingCounter: Int
        get() = prefs.getInt(KEY_REC_COUNTER, 0)
        set(value) = prefs.edit().putInt(KEY_REC_COUNTER, value).apply()

    var quickAccessEnabled: Boolean
        get() = prefs.getBoolean(KEY_QUICK_ACCESS_ENABLED, true)
        set(value) = prefs.edit().putBoolean(KEY_QUICK_ACCESS_ENABLED, value).apply()

    var showVolumeStepButtons: Boolean
        get() = prefs.getBoolean(KEY_SHOW_VOLUME_STEP_BUTTONS, false)
        set(value) = prefs.edit().putBoolean(KEY_SHOW_VOLUME_STEP_BUTTONS, value).apply()

    val defaultQuickAccessItems: Set<String> = setOf(
        "power",
        "mute",
        "exit",
        "ch_up",
        "ch_down",
        "vol_slider",
        "rec_stb_toggle",
        "rec_phone_audio_toggle",
        "rec_phone_video_toggle",
        "status",
        "play_stream"
    )

    var quickAccessItems: Set<String>
        get() {
            val raw = prefs.getStringSet(KEY_QUICK_ACCESS_ITEMS, null) ?: defaultQuickAccessItems
            val migrated = raw.toMutableSet()
            var changed = false
            if (migrated.remove("rec_stb_instant") || migrated.remove("rec_stb_stop")) {
                migrated.add("rec_stb_toggle")
                changed = true
            }
            if (migrated.remove("rec_phone_instant") || migrated.remove("rec_phone_stop") || migrated.remove("rec_phone_toggle")) {
                migrated.add("rec_phone_audio_toggle")
                migrated.add("rec_phone_video_toggle")
                changed = true
            }
            if (!prefs.getBoolean("quick_access_exit_migrated", false)) {
                migrated.add("exit")
                changed = true
                prefs.edit().putBoolean("quick_access_exit_migrated", true).apply()
            }
            if (changed) {
                prefs.edit().putStringSet(KEY_QUICK_ACCESS_ITEMS, migrated).apply()
            }
            return migrated
        }
        set(value) = prefs.edit().putStringSet(KEY_QUICK_ACCESS_ITEMS, value).apply()

    var stbMaxVolume: Int
        get() = prefs.getInt(KEY_STB_MAX_VOLUME, DEFAULT_STB_MAX_VOLUME)
            .coerceIn(MIN_STB_MAX_VOLUME, MAX_STB_MAX_VOLUME)
        set(value) {
            val clamped = value.coerceIn(MIN_STB_MAX_VOLUME, MAX_STB_MAX_VOLUME)
            val oldPct = stbVolume
            prefs.edit().putInt(KEY_STB_MAX_VOLUME, clamped).apply()
            stbVolumeLevel = percentToHardwareLevel(oldPct, clamped)
        }

    var stbVolume: Int
        get() = prefs.getInt(KEY_STB_VOLUME, 50)
        set(value) = prefs.edit().putInt(KEY_STB_VOLUME, value.coerceIn(0, 100)).apply()

    var stbVolumeLevel: Int
        get() {
            val maxSteps = stbMaxVolume
            return if (prefs.contains(KEY_STB_VOLUME_LEVEL)) {
                prefs.getInt(KEY_STB_VOLUME_LEVEL, maxSteps / 2).coerceIn(0, maxSteps)
            } else {
                percentToHardwareLevel(stbVolume, maxSteps)
            }
        }
        set(value) {
            val maxSteps = stbMaxVolume
            val clamped = value.coerceIn(0, maxSteps)
            prefs.edit().putInt(KEY_STB_VOLUME_LEVEL, clamped).apply()
        }

    fun stepTrackedHardwareVolume(deltaKeys: Int) {
        val maxSteps = stbMaxVolume
        val next = (stbVolumeLevel + deltaKeys).coerceIn(0, maxSteps)
        stbVolumeLevel = next
        stbVolume = hardwareLevelToPercent(next, maxSteps)
    }

    var volumeStep: Int
        get() = prefs.getInt(KEY_STB_VOLUME_STEP, 1)
        set(value) = prefs.edit().putInt(KEY_STB_VOLUME_STEP, value).apply()

    fun getNextRecordingNumber(): Int {
        val next = recordingCounter + 1
        recordingCounter = next
        return next
    }

    fun resetRecordingCounter() {
        recordingCounter = 0
    }
}
