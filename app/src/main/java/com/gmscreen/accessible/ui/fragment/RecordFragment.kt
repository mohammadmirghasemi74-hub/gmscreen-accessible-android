package com.gmscreen.accessible.ui.fragment

import com.gmscreen.accessible.util.I18n
import android.app.TimePickerDialog
import android.content.Context
import android.content.Intent
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.FileProvider
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.gmscreen.accessible.GMScreenApplication
import com.gmscreen.accessible.R
import com.gmscreen.accessible.data.model.Channel
import com.gmscreen.accessible.protocol.RcuKey
import com.gmscreen.accessible.util.AccessibilityHelper
import com.gmscreen.accessible.util.StorageManager
import com.gmscreen.accessible.util.TtsHelper
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class RecordFragment : Fragment() {

    private lateinit var txtInstantRecStatus: TextView
    private lateinit var btnStartPhoneVideoRec: MaterialButton
    private lateinit var btnStartPhoneAudioRec: MaterialButton
    private lateinit var btnStopPhoneRec: MaterialButton
    private lateinit var btnStbToggleRecord: MaterialButton
    private lateinit var btnViewRecordings: MaterialButton
    private lateinit var txtStbRecordStatus: TextView
    private var isStbRecording = false

    private lateinit var btnAddStbTimer: MaterialButton
    private lateinit var btnStopStbScheduledRec: MaterialButton
    private lateinit var containerStbTimers: LinearLayout
    private lateinit var txtNoStbTimers: TextView

    private lateinit var btnAddPhoneTimer: MaterialButton
    private lateinit var btnStopPhoneScheduledRec: MaterialButton
    private lateinit var containerPhoneTimers: LinearLayout
    private lateinit var txtNoPhoneTimers: TextView

    private var isRecordingOnPhone = false
    private var lastRecordingWasAudio = false
    private var currentRecordingFile: File? = null
    private var recSeconds = 0
    private val timerHandler = Handler(Looper.getMainLooper())
    private val timerRunnable = object : Runnable {
        override fun run() {
            if (isRecordingOnPhone) {
                recSeconds++
                val mins = recSeconds / 60
                val secs = recSeconds % 60
                val mb = String.format(Locale.US, "%.1f", com.gmscreen.accessible.player.StreamRecorderManager.recordedBytes / (1024f * 1024f))
                txtInstantRecStatus.text = I18n.f("در حال ضبط روی گوشی… %02d:%02d ({0} MB)", mb).format(mins, secs)
                timerHandler.postDelayed(this, 1000)
            }
        }
    }

    private var stbRecSeconds = 0
    private val stbTimerHandler = Handler(Looper.getMainLooper())
    private val stbTimerRunnable = object : Runnable {
        override fun run() {
            if (isStbRecording) {
                stbRecSeconds++
                val hours = stbRecSeconds / 3600
                val mins = (stbRecSeconds % 3600) / 60
                val secs = stbRecSeconds % 60
                val timeStr = if (hours > 0) {
                    "%02d:%02d:%02d".format(hours, mins, secs)
                } else {
                    "%02d:%02d".format(mins, secs)
                }
                txtStbRecordStatus.text = I18n.f("در حال ضبط روی فلش رسیور… {0}", timeStr)
                stbTimerHandler.postDelayed(this, 1000)
            }
        }
    }

    // Local STB Timers list
    data class StbScheduledTimer(
        val id: String,
        val channelName: String,
        val channelId: String,
        val isRadio: Boolean,
        val startHour: Int,
        val startMinute: Int,
        val durationMinutes: Int,
        val endHour: Int,
        val endMinute: Int,
        val repeatMode: Int = 0,
        val autoWake: Boolean = false,
        val autoPowerOff: Boolean = false,
        val autoDelete: Boolean = false,
        var isRecordingActive: Boolean = false,
        var isFinished: Boolean = false,
        var lastTriggeredDate: String = "",
        val targetMonth: Int = 0,
        val targetDay: Int = 0,
        var activeEndMs: Long = 0L,
        var preWakeDate: String = ""
    )
    // Local Phone Timers list
    data class PhoneScheduledTimer(
        val id: String,
        val channelName: String,
        val channelId: String,
        val isAudioOnly: Boolean,
        val startHour: Int,
        val startMinute: Int,
        val durationMinutes: Int,
        var isTriggered: Boolean = false,
        val endHour: Int = (startHour + durationMinutes / 60) % 24,
        val endMinute: Int = (startMinute + durationMinutes % 60) % 60,
        val repeatMode: Int = 0,
        val autoWake: Boolean = false,
        val autoPowerOff: Boolean = false,
        val autoDelete: Boolean = false,
        val targetYear: Int = 0,
        val targetMonth: Int = 0,
        val targetDay: Int = 0,
        var lastTriggeredDate: String = "",
        var preWakeDate: String = ""
    )

    companion object {
        private val watcherScope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + Dispatchers.IO)
        private val stbTimers = java.util.concurrent.CopyOnWriteArrayList<StbScheduledTimer>()
        private val phoneTimers = java.util.concurrent.CopyOnWriteArrayList<PhoneScheduledTimer>()
        @Volatile private var isStbWatcherRunning = false
        @Volatile private var isPhoneWatcherRunning = false
        @Volatile private var activeFragmentRef: java.lang.ref.WeakReference<RecordFragment>? = null
        @Volatile private var activePhoneTimer: PhoneScheduledTimer? = null
        @Volatile private var activePhoneTimerEndMs: Long = 0L
        @Volatile private var timerWakeLock: android.os.PowerManager.WakeLock? = null

        private fun computeStartWallMs(startH: Int, startM: Int): Long {
            val startCal = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, startH)
                set(Calendar.MINUTE, startM)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            return startCal.timeInMillis
        }

        private fun computeExactEndWallMs(startH: Int, startM: Int, endH: Int, endM: Int): Long {
            val endCal = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, endH)
                set(Calendar.MINUTE, endM)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val startTotal = startH * 60 + startM
            val endTotal = endH * 60 + endM
            if (endTotal <= startTotal) {
                endCal.add(Calendar.DAY_OF_MONTH, 1)
            }
            return endCal.timeInMillis
        }

        private fun updateRecWakeLock(ctx: Context) {
            val needLock = (activePhoneTimer != null) || stbTimers.any { it.isRecordingActive }
            try {
                if (needLock) {
                    if (timerWakeLock == null) {
                        val pm = ctx.getSystemService(Context.POWER_SERVICE) as? android.os.PowerManager
                        timerWakeLock = pm?.newWakeLock(android.os.PowerManager.PARTIAL_WAKE_LOCK, "GMScreen:ScheduledTimer")?.apply {
                            setReferenceCounted(false)
                        }
                    }
                    if (timerWakeLock?.isHeld == false) {
                        timerWakeLock?.acquire(6 * 60 * 60 * 1000L)
                    }
                } else {
                    if (timerWakeLock?.isHeld == true) {
                        timerWakeLock?.release()
                    }
                }
            } catch (_: Exception) {}
        }

        private fun saveStbTimersWithCtx(ctx: Context) {
            val file = File(StorageManager.getRecordingsDir(ctx), "stb_scheduled_timers.json")
            try {
                val json = Gson().toJson(stbTimers.toList())
                file.writeText(json, Charsets.UTF_8)
            } catch (_: Exception) {}
        }

        private fun savePhoneTimersWithCtx(ctx: Context) {
            val file = File(StorageManager.getRecordingsDir(ctx), "scheduled_timers.json")
            try {
                val json = Gson().toJson(phoneTimers.toList())
                file.writeText(json, Charsets.UTF_8)
            } catch (_: Exception) {}
        }
    }

    private var isScheduledPhoneRecordingActive = false

    private val repository get() = GMScreenApplication.instance.repository
    private val appConfig get() = GMScreenApplication.instance.appConfig
    private val mainHandler = Handler(Looper.getMainLooper())

    private val recorderStateListener = object : com.gmscreen.accessible.player.StreamRecorderManager.StreamStateListener {
        override fun onStreamingStarted(httpUrl: String) {}
        override fun onStreamingStopped() {}
        override fun onRecordingProgress(bytesWritten: Long) {}
        override fun onError(error: String) {}
        override fun onRecordingStarted(file: File) {
            mainHandler.post { if (isAdded) syncPhoneRecordingUi() }
        }
        override fun onRecordingStopped(file: File, totalBytes: Long) {
            mainHandler.post {
                if (isAdded) {
                    syncPhoneRecordingUi()
                    val sizeMb = String.format(Locale.US, "%.1f", totalBytes / (1024f * 1024f))
                    txtInstantRecStatus.text = I18n.f("ضبط متوقف شد. ذخیره در: {0} ({1} MB)", file.name, sizeMb)
                }
            }
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        val view = inflater.inflate(R.layout.fragment_record, container, false)

        txtInstantRecStatus = view.findViewById(R.id.txtInstantRecStatus)
        btnStartPhoneVideoRec = view.findViewById(R.id.btnStartPhoneVideoRec)
        btnStartPhoneAudioRec = view.findViewById(R.id.btnStartPhoneAudioRec)
        btnStopPhoneRec = view.findViewById(R.id.btnStopPhoneRec)
        btnStbToggleRecord = view.findViewById(R.id.btnStbToggleRecord)
        btnViewRecordings = view.findViewById(R.id.btnViewRecordings)
        txtStbRecordStatus = view.findViewById(R.id.txtStbRecordStatus)

        btnAddStbTimer = view.findViewById(R.id.btnAddStbTimer)
        btnStopStbScheduledRec = view.findViewById(R.id.btnStopStbScheduledRec)
        containerStbTimers = view.findViewById(R.id.containerStbTimers)
        txtNoStbTimers = view.findViewById(R.id.txtNoStbTimers)

        btnAddPhoneTimer = view.findViewById(R.id.btnAddPhoneTimer)
        btnStopPhoneScheduledRec = view.findViewById(R.id.btnStopPhoneScheduledRec)
        containerPhoneTimers = view.findViewById(R.id.containerPhoneTimers)
        txtNoPhoneTimers = view.findViewById(R.id.txtNoPhoneTimers)

        setupListeners()
        observeData()
        loadStbTimers()
        startStbTimerWatcher()
        loadPhoneTimers()
        startPhoneTimerWatcher()
        updateFormatLabels()
        com.gmscreen.accessible.player.StreamRecorderManager.addListener(recorderStateListener)
        com.gmscreen.accessible.util.ThemeHelper.applyToViewTree(view)

        return view
    }

    override fun onResume() {
        super.onResume()
        activeFragmentRef = java.lang.ref.WeakReference(this)
        updateFormatLabels()
        syncPhoneRecordingUi()
        isStbRecording = repository.isStbRecording.value
        updateStbRecordButtonUi()
    }

    private fun applyPhoneRecordingToggleUi(isAudio: Boolean) {
        if (isAudio) {
            btnStartPhoneAudioRec.text = I18n.t("■ توقف ضبط صوتی")
            btnStartPhoneAudioRec.contentDescription = I18n.t("توقف ضبط صوتی گوشی")
            btnStartPhoneAudioRec.backgroundTintList = android.content.res.ColorStateList.valueOf(
                androidx.core.content.ContextCompat.getColor(requireContext(), R.color.accent_red)
            )
            btnStartPhoneVideoRec.isEnabled = false
        } else {
            btnStartPhoneVideoRec.text = I18n.t("■ توقف ضبط تصویری")
            btnStartPhoneVideoRec.contentDescription = I18n.t("توقف ضبط تصویری گوشی")
            btnStartPhoneVideoRec.backgroundTintList = android.content.res.ColorStateList.valueOf(
                androidx.core.content.ContextCompat.getColor(requireContext(), R.color.accent_red)
            )
            btnStartPhoneAudioRec.isEnabled = false
        }
        btnStopPhoneRec.visibility = View.GONE
        btnStopPhoneScheduledRec.visibility = View.GONE
    }

    private fun syncPhoneRecordingUi() {
        if (!isAdded) return
        val isRec = com.gmscreen.accessible.player.StreamRecorderManager.isRecording
        if (isRec) {
            isRecordingOnPhone = true
            lastRecordingWasAudio = com.gmscreen.accessible.player.StreamRecorderManager.isRecordingAudioOnly
            recSeconds = com.gmscreen.accessible.player.StreamRecorderManager.recordingElapsedSeconds.toInt()
            val chName = com.gmscreen.accessible.player.StreamRecorderManager.currentChannel?.serviceName ?: I18n.t("شبکه")
            txtInstantRecStatus.text = I18n.f("در حال ضبط روی گوشی ({0})...", chName)
            applyPhoneRecordingToggleUi(lastRecordingWasAudio)
            timerHandler.removeCallbacks(timerRunnable)
            timerHandler.post(timerRunnable)
        } else if (!isRec && isRecordingOnPhone) {
            isRecordingOnPhone = false
            isScheduledPhoneRecordingActive = false
            timerHandler.removeCallbacks(timerRunnable)
            btnStopPhoneRec.visibility = View.GONE
            btnStopPhoneScheduledRec.visibility = View.GONE
            btnStartPhoneVideoRec.isEnabled = true
            btnStartPhoneAudioRec.isEnabled = true
            updateFormatLabels()
        }
    }

    private fun updateFormatLabels() {
        if (!isAdded) return
        if (isRecordingOnPhone) {
            applyPhoneRecordingToggleUi(lastRecordingWasAudio)
            return
        }
        val vidFmt = appConfig.videoRecFormat.uppercase()
        val audFmt = appConfig.audioRecFormat.uppercase()
        btnStartPhoneVideoRec.text = I18n.f("تصویری گوشی ({0})", vidFmt)
        btnStartPhoneVideoRec.contentDescription = I18n.f("شروع ضبط تصویری با فرمت {0} بر روی حافظه گوشی", vidFmt)
        btnStartPhoneVideoRec.backgroundTintList = android.content.res.ColorStateList.valueOf(
            androidx.core.content.ContextCompat.getColor(requireContext(), R.color.accent_red)
        )
        btnStartPhoneAudioRec.text = I18n.f("صوتی گوشی ({0})", audFmt)
        btnStartPhoneAudioRec.contentDescription = I18n.f("شروع ضبط صوتی با فرمت {0} بر روی حافظه گوشی", audFmt)
        btnStartPhoneAudioRec.backgroundTintList = android.content.res.ColorStateList.valueOf(
            androidx.core.content.ContextCompat.getColor(requireContext(), R.color.primary)
        )
    }

    private fun setupListeners() {
        btnStartPhoneVideoRec.setOnClickListener {
            if (isRecordingOnPhone) {
                stopPhoneRecording()
            } else {
                isScheduledPhoneRecordingActive = false
                startPhoneRecording(isAudioOnly = false)
            }
        }

        btnStartPhoneAudioRec.setOnClickListener {
            if (isRecordingOnPhone) {
                stopPhoneRecording()
            } else {
                isScheduledPhoneRecordingActive = false
                startPhoneRecording(isAudioOnly = true)
            }
        }

        btnStopPhoneRec.setOnClickListener {
            stopPhoneRecording()
        }

        btnViewRecordings.setOnClickListener {
            com.gmscreen.accessible.util.RecordingsDialogHelper.showRecordingsDialog(requireContext(), btnViewRecordings)
        }

        btnStbToggleRecord.setOnClickListener {
            if (repository.connectedIp.value.isBlank()) {
                val msg = I18n.t("رسیور متصل نیست. ابتدا در سربرگ اتصال وصل شوید.")
                Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
                if (!isStbRecording) {
                    repository.sendRcuKey(RcuKey.RECORD)
                    withContext(Dispatchers.Main) {
                        isStbRecording = true
                        com.gmscreen.accessible.service.GMScreenBackgroundService.notifyStbRecordingState(true, repository.currentChannel.value?.serviceName ?: I18n.t("شبکه"))
                        updateStbRecordButtonUi()
                        val msg = I18n.t("دستور شروع ضبط روی فلش مموری رسیور ارسال شد")
                        AccessibilityHelper.announce(btnStbToggleRecord, msg)
                        Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()
                    }
                } else {
                    repository.sendRcuKey(RcuKey.STOP)
                    kotlinx.coroutines.delay(800)
                    repository.sendRcuKey(RcuKey.OK)
                    kotlinx.coroutines.delay(500)
                    repository.sendRcuKey(RcuKey.EXIT)
                    withContext(Dispatchers.Main) {
                        isStbRecording = false
                        stbRecSeconds = 0
                        com.gmscreen.accessible.service.GMScreenBackgroundService.notifyStbRecordingState(false, "")
                        updateStbRecordButtonUi()
                        val msg = I18n.t("دستور توقف ضبط به رسیور ارسال شد")
                        AccessibilityHelper.announce(btnStbToggleRecord, msg)
                        Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }

        btnAddStbTimer.setOnClickListener {
            showAddOrEditStbTimerDialog()
        }

        btnAddPhoneTimer.setOnClickListener {
            showAddOrEditPhoneTimerDialog()
        }

        btnStopStbScheduledRec.setOnClickListener {
            viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
                repository.sendRcuKey(RcuKey.STOP)
                kotlinx.coroutines.delay(800)
                repository.sendRcuKey(RcuKey.OK)
                kotlinx.coroutines.delay(500)
                repository.sendRcuKey(RcuKey.EXIT)
                withContext(Dispatchers.Main) {
                    isStbRecording = false
                    stbRecSeconds = 0
                    com.gmscreen.accessible.service.GMScreenBackgroundService.notifyStbRecordingState(false, "")
                    updateStbRecordButtonUi()
                    val msg = I18n.t("دستور توقف ضبط به رسیور ارسال شد")
                    AccessibilityHelper.announce(btnStopStbScheduledRec, msg)
                    Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()
                }
            }
        }

        btnStopPhoneScheduledRec.setOnClickListener {
            stopPhoneRecording()
            AccessibilityHelper.announce(btnStopPhoneScheduledRec, I18n.t("ضبط زمان‌بندی گوشی متوقف شد"))
        }

        updateStbRecordButtonUi()
    }

    private fun updateStbRecordButtonUi() {
        if (!isAdded) return
        if (isStbRecording) {
            val hours = stbRecSeconds / 3600
            val mins = (stbRecSeconds % 3600) / 60
            val secs = stbRecSeconds % 60
            val timeStr = if (hours > 0) "%02d:%02d:%02d".format(hours, mins, secs) else "%02d:%02d".format(mins, secs)
            btnStbToggleRecord.text = I18n.t("■ توقف ضبط روی فلش")
            btnStbToggleRecord.contentDescription = I18n.t("توقف ضبط روی فلش رسیور")
            btnStbToggleRecord.backgroundTintList = android.content.res.ColorStateList.valueOf(
                resources.getColor(R.color.accent_red, null)
            )
            txtStbRecordStatus.text = I18n.f("در حال ضبط روی فلش رسیور… {0}", timeStr)
            txtStbRecordStatus.setTextColor(resources.getColor(R.color.accent_red, null))
            btnStopStbScheduledRec.visibility = View.GONE
            stbTimerHandler.removeCallbacks(stbTimerRunnable)
            stbTimerHandler.post(stbTimerRunnable)
        } else {
            stbTimerHandler.removeCallbacks(stbTimerRunnable)
            stbRecSeconds = 0
            btnStbToggleRecord.text = I18n.t("شروع ضبط روی فلش رسیور")
            btnStbToggleRecord.contentDescription = I18n.t("شروع ضبط کانال جاری بر روی حافظه فلش متصل به رسیور")
            btnStbToggleRecord.backgroundTintList = android.content.res.ColorStateList.valueOf(
                resources.getColor(R.color.accent_green, null)
            )
            txtStbRecordStatus.text = I18n.t("وضعیت ضبط رسیور: غیرفعال")
            txtStbRecordStatus.setTextColor(resources.getColor(R.color.text_secondary, null))
            btnStopStbScheduledRec.visibility = View.GONE
        }
    }

    private fun observeData() {
        viewLifecycleOwner.lifecycleScope.launch {
            repository.isStbRecording.collect { stbRec ->
                if (isAdded && isStbRecording != stbRec) {
                    isStbRecording = stbRec
                    updateStbRecordButtonUi()
                }
            }
        }
    }

    private fun showAccessibleHourPicker(title: String, selectedHour: Int, onHourSelected: (Int) -> Unit) {
        // Ordered from 1 AM (1 صبح/بامداد) through 12 AM (12 نیمه‌شب / ۲۴)
        val orderedHours = (1..23).toList() + listOf(0)
        val selectedIdx = orderedHours.indexOf(selectedHour).coerceAtLeast(0)
        val hourLabels = orderedHours.map { h ->
            val h12 = if (h == 0 || h == 12) 12 else if (h > 12) h - 12 else h
            val period = when {
                h in 1..4 -> I18n.t("بامداد")
                h in 5..11 -> I18n.t("صبح")
                h == 12 -> I18n.t("ظهر")
                h in 13..16 -> I18n.t("بعدازظهر")
                h in 17..19 -> I18n.t("عصر")
                h in 20..23 -> I18n.t("شب")
                else -> I18n.t("۱۲ بعد از ظهر / نیمه‌شب")
            }
            if (h == 0) {
                I18n.t("ساعت ۰۰:۰۰ (۱۲ بعد از ظهر / نیمه‌شب)")
            } else {
                I18n.t("ساعت %02d:۰۰ (%d %s)").format(h, h12, period)
            }
        }.toTypedArray()

        val dialog = MaterialAlertDialogBuilder(requireContext())
            .setTitle(title)
            .setSingleChoiceItems(hourLabels, selectedIdx) { dlg, which ->
                val chosenHour = orderedHours[which]
                dlg.dismiss()
                onHourSelected(chosenHour)
            }
            .setNegativeButton(I18n.t("انصراف"), null)
            .create()

        dialog.setOnShowListener {
            dialog.listView?.let { lv ->
                lv.post {
                    lv.setItemChecked(selectedIdx, true)
                    lv.setSelection(selectedIdx)
                }
            }
        }

        dialog.show()
    }

    private fun showAccessibleMinutePicker(title: String, selectedMinute: Int, onMinuteSelected: (Int) -> Unit) {
        val minutes = Array(12) { i ->
            val m = i * 5
            String.format(Locale.US, I18n.t("%02d دقیقه"), m)
        }
        val selectedIdx = kotlin.math.round(selectedMinute / 5.0).toInt().coerceIn(0, 11)
        val dialog = MaterialAlertDialogBuilder(requireContext())
            .setTitle(title)
            .setSingleChoiceItems(minutes, selectedIdx) { dlg, which ->
                dlg.dismiss()
                onMinuteSelected(which * 5)
            }
            .setNeutralButton(I18n.t("تنظیم دقیق عددی (۰ تا ۵۹)")) { _, _ ->
                showCustomMinuteInputDialog(onMinuteSelected)
            }
            .setNegativeButton(I18n.t("انصراف"), null)
            .create()

        dialog.setOnShowListener {
            dialog.listView?.let { lv ->
                lv.post {
                    lv.setItemChecked(selectedIdx, true)
                    lv.setSelection(selectedIdx)
                }
            }
        }

        dialog.show()
    }

    private fun showCustomMinuteInputDialog(onMinuteSelected: (Int) -> Unit) {
        val input = EditText(requireContext()).apply {
            inputType = InputType.TYPE_CLASS_NUMBER
            hint = I18n.t("دقیقه بین ۰ تا ۵۹")
            setPadding(40, 30, 40, 30)
        }
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(I18n.t("ورود دقیقه دلخواه (۰ تا ۵۹)"))
            .setView(input)
            .setPositiveButton(I18n.t("تأیید")) { _, _ ->
                val v = input.text.toString().trim().toIntOrNull()?.coerceIn(0, 59) ?: 0
                onMinuteSelected(v)
            }
            .setNegativeButton(I18n.t("انصراف"), null)
            .show()
    }

    private fun showAccessibleDatePicker(
        title: String,
        useJalali: Boolean,
        includeYear: Boolean,
        initGy: Int,
        initGm: Int,
        initGd: Int,
        onPicked: (gy: Int, gm: Int, gd: Int) -> Unit
    ) {
        val ctx = requireContext()
        val calNow = Calendar.getInstance()
        val curGy = calNow.get(Calendar.YEAR)
        val curGm = calNow.get(Calendar.MONTH) + 1
        val curGd = calNow.get(Calendar.DAY_OF_MONTH)
        val (curJy, curJm, curJd) = com.gmscreen.accessible.util.JalaliCalendar.gregorianToJalali(curGy, curGm, curGd)
        val (initJy, initJm, initJd) = com.gmscreen.accessible.util.JalaliCalendar.gregorianToJalali(initGy, initGm, initGd)

        val initY = if (useJalali) initJy else initGy
        val initM = if (useJalali) initJm else initGm
        val initD = if (useJalali) initJd else initGd
        val curY = if (useJalali) curJy else curGy
        val curM = if (useJalali) curJm else curGm
        val curD = if (useJalali) curJd else curGd

        fun pickDay(jyOrGy: Int, jmOrGm: Int) {
            val maxD = if (useJalali) {
                com.gmscreen.accessible.util.JalaliCalendar.daysInJalaliMonth(jyOrGy, jmOrGm)
            } else {
                com.gmscreen.accessible.util.JalaliCalendar.daysInGregorianMonth(jyOrGy, jmOrGm)
            }
            val dayLabels = (1..maxD).map { d ->
                val todayTag = if (jyOrGy == curY && jmOrGm == curM && d == curD) {
                    I18n.tr(" (امروز)", " (Today)", " (اليوم)")
                } else ""
                I18n.tr("روز $d$todayTag", "Day $d$todayTag", "يوم $d$todayTag")
            }.toTypedArray()
            val defDayIdx = (if (jyOrGy == initY && jmOrGm == initM) initD else if (jyOrGy == curY && jmOrGm == curM) curD else 1).coerceIn(1, maxD) - 1
            var selDayIdx = defDayIdx
            MaterialAlertDialogBuilder(ctx)
                .setTitle(I18n.tr("انتخاب روز ماه", "Select Day of Month", "اختر يوم الشهر"))
                .setSingleChoiceItems(dayLabels, defDayIdx) { dlg, dIdx ->
                    selDayIdx = dIdx
                    val pickedDay = selDayIdx + 1
                    dlg.dismiss()
                    if (useJalali) {
                        val (gy, gm, gd) = com.gmscreen.accessible.util.JalaliCalendar.jalaliToGregorian(jyOrGy, jmOrGm, pickedDay)
                        onPicked(gy, gm, gd)
                    } else {
                        onPicked(jyOrGy, jmOrGm, pickedDay)
                    }
                }
                .setPositiveButton(I18n.tr("تأیید", "Confirm", "تأكيد")) { _, _ ->
                    val pickedDay = selDayIdx + 1
                    if (useJalali) {
                        val (gy, gm, gd) = com.gmscreen.accessible.util.JalaliCalendar.jalaliToGregorian(jyOrGy, jmOrGm, pickedDay)
                        onPicked(gy, gm, gd)
                    } else {
                        onPicked(jyOrGy, jmOrGm, pickedDay)
                    }
                }
                .setNegativeButton(I18n.t("انصراف"), null)
                .show()
        }

        fun pickMonth(yearVal: Int) {
            val monthNames = if (useJalali) {
                (1..12).map { m ->
                    val faName = com.gmscreen.accessible.util.JalaliCalendar.JALALI_MONTH_NAMES[m]
                    val thisM = if (yearVal == curY && m == curM) I18n.tr(" (این ماه)", " (Current Month)", " (هذا الشهر)") else ""
                    I18n.tr("$m - $faName$thisM", "$m - Jalali Month $m$thisM", "$m - شهر $m$thisM")
                }.toTypedArray()
            } else {
                val enMonths = arrayOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
                (1..12).map { m ->
                    val thisM = if (yearVal == curY && m == curM) I18n.tr(" (این ماه)", " (Current Month)", " (هذا الشهر)") else ""
                    "${"%02d".format(m)} - ${enMonths[m - 1]}$thisM"
                }.toTypedArray()
            }
            val defMonthIdx = (if (yearVal == initY) initM else curM).coerceIn(1, 12) - 1
            var selMonthIdx = defMonthIdx
            MaterialAlertDialogBuilder(ctx)
                .setTitle(title)
                .setSingleChoiceItems(monthNames, defMonthIdx) { dlg, mIdx ->
                    selMonthIdx = mIdx
                    dlg.dismiss()
                    pickDay(yearVal, selMonthIdx + 1)
                }
                .setPositiveButton(I18n.tr("تأیید", "Confirm", "تأكيد")) { _, _ ->
                    pickDay(yearVal, selMonthIdx + 1)
                }
                .setNegativeButton(I18n.t("انصراف"), null)
                .show()
        }

        if (!includeYear) {
            pickMonth(initGy)
            return
        }

        val years = listOf(curY, curY + 1).distinct()
        val yearLabels = years.map { y ->
            if (y == curY) I18n.tr("$y (امسال)", "$y (Current Year)", "$y (السنة الحالية)") else y.toString()
        }.toTypedArray()
        val defYearIdx = years.indexOf(initY).takeIf { it >= 0 } ?: 0
        var selYearIdx = defYearIdx
        MaterialAlertDialogBuilder(ctx)
            .setTitle(I18n.tr("انتخاب سال", "Select Year", "اختر السنة"))
            .setSingleChoiceItems(yearLabels, defYearIdx) { dlg, yIdx ->
                selYearIdx = yIdx
                dlg.dismiss()
                pickMonth(years[selYearIdx])
            }
            .setPositiveButton(I18n.tr("تأیید", "Confirm", "تأكيد")) { _, _ ->
                pickMonth(years[selYearIdx])
            }
            .setNegativeButton(I18n.t("انصراف"), null)
            .show()
    }

    private fun showAddOrEditStbTimerDialog(existingTimer: StbScheduledTimer? = null) {
        val channels = repository.channels.value
        if (channels.isEmpty()) {
            Toast.makeText(requireContext(), I18n.t("ابتدا باید به رسیور متصل شوید تا کانال‌ها دریافت شوند"), Toast.LENGTH_SHORT).show()
            return
        }

        val cal = Calendar.getInstance()
        var targetChannel = if (existingTimer != null) {
            channels.find { it.serviceId == existingTimer.channelId }
                ?: Channel(
                    serviceId = existingTimer.channelId,
                    serviceName = existingTimer.channelName,
                    isRadio = existingTimer.isRadio
                )
        } else {
            repository.currentChannel.value ?: channels.first()
        }

        val curGy = cal.get(Calendar.YEAR)
        var targetMonth = existingTimer?.targetMonth?.takeIf { it in 1..12 } ?: (cal.get(Calendar.MONTH) + 1)
        var targetDay = existingTimer?.targetDay?.takeIf { it in 1..31 } ?: cal.get(Calendar.DAY_OF_MONTH)
        var startH = existingTimer?.startHour ?: ((cal.get(Calendar.HOUR_OF_DAY) + 1) % 24)
        var startM = existingTimer?.startMinute ?: 0
        var endH = existingTimer?.endHour ?: ((startH + 1) % 24)
        var endM = existingTimer?.endMinute ?: 0
        var repeatMode = existingTimer?.repeatMode ?: 0
        var autoWake = existingTimer?.autoWake ?: false
        var autoPowerOff = existingTimer?.autoPowerOff ?: false
        var autoDelete = existingTimer?.autoDelete ?: false

        val repeatTitles = arrayOf(I18n.t("یک‌بار (پیش‌فرض)"), I18n.t("روزانه (هر روز)"), I18n.t("هفتگی (همین روز هر هفته)"))

        val context = requireContext()
        val scrollView = ScrollView(context).apply {
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        val container = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 20, 32, 20)
        }
        scrollView.addView(container)

        fun addRow(title: String, initialVal: String, onClick: (TextView, View) -> Unit): Pair<TextView, View> {
            val row = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                isFocusable = true
                isClickable = true
                setBackgroundResource(R.drawable.card_channel_bg)
                setPadding(28, 20, 28, 20)
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                    setMargins(0, 6, 0, 8)
                }
            }
            val txtTitle = TextView(context).apply {
                text = title
                textSize = 14f
                setTypeface(null, Typeface.BOLD)
                setTextColor(resources.getColor(R.color.accent_green, null))
            }
            val txtVal = TextView(context).apply {
                text = initialVal
                textSize = 13f
                setTextColor(resources.getColor(R.color.text_primary, null))
                setPadding(0, 4, 0, 0)
            }
            row.addView(txtTitle)
            row.addView(txtVal)
            row.contentDescription = I18n.f("{0}: {1}. برای تغییر ضربه بزنید.", title, initialVal)
            row.setOnClickListener { onClick(txtVal, row) }
            container.addView(row)
            return Pair(txtVal, row)
        }

        lateinit var txtCh: TextView; lateinit var rowCh: View
        lateinit var txtStartH: TextView; lateinit var rowStartH: View
        lateinit var txtStartM: TextView; lateinit var rowStartM: View
        lateinit var txtEndH: TextView; lateinit var rowEndH: View
        lateinit var txtEndM: TextView; lateinit var rowEndM: View
        lateinit var txtRepeat: TextView; lateinit var rowRepeat: View
        lateinit var txtWake: TextView; lateinit var rowWake: View
        lateinit var txtPowerOff: TextView; lateinit var rowPowerOff: View
        lateinit var txtDelete: TextView; lateinit var rowDelete: View

        val p0 = addRow(I18n.t("۱. شبکه انتخابی"), targetChannel.serviceName) { txt, row ->
            showChannelPicker(I18n.t("انتخاب شبکه برای ضبط رسیور"), targetChannel) { chosen ->
                targetChannel = chosen
                txt.text = targetChannel.serviceName
                row.contentDescription = I18n.f("۱. شبکه انتخابی: {0}. برای تغییر ضربه بزنید.", targetChannel.serviceName)
                AccessibilityHelper.announce(row, I18n.f("شبکه {0} انتخاب شد", targetChannel.serviceName))
                row.requestFocus()
            }
        }
        txtCh = p0.first; rowCh = p0.second

        val stbDateLabel: () -> String = { "%02d-%02d (Gregorian)".format(targetMonth, targetDay) }
        addRow(
            I18n.tr(
                "تاریخ ضبط (روز و ماه میلادی رسیور)",
                "Recording Date (STB Gregorian Month/Day)",
                "تاريخ التسجيل (اليوم والشهر الميلادي للرسيفر)"
            ),
            stbDateLabel()
        ) { txt, row ->
            showAccessibleDatePicker(
                title = I18n.tr("انتخاب ماه میلادی رسیور", "Select STB Month (Gregorian)", "اختر الشهر الميلادي للرسيفر"),
                useJalali = false,
                includeYear = false,
                initGy = curGy,
                initGm = targetMonth,
                initGd = targetDay
            ) { _, gm, gd ->
                targetMonth = gm
                targetDay = gd
                val lbl = stbDateLabel()
                txt.text = lbl
                row.contentDescription = I18n.tr(
                    "تاریخ ضبط رسیور: $lbl. برای تغییر ضربه بزنید.",
                    "STB recording date: $lbl. Tap to change.",
                    "تاريخ تسجيل الرسيفر: $lbl. انقر للتغيير."
                )
                AccessibilityHelper.announce(row, lbl)
                row.requestFocus()
            }
        }

        val p1 = addRow(I18n.t("۲. ساعت شروع ضبط"), "%02d:00".format(startH)) { txt, row ->
            showAccessibleHourPicker(I18n.t("ساعت شروع ضبط رسیور"), startH) { h ->
                startH = h
                if (existingTimer == null) endH = (startH + 1) % 24
                txt.text = "%02d:00".format(startH)
                row.contentDescription = I18n.t("۲. ساعت شروع ضبط: %02d. برای تغییر ضربه بزنید.").format(startH)
                txtEndH.text = "%02d:00".format(endH)
                rowEndH.contentDescription = I18n.t("۴. ساعت پایان ضبط: %02d. برای تغییر ضربه بزنید.").format(endH)
                AccessibilityHelper.announce(row, I18n.f("ساعت شروع ضبط: {0} تنظیم شد", startH))
                row.requestFocus()
            }
        }
        txtStartH = p1.first; rowStartH = p1.second

        val p2 = addRow(I18n.t("۳. دقیقه شروع ضبط"), I18n.t("%02d دقیقه").format(startM)) { txt, row ->
            showAccessibleMinutePicker(I18n.t("دقیقه شروع ضبط رسیور"), startM) { m ->
                startM = m
                if (existingTimer == null) endM = startM
                txt.text = I18n.t("%02d دقیقه").format(startM)
                row.contentDescription = I18n.t("۳. دقیقه شروع ضبط: %02d. برای تغییر ضربه بزنید.").format(startM)
                txtEndM.text = I18n.t("%02d دقیقه").format(endM)
                rowEndM.contentDescription = I18n.t("۵. دقیقه پایان ضبط: %02d. برای تغییر ضربه بزنید.").format(endM)
                AccessibilityHelper.announce(row, I18n.f("دقیقه شروع ضبط: {0} تنظیم شد", startM))
                row.requestFocus()
            }
        }
        txtStartM = p2.first; rowStartM = p2.second

        val p3 = addRow(I18n.t("۴. ساعت پایان ضبط"), "%02d:00".format(endH)) { txt, row ->
            showAccessibleHourPicker(I18n.t("ساعت پایان ضبط رسیور"), endH) { h ->
                endH = h
                txt.text = "%02d:00".format(endH)
                row.contentDescription = I18n.t("۴. ساعت پایان ضبط: %02d. برای تغییر ضربه بزنید.").format(endH)
                AccessibilityHelper.announce(row, I18n.f("ساعت پایان ضبط: {0} تنظیم شد", endH))
                row.requestFocus()
            }
        }
        txtEndH = p3.first; rowEndH = p3.second

        val p4 = addRow(I18n.t("۵. دقیقه پایان ضبط"), I18n.t("%02d دقیقه").format(endM)) { txt, row ->
            showAccessibleMinutePicker(I18n.t("دقیقه پایان ضبط رسیور"), endM) { m ->
                endM = m
                txt.text = I18n.t("%02d دقیقه").format(endM)
                row.contentDescription = I18n.t("۵. دقیقه پایان ضبط: %02d. برای تغییر ضربه بزنید.").format(endM)
                AccessibilityHelper.announce(row, I18n.f("دقیقه پایان ضبط: {0} تنظیم شد", endM))
                row.requestFocus()
            }
        }
        txtEndM = p4.first; rowEndM = p4.second

        val p5 = addRow(I18n.t("۶. تکرار زمان‌بندی"), repeatTitles[repeatMode]) { txt, row ->
            MaterialAlertDialogBuilder(context)
                .setTitle(I18n.t("انتخاب نحوه تکرار زمان‌بندی"))
                .setItems(repeatTitles) { _, rIdx ->
                    repeatMode = rIdx
                    txt.text = repeatTitles[repeatMode]
                    row.contentDescription = I18n.f("۶. تکرار زمان‌بندی: {0}. برای تغییر ضربه بزنید.", repeatTitles[repeatMode])
                    AccessibilityHelper.announce(row, I18n.f("تکرار: {0} تنظیم شد", repeatTitles[repeatMode]))
                    row.requestFocus()
                }
                .show()
        }
        txtRepeat = p5.first; rowRepeat = p5.second

        val p6 = addRow(I18n.t("۷. روشن شدن خودکار رسیور از حالت آماده‌به‌کار"), if (autoWake) I18n.t("فعال") else I18n.t("غیرفعال")) { txt, row ->
            autoWake = !autoWake
            val st = if (autoWake) I18n.t("فعال") else I18n.t("غیرفعال")
            txt.text = st
            row.contentDescription = I18n.f("۷. روشن شدن خودکار رسیور از حالت آماده‌به‌کار: {0}. برای تغییر وضعیت ضربه بزنید.", st)
            AccessibilityHelper.announce(row, I18n.f("روشن شدن خودکار رسیور: {0} شد", st))
            row.requestFocus()
        }
        txtWake = p6.first; rowWake = p6.second

        val p7 = addRow(I18n.t("۸. خاموش شدن خودکار رسیور پس از اتمام ضبط"), if (autoPowerOff) I18n.t("فعال") else I18n.t("غیرفعال")) { txt, row ->
            autoPowerOff = !autoPowerOff
            val st = if (autoPowerOff) I18n.t("فعال") else I18n.t("غیرفعال")
            txt.text = st
            row.contentDescription = I18n.f("۸. خاموش شدن خودکار رسیور پس از اتمام ضبط: {0}. برای تغییر وضعیت ضربه بزنید.", st)
            AccessibilityHelper.announce(row, I18n.f("خاموش شدن خودکار رسیور: {0} شد", st))
            row.requestFocus()
        }
        txtPowerOff = p7.first; rowPowerOff = p7.second

        val p8 = addRow(I18n.t("۹. حذف خودکار زمان‌بندی از رسیور پس از اتمام"), if (autoDelete) I18n.t("فعال") else I18n.t("غیرفعال")) { txt, row ->
            autoDelete = !autoDelete
            val st = if (autoDelete) I18n.t("فعال") else I18n.t("غیرفعال")
            txt.text = st
            row.contentDescription = I18n.f("۹. حذف خودکار زمان‌بندی از رسیور پس از اتمام: {0}. برای تغییر وضعیت ضربه بزنید.", st)
            AccessibilityHelper.announce(row, I18n.f("حذف خودکار زمان‌بندی: {0} شد", st))
            row.requestFocus()
        }
        txtDelete = p8.first; rowDelete = p8.second

        val dialogTitle = if (existingTimer != null) I18n.t("ویرایش زمان‌بندی ضبط روی فلش رسیور") else I18n.t("افزودن زمان‌بندی ضبط روی فلش رسیور")
        val btnConfirmText = if (existingTimer != null) I18n.t("ذخیره تغییرات") else I18n.t("ثبت زمان‌بندی در رسیور")

        MaterialAlertDialogBuilder(context)
            .setTitle(dialogTitle)
            .setView(scrollView)
            .setPositiveButton(btnConfirmText) { _, _ ->
                var dur = (endH * 60 + endM) - (startH * 60 + startM)
                if (dur <= 0) dur += 24 * 60

                if (existingTimer != null) {
                    val updated = existingTimer.copy(
                        channelName = targetChannel.serviceName,
                        channelId = targetChannel.serviceId,
                        isRadio = targetChannel.isRadio,
                        startHour = startH,
                        startMinute = startM,
                        durationMinutes = dur,
                        endHour = endH,
                        endMinute = endM,
                        repeatMode = repeatMode,
                        autoWake = autoWake,
                        autoPowerOff = autoPowerOff,
                        autoDelete = autoDelete,
                        isRecordingActive = false,
                        isFinished = false,
                        targetMonth = targetMonth,
                        targetDay = targetDay
                    )
                    val idx = stbTimers.indexOfFirst { it.id == existingTimer.id }
                    if (idx != -1) {
                        stbTimers[idx] = updated
                    } else {
                        stbTimers.add(updated)
                    }
                    saveStbTimers()
                    renderStbTimers()
                    val msg = I18n.f("تغییرات زمان‌بندی ضبط {0} روی فلش ذخیره شد", targetChannel.serviceName)
                    Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                    AccessibilityHelper.announce(containerStbTimers, msg)
                } else {
                    val newTimer = StbScheduledTimer(
                        id = System.currentTimeMillis().toString(),
                        channelName = targetChannel.serviceName,
                        channelId = targetChannel.serviceId,
                        isRadio = targetChannel.isRadio,
                        startHour = startH,
                        startMinute = startM,
                        durationMinutes = dur,
                        endHour = endH,
                        endMinute = endM,
                        repeatMode = repeatMode,
                        autoWake = autoWake,
                        autoPowerOff = autoPowerOff,
                        autoDelete = autoDelete,
                        targetMonth = targetMonth,
                        targetDay = targetDay
                    )
                    stbTimers.add(newTimer)
                    saveStbTimers()
                    renderStbTimers()

                    confirmAndSendStbTimer(targetChannel, targetMonth, targetDay, startH, startM, endH, endM, repeatMode, autoWake, autoPowerOff, autoDelete)

                    val msg = I18n.f("زمان‌بندی ضبط {0} روی فلش رسیور از %02d:%02d تا %02d:%02d ثبت شد", targetChannel.serviceName).format(startH, startM, endH, endM)
                    Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                    AccessibilityHelper.announce(containerStbTimers, msg)
                }
            }
            .setNegativeButton(I18n.t("انصراف"), null)
            .show()
    }

    private fun showChannelPicker(title: String, currentChannel: Channel, onChannelSelected: (Channel) -> Unit) {
        val allChannels = repository.channels.value
        if (allChannels.isEmpty()) {
            Toast.makeText(requireContext(), I18n.t("ابتدا باید به رسیور متصل شوید تا کانال‌ها دریافت شوند"), Toast.LENGTH_SHORT).show()
            return
        }

        val dialogView = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_channel_picker, null)
        com.gmscreen.accessible.util.ThemeHelper.applyToViewTree(dialogView)
        val txtTitle = dialogView.findViewById<TextView>(R.id.txtPickerTitle)
        val edtSearch = dialogView.findViewById<EditText>(R.id.edtPickerSearch)
        val btnClear = dialogView.findViewById<ImageButton>(R.id.btnPickerClearSearch)
        val recyclerView = dialogView.findViewById<RecyclerView>(R.id.recyclerPickerChannels)
        val txtNoChannels = dialogView.findViewById<TextView>(R.id.txtPickerNoChannels)
        val btnCancel = dialogView.findViewById<MaterialButton>(R.id.btnPickerCancel)

        txtTitle.text = title

        val dialog = MaterialAlertDialogBuilder(requireContext())
            .setView(dialogView)
            .create()

        val playingChannel = repository.currentChannel.value
        val jumpTargetChannel = playingChannel ?: currentChannel
        val filteredChannels = mutableListOf<Channel>()
        filteredChannels.addAll(allChannels)

        lateinit var adapter: RecyclerView.Adapter<RecyclerView.ViewHolder>
        adapter = object : RecyclerView.Adapter<RecyclerView.ViewHolder>() {
            override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
                val v = LayoutInflater.from(parent.context).inflate(R.layout.item_picker_channel, parent, false)
                com.gmscreen.accessible.util.ThemeHelper.applyToViewTree(v)
                return object : RecyclerView.ViewHolder(v) {}
            }

            override fun getItemCount(): Int = filteredChannels.size

            override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
                val ch = filteredChannels[position]
                val txtNum = holder.itemView.findViewById<TextView>(R.id.txtPickerChannelNumber)
                val txtName = holder.itemView.findViewById<TextView>(R.id.txtPickerChannelName)
                val txtType = holder.itemView.findViewById<TextView>(R.id.txtPickerChannelType)
                val badgeSelected = holder.itemView.findViewById<TextView>(R.id.badgePickerSelected)

                val numStr = if (ch.realChannelNum > 0) ch.realChannelNum.toString() else (allChannels.indexOf(ch) + 1).toString()
                txtNum.text = numStr
                txtName.text = ch.serviceName
                txtType.text = if (ch.isRadio) I18n.t("رادیو") else I18n.t("تلویزیون")

                val isPlayingNow = playingChannel != null && ch.serviceId == playingChannel.serviceId
                val isSelected = (ch.serviceId == currentChannel.serviceId)
                val isHighlighted = isPlayingNow || isSelected
                badgeSelected.visibility = if (isHighlighted) View.VISIBLE else View.GONE
                if (isPlayingNow) {
                    badgeSelected.text = I18n.t("کانال جاری")
                } else if (isSelected) {
                    badgeSelected.text = I18n.t("انتخاب‌شده")
                }
                if (isHighlighted) {
                    holder.itemView.setBackgroundResource(R.drawable.card_channel_playing_bg)
                } else {
                    holder.itemView.setBackgroundResource(R.drawable.card_channel_bg)
                }

                val typeLabel = if (ch.isRadio) I18n.t("رادیو") else I18n.t("کانال")
                val selLabel = when {
                    isPlayingNow -> I18n.t("، کانال جاری")
                    isSelected -> I18n.t("، در حال حاضر انتخاب شده")
                    else -> ""
                }
                holder.itemView.contentDescription = I18n.f("{0} {1}: {2}{3}. برای انتخاب ضربه بزنید.", typeLabel, numStr, ch.serviceName, selLabel)

                holder.itemView.setOnClickListener {
                    val imm = requireContext().getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
                    imm?.hideSoftInputFromWindow(edtSearch.windowToken, 0)
                    dialog.dismiss()
                    onChannelSelected(ch)
                }
            }
        }

        val layoutManager = LinearLayoutManager(requireContext())
        recyclerView.layoutManager = layoutManager
        recyclerView.adapter = adapter

        fun filter(query: String) {
            val q = query.trim().lowercase(Locale.ROOT)
                .replace(I18n.t("ي"), I18n.t("ی"))
                .replace(I18n.t("ك"), I18n.t("ک"))
            filteredChannels.clear()
            if (q.isEmpty()) {
                filteredChannels.addAll(allChannels)
            } else {
                for (ch in allChannels) {
                    val nameNorm = ch.serviceName.lowercase(Locale.ROOT)
                        .replace(I18n.t("ي"), I18n.t("ی"))
                        .replace(I18n.t("ك"), I18n.t("ک"))
                    val num = if (ch.realChannelNum > 0) ch.realChannelNum.toString() else (allChannels.indexOf(ch) + 1).toString()
                    if (nameNorm.contains(q) || num.contains(q)) {
                        filteredChannels.add(ch)
                    }
                }
            }
            adapter.notifyDataSetChanged()
            if (filteredChannels.isEmpty()) {
                txtNoChannels.visibility = View.VISIBLE
                recyclerView.visibility = View.GONE
            } else {
                txtNoChannels.visibility = View.GONE
                recyclerView.visibility = View.VISIBLE
            }
            if (q.isNotEmpty()) {
                AccessibilityHelper.announce(recyclerView, I18n.f("{0} شبکه یافت شد", filteredChannels.size))
            }
        }

        edtSearch.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                val text = s?.toString() ?: ""
                btnClear.visibility = if (text.isNotEmpty()) View.VISIBLE else View.GONE
                filter(text)
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        btnClear.setOnClickListener {
            edtSearch.text?.clear()
            val imm = requireContext().getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
            imm?.hideSoftInputFromWindow(edtSearch.windowToken, 0)
            edtSearch.clearFocus()
            AccessibilityHelper.announce(dialogView, I18n.t("متن جست‌وجو پاک شد و صفحه کلید بسته شد"))
        }

        btnCancel.setOnClickListener {
            val imm = requireContext().getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
            imm?.hideSoftInputFromWindow(edtSearch.windowToken, 0)
            dialog.dismiss()
        }

        dialog.setOnShowListener {
            val targetIdx = filteredChannels.indexOfFirst { it.serviceId == jumpTargetChannel.serviceId }
                .let { if (it >= 0) it else filteredChannels.indexOfFirst { ch -> ch.serviceId == currentChannel.serviceId } }
            if (targetIdx >= 0) {
                layoutManager.scrollToPositionWithOffset(targetIdx, 0)
                val targetCh = filteredChannels[targetIdx]
                val announceMsg = I18n.f("کانال جاری: {0}", targetCh.serviceName)
                recyclerView.post {
                    recyclerView.findViewHolderForAdapterPosition(targetIdx)?.itemView?.let { row ->
                        row.requestFocus()
                        row.sendAccessibilityEvent(android.view.accessibility.AccessibilityEvent.TYPE_VIEW_FOCUSED)
                    }
                    AccessibilityHelper.announce(recyclerView, announceMsg)
                }
            }
        }

        dialog.show()
    }

    private fun confirmAndSendStbTimer(
        channel: Channel,
        mon: Int,
        day: Int,
        sh: Int,
        sm: Int,
        eh: Int,
        em: Int,
        repeatMode: Int,
        autoWake: Boolean,
        autoPowerOff: Boolean,
        autoDelete: Boolean
    ) {
        val timerPayload = mapOf(
            "TimerIndex" to "0",
            "TimerProgramId" to channel.serviceId,
            "TimerProgramName" to channel.serviceName,
            "TimerMonth" to mon.toString(),
            "TimerDay" to day.toString(),
            "TimerStartHour" to sh.toString(),
            "TimerStartMin" to sm.toString(),
            "TimerEndHour" to eh.toString(),
            "TimerEndMin" to em.toString(),
            "TimerRepeat" to repeatMode.toString(),
            "TimerStatus" to "2", // 2 = Record mode on ALi PVR STB!
            "TimerEventID" to "0",
            "auto_wake" to if (autoWake) "1" else "0",
            "auto_poweroff" to if (autoPowerOff) "1" else "0",
            "auto_delete" to if (autoDelete) "1" else "0"
        )

        viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
            try {
                repository.addStbTimer(timerPayload)
            } catch (_: Exception) {}
        }
    }

    private fun showTimerOptionsDialog(
        title: String,
        timerSummary: String,
        onEdit: () -> Unit,
        onDelete: () -> Unit
    ) {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(title)
            .setMessage(I18n.f("مشخصات زمان‌بندی:\n{0}\n\nعملیات مورد نظر خود را انتخاب کنید:", timerSummary))
            .setPositiveButton(I18n.t("ویرایش زمان‌بندی")) { _, _ ->
                onEdit()
            }
            .setNegativeButton(I18n.t("حذف زمان‌بندی")) { _, _ ->
                onDelete()
            }
            .setNeutralButton(I18n.t("انصراف"), null)
            .show()
    }

    private fun renderStbTimers() {
        if (!isAdded) return
        containerStbTimers.removeAllViews()
        if (stbTimers.isEmpty()) {
            txtNoStbTimers.visibility = View.VISIBLE
        } else {
            txtNoStbTimers.visibility = View.GONE
            for ((index, t) in stbTimers.withIndex()) {
                val dateSuffix = if (t.targetMonth in 1..12 && t.targetDay in 1..31) {
                    " [${"%02d-%02d".format(t.targetMonth, t.targetDay)}]"
                } else ""
                val timerText = I18n.f("تایمر {0}: {1} از %02d:%02d تا %02d:%02d روی فلش", index + 1, t.channelName).format(
                    t.startHour, t.startMinute, t.endHour, t.endMinute
                ) + dateSuffix

                fun confirmDelete() {
                    MaterialAlertDialogBuilder(requireContext())
                        .setTitle(I18n.t("حذف زمان‌بندی رسیور"))
                        .setMessage(I18n.f("آیا می‌خواهید {0} را حذف کنید؟", timerText))
                        .setPositiveButton(I18n.t("بله، حذف کن")) { _, _ ->
                            stbTimers.remove(t)
                            saveStbTimers()
                            renderStbTimers()
                            AccessibilityHelper.announce(containerStbTimers, I18n.t("زمان‌بندی رسیور حذف شد"))
                            viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
                                try {
                                    val dummyPayload = mapOf(
                                        "TimerProgramId" to t.channelId,
                                        "TimerStartHour" to t.startHour.toString(),
                                        "TimerStartMin" to t.startMinute.toString()
                                    )
                                    repository.deleteStbTimer(dummyPayload)
                                } catch (_: Exception) {}
                            }
                        }
                        .setNegativeButton(I18n.t("انصراف"), null)
                        .show()
                }

                val btn = MaterialButton(requireContext()).apply {
                    text = timerText
                    contentDescription = I18n.f("{0}. برای ویرایش یا حذف کلیک کنید.", timerText)
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        resources.getDimensionPixelSize(android.R.dimen.app_icon_size) + 16
                    ).apply { setMargins(0, 4, 0, 6) }
                    setBackgroundColor(resources.getColor(R.color.card_bg, null))
                    setTextColor(resources.getColor(R.color.accent_green, null))
                    textSize = 13f
                    setOnClickListener {
                        showTimerOptionsDialog(
                            title = I18n.t("مدیریت زمان‌بندی رسیور"),
                            timerSummary = timerText,
                            onEdit = { showAddOrEditStbTimerDialog(t) },
                            onDelete = { confirmDelete() }
                        )
                    }
                    setOnLongClickListener {
                        confirmDelete()
                        true
                    }
                }
                containerStbTimers.addView(btn)
            }
        }
    }

    private fun saveStbTimers() {
        val ctx = context ?: GMScreenApplication.instance.applicationContext
        saveStbTimersWithCtx(ctx)
    }

    private fun loadStbTimers() {
        val ctx = context ?: return
        val file = File(StorageManager.getRecordingsDir(ctx), "stb_scheduled_timers.json")
        if (file.exists()) {
            try {
                val json = file.readText(Charsets.UTF_8)
                val type = object : TypeToken<List<StbScheduledTimer>>() {}.type
                val loaded: List<StbScheduledTimer> = Gson().fromJson(json, type)
                val existingActive = stbTimers.filter { it.isRecordingActive }.associateBy { it.id }
                stbTimers.clear()
                for (item in loaded) {
                    val live = existingActive[item.id]
                    if (live != null) {
                        item.isRecordingActive = live.isRecordingActive
                        item.activeEndMs = live.activeEndMs
                    }
                    stbTimers.add(item)
                }
            } catch (_: Exception) {}
        }
        renderStbTimers()
    }

    private fun startStbTimerWatcher() {
        activeFragmentRef = java.lang.ref.WeakReference(this)
        if (isStbWatcherRunning) return
        isStbWatcherRunning = true

        watcherScope.launch {
            val appCtx = GMScreenApplication.instance.applicationContext
            while (true) {
                try {
                    val cal = Calendar.getInstance()
                    val nowMs = cal.timeInMillis
                    val curH = cal.get(Calendar.HOUR_OF_DAY)
                    val curM = cal.get(Calendar.MINUTE)
                    val curMonth = cal.get(Calendar.MONTH) + 1
                    val curDom = cal.get(Calendar.DAY_OF_MONTH)
                    val curDay = cal.get(Calendar.DAY_OF_YEAR)
                    val todayStr = "$curDay-${cal.get(Calendar.YEAR)}"

                    val toDelete = mutableListOf<StbScheduledTimer>()

                    for (t in stbTimers.toList()) {
                        // Check Pre-Wake (18s before startHour:startMinute:00 so recording starts at exact :00):
                        val dateOk = (t.repeatMode != 0) || (t.targetMonth !in 1..12) || (t.targetMonth == curMonth && t.targetDay == curDom)
                        val canStartToday = dateOk && ((t.repeatMode != 0) || (t.lastTriggeredDate != todayStr))
                        val startWallMs = computeStartWallMs(t.startHour, t.startMinute)
                        if (!t.isRecordingActive && canStartToday && t.autoWake && t.preWakeDate != todayStr &&
                            nowMs in (startWallMs - 18_000L) until startWallMs && repository.isConnected.value
                        ) {
                            t.preWakeDate = todayStr
                            updateRecWakeLock(appCtx)
                            repository.isRecordingOrTimerBusy = true
                            try {
                                if (!repository.isStbPowerOn()) {
                                    repository.togglePowerWithState()
                                    kotlinx.coroutines.delay(6000)
                                }
                                val ch = repository.channels.value.find { it.serviceId == t.channelId }
                                if (ch != null && repository.currentChannel.value?.serviceId != ch.serviceId) {
                                    repository.switchChannel(ch)
                                    kotlinx.coroutines.delay(2500)
                                }
                            } catch (_: Exception) {
                            } finally {
                                repository.isRecordingOrTimerBusy = false
                            }
                        }

                        // Check Start:
                        if (!t.isRecordingActive && t.startHour == curH && t.startMinute == curM && canStartToday) {
                            t.isRecordingActive = true
                            t.isFinished = false
                            t.lastTriggeredDate = todayStr
                            t.activeEndMs = computeExactEndWallMs(t.startHour, t.startMinute, t.endHour, t.endMinute)
                            saveStbTimersWithCtx(appCtx)
                            updateRecWakeLock(appCtx)

                            repository.isRecordingOrTimerBusy = true
                            try {
                                // 1. Auto wake ONLY if STB is actually in standby, then allow USB/tuner time to boot
                                if (t.autoWake && repository.isConnected.value) {
                                    try {
                                        if (!repository.isStbPowerOn()) {
                                            repository.togglePowerWithState()
                                            kotlinx.coroutines.delay(6000)
                                        }
                                    } catch (_: Exception) {}
                                }

                                // 2. Switch to channel if needed
                                val ch = repository.channels.value.find { it.serviceId == t.channelId }
                                if (ch != null && repository.currentChannel.value?.serviceId != ch.serviceId) {
                                    repository.switchChannel(ch)
                                    kotlinx.coroutines.delay(2500)
                                }

                                // 3. Send RcuKey.RECORD to start PVR recording on STB USB
                                repository.sendRcuKey(RcuKey.RECORD)

                                withContext(Dispatchers.Main) {
                                    val startMsg = I18n.f("ضبط زمان‌بندی‌شده شبکه {0} بر روی حافظه فلش رسیور آغاز شد.", t.channelName)
                                    if (!GMScreenApplication.instance.isAppInForeground) {
                                        TtsHelper.speak(startMsg)
                                    }
                                    com.gmscreen.accessible.service.GMScreenBackgroundService.notifyStbRecordingState(true, t.channelName)
                                    val frag = activeFragmentRef?.get()
                                    if (frag != null && frag.isAdded) {
                                        frag.isStbRecording = true
                                        frag.updateStbRecordButtonUi()
                                        Toast.makeText(frag.requireContext(), startMsg, Toast.LENGTH_LONG).show()
                                        AccessibilityHelper.announce(frag.txtStbRecordStatus, startMsg)
                                    }
                                }
                            } catch (e: Exception) {
                                Log.e("RecordFragment", "Error starting scheduled STB recording", e)
                            } finally {
                                repository.isRecordingOrTimerBusy = false
                            }
                        }

                        // Check End (exact wall-clock check so Doze never misses endMinute):
                        val fallbackEndMs = if (t.activeEndMs > 0L) t.activeEndMs else computeExactEndWallMs(t.startHour, t.startMinute, t.endHour, t.endMinute)
                        val shouldStopByClock = if (t.activeEndMs > 0L) {
                            nowMs >= fallbackEndMs
                        } else {
                            (curH == t.endHour && curM == t.endMinute)
                        }
                        if (t.isRecordingActive && !t.isFinished && shouldStopByClock) {
                            t.isFinished = true
                            t.isRecordingActive = false
                            t.activeEndMs = 0L
                            saveStbTimersWithCtx(appCtx)
                            updateRecWakeLock(appCtx)

                            repository.isRecordingOrTimerBusy = true
                            try {
                                // 1. Send STOP -> 800ms -> OK -> 500ms -> EXIT
                                repository.sendRcuKey(RcuKey.STOP)
                                kotlinx.coroutines.delay(800)
                                repository.sendRcuKey(RcuKey.OK)
                                kotlinx.coroutines.delay(500)
                                repository.sendRcuKey(RcuKey.EXIT)

                                withContext(Dispatchers.Main) {
                                    val endMsg = I18n.f("ضبط زمان‌بندی‌شده شبکه {0} بر روی حافظه فلش به پایان رسید.", t.channelName)
                                    if (!GMScreenApplication.instance.isAppInForeground) {
                                        TtsHelper.speak(endMsg)
                                    }
                                    com.gmscreen.accessible.service.GMScreenBackgroundService.notifyStbRecordingState(false, "")
                                    val frag = activeFragmentRef?.get()
                                    if (frag != null && frag.isAdded) {
                                        frag.isStbRecording = false
                                        frag.stbRecSeconds = 0
                                        frag.updateStbRecordButtonUi()
                                        Toast.makeText(frag.requireContext(), endMsg, Toast.LENGTH_LONG).show()
                                        AccessibilityHelper.announce(frag.txtStbRecordStatus, endMsg)
                                    }
                                }

                                // 2. Auto poweroff STB ONLY if currently ON (wait 4s for USB file close so isStbPowerOn responds cleanly)
                                if (t.autoPowerOff && repository.isConnected.value) {
                                    kotlinx.coroutines.delay(4000)
                                    var isOnNow = repository.isStbPowerOn()
                                    if (!isOnNow) {
                                        kotlinx.coroutines.delay(1500)
                                        isOnNow = repository.isStbPowerOn()
                                    }
                                    if (isOnNow) {
                                        repository.togglePowerWithState()
                                        withContext(Dispatchers.Main) {
                                            val pMsg = I18n.t("رسیور پس از اتمام ضبط به حالت آماده‌به‌کار خاموش شد.")
                                            if (!GMScreenApplication.instance.isAppInForeground) {
                                                TtsHelper.speak(pMsg)
                                            }
                                            val frag = activeFragmentRef?.get()
                                            if (frag != null && frag.isAdded) {
                                                AccessibilityHelper.announce(frag.txtStbRecordStatus, pMsg)
                                            }
                                        }
                                    }
                                }
                            } catch (e: Exception) {
                                Log.e("RecordFragment", "Error stopping scheduled STB recording", e)
                            } finally {
                                repository.isRecordingOrTimerBusy = false
                            }

                            // 3. Auto delete if enabled
                            if (t.autoDelete && t.repeatMode == 0) {
                                toDelete.add(t)
                            }
                        }
                    }

                    if (toDelete.isNotEmpty()) {
                        stbTimers.removeAll(toDelete.toSet())
                        saveStbTimersWithCtx(appCtx)
                        withContext(Dispatchers.Main) {
                            activeFragmentRef?.get()?.let { if (it.isAdded) it.renderStbTimers() }
                        }
                    }
                } catch (_: Exception) {}

                val anyActive = stbTimers.any { it.isRecordingActive }
                kotlinx.coroutines.delay(if (anyActive) 1500L else 2500L)
            }
        }
    }

    private fun showAddOrEditPhoneTimerDialog(existingTimer: PhoneScheduledTimer? = null) {
        val channels = repository.channels.value
        if (channels.isEmpty()) {
            Toast.makeText(requireContext(), I18n.t("ابتدا باید به رسیور متصل شوید تا کانال‌ها دریافت شوند"), Toast.LENGTH_SHORT).show()
            return
        }

        val cal = Calendar.getInstance()
        var targetChannel = if (existingTimer != null) {
            channels.find { it.serviceId == existingTimer.channelId }
                ?: Channel(
                    serviceId = existingTimer.channelId,
                    serviceName = existingTimer.channelName,
                    isRadio = existingTimer.isAudioOnly
                )
        } else {
            repository.currentChannel.value ?: channels.first()
        }

        val useJalaliDate = appConfig.recNamingPattern != "gregorian"
        var targetYear = existingTimer?.targetYear?.takeIf { it > 2000 } ?: cal.get(Calendar.YEAR)
        var targetMonth = existingTimer?.targetMonth?.takeIf { it in 1..12 } ?: (cal.get(Calendar.MONTH) + 1)
        var targetDay = existingTimer?.targetDay?.takeIf { it in 1..31 } ?: cal.get(Calendar.DAY_OF_MONTH)
        var startH = existingTimer?.startHour ?: ((cal.get(Calendar.HOUR_OF_DAY) + 1) % 24)
        var startM = existingTimer?.startMinute ?: 0
        var endH = existingTimer?.endHour ?: ((startH + 1) % 24)
        var endM = existingTimer?.endMinute ?: 0
        var isAudioOnly = existingTimer?.isAudioOnly ?: targetChannel.isRadio
        var repeatMode = existingTimer?.repeatMode ?: 0
        var autoWake = existingTimer?.autoWake ?: false
        var autoPowerOff = existingTimer?.autoPowerOff ?: false
        var autoDelete = existingTimer?.autoDelete ?: false

        val repeatTitles = arrayOf(I18n.t("یک‌بار (پیش‌فرض)"), I18n.t("روزانه (هر روز)"), I18n.t("هفتگی (همین روز هر هفته)"))

        val context = requireContext()
        val scrollView = ScrollView(context).apply {
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        val container = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 20, 32, 20)
        }
        scrollView.addView(container)

        fun addRow(title: String, initialVal: String, onClick: (TextView, View) -> Unit): Pair<TextView, View> {
            val row = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                isFocusable = true
                isClickable = true
                setBackgroundResource(R.drawable.card_channel_bg)
                setPadding(28, 20, 28, 20)
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                    setMargins(0, 6, 0, 8)
                }
            }
            val txtTitle = TextView(context).apply {
                text = title
                textSize = 14f
                setTypeface(null, Typeface.BOLD)
                setTextColor(resources.getColor(R.color.accent_green, null))
            }
            val txtVal = TextView(context).apply {
                text = initialVal
                textSize = 13f
                setTextColor(resources.getColor(R.color.text_primary, null))
                setPadding(0, 4, 0, 0)
            }
            row.addView(txtTitle)
            row.addView(txtVal)
            row.contentDescription = I18n.f("{0}: {1}. برای تغییر ضربه بزنید.", title, initialVal)
            row.setOnClickListener { onClick(txtVal, row) }
            container.addView(row)
            return Pair(txtVal, row)
        }

        lateinit var txtCh: TextView; lateinit var rowCh: View
        lateinit var txtStartH: TextView; lateinit var rowStartH: View
        lateinit var txtStartM: TextView; lateinit var rowStartM: View
        lateinit var txtEndH: TextView; lateinit var rowEndH: View
        lateinit var txtEndM: TextView; lateinit var rowEndM: View
        lateinit var txtFormat: TextView; lateinit var rowFormat: View
        lateinit var txtRepeat: TextView; lateinit var rowRepeat: View
        lateinit var txtWake: TextView; lateinit var rowWake: View
        lateinit var txtPowerOff: TextView; lateinit var rowPowerOff: View
        lateinit var txtDelete: TextView; lateinit var rowDelete: View

        val p0 = addRow(I18n.t("۱. شبکه انتخابی"), targetChannel.serviceName) { txt, row ->
            showChannelPicker(I18n.t("انتخاب شبکه برای ضبط گوشی"), targetChannel) { chosen ->
                targetChannel = chosen
                if (targetChannel.isRadio) isAudioOnly = true
                txt.text = targetChannel.serviceName
                row.contentDescription = I18n.f("۱. شبکه انتخابی: {0}. برای تغییر ضربه بزنید.", targetChannel.serviceName)
                val fmtStr = if (isAudioOnly) I18n.f("صوتی ({0})", appConfig.audioRecFormat.uppercase()) else I18n.f("تصویری ({0})", appConfig.videoRecFormat.uppercase())
                txtFormat.text = fmtStr
                rowFormat.contentDescription = I18n.f("۶. نوع و فرمت فایل ضبط: {0}. برای تغییر ضربه بزنید.", fmtStr)
                AccessibilityHelper.announce(row, I18n.f("شبکه {0} انتخاب شد", targetChannel.serviceName))
                row.requestFocus()
            }
        }
        txtCh = p0.first; rowCh = p0.second

        val phoneDateLabel: () -> String = {
            com.gmscreen.accessible.util.JalaliCalendar.formatDateLabel(targetYear, targetMonth, targetDay, useJalaliDate)
        }
        addRow(
            I18n.tr("تاریخ ضبط در گوشی", "Phone Recording Date", "تاريخ التسجيل على الهاتف"),
            phoneDateLabel()
        ) { txt, row ->
            showAccessibleDatePicker(
                title = if (useJalaliDate) I18n.tr("انتخاب ماه شمسی", "Select Jalali Month", "اختر الشهر الهجري الشمسي")
                else I18n.tr("انتخاب ماه میلادی", "Select Month (Gregorian)", "اختر الشهر الميلادي"),
                useJalali = useJalaliDate,
                includeYear = true,
                initGy = targetYear,
                initGm = targetMonth,
                initGd = targetDay
            ) { gy, gm, gd ->
                targetYear = gy
                targetMonth = gm
                targetDay = gd
                val lbl = phoneDateLabel()
                txt.text = lbl
                row.contentDescription = I18n.tr(
                    "تاریخ ضبط گوشی: $lbl. برای تغییر ضربه بزنید.",
                    "Phone recording date: $lbl. Tap to change.",
                    "تاريخ تسجيل الهاتف: $lbl. انقر للتغيير."
                )
                AccessibilityHelper.announce(row, lbl)
                row.requestFocus()
            }
        }

        val p1 = addRow(I18n.t("۲. ساعت شروع ضبط گوشی"), "%02d:00".format(startH)) { txt, row ->
            showAccessibleHourPicker(I18n.t("ساعت شروع ضبط گوشی"), startH) { h ->
                startH = h
                if (existingTimer == null) endH = (startH + 1) % 24
                txt.text = "%02d:00".format(startH)
                row.contentDescription = I18n.t("۲. ساعت شروع ضبط گوشی: %02d. برای تغییر ضربه بزنید.").format(startH)
                txtEndH.text = "%02d:00".format(endH)
                rowEndH.contentDescription = I18n.t("۴. ساعت پایان ضبط گوشی: %02d. برای تغییر ضربه بزنید.").format(endH)
                AccessibilityHelper.announce(row, I18n.f("ساعت شروع ضبط گوشی: {0} تنظیم شد", startH))
                row.requestFocus()
            }
        }
        txtStartH = p1.first; rowStartH = p1.second

        val p2 = addRow(I18n.t("۳. دقیقه شروع ضبط گوشی"), I18n.t("%02d دقیقه").format(startM)) { txt, row ->
            showAccessibleMinutePicker(I18n.t("دقیقه شروع ضبط گوشی"), startM) { m ->
                startM = m
                if (existingTimer == null) endM = startM
                txt.text = I18n.t("%02d دقیقه").format(startM)
                row.contentDescription = I18n.t("۳. دقیقه شروع ضبط گوشی: %02d. برای تغییر ضربه بزنید.").format(startM)
                txtEndM.text = I18n.t("%02d دقیقه").format(endM)
                rowEndM.contentDescription = I18n.t("۵. دقیقه پایان ضبط گوشی: %02d. برای تغییر ضربه بزنید.").format(endM)
                AccessibilityHelper.announce(row, I18n.f("دقیقه شروع ضبط گوشی: {0} تنظیم شد", startM))
                row.requestFocus()
            }
        }
        txtStartM = p2.first; rowStartM = p2.second

        val p3 = addRow(I18n.t("۴. ساعت پایان ضبط گوشی"), "%02d:00".format(endH)) { txt, row ->
            showAccessibleHourPicker(I18n.t("ساعت پایان ضبط گوشی"), endH) { h ->
                endH = h
                txt.text = "%02d:00".format(endH)
                row.contentDescription = I18n.t("۴. ساعت پایان ضبط گوشی: %02d. برای تغییر ضربه بزنید.").format(endH)
                AccessibilityHelper.announce(row, I18n.f("ساعت پایان ضبط گوشی: {0} تنظیم شد", endH))
                row.requestFocus()
            }
        }
        txtEndH = p3.first; rowEndH = p3.second

        val p4 = addRow(I18n.t("۵. دقیقه پایان ضبط گوشی"), I18n.t("%02d دقیقه").format(endM)) { txt, row ->
            showAccessibleMinutePicker(I18n.t("دقیقه پایان ضبط گوشی"), endM) { m ->
                endM = m
                txt.text = I18n.t("%02d دقیقه").format(endM)
                row.contentDescription = I18n.t("۵. دقیقه پایان ضبط گوشی: %02d. برای تغییر ضربه بزنید.").format(endM)
                AccessibilityHelper.announce(row, I18n.f("دقیقه پایان ضبط گوشی: {0} تنظیم شد", endM))
                row.requestFocus()
            }
        }
        txtEndM = p4.first; rowEndM = p4.second

        val initFmt = if (isAudioOnly) I18n.f("صوتی ({0})", appConfig.audioRecFormat.uppercase()) else I18n.f("تصویری ({0})", appConfig.videoRecFormat.uppercase())
        val p5 = addRow(I18n.t("۶. نوع و فرمت فایل ضبط"), initFmt) { txt, row ->
            isAudioOnly = !isAudioOnly
            val fStr = if (isAudioOnly) I18n.f("صوتی ({0})", appConfig.audioRecFormat.uppercase()) else I18n.f("تصویری ({0})", appConfig.videoRecFormat.uppercase())
            txt.text = fStr
            row.contentDescription = I18n.f("۶. نوع و فرمت فایل ضبط: {0}. برای تغییر ضربه بزنید.", fStr)
            AccessibilityHelper.announce(row, I18n.f("نوع فایل ضبط به {0} تغییر یافت", fStr))
            row.requestFocus()
        }
        txtFormat = p5.first; rowFormat = p5.second

        val p6 = addRow(I18n.t("۷. تکرار زمان‌بندی"), repeatTitles[repeatMode]) { txt, row ->
            MaterialAlertDialogBuilder(context)
                .setTitle(I18n.t("انتخاب نحوه تکرار زمان‌بندی گوشی"))
                .setItems(repeatTitles) { _, rIdx ->
                    repeatMode = rIdx
                    txt.text = repeatTitles[repeatMode]
                    row.contentDescription = I18n.f("۷. تکرار زمان‌بندی: {0}. برای تغییر ضربه بزنید.", repeatTitles[repeatMode])
                    AccessibilityHelper.announce(row, I18n.f("تکرار: {0} تنظیم شد", repeatTitles[repeatMode]))
                    row.requestFocus()
                }
                .show()
        }
        txtRepeat = p6.first; rowRepeat = p6.second

        val p7 = addRow(I18n.t("۸. روشن شدن خودکار رسیور از حالت آماده‌به‌کار"), if (autoWake) I18n.t("فعال") else I18n.t("غیرفعال")) { txt, row ->
            autoWake = !autoWake
            val st = if (autoWake) I18n.t("فعال") else I18n.t("غیرفعال")
            txt.text = st
            row.contentDescription = I18n.f("۸. روشن شدن خودکار رسیور از حالت آماده‌به‌کار: {0}. برای تغییر وضعیت ضربه بزنید.", st)
            AccessibilityHelper.announce(row, I18n.f("روشن شدن خودکار رسیور: {0} شد", st))
            row.requestFocus()
        }
        txtWake = p7.first; rowWake = p7.second

        val p8 = addRow(I18n.t("۹. خاموش شدن خودکار رسیور پس از اتمام ضبط"), if (autoPowerOff) I18n.t("فعال") else I18n.t("غیرفعال")) { txt, row ->
            autoPowerOff = !autoPowerOff
            val st = if (autoPowerOff) I18n.t("فعال") else I18n.t("غیرفعال")
            txt.text = st
            row.contentDescription = I18n.f("۹. خاموش شدن خودکار رسیور پس از اتمام ضبط: {0}. برای تغییر وضعیت ضربه بزنید.", st)
            AccessibilityHelper.announce(row, I18n.f("خاموش شدن خودکار رسیور: {0} شد", st))
            row.requestFocus()
        }
        txtPowerOff = p8.first; rowPowerOff = p8.second

        val p9 = addRow(I18n.t("۱۰. حذف خودکار زمان‌بندی از لیست پس از اتمام"), if (autoDelete) I18n.t("فعال") else I18n.t("غیرفعال")) { txt, row ->
            autoDelete = !autoDelete
            val st = if (autoDelete) I18n.t("فعال") else I18n.t("غیرفعال")
            txt.text = st
            row.contentDescription = I18n.f("۱۰. حذف خودکار زمان‌بندی از لیست پس از اتمام: {0}. برای تغییر وضعیت ضربه بزنید.", st)
            AccessibilityHelper.announce(row, I18n.f("حذف خودکار زمان‌بندی: {0} شد", st))
            row.requestFocus()
        }
        txtDelete = p9.first; rowDelete = p9.second

        val dialogTitle = if (existingTimer != null) I18n.t("ویرایش زمان‌بندی ضبط در گوشی") else I18n.t("افزودن زمان‌بندی ضبط در گوشی")
        val btnConfirmText = if (existingTimer != null) I18n.t("ذخیره تغییرات") else I18n.t("ثبت زمان‌بندی در گوشی")

        MaterialAlertDialogBuilder(context)
            .setTitle(dialogTitle)
            .setView(scrollView)
            .setPositiveButton(btnConfirmText) { _, _ ->
                var dur = (endH * 60 + endM) - (startH * 60 + startM)
                if (dur <= 0) dur += 24 * 60

                if (existingTimer != null) {
                    val updated = existingTimer.copy(
                        channelName = targetChannel.serviceName,
                        channelId = targetChannel.serviceId,
                        isAudioOnly = isAudioOnly,
                        startHour = startH,
                        startMinute = startM,
                        durationMinutes = dur,
                        endHour = endH,
                        endMinute = endM,
                        repeatMode = repeatMode,
                        autoWake = autoWake,
                        autoPowerOff = autoPowerOff,
                        autoDelete = autoDelete,
                        isTriggered = false,
                        targetYear = targetYear,
                        targetMonth = targetMonth,
                        targetDay = targetDay,
                        lastTriggeredDate = ""
                    )
                    val idx = phoneTimers.indexOfFirst { it.id == existingTimer.id }
                    if (idx != -1) {
                        phoneTimers[idx] = updated
                    } else {
                        phoneTimers.add(updated)
                    }
                    savePhoneTimers()
                    renderPhoneTimers()
                    val msg = I18n.f("تغییرات زمان‌بندی ضبط {0} در گوشی ذخیره شد", targetChannel.serviceName)
                    Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                    AccessibilityHelper.announce(containerPhoneTimers, msg)
                } else {
                    val newTimer = PhoneScheduledTimer(
                        id = System.currentTimeMillis().toString(),
                        channelName = targetChannel.serviceName,
                        channelId = targetChannel.serviceId,
                        isAudioOnly = isAudioOnly,
                        startHour = startH,
                        startMinute = startM,
                        durationMinutes = dur,
                        endHour = endH,
                        endMinute = endM,
                        repeatMode = repeatMode,
                        autoWake = autoWake,
                        autoPowerOff = autoPowerOff,
                        autoDelete = autoDelete,
                        targetYear = targetYear,
                        targetMonth = targetMonth,
                        targetDay = targetDay
                    )
                    phoneTimers.add(newTimer)
                    savePhoneTimers()
                    renderPhoneTimers()

                    val msg = I18n.f("زمان‌بندی ضبط {0} در گوشی از %02d:%02d تا %02d:%02d ثبت شد", targetChannel.serviceName).format(startH, startM, endH, endM)
                    Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                    AccessibilityHelper.announce(containerPhoneTimers, msg)
                }
            }
            .setNegativeButton(I18n.t("انصراف"), null)
            .show()
    }

    private fun renderPhoneTimers() {
        if (!isAdded) return
        containerPhoneTimers.removeAllViews()
        if (phoneTimers.isEmpty()) {
            txtNoPhoneTimers.visibility = View.VISIBLE
        } else {
            txtNoPhoneTimers.visibility = View.GONE
            val useJalali = appConfig.recNamingPattern != "gregorian"
            for ((index, t) in phoneTimers.withIndex()) {
                val formatStr = if (t.isAudioOnly) I18n.t("صوتی") else I18n.t("تصویری")
                val datePart = if (t.targetYear > 2000 && t.targetMonth in 1..12 && t.targetDay in 1..31) {
                    " [${com.gmscreen.accessible.util.JalaliCalendar.formatDateLabel(t.targetYear, t.targetMonth, t.targetDay, useJalali)}]"
                } else ""
                val textStr = I18n.f("تایمر {0}: {1} ({2}) از %02d:%02d تا %02d:%02d (مدت: {3} دقیقه)", index + 1, t.channelName, formatStr, t.durationMinutes).format(
                    t.startHour, t.startMinute, t.endHour, t.endMinute
                ) + datePart

                fun confirmDelete() {
                    MaterialAlertDialogBuilder(requireContext())
                        .setTitle(I18n.t("حذف زمان‌بندی گوشی"))
                        .setMessage(I18n.f("آیا می‌خواهید {0} را حذف کنید؟", textStr))
                        .setPositiveButton(I18n.t("بله، حذف کن")) { _, _ ->
                            phoneTimers.remove(t)
                            savePhoneTimers()
                            renderPhoneTimers()
                            AccessibilityHelper.announce(containerPhoneTimers, I18n.t("زمان‌بندی گوشی حذف شد"))
                        }
                        .setNegativeButton(I18n.t("انصراف"), null)
                        .show()
                }

                val btn = MaterialButton(requireContext()).apply {
                    text = textStr
                    contentDescription = I18n.f("{0}. برای ویرایش یا حذف کلیک کنید.", textStr)
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        resources.getDimensionPixelSize(android.R.dimen.app_icon_size) + 16
                    ).apply { setMargins(0, 4, 0, 6) }
                    setBackgroundColor(resources.getColor(R.color.card_bg, null))
                    setTextColor(resources.getColor(R.color.primary, null))
                    textSize = 13f
                    setOnClickListener {
                        showTimerOptionsDialog(
                            title = I18n.t("مدیریت زمان‌بندی گوشی"),
                            timerSummary = textStr,
                            onEdit = { showAddOrEditPhoneTimerDialog(t) },
                            onDelete = { confirmDelete() }
                        )
                    }
                    setOnLongClickListener {
                        confirmDelete()
                        true
                    }
                }
                containerPhoneTimers.addView(btn)
            }
        }
    }

    private fun savePhoneTimers() {
        val ctx = context ?: GMScreenApplication.instance.applicationContext
        savePhoneTimersWithCtx(ctx)
    }

    private fun loadPhoneTimers() {
        val ctx = context ?: return
        val file = File(StorageManager.getRecordingsDir(ctx), "scheduled_timers.json")
        if (file.exists()) {
            try {
                val json = file.readText(Charsets.UTF_8)
                val type = object : TypeToken<List<PhoneScheduledTimer>>() {}.type
                val loaded: List<PhoneScheduledTimer> = Gson().fromJson(json, type)
                phoneTimers.clear()
                phoneTimers.addAll(loaded)
            } catch (_: Exception) {}
        }
        renderPhoneTimers()
    }

    private fun startPhoneTimerWatcher() {
        activeFragmentRef = java.lang.ref.WeakReference(this)
        if (isPhoneWatcherRunning) return
        isPhoneWatcherRunning = true
        watcherScope.launch {
            val appCtx = GMScreenApplication.instance.applicationContext
            while (true) {
                try {
                    val cal = Calendar.getInstance()
                    val nowMs = cal.timeInMillis
                    val curH = cal.get(Calendar.HOUR_OF_DAY)
                    val curM = cal.get(Calendar.MINUTE)
                    val curY = cal.get(Calendar.YEAR)
                    val curMo = cal.get(Calendar.MONTH) + 1
                    val curD = cal.get(Calendar.DAY_OF_MONTH)
                    val todayStr = "$curY-$curMo-$curD"

                    // 1. Check active scheduled phone recording completion or manual stop
                    val activeTimer = activePhoneTimer
                    if (activeTimer != null) {
                        if (!com.gmscreen.accessible.player.StreamRecorderManager.isRecording) {
                            // User stopped recording manually before timer ended -> cancel scheduled auto-stop/poweroff
                            activePhoneTimer = null
                            activePhoneTimerEndMs = 0L
                            updateRecWakeLock(appCtx)
                        } else if (nowMs >= activePhoneTimerEndMs) {
                            activePhoneTimer = null
                            activePhoneTimerEndMs = 0L
                            updateRecWakeLock(appCtx)

                            repository.isRecordingOrTimerBusy = true
                            try {
                                com.gmscreen.accessible.player.StreamRecorderManager.stopRecording()
                                // Allow SAT>IP TEARDOWN to finish cleanly before touching STB power
                                kotlinx.coroutines.delay(900)

                                val endMsg = I18n.f("ضبط زمان‌بندی‌شده {0} در گوشی به پایان رسید", activeTimer.channelName)
                                withContext(Dispatchers.Main) {
                                    if (!GMScreenApplication.instance.isAppInForeground) {
                                        TtsHelper.speak(endMsg)
                                    }
                                    val frag = activeFragmentRef?.get()
                                    if (frag != null && frag.isAdded) {
                                        frag.syncPhoneRecordingUi()
                                        AccessibilityHelper.announce(frag.txtInstantRecStatus, endMsg)
                                    }
                                }

                                if (activeTimer.autoPowerOff && repository.isConnected.value) {
                                    try {
                                        if (repository.isStbPowerOn()) {
                                            repository.togglePowerWithState()
                                        }
                                    } catch (_: Exception) {}
                                }

                                if (activeTimer.autoDelete && activeTimer.repeatMode == 0) {
                                    phoneTimers.remove(activeTimer)
                                    savePhoneTimersWithCtx(appCtx)
                                    withContext(Dispatchers.Main) {
                                        activeFragmentRef?.get()?.let { if (it.isAdded) it.renderPhoneTimers() }
                                    }
                                }
                            } finally {
                                repository.isRecordingOrTimerBusy = false
                            }
                        }
                    }

                    // 2. Check pending phone timers (pre-wake 18s early + start at :00)
                    for (t in phoneTimers.toList()) {
                        val dateOk = (t.repeatMode != 0) || (t.targetYear <= 2000) || (t.targetYear == curY && t.targetMonth == curMo && t.targetDay == curD)
                        val canRun = if (t.repeatMode != 0) (t.lastTriggeredDate != todayStr) else !t.isTriggered
                        val startWallMs = computeStartWallMs(t.startHour, t.startMinute)
                        if (dateOk && canRun && t.autoWake && t.preWakeDate != todayStr &&
                            nowMs in (startWallMs - 18_000L) until startWallMs && repository.isConnected.value
                        ) {
                            t.preWakeDate = todayStr
                            updateRecWakeLock(appCtx)
                            repository.isRecordingOrTimerBusy = true
                            try {
                                if (!repository.isStbPowerOn()) {
                                    repository.togglePowerWithState()
                                    kotlinx.coroutines.delay(5500)
                                }
                                val ch = repository.channels.value.find { it.serviceId == t.channelId }
                                if (ch != null && repository.currentChannel.value?.serviceId != ch.serviceId) {
                                    repository.switchChannel(ch)
                                    kotlinx.coroutines.delay(2000)
                                }
                            } catch (_: Exception) {
                            } finally {
                                repository.isRecordingOrTimerBusy = false
                            }
                        }

                        if (dateOk && canRun && t.startHour == curH && t.startMinute == curM) {
                            t.isTriggered = true
                            t.lastTriggeredDate = todayStr
                            savePhoneTimersWithCtx(appCtx)

                            val ip = repository.connectedIp.value
                            if (ip.isBlank() || !repository.isConnected.value) {
                                continue
                            }

                            repository.isRecordingOrTimerBusy = true
                            try {
                                // Auto wake ONLY if STB is actually in standby, then wait for boot/tuner readiness
                                if (t.autoWake && repository.isConnected.value) {
                                    try {
                                        if (!repository.isStbPowerOn()) {
                                            repository.togglePowerWithState()
                                            kotlinx.coroutines.delay(5500)
                                        }
                                    } catch (_: Exception) {}
                                }

                                val ch = repository.channels.value.find { it.serviceId == t.channelId }
                                    ?: repository.currentChannel.value
                                    ?: continue

                                if (repository.currentChannel.value?.serviceId != ch.serviceId) {
                                    repository.switchChannel(ch)
                                    kotlinx.coroutines.delay(2000)
                                }

                                val startedFile = com.gmscreen.accessible.player.StreamRecorderManager.startRecording(
                                    appCtx,
                                    repository.client,
                                    ip,
                                    ch,
                                    isAudioOnly = t.isAudioOnly || ch.isRadio
                                )

                                if (startedFile != null) {
                                    activePhoneTimer = t
                                    activePhoneTimerEndMs = computeExactEndWallMs(t.startHour, t.startMinute, t.endHour, t.endMinute)
                                    updateRecWakeLock(appCtx)
                                    val startMsg = I18n.f("زمان‌بندی ضبط {0} در گوشی آغاز شد", t.channelName)
                                    withContext(Dispatchers.Main) {
                                        if (!GMScreenApplication.instance.isAppInForeground) {
                                            TtsHelper.speak(startMsg)
                                        }
                                        val frag = activeFragmentRef?.get()
                                        if (frag != null && frag.isAdded) {
                                            frag.isScheduledPhoneRecordingActive = true
                                            frag.syncPhoneRecordingUi()
                                            AccessibilityHelper.announce(frag.txtInstantRecStatus, startMsg)
                                        }
                                    }
                                }
                            } finally {
                                repository.isRecordingOrTimerBusy = false
                            }
                        }
                    }
                } catch (e: Exception) {
                    Log.e("RecordFragment", "Phone timer watcher error", e)
                }
                kotlinx.coroutines.delay(if (activePhoneTimer != null) 1000L else 2500L)
            }
        }
    }

    private fun startPhoneRecording(isAudioOnly: Boolean) {
        val ip = repository.connectedIp.value
        val channel = repository.currentChannel.value
        if (ip.isBlank() || channel == null) {
            val msg = I18n.t("رسیور متصل نیست یا شبکه‌ای انتخاب نشده است")
            Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()
            return
        }

        com.gmscreen.accessible.util.StoragePermissionHelper.ensureStoragePermissionForRecording(requireActivity()) {
            launchPhoneRecording(ip, channel, isAudioOnly)
        }
    }

    private fun launchPhoneRecording(ip: String, channel: com.gmscreen.accessible.data.model.Channel, isAudioOnly: Boolean) {
        viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
            val file = com.gmscreen.accessible.player.StreamRecorderManager.startRecording(
                requireContext(),
                repository.client,
                ip,
                channel,
                isAudioOnly = isAudioOnly || channel.isRadio
            )
            withContext(Dispatchers.Main) {
                if (file != null) {
                    currentRecordingFile = file
                    isRecordingOnPhone = true
                    lastRecordingWasAudio = isAudioOnly
                    recSeconds = 0

                    applyPhoneRecordingToggleUi(isAudioOnly)
                    if (isAudioOnly) {
                        btnStartPhoneAudioRec.requestFocus()
                        btnStartPhoneAudioRec.sendAccessibilityEvent(android.view.accessibility.AccessibilityEvent.TYPE_VIEW_FOCUSED)
                    } else {
                        btnStartPhoneVideoRec.requestFocus()
                        btnStartPhoneVideoRec.sendAccessibilityEvent(android.view.accessibility.AccessibilityEvent.TYPE_VIEW_FOCUSED)
                    }
                    timerHandler.post(timerRunnable)

                    val typeStr = if (isAudioOnly) I18n.t("صوتی") else I18n.t("تصویری")
                    val msg = I18n.f("ضبط {0} شبکه {1} در گوشی آغاز شد", typeStr, channel.serviceName)
                    AccessibilityHelper.announce(txtInstantRecStatus, msg)
                    Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()
                } else {
                    val msg = I18n.t("خطا در شروع ضبط زنده روی گوشی")
                    AccessibilityHelper.announce(txtInstantRecStatus, msg)
                    Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun stopPhoneRecording() {
        if (!isRecordingOnPhone) return
        isRecordingOnPhone = false
        isScheduledPhoneRecordingActive = false
        timerHandler.removeCallbacks(timerRunnable)

        btnStopPhoneRec.visibility = View.GONE
        btnStopPhoneScheduledRec.visibility = View.GONE

        btnStartPhoneVideoRec.isEnabled = true
        btnStartPhoneAudioRec.isEnabled = true
        updateFormatLabels()

        viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
            val file = com.gmscreen.accessible.player.StreamRecorderManager.stopRecording()
            withContext(Dispatchers.Main) {
                val fileName = file?.name ?: currentRecordingFile?.name ?: I18n.t("فایل")
                val sizeMb = String.format(Locale.US, "%.1f", (file?.length() ?: 0L) / (1024f * 1024f))
                txtInstantRecStatus.text = I18n.f("ضبط متوقف شد. ذخیره در: {0} ({1} MB)", fileName, sizeMb)
                val msg = I18n.f("ضبط پایان یافت: {0} به حجم {1} مگابایت", fileName, sizeMb)
                AccessibilityHelper.announce(txtInstantRecStatus, msg)
                Toast.makeText(requireContext(), msg, Toast.LENGTH_LONG).show()
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        com.gmscreen.accessible.player.StreamRecorderManager.removeListener(recorderStateListener)
        timerHandler.removeCallbacks(timerRunnable)
        stbTimerHandler.removeCallbacks(stbTimerRunnable)
    }
}
