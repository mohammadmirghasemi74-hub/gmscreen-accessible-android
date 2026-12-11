package com.gmscreen.accessible.ui.dialog

import com.gmscreen.accessible.util.I18n
import android.app.Activity
import android.content.Context
import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.viewpager2.widget.ViewPager2
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.gmscreen.accessible.GMScreenApplication
import com.gmscreen.accessible.R
import com.gmscreen.accessible.player.StreamRecorderManager
import com.gmscreen.accessible.protocol.RcuKey
import com.gmscreen.accessible.util.AccessibilityHelper
import com.gmscreen.accessible.util.AppConfig
import com.gmscreen.accessible.util.AppLogger
import com.gmscreen.accessible.util.StatusHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

object QuickAccessDialog {

    private sealed class VolumeCommand {
        data class ResetToZero(val maxSteps: Int) : VolumeCommand()
        data class ForceMax(val maxSteps: Int) : VolumeCommand()
        data class StepDelta(val delta: Int) : VolumeCommand()
    }

    private val volumeScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val volumeChannel = Channel<VolumeCommand>(Channel.UNLIMITED)
    private var volumeWorkerStarted = false

    @Synchronized
    private fun enqueueVolumeCommand(cmd: VolumeCommand) {
        if (!volumeWorkerStarted) {
            volumeWorkerStarted = true
            volumeScope.launch {
                for (item in volumeChannel) {
                    if (!repository.isConnected.value) continue
                    when (item) {
                        is VolumeCommand.ResetToZero -> {
                            val totalDowns = (item.maxSteps + 5).coerceAtLeast(15)
                            for (i in 0 until totalDowns) {
                                if (!repository.isConnected.value) break
                                repository.sendRcuKey(RcuKey.VOL_DOWN, trackVolume = false)
                                delay(15)
                            }
                        }
                        is VolumeCommand.ForceMax -> {
                            val totalUps = (item.maxSteps + 5).coerceAtLeast(15)
                            for (i in 0 until totalUps) {
                                if (!repository.isConnected.value) break
                                repository.sendRcuKey(RcuKey.VOL_UP, trackVolume = false)
                                delay(15)
                            }
                        }
                        is VolumeCommand.StepDelta -> {
                            val key = if (item.delta > 0) RcuKey.VOL_UP else RcuKey.VOL_DOWN
                            val count = kotlin.math.abs(item.delta)
                            for (i in 0 until count) {
                                if (!repository.isConnected.value) break
                                repository.sendRcuKey(key, trackVolume = false)
                                delay(18)
                            }
                        }
                    }
                }
            }
        }
        volumeChannel.trySend(cmd)
    }

    data class ActionItem(
        val id: String,
        val defaultTitle: String,
        val defaultDescription: String,
        val defaultBgTint: Int = Color.parseColor("#1F2A3C"),
        val isDefault: Boolean = false,
        val dynamicTitle: (() -> String)? = null,
        val dynamicDescription: (() -> String)? = null,
        val dynamicBgTint: (() -> Int)? = null
    ) {
        val title: String get() = dynamicTitle?.invoke() ?: defaultTitle
        val description: String get() = dynamicDescription?.invoke() ?: defaultDescription
        val bgTint: Int get() = dynamicBgTint?.invoke() ?: defaultBgTint
    }

    private val repository get() = GMScreenApplication.instance.repository
    private var activeRefreshUi: (() -> Unit)? = null

    val ALL_AVAILABLE_ACTIONS = listOf(
        ActionItem("power", I18n.t("🔴 روشن / خاموش (Power)"), I18n.t("خاموش یا روشن کردن رسیور"), Color.parseColor("#B91C1C"), true),
        ActionItem("mute", I18n.t("🔇 قطع و وصل صدا (Mute)"), I18n.t("قطع یا وصل فوری صدای رسیور"), Color.parseColor("#B45309"), true),
        ActionItem("exit", I18n.t("❌ خروج از منوها (Exit)"), I18n.t("بستن منوها، پیام‌ها و پنجره‌های باز در رسیور"), Color.parseColor("#C2410C"), true),
        ActionItem("ch_up", I18n.t("🔼 کانال بعدی (CH+)"), I18n.t("تعویض کانال به جلو"), Color.parseColor("#047857"), true),
        ActionItem("ch_down", I18n.t("🔽 کانال قبلی (CH-)"), I18n.t("تعویض کانال به عقب"), Color.parseColor("#047857"), true),
        ActionItem("vol_slider", I18n.t("🔊 لغزنده ولوم رسیور"), I18n.t("کادر لغزنده ولوم صدا در بالای پنل"), Color.parseColor("#1D4ED8"), true),
        ActionItem(
            id = "rec_stb_toggle",
            defaultTitle = I18n.t("🔴 ضبط فوری فلش"),
            defaultDescription = I18n.t("شروع ضبط فوری شبکه در حال پخش روی فلش رسیور"),
            defaultBgTint = Color.parseColor("#B91C1C"),
            isDefault = true,
            dynamicTitle = {
                if (repository.isStbRecording.value) I18n.t("⏹ توقف ضبط فلش")
                else I18n.t("🔴 ضبط فوری فلش")
            },
            dynamicDescription = {
                if (repository.isStbRecording.value) I18n.t("توقف ضبط روی فلش مموری رسیور")
                else I18n.t("شروع ضبط فوری شبکه در حال پخش روی فلش مموری رسیور")
            },
            dynamicBgTint = {
                if (repository.isStbRecording.value) Color.parseColor("#991B1B")
                else Color.parseColor("#B91C1C")
            }
        ),
        ActionItem(
            id = "rec_phone_audio_toggle",
            defaultTitle = I18n.t("🎙 ضبط صوتی کانال"),
            defaultDescription = I18n.t("شروع ضبط صوتی شبکه زنده روی حافظه گوشی"),
            defaultBgTint = Color.parseColor("#7C3AED"),
            isDefault = true,
            dynamicTitle = {
                if (StreamRecorderManager.isRecording && StreamRecorderManager.isRecordingAudioOnly) I18n.t("⏹ توقف ضبط صوتی")
                else I18n.t("🎙 ضبط صوتی کانال")
            },
            dynamicDescription = {
                if (StreamRecorderManager.isRecording && StreamRecorderManager.isRecordingAudioOnly) I18n.t("توقف ضبط صوتی گوشی")
                else I18n.t("شروع ضبط صوتی زنده شبکه فعلی روی حافظه گوشی")
            },
            dynamicBgTint = {
                if (StreamRecorderManager.isRecording && StreamRecorderManager.isRecordingAudioOnly) Color.parseColor("#4B5563")
                else Color.parseColor("#7C3AED")
            }
        ),
        ActionItem(
            id = "rec_phone_video_toggle",
            defaultTitle = I18n.t("🎥 ضبط تصویری کانال"),
            defaultDescription = I18n.t("شروع ضبط تصویری شبکه زنده روی حافظه گوشی"),
            defaultBgTint = Color.parseColor("#6D28D9"),
            isDefault = true,
            dynamicTitle = {
                if (StreamRecorderManager.isRecording && !StreamRecorderManager.isRecordingAudioOnly) I18n.t("⏹ توقف ضبط تصویری")
                else I18n.t("🎥 ضبط تصویری کانال")
            },
            dynamicDescription = {
                if (StreamRecorderManager.isRecording && !StreamRecorderManager.isRecordingAudioOnly) I18n.t("توقف ضبط تصویری گوشی")
                else I18n.t("شروع ضبط تصویری زنده شبکه فعلی روی حافظه گوشی")
            },
            dynamicBgTint = {
                if (StreamRecorderManager.isRecording && !StreamRecorderManager.isRecordingAudioOnly) Color.parseColor("#4B5563")
                else Color.parseColor("#6D28D9")
            }
        ),
        ActionItem("status", I18n.t("📢 گزارش وضعیت"), I18n.t("خواندن صوتی وضعیت رسیور، شبکه فعلی و مدت ضبط"), Color.parseColor("#0369A1"), true),
        ActionItem("play_stream", I18n.t("▶️ پخش زنده در گوشی"), I18n.t("پخش زنده تصویر شبکه در پلیر گوشی"), Color.parseColor("#0284C7"), true),
        ActionItem("find_channel", I18n.t("🔍 جستجوی کانال‌ها"), I18n.t("انتقال به جستجوی کانال‌ها"), Color.parseColor("#0284C7")),
        ActionItem("epg", I18n.t("📅 جدول برنامه‌ها (EPG)"), I18n.t("باز کردن جدول برنامه‌های رسیور"), Color.parseColor("#1F2937")),
        ActionItem("info", I18n.t("ℹ️ اطلاعات برنامه (INFO)"), I18n.t("نمایش اطلاعات برنامه فعلی"), Color.parseColor("#1F2937")),
        ActionItem("audio_track", I18n.t("🎧 تغییر صدا (AUDIO)"), I18n.t("تغییر ترک یا زبان صوتی شبکه"), Color.parseColor("#1F2937")),
        ActionItem("subtitle", I18n.t("💬 زیرنویس (SUB)"), I18n.t("تنظیمات زیرنویس رسیور"), Color.parseColor("#1F2937")),
        ActionItem("recall", I18n.t("↩️ بازگشت به شبکه قبل"), I18n.t("پرش به آخرین شبکه مشاهده شده"), Color.parseColor("#1F2937")),
        ActionItem("sat_list", I18n.t("🛰 لیست ماهواره‌ها (SAT)"), I18n.t("باز کردن لیست جهت‌های رسیور"), Color.parseColor("#1F2937")),
        ActionItem("fav_list", I18n.t("⭐ کانال‌های برگزیده (FAV)"), I18n.t("باز کردن لیست شبکه‌های مورد علاقه"), Color.parseColor("#B45309")),
        ActionItem("restart_stb", I18n.t("🔄 راه‌اندازی مجدد (Reboot)"), I18n.t("ری‌استارت دستگاه رسیور از راه دور"), Color.parseColor("#991B1B"))
    )

