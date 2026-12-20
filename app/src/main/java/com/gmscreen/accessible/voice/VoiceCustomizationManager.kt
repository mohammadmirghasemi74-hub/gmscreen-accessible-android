package com.gmscreen.accessible.voice

import android.content.Context
import com.gmscreen.accessible.data.model.Channel
import com.gmscreen.accessible.util.AppLogger
import com.gmscreen.accessible.util.I18n
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import java.io.File

data class VoiceAction(
    val id: String,
    val category: String,
    val title: String,
    val defaultPhrases: List<String>
)

object VoiceCustomizationManager {

    private const val TAG = "VoiceCustomization"

    private fun langSuffix(lang: String = I18n.currentLang()): String {
        return when (lang.lowercase().trim()) {
            I18n.LANG_EN -> "en"
            I18n.LANG_AR -> "ar"
            else -> "fa"
        }
    }

    private fun fileActions(lang: String = I18n.currentLang()) = "custom_voice_commands_${langSuffix(lang)}.json"
    private fun fileAliases(lang: String = I18n.currentLang()) = "custom_channel_aliases_${langSuffix(lang)}.json"
    private fun fileDisabled(lang: String = I18n.currentLang()) = "disabled_voice_actions_${langSuffix(lang)}.json"
    private fun fileSyncedIds(lang: String = I18n.currentLang()) = "synced_channel_ids_${langSuffix(lang)}.json"

