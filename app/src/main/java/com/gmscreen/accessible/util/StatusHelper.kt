package com.gmscreen.accessible.util

import com.gmscreen.accessible.util.I18n
import android.content.Context
import android.view.View
import android.view.accessibility.AccessibilityManager
import com.gmscreen.accessible.data.StbRepository
import com.gmscreen.accessible.player.StreamRecorderManager
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import java.io.File

object StatusHelper {

    fun getStatusSummary(context: Context, repository: StbRepository): String {
        val parts = mutableListOf<String>()

        // 1. Connection
        val ip = repository.connectedIp.value
        val model = repository.deviceModel.value
        if (ip.isNotBlank()) {
            val modelName = model.ifBlank { I18n.t("رسیور") }
            parts.add(I18n.f("رسیور {0} متصل است", modelName))
        } else {
            parts.add(I18n.t("رسیور متصل نیست"))
        }

        // 2. Active Channel
        val ch = repository.currentChannel.value
        if (ch != null && ch.serviceName.isNotBlank()) {
            val numStr = if (ch.realChannelNum > 0) I18n.f("شماره {0}", ch.realChannelNum) else ""
            val typeStr = if (ch.isRadio) I18n.t("رادیو") else I18n.t("شبکه")
            parts.add(I18n.f("شبکه فعال روی رسیور: {0} {1} {2}", typeStr, ch.serviceName, numStr).trim())
        } else {
            val totalCh = repository.channels.value.size
            if (totalCh > 0) {
                parts.add(I18n.f("تعداد {0} شبکه در برنامه بارگذاری شده است", totalCh))
            }
        }

        // 3. Playback on Phone
        if (StreamRecorderManager.isStreaming) {
            val chName = StreamRecorderManager.currentChannel?.serviceName ?: I18n.t("شبکه")
            parts.add(I18n.f("پخش زنده روی گوشی فعال است برای شبکه {0}", chName))
        } else {
            parts.add(I18n.t("پخش زنده روی گوشی غیرفعال است"))
        }

        // 4. Phone Direct Recording
        if (StreamRecorderManager.isRecording) {
            val recCh = StreamRecorderManager.currentChannel?.serviceName ?: I18n.t("شبکه")
            val elapsed = StreamRecorderManager.recordingElapsedSeconds
            val h = elapsed / 3600
            val m = (elapsed % 3600) / 60
            val s = elapsed % 60
            val dur = if (h > 0) I18n.f("{0} ساعت و {1} دقیقه", h, m) else if (m > 0) I18n.f("{0} دقیقه و {1} ثانیه", m, s) else I18n.f("{0} ثانیه", s)
            parts.add(I18n.f("کانال {0} در حال ضبط روی گوشی است. مدت زمان ضبط: {1}", recCh, dur))
        } else {
            parts.add(I18n.t("هیچ شبکه‌ای در حال ضبط روی گوشی نیست"))
        }

        // 5. STB Flash Recording
        if (repository.isStbRecording.value) {
            val recCh = repository.stbRecordingChannelName.value.ifBlank {
                repository.currentChannel.value?.serviceName ?: I18n.t("شبکه")
            }
            val startMs = repository.stbRecordingStartTime.value
            val elapsedSec = if (startMs > 0L) (System.currentTimeMillis() - startMs) / 1000 else 0L
            val h = elapsedSec / 3600
            val m = (elapsedSec % 3600) / 60
            val s = elapsedSec % 60
            val dur = if (h > 0) I18n.f("{0} ساعت و {1} دقیقه", h, m) else if (m > 0) I18n.f("{0} دقیقه و {1} ثانیه", m, s) else I18n.f("{0} ثانیه", s)
            parts.add(I18n.f("کانال {0} در حال ضبط روی فلش رسیور است. مدت زمان ضبط: {1}", recCh, dur))
        } else {
            parts.add(I18n.t("هیچ شبکه‌ای در حال ضبط روی فلش نیست"))
        }

        // 6. STB Scheduled Timers (if known)
        val stbTimersFile = File(StorageManager.getRecordingsDir(context), "stb_scheduled_timers.json")
        var stbTimersCount = 0
        if (stbTimersFile.exists()) {
            try {
                val json = stbTimersFile.readText(Charsets.UTF_8)
                val type = object : TypeToken<List<Map<String, Any>>>() {}.type
                val list: List<Map<String, Any>> = Gson().fromJson(json, type) ?: emptyList()
                stbTimersCount = list.size
            } catch (_: Exception) {}
        }
        if (stbTimersCount > 0) {
            parts.add(I18n.f("تعداد {0} زمان‌بندی ضبط روی فلش رسیور ثبت شده است", stbTimersCount))
        }

        // 7. Phone Timers
        val phoneTimersFile = File(StorageManager.getRecordingsDir(context), "scheduled_timers.json")
        var phoneTimersCount = 0
        if (phoneTimersFile.exists()) {
            try {
                val json = phoneTimersFile.readText(Charsets.UTF_8)
                val type = object : TypeToken<List<Map<String, Any>>>() {}.type
                val list: List<Map<String, Any>> = Gson().fromJson(json, type) ?: emptyList()
                phoneTimersCount = list.size
            } catch (_: Exception) {}
        }
        if (phoneTimersCount > 0) {
            parts.add(I18n.f("تعداد {0} زمان‌بندی ضبط خودکار در صف گوشی قرار دارد", phoneTimersCount))
        }

        return parts.joinToString(". ") + "."
    }

    fun announceStatus(context: Context, repository: StbRepository, anchorView: View? = null) {
        val summary = getStatusSummary(context, repository)
        val am = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager
        val isScreenReaderActive = am != null && am.isEnabled && am.isTouchExplorationEnabled

        if (isScreenReaderActive && anchorView != null) {
            // When TalkBack / screen reader is active, announce through accessibility service so eSpeak reads it once
            AccessibilityHelper.announce(anchorView, summary)
        } else {
            // Sighted user or accessibility touch exploration not active: speak via internal TTS
            TtsHelper.speak(summary, interrupt = true)
        }
    }
}