    fun show(activity: Activity) {
        val context = activity
        val appConfig = AppConfig(context)
        val dialogScope = CoroutineScope(Dispatchers.Main)

        val dialogView = LayoutInflater.from(context).inflate(R.layout.dialog_quick_access, null)
        com.gmscreen.accessible.util.ThemeHelper.applyToViewTree(dialogView)
        val btnCloseTop = dialogView.findViewById<MaterialButton>(R.id.btnCloseQuickAccessTop)
        val btnCloseBottom = dialogView.findViewById<MaterialButton>(R.id.btnCloseQuickAccessBottom)
        val btnSettings = dialogView.findViewById<MaterialButton>(R.id.btnCustomizeQuickAccess)
        val cardVolume = dialogView.findViewById<MaterialCardView>(R.id.cardVolumeControl)
        val txtVolumeTitle = dialogView.findViewById<TextView>(R.id.txtVolumeTitle)
        val txtVolumeBadge = dialogView.findViewById<TextView>(R.id.txtVolumeBadge)
        val seekBarVolume = dialogView.findViewById<SeekBar>(R.id.seekBarVolume)
        val btnVolMinus5 = dialogView.findViewById<MaterialButton>(R.id.btnVolMinus5)
        val btnVolPlus5 = dialogView.findViewById<MaterialButton>(R.id.btnVolPlus5)
        val pager = dialogView.findViewById<ViewPager2>(R.id.pagerQuickActions)
        val rowNavigation = dialogView.findViewById<View>(R.id.rowPageNavigation)
        val btnPrevPage = dialogView.findViewById<MaterialButton>(R.id.btnPrevPage)
        val btnNextPage = dialogView.findViewById<MaterialButton>(R.id.btnNextPage)
        val txtPageIndicator = dialogView.findViewById<TextView>(R.id.txtPageIndicator)

        lateinit var dialog: AlertDialog

        // 1. Setup Volume Slider & Step Buttons
        fun currentMaxHw(): Int = appConfig.stbMaxVolume
        var currentHwLevel = appConfig.stbVolumeLevel.coerceIn(0, currentMaxHw())

        fun normalizedStep(): Int = when (appConfig.volumeStep) {
            10 -> 10
            5 -> 5
            else -> 1
        }

        fun maxUiForStep(step: Int): Int = if (step == 1) currentMaxHw() else 100

        fun snapUiValue(raw: Int, step: Int): Int {
            val maxUi = maxUiForStep(step)
            val clamped = raw.coerceIn(0, maxUi)
            return if (step == 1) clamped else (((clamped + (step / 2)) / step) * step).coerceIn(0, 100)
        }

        fun hwToUiValue(hw: Int, step: Int): Int {
            val maxHw = currentMaxHw()
            val clampedHw = hw.coerceIn(0, maxHw)
            return if (step == 1) clampedHw else snapUiValue(AppConfig.hardwareLevelToPercent(clampedHw, maxHw), step)
        }

        fun uiToHwLevel(uiVal: Int, step: Int): Int {
            val maxHw = currentMaxHw()
            return if (step == 1) uiVal.coerceIn(0, maxHw) else AppConfig.percentToHardwareLevel(uiVal, maxHw)
        }

        var currentUiVal = hwToUiValue(currentHwLevel, normalizedStep())
        var trackingStartUi = currentUiVal
        var isBlockedTouch = false

        val showStepBtns = appConfig.showVolumeStepButtons
        btnVolMinus5.visibility = if (showStepBtns) View.VISIBLE else View.GONE
        btnVolPlus5.visibility = if (showStepBtns) View.VISIBLE else View.GONE

        fun updateVolumeDisplay(uiVal: Int, updateSeekBar: Boolean = true) {
            val step = normalizedStep()
            val maxHw = currentMaxHw()
            val clamped = uiVal.coerceIn(0, maxUiForStep(step))
            currentUiVal = clamped
            if (step == 1) {
                val pct = AppConfig.hardwareLevelToPercent(clamped, maxHw)
                if (clamped == 0) {
                    txtVolumeBadge.text = I18n.tr("۰ از $maxHw (بی‌صدا)", "0 / $maxHw (Muted)", "٠ من $maxHw (مكتوم)")
                    seekBarVolume.contentDescription = I18n.tr(
                        "ولوم صدای رسیور: ۰ از $maxHw، صدا کاملاً قطع و بی‌صدا است",
                        "Receiver volume: 0 of $maxHw, completely muted",
                        "مستوى صوت الرسيفر: ٠ من $maxHw، الصوت مكتوم بالكامل"
                    )
                } else {
                    txtVolumeBadge.text = I18n.tr("$clamped از $maxHw", "$clamped / $maxHw", "$clamped من $maxHw")
                    seekBarVolume.contentDescription = I18n.tr(
                        "ولوم صدای رسیور: $clamped از $maxHw ($pct درصد)",
                        "Receiver volume: $clamped of $maxHw ($pct percent)",
                        "مستوى صوت الرسيفر: $clamped من $maxHw ($pct بالمئة)"
                    )
                }
            } else {
                if (clamped == 0) {
                    txtVolumeBadge.text = I18n.t("۰٪ (بی‌صدا)")
                    seekBarVolume.contentDescription = I18n.t("ولوم صدای رسیور: ۰ درصد، صدا کاملاً قطع و بی‌صدا است")
                } else {
                    txtVolumeBadge.text = I18n.f("{0}٪", clamped)
                    seekBarVolume.contentDescription = I18n.f("ولوم صدای رسیور: {0} درصد", clamped)
                }
            }
            if (updateSeekBar && seekBarVolume.progress != clamped) {
                seekBarVolume.progress = clamped
            }
        }

        fun refreshStepModeUi() {
            val step = normalizedStep()
            val maxHw = currentMaxHw()
            currentHwLevel = appConfig.stbVolumeLevel.coerceIn(0, maxHw)
            seekBarVolume.max = maxUiForStep(step)
            txtVolumeTitle.text = when (step) {
                10 -> I18n.tr("🔊 ولوم رسیور (گام ۱۰٪)", "🔊 STB Volume (10% Step)", "🔊 صوت الرسيفر (خطوة ١٠٪)")
                5 -> I18n.tr("🔊 ولوم رسیور (گام ۵٪)", "🔊 STB Volume (5% Step)", "🔊 صوت الرسيفر (خطوة ٥٪)")
                else -> I18n.tr("🔊 ولوم رسیور (۱ پله از $maxHw)", "🔊 STB Volume (1-Step / $maxHw)", "🔊 صوت الرسيفر (١ من $maxHw)")
            }
            if (step == 1) {
                btnVolMinus5.text = I18n.tr("➖ ۱ پله کمتر", "➖ -1 Step", "➖ خطوة أقل")
                btnVolPlus5.text = I18n.tr("➕ ۱ پله بیشتر", "➕ +1 Step", "➕ خطوة أعلى")
                btnVolMinus5.contentDescription = I18n.tr("کاهش ۱ پله صدای رسیور", "Decrease receiver volume by 1 step", "خفض صوت الرسيفر خطوة واحدة")
                btnVolPlus5.contentDescription = I18n.tr("افزایش ۱ پله صدای رسیور", "Increase receiver volume by 1 step", "رفع صوت الرسيفر خطوة واحدة")
            } else {
                btnVolMinus5.text = I18n.f("➖ {0}٪ کمتر", step)
                btnVolPlus5.text = I18n.f("➕ {0}٪ بیشتر", step)
                btnVolMinus5.contentDescription = I18n.f("کاهش {0} درصد صدای رسیور", step)
                btnVolPlus5.contentDescription = I18n.f("افزایش {0} درصد صدای رسیور", step)
            }
            currentUiVal = hwToUiValue(currentHwLevel, step)
            trackingStartUi = currentUiVal
            updateVolumeDisplay(currentUiVal, updateSeekBar = true)
        }

        refreshStepModeUi()

        fun ensureStbReadyForVolume(): Boolean {
            if (!repository.isConnected.value) {
                val msg = I18n.t("رسیور متصل نیست. لطفاً ابتدا به رسیور متصل شوید.")
                AccessibilityHelper.announce(seekBarVolume, msg)
                Toast.makeText(activity, msg, Toast.LENGTH_SHORT).show()
                return false
            }
            if (!repository.isStbPowerOn.value) {
                val msg = I18n.t("رسیور خاموش (آماده‌به‌کار) است. ابتدا کلید پاور را بزنید.")
                AccessibilityHelper.announce(seekBarVolume, msg)
                Toast.makeText(activity, msg, Toast.LENGTH_SHORT).show()
                return false
            }
            return true
        }

        fun commitVolumeChange(targetUi: Int, fromDrag: Boolean) {
            if (!ensureStbReadyForVolume()) {
                updateVolumeDisplay(currentUiVal, updateSeekBar = true)
                return
            }
            val step = normalizedStep()
            val maxHw = currentMaxHw()
            val maxUi = maxUiForStep(step)
            val snappedTarget = snapUiValue(targetUi, step)
            val newHw = uiToHwLevel(snappedTarget, step)
            val oldHw = currentHwLevel

            if (!fromDrag && snappedTarget == currentUiVal && newHw == oldHw) {
                return
            }

            currentHwLevel = newHw
            appConfig.stbVolumeLevel = newHw
            appConfig.stbVolume = if (step == 1) AppConfig.hardwareLevelToPercent(newHw, maxHw) else snappedTarget
            updateVolumeDisplay(snappedTarget, updateSeekBar = true)

            val announceText = if (step == 1) {
                val pct = AppConfig.hardwareLevelToPercent(newHw, maxHw)
                when {
                    newHw == 0 -> I18n.tr("صدای رسیور کاملاً قطع شد (۰ از $maxHw)", "Receiver audio muted (0 of $maxHw)", "تم كتم صوت الرسيفر (٠ من $maxHw)")
                    newHw >= oldHw -> I18n.tr("افزایش صدا: $newHw از $maxHw ($pct درصد)", "Volume increased: $newHw of $maxHw ($pct%)", "تم رفع الصوت: $newHw من $maxHw ($pct٪)")
                    else -> I18n.tr("کاهش صدا: $newHw از $maxHw ($pct درصد)", "Volume decreased: $newHw of $maxHw ($pct%)", "تم خفض الصوت: $newHw من $maxHw ($pct٪)")
                }
            } else {
                when {
                    snappedTarget == 0 -> I18n.t("صدای رسیور کاملاً قطع شد (۰ درصد)")
                    newHw >= oldHw -> I18n.f("افزایش صدا: {0} درصد", snappedTarget)
                    else -> I18n.f("کاهش صدا: {0} درصد", snappedTarget)
                }
            }
            AccessibilityHelper.announce(seekBarVolume, announceText)

            when {
                snappedTarget == 0 -> enqueueVolumeCommand(VolumeCommand.ResetToZero(maxHw))
                snappedTarget == maxUi && (fromDrag || newHw - oldHw > 1) -> enqueueVolumeCommand(VolumeCommand.ForceMax(maxHw))
                else -> {
                    val hwDelta = newHw - oldHw
                    if (hwDelta != 0) {
                        enqueueVolumeCommand(VolumeCommand.StepDelta(hwDelta))
                    }
                }
            }
        }

        val adjustVolumeBy = { delta: Int ->
            val step = normalizedStep()
            val maxHw = currentMaxHw()
            val baseUi = hwToUiValue(currentHwLevel, step)
            val targetUi = (baseUi + delta).coerceIn(0, maxUiForStep(step))
            if (targetUi != currentUiVal || (targetUi == 0 && currentHwLevel > 0) || (targetUi == maxUiForStep(step) && currentHwLevel < maxHw)) {
                commitVolumeChange(targetUi, fromDrag = false)
            }
        }

        // Accessibility Delegate for TalkBack gestures & slider actions
        androidx.core.view.ViewCompat.setAccessibilityDelegate(seekBarVolume, object : androidx.core.view.AccessibilityDelegateCompat() {
            override fun performAccessibilityAction(host: View, action: Int, args: android.os.Bundle?): Boolean {
                val step = normalizedStep()
                if (action == android.view.accessibility.AccessibilityNodeInfo.ACTION_SCROLL_FORWARD) {
                    adjustVolumeBy(step)
                    return true
                } else if (action == android.view.accessibility.AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD) {
                    adjustVolumeBy(-step)
                    return true
                } else if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.N &&
                    action == androidx.core.view.accessibility.AccessibilityNodeInfoCompat.AccessibilityActionCompat.ACTION_SET_PROGRESS.id &&
                    args != null && args.containsKey(androidx.core.view.accessibility.AccessibilityNodeInfoCompat.ACTION_ARGUMENT_PROGRESS_VALUE)
                ) {
                    val requested = kotlin.math.round(
                        args.getFloat(androidx.core.view.accessibility.AccessibilityNodeInfoCompat.ACTION_ARGUMENT_PROGRESS_VALUE)
                    ).toInt()
                    commitVolumeChange(requested, fromDrag = true)
                    return true
                }
                return super.performAccessibilityAction(host, action, args)
            }

            override fun onInitializeAccessibilityNodeInfo(host: View, info: androidx.core.view.accessibility.AccessibilityNodeInfoCompat) {
                super.onInitializeAccessibilityNodeInfo(host, info)
                info.addAction(androidx.core.view.accessibility.AccessibilityNodeInfoCompat.AccessibilityActionCompat.ACTION_SCROLL_FORWARD)
                info.addAction(androidx.core.view.accessibility.AccessibilityNodeInfoCompat.AccessibilityActionCompat.ACTION_SCROLL_BACKWARD)
                val step = normalizedStep()
                val maxHw = currentMaxHw()
                if (step == 1) {
                    val pct = AppConfig.hardwareLevelToPercent(currentUiVal, maxHw)
                    info.text = I18n.tr(
                        "ولوم صدای رسیور: $currentUiVal از $maxHw ($pct درصد). با کشیدن انگشت به بالا ۱ پله زیاد و با کشیدن به پایین ۱ پله کم می‌شود",
                        "Receiver volume: $currentUiVal of $maxHw ($pct%). Swipe up to increase by 1 step or down to decrease by 1 step.",
                        "صوت الرسيفر: $currentUiVal من $maxHw ($pct٪). اسحب للأعلى لزيادة خطوة أو للأسفل لخفض خطوة."
                    )
                } else {
                    info.text = I18n.f("ولوم صدای رسیور: {0} درصد. با کشیدن انگشت به بالا صدا {1} درصد زیاد و با کشیدن به پایین {2} درصد کم می‌شود", currentUiVal, step, step)
                }
            }
        })