    val DEFAULT_ACTIONS_FA = listOf(
        VoiceAction("tab_connection", "پیمایش سربرگ‌های برنامه", "رفتن به سربرگ اتصال به رسیور", listOf("سربرگ اتصال", "صفحه اتصال", "برو به اتصال", "بخش اتصال", "تب اتصال")),
        VoiceAction("tab_channels", "پیمایش سربرگ‌های برنامه", "رفتن به سربرگ کانال‌ها و پخش زنده", listOf("سربرگ کانال ها", "صفحه کانال ها", "برو به کانال ها", "لیست کانال ها", "لیست شبکه ها", "بخش کانال ها", "تب کانال ها")),
        VoiceAction("tab_remote", "پیمایش سربرگ‌های برنامه", "رفتن به سربرگ ریموت کنترل", listOf("سربرگ ریموت", "صفحه ریموت", "برو به ریموت", "کنترل رسیور", "بخش ریموت", "تب ریموت")),
        VoiceAction("tab_record", "پیمایش سربرگ‌های برنامه", "رفتن به سربرگ ضبط و PVR", listOf("سربرگ ضبط", "صفحه ضبط", "برو به ضبط", "بخش ضبط", "تب ضبط")),
        VoiceAction("tab_voice", "پیمایش سربرگ‌های برنامه", "رفتن به سربرگ فرامین صوتی", listOf("سربرگ صوتی", "صفحه صوتی", "برو به دستورات صوتی", "فرامین صوتی", "تب صوتی")),
        VoiceAction("tab_settings", "پیمایش سربرگ‌های برنامه", "رفتن به سربرگ تنظیمات و راهنما", listOf("سربرگ تنظیمات", "صفحه تنظیمات", "برو به تنظیمات", "بخش تنظیمات", "تب تنظیمات")),
        VoiceAction("tab_backup", "پیمایش سربرگ‌های برنامه", "رفتن به سربرگ بکاپ و پشتیبان‌گیری", listOf("سربرگ بکاپ", "صفحه بکاپ", "برو به بکاپ", "پشتیبان گیری", "تب بکاپ")),

        VoiceAction("power", "مدیریت پاور و استندبای", "روشن یا خاموش کردن رسیور (پاور)", listOf("خاموش کردن رسیور", "روشن کردن رسیور", "خاموش کردن", "روشن کردن", "پاور رسیور", "دکمه پاور", "پاور", "استندبای")),
        VoiceAction("restart_stb", "مدیریت پاور و استندبای", "راه‌اندازی مجدد (ری‌استارت) رسیور", listOf("ری استارت رسیور", "ری‌استارت رسیور", "راه‌اندازی مجدد رسیور", "ری‌استارت", "ری استارت", "ریستارت", "ریست رسیور", "ریبوت رسیور")),
        VoiceAction("sleep_timer", "مدیریت پاور و استندبای", "تنظیم تایمر خواب رسیور (Sleep Timer)", listOf("تایمر خواب", "اسلیپ", "تنظیم خواب رسیور")),

        VoiceAction("ch_next", "جابجایی و انتخاب کانال‌ها", "رفتن به کانال بعدی", listOf("کانال بعد", "کانال بعدی", "شبکه بعد", "شبکه بعدی", "برو کانال بعد")),
        VoiceAction("ch_prev", "جابجایی و انتخاب کانال‌ها", "رفتن به کانال قبلی", listOf("کانال قبل", "کانال قبلی", "شبکه قبل", "شبکه قبلی", "برو کانال قبل")),
        VoiceAction("jump_first_channel", "جابجایی و انتخاب کانال‌ها", "پرش به ابتدای لیست کانال‌ها (کانال اول)", listOf("کانال اول", "شبکه اول", "برو به کانال اول", "ابتدای لیست کانال ها", "اولین کانال")),
        VoiceAction("jump_last_channel", "جابجایی و انتخاب کانال‌ها", "پرش به انتهای لیست کانال‌ها (کانال آخر)", listOf("کانال آخر", "شبکه آخر", "برو به کانال آخر", "انتهای لیست کانال ها", "آخرین کانال")),
        VoiceAction("filter_satellites", "جابجایی و انتخاب کانال‌ها", "باز کردن منوی فیلتر ماهواره‌ها", listOf("فیلتر ماهواره", "انتخاب ماهواره", "ماهواره ها", "لیست ماهواره ها")),
        VoiceAction("recall", "جابجایی و انتخاب کانال‌ها", "بازگشت به کانال قبلی رسیور (Recall)", listOf("کانال قبل تر", "برگشت کانال", "ری‌کال")),
        VoiceAction("tv_mode", "جابجایی و انتخاب کانال‌ها", "تغییر حالت به تلویزیون", listOf("حالت تلویزیون", "شبکه تلویزیونی", "برو به تلویزیون", "کانال های تلویزیونی")),
        VoiceAction("radio_mode", "جابجایی و انتخاب کانال‌ها", "تغییر حالت به رادیو", listOf("حالت رادیو", "شبکه رادیویی", "برو به رادیو", "کانال های رادیویی")),
        VoiceAction("refresh_channels", "جابجایی و انتخاب کانال‌ها", "به‌روزرسانی و دریافت مجدد کانال‌ها", listOf("به روزرسانی شبکه ها", "تازه سازی کانال ها", "بروزرسانی لیست کانال ها")),
        VoiceAction("search_channels", "جابجایی و انتخاب کانال‌ها", "رفتن به کادر جستجوی کانال", listOf("جستجوی کانال", "یافتن کانال", "جستجوی شبکه")),

        VoiceAction("vol_up", "کنترل صدا و تصویر", "افزایش صدای رسیور", listOf("صدا زیاد", "صدای بیشتر", "افزایش صدا", "صدا بالا", "بلندتر", "صدا رو زیاد کن")),
        VoiceAction("vol_down", "کنترل صدا و تصویر", "کاهش صدای رسیور", listOf("صدا کم", "صدای کمتر", "کاهش صدا", "صدا پایین", "آهسته تر", "صدا رو کم کن")),
        VoiceAction("mute", "کنترل صدا و تصویر", "قطع یا وصل صدای رسیور (میوت)", listOf("قطع صدا", "وصل صدا", "بی صدا", "میوت", "حالت بی صدا")),
        VoiceAction("audio_track", "کنترل صدا و تصویر", "تغییر باند صدا و زبان فیلم", listOf("تغییر صدا", "باند صدا", "زبان فیلم", "تراک صوتی")),
        VoiceAction("subtitle", "کنترل صدا و تصویر", "روشن یا خاموش کردن زیرنویس شبکه", listOf("زیرنویس", "نمایش زیرنویس", "قطع زیرنویس")),

        VoiceAction("menu", "منوها و ابزارهای ریموت", "باز کردن منوی اصلی رسیور", listOf("منو", "منوی رسیور", "منوی اصلی")),
        VoiceAction("ok", "منوها و ابزارهای ریموت", "دکمه تأیید ریموت کنترل (OK)", listOf("دکمه تایید", "اوکی", "دکمه اوکی", "تایید")),
        VoiceAction("rcu_exit", "منوها و ابزارهای ریموت", "خروج و بستن پنجره‌ها (Exit)", listOf("خروج", "بستن پنجره", "برگشت")),
        VoiceAction("epg", "منوها و ابزارهای ریموت", "جدول و راهنمای برنامه‌ها (EPG)", listOf("ای پی جی", "جدول برنامه", "راهنمای برنامه")),
        VoiceAction("info", "منوها و ابزارهای ریموت", "اطلاعات و مشخصات برنامه در حال پخش (Info)", listOf("اینفو", "اطلاعات شبکه", "مشخصات برنامه", "اطلاعات کانال")),

        VoiceAction("red_btn", "دکمه‌های رنگی ریموت", "دکمه قرمز ریموت کنترل", listOf("دکمه قرمز", "کلید قرمز")),
        VoiceAction("green_btn", "دکمه‌های رنگی ریموت", "دکمه سبز ریموت کنترل", listOf("دکمه سبز", "کلید سبز")),
        VoiceAction("yellow_btn", "دکمه‌های رنگی ریموت", "دکمه زرد ریموت کنترل", listOf("دکمه زرد", "کلید زرد")),
        VoiceAction("blue_btn", "دکمه‌های رنگی ریموت", "دکمه آبی ریموت کنترل", listOf("دکمه آبی", "کلید آبی")),

        VoiceAction("rec_stb", "ضبط و پخش رسانه", "شروع یا توقف ضبط روی فلش رسیور", listOf("ضبط رسیور", "ضبط روی فلش", "شروع ضبط رسیور", "ضبط فلش")),
        VoiceAction("stop_stb_rec", "ضبط و پخش رسانه", "توقف ضبط روی فلش مموری رسیور", listOf("توقف ضبط رسیور", "قطع ضبط رسیور", "استپ ضبط رسیور", "توقف ضبط فلش")),
        VoiceAction("rec_phone_audio", "ضبط و پخش رسانه", "شروع ضبط صوتی کانال در گوشی", listOf("ضبط صوتی گوشی", "شروع ضبط صوتی", "ضبط صوتی کانال", "ضبط صدا در گوشی")),
        VoiceAction("rec_phone_video", "ضبط و پخش رسانه", "شروع ضبط تصویری کانال در گوشی", listOf("ضبط تصویری گوشی", "شروع ضبط تصویری", "ضبط تصویری کانال", "ضبط فیلم در گوشی")),
        VoiceAction("rec_phone", "ضبط و پخش رسانه", "شروع یا توقف ضبط در گوشی", listOf("ضبط گوشی", "شروع ضبط گوشی", "ضبط کانال")),
        VoiceAction("stop_phone_rec", "ضبط و پخش رسانه", "توقف ضبط در حافظه گوشی", listOf("توقف ضبط گوشی", "قطع ضبط گوشی", "استپ ضبط گوشی")),
        VoiceAction("audio_stream", "ضبط و پخش رسانه", "پخش زنده صوتی شبکه در گوشی", listOf("پخش صوتی", "پخش صدای کانال", "شنیدن صدای شبکه", "رادیو گوشی")),
        VoiceAction("stream", "ضبط و پخش رسانه", "پخش زنده تصویر در گوشی", listOf("پخش زنده", "شروع پخش", "پخش تصویر", "استریم", "پخش زنده تصویر")),
        VoiceAction("stop_stream", "ضبط و پخش رسانه", "توقف و بستن پخش زنده", listOf("توقف پخش", "قطع پخش", "بستن پخش", "استپ پخش")),
        VoiceAction("open_rec", "ضبط و پخش رسانه", "باز کردن لیست فایل‌های ضبط شده", listOf("فایل های ضبط شده", "آرشیو ضبط", "لیست ضبط", "پوشه ضبط")),
        VoiceAction("open_stb_files", "ضبط و پخش رسانه", "مشاهده لیست فایل‌های ضبط شده فلش رسیور", listOf("فایل های فلش", "ضبط های رسیور", "لیست ضبط رسیور")),
        VoiceAction("add_timer", "ضبط و پخش رسانه", "تعریف زمان‌بندی جدید برای ضبط خودکار", listOf("زمان بندی جدید", "تایمر ضبط", "زمان بندی ضبط")),
        VoiceAction("reset_counter", "ضبط و پخش رسانه", "صفر کردن شمارنده فایل‌های ضبط", listOf("صفر کردن شمارنده", "ریست شمارنده ضبط")),

        VoiceAction("status", "ابزارهای هوشمند", "اعلام وضعیت رسیور، ضبط و پخش", listOf("وضعیت رسیور", "گزارش وضعیت", "وضعیت برنامه")),
        VoiceAction("minimize_app", "ابزارهای هوشمند", "اجرا در پس‌زمینه (فعال ماندن)", listOf("اجرا در پس زمینه", "برو به پس زمینه", "پس زمینه")),
        VoiceAction("close_app", "ابزارهای هوشمند", "بستن و خروج کامل از برنامه", listOf("بستن برنامه", "خروج از برنامه", "خروج کامل")),
        VoiceAction("open_settings", "ابزارهای هوشمند", "ورود به بخش تنظیمات", listOf("تنظیمات", "تنظیمات برنامه", "بخش تنظیمات")),
        VoiceAction("open_manual", "ابزارهای هوشمند", "کتابچه راهنمای جامع کاربری", listOf("کتابچه راهنما", "راهنمای نرم افزار", "راهنمای کاربری")),
        VoiceAction("open_voice_help", "ابزارهای هوشمند", "راهنمای فرامین صوتی", listOf("راهنمای صوتی", "فرامین صوتی", "دستورات صوتی")),
        VoiceAction("open_stb_info", "ابزارهای هوشمند", "مشخصات سخت‌افزاری و مدل رسیور", listOf("مشخصات رسیور", "اطلاعات دستگاه", "مدل رسیور")),
        VoiceAction("lang_fa", "ابزارهای هوشمند", "تغییر زبان برنامه به فارسی", listOf("زبان برنامه فارسی", "زبان فارسی", "تغییر زبان به فارسی")),
        VoiceAction("lang_en", "ابزارهای هوشمند", "تغییر زبان برنامه به انگلیسی", listOf("زبان برنامه انگلیسی", "زبان انگلیسی", "تغییر زبان به انگلیسی")),
        VoiceAction("lang_ar", "ابزارهای هوشمند", "تغییر زبان برنامه به عربی", listOf("زبان برنامه عربی", "زبان عربی", "تغییر زبان به عربی"))
    )

