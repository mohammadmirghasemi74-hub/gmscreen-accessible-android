package com.gmscreen.accessible.ui.fragment

import com.gmscreen.accessible.util.I18n
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Typeface
import android.os.Bundle
import android.os.Environment
import android.text.InputFilter
import android.text.InputType
import android.text.method.PasswordTransformationMethod
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.google.android.material.card.MaterialCardView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.gmscreen.accessible.GMScreenApplication
import com.gmscreen.accessible.R
import com.gmscreen.accessible.ui.InternalBrowserActivity
import com.gmscreen.accessible.ui.dialog.QuickAccessDialog
import com.gmscreen.accessible.util.AccessibilityHelper

import com.gmscreen.accessible.util.StorageManager
import com.gmscreen.accessible.util.VoiceCustomizationDialogHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

class SettingsFragment : Fragment() {

    private lateinit var containerSettingsList: LinearLayout

    private val repository get() = GMScreenApplication.instance.repository
    private val appConfig get() = GMScreenApplication.instance.appConfig

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        val view = inflater.inflate(R.layout.fragment_settings, container, false)
        containerSettingsList = view.findViewById(R.id.containerSettingsList)

        buildSettingsList()
        com.gmscreen.accessible.util.ThemeHelper.applyToViewTree(view)

        return view
    }

    private fun buildSettingsList() {
        containerSettingsList.removeAllViews()

        val categories = listOf(
            Pair(
                I18n.tr(
                    "۱. مشخصات سخت‌افزاری رسیور \u2066(STB Info)\u2069",
                    "1. STB Hardware Specs & Live Status",
                    "1. مواصفات وحالة عتاد الرسيفر"
                ),
                ::openStbInfoDialog
            ),
            Pair(
                I18n.tr(
                    "۲. تنظیمات عمومی برنامه (زبان برنامه و تم ظاهری)",
                    "2. General Settings (App Language & Visual Theme)",
                    "2. الإعدادات العامة (اللغة والمظهر)"
                ),
                ::openGeneralSettingsDialog
            ),
            Pair(
                I18n.tr(
                    "۳. تنظیمات رسیور (تایمر خواب، قفل صفحه و کنترل والدین)",
                    "3. STB Hardware Settings (Sleep Timer, Screen Lock & Parental Control)",
                    "3. إعدادات الرسيفر (مؤقت النوم، قفل الشاشة والرقابة الأبوية)"
                ),
                ::openStbSettingsDialog
            ),
            Pair(
                I18n.tr(
                    "۴. تغییر رمز عبور رسیور \u2066(Parental PIN)\u2069",
                    "4. Change Receiver Parental PIN",
                    "4. تغيير رمز القفل الأبوي للرسيفر"
                ),
                ::openChangePasswordDialog
            ),
            Pair(
                I18n.tr(
                    "۵. تنظیمات جامع ضبط و ذخیره‌سازی در گوشی \u2066(Recordings)\u2069",
                    "5. Phone Recording & Storage Settings",
                    "5. إعدادات التسجيل والتخزين على الهاتف"
                ),
                ::openRecordingSettingsDialog
            ),
            Pair(
                I18n.tr(
                    "۶. راهنمای برنامه‌ها و اعلام خودکار \u2066(EPG)\u2069",
                    "6. EPG Guide & Auto-Announcement Settings",
                    "6. إعدادات دليل البرامج والإعلان التلقائي"
                ),
                ::openEpgSettingsDialog
            ),
            Pair(
                I18n.tr(
                    "۷. تنظیمات کنترل صوتی \u2066(Voice Assistant)\u2069",
                    "7. Voice Assistant Settings",
                    "7. إعدادات المساعد الصوتي"
                ),
                ::openVoiceSettingsDialog
            ),
            Pair(
                I18n.tr(
                    "۸. پنل دسترسی سریع رسیور \u2066(Quick Access)\u2069",
                    "8. Quick Access Panel Settings",
                    "8. إعدادات لوحة الوصول السريع"
                ),
                ::openQuickAccessSettingsDialog
            ),
            Pair(
                I18n.tr(
                    "۹. تنظیمات دسترس‌پذیری، ویبره و خروجی صدا \u2066(Accessibility)\u2069",
                    "9. Accessibility, Haptics & Audio Settings",
                    "9. إعدادات إمكانية الوصول والاهتزاز والصوت"
                ),
                ::openAccessibilitySettingsDialog
            ),
            Pair(
                I18n.tr(
                    "۱۰. تنظیمات اعلان‌ها و هشدارها \u2066(Notifications)\u2069",
                    "10. Notifications & Alerts Settings",
                    "10. إعدادات الإشعارات والتنبيهات"
                ),
                ::openNotificationSettingsDialog
            ),
            Pair(
                I18n.tr(
                    "۱۱. کتابچه راهنمای جامع کاربری نرم‌افزار",
                    "11. Comprehensive User Manual",
                    "11. دليل المستخدم الشامل"
                ),
                ::openHelpBrowser
            ),
            Pair(
                I18n.tr(
                    "۱۲. راهنمای کامل فرامین صوتی",
                    "12. Complete Voice Commands Guide",
                    "12. الدليل الكامل للأوامر الصوتية"
                ),
                ::openVoiceHelpBrowser
            ),
            Pair(
                I18n.tr(
                    "۱۳. درباره نرم‌افزار و مشخصات سازنده",
                    "13. About GM Screen & Developer",
                    "13. حول البرنامج ومعلومات المطور"
                ),
                ::openAboutBrowser
            )
        )

        for ((title, handler) in categories) {
            val card = MaterialCardView(requireContext()).apply {
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    setMargins(0, 0, 0, 12)
                }
                radius = 16f
                setCardBackgroundColor(resources.getColor(R.color.card_bg, null))
                strokeColor = resources.getColor(R.color.card_border, null)
                strokeWidth = 1
                isClickable = true
                isFocusable = true
                contentDescription = I18n.f("{0}. برای ورود دو بار ضربه بزنید.", title)
                setOnClickListener { handler() }
            }

            val rowLayout = LinearLayout(requireContext()).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(16, 20, 16, 20)
                gravity = android.view.Gravity.CENTER_VERTICAL
            }

            val txtTitle = TextView(requireContext()).apply {
                text = title
                setTextColor(resources.getColor(R.color.text_primary, null))
                textSize = 15f
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }

            val arrow = TextView(requireContext()).apply {
                text = if (I18n.isRtl()) "◄" else "►"
                setTextColor(resources.getColor(R.color.text_secondary, null))
                textSize = 14f
            }

            I18n.applyDirection(rowLayout)
            txtTitle.textAlignment = View.TEXT_ALIGNMENT_VIEW_START
            rowLayout.addView(txtTitle)
            rowLayout.addView(arrow)
            card.addView(rowLayout)
            containerSettingsList.addView(card)
        }
    }

    private fun addSettingRow(
        contentLayout: LinearLayout,
        title: String,
        initialValueText: String,
        onClick: (TextView, View) -> Unit
    ): Pair<LinearLayout, TextView> {
        val row = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(16, 18, 16, 18)
            isClickable = true
            isFocusable = true
            setBackgroundResource(android.R.drawable.list_selector_background)
            I18n.applyDirection(this)
        }
        val txtTitle = TextView(requireContext()).apply {
            text = title
            setTextColor(resources.getColor(R.color.text_primary, null))
            textSize = 15f
            paint.isFakeBoldText = true
            textAlignment = View.TEXT_ALIGNMENT_VIEW_START
        }
        val txtVal = TextView(requireContext()).apply {
            text = initialValueText
            setTextColor(resources.getColor(R.color.accent_yellow, null))
            textSize = 13f
            setPadding(0, 4, 0, 0)
            textAlignment = View.TEXT_ALIGNMENT_VIEW_START
        }
        row.addView(txtTitle)
        row.addView(txtVal)
        row.contentDescription = I18n.f("{0}: {1}. برای تغییر ضربه بزنید.", title, initialValueText)
        row.setOnClickListener {
            onClick(txtVal, row)
        }
        contentLayout.addView(row)
        return Pair(row, txtVal)
    }

    private fun addToggleSettingRow(
        contentLayout: LinearLayout,
        title: String,
        initialState: Boolean,
        onText: String = I18n.t("روشن (فعال)"),
        offText: String = I18n.t("خاموش (غیرفعال)"),
        onToggle: (Boolean) -> Unit
    ): Pair<LinearLayout, TextView> {
        var state = initialState
        val row = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(16, 18, 16, 18)
            isClickable = true
            isFocusable = true
            setBackgroundResource(android.R.drawable.list_selector_background)
            I18n.applyDirection(this)
        }
        val txtTitle = TextView(requireContext()).apply {
            text = title
            setTextColor(resources.getColor(R.color.text_primary, null))
            textSize = 15f
            paint.isFakeBoldText = true
            textAlignment = View.TEXT_ALIGNMENT_VIEW_START
        }
        val txtVal = TextView(requireContext()).apply {
            text = if (state) onText else offText
            setTextColor(resources.getColor(if (state) R.color.accent_green else R.color.accent_yellow, null))
            textSize = 13f
            setPadding(0, 4, 0, 0)
            textAlignment = View.TEXT_ALIGNMENT_VIEW_START
        }
        row.addView(txtTitle)
        row.addView(txtVal)

        fun updateUi() {
            val status = if (state) onText else offText
            txtVal.text = status
            txtVal.setTextColor(resources.getColor(if (state) R.color.accent_green else R.color.accent_yellow, null))
            row.contentDescription = I18n.f("{0}: {1}. برای تغییر وضعیت دو بار ضربه بزنید.", title, status)
        }

        updateUi()

        row.setOnClickListener {
            state = !state
            updateUi()
            val announcement = "$title: ${if (state) onText else offText}"
            AccessibilityHelper.announce(row, announcement)
            onToggle(state)
        }

        contentLayout.addView(row)
        return Pair(row, txtVal)
    }

    private fun openStbInfoDialog() {
        val isConnected = repository.isConnected.value && repository.connectedIp.value.isNotBlank()
        if (!isConnected) {
            val msg = I18n.t("وضعیت اتصال رسیور: رسیور در حال حاضر متصل نیست (قطع ارتباط).\n\nنکته: برای مشاهده مشخصات زنده، مدل، شماره سریال و ساعت رسیور، ابتدا در برگه اول به رسیور متصل شوید.")
            MaterialAlertDialogBuilder(requireContext())
                .setTitle(I18n.t("مشخصات و وضعیت سخت‌افزاری رسیور"))
                .setMessage(msg)
                .setPositiveButton(I18n.t("بستن"), null)
                .show()
            return
        }

        val ip = repository.connectedIp.value
        val loadingDialog = MaterialAlertDialogBuilder(requireContext())
            .setTitle(I18n.t("مشخصات و وضعیت سخت‌افزاری رسیور"))
            .setMessage(I18n.t("در حال استعلام مشخصات زنده از رسیور..."))
            .setCancelable(false)
            .create()
        loadingDialog.show()

        viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
            val info = repository.client.fetchBoxInfo()
            val channelCount = repository.channels.value.size
            val isRadio = repository.currentStbMode == 1

            withContext(Dispatchers.Main) {
                loadingDialog.dismiss()
                val rawModel = info?.get("ProductName")?.toString()?.takeIf { it.isNotBlank() }
                    ?: repository.deviceModel.value.takeIf { it.isNotBlank() } ?: I18n.t("نامشخص")
                val sw = info?.get("SoftwareVersion")?.toString()?.takeIf { it.isNotBlank() } ?: I18n.t("نامشخص")
                val hw = info?.get("HardWareVersion")?.toString()?.takeIf { it.isNotBlank() } ?: I18n.t("نامشخص")
                val sn = info?.get("SerialNumber")?.toString()?.takeIf { it.isNotBlank() } ?: I18n.t("نامشخص")
                val modeText = if (isRadio) I18n.t("رادیو (Radio)") else I18n.t("تلویزیون (TV)")
                val chText = I18n.f("{0} شبکه ذخیره شده", channelCount)

                val timeStr = if (info != null && (info.containsKey("StbYear") || info.containsKey("Year"))) {
                    val y = (info["StbYear"] ?: info["Year"])?.toString() ?: ""
                    val m = (info["StbMonth"] ?: info["Month"])?.toString() ?: ""
                    val d = (info["StbDay"] ?: info["Day"])?.toString() ?: ""
                    val h = (info["StbHour"] ?: info["Hour"])?.toString()?.toIntOrNull() ?: 0
                    val min = (info["StbMin"] ?: info["Min"])?.toString()?.toIntOrNull() ?: 0
                    val sec = (info["StbSec"] ?: info["Sec"])?.toString()?.toIntOrNull() ?: 0
                    String.format(Locale.US, "%s/%s/%s - %02d:%02d:%02d", y, m, d, h, min, sec)
                } else {
                    I18n.t("نامشخص")
                }

                val specs = listOf(
                    I18n.t("نام دستگاه (Product Name)") to rawModel,
                    I18n.t("وضعیت کارکرد (Working Mode)") to modeText,
                    I18n.t("نسخه نرم‌افزار (Software Version)") to sw,
                    I18n.t("نسخه سخت‌افزار (Hardware Version)") to hw,
                    I18n.t("شماره سریال (Serial Number)") to sn,
                    I18n.t("کانال‌های ذخیره‌شده (Channels)") to chText,
                    I18n.t("ساعت داخلی رسیور (STB Clock)") to timeStr,
                    I18n.t("آدرس IP رسیور") to ip,
                    I18n.t("پورت‌های ارتباطی") to I18n.t("پورت کنترل: 20000 | پورت استریم: 554")
                )

                val scroll = ScrollView(requireContext()).apply {
                    layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                }
                val layout = LinearLayout(requireContext()).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(28, 20, 28, 20)
                }
                scroll.addView(layout)

                val sbFull = StringBuilder()
                for ((title, value) in specs) {
                    sbFull.append("$title: $value\n")

                    val card = LinearLayout(requireContext()).apply {
                        orientation = LinearLayout.VERTICAL
                        setPadding(20, 16, 20, 16)
                        setBackgroundResource(android.R.drawable.list_selector_background)
                        isFocusable = true
                        isClickable = true
                        contentDescription = I18n.f("{0}: {1}. برای کپی این مورد دوبار ضربه بزنید.", title, value)
                        setOnClickListener {
                            val cm = requireContext().getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText(title, value))
                            val cMsg = I18n.f("{0} کپی شد: {1}", title, value)
                            Toast.makeText(requireContext(), cMsg, Toast.LENGTH_SHORT).show()
                            AccessibilityHelper.announce(this, I18n.f("{0} کپی شد", title))
                        }
                    }

                    val txtTitle = TextView(requireContext()).apply {
                        text = title
                        textSize = 13f
                        setTextColor(ContextCompat.getColor(requireContext(), R.color.text_secondary))
                    }
                    val txtVal = TextView(requireContext()).apply {
                        text = value
                        textSize = 15f
                        setTextColor(ContextCompat.getColor(requireContext(), R.color.text_primary))
                        setTypeface(null, Typeface.BOLD)
                        setPadding(0, 4, 0, 0)
                    }

                    card.addView(txtTitle)
                    card.addView(txtVal)
                    layout.addView(card)

                    val div = View(requireContext()).apply {
                        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 1).apply {
                            setMargins(12, 4, 12, 4)
                        }
                        setBackgroundColor(ContextCompat.getColor(requireContext(), R.color.divider))
                    }
                    layout.addView(div)
                }

                val btnCopyAll = com.google.android.material.button.MaterialButton(requireContext()).apply {
                    text = I18n.t("📋 کپی کامل تمامی مشخصات رسیور")
                    contentDescription = I18n.t("کپی کردن تمام مشخصات و اطلاعات رسیور به حافظه موقت کلیپ‌بورد")
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                        setMargins(0, 14, 0, 8)
                    }
                    cornerRadius = 16
                    setOnClickListener {
                        val cm = requireContext().getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText(I18n.t("مشخصات رسیور"), sbFull.toString().trim()))
                        val cMsg = I18n.t("تمامی مشخصات رسیور در کلیپ‌بورد کپی شد")
                        Toast.makeText(requireContext(), cMsg, Toast.LENGTH_SHORT).show()
                        AccessibilityHelper.announce(this, cMsg)
                    }
                }
                layout.addView(btnCopyAll)

                MaterialAlertDialogBuilder(requireContext())
                    .setTitle(I18n.t("مشخصات و وضعیت زنده رسیور (STB Info)"))
                    .setView(scroll)
                    .setPositiveButton(I18n.t("بستن"), null)
                    .show()
            }
        }
    }

    private fun openStbSettingsDialog() {
        if (repository.isConnected.value) {
            Toast.makeText(requireContext(), I18n.t("در حال دریافت تنظیمات زنده رسیور..."), Toast.LENGTH_SHORT).show()
            viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
                val live = repository.getControlSettings()
                withContext(Dispatchers.Main) {
                    if (isAdded) showStbSettingsDialogWithValues(live)
                }
            }
        } else {
            showStbSettingsDialogWithValues(null)
        }
    }

    private fun showStbSettingsDialogWithValues(live: Map<String, Any>?) {
        var draftSleep = if (live != null) {
            val sw = live["SleepSwitch"]?.toString()?.toIntOrNull() ?: 0
            val tm = live["SleepTime"]?.toString()?.toIntOrNull() ?: 0
            if (sw == 1 && tm > 0) tm else 0
        } else {
            appConfig.sleepTimerMinutes
        }
        var draftScreenLock = live?.get("ScreenLock")?.toString()?.toIntOrNull()
            ?: if (appConfig.screenLock) 1 else 0
        var draftPasswordLock = live?.get("PasswordLock")?.toString()?.toIntOrNull() ?: 0
        val liveServiceLock = live?.get("ServiceLock")?.toString()?.toIntOrNull() ?: 0
        val liveNetworkLock = live?.get("NetworkLock")?.toString()?.toIntOrNull() ?: 0
        var draftSettingsLock = live?.get("SettingsLock")?.toString()?.toIntOrNull()
            ?: if (appConfig.settingsLock) 1 else 0
        var draftEditChannelLock = live?.get("EditChannelLock")?.toString()?.toIntOrNull()
            ?: live?.get("EditLock")?.toString()?.toIntOrNull()
            ?: if (appConfig.editChannelLock) 1 else 0
        var draftInstallationLock = live?.get("InstallationLock")?.toString()?.toIntOrNull()
            ?: live?.get("InstallLock")?.toString()?.toIntOrNull()
            ?: if (appConfig.installationLock) 1 else 0
        var draftAgeRating = live?.get("AgeRating")?.toString()?.toIntOrNull() ?: appConfig.ageRating

        val scrollView = ScrollView(requireContext()).apply {
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        val contentLayout = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 20, 32, 20)
        }
        scrollView.addView(contentLayout)

        // 1. Sleep Timer
        val getSleepTitle: (Int) -> String = { mins ->
            if (mins <= 0) I18n.t("غیرفعال (خاموش)") else I18n.f("{0} دقیقه", mins)
        }
        addSettingRow(contentLayout, I18n.t("۱. تایمر خاموشی خودکار رسیور (Sleep Timer)"), getSleepTitle(draftSleep)) { txtVal, row ->
            val timers = arrayOf(I18n.t("تایمر خاموش: غیرفعال"), I18n.t("۱۰ دقیقه"), I18n.t("۲۰ دقیقه"), I18n.t("۳۰ دقیقه"), I18n.t("۶۰ دقیقه (۱ ساعت)"), I18n.t("۹۰ دقیقه"), I18n.t("۱۲۰ دقیقه (۲ ساعت)"))
            val values = arrayOf(0, 10, 20, 30, 60, 90, 120)
            MaterialAlertDialogBuilder(requireContext())
                .setTitle(I18n.t("انتخاب زمان تایمر خواب رسیور"))
                .setItems(timers) { dlg, which ->
                    draftSleep = values[which]
                    val label = getSleepTitle(draftSleep)
                    txtVal.text = label
                    row.contentDescription = I18n.f("تایمر خواب: {0}", label)
                    AccessibilityHelper.announce(row, label)
                    dlg.dismiss()
                }
                .setNegativeButton(I18n.t("انصراف"), null)
                .show()
        }

        // 2. Parental Control & Locks (PIN protected + Screen Lock)
        val getLocksSummary = {
            val count = draftScreenLock + draftPasswordLock + draftSettingsLock + draftEditChannelLock + draftInstallationLock
            val ageStr = if (draftAgeRating > 0) I18n.t("، رده سنی فعال") else ""
            if (count == 0 && draftAgeRating == 0) I18n.t("بدون قفل فعال (برای تغییر کلیک کنید)") else I18n.f("{0} قفل فعال{1} (برای تغییر کلیک کنید)", count, ageStr)
        }
        addSettingRow(contentLayout, I18n.t("۲. کنترل والدین و قفل‌های رسیور (Parental Control)"), getLocksSummary()) { txtVal, row ->
            openParentalControlPinDialog(
                draftScreenLock,
                draftPasswordLock,
                draftSettingsLock,
                draftEditChannelLock,
                draftInstallationLock,
                draftAgeRating
            ) { newScreen, newPassLock, newSettings, newEdit, newInstall, newAge ->
                draftScreenLock = newScreen
                draftPasswordLock = newPassLock
                draftSettingsLock = newSettings
                draftEditChannelLock = newEdit
                draftInstallationLock = newInstall
                draftAgeRating = newAge
                val summary = getLocksSummary()
                txtVal.text = summary
                row.contentDescription = I18n.f("کنترل والدین و قفل‌ها: {0}", summary)
            }
        }

        MaterialAlertDialogBuilder(requireContext())
            .setTitle(I18n.t("تنظیمات سخت‌افزاری رسیور"))
            .setView(scrollView)
            .setPositiveButton(I18n.t("ذخیره در رسیور")) { _, _ ->
                appConfig.sleepTimerMinutes = draftSleep
                appConfig.screenLock = (draftScreenLock == 1)
                appConfig.settingsLock = (draftSettingsLock == 1)
                appConfig.editChannelLock = (draftEditChannelLock == 1)
                appConfig.installationLock = (draftInstallationLock == 1)
                appConfig.ageRating = draftAgeRating

                val payload = mapOf(
                    "SleepSwitch" to (if (draftSleep > 0) "1" else "0"),
                    "SleepTime" to draftSleep.toString(),
                    "ScreenLock" to draftScreenLock.toString(),
                    "PasswordLock" to draftPasswordLock.toString(),
                    "ServiceLock" to liveServiceLock.toString(),
                    "NetworkLock" to liveNetworkLock.toString(),
                    "InstallationLock" to draftInstallationLock.toString(),
                    "InstallLock" to draftInstallationLock.toString(),
                    "EditChannelLock" to draftEditChannelLock.toString(),
                    "EditLock" to draftEditChannelLock.toString(),
                    "SettingsLock" to draftSettingsLock.toString(),
                    "AgeRating" to draftAgeRating.toString(),
                    "SortType" to "0"
                )

                if (repository.isConnected.value && repository.connectedIp.value.isNotBlank()) {
                    viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
                        val ok = repository.saveStbSettings(payload)
                        withContext(Dispatchers.Main) {
                            if (ok) {
                                val msg = I18n.t("تنظیمات با موفقیت در سخت‌افزار رسیور اعمال شد")
                                Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()
                                AccessibilityHelper.announce(containerSettingsList, msg)
                            } else {
                                val msg = I18n.t("خطا در ارسال تنظیمات به رسیور؛ اطلاعات در گوشی ذخیره شد")
                                Toast.makeText(requireContext(), msg, Toast.LENGTH_LONG).show()
                                AccessibilityHelper.announce(containerSettingsList, msg)
                            }
                        }
                    }
                } else {
                    val msg = I18n.t("تنظیمات ذخیره شد. پس از اتصال به رسیور به صورت خودکار اعمال خواهد شد")
                    Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()
                    AccessibilityHelper.announce(containerSettingsList, msg)
                }
            }
            .setNegativeButton(I18n.t("انصراف"), null)
            .show()
    }

    private fun openParentalControlPinDialog(
        currentScreenLock: Int,
        currentPasswordLock: Int,
        currentSettingsLock: Int,
        currentEditLock: Int,
        currentInstallLock: Int,
        currentAgeRating: Int,
        onLocksUpdated: (Int, Int, Int, Int, Int, Int) -> Unit
    ) {
        val input = EditText(requireContext()).apply {
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
            hint = I18n.t("رمز عبور ۴ رقمی (پیش‌فرض: 0000)")
            gravity = Gravity.CENTER
            setPadding(40, 30, 40, 30)
        }
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(I18n.t("ورود رمز کنترل والدین"))
            .setMessage(I18n.t("برای دسترسی به تنظیمات قفل‌ها و محدودیت‌های رسیور، رمز ۴ رقمی والدین را وارد کنید."))
            .setView(input)
            .setPositiveButton(I18n.t("ورود")) { _, _ ->
                val entered = input.text.toString().trim()
                if (entered.length != 4) {
                    val msg = I18n.t("رمز عبور باید ۴ رقم باشد")
                    Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()
                    AccessibilityHelper.announce(containerSettingsList, msg)
                    return@setPositiveButton
                }
                if (repository.isConnected.value) {
                    viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
                        val hwVerified = repository.verifyStbPassword(entered)
                        withContext(Dispatchers.Main) {
                            if (!isAdded) return@withContext
                            val realPin = appConfig.parentalPin.ifBlank { "0000" }
                            val isValid = hwVerified ?: (entered == realPin || entered == "0000")
                            if (isValid) {
                                appConfig.parentalPin = entered
                                openParentalControlSubDialog(
                                    currentScreenLock,
                                    currentPasswordLock,
                                    currentSettingsLock,
                                    currentEditLock,
                                    currentInstallLock,
                                    currentAgeRating,
                                    onLocksUpdated
                                )
                            } else {
                                val msg = I18n.t("رمز عبور در رسیور نادرست است")
                                Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()
                                AccessibilityHelper.announce(containerSettingsList, msg)
                            }
                        }
                    }
                } else {
                    val realPin = appConfig.parentalPin.ifBlank { "0000" }
                    if (entered == realPin || entered == "0000") {
                        openParentalControlSubDialog(
                            currentScreenLock,
                            currentPasswordLock,
                            currentSettingsLock,
                            currentEditLock,
                            currentInstallLock,
                            currentAgeRating,
                            onLocksUpdated
                        )
                    } else {
                        val msg = I18n.t("رمز عبور نادرست است")
                        Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()
                        AccessibilityHelper.announce(containerSettingsList, msg)
                    }
                }
            }
            .setNegativeButton(I18n.t("انصراف"), null)
            .show()
    }

    private fun openParentalControlSubDialog(
        initialScreenLock: Int,
        initialPasswordLock: Int,
        initialSettingsLock: Int,
        initialEditLock: Int,
        initialInstallLock: Int,
        initialAgeRating: Int,
        onLocksUpdated: (Int, Int, Int, Int, Int, Int) -> Unit
    ) {
        var subScreenLock = initialScreenLock
        var subPasswordLock = initialPasswordLock
        var subSettingsLock = initialSettingsLock
        var subEditLock = initialEditLock
        var subInstallLock = initialInstallLock
        var subAgeRating = initialAgeRating

        val scrollView = ScrollView(requireContext()).apply {
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        val contentLayout = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 20, 32, 20)
        }
        scrollView.addView(contentLayout)

        // 1. Screen Lock (Request 1053)
        addToggleSettingRow(contentLayout, I18n.t("۱. قفل تصویر تلویزیون (Screen Lock)"), subScreenLock == 1, I18n.t("فعال"), I18n.t("غیرفعال (پیش‌فرض)")) { on ->
            subScreenLock = if (on) 1 else 0
        }

        // 2. Channel Password Lock (Request 1051)
        addToggleSettingRow(
            contentLayout,
            I18n.tr(
                "۲. قفل کانال‌های رمزدار (Password Lock)",
                "2. Locked Channels PIN (Password Lock)",
                "٢. قفل القنوات برمز (Password Lock)"
            ),
            subPasswordLock == 1,
            I18n.t("فعال"),
            I18n.t("غیرفعال (پیش‌فرض)")
        ) { on ->
            subPasswordLock = if (on) 1 else 0
        }

        // 3. Settings Lock (Request 1051)
        addToggleSettingRow(contentLayout, I18n.t("۲. قفل منوی تنظیمات رسیور (Settings Lock)"), subSettingsLock == 1, I18n.t("فعال"), I18n.t("غیرفعال (پیش‌فرض)")) { on ->
            subSettingsLock = if (on) 1 else 0
        }

        // 4. Edit Channel Lock (Request 1051)
        addToggleSettingRow(contentLayout, I18n.t("۳. قفل ویرایش و حذف کانال‌ها (Edit Channel Lock)"), subEditLock == 1, I18n.t("فعال"), I18n.t("غیرفعال (پیش‌فرض)")) { on ->
            subEditLock = if (on) 1 else 0
        }

        // 5. Installation Lock (Request 1051)
        addToggleSettingRow(contentLayout, I18n.t("۴. قفل منوی نصب و جستجوی فرکانس (Installation Lock)"), subInstallLock == 1, I18n.t("فعال"), I18n.t("غیرفعال (پیش‌فرض)")) { on ->
            subInstallLock = if (on) 1 else 0
        }

        // 6. Age Rating (Request 1051)
        val ageLabels = arrayOf(
            I18n.t("خاموش (بدون محدودیت سنی) [پیش‌فرض]"),
            I18n.t("+۴ سال"),
            I18n.t("+۸ سال"),
            I18n.t("+۱۲ سال"),
            I18n.t("+۱۶ سال"),
            I18n.t("+۱۸ سال (مخصوص بزرگسالان)")
        )
        val ageValues = arrayOf(0, 4, 8, 12, 16, 18)
        val getAgeTitle: (Int) -> String = { r ->
            val idx = ageValues.indexOf(r)
            when {
                idx >= 0 -> ageLabels[idx]
                r in 1..5 -> ageLabels[r]
                r > 0 -> I18n.f("+{0}", r)
                else -> ageLabels[0]
            }
        }
        addSettingRow(contentLayout, I18n.t("۵. رده‌بندی سنی برنامه‌ها (Age Rating)"), getAgeTitle(subAgeRating)) { txtVal, row ->
            MaterialAlertDialogBuilder(requireContext())
                .setTitle(I18n.t("رده‌بندی سنی رسیور"))
                .setItems(ageLabels) { dlg, which ->
                    subAgeRating = ageValues[which]
                    val label = getAgeTitle(subAgeRating)
                    txtVal.text = label
                    row.contentDescription = I18n.f("رده‌بندی سنی: {0}", label)
                    AccessibilityHelper.announce(row, label)
                    dlg.dismiss()
                }
                .setNegativeButton(I18n.t("انصراف"), null)
                .show()
        }

        // 7. Change PIN (delegates to hardware 1052 dialog)
        addSettingRow(contentLayout, I18n.t("۶. تغییر رمز عبور کنترل والدین (PIN)"), I18n.t("تغییر رمز ۴ رقمی")) { _, _ ->
            openChangePasswordDialog()
        }

        MaterialAlertDialogBuilder(requireContext())
            .setTitle(I18n.t("کنترل والدین و قفل‌های رسیور"))
            .setView(scrollView)
            .setPositiveButton(I18n.t("تأیید قفل‌ها")) { _, _ ->
                onLocksUpdated(subScreenLock, subPasswordLock, subSettingsLock, subEditLock, subInstallLock, subAgeRating)
                val msg = I18n.t("تنظیمات قفل‌ها ذخیره شد")
                Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()
                AccessibilityHelper.announce(containerSettingsList, msg)
            }
            .setNegativeButton(I18n.t("انصراف"), null)
            .show()
    }

    private fun openChangePasswordDialog() {
        val ctx = requireContext()
        val scrollView = ScrollView(ctx).apply {
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        val layout = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(40, 24, 40, 16)
        }
        scrollView.addView(layout)

        fun createPasswordRow(label: String, hintText: String, accLabel: String): Triple<EditText, com.google.android.material.button.MaterialButton, LinearLayout> {
            val row = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                    setMargins(0, 8, 0, 12)
                }
            }
            val txtLabel = TextView(ctx).apply {
                text = label
                setTextColor(resources.getColor(R.color.accent_green, null))
                textSize = 14f
                setTypeface(null, Typeface.BOLD)
                setPadding(0, 0, 0, 4)
            }
            row.addView(txtLabel)

            val inputRow = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }

            var isVisible = false
            val edt = EditText(ctx).apply {
                hint = hintText
                inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
                transformationMethod = PasswordTransformationMethod.getInstance()
                filters = arrayOf(InputFilter.LengthFilter(4))
                textSize = 16f
                contentDescription = I18n.f("{0}، ۴ رقم عددی", accLabel)
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }
            inputRow.addView(edt)

            val btnToggle = com.google.android.material.button.MaterialButton(ctx, null, com.google.android.material.R.attr.materialButtonOutlinedStyle).apply {
                text = I18n.t("نمایش")
                contentDescription = I18n.f("نمایش یا مخفی‌سازی {0}", label)
                textSize = 12f
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                    setMargins(8, 0, 0, 0)
                }
                setOnClickListener {
                    isVisible = !isVisible
                    edt.transformationMethod = if (isVisible) null else PasswordTransformationMethod.getInstance()
                    edt.setSelection(edt.text.length)
                    text = if (isVisible) I18n.t("مخفی") else I18n.t("نمایش")
                    val stateStr = if (isVisible) I18n.t("آشکار شد") else I18n.t("مخفی شد")
                    AccessibilityHelper.announce(this, "$label $stateStr")
                }
            }
            inputRow.addView(btnToggle)
            row.addView(inputRow)

            return Triple(edt, btnToggle, row)
        }

        val (edtOld, _, rowOld) = createPasswordRow(I18n.t("۱. رمز فعلی رسیور:"), I18n.t("رمز ۴ رقمی فعلی"), I18n.t("رمز فعلی"))
        val (edtNew, _, rowNew) = createPasswordRow(I18n.t("۲. رمز جدید رسیور:"), I18n.t("رمز ۴ رقمی جدید"), I18n.t("رمز جدید"))
        val (edtVerify, _, rowVerify) = createPasswordRow(I18n.t("۳. تکرار رمز جدید:"), I18n.t("تکرار رمز ۴ رقمی جدید"), I18n.t("تکرار رمز جدید"))

        layout.addView(rowOld)
        layout.addView(rowNew)
        layout.addView(rowVerify)

        MaterialAlertDialogBuilder(ctx)
            .setTitle(I18n.t("تغییر رمز عبور رسیور (Parental PIN)"))
            .setView(scrollView)
            .setPositiveButton(I18n.t("تأیید و ذخیره رمز")) { _, _ ->
                val oldVal = edtOld.text.toString().trim()
                val newVal = edtNew.text.toString().trim()
                val verVal = edtVerify.text.toString().trim()

                if (newVal.length != 4) {
                    Toast.makeText(ctx, I18n.t("رمز جدید باید دقیقاً ۴ رقم عددی باشد"), Toast.LENGTH_LONG).show()
                    AccessibilityHelper.announce(containerSettingsList, I18n.t("رمز جدید باید دقیقاً ۴ رقم عددی باشد"))
                    return@setPositiveButton
                }
                if (newVal != verVal) {
                    Toast.makeText(ctx, I18n.t("رمز جدید با تکرار آن یکسان نیست"), Toast.LENGTH_LONG).show()
                    AccessibilityHelper.announce(containerSettingsList, I18n.t("رمز جدید با تکرار آن یکسان نیست"))
                    return@setPositiveButton
                }

                if (repository.isConnected.value) {
                    viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
                        val ok = repository.changePassword(oldVal, newVal)
                        withContext(Dispatchers.Main) {
                            if (!isAdded) return@withContext
                            if (ok) {
                                appConfig.parentalPin = newVal
                                val msg = I18n.f("رمز عبور رسیور در سخت‌افزار دستگاه با موفقیت به {0} تغییر یافت.", newVal)
                                Toast.makeText(ctx, msg, Toast.LENGTH_LONG).show()
                                AccessibilityHelper.announce(containerSettingsList, msg)
                            } else {
                                val msg = I18n.t("خطا در تغییر رمز: رمز فعلی اشتباه است یا رسیور تغییر را نپذیرفت")
                                Toast.makeText(ctx, msg, Toast.LENGTH_LONG).show()
                                AccessibilityHelper.announce(containerSettingsList, msg)
                            }
                        }
                    }
                } else {
                    val curPin = appConfig.parentalPin
                    if (oldVal != curPin && !(oldVal == "0000" && curPin.isBlank())) {
                        Toast.makeText(ctx, I18n.t("رمز فعلی وارد شده نادرست است"), Toast.LENGTH_LONG).show()
                        AccessibilityHelper.announce(containerSettingsList, I18n.t("رمز فعلی وارد شده نادرست است"))
                        return@setPositiveButton
                    }
                    appConfig.parentalPin = newVal
                    val msg = I18n.t("رسیور متصل نیست؛ رمز محلی ذخیره شد (برای تغییر در سخت‌افزار رسیور هنگام اتصال تغییر دهید).")
                    Toast.makeText(ctx, msg, Toast.LENGTH_LONG).show()
                    AccessibilityHelper.announce(containerSettingsList, msg)
                }
            }
            .setNegativeButton(I18n.t("انصراف"), null)
            .show()
    }

    private fun openRecordingSettingsDialog() {
        var draftShowInChannels = appConfig.showRecordingsInChannels
        var draftCustomDir = appConfig.customRecordingsDir
        var draftVideoFormat = appConfig.videoRecFormat
        var draftVideoQuality = appConfig.videoRecQuality
        var draftNamingPattern = appConfig.recNamingPattern
        var draftAudioFormat = appConfig.audioRecFormat
        var draftAudioBitrate = appConfig.audioRecBitrate
        var draftAudioSampleRate = appConfig.audioRecSampleRate
        var draftAudioChannels = appConfig.audioRecChannels

        val scrollView = ScrollView(requireContext()).apply {
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        val contentLayout = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 20, 32, 20)
        }
        scrollView.addView(contentLayout)

        // 1. Show button in channels (Direct 1-tap Toggle)
        addToggleSettingRow(
            contentLayout,
            I18n.t("۱. نمایش دکمه فایل‌های ضبط‌شده در بخش کانال‌ها"),
            draftShowInChannels,
            onText = I18n.t("روشن (نمایش دکمه)"),
            offText = I18n.t("خاموش (مخفی)")
        ) { newState ->
            draftShowInChannels = newState
        }

        // 2. Custom storage directory
        val getDirDisplay: (String) -> String = { dir ->
            when {
                dir.isBlank() -> I18n.t("پوشه پیش‌فرض برنامه (/sdcard/GMScreen/recordings)")
                dir.contains("Download") -> I18n.f("پوشه دانلودها ({0})", dir)
                dir.contains("Movies") -> I18n.f("پوشه فیلم‌ها ({0})", dir)
                else -> I18n.f("پوشه سفارشی: {0}", dir)
            }
        }
        addSettingRow(contentLayout, I18n.t("۲. پوشه ذخیره فایل‌های ضبط"), getDirDisplay(draftCustomDir)) { txtVal, row ->
            val dirs = arrayOf(
                I18n.t("پوشه پیش‌فرض برنامه (/sdcard/GMScreen/recordings)"),
                I18n.t("پوشه دانلودهای گوشی (/sdcard/Download/GMScreen)"),
                I18n.t("پوشه فیلم‌ها و ویدیوها (/sdcard/Movies/GMScreen)"),
                I18n.t("ورود مسیر پوشه دلخواه دستی...")
            )
            MaterialAlertDialogBuilder(requireContext())
                .setTitle(I18n.t("انتخاب پوشه ذخیره فایل‌های ضبط"))
                .setItems(dirs) { _, which ->
                    when (which) {
                        0 -> {
                            draftCustomDir = ""
                            val label = getDirDisplay(draftCustomDir)
                            txtVal.text = label
                            row.contentDescription = I18n.f("پوشه ذخیره: {0}", label)
                            AccessibilityHelper.announce(row, label)
                        }
                        1 -> {
                            draftCustomDir = File(Environment.getExternalStorageDirectory(), "Download/GMScreen").absolutePath
                            val label = getDirDisplay(draftCustomDir)
                            txtVal.text = label
                            row.contentDescription = I18n.f("پوشه ذخیره: {0}", label)
                            AccessibilityHelper.announce(row, label)
                        }
                        2 -> {
                            draftCustomDir = File(Environment.getExternalStorageDirectory(), "Movies/GMScreen").absolutePath
                            val label = getDirDisplay(draftCustomDir)
                            txtVal.text = label
                            row.contentDescription = I18n.f("پوشه ذخیره: {0}", label)
                            AccessibilityHelper.announce(row, label)
                        }
                        3 -> {
                            val input = EditText(requireContext()).apply {
                                hint = "/sdcard/..."
                                setText(draftCustomDir.ifBlank { "/sdcard/GMScreen/recordings" })
                            }
                            MaterialAlertDialogBuilder(requireContext())
                                .setTitle(I18n.t("ورود مسیر پوشه دلخواه"))
                                .setView(input)
                                .setPositiveButton(I18n.t("تأیید")) { _, _ ->
                                    val custom = input.text.toString().trim()
                                    if (custom.isNotBlank()) {
                                        draftCustomDir = custom
                                        val label = getDirDisplay(draftCustomDir)
                                        txtVal.text = label
                                        row.contentDescription = I18n.f("پوشه ذخیره: {0}", label)
                                        AccessibilityHelper.announce(row, label)
                                    }
                                }
                                .setNegativeButton(I18n.t("انصراف"), null)
                                .show()
                        }
                    }
                }
                .setNegativeButton(I18n.t("انصراف"), null)
                .show()
        }

        // 3. Video recording format
        addSettingRow(contentLayout, I18n.t("۳. فرمت ضبط تصویری (ویدیو)"), draftVideoFormat.uppercase()) { txtVal, row ->
            val formats = arrayOf(I18n.t("MP4 (پیش‌فرض - سازگار با همه دستگاه‌ها)"), I18n.t("MKV (کیفیت چندرسانه‌ای)"), I18n.t("TS (جریان اصلی بدون تغییر کانتینر)"))
            val values = arrayOf("mp4", "mkv", "ts")
            val cur = values.indexOf(draftVideoFormat).let { if (it >= 0) it else 0 }
            MaterialAlertDialogBuilder(requireContext())
                .setTitle(I18n.t("انتخاب فرمت ضبط تصویری"))
                .setSingleChoiceItems(formats, cur) { dlg, which ->
                    draftVideoFormat = values[which]
                    txtVal.text = draftVideoFormat.uppercase()
                    row.contentDescription = I18n.f("فرمت ویدیو: {0}", draftVideoFormat.uppercase())
                    AccessibilityHelper.announce(row, draftVideoFormat.uppercase())
                    dlg.dismiss()
                }
                .setNegativeButton(I18n.t("انصراف"), null)
                .show()
        }

        // 4. Video quality
        addSettingRow(contentLayout, I18n.t("۴. کیفیت و نحوه ذخیره ویدیو"), getVideoQualityTitle(draftVideoQuality)) { txtVal, row ->
            val qualities = arrayOf(
                I18n.t("کیفیت اصلی شبکه (کپی مستقیم - بدون افت کیفیت و بدون مصرف پردازنده - پیش‌فرض)"),
                I18n.t("فشرده‌سازی بسیار بالا (H.264 - CRF 18)"),
                I18n.t("فشرده‌سازی متعادل (H.264 - CRF 23)"),
                I18n.t("فشرده‌سازی کم‌حجم و سبک (H.264 - 720p - CRF 28)")
            )
            val values = arrayOf("copy", "high", "medium", "low")
            val cur = values.indexOf(draftVideoQuality).let { if (it >= 0) it else 0 }
            MaterialAlertDialogBuilder(requireContext())
                .setTitle(I18n.t("کیفیت ذخیره ویدیو"))
                .setSingleChoiceItems(qualities, cur) { dlg, which ->
                    draftVideoQuality = values[which]
                    val label = getVideoQualityTitle(draftVideoQuality)
                    txtVal.text = label
                    row.contentDescription = I18n.f("کیفیت ویدیو: {0}", label)
                    AccessibilityHelper.announce(row, label)
                    dlg.dismiss()
                }
                .setNegativeButton(I18n.t("انصراف"), null)
                .show()
        }

        // 5. Naming pattern
        addSettingRow(contentLayout, I18n.t("۵. الگوی نام‌گذاری فایل‌های ضبط"), getNamingPatternTitle(draftNamingPattern)) { txtVal, row ->
            val patterns = arrayOf(
                I18n.t("شمسی عددی استاندارد (مثال: 1405-08-27) [پیش‌فرض]"),
                I18n.t("شمسی با نام ماه و سال (مثال: 27 آبان 1405)"),
                I18n.t("شمسی با نام ماه بدون سال (مثال: 27 آبان)"),
                I18n.t("تاریخ و زمان میلادی (مثال: 2026-11-17)")
            )
            val values = arrayOf("jalali_numeric", "jalali_month_year", "jalali_month", "gregorian")
            val cur = values.indexOf(draftNamingPattern).let { if (it >= 0) it else 0 }
            MaterialAlertDialogBuilder(requireContext())
                .setTitle(I18n.t("الگوی نام‌گذاری فایل‌های ضبط"))
                .setSingleChoiceItems(patterns, cur) { dlg, which ->
                    draftNamingPattern = values[which]
                    val label = getNamingPatternTitle(draftNamingPattern)
                    txtVal.text = label
                    row.contentDescription = I18n.f("الگوی نام‌گذاری: {0}", label)
                    AccessibilityHelper.announce(row, label)
                    dlg.dismiss()
                }
                .setNegativeButton(I18n.t("انصراف"), null)
                .show()
        }

        // 6. Audio recording format
        addSettingRow(contentLayout, I18n.t("۶. فرمت ضبط صوتی (صدا)"), draftAudioFormat.uppercase()) { txtVal, row ->
            val formats = arrayOf(I18n.t("MP3 (پیش‌فرض - سازگار با همه دستگاه‌ها)"), I18n.t("M4A (کدک مدرن AAC با شفافیت بالا)"), I18n.t("WAV (کیفیت خام استودیویی)"))
            val values = arrayOf("mp3", "m4a", "wav")
            val cur = values.indexOf(draftAudioFormat).let { if (it >= 0) it else 0 }
            MaterialAlertDialogBuilder(requireContext())
                .setTitle(I18n.t("انتخاب فرمت ضبط صوتی"))
                .setSingleChoiceItems(formats, cur) { dlg, which ->
                    draftAudioFormat = values[which]
                    txtVal.text = draftAudioFormat.uppercase()
                    row.contentDescription = I18n.f("فرمت صوتی: {0}", draftAudioFormat.uppercase())
                    AccessibilityHelper.announce(row, draftAudioFormat.uppercase())
                    dlg.dismiss()
                }
                .setNegativeButton(I18n.t("انصراف"), null)
                .show()
        }

        // 7. Audio bitrate
        addSettingRow(contentLayout, I18n.t("۷. بیت‌ریت صدای ضبط"), draftAudioBitrate) { txtVal, row ->
            val bitrates = arrayOf(I18n.t("96 kbps (کم‌حجم)"), I18n.t("128 kbps (استاندارد - پیش‌فرض)"), I18n.t("192 kbps (کیفیت عالی)"), I18n.t("256 kbps (بسیار بالا)"), I18n.t("320 kbps (حداکثر)"))
            val values = arrayOf("96k", "128k", "192k", "256k", "320k")
            val cur = values.indexOf(draftAudioBitrate).let { if (it >= 0) it else 1 }
            MaterialAlertDialogBuilder(requireContext())
                .setTitle(I18n.t("انتخاب بیت‌ریت صدای ضبط"))
                .setSingleChoiceItems(bitrates, cur) { dlg, which ->
                    draftAudioBitrate = values[which]
                    txtVal.text = draftAudioBitrate
                    row.contentDescription = I18n.f("بیت‌ریت صدا: {0}", draftAudioBitrate)
                    AccessibilityHelper.announce(row, draftAudioBitrate)
                    dlg.dismiss()
                }
                .setNegativeButton(I18n.t("انصراف"), null)
                .show()
        }

        // 8. Audio sample rate
        addSettingRow(contentLayout, I18n.t("۸. نرخ نمونه‌برداری صدا (Sample Rate)"), getSampleRateTitle(draftAudioSampleRate)) { txtVal, row ->
            val rates = arrayOf(I18n.t("خودکار (نرخ شبکه رسیور - پیش‌فرض)"), I18n.t("44100 هرتز (کیفیت صوتی CD)"), I18n.t("48000 هرتز (استاندارد شبکه‌های تلویزیونی)"))
            val values = arrayOf("auto", "44100", "48000")
            val cur = values.indexOf(draftAudioSampleRate).let { if (it >= 0) it else 0 }
            MaterialAlertDialogBuilder(requireContext())
                .setTitle(I18n.t("نرخ نمونه‌برداری صدا"))
                .setSingleChoiceItems(rates, cur) { dlg, which ->
                    draftAudioSampleRate = values[which]
                    val label = getSampleRateTitle(draftAudioSampleRate)
                    txtVal.text = label
                    row.contentDescription = I18n.f("نرخ نمونه‌برداری: {0}", label)
                    AccessibilityHelper.announce(row, label)
                    dlg.dismiss()
                }
                .setNegativeButton(I18n.t("انصراف"), null)
                .show()
        }

        // 9. Audio channels
        addSettingRow(contentLayout, I18n.t("۹. کانال صدای ضبط"), if (draftAudioChannels == "mono") I18n.t("مونو (تک کاناله)") else I18n.t("استریو (دو کاناله - پیش‌فرض)")) { txtVal, row ->
            val channels = arrayOf(I18n.t("استریو (دو کاناله - تفکیک کامل صدا - پیش‌فرض)"), I18n.t("مونو (تک کاناله - نصف شدن حجم فایل)"))
            val values = arrayOf("stereo", "mono")
            val cur = values.indexOf(draftAudioChannels).let { if (it >= 0) it else 0 }
            MaterialAlertDialogBuilder(requireContext())
                .setTitle(I18n.t("کانال صدای ضبط"))
                .setSingleChoiceItems(channels, cur) { dlg, which ->
                    draftAudioChannels = values[which]
                    val label = if (draftAudioChannels == "mono") I18n.t("مونو (تک کاناله)") else I18n.t("استریو (دو کاناله - پیش‌فرض)")
                    txtVal.text = label
                    row.contentDescription = I18n.f("کانال صدا: {0}", label)
                    AccessibilityHelper.announce(row, label)
                    dlg.dismiss()
                }
                .setNegativeButton(I18n.t("انصراف"), null)
                .show()
        }

        // 10. Reset recording counter
        val counterText = if (appConfig.recordingCounter == 0) I18n.t("۰ (ضبط بعدی: ۰۱)") else I18n.f("{0} (ضبط بعدی: %02d)", appConfig.recordingCounter).format(appConfig.recordingCounter + 1)
        addSettingRow(contentLayout, I18n.t("۱۰. صفر کردن شمارنده شماره‌گذاری فایل‌ها (شروع مجدد از ۰۱)"), counterText) { txtVal, row ->
            MaterialAlertDialogBuilder(requireContext())
                .setTitle(I18n.t("صفر کردن شمارنده شماره فایل‌ها"))
                .setMessage(I18n.t("آیا می‌خواهید شمارنده شماره‌گذاری فایل‌های ضبط صفر شود؟ با این کار نام اولین فایل ضبط بعدی از شماره ۰۱ شروع خواهد شد."))
                .setPositiveButton(I18n.t("بله، صفر کن")) { _, _ ->
                    appConfig.resetRecordingCounter()
                    val label = I18n.t("۰ (ضبط بعدی: ۰۱)")
                    txtVal.text = label
                    row.contentDescription = I18n.f("شمارنده فایل‌های ضبط: {0}", label)
                    val msg = I18n.t("شمارنده فایل‌های ضبط با موفقیت صفر شد. ضبط بعدی با شماره ۰۱ ذخیره می‌شود.")
                    AccessibilityHelper.announce(row, msg)
                    Toast.makeText(requireContext(), msg, Toast.LENGTH_LONG).show()
                }
                .setNegativeButton(I18n.t("انصراف"), null)
                .show()
        }

        MaterialAlertDialogBuilder(requireContext())
            .setTitle(I18n.t("تنظیمات جامع ضبط و ذخیره‌سازی"))
            .setView(scrollView)
            .setPositiveButton(I18n.t("ذخیره تنظیمات")) { _, _ ->
                appConfig.showRecordingsInChannels = draftShowInChannels
                appConfig.customRecordingsDir = draftCustomDir
                appConfig.videoRecFormat = draftVideoFormat
                appConfig.videoRecQuality = draftVideoQuality
                appConfig.recNamingPattern = draftNamingPattern
                appConfig.audioRecFormat = draftAudioFormat
                appConfig.audioRecBitrate = draftAudioBitrate
                appConfig.audioRecSampleRate = draftAudioSampleRate
                appConfig.audioRecChannels = draftAudioChannels

                val msg = I18n.t("تنظیمات ضبط با موفقیت ذخیره شد")
                Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()
            }
            .setNeutralButton(I18n.t("📁 مشاهده فایل‌ها")) { _, _ ->
                com.gmscreen.accessible.util.RecordingsDialogHelper.showRecordingsDialog(requireContext())
            }
            .setNegativeButton(I18n.t("انصراف"), null)
            .show()
    }

    private fun getVideoQualityTitle(quality: String): String {
        return when (quality.lowercase()) {
            "copy" -> I18n.t("کیفیت اصلی شبکه (کپی مستقیم - پیش‌فرض)")
            "high" -> I18n.t("فشرده‌سازی بسیار بالا (H.264 - CRF 18)")
            "medium" -> I18n.t("فشرده‌سازی متعادل (H.264 - CRF 23)")
            "low" -> I18n.t("فشرده‌سازی کم‌حجم (H.264 - 720p - CRF 28)")
            else -> quality
        }
    }

    private fun getNamingPatternTitle(pattern: String): String {
        return when (pattern.lowercase()) {
            "jalali_numeric" -> I18n.t("شمسی عددی (1405-08-27) [پیش‌فرض]")
            "jalali_month_year" -> I18n.t("شمسی با ماه و سال (27 آبان 1405)")
            "jalali_month" -> I18n.t("شمسی با ماه (27 آبان)")
            "gregorian" -> I18n.t("میلادی (2026-11-17)")
            else -> pattern
        }
    }

    private fun getSampleRateTitle(rate: String): String {
        return when (rate.lowercase()) {
            "auto" -> I18n.t("خودکار (نرخ شبکه رسیور - پیش‌فرض)")
            "44100" -> I18n.t("44100 هرتز (CD)")
            "48000" -> I18n.t("48000 هرتز (تلویزیون)")
            else -> I18n.f("{0} هرتز", rate)
        }
    }

    private fun openEpgSettingsDialog() {
        var draftAutoChannel = appConfig.autoAnnounceChannel
        var draftAutoEpg = appConfig.autoAnnounceEpg
        var draftEpgDetail = appConfig.epgAnnounceDetail
        var draftBackgroundEpg = appConfig.backgroundAnnounceEpg

        val scrollView = ScrollView(requireContext()).apply {
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        val contentLayout = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 20, 32, 20)
        }
        scrollView.addView(contentLayout)

        // 1. Auto announce channel (Direct 1-tap Toggle)
        addToggleSettingRow(
            contentLayout,
            I18n.t("۱. اعلام صوتی خودکار نام شبکه پس از تعویض"),
            draftAutoChannel,
            onText = I18n.t("روشن (اعلام خودکار نام و شماره)"),
            offText = I18n.t("خاموش (غیرفعال)")
        ) { newState ->
            draftAutoChannel = newState
        }

        // 2. EPG mode (Direct 1-tap Toggle)
        addToggleSettingRow(
            contentLayout,
            I18n.t("۲. نحوه اعلام جدول زمان‌بندی برنامه (EPG)"),
            draftAutoEpg,
            onText = I18n.t("خواندن خودکار پس از تعویض کانال"),
            offText = I18n.t("خواندن دستی از طریق منوی کانال (پیش‌فرض)")
        ) { newState ->
            draftAutoEpg = newState
        }

        // 3. EPG details
        val detailOptions = arrayOf(
            I18n.t("فقط عنوان برنامه در حال پخش (پیش‌فرض)"),
            I18n.t("عنوان برنامه به همراه ساعت شروع و پایان"),
            I18n.t("عنوان و ساعت برنامه فعلی + عنوان برنامه بعدی")
        )
        val getDetailTitle: (Int) -> String = { d ->
            if (d in detailOptions.indices) detailOptions[d] else detailOptions[0]
        }
        addSettingRow(contentLayout, I18n.t("۳. جزئیات اطلاعات اعلامی EPG"), getDetailTitle(draftEpgDetail)) { txtVal, row ->
            MaterialAlertDialogBuilder(requireContext())
                .setTitle(I18n.t("جزئیات اطلاعات اعلامی EPG"))
                .setSingleChoiceItems(detailOptions, draftEpgDetail.coerceIn(0, 2)) { dlg, which ->
                    draftEpgDetail = which
                    val label = getDetailTitle(draftEpgDetail)
                    txtVal.text = label
                    row.contentDescription = I18n.f("جزئیات EPG: {0}", label)
                    AccessibilityHelper.announce(row, label)
                    dlg.dismiss()
                }
                .setNegativeButton(I18n.t("انصراف"), null)
                .show()
        }

        // 4. Background EPG Announcement (Direct 1-tap Toggle)
        addToggleSettingRow(
            contentLayout,
            I18n.t("۴. اعلام جدول پخش برنامه (EPG) در پس‌زمینه"),
            draftBackgroundEpg,
            onText = I18n.t("روشن (اعلام خودکار هنگام کار با ریموت فیزیکی)"),
            offText = I18n.t("خاموش (غیرفعال - پیش‌فرض)")
        ) { newState ->
            draftBackgroundEpg = newState
        }

        MaterialAlertDialogBuilder(requireContext())
            .setTitle(I18n.t("تنظیمات راهنمای برنامه‌ها و اعلام خودکار"))
            .setView(scrollView)
            .setPositiveButton(I18n.t("ذخیره تنظیمات")) { _, _ ->
                appConfig.autoAnnounceChannel = draftAutoChannel
                appConfig.autoAnnounceEpg = draftAutoEpg
                appConfig.epgAnnounceDetail = draftEpgDetail
                appConfig.backgroundAnnounceEpg = draftBackgroundEpg

                val msg = I18n.t("تنظیمات راهنمای برنامه‌ها با موفقیت ذخیره شد")
                Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton(I18n.t("انصراف"), null)
            .show()
    }

    private fun openVoiceSettingsDialog() {
        var draftSound = appConfig.soundCuesEnabled

        val scrollView = ScrollView(requireContext()).apply {
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        val contentLayout = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 20, 32, 20)
        }
        scrollView.addView(contentLayout)

        // 1. Sound cues (Direct 1-tap Toggle)
        addToggleSettingRow(
            contentLayout,
            I18n.t("۱. پخش افکت‌های صوتی و بوق فرامین"),
            draftSound,
            onText = I18n.t("روشن (پخش بوق فرامین)"),
            offText = I18n.t("خاموش")
        ) { newState ->
            draftSound = newState
        }

        // 2. Voice Commands Customization & Management
        addSettingRow(contentLayout, I18n.t("۲. مدیریت و شخصی‌سازی فرامین صوتی رسیور"), I18n.t("مشاهده، ویرایش، افزودن، همگام‌سازی و بازنشانی فرامین")) { _, _ ->
            VoiceCustomizationDialogHelper.showVoiceCustomizationMenu(requireContext(), repository)
        }

        MaterialAlertDialogBuilder(requireContext())
            .setTitle(I18n.t("تنظیمات کنترل صوتی و فرامین"))
            .setView(scrollView)
            .setPositiveButton(I18n.t("ذخیره تنظیمات")) { _, _ ->
                appConfig.soundCuesEnabled = draftSound
                val msg = I18n.t("تنظیمات صوتی با موفقیت ذخیره شد")
                Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton(I18n.t("انصراف"), null)
            .show()
    }

    private fun openQuickAccessSettingsDialog() {
        var draftQuickAccess = appConfig.quickAccessEnabled
        var draftShowVolumeStepButtons = appConfig.showVolumeStepButtons

        val scrollView = ScrollView(requireContext()).apply {
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        val contentLayout = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 20, 32, 20)
        }
        scrollView.addView(contentLayout)

        // 1. Quick access button visibility (Direct 1-tap Toggle)
        addToggleSettingRow(
            contentLayout,
            I18n.t("۱. نمایش کلید دسترسی سریع بالای صفحه"),
            draftQuickAccess,
            onText = I18n.t("روشن (نمایش در بالای برنامه)"),
            offText = I18n.t("خاموش (مخفی)")
        ) { newState ->
            draftQuickAccess = newState
        }

        // 2. Volume step buttons (Direct 1-tap Toggle)
        addToggleSettingRow(
            contentLayout,
            I18n.t("۲. نمایش دکمه‌های کم و زیاد ولوم در پنل"),
            draftShowVolumeStepButtons,
            onText = I18n.t("روشن (نمایش دکمه‌های کاهش و افزایش)"),
            offText = I18n.t("خاموش (مخفی - پیش‌فرض)")
        ) { newState ->
            draftShowVolumeStepButtons = newState
        }

        // 3. Volume step size (1-step / 5% / 10%)
        var draftVolumeStepInQuick = appConfig.volumeStep
        val getStepTitle: (Int) -> String = { step ->
            val maxHw = appConfig.stbMaxVolume
            when (step) {
                10 -> I18n.tr("۱۰ درصد (۰ تا ۱۰۰٪)", "10% Step (0–100%)", "١٠٪ (٠ إلى ١٠٠٪)")
                5 -> I18n.tr("۵ درصد (۰ تا ۱۰۰٪)", "5% Step (0–100%)", "٥٪ (٠ إلى ١٠٠٪)")
                else -> I18n.tr("۱ پله تک‌تک و دقیق (۰ تا $maxHw — پیش‌فرض)", "1-Step Precise (0–$maxHw Hardware Levels - Default)", "خطوة واحدة دقيقة (٠ إلى $maxHw - افتراضي)")
            }
        }
        var quickStepValView: TextView? = null
        addSettingRow(contentLayout, I18n.t("۳. مقدار حرکت نوار لغزنده صدا (گام ولوم)"), getStepTitle(draftVolumeStepInQuick)) { txtVal, row ->
            quickStepValView = txtVal
            val maxHw = appConfig.stbMaxVolume
            val opts = arrayOf(
                I18n.tr("۱ پله تک‌تک و دقیق (۰ تا $maxHw — پیش‌فرض)", "1-Step Precise (0–$maxHw Hardware Levels - Default)", "خطوة واحدة دقيقة (٠ إلى $maxHw - افتراضي)"),
                I18n.tr("۵ درصد (۰ تا ۱۰۰٪)", "5% Step (0–100%)", "٥٪ (٠ إلى ١٠٠٪)"),
                I18n.tr("۱۰ درصد (۰ تا ۱۰۰٪)", "10% Step (0–100%)", "١٠٪ (٠ إلى ١٠٠٪)")
            )
            val currentIdx = when (draftVolumeStepInQuick) {
                10 -> 2
                5 -> 1
                else -> 0
            }
            MaterialAlertDialogBuilder(requireContext())
                .setTitle(I18n.t("انتخاب مقدار حرکت نوار لغزنده صدا"))
                .setSingleChoiceItems(opts, currentIdx) { dlg, which ->
                    draftVolumeStepInQuick = when (which) {
                        1 -> 5
                        2 -> 10
                        else -> 1
                    }
                    val label = getStepTitle(draftVolumeStepInQuick)
                    txtVal.text = label
                    row.contentDescription = I18n.f("گام تغییر ولوم: {0}", label)
                    AccessibilityHelper.announce(row, label)
                    dlg.dismiss()
                }
                .setNegativeButton(I18n.t("انصراف"), null)
                .show()
        }

        // 4. Receiver Max Volume Steps (25 default, 30, 32, 35, 50, 100, custom)
        val getMaxVolSummary: (Int) -> String = { m ->
            I18n.tr(
                "$m پله (به‌خاطر تفاوت مدل رسیورها؛ راهنما در بخش «تنظیم دقیق پله‌های صدای رسیور»)",
                "$m steps (varies by receiver model — see Manual: Calibrating Receiver Volume Steps)",
                "$m درجة (يختلف حسب الرسيفر — راجع قسم ضبط درجات صوت الرسيفر بالدليل)"
            )
        }
        addSettingRow(
            contentLayout,
            I18n.tr("۴. سقف پله‌های صدای رسیور (حداکثر ولوم دستگاه)", "4. Receiver Max Volume Steps", "4. الحد الأقصى لدرجات صوت الرسيفر"),
            getMaxVolSummary(appConfig.stbMaxVolume)
        ) { txtVal, row ->
            QuickAccessDialog.showMaxVolumeStepsDialog(requireContext(), appConfig) { newMax ->
                val summary = getMaxVolSummary(newMax)
                txtVal.text = summary
                row.contentDescription = summary
                quickStepValView?.text = getStepTitle(draftVolumeStepInQuick)
            }
        }

        // 5. Customize quick access items
        val getQuickItemsSummary: () -> String = {
            val count = appConfig.quickAccessItems.size
            I18n.f("{0} کلید انتخاب شده (کلیک برای ویرایش)", count)
        }
        addSettingRow(contentLayout, I18n.tr("۵. سفارشی‌سازی کلیدها و چینش پنل دسترسی سریع", "5. Customize Quick Access Buttons & Layout", "5. تخصيص أزرار لوحة الوصول السريع"), getQuickItemsSummary()) { txtVal, row ->
            QuickAccessDialog.showCustomizeKeysDialog(requireContext(), appConfig) {
                val summary = getQuickItemsSummary()
                txtVal.text = summary
                row.contentDescription = I18n.f("سفارشی‌سازی کلیدها: {0}", summary)
            }
        }

        // 6. Test and open Quick Access Dialog directly
        addSettingRow(contentLayout, I18n.tr("۶. آزمایش و باز کردن پنل دسترسی سریع", "6. Test & Open Quick Access Panel", "6. تجربة وفتح لوحة الوصول السريع"), I18n.t("برای مشاهده پنل لمس کنید")) { _, _ ->
            QuickAccessDialog.show(requireActivity())
        }

        com.gmscreen.accessible.util.ThemeHelper.applyToViewTree(scrollView)
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(I18n.t("تنظیمات پنل دسترسی سریع رسیور"))
            .setView(scrollView)
            .setPositiveButton(I18n.t("ذخیره تنظیمات")) { _, _ ->
                appConfig.quickAccessEnabled = draftQuickAccess
                appConfig.showVolumeStepButtons = draftShowVolumeStepButtons
                appConfig.volumeStep = draftVolumeStepInQuick

                (activity as? com.gmscreen.accessible.ui.MainActivity)?.updateQuickAccessVisibility()

                val msg = I18n.t("تنظیمات پنل دسترسی سریع ذخیره شد")
                AccessibilityHelper.announce(null, msg)
                Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton(I18n.t("انصراف"), null)
            .show()
    }

    private fun openAccessibilitySettingsDialog() {
        var draftHaptic = appConfig.hapticFeedbackEnabled
        var draftKeepGlobal = appConfig.keepGlobalChannelNum
        var draftJumpFirst = appConfig.showJumpToFirstChannel
        var draftJumpLast = appConfig.showJumpToLastChannel
        var draftSeparateAudio = appConfig.separateAudioToBluetooth
        var draftShowRecordings = appConfig.showRecordingsInChannels
        var draftShowRefresh = appConfig.showRefreshInChannels
        var draftShowMic = appConfig.showMicInChannels
        var draftVolumeStep = appConfig.volumeStep
        var draftAutoSelectSat = appConfig.autoSelectCurrentSatellite
        var draftDockPlayVideo = appConfig.showPlayVideoInChannels
        var draftDockPlayAudio = appConfig.showPlayAudioInChannels
        var draftDockRecVideo = appConfig.showRecordVideoInChannels
        var draftDockRecAudio = appConfig.showRecordAudioInChannels
        var draftDockEpg = appConfig.showEpgInChannels
        var draftDockInfo = appConfig.showChannelInfoInChannels

        val scrollView = ScrollView(requireContext()).apply {
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        val contentLayout = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 20, 32, 20)
        }
        scrollView.addView(contentLayout)

        // 1. Haptic feedback (Direct 1-tap Toggle)
        addToggleSettingRow(
            contentLayout,
            I18n.t("۱. ویبره و بازخورد لمسی (Haptic Feedback)"),
            draftHaptic,
            onText = I18n.t("روشن (لرزش هنگام لمس کلیدها)"),
            offText = I18n.t("خاموش")
        ) { newState ->
            draftHaptic = newState
        }

        // 2. Keep global channel number (Direct 1-tap Toggle)
        addToggleSettingRow(
            contentLayout,
            I18n.t("۲. حفظ شماره سراسری کانال‌ها در فیلترها"),
            draftKeepGlobal,
            onText = I18n.t("روشن (حفظ شماره اصلی شبکه در کل رسیور)"),
            offText = I18n.t("خاموش (شماره‌گذاری از ۱ در فیلتر)")
        ) { newState ->
            draftKeepGlobal = newState
        }

        // 3. Separate audio output to Bluetooth
        val getAudioRouteTitle: (Boolean) -> String = { enabled ->
            if (enabled) I18n.t("هدایت به هندزفری بلوتوث (جداسازی از اسپیکر گوشی و تاک‌بک)") else I18n.t("پیش‌فرض سیستم (پخش معمول گوشی)")
        }
        addSettingRow(
            contentLayout,
            I18n.tr("۳. تفکیک خروجی صدای شبکه و تاک‌بک", "3. Separate Channel Audio & Screen Reader Output", "3. فصل صوت القناة عن مخرج قارئ الشاشة"),
            getAudioRouteTitle(draftSeparateAudio)
        ) { txtVal, row ->
            val opts = arrayOf(
                I18n.t("پیش‌فرض سیستم (پخش عادی بدون تفکیک)"),
                I18n.t("هدایت مستقیم صدای برنامه به هندزفری بلوتوث"),
                I18n.t("⚙️ باز کردن تنظیمات صدای جداگانه سامسونگ (Separate App Sound)")
            )
            val dlg = MaterialAlertDialogBuilder(requireContext())
                .setTitle(I18n.t("تنظیم خروجی صدای برنامه و تاک‌بک"))
                .setItems(opts) { _, which ->
                    when (which) {
                        0 -> {
                            draftSeparateAudio = false
                            val label = getAudioRouteTitle(draftSeparateAudio)
                            txtVal.text = label
                            row.contentDescription = I18n.f("تفکیک خروجی صدا: {0}", label)
                            AccessibilityHelper.announce(row, label)
                        }
                        1 -> {
                            draftSeparateAudio = true
                            val label = getAudioRouteTitle(draftSeparateAudio)
                            txtVal.text = label
                            row.contentDescription = I18n.f("تفکیک خروجی صدا: {0}", label)
                            AccessibilityHelper.announce(row, label)
                        }
                        2 -> {
                            try {
                                val intent = Intent("com.samsung.android.setting.SEPARATE_APP_SOUND")
                                startActivity(intent)
                            } catch (_: Exception) {
                                try {
                                    startActivity(Intent(android.provider.Settings.ACTION_SOUND_SETTINGS))
                                } catch (_: Exception) {
                                    Toast.makeText(requireContext(), I18n.t("تنظیمات صوتی در این دستگاه باز نشد"), Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                    }
                }
                .setNegativeButton(I18n.t("انصراف"), null)
                .show()
            I18n.applyDirection(dlg)
        }

        // 4. Volume slider step
        val getVolumeStepTitle: (Int) -> String = { step ->
            val maxHw = appConfig.stbMaxVolume
            when (step) {
                10 -> I18n.tr("۱۰ درصد (۰ تا ۱۰۰٪)", "10% Step (0–100%)", "١٠٪ (٠ إلى ١٠٠٪)")
                5 -> I18n.tr("۵ درصد (۰ تا ۱۰۰٪)", "5% Step (0–100%)", "٥٪ (٠ إلى ١٠٠٪)")
                else -> I18n.tr("۱ پله تک‌تک و دقیق (۰ تا $maxHw — پیش‌فرض)", "1-Step Precise (0–$maxHw Hardware Levels - Default)", "خطوة واحدة دقيقة (٠ إلى $maxHw - افتراضي)")
            }
        }
        var accStepValView: TextView? = null
        addSettingRow(
            contentLayout,
            I18n.tr("۴. گام تغییر ولوم لغزنده رسیور (اسلایدر دسترسی سریع)", "4. Receiver Volume Step Size (Quick Slider)", "4. خطوة تغيير صوت الرسيفر (شريط الوصول السريع)"),
            getVolumeStepTitle(draftVolumeStep)
        ) { txtVal, row ->
            accStepValView = txtVal
            val maxHw = appConfig.stbMaxVolume
            val opts = arrayOf(
                I18n.tr("۱ پله تک‌تک و دقیق (۰ تا $maxHw — پیش‌فرض)", "1-Step Precise (0–$maxHw Hardware Levels - Default)", "خطوة واحدة دقيقة (٠ إلى $maxHw - افتراضي)"),
                I18n.tr("۵ درصد (۰ تا ۱۰۰٪)", "5% Step (0–100%)", "٥٪ (٠ إلى ١٠٠٪)"),
                I18n.tr("۱۰ درصد (۰ تا ۱۰۰٪)", "10% Step (0–100%)", "١٠٪ (٠ إلى ١٠٠٪)")
            )
            val currentIdx = when (draftVolumeStep) {
                10 -> 2
                5 -> 1
                else -> 0
            }
            val dlg = MaterialAlertDialogBuilder(requireContext())
                .setTitle(I18n.t("گام تغییر ولوم صدای رسیور"))
                .setSingleChoiceItems(opts, currentIdx) { d, which ->
                    draftVolumeStep = when (which) {
                        1 -> 5
                        2 -> 10
                        else -> 1
                    }
                    val label = getVolumeStepTitle(draftVolumeStep)
                    txtVal.text = label
                    row.contentDescription = I18n.f("گام تغییر ولوم: {0}", label)
                    AccessibilityHelper.announce(row, label)
                    d.dismiss()
                }
                .setNegativeButton(I18n.t("انصراف"), null)
                .show()
            I18n.applyDirection(dlg)
        }

        // 4b. Receiver Max Volume Steps
        val getAccMaxVolSummary: (Int) -> String = { m ->
            I18n.tr(
                "$m پله (پیش‌فرض ۲۵؛ راهنما در بخش «تنظیم دقیق پله‌های صدای رسیور»)",
                "$m steps (default 25 — see User Manual: Calibrating Receiver Volume Steps)",
                "$m درجة (الافتراضي ٢٥ — راجع دليل المستخدم: ضبط درجات صوت الرسيفر)"
            )
        }
        addSettingRow(
            contentLayout,
            I18n.tr("سقف پله‌های صدای رسیور (حداکثر ولوم)", "Receiver Max Volume Steps", "الحد الأقصى لدرجات صوت الرسيفر"),
            getAccMaxVolSummary(appConfig.stbMaxVolume)
        ) { txtVal, row ->
            QuickAccessDialog.showMaxVolumeStepsDialog(requireContext(), appConfig) { newMax ->
                val summary = getAccMaxVolSummary(newMax)
                txtVal.text = summary
                row.contentDescription = summary
                accStepValView?.text = getVolumeStepTitle(draftVolumeStep)
            }
        }

        // 5. Auto-select current channel's satellite on connect
        addToggleSettingRow(
            contentLayout,
            I18n.tr("۵. انتخاب خودکار ماهواره کانال فعلی هنگام اتصال", "5. Auto-Filter Active Satellite on Connect", "5. تحديد قمر القناة الحالية تلقائياً عند الاتصال"),
            draftAutoSelectSat,
            onText = I18n.t("روشن (فیلتر خودکار روی ماهواره کانال فعلی با شماره رسیور)"),
            offText = I18n.t("خاموش (نمایش همه ماهواره‌ها)")
        ) { newState ->
            draftAutoSelectSat = newState
        }

        // 6. Grouped Submenu for ALL 11 Channels Screen Buttons (dock + recordings + refresh + mic + jump first/last)
        val getDockSummary: () -> String = {
            val activeCount = listOf(
                draftDockPlayVideo, draftDockPlayAudio, draftDockRecVideo,
                draftDockRecAudio, draftDockEpg, draftDockInfo,
                draftShowRecordings, draftShowRefresh, draftShowMic,
                draftJumpFirst, draftJumpLast
            ).count { it }
            I18n.tr(
                "$activeCount از ۱۱ کلید فعال (برای انتخاب و مدیریت کامل دکمه‌ها لمس کنید)",
                "$activeCount of 11 buttons visible (Tap to configure all)",
                "$activeCount من أصل 11 زراً ظاهراً (انقر للتخصيص الكامل)"
            )
        }
        addSettingRow(
            contentLayout,
            I18n.tr(
                "۶. مدیریت نمایش و مخفی‌سازی کلیدهای صفحه کانال‌ها (۱۱ کلید)",
                "6. Manage Channels Screen Buttons Visibility (11 Buttons)",
                "6. إدارة إظهار وإخفاء أزرار شاشة القنوات (11 زراً)"
            ),
            getDockSummary()
        ) { txtVal, row ->
            openChannelDockVisibilityDialog(
                draftDockPlayVideo, draftDockPlayAudio, draftDockRecVideo,
                draftDockRecAudio, draftDockEpg, draftDockInfo,
                draftShowRecordings, draftShowRefresh, draftShowMic,
                draftJumpFirst, draftJumpLast
            ) { v, a, rv, ra, epg, info, recs, ref, mic, jFirst, jLast ->
                draftDockPlayVideo = v
                draftDockPlayAudio = a
                draftDockRecVideo = rv
                draftDockRecAudio = ra
                draftDockEpg = epg
                draftDockInfo = info
                draftShowRecordings = recs
                draftShowRefresh = ref
                draftShowMic = mic
                draftJumpFirst = jFirst
                draftJumpLast = jLast
                val sum = getDockSummary()
                txtVal.text = sum
                row.contentDescription = sum
                AccessibilityHelper.announce(row, sum)
            }
        }

        I18n.applyDirection(scrollView)
        com.gmscreen.accessible.util.ThemeHelper.applyToViewTree(scrollView)
        val mainDlg = MaterialAlertDialogBuilder(requireContext())
            .setTitle(I18n.t("تنظیمات دسترس‌پذیری، ویبره و خروجی صدا"))
            .setView(scrollView)
            .setPositiveButton(I18n.t("ذخیره تنظیمات")) { _, _ ->
                appConfig.hapticFeedbackEnabled = draftHaptic
                appConfig.keepGlobalChannelNum = draftKeepGlobal
                appConfig.showRecordingsInChannels = draftShowRecordings
                appConfig.showRefreshInChannels = draftShowRefresh
                appConfig.showMicInChannels = draftShowMic
                appConfig.showJumpToFirstChannel = draftJumpFirst
                appConfig.showJumpToLastChannel = draftJumpLast
                appConfig.separateAudioToBluetooth = draftSeparateAudio
                appConfig.volumeStep = draftVolumeStep
                appConfig.autoSelectCurrentSatellite = draftAutoSelectSat
                appConfig.showPlayVideoInChannels = draftDockPlayVideo
                appConfig.showPlayAudioInChannels = draftDockPlayAudio
                appConfig.showRecordVideoInChannels = draftDockRecVideo
                appConfig.showRecordAudioInChannels = draftDockRecAudio
                appConfig.showEpgInChannels = draftDockEpg
                appConfig.showChannelInfoInChannels = draftDockInfo

                val msg = I18n.t("تنظیمات دسترس‌پذیری با موفقیت ذخیره شد")
                AccessibilityHelper.announce(null, msg)
                Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton(I18n.t("انصراف"), null)
            .show()
        I18n.applyDirection(mainDlg)
    }

    private fun openChannelDockVisibilityDialog(
        initPlayVideo: Boolean,
        initPlayAudio: Boolean,
        initRecVideo: Boolean,
        initRecAudio: Boolean,
        initEpg: Boolean,
        initInfo: Boolean,
        initRecordings: Boolean,
        initRefresh: Boolean,
        initMic: Boolean,
        initJumpFirst: Boolean,
        initJumpLast: Boolean,
        onApply: (Boolean, Boolean, Boolean, Boolean, Boolean, Boolean, Boolean, Boolean, Boolean, Boolean, Boolean) -> Unit
    ) {
        var pv = initPlayVideo
        var pa = initPlayAudio
        var rv = initRecVideo
        var ra = initRecAudio
        var epg = initEpg
        var info = initInfo
        var recs = initRecordings
        var ref = initRefresh
        var mic = initMic
        var jFirst = initJumpFirst
        var jLast = initJumpLast

        val scrollView = ScrollView(requireContext()).apply {
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        val contentLayout = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 20, 32, 20)
        }
        scrollView.addView(contentLayout)

        val onLbl = I18n.t("نمایش داده شود")
        val offLbl = I18n.t("مخفی باشد")

        addToggleSettingRow(contentLayout, I18n.tr("۱. دکمه پخش ویدیو در نوار کانال‌ها", "1. Play Video button", "1. زر تشغيل الفيديو"), pv, onLbl, offLbl) { pv = it }
        addToggleSettingRow(contentLayout, I18n.tr("۲. دکمه پخش صوتی در نوار کانال‌ها", "2. Play Audio button", "2. زر التشغيل الصوتي"), pa, onLbl, offLbl) { pa = it }
        addToggleSettingRow(contentLayout, I18n.tr("۳. دکمه ضبط ویدیویی در نوار کانال‌ها", "3. Video Record button", "3. زر تسجيل الفيديو"), rv, onLbl, offLbl) { rv = it }
        addToggleSettingRow(contentLayout, I18n.tr("۴. دکمه ضبط صوتی در نوار کانال‌ها", "4. Audio Record button", "4. زر التسجيل الصوتي"), ra, onLbl, offLbl) { ra = it }
        addToggleSettingRow(contentLayout, I18n.tr("۵. دکمه جدول پخش (EPG) در نوار کانال‌ها", "5. Program Guide (EPG) button", "5. زر دليل البرامج (EPG)"), epg, onLbl, offLbl) { epg = it }
        addToggleSettingRow(contentLayout, I18n.tr("۶. دکمه مشخصات شبکه در نوار کانال‌ها", "6. Channel Info button", "6. زر معلومات القناة"), info, onLbl, offLbl) { info = it }
        addToggleSettingRow(contentLayout, I18n.tr("۷. دکمه مشاهده فایل‌های ضبطی گوشی", "7. View Recordings button (Bottom Bar)", "7. زر عرض تسجيلات الهاتف (الشريط السفلي)"), recs, onLbl, offLbl) { recs = it }
        addToggleSettingRow(contentLayout, I18n.tr("۸. دکمه به‌روزرسانی لیست کانال‌ها", "8. Refresh Channels button (Bottom Bar)", "8. زر تحديث القنوات (الشريط السفلي)"), ref, onLbl, offLbl) { ref = it }
        addToggleSettingRow(contentLayout, I18n.tr("۹. دکمه دستیار صوتی (شنیدن مستقیم)", "9. Voice Assistant Mic button (Bottom Bar)", "9. زر المساعد الصوتي (الشريط السفلي)"), mic, onLbl, offLbl) { mic = it }
        addToggleSettingRow(contentLayout, I18n.tr("۱۰. دکمه رفتن به اولین کانال (کانال ۱)", "10. Jump to First Channel button (Top Bar)", "10. زر الانتقال لأول قناة (الشريط العلوي)"), jFirst, onLbl, offLbl) { jFirst = it }
        addToggleSettingRow(contentLayout, I18n.tr("۱۱. دکمه رفتن به آخرین کانال", "11. Jump to Last Channel button (Top Bar)", "11. زر الانتقال لآخر قناة (الشريط العلوي)"), jLast, onLbl, offLbl) { jLast = it }

        I18n.applyDirection(scrollView)
        com.gmscreen.accessible.util.ThemeHelper.applyToViewTree(scrollView)
        val subDlg = MaterialAlertDialogBuilder(requireContext())
            .setTitle(I18n.tr("کلیدهای صفحه کانال‌ها (۱۱ کلید)", "Channels Screen Buttons (11 Buttons)", "أزرار شاشة القنوات (11 زراً)"))
            .setView(scrollView)
            .setPositiveButton(I18n.tr("تأیید و اعمال", "Apply", "تطبيق")) { _, _ ->
                onApply(pv, pa, rv, ra, epg, info, recs, ref, mic, jFirst, jLast)
            }
            .setNegativeButton(I18n.t("انصراف"), null)
            .show()
        I18n.applyDirection(subDlg)
    }

    private fun openGeneralSettingsDialog() {
        val oldLang = appConfig.appLanguage
        val oldTheme = appConfig.appTheme
        var draftLang = oldLang
        var draftTheme = oldTheme
        var draftLandscape = appConfig.videoLandscapeOrientation

        val langTitle: (String) -> String = { code ->
            when (code) {
                "en" -> I18n.t("English (پیش‌فرض جهانی)")
                "ar" -> I18n.t("العربية (RTL)")
                else -> I18n.t("فارسی (RTL)")
            }
        }
        val themeTitle: (String) -> String = { th ->
            when (th) {
                "light" -> I18n.t("تم روشن (Daylight Light)")
                "oled" -> I18n.t("تم تمام‌مشکی OLED (Pure Black)")
                else -> I18n.t("تم تاریک استودیویی (Dark Studio)")
            }
        }

        val scrollView = ScrollView(requireContext()).apply {
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        val contentLayout = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 20, 32, 20)
        }
        scrollView.addView(contentLayout)

        addSettingRow(contentLayout, I18n.t("۱. زبان برنامه (App Language)"), langTitle(draftLang)) { txtVal, row ->
            val codes = arrayOf("en", "ar", "fa")
            val labels = arrayOf(I18n.t("English (پیش‌فرض جهانی)"), I18n.t("العربية"), I18n.t("فارسی"))
            val curIdx = codes.indexOf(draftLang).coerceAtLeast(0)
            MaterialAlertDialogBuilder(requireContext())
                .setTitle(I18n.t("انتخاب زبان برنامه"))
                .setSingleChoiceItems(labels, curIdx) { dlg, which ->
                    draftLang = codes[which]
                    val lbl = langTitle(draftLang)
                    txtVal.text = lbl
                    row.contentDescription = I18n.f("زبان برنامه: {0}", lbl)
                    AccessibilityHelper.announce(row, lbl)
                    dlg.dismiss()
                }
                .setNegativeButton(I18n.t("انصراف"), null)
                .show()
        }

        addSettingRow(contentLayout, I18n.t("۲. تم ظاهری برنامه (Visual Theme)"), themeTitle(draftTheme)) { txtVal, row ->
            val codes = arrayOf("dark", "light", "oled")
            val labels = arrayOf(
                I18n.t("تم تاریک استودیویی (Dark Studio)"),
                I18n.t("تم روشن (Daylight Light)"),
                I18n.t("تم تمام‌مشکی OLED (Pure Black)")
            )
            val curIdx = codes.indexOf(draftTheme).coerceAtLeast(0)
            MaterialAlertDialogBuilder(requireContext())
                .setTitle(I18n.t("انتخاب تم ظاهری"))
                .setSingleChoiceItems(labels, curIdx) { dlg, which ->
                    draftTheme = codes[which]
                    val lbl = themeTitle(draftTheme)
                    txtVal.text = lbl
                    row.contentDescription = I18n.f("تم ظاهری: {0}", lbl)
                    AccessibilityHelper.announce(row, lbl)
                    dlg.dismiss()
                }
                .setNegativeButton(I18n.t("انصراف"), null)
                .show()
        }

        // 3. Live Video Screen Orientation (for sighted viewing, 100% fullscreen in landscape)
        addToggleSettingRow(
            contentLayout,
            I18n.tr(
                "۳. جهت صفحه در پخش زنده ویدیویی (مناسب افراد بینا)",
                "3. Live Video Player Orientation (For Sighted Viewing)",
                "3. اتجاه شاشة البث المباشر للفيديو (للمبصرين)"
            ),
            draftLandscape,
            onText = I18n.tr(
                "افقی تمام‌صفحه ۱۰۰٪ (Landscape - تصویر لبه به لبه بدون حاشیه برای تماشا)",
                "100% Fullscreen Landscape (Immersive edge-to-edge video for sighted viewing)",
                "أفقي بملء الشاشة 100% (شاشة كاملة بدون حواف للمشاهدة)"
            ),
            offText = I18n.tr(
                "عمودی (Portrait - مناسب جابه‌جایی سریع و کار با صفحه‌خوان)",
                "Portrait (Vertical layout, convenient for quick navigation & screen readers)",
                "عمودي (مناسب للتنقل السريع واستخدام قارئ الشاشة)"
            )
        ) { newState ->
            draftLandscape = newState
        }

        I18n.applyDirection(scrollView)
        com.gmscreen.accessible.util.ThemeHelper.applyToViewTree(scrollView)
        val genDlg = MaterialAlertDialogBuilder(requireContext())
            .setTitle(
                I18n.tr(
                    "تنظیمات عمومی برنامه (زبان، تم و تصویر)",
                    "General Settings (Language, Theme & Video)",
                    "الإعدادات العامة (اللغة، المظهر والفيديو)"
                )
            )
            .setView(scrollView)
            .setPositiveButton(I18n.t("ذخیره تنظیمات")) { _, _ ->
                val langChanged = draftLang != oldLang
                val themeChanged = draftTheme != oldTheme
                appConfig.videoLandscapeOrientation = draftLandscape
                appConfig.appTheme = draftTheme
                com.gmscreen.accessible.util.ThemeHelper.applyNightMode(draftTheme)
                if (langChanged) {
                    appConfig.appLanguage = draftLang
                    com.gmscreen.accessible.voice.VoiceCustomizationManager.reloadForLanguage(requireContext())
                    com.gmscreen.accessible.util.I18n.setLanguageAndApply(activity, draftLang, 5)
                } else if (themeChanged) {
                    GMScreenApplication.instance.isUiRecreating = true
                    GMScreenApplication.instance.pendingTabAfterRecreate = 5
                    activity?.recreate()
                }
                val msg = I18n.t("تنظیمات عمومی با موفقیت اعمال شد")
                AccessibilityHelper.announce(null, msg)
                Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton(I18n.t("انصراف"), null)
            .show()
        I18n.applyDirection(genDlg)
    }





    private fun openNotificationSettingsDialog() {
        var draftMaster = appConfig.notificationsMasterEnabled
        var draftAudioStart = appConfig.notifPhoneAudioStartEnabled
        var draftAudioEnd = appConfig.notifPhoneAudioEndEnabled
        var draftVideoStart = appConfig.notifPhoneVideoStartEnabled
        var draftVideoEnd = appConfig.notifPhoneVideoEndEnabled
        var draftStbStart = appConfig.notifStbStartEnabled
        var draftStbEnd = appConfig.notifStbEndEnabled
        var draftBgAudioControls = appConfig.notifBackgroundAudioControlsEnabled

        val scrollView = ScrollView(requireContext()).apply {
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        val contentLayout = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 20, 32, 20)
        }
        scrollView.addView(contentLayout)

        addToggleSettingRow(
            contentLayout,
            I18n.t("۱. فعال‌سازی کلی اعلان‌های برنامه (Master)"),
            draftMaster,
            onText = I18n.t("روشن (اعلان‌ها طبق تنظیمات زیر ارسال می‌شوند)"),
            offText = I18n.t("خاموش (کلیه اعلان‌های ضبط و کنترل صوتی غیرفعال)")
        ) { newState ->
            draftMaster = newState
        }

        addToggleSettingRow(
            contentLayout,
            I18n.t("۲. اعلان حین ضبط صوتی گوشی (با زمان و دکمه توقف)"),
            draftAudioStart,
            onText = I18n.t("روشن"),
            offText = I18n.t("خاموش")
        ) { newState ->
            draftAudioStart = newState
        }

        addToggleSettingRow(
            contentLayout,
            I18n.t("۳. اعلان پایان ضبط صوتی گوشی"),
            draftAudioEnd,
            onText = I18n.t("روشن"),
            offText = I18n.t("خاموش")
        ) { newState ->
            draftAudioEnd = newState
        }

        addToggleSettingRow(
            contentLayout,
            I18n.t("۴. اعلان حین ضبط تصویری گوشی (با زمان و دکمه توقف)"),
            draftVideoStart,
            onText = I18n.t("روشن"),
            offText = I18n.t("خاموش")
        ) { newState ->
            draftVideoStart = newState
        }

        addToggleSettingRow(
            contentLayout,
            I18n.t("۵. اعلان پایان ضبط تصویری گوشی"),
            draftVideoEnd,
            onText = I18n.t("روشن"),
            offText = I18n.t("خاموش")
        ) { newState ->
            draftVideoEnd = newState
        }

        addToggleSettingRow(
            contentLayout,
            I18n.t("۶. اعلان حین ضبط روی فلش رسیور (با زمان و دکمه توقف)"),
            draftStbStart,
            onText = I18n.t("روشن"),
            offText = I18n.t("خاموش")
        ) { newState ->
            draftStbStart = newState
        }

        addToggleSettingRow(
            contentLayout,
            I18n.t("۷. اعلان پایان ضبط روی فلش رسیور"),
            draftStbEnd,
            onText = I18n.t("روشن"),
            offText = I18n.t("خاموش")
        ) { newState ->
            draftStbEnd = newState
        }

        addToggleSettingRow(
            contentLayout,
            I18n.t("۸. نمایش دکمه‌های پخش صوتی در اعلان پس‌زمینه"),
            draftBgAudioControls,
            onText = I18n.t("روشن (نمایش توقف موقت و بستن هنگام پخش در پس‌زمینه)"),
            offText = I18n.t("خاموش (عدم نمایش کنترل‌های پخش صوتی در اعلان)")
        ) { newState ->
            draftBgAudioControls = newState
        }

        com.gmscreen.accessible.util.ThemeHelper.applyToViewTree(scrollView)
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(I18n.t("تنظیمات اعلان‌ها و هشدارها"))
            .setView(scrollView)
            .setPositiveButton(I18n.t("ذخیره تنظیمات")) { _, _ ->
                appConfig.notificationsMasterEnabled = draftMaster
                appConfig.notifPhoneAudioStartEnabled = draftAudioStart
                appConfig.notifPhoneAudioEndEnabled = draftAudioEnd
                appConfig.notifPhoneVideoStartEnabled = draftVideoStart
                appConfig.notifPhoneVideoEndEnabled = draftVideoEnd
                appConfig.notifStbStartEnabled = draftStbStart
                appConfig.notifStbEndEnabled = draftStbEnd
                appConfig.notifBackgroundAudioControlsEnabled = draftBgAudioControls

                com.gmscreen.accessible.service.GMScreenBackgroundService.updateServiceNotificationIfRunning()

                val msg = I18n.t("تنظیمات اعلان‌ها با موفقیت ذخیره شد")
                AccessibilityHelper.announce(containerSettingsList, msg)
                Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton(I18n.t("انصراف"), null)
            .show()
    }

    private fun openHelpBrowser() {
        InternalBrowserActivity.open(requireContext(), com.gmscreen.accessible.util.I18n.helpAsset("help"), I18n.t("کتابچه راهنمای جامع کاربری"))
    }

    private fun openVoiceHelpBrowser() {
        InternalBrowserActivity.open(requireContext(), com.gmscreen.accessible.util.I18n.helpAsset("voice_help"), I18n.t("راهنمای کامل فرامین صوتی"))
    }

    private fun openAboutBrowser() {
        InternalBrowserActivity.open(requireContext(), com.gmscreen.accessible.util.I18n.helpAsset("about"), I18n.t("درباره GM Screen و مشخصات سازنده"))
    }
}