        seekBarVolume.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onStartTrackingTouch(sb: SeekBar?) {
                if (!ensureStbReadyForVolume()) {
                    isBlockedTouch = true
                    updateVolumeDisplay(currentUiVal, updateSeekBar = true)
                    return
                }
                isBlockedTouch = false
                trackingStartUi = currentUiVal
            }

            override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                if (fromUser) {
                    if (isBlockedTouch || !repository.isConnected.value || !repository.isStbPowerOn.value) {
                        sb?.progress = trackingStartUi
                        return
                    }
                    val snapped = snapUiValue(progress, normalizedStep())
                    updateVolumeDisplay(snapped, updateSeekBar = false)
                }
            }

            override fun onStopTrackingTouch(sb: SeekBar?) {
                if (isBlockedTouch) {
                    isBlockedTouch = false
                    updateVolumeDisplay(currentUiVal, updateSeekBar = true)
                    return
                }
                if (!ensureStbReadyForVolume()) {
                    updateVolumeDisplay(trackingStartUi, updateSeekBar = true)
                    return
                }
                val finalUi = currentUiVal
                val maxUi = maxUiForStep(normalizedStep())
                if (finalUi != trackingStartUi || finalUi == 0 || finalUi == maxUi) {
                    commitVolumeChange(finalUi, fromDrag = true)
                    trackingStartUi = finalUi
                } else {
                    updateVolumeDisplay(finalUi, updateSeekBar = true)
                }
            }
        })

        btnVolMinus5.setOnClickListener { adjustVolumeBy(-normalizedStep()) }
        btnVolPlus5.setOnClickListener { adjustVolumeBy(normalizedStep()) }

        // 2. Setup Action Buttons Pager (Carousel)
        lateinit var refreshActionButtons: () -> Unit
        activeRefreshUi = { refreshActionButtons() }

        val removeAction = { item: ActionItem ->
            MaterialAlertDialogBuilder(activity)
                .setTitle(I18n.t("حذف از دسترسی سریع"))
                .setMessage(I18n.f("آیا می‌خواهید «{0}» از پنل دسترسی سریع حذف شود؟", item.title))
                .setPositiveButton(I18n.t("حذف")) { _, _ ->
                    val cur = appConfig.quickAccessItems.toMutableSet()
                    cur.remove(item.id)
                    appConfig.quickAccessItems = cur
                    refreshActionButtons()
                    val msg = I18n.f("{0} حذف شد", item.title)
                    AccessibilityHelper.announce(dialogView, msg)
                    Toast.makeText(activity, msg, Toast.LENGTH_SHORT).show()
                }
                .setNegativeButton(I18n.t("انصراف"), null)
                .show()
        }

        refreshActionButtons = {
            val selectedIds = appConfig.quickAccessItems

            val showVolSlider = selectedIds.contains("vol_slider")
            cardVolume.visibility = if (showVolSlider) View.VISIBLE else View.GONE

            val actionsToDisplay = ALL_AVAILABLE_ACTIONS.filter {
                it.id != "vol_slider" && selectedIds.contains(it.id)
            }

            val pageSize = 10
            val pages = if (actionsToDisplay.isEmpty()) {
                listOf(emptyList())
            } else {
                actionsToDisplay.chunked(pageSize)
            }

            pager.adapter = QuickActionPagerAdapter(
                activity = activity,
                pages = pages,
                onActionClick = { action, buttonView ->
                    handleQuickAction(activity, action, buttonView)
                },
                onActionLongClick = { action ->
                    removeAction(action)
                }
            )

            val totalPages = pages.size
            if (totalPages <= 1) {
                rowNavigation.visibility = View.GONE
                pager.isUserInputEnabled = false
            } else {
                rowNavigation.visibility = View.VISIBLE
                pager.isUserInputEnabled = true
                val updateNavState = { pos: Int ->
                    txtPageIndicator.text = I18n.f("صفحه {0} از {1} (کشیدن با ۲ انگشت)", pos + 1, totalPages)
                    btnPrevPage.isEnabled = pos > 0
                    btnNextPage.isEnabled = pos < totalPages - 1
                }
                updateNavState(pager.currentItem.coerceIn(0, totalPages - 1))

                pager.registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
                    override fun onPageSelected(position: Int) {
                        super.onPageSelected(position)
                        updateNavState(position)
                        AccessibilityHelper.announce(pager, I18n.f("صفحه {0} از {1}", position + 1, totalPages))
                    }
                })

                btnPrevPage.setOnClickListener {
                    if (pager.currentItem > 0) {
                        pager.setCurrentItem(pager.currentItem - 1, true)
                    }
                }

                btnNextPage.setOnClickListener {
                    if (pager.currentItem < totalPages - 1) {
                        pager.setCurrentItem(pager.currentItem + 1, true)
                    }
                }
            }
        }

        refreshActionButtons()

        // 3. Settings Button: Full options including jump to Tab 6
        btnSettings.setOnClickListener {
            val curStep = normalizedStep()
            val maxHw = currentMaxHw()
            val curStepDesc = when (curStep) {
                10 -> I18n.t("۱۰ درصد")
                5 -> I18n.tr("۵ درصد", "5%", "5%")
                else -> I18n.tr("۱ پله (۰ تا $maxHw)", "1-Step (0-$maxHw)", "خطوة ١ (٠-$maxHw)")
            }
            val options = arrayOf(
                I18n.t("۱. سفارشی‌سازی کلیدها (انتخاب کلیدهای فعال در پنل)"),
                I18n.tr(
                    "۲. تغییر گام حرکت ولوم (اکنون: $curStepDesc)",
                    "2. Change Volume Step (Current: $curStepDesc)",
                    "2. تغيير خطوة الصوت (الحالي: $curStepDesc)"
                ),
                I18n.tr(
                    "۳. تنظیم حداکثر پله صدای رسیور (اکنون: $maxHw پله)",
                    "3. Receiver Max Volume Steps (Current: $maxHw)",
                    "3. عدد درجات صوت الرسيفر (الحالي: $maxHw)"
                ),
                I18n.t("۴. تغییر نمایش دکمه‌های کم و زیاد ولوم در پنل"),
                I18n.t("۵. تغییر نمایش کلید دسترسی سریع بالای برنامه"),
                I18n.t("۶. ⚙️ رفتن به سربرگ تنظیمات برنامه (سربرگ ۶)")
            )
            MaterialAlertDialogBuilder(context)
                .setTitle(I18n.t("تنظیمات پنل دسترسی سریع"))
                .setItems(options) { _, which ->
                    when (which) {
                        0 -> showCustomizeKeysDialog(context, appConfig) { refreshActionButtons() }
                        1 -> showVolumeStepDialog(context, appConfig) {
                            refreshStepModeUi()
                            val newStep = normalizedStep()
                            val newMax = currentMaxHw()
                            val announceStep = if (newStep == 1) {
                                I18n.tr(
                                    "گام حرکت ولوم روی ۱ پله دقیق (۰ تا $newMax) تنظیم شد",
                                    "Volume step set to 1-Step precise (0-$newMax)",
                                    "تم ضبط خطوة الصوت على خطوة واحدة (٠-$newMax)"
                                )
                            } else {
                                I18n.f("گام حرکت ولوم روی {0} درصد تنظیم شد", newStep)
                            }
                            AccessibilityHelper.announce(btnSettings, announceStep)
                        }
                        2 -> showMaxVolumeStepsDialog(context, appConfig) {
                            refreshStepModeUi()
                            val newMax = currentMaxHw()
                            val msg = I18n.tr(
                                "حداکثر پله صدای رسیور روی $newMax تنظیم شد",
                                "Receiver max volume steps set to $newMax",
                                "تم ضبط الحد الأقصى لدرجات صوت الرسيفر على $newMax"
                            )
                            AccessibilityHelper.announce(btnSettings, msg)
                        }
                        3 -> {
                            appConfig.showVolumeStepButtons = !appConfig.showVolumeStepButtons
                            val show = appConfig.showVolumeStepButtons
                            btnVolMinus5.visibility = if (show) View.VISIBLE else View.GONE
                            btnVolPlus5.visibility = if (show) View.VISIBLE else View.GONE
                            val msg = if (show) I18n.t("دکمه‌های کم و زیاد ولوم نمایان شدند") else I18n.t("دکمه‌های کم و زیاد ولوم مخفی شدند")
                            AccessibilityHelper.announce(btnSettings, msg)
                            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                        }
                        4 -> {
                            appConfig.quickAccessEnabled = !appConfig.quickAccessEnabled
                            (activity as? com.gmscreen.accessible.ui.MainActivity)?.updateQuickAccessVisibility()
                            val msg = if (appConfig.quickAccessEnabled) I18n.t("کلید دسترسی سریع فعال شد") else I18n.t("کلید دسترسی سریع مخفی شد")
                            AccessibilityHelper.announce(btnSettings, msg)
                            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                        }
                        5 -> {
                            dialog.dismiss()
                            (activity as? com.gmscreen.accessible.ui.MainActivity)?.switchToTab(5)
                        }
                    }
                }
                .setNegativeButton(I18n.t("انصراف"), null)
                .show()
        }

        // 4. Create and Show Dialog
        dialog = MaterialAlertDialogBuilder(context)
            .setView(dialogView)
            .setCancelable(true)
            .create()

        btnCloseTop.setOnClickListener { dialog.dismiss() }
        btnCloseBottom.setOnClickListener { dialog.dismiss() }

        val mainHandler = android.os.Handler(android.os.Looper.getMainLooper())
        val recListener = object : StreamRecorderManager.StreamStateListener {
            override fun onStreamingStarted(httpUrl: String) {}
            override fun onStreamingStopped() {}
            override fun onRecordingProgress(bytesWritten: Long) {}
            override fun onError(error: String) {}
            override fun onRecordingStarted(file: java.io.File) {
                mainHandler.post { if (dialog.isShowing) activeRefreshUi?.invoke() }
            }
            override fun onRecordingStopped(file: java.io.File, totalBytes: Long) {
                mainHandler.post { if (dialog.isShowing) activeRefreshUi?.invoke() }
            }
        }
        StreamRecorderManager.addListener(recListener)
        val stbObserveJob = CoroutineScope(Dispatchers.Main).launch {
            var lastStbState = repository.isStbRecording.value
            repository.isStbRecording.collect { state ->
                if (state != lastStbState) {
                    lastStbState = state
                    if (dialog.isShowing) activeRefreshUi?.invoke()
                }
            }
        }
        dialog.setOnDismissListener {
            StreamRecorderManager.removeListener(recListener)
            stbObserveJob.cancel()
            activeRefreshUi = null
        }

        dialog.show()
        AccessibilityHelper.announce(dialogView, I18n.t("پنل دسترسی سریع"))
    }

    // --- Action Handlers Matching RemoteFragment Exact Behavior ---

    private fun handleQuickAction(activity: Activity, action: ActionItem, buttonView: MaterialButton) {
        val isConnected = repository.isConnected.value

        val isPhoneRecAction = action.id == "rec_phone_audio_toggle" || action.id == "rec_phone_video_toggle"
        if (!isConnected && action.id != "status" && !isPhoneRecAction) {
            val msg = I18n.t("رسیور متصل نیست. لطفاً ابتدا به رسیور متصل شوید.")
            AccessibilityHelper.announce(buttonView, msg)
            Toast.makeText(activity, msg, Toast.LENGTH_SHORT).show()
            return
        }

        if (isConnected && !repository.isStbPowerOn.value && action.id != "power" && action.id != "restart_stb" && action.id != "status" && !isPhoneRecAction) {
            val prompt = I18n.t("رسیور در حالت آماده‌به‌کار (خاموش) است. آیا می‌خواهید ابتدا رسیور روشن شود؟")
            AccessibilityHelper.announce(buttonView, prompt)
            MaterialAlertDialogBuilder(activity)
                .setTitle(I18n.t("روشن کردن رسیور"))
                .setMessage(prompt)
                .setPositiveButton(I18n.t("بله، روشن کن")) { _, _ ->
                    CoroutineScope(Dispatchers.IO).launch {
                        val isNowOn = repository.togglePowerWithState()
                        withContext(Dispatchers.Main) {
                            val onMsg = if (isNowOn) I18n.t("رسیور روشن شد") else I18n.t("دستور پاور ارسال شد")
                            AccessibilityHelper.announce(buttonView, onMsg)
                            Toast.makeText(activity, onMsg, Toast.LENGTH_SHORT).show()
                        }
                    }
                }
                .setNegativeButton(I18n.t("انصراف"), null)
                .show()
            return
        }

        when (action.id) {
            "power" -> {
                executePower(activity, buttonView)
            }
            "mute" -> {
                executeMute(activity, buttonView)
            }
            "exit" -> {
                sendRcuKeyMatchingRemote(RcuKey.EXIT, buttonView, I18n.t("خروج از منو"))
            }
            "ch_up" -> {
                sendRcuKeyMatchingRemote(RcuKey.CH_NEXT, buttonView, I18n.t("کانال بعدی"))
            }
            "ch_down" -> {
                sendRcuKeyMatchingRemote(RcuKey.CH_PREV, buttonView, I18n.t("کانال قبلی"))
            }
            "restart_stb" -> {
                if (!repository.isConnected.value) {
                    val msg = I18n.t("رسیور متصل نیست. لطفاً ابتدا به رسیور متصل شوید.")
                    AccessibilityHelper.announce(buttonView, msg)
                    Toast.makeText(activity, msg, Toast.LENGTH_SHORT).show()
                    return
                }
                if (!repository.isStbPowerOn.value) {
                    val msg = I18n.t("رسیور در حالت آماده‌به‌کار (خاموش) است. لطفاً ابتدا کلید پاور را بزنید.")
                    AccessibilityHelper.announce(buttonView, msg)
                    Toast.makeText(activity, msg, Toast.LENGTH_SHORT).show()
                    return
                }
                MaterialAlertDialogBuilder(activity)
                    .setTitle(I18n.t("راه‌اندازی مجدد رسیور"))
                    .setMessage(I18n.t("آیا می‌خواهید رسیور را راه‌اندازی مجدد (ری‌استارت) کنید؟"))
                    .setPositiveButton(I18n.t("بله، ری‌استارت شود")) { _, _ ->
                        CoroutineScope(Dispatchers.IO).launch {
                            AppLogger.i("QuickAccess", "Sending STB restart command (request 1043)")
                            val ok = repository.restartStb()
                            withContext(Dispatchers.Main) {
                                val msg = if (ok) I18n.t("دستور ری‌استارت ارسال شد. رسیور در حال راه‌اندازی مجدد است.") else I18n.t("خطا در ارسال دستور ری‌استارت")
                                AccessibilityHelper.announce(buttonView, msg)
                                Toast.makeText(activity, msg, Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                    .setNegativeButton(I18n.t("انصراف"), null)
                    .show()
            }
            "status" -> {
                StatusHelper.announceStatus(activity, repository, buttonView)
            }
            "rec_stb_toggle" -> {
                if (!isConnected) {
                    Toast.makeText(activity, I18n.t("رسیور متصل نیست"), Toast.LENGTH_SHORT).show()
                    return
                }
                if (repository.isStbRecording.value) {
                    buttonView.text = I18n.t("🔴 ضبط فوری فلش")
                    buttonView.contentDescription = I18n.t("شروع ضبط فوری شبکه روی فلش رسیور")
                    buttonView.setBackgroundColor(Color.parseColor("#B91C1C"))
                    AccessibilityHelper.announce(buttonView, I18n.t("ضبط روی فلش متوقف شد"))
                    Toast.makeText(activity, I18n.t("ضبط روی فلش متوقف شد"), Toast.LENGTH_SHORT).show()

                    CoroutineScope(Dispatchers.IO).launch {
                        repository.sendRcuKey(RcuKey.STOP)
                        delay(800)
                        repository.sendRcuKey(RcuKey.OK)
                        delay(500)
                        repository.sendRcuKey(RcuKey.EXIT)
                        withContext(Dispatchers.Main) {
                            com.gmscreen.accessible.service.GMScreenBackgroundService.notifyStbRecordingState(false, "")
                            activeRefreshUi?.invoke()
                        }
                    }
                } else {
                    val curCh = repository.currentChannel.value?.serviceName ?: I18n.t("شبکه جاری")
                    buttonView.text = I18n.t("⏹ توقف ضبط فلش")
                    buttonView.contentDescription = I18n.t("توقف ضبط روی فلش مموری رسیور")
                    buttonView.setBackgroundColor(Color.parseColor("#991B1B"))
                    AccessibilityHelper.announce(buttonView, I18n.t("ضبط روی فلش رسیور آغاز شد"))
                    Toast.makeText(activity, I18n.t("ضبط روی فلش رسیور آغاز شد"), Toast.LENGTH_SHORT).show()

                    CoroutineScope(Dispatchers.IO).launch {
                        repository.sendRcuKey(RcuKey.RECORD)
                        withContext(Dispatchers.Main) {
                            com.gmscreen.accessible.service.GMScreenBackgroundService.notifyStbRecordingState(true, curCh)
                            activeRefreshUi?.invoke()
                        }
                    }
                }
            }
            "rec_phone_audio_toggle" -> {
                handleQuickPhoneRecordToggle(activity, buttonView, isAudioOnly = true)
            }
            "rec_phone_video_toggle" -> {
                handleQuickPhoneRecordToggle(activity, buttonView, isAudioOnly = false)
            }
            "play_stream" -> {
                val curCh = repository.currentChannel.value
                val ip = repository.connectedIp.value
                if (curCh != null && ip.isNotBlank()) {
                    val intent = android.content.Intent(activity, com.gmscreen.accessible.ui.VideoPlayerActivity::class.java).apply {
                        putExtra("EXTRA_CHANNEL_NAME", curCh.serviceName)
                        putExtra("EXTRA_SERVICE_ID", curCh.serviceId)
                    }
                    activity.startActivity(intent)
                } else {
                    Toast.makeText(activity, I18n.t("شبکه‌ای برای پخش یافت نشد"), Toast.LENGTH_SHORT).show()
                }
            }
            "find_channel" -> {
                (activity as? com.gmscreen.accessible.ui.MainActivity)?.switchToTab(1)
            }
            "epg" -> sendRcuKeyMatchingRemote(RcuKey.EPG, buttonView, I18n.t("جدول برنامه‌ها"))
            "info" -> sendRcuKeyMatchingRemote(RcuKey.INFO, buttonView, I18n.t("اطلاعات برنامه"))
            "audio_track" -> sendRcuKeyMatchingRemote(RcuKey.AUDIO, buttonView, I18n.t("تغییر صدا"))
            "subtitle" -> sendRcuKeyMatchingRemote(RcuKey.SUBTITLE, buttonView, I18n.t("زیرنویس"))
            "recall" -> sendRcuKeyMatchingRemote(RcuKey.RECALL, buttonView, I18n.t("کانال قبلی"))
            "sat_list" -> sendRcuKeyMatchingRemote(RcuKey.SATELLITE, buttonView, I18n.t("لیست ماهواره‌ها"))
            "fav_list" -> sendRcuKeyMatchingRemote(RcuKey.FAVORITE, buttonView, I18n.t("کانال‌های برگزیده"))
        }
    }

    private fun executeMute(context: Context, view: View?) {
        if (!repository.isConnected.value) {
            val msg = I18n.t("رسیور متصل نیست. لطفاً ابتدا به رسیور متصل شوید.")
            AccessibilityHelper.announce(view, msg)
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            return
        }
        CoroutineScope(Dispatchers.IO).launch {
            val isMuted = repository.toggleMuteWithState()
            val msg = when (isMuted) {
                true -> I18n.t("صدا قطع شد (بی‌صدا)")
                false -> I18n.t("صدا وصل شد")
                null -> I18n.t("تغییر وضعیت صدا انجام شد")
            }
            withContext(Dispatchers.Main) {
                AccessibilityHelper.announce(view, msg)
                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun executePower(context: Context, view: View?) {
        if (!repository.isConnected.value) {
            val msg = I18n.t("رسیور متصل نیست. لطفاً ابتدا به رسیور متصل شوید.")
            AccessibilityHelper.announce(view, msg)
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            return
        }
        CoroutineScope(Dispatchers.IO).launch {
            val isNowOn = repository.togglePowerWithState()
            val msg = if (isNowOn) I18n.t("رسیور روشن شد") else I18n.t("رسیور خاموش شد (استندبای)")
            withContext(Dispatchers.Main) {
                AccessibilityHelper.announce(view, msg)
                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun handleQuickPhoneRecordToggle(
        activity: Activity,
        buttonView: MaterialButton,
        isAudioOnly: Boolean
    ) {
        if (StreamRecorderManager.isRecording) {
            val wasAudio = StreamRecorderManager.isRecordingAudioOnly
            CoroutineScope(Dispatchers.IO).launch {
                val file = StreamRecorderManager.stopRecording()
                val durStr = StreamRecorderManager.formatDurationPersian(StreamRecorderManager.lastRecordingDurationSeconds)
                val sizeMb = String.format(java.util.Locale.US, "%.2f", (file?.length() ?: 0L) / (1024.0 * 1024.0))
                val typeLabel = if (wasAudio) I18n.t("صوتی") else I18n.t("تصویری")
                val msg = I18n.f("ضبط {0} متوقف و با مدت {1} و حجم {2} مگابایت ذخیره شد", typeLabel, durStr, sizeMb)
                withContext(Dispatchers.Main) {
                    activeRefreshUi?.invoke()
                    AccessibilityHelper.announce(buttonView, msg)
                    Toast.makeText(activity, msg, Toast.LENGTH_LONG).show()
                }
            }
        } else {
            val ip = repository.connectedIp.value
            val curCh = repository.currentChannel.value
            if (ip.isBlank() || curCh == null) {
                Toast.makeText(activity, I18n.t("شبکه‌ای برای ضبط در دسترس نیست"), Toast.LENGTH_SHORT).show()
                return
            }
            com.gmscreen.accessible.util.StoragePermissionHelper.ensureStoragePermissionForRecording(activity) {
                val effectiveAudioOnly = isAudioOnly || curCh.isRadio
                CoroutineScope(Dispatchers.IO).launch {
                    val file = StreamRecorderManager.startRecording(
                        activity,
                        repository.client,
                        ip,
                        curCh,
                        isAudioOnly = effectiveAudioOnly
                    )
                    withContext(Dispatchers.Main) {
                        activeRefreshUi?.invoke()
                        if (file != null) {
                            val typeLabel = if (effectiveAudioOnly) I18n.t("صوتی") else I18n.t("تصویری")
                            val msg = I18n.f("ضبط {0} شبکه {1} روی گوشی آغاز شد", typeLabel, curCh.serviceName)
                            AccessibilityHelper.announce(buttonView, msg)
                            Toast.makeText(activity, msg, Toast.LENGTH_SHORT).show()
                        } else {
                            Toast.makeText(activity, I18n.t("خطا در شروع ضبط"), Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            }
        }
    }

    private fun sendRcuKeyMatchingRemote(keyCode: Int, view: View?, text: String) {
        if (!repository.isConnected.value) {
            val msg = I18n.t("رسیور متصل نیست. لطفاً ابتدا به رسیور متصل شوید.")
            AccessibilityHelper.announce(view, msg)
            Toast.makeText(GMScreenApplication.instance, msg, Toast.LENGTH_SHORT).show()
            return
        }
        AccessibilityHelper.announce(view, text)
        Toast.makeText(GMScreenApplication.instance, text, Toast.LENGTH_SHORT).show()
        CoroutineScope(Dispatchers.IO).launch {
            repository.sendRcuKey(keyCode)
        }
    }

    data class ActionCategory(
        val name: String,
        val description: String,
        val itemIds: List<String>
    )

    val ACTION_CATEGORIES = listOf(
        ActionCategory(
            I18n.t("۱. مدیریت پاور و صدا"),
            I18n.t("کلیدهای کنترل برق، بی‌صدا، خروج از منو (Exit)، لغزنده ولوم و ری‌استارت رسیور"),
            listOf("power", "mute", "exit", "vol_slider", "restart_stb")
        ),
        ActionCategory(
            I18n.t("۲. جابجایی و کنترل کانال‌ها"),
            I18n.t("کلیدهای کانال بعدی/قبلی، بازگشت، جستجو و لیست ماهواره/علاقه‌مندی"),
            listOf("ch_up", "ch_down", "recall", "find_channel", "sat_list", "fav_list")
        ),
        ActionCategory(
            I18n.t("۳. ضبط و پخش زنده"),
            I18n.t("کلیدهای ضبط فوری فلش، ضبط صوتی و تصویری گوشی و پخش زنده استریم"),
            listOf("rec_stb_toggle", "rec_phone_audio_toggle", "rec_phone_video_toggle", "play_stream")
        ),
        ActionCategory(
            I18n.t("۴. اطلاعات، جدول برنامه‌ها و ابزارها"),
            I18n.t("گزارش وضعیت، جدول EPG، اطلاعات شبکه، ترک صوتی و زیرنویس"),
            listOf("status", "epg", "info", "audio_track", "subtitle")
        )
    )

    fun showVolumeStepDialog(context: Context, appConfig: AppConfig, onStepChanged: (() -> Unit)? = null) {
        val maxHw = appConfig.stbMaxVolume
        val steps = arrayOf(
            I18n.tr("۱ پله تک‌تک و دقیق (۰ تا $maxHw — پیش‌فرض)", "1-Step Precise (0–$maxHw Hardware Levels - Default)", "خطوة واحدة دقيقة (٠ إلى $maxHw - افتراضي)"),
            I18n.tr("۵ درصد (۰ تا ۱۰۰٪)", "5% Step (0–100%)", "٥٪ (٠ إلى ١٠٠٪)"),
            I18n.tr("۱۰ درصد (۰ تا ۱۰۰٪)", "10% Step (0–100%)", "١٠٪ (٠ إلى ١٠٠٪)")
        )
        val currentIdx = when (appConfig.volumeStep) {
            10 -> 2
            5 -> 1
            else -> 0
        }
        MaterialAlertDialogBuilder(context)
            .setTitle(I18n.t("انتخاب مقدار حرکت نوار لغزنده صدا"))
            .setSingleChoiceItems(steps, currentIdx) { dlg, which ->
                val newStep = when (which) {
                    1 -> 5
                    2 -> 10
                    else -> 1
                }
                appConfig.volumeStep = newStep
                onStepChanged?.invoke()
                val label = when (newStep) {
                    10 -> I18n.t("۱۰ درصد")
                    5 -> I18n.t("۵ درصد")
                    else -> I18n.tr("۱ پله دقیق (۰ تا $maxHw)", "1-Step (0–$maxHw)", "خطوة واحدة (٠-$maxHw)")
                }
                val msg = I18n.f("گام حرکت لغزنده صدا روی {0} تنظیم شد", label)
                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                dlg.dismiss()
            }
            .setNegativeButton(I18n.t("انصراف"), null)
            .show()
    }

    fun showMaxVolumeStepsDialog(context: Context, appConfig: AppConfig, onChanged: ((Int) -> Unit)? = null) {
        val presets = intArrayOf(25, 30, 32, 35, 50, 100)
        val curMax = appConfig.stbMaxVolume

        val scroll = android.widget.ScrollView(context)
        val container = android.widget.LinearLayout(context).apply {
            orientation = android.widget.LinearLayout.VERTICAL
            setPadding(56, 24, 56, 16)
        }
        scroll.addView(container)

        val infoText = TextView(context).apply {
            layoutParams = android.widget.LinearLayout.LayoutParams(
                android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                android.view.ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = 20
            }
            textSize = 13f
            gravity = android.view.Gravity.START
            textAlignment = View.TEXT_ALIGNMENT_VIEW_START
            setLineSpacing(5f, 1.15f)
            setPadding(24, 18, 24, 18)
            setBackgroundColor(android.graphics.Color.parseColor("#1E293B"))
            text = I18n.tr(
                "چرا این بخش هست؟ پروتکل رسیور سقف ولوم را گزارش نمی‌دهد؛ مثلاً مدیااستار ۲۵ پله و بعضی مدل‌ها ۳۰، ۳۲، ۳۵، ۵۰ یا ۱۰۰ پله دارند.\n\n" +
                    "روش تشخیص: صدا را به صفر (سکوت) ببرید و افزایش صدا را دانه دانه بشمارید تا دیگر بلندتر نشود (یا روی تلویزیون عدد حداکثر را ببینید؛ اگر ۰ تا ۱۰۰ چهار تا چهار تا پرید یعنی ۲۵ پله است).\n\n" +
                    "برای آموزش کامل بخش «تنظیم دقیق پله‌های صدای رسیور» در راهنما را ببینید یا دکمه «راهنما» را بزنید.",
                "Why this exists: Receivers do not report their volume bar max over G-MScreen (e.g. MediaStar uses 25 steps; others use 30, 32, 35, 50, or 100).\n\n" +
                    "How to check: Mute down to silence (0) and count single Volume + presses until loudness stops rising (or check max bar on TV; jumping by 4 on 0–100 means 25 steps).\n\n" +
                    "See \"Calibrating Receiver Volume Steps\" in User Manual or tap Guide below.",
                "لماذا يوجد هذا الإعداد؟ لا يرسل بروتوكول الرسيفر الحد الأقصى للصوت (مثلاً ميدياستار ٢٥ درجة وغيرها ٣٠ أو ٣٢ أو ٣٥ أو ٥٠ أو ١٠٠).\n\n" +
                    "طريقة المعرفة: اخفض الصوت للصمت وعدّ ضغطات الرفع واحدة تلو الأخرى حتى يتوقف عن الارتفاع (أو اقرأ أعلى رقم على التلفزيون؛ القفز بـ ٤ على شريط ٠-١٠٠ يعني ٢٥ درجة).\n\n" +
                    "للتفاصيل راجع «ضبط درجات صوت الرسيفر» في الدليل أو اضغط الدليل."
            )
        }
        container.addView(infoText)

        val labels = arrayOf(
            I18n.tr("۲۵ پله — پیش‌فرض (مدیااستار و اکثر مدل‌های ALi)", "25 Steps — Default (MediaStar & common ALi)", "٢٥ درجة — افتراضي (ميدياستار ومعظم أجهزة ALi)"),
            I18n.tr("۳۰ پله (برخی مدل‌های استارست و ALi)", "30 Steps (Some StarSat / ALi models)", "٣٠ درجة (بعض موديلات ستارسات و ALi)"),
            I18n.tr("۳۲ پله", "32 Steps", "٣٢ درجة"),
            I18n.tr("۳۵ پله", "35 Steps", "٣٥ درجة"),
            I18n.tr("۵۰ پله (نمایش ۰ تا ۱۰۰ با گام ۲ تایی)", "50 Steps (0–100 bar jumping by 2)", "٥٠ درجة (شريط ٠-١٠٠ يقفز درجتين)"),
            I18n.tr("۱۰۰ پله (نمایش ۰ تا ۱۰۰ تک‌تک)", "100 Steps (Full 0–100 bar 1 by 1)", "١٠٠ درجة (شريط ٠-١٠٠ خطوة بخطوة)"),
            I18n.tr("ورود عدد دلخواه (مثلاً ۱۸، ۴۰، ۶۰...) — اکنون: $curMax", "Enter Custom Number... (Current: $curMax)", "إدخال رقم مخصص... (الحالي: $curMax)")
        )

        val radioGroup = android.widget.RadioGroup(context).apply {
            layoutParams = android.widget.LinearLayout.LayoutParams(
                android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                android.view.ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
        val curPresetIdx = presets.indexOf(curMax)
        val initialSelected = if (curPresetIdx >= 0) curPresetIdx else labels.lastIndex
        labels.forEachIndexed { idx, txt ->
            val rb = android.widget.RadioButton(context).apply {
                id = 1000 + idx
                layoutParams = android.widget.RadioGroup.LayoutParams(
                    android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                    android.view.ViewGroup.LayoutParams.WRAP_CONTENT
                )
                text = txt
                gravity = android.view.Gravity.CENTER_VERTICAL or android.view.Gravity.START
                textAlignment = View.TEXT_ALIGNMENT_VIEW_START
                setPadding(16, 16, 16, 16)
            }
            radioGroup.addView(rb)
        }
        radioGroup.check(1000 + initialSelected)
        container.addView(radioGroup)

        com.gmscreen.accessible.util.ThemeHelper.applyToViewTree(scroll)
        infoText.setBackgroundColor(androidx.core.content.ContextCompat.getColor(context, com.gmscreen.accessible.R.color.card_bg_subtle))
        infoText.setTextColor(androidx.core.content.ContextCompat.getColor(context, com.gmscreen.accessible.R.color.text_primary))
        val dlg = MaterialAlertDialogBuilder(context)
            .setTitle(I18n.tr("سقف پله‌های صدای رسیور", "Receiver Max Volume Steps", "الحد الأقصى لدرجات صوت الرسيفر"))
            .setView(scroll)
            .setPositiveButton(I18n.t("ذخیره")) { _, _ ->
                val chosenIdx = radioGroup.checkedRadioButtonId - 1000
                if (chosenIdx in presets.indices) {
                    val chosen = presets[chosenIdx]
                    appConfig.stbMaxVolume = chosen
                    onChanged?.invoke(chosen)
                    val msg = I18n.tr(
                        "سقف ولوم رسیور روی $chosen پله تنظیم شد",
                        "Receiver max volume set to $chosen steps",
                        "تم ضبط الحد الأقصى للصوت على $chosen درجة"
                    )
                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                } else {
                    val input = android.widget.EditText(context).apply {
                        inputType = android.text.InputType.TYPE_CLASS_NUMBER
                        setText(curMax.toString())
                        hint = I18n.tr("عدد بین ۵ تا ۲۰۰ (مثلاً ۲۵ یا ۳۵)", "Number 5–200 (e.g. 25 or 35)", "رقم من ٥ إلى ٢٠٠ (مثل ٢٥ أو ٣٥)")
                    }
                    MaterialAlertDialogBuilder(context)
                        .setTitle(I18n.tr("ورود تعداد پله‌های ولوم رسیور", "Enter Receiver Max Volume Steps", "أدخل عدد درجات صوت الرسيفر"))
                        .setView(input)
                        .setPositiveButton(I18n.t("ذخیره")) { _, _ ->
                            val parsed = input.text?.toString()?.trim()?.toIntOrNull()
                            if (parsed == null || parsed < AppConfig.MIN_STB_MAX_VOLUME || parsed > AppConfig.MAX_STB_MAX_VOLUME) {
                                Toast.makeText(
                                    context,
                                    I18n.tr("لطفاً عددی بین ۵ تا ۲۰۰ وارد کنید", "Please enter a number between 5 and 200", "يرجى إدخال رقم بين ٥ و ٢٠٠"),
                                    Toast.LENGTH_SHORT
                                ).show()
                            } else {
                                appConfig.stbMaxVolume = parsed
                                onChanged?.invoke(parsed)
                                val msg = I18n.tr(
                                    "سقف ولوم رسیور روی $parsed پله تنظیم شد",
                                    "Receiver max volume set to $parsed steps",
                                    "تم ضبط الحد الأقصى للصوت على $parsed درجة"
                                )
                                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                            }
                        }
                        .setNegativeButton(I18n.t("انصراف"), null)
                        .show()
                }
            }
            .setNeutralButton(I18n.tr("📖 راهنما", "📖 Guide", "📖 الدليل")) { _, _ ->
                com.gmscreen.accessible.ui.InternalBrowserActivity.open(
                    context,
                    I18n.helpAsset("help"),
                    I18n.t("کتابچه راهنمای جامع کاربری")
                )
            }
            .setNegativeButton(I18n.t("انصراف"), null)
            .show()
        I18n.applyDirection(dlg)
    }

    fun showCustomizeKeysDialog(context: Context, appConfig: AppConfig, onSaved: () -> Unit) {
        val workingSet = appConfig.quickAccessItems.toMutableSet()

        fun showCategorySelectionDialog() {
            val categoryLabels = ACTION_CATEGORIES.map { cat ->
                val activeCount = cat.itemIds.count { workingSet.contains(it) }
                I18n.f("{0}\n({1} از {2} کلید فعال است)", cat.name, activeCount, cat.itemIds.size)
            }.toTypedArray()

            MaterialAlertDialogBuilder(context)
                .setTitle(I18n.t("گروه‌بندی کلیدهای دسترسی سریع"))
                .setItems(categoryLabels) { _, which ->
                    val selectedCategory = ACTION_CATEGORIES[which]
                    val items = selectedCategory.itemIds.mapNotNull { id -> ALL_AVAILABLE_ACTIONS.find { it.id == id } }
                    val itemTitles = items.map { it.defaultTitle }.toTypedArray()
                    val checkedStates = BooleanArray(items.size) { i -> workingSet.contains(items[i].id) }

                    MaterialAlertDialogBuilder(context)
                        .setTitle(selectedCategory.name)
                        .setMultiChoiceItems(itemTitles, checkedStates) { _, itemIdx, isChecked ->
                            val itemId = items[itemIdx].id
                            if (isChecked) {
                                workingSet.add(itemId)
                            } else {
                                workingSet.remove(itemId)
                            }
                        }
                        .setPositiveButton(I18n.t("بستن و ثبت این گروه")) { _, _ ->
                            showCategorySelectionDialog()
                        }
                        .setCancelable(false)
                        .show()
                }
                .setPositiveButton(I18n.t("ذخیره و اعمال")) { _, _ ->
                    if (workingSet.isEmpty()) workingSet.add("status")
                    appConfig.quickAccessItems = workingSet
                    onSaved()
                    val saveMsg = I18n.f("کلیدهای دسترسی سریع ذخیره شد ({0} کلید فعال)", workingSet.size)
                    AccessibilityHelper.announce(null, saveMsg)
                    Toast.makeText(context, saveMsg, Toast.LENGTH_SHORT).show()
                }
                .setNeutralButton(I18n.t("بازگردانی به پیش‌فرض")) { _, _ ->
                    appConfig.quickAccessItems = appConfig.defaultQuickAccessItems
                    onSaved()
                    val defMsg = I18n.t("تنظیمات به حالت پیش‌فرض بازگشت")
                    AccessibilityHelper.announce(null, defMsg)
                    Toast.makeText(context, defMsg, Toast.LENGTH_SHORT).show()
                }
                .setNegativeButton(I18n.t("انصراف"), null)
                .show()
        }

        showCategorySelectionDialog()
    }

    // --- ViewPager2 Adapter for Paging Action Buttons ---
    private class QuickActionPagerAdapter(
        private val activity: Activity,
        private val pages: List<List<ActionItem>>,
        private val onActionClick: (ActionItem, MaterialButton) -> Unit,
        private val onActionLongClick: (ActionItem) -> Unit
    ) : RecyclerView.Adapter<QuickActionPagerAdapter.PageViewHolder>() {

        class PageViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
            val recycler: RecyclerView = itemView as RecyclerView
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): PageViewHolder {
            val rv = RecyclerView(parent.context).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                layoutManager = GridLayoutManager(parent.context, 2)
                setPadding(4, 4, 4, 4)
            }
            return PageViewHolder(rv)
        }

        override fun getItemCount(): Int = pages.size

        override fun onBindViewHolder(holder: PageViewHolder, position: Int) {
            val itemsForPage = pages[position]
            holder.recycler.adapter = QuickActionItemAdapter(activity, itemsForPage, onActionClick, onActionLongClick)
        }
    }

    // --- Grid Adapter for Individual Buttons inside each page ---
    private class QuickActionItemAdapter(
        private val activity: Activity,
        private val items: List<ActionItem>,
        private val onClick: (ActionItem, MaterialButton) -> Unit,
        private val onLongClick: (ActionItem) -> Unit
    ) : RecyclerView.Adapter<QuickActionItemAdapter.BtnViewHolder>() {

        class BtnViewHolder(val button: MaterialButton) : RecyclerView.ViewHolder(button)

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): BtnViewHolder {
            val v = LayoutInflater.from(parent.context).inflate(R.layout.item_quick_action_btn, parent, false) as MaterialButton
            return BtnViewHolder(v)
        }

        override fun getItemCount(): Int = items.size

        override fun onBindViewHolder(holder: BtnViewHolder, position: Int) {
            val item = items[position]
            holder.button.text = item.title
            holder.button.contentDescription = "${item.title}. ${item.description}"
            holder.button.setBackgroundColor(item.bgTint)

            holder.button.setOnClickListener {
                onClick(item, holder.button)
            }

            holder.button.setOnLongClickListener {
                onLongClick(item)
                true
            }

            androidx.core.view.ViewCompat.addAccessibilityAction(
                holder.button,
                I18n.t("حذف این کلید از دسترسی سریع")
            ) { _, _ ->
                onLongClick(item)
                true
            }
        }
    }
}