    val DEFAULT_ACTIONS_EN = listOf(
        VoiceAction("tab_connection", "Tab Navigation", "Go to Connection Tab", listOf("connection tab", "connect tab", "go to connection")),
        VoiceAction("tab_channels", "Tab Navigation", "Go to Channels Tab", listOf("channels tab", "channel list", "go to channels")),
        VoiceAction("tab_remote", "Tab Navigation", "Go to Remote Control Tab", listOf("remote tab", "remote control", "go to remote")),
        VoiceAction("tab_record", "Tab Navigation", "Go to Recording & PVR Tab", listOf("recording tab", "timers tab", "go to recording")),
        VoiceAction("tab_voice", "Tab Navigation", "Go to Voice AI Tab", listOf("voice tab", "voice control", "go to voice")),
        VoiceAction("tab_settings", "Tab Navigation", "Go to Settings Tab", listOf("settings tab", "preferences", "go to settings")),
        VoiceAction("tab_backup", "Tab Navigation", "Go to Backup & Playlists Tab", listOf("backup tab", "playlists tab", "go to backup")),

        VoiceAction("power", "Power & Standby", "Power On / Standby Receiver", listOf("power off", "power on", "turn off receiver", "turn on receiver", "standby", "power")),
        VoiceAction("restart_stb", "Power & Standby", "Restart / Reboot Receiver", listOf("restart receiver", "reboot receiver", "reboot stb", "restart stb")),
        VoiceAction("sleep_timer", "Power & Standby", "Sleep Timer Settings", listOf("sleep timer", "receiver sleep")),

        VoiceAction("ch_next", "Channel Navigation", "Switch to Next Channel", listOf("next channel", "channel up", "channel next")),
        VoiceAction("ch_prev", "Channel Navigation", "Switch to Previous Channel", listOf("previous channel", "channel down", "prev channel", "channel back")),
        VoiceAction("jump_first_channel", "Channel Navigation", "Jump to First Channel", listOf("first channel", "top of list", "jump to first")),
        VoiceAction("jump_last_channel", "Channel Navigation", "Jump to Last Channel", listOf("last channel", "end of list", "jump to last")),
        VoiceAction("filter_satellites", "Channel Navigation", "Open Satellite Filter", listOf("filter satellite", "select satellite", "satellites list")),
        VoiceAction("recall", "Channel Navigation", "Recall Previous Channel", listOf("recall", "last watched channel", "previous watched")),
        VoiceAction("tv_mode", "Channel Navigation", "Switch to TV Mode", listOf("tv mode", "television channels", "switch to tv")),
        VoiceAction("radio_mode", "Channel Navigation", "Switch to Radio Mode", listOf("radio mode", "radio channels", "switch to radio")),
        VoiceAction("refresh_channels", "Channel Navigation", "Refresh Receiver Channels", listOf("refresh channels", "reload channels", "update channels")),
        VoiceAction("search_channels", "Channel Navigation", "Search Channels", listOf("search channels", "find channel")),

        VoiceAction("vol_up", "Audio & Picture", "Increase Receiver Volume", listOf("volume up", "turn up volume", "louder", "increase volume")),
        VoiceAction("vol_down", "Audio & Picture", "Decrease Receiver Volume", listOf("volume down", "turn down volume", "quieter", "decrease volume")),
        VoiceAction("mute", "Audio & Picture", "Mute / Unmute Receiver", listOf("mute", "unmute", "mute tv", "silence audio")),
        VoiceAction("audio_track", "Audio & Picture", "Change Audio Track", listOf("audio track", "change audio language", "soundtrack")),
        VoiceAction("subtitle", "Audio & Picture", "Toggle Subtitles", listOf("subtitles", "toggle subtitles")),

        VoiceAction("menu", "Remote Menus & Tools", "Open Receiver Menu", listOf("menu", "main menu", "receiver menu")),
        VoiceAction("ok", "Remote Menus & Tools", "Press OK / Confirm", listOf("ok", "press ok", "confirm")),
        VoiceAction("rcu_exit", "Remote Menus & Tools", "Exit Menu (Exit)", listOf("exit", "exit menu", "close menu")),
        VoiceAction("epg", "Remote Menus & Tools", "Open Program Guide (EPG)", listOf("epg", "program guide", "tv guide")),
        VoiceAction("info", "Remote Menus & Tools", "Show Channel Info", listOf("channel info", "program info", "info")),

        VoiceAction("red_btn", "Remote Color Keys", "Red Key", listOf("red button", "red key")),
        VoiceAction("green_btn", "Remote Color Keys", "Green Key", listOf("green button", "green key")),
        VoiceAction("yellow_btn", "Remote Color Keys", "Yellow Key", listOf("yellow button", "yellow key")),
        VoiceAction("blue_btn", "Remote Color Keys", "Blue Key", listOf("blue button", "blue key")),

        VoiceAction("rec_stb", "Recording & Media", "Start / Stop USB Recording on STB", listOf("record on usb", "usb record", "record on receiver", "stb record")),
        VoiceAction("stop_stb_rec", "Recording & Media", "Stop STB USB Recording", listOf("stop usb recording", "stop receiver recording")),
        VoiceAction("rec_phone_audio", "Recording & Media", "Start Audio Recording (MP3)", listOf("start audio record", "record audio", "audio record")),
        VoiceAction("rec_phone_video", "Recording & Media", "Start Video Recording (MP4)", listOf("start video record", "start record video", "record video", "start recording")),
        VoiceAction("rec_phone", "Recording & Media", "Start / Stop Phone Recording", listOf("record on phone", "phone record")),
        VoiceAction("stop_phone_rec", "Recording & Media", "Stop Phone Recording", listOf("stop recording", "stop video recording", "stop audio recording", "stop phone recording")),
        VoiceAction("audio_stream", "Recording & Media", "Play Live Audio Stream", listOf("play audio", "audio stream", "audio mode")),
        VoiceAction("stream", "Recording & Media", "Play Live Video Stream", listOf("play live", "live stream", "start playback", "watch live", "stream")),
        VoiceAction("stop_stream", "Recording & Media", "Stop Live Playback", listOf("stop playback", "stop streaming", "close player")),
        VoiceAction("open_rec", "Recording & Media", "Open Recorded Files", listOf("open recordings", "recorded files", "recordings folder")),
        VoiceAction("open_stb_files", "Recording & Media", "Open Receiver USB Files", listOf("receiver usb files", "usb recordings")),
        VoiceAction("add_timer", "Recording & Media", "Add Scheduled Recording Timer", listOf("add timer", "schedule recording", "new timer")),
        VoiceAction("reset_counter", "Recording & Media", "Reset Recording Counter", listOf("reset recording counter")),

        VoiceAction("status", "Smart Tools & App", "Announce Receiver Status", listOf("receiver status", "status", "check status")),
        VoiceAction("minimize_app", "Smart Tools & App", "Run in Background", listOf("run in background", "minimize app")),
        VoiceAction("close_app", "Smart Tools & App", "Exit Application", listOf("close app", "exit application", "quit app")),
        VoiceAction("open_settings", "Smart Tools & App", "Open Settings", listOf("open settings", "settings")),
        VoiceAction("open_manual", "Smart Tools & App", "Open User Manual", listOf("user manual", "open help", "help manual")),
        VoiceAction("open_voice_help", "Smart Tools & App", "Open Voice Commands Guide", listOf("voice guide", "voice help")),
        VoiceAction("open_stb_info", "Smart Tools & App", "Receiver Hardware Info", listOf("receiver info", "stb info", "hardware info")),
        VoiceAction("lang_fa", "Smart Tools & App", "Switch App Language to Persian", listOf("persian language", "switch to persian", "farsi language")),
        VoiceAction("lang_en", "Smart Tools & App", "Switch App Language to English", listOf("english language", "switch to english")),
        VoiceAction("lang_ar", "Smart Tools & App", "Switch App Language to Arabic", listOf("arabic language", "switch to arabic"))
    )

    val DEFAULT_ACTIONS_AR = listOf(
        VoiceAction("tab_connection", "التنقل بين التبويبات", "الانتقال إلى تبويب الاتصال", listOf("تبويب الاتصال", "صفحة الاتصال", "افتح الاتصال")),
        VoiceAction("tab_channels", "التنقل بين التبويبات", "الانتقال إلى تبويب القنوات", listOf("تبويب القنوات", "قائمة القنوات", "افتح القنوات")),
        VoiceAction("tab_remote", "التنقل بين التبويبات", "الانتقال إلى تبويب الريموت", listOf("تبويب الريموت", "الريموت كنترول", "افتح الريموت")),
        VoiceAction("tab_record", "التنقل بين التبويبات", "الانتقال إلى تبويب التسجيل", listOf("تبويب التسجيل", "صفحة التسجيل", "افتح التسجيل")),
        VoiceAction("tab_voice", "التنقل بين التبويبات", "الانتقال إلى تبويب الأوامر الصوتية", listOf("تبويب الصوت", "الأوامر الصوتية")),
        VoiceAction("tab_settings", "التنقل بين التبويبات", "الانتقال إلى تبويب الإعدادات", listOf("تبويب الإعدادات", "صفحة الإعدادات", "افتح الإعدادات")),
        VoiceAction("tab_backup", "التنقل بين التبويبات", "الانتقال إلى تبويب النسخ الاحتياطي", listOf("تبويب النسخ الاحتياطي", "قوائم التشغيل")),

        VoiceAction("power", "الطاقة والاستعداد", "تشغيل أو إطفاء الرسيفر", listOf("اطفئ الرسيفر", "شغل الرسيفر", "ايقاف الرسيفر", "زر الطاقة", "طاقة الرسيفر")),
        VoiceAction("restart_stb", "الطاقة والاستعداد", "إعادة تشغيل الرسيفر", listOf("اعادة تشغيل الرسيفر", "رسترت الرسيفر", "اعادة التشغيل")),
        VoiceAction("sleep_timer", "الطاقة والاستعداد", "مؤقت النوم", listOf("مؤقت النوم", "النوم التلقائي")),

        VoiceAction("ch_next", "التنقل بين القنوات", "القناة التالية", listOf("القناة التالية", "قناة تالية", "القناة القادمة")),
        VoiceAction("ch_prev", "التنقل بين القنوات", "القناة السابقة", listOf("القناة السابقة", "قناة سابقة", "ارجع قناة")),
        VoiceAction("jump_first_channel", "التنقل بين القنوات", "الانتقال لأول قناة", listOf("اول قناة", "بداية القنوات", "القناة الاولى")),
        VoiceAction("jump_last_channel", "التنقل بين القنوات", "الانتقال لآخر قناة", listOf("اخر قناة", "نهاية القنوات", "القناة الاخيرة")),
        VoiceAction("filter_satellites", "التنقل بين القنوات", "تصفية الأقمار الصناعية", listOf("الاقمار الصناعية", "اختر قمر")),
        VoiceAction("recall", "التنقل بين القنوات", "العودة للقناة السابقة (Recall)", listOf("رجوع للقناة", "القناة السابقة السابقة")),
        VoiceAction("tv_mode", "التنقل بين القنوات", "التحويل إلى وضع التلفاز", listOf("وضع التلفاز", "قنوات التلفاز", "التلفزيون")),
        VoiceAction("radio_mode", "التنقل بين القنوات", "التحويل إلى وضع الراديو", listOf("وضع الراديو", "قنوات الراديو", "الراديو")),
        VoiceAction("refresh_channels", "التنقل بين القنوات", "تحديث قائمة القنوات", listOf("تحديث القنوات", "تحديث القائمة")),
        VoiceAction("search_channels", "التنقل بين القنوات", "البحث عن قناة", listOf("بحث عن قناة", "ابحث عن قناة")),

        VoiceAction("vol_up", "الصوت والصورة", "رفع مستوى الصوت", listOf("ارفع الصوت", "زيد الصوت", "اعلي الصوت", "رفع الصوت")),
        VoiceAction("vol_down", "الصوت والصورة", "خفض مستوى الصوت", listOf("اخفض الصوت", "نقص الصوت", "وطي الصوت", "خفض الصوت")),
        VoiceAction("mute", "الصوت والصورة", "كتم أو تشغيل الصوت", listOf("اكتم الصوت", "كتم الصوت", "اسكت الصوت", "شغل الصوت")),
        VoiceAction("audio_track", "الصوت والصورة", "تغيير مسار الصوت", listOf("مسار الصوت", "لغة الصوت")),
        VoiceAction("subtitle", "الصوت والصورة", "تفعيل أو إيقاف الترجمة", listOf("الترجمة", "تشغيل الترجمة")),

        VoiceAction("menu", "قوائم الريموت", "فتح قائمة الرسيفر", listOf("القائمة", "قائمة الرسيفر", "منيو")),
        VoiceAction("ok", "قوائم الريموت", "زر موافق (OK)", listOf("موافق", "تأكيد", "اضغط موافق")),
        VoiceAction("rcu_exit", "قوائم الريموت", "خروج من القائمة (Exit)", listOf("خروج", "اغلاق القائمة")),
        VoiceAction("epg", "قوائم الريموت", "دليل البرامج (EPG)", listOf("دليل البرامج", "جدول البرامج")),
        VoiceAction("info", "قوائم الريموت", "معلومات القناة والبرنامج", listOf("معلومات القناة", "تفاصيل القناة")),

        VoiceAction("red_btn", "الأزرار الملونة", "الزر الأحمر", listOf("الزر الاحمر")),
        VoiceAction("green_btn", "الأزرار الملونة", "الزر الأخضر", listOf("الزر الاخضر")),
        VoiceAction("yellow_btn", "الأزرار الملونة", "الزر الأصفر", listOf("الزر الاصفر")),
        VoiceAction("blue_btn", "الأزرار الملونة", "الزر الأزرق", listOf("الزر الازرق")),

        VoiceAction("rec_stb", "التسجيل والوسائط", "التسجيل على فلاشة الرسيفر", listOf("سجل على الفلاشة", "تسجيل الفلاشة", "ابدأ تسجيل الفلاشة")),
        VoiceAction("stop_stb_rec", "التسجيل والوسائط", "إيقاف التسجيل على فلاشة الرسيفر", listOf("ايقاف تسجيل الفلاشة", "اوقف تسجيل الرسيفر")),
        VoiceAction("rec_phone_audio", "التسجيل والوسائط", "بدء التسجيل الصوتي (MP3)", listOf("ابدأ تسجيل صوت", "تسجيل صوتي", "سجل صوت")),
        VoiceAction("rec_phone_video", "التسجيل والوسائط", "بدء تسجيل فيديو (MP4)", listOf("ابدأ تسجيل فيديو", "تسجيل فيديو", "سجل فيديو")),
        VoiceAction("rec_phone", "التسجيل والوسائط", "بدء التسجيل على الهاتف", listOf("سجل على الهاتف", "تسجيل الهاتف")),
        VoiceAction("stop_phone_rec", "التسجيل والوسائط", "إيقاف التسجيل على الهاتف", listOf("ايقاف التسجيل", "اوقف التسجيل", "انهي التسجيل")),
        VoiceAction("audio_stream", "التسجيل والوسائط", "تشغيل البث الصوتي فقط", listOf("تشغيل صوتي", "بث صوتي", "اسمع القناة")),
        VoiceAction("stream", "التسجيل والوسائط", "تشغيل البث المباشر", listOf("بث مباشر", "تشغيل مباشر", "شغل البث")),
        VoiceAction("stop_stream", "التسجيل والوسائط", "إيقاف البث المباشر", listOf("ايقاف التشغيل", "اوقف البث", "اغلاق المشغل")),
        VoiceAction("open_rec", "التسجيل والوسائط", "فتح الملفات المسجلة", listOf("الملفات المسجلة", "التسجيلات")),
        VoiceAction("open_stb_files", "التسجيل والوسائط", "ملفات فلاشة الرسيفر", listOf("ملفات الفلاشة")),
        VoiceAction("add_timer", "التسجيل والوسائط", "إضافة مؤقت تسجيل جديد", listOf("مؤقت جديد", "جدولة تسجيل")),
        VoiceAction("reset_counter", "التسجيل والوسائط", "تصفير عداد التسجيلات", listOf("تصفير العداد")),

        VoiceAction("status", "أدوات ذكية", "قراءة حالة الرسيفر والتسجيل", listOf("حالة الرسيفر", "تقرير الحالة")),
        VoiceAction("minimize_app", "أدوات ذكية", "تشغيل في الخلفية", listOf("تشغيل في الخلفية", "الخلفية")),
        VoiceAction("close_app", "أدوات ذكية", "إغلاق التطبيق بالكامل", listOf("اغلاق التطبيق", "خروج نهائي")),
        VoiceAction("open_settings", "أدوات ذكية", "فتح الإعدادات", listOf("الإعدادات", "افتح الإعدادات")),
        VoiceAction("open_manual", "أدوات ذكية", "دليل الاستخدام الشامل", listOf("دليل الاستخدام", "المساعدة")),
        VoiceAction("open_voice_help", "أدوات ذكية", "دليل الأوامر الصوتية", listOf("دليل الصوت", "قائمة الأوامر الصوتية")),
        VoiceAction("open_stb_info", "أدوات ذكية", "معلومات ومواصفات الرسيفر", listOf("معلومات الرسيفر", "طراز الرسيفر")),
        VoiceAction("lang_fa", "أدوات ذكية", "تغيير لغة التطبيق إلى الفارسية", listOf("اللغة الفارسية", "تغيير اللغة للفارسية")),
        VoiceAction("lang_en", "أدوات ذكية", "تغيير لغة التطبيق إلى الإنجليزية", listOf("اللغة الإنجليزية", "تغيير اللغة للإنجليزية")),
        VoiceAction("lang_ar", "أدوات ذكية", "تغيير لغة التطبيق إلى العربية", listOf("اللغة العربية", "تغيير اللغة للعربية"))
    )

    val DEFAULT_ACTIONS: List<VoiceAction>
        get() = when (I18n.currentLang()) {
            I18n.LANG_EN -> DEFAULT_ACTIONS_EN
            I18n.LANG_AR -> DEFAULT_ACTIONS_AR
            else -> DEFAULT_ACTIONS_FA
        }

    private var activeLangLoaded: String? = null
    private val customActionsMap = java.util.concurrent.ConcurrentHashMap<String, List<String>>()
    private val customChannelAliasesMap = java.util.concurrent.ConcurrentHashMap<String, MutableList<String>>()
    private val disabledActionsSet = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
    private val syncedChannelIds = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
    private val manuallySyncedIds = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
    private val normalizedTextCache = java.util.concurrent.ConcurrentHashMap<String, String>()

    private fun cachedNormalize(text: String): String {
        normalizedTextCache[text]?.let { return it }
        if (normalizedTextCache.size > 15000) normalizedTextCache.clear()
        val norm = ChannelMatcher.normalizeText(text)
        normalizedTextCache[text] = norm
        return norm
    }

    fun init(context: Context) {
        val cur = langSuffix()
        if (activeLangLoaded != cur) {
            reloadForLanguage(context)
        }
    }

    @Synchronized
    fun reloadForLanguage(context: Context) {
        val cur = langSuffix()
        customActionsMap.clear()
        customChannelAliasesMap.clear()
        disabledActionsSet.clear()
        syncedChannelIds.clear()
        manuallySyncedIds.clear()

        if (cur == "fa") {
            migrateLegacyPersianFilesIfNeeded(context)
        }

        loadCustomActions(context, cur)
        loadChannelAliases(context, cur)
        loadDisabledActions(context, cur)
        loadSyncedChannelIds(context, cur)
        activeLangLoaded = cur
    }

    private fun migrateLegacyPersianFilesIfNeeded(context: Context) {
        val pairs = listOf(
            "custom_voice_commands.json" to fileActions("fa"),
            "custom_channel_aliases.json" to fileAliases("fa"),
            "disabled_voice_actions.json" to fileDisabled("fa"),
            "synced_channel_ids.json" to fileSyncedIds("fa")
        )
        for ((oldName, newName) in pairs) {
            val oldF = File(context.filesDir, oldName)
            val newF = File(context.filesDir, newName)
            if (oldF.exists() && !newF.exists()) {
                try {
                    oldF.copyTo(newF, overwrite = false)
                } catch (_: Exception) {}
            }
        }
    }

    private fun ensureLoaded(context: Context?) {
        val cur = langSuffix()
        if (activeLangLoaded != cur && context != null) {
            reloadForLanguage(context)
        }
    }

    private fun loadCustomActions(context: Context, lang: String) {
        try {
            val file = File(context.filesDir, fileActions(lang))
            if (file.exists()) {
                val json = file.readText()
                val type = object : TypeToken<Map<String, List<String>>>() {}.type
                val map: Map<String, List<String>>? = Gson().fromJson(json, type)
                if (map != null) customActionsMap.putAll(map)
            }
        } catch (e: Exception) {
            AppLogger.e(TAG, "Error loading custom voice actions ($lang): ${e.message}")
        }
    }

    fun saveCustomActions(context: Context) {
        try {
            val lang = activeLangLoaded ?: langSuffix()
            val file = File(context.filesDir, fileActions(lang))
            file.writeText(Gson().toJson(customActionsMap))
        } catch (e: Exception) {
            AppLogger.e(TAG, "Error saving custom voice actions: ${e.message}")
        }
    }

    private fun loadDisabledActions(context: Context, lang: String) {
        try {
            val file = File(context.filesDir, fileDisabled(lang))
            if (file.exists()) {
                val json = file.readText()
                val type = object : TypeToken<Set<String>>() {}.type
                val set: Set<String>? = Gson().fromJson(json, type)
                if (set != null) disabledActionsSet.addAll(set)
            }
        } catch (e: Exception) {
            AppLogger.e(TAG, "Error loading disabled actions ($lang): ${e.message}")
        }
    }

    private fun saveDisabledActions(context: Context) {
        try {
            val lang = activeLangLoaded ?: langSuffix()
            val file = File(context.filesDir, fileDisabled(lang))
            file.writeText(Gson().toJson(disabledActionsSet))
        } catch (e: Exception) {
            AppLogger.e(TAG, "Error saving disabled actions: ${e.message}")
        }
    }

    fun isActionEnabled(actionId: String): Boolean = !disabledActionsSet.contains(actionId)

    fun setActionEnabled(context: Context, actionId: String, enabled: Boolean) {
        ensureLoaded(context)
        if (enabled) disabledActionsSet.remove(actionId) else disabledActionsSet.add(actionId)
        saveDisabledActions(context)
    }

    fun toggleAction(context: Context, actionId: String): Boolean {
        val newState = !isActionEnabled(actionId)
        setActionEnabled(context, actionId, newState)
        return newState
    }

    private fun loadSyncedChannelIds(context: Context, lang: String) {
        try {
            val file = File(context.filesDir, fileSyncedIds(lang))
            if (file.exists()) {
                val json = file.readText()
                val type = object : TypeToken<Set<String>>() {}.type
                val set: Set<String>? = Gson().fromJson(json, type)
                if (set != null) syncedChannelIds.addAll(set)
            }
        } catch (e: Exception) {
            AppLogger.e(TAG, "Error loading synced channel IDs ($lang): ${e.message}")
        }
    }

    private fun saveSyncedChannelIds(context: Context) {
        try {
            val lang = activeLangLoaded ?: langSuffix()
            val file = File(context.filesDir, fileSyncedIds(lang))
            file.writeText(Gson().toJson(syncedChannelIds))
        } catch (e: Exception) {
            AppLogger.e(TAG, "Error saving synced channel IDs: ${e.message}")
        }
    }

    private fun loadChannelAliases(context: Context, lang: String) {
        try {
            val file = File(context.filesDir, fileAliases(lang))
            if (file.exists()) {
                val json = file.readText()
                val type = object : TypeToken<Map<String, List<String>>>() {}.type
                val map: Map<String, List<String>>? = Gson().fromJson(json, type)
                if (map != null) {
                    for ((k, v) in map) {
                        customChannelAliasesMap[k] = java.util.Collections.synchronizedList(v.toMutableList())
                    }
                }
            }
        } catch (e: Exception) {
            AppLogger.e(TAG, "Error loading custom channel aliases ($lang): ${e.message}")
        }
    }

    fun saveChannelAliases(context: Context) {
        try {
            val lang = activeLangLoaded ?: langSuffix()
            val file = File(context.filesDir, fileAliases(lang))
            val snapshot = customChannelAliasesMap.entries.associate { (k, v) ->
                k to synchronized(v) { v.toList() }
            }
            file.writeText(Gson().toJson(snapshot))
        } catch (e: Exception) {
            AppLogger.e(TAG, "Error saving custom channel aliases: ${e.message}")
        }
    }

    fun getEffectivePhrases(actionId: String): List<String> {
        val custom = customActionsMap[actionId]
        if (custom != null) return custom
        return DEFAULT_ACTIONS.find { it.id == actionId }?.defaultPhrases ?: emptyList()
    }

    fun setPhrases(context: Context, actionId: String, phrases: List<String>) {
        ensureLoaded(context)
        customActionsMap[actionId] = phrases.map { it.trim() }.filter { it.isNotBlank() }
        saveCustomActions(context)
    }

    fun addPhrase(context: Context, actionId: String, phrase: String) {
        ensureLoaded(context)
        val current = getEffectivePhrases(actionId).toMutableList()
        val clean = phrase.trim()
        if (clean.isNotBlank() && !current.contains(clean)) {
            current.add(clean)
            setPhrases(context, actionId, current)
        }
    }

    fun removePhrase(context: Context, actionId: String, phrase: String) {
        ensureLoaded(context)
        val current = getEffectivePhrases(actionId).toMutableList()
        current.remove(phrase.trim())
        setPhrases(context, actionId, current)
    }

    fun resetAction(context: Context, actionId: String) {
        ensureLoaded(context)
        customActionsMap.remove(actionId)
        disabledActionsSet.remove(actionId)
        saveCustomActions(context)
        saveDisabledActions(context)
    }

    fun resetAllActions(context: Context) {
        ensureLoaded(context)
        customActionsMap.clear()
        disabledActionsSet.clear()
        saveCustomActions(context)
        saveDisabledActions(context)
    }

    fun getChannelAliasesMap(): Map<String, List<String>> = customChannelAliasesMap

    fun addChannelAlias(context: Context, serviceId: String, alias: String) {
        ensureLoaded(context)
        val list = customChannelAliasesMap.getOrPut(serviceId) {
            java.util.Collections.synchronizedList(mutableListOf())
        }
        val clean = alias.trim()
        synchronized(list) {
            if (clean.isNotBlank() && !list.contains(clean)) {
                list.add(clean)
                saveChannelAliases(context)
            }
        }
    }

    fun removeChannelAlias(context: Context, serviceId: String, alias: String) {
        ensureLoaded(context)
        val list = customChannelAliasesMap[serviceId]
        if (list != null) {
            list.remove(alias.trim())
            if (list.isEmpty()) customChannelAliasesMap.remove(serviceId)
            saveChannelAliases(context)
        }
    }

    fun resetAllChannelAliases(context: Context) {
        ensureLoaded(context)
        customChannelAliasesMap.clear()
        syncedChannelIds.clear()
        saveChannelAliases(context)
        saveSyncedChannelIds(context)
    }

    private fun updateChannelNumberAliases(channel: Channel, lang: String) {
        val list = customChannelAliasesMap[channel.serviceId] ?: return
        val regex = Regex("^(?:کانال|شبکه|channel|ch|قناة)\\s+\\d+$", RegexOption.IGNORE_CASE)
        list.removeAll { regex.matches(it.trim()) }
        if (channel.realChannelNum > 0) {
            val pairs = when (lang) {
                "en" -> listOf("channel ${channel.realChannelNum}", "ch ${channel.realChannelNum}")
                "ar" -> listOf("قناة ${channel.realChannelNum}")
                else -> listOf("کانال ${channel.realChannelNum}", "شبکه ${channel.realChannelNum}")
            }
            for (p in pairs) {
                if (!list.contains(p)) list.add(p)
            }
        }
    }

    /**
     * Auto-indexes up to 5,000+ channels cleanly into the active language's isolated vocabulary.
     */
    @Synchronized
    fun autoIndexChannels(context: Context, channels: List<Channel>) {
        if (channels.isEmpty()) return
        ensureLoaded(context)
        val lang = activeLangLoaded ?: langSuffix()
        var changed = false
        val limited = if (channels.size > 6000) channels.take(6000) else channels
        val currentIds = HashSet<String>(limited.size)

        for (ch in limited) {
            currentIds.add(ch.serviceId)
            val list = customChannelAliasesMap.getOrPut(ch.serviceId) {
                java.util.Collections.synchronizedList(mutableListOf())
            }
            synchronized(list) {
                if (!syncedChannelIds.contains(ch.serviceId)) {
                    syncedChannelIds.add(ch.serviceId)
                    val generated = generateDefaultAliases(ch, lang)
                    for (a in generated) {
                        if (!list.contains(a)) list.add(a)
                    }
                    changed = true
                } else {
                    updateChannelNumberAliases(ch, lang)
                    changed = true
                }
            }
        }

        val removed = syncedChannelIds.filter { !currentIds.contains(it) }
        if (removed.isNotEmpty()) {
            for (id in removed) {
                syncedChannelIds.remove(id)
                customChannelAliasesMap.remove(id)
                manuallySyncedIds.remove(id)
            }
            changed = true
        }

        if (changed) {
            saveChannelAliases(context)
            saveSyncedChannelIds(context)
            AppLogger.i(TAG, "Auto-indexed ${limited.size} channels for [$lang]")
        }
    }

    @Synchronized
    fun syncChannelsWithVoice(context: Context, channels: List<Channel>): Pair<Int, Int> {
        ensureLoaded(context)
        val lang = activeLangLoaded ?: langSuffix()
        var newChannelsCount = 0
        val limited = if (channels.size > 6000) channels.take(6000) else channels
        val currentIds = HashSet<String>(limited.size)

        for (channel in limited) {
            currentIds.add(channel.serviceId)
            if (!manuallySyncedIds.contains(channel.serviceId)) {
                newChannelsCount++
                manuallySyncedIds.add(channel.serviceId)
            }
            syncedChannelIds.add(channel.serviceId)
            val list = customChannelAliasesMap.getOrPut(channel.serviceId) { mutableListOf() }
            val generated = generateDefaultAliases(channel, lang)
            for (a in generated) {
                if (!list.contains(a)) list.add(a)
            }
            updateChannelNumberAliases(channel, lang)
        }

        val removed = syncedChannelIds.filter { !currentIds.contains(it) }
        for (id in removed) {
            syncedChannelIds.remove(id)
            customChannelAliasesMap.remove(id)
            manuallySyncedIds.remove(id)
        }

        saveChannelAliases(context)
        saveSyncedChannelIds(context)
        AppLogger.i(TAG, "Manual sync [$lang]: $newChannelsCount new among ${limited.size} channels")
        return Pair(newChannelsCount, limited.size)
    }

    private fun generateDefaultAliases(channel: Channel, lang: String): List<String> {
        val aliases = mutableListOf<String>()
        val raw = channel.serviceName.trim()
        if (raw.isBlank()) return aliases
        val cleaned = raw.replace(Regex("(?i)\\b(hd|sd|4k|fhd|hevc|uhd)\\b"), "").trim()

        when (lang) {
            "en" -> {
                aliases.add(raw)
                val type = if (channel.isRadio) "radio" else "tv"
                aliases.add("channel $raw")
                if (cleaned.isNotBlank() && cleaned != raw) {
                    aliases.add(cleaned)
                    aliases.add("channel $cleaned")
                    aliases.add("$type $cleaned")
                }
                if (channel.realChannelNum > 0) {
                    aliases.add("channel ${channel.realChannelNum}")
                    aliases.add("ch ${channel.realChannelNum}")
                }
            }
            "ar" -> {
                aliases.add(raw)
                val type = if (channel.isRadio) "راديو" else "قناة"
                aliases.add("$type $raw")
                if (cleaned.isNotBlank() && cleaned != raw) {
                    aliases.add(cleaned)
                    aliases.add("$type $cleaned")
                }
                if (channel.realChannelNum > 0) {
                    aliases.add("قناة ${channel.realChannelNum}")
                }
                val lower = cleaned.lowercase()
                if (lower.contains("jazeera")) aliases.add("الجزيرة")
                if (lower.contains("arabiya")) aliases.add("العربية")
                if (lower.contains("bbc")) aliases.add("بي بي سي")
                if (lower.contains("mbc")) aliases.add("ام بي سي")
                if (lower.contains("iran") && lower.contains("int")) aliases.add("ايران انترناشونال")
            }
            else -> {
                aliases.add(raw)
                val type = if (channel.isRadio) "رادیو" else "شبکه"
                aliases.add("$type $raw")
                aliases.add("کانال $raw")
                if (cleaned.isNotBlank() && cleaned != raw) {
                    aliases.add(cleaned)
                    aliases.add("$type $cleaned")
                    aliases.add("کانال $cleaned")
                }
                if (channel.realChannelNum > 0) {
                    aliases.add("کانال ${channel.realChannelNum}")
                    aliases.add("شبکه ${channel.realChannelNum}")
                }
                val lower = cleaned.lowercase()
                if (lower.contains("gem")) {
                    val sub = lower.replace("gem", "").trim()
                    if (sub.isNotBlank()) {
                        aliases.add("جم $sub")
                        aliases.add("شبکه جم $sub")
                    } else {
                        aliases.add("جم")
                        aliases.add("شبکه جم")
                        aliases.add("جم تیوی")
                    }
                } else if (lower.contains("persiana")) {
                    val sub = lower.replace("persiana", "").trim()
                    if (sub.isNotBlank()) {
                        aliases.add("پرشیانا $sub")
                        aliases.add("شبکه پرشیانا $sub")
                    } else {
                        aliases.add("پرشیانا")
                        aliases.add("شبکه پرشیانا")
                    }
                }
            }
        }
        return aliases.distinct()
    }

    fun matchVoiceAction(query: String): String? {
        val norm = ChannelMatcher.normalizeText(query)
        if (norm.isBlank()) return null

        for (action in DEFAULT_ACTIONS) {
            if (!isActionEnabled(action.id)) continue
            val phrases = getEffectivePhrases(action.id)
            for (p in phrases) {
                val pNorm = cachedNormalize(p)
                if (pNorm.isNotBlank()) {
                    val matched = if (pNorm.length <= 4) {
                        norm == pNorm || Regex("(^|\\s)${Regex.escape(pNorm)}($|\\s)").containsMatchIn(norm)
                    } else {
                        norm == pNorm || norm.contains(pNorm)
                    }
                    if (matched) return action.id
                    if (norm.length >= 4 && pNorm.contains(norm) && norm.length >= (pNorm.length * 0.78).toInt()) {
                        return action.id
                    }
                }
            }
        }
        return null
    }

    /**
     * O(N) fast alias matching capable of scanning 5,000+ channels in milliseconds.
     */
    fun matchChannelAlias(query: String, channels: List<Channel>): Channel? {
        val norm = ChannelMatcher.normalizeText(query)
        if (norm.isBlank() || channels.isEmpty()) return null
        val bySid = channels.associateBy { it.serviceId }

        for ((serviceId, aliases) in customChannelAliasesMap) {
            val found = bySid[serviceId] ?: continue
            val snapshot = synchronized(aliases) { aliases.toList() }
            for (alias in snapshot) {
                val aNorm = cachedNormalize(alias)
                if (aNorm.isBlank()) continue
                if (norm == aNorm || (norm.length >= 4 && (norm.contains(aNorm) || (aNorm.contains(norm) && norm.length >= (aNorm.length * 0.80).toInt())))) {
                    return found
                }
            }
        }
        return null
    }
}
