package com.gmscreen.accessible.ui.fragment

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.google.android.material.button.MaterialButton
import com.google.android.material.switchmaterial.SwitchMaterial
import com.gmscreen.accessible.GMScreenApplication
import com.gmscreen.accessible.R
import com.gmscreen.accessible.protocol.RcuKey
import com.gmscreen.accessible.ui.InternalBrowserActivity
import com.gmscreen.accessible.util.AccessibilityHelper
import com.gmscreen.accessible.voice.ChannelMatcher
import com.gmscreen.accessible.voice.VoiceController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class VoiceFragment : Fragment(), VoiceController.VoiceListener {

    private lateinit var btnMic: MaterialButton
    private lateinit var btnVoiceHelp: MaterialButton
    private lateinit var txtVoiceStatus: TextView
    private lateinit var txtRecognizedQuery: TextView
    private lateinit var txtExecutionResult: TextView

    private var voiceController: VoiceController? = null

    private val repository get() = GMScreenApplication.instance.repository
    private val appConfig get() = GMScreenApplication.instance.appConfig

    private val requestAudioPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            startSpeech()
        } else {
            val msg = "مجوز دسترسی به میکروفون داده نشد"
            txtVoiceStatus.text = msg
            AccessibilityHelper.announce(txtVoiceStatus, msg)
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        val view = inflater.inflate(R.layout.fragment_voice, container, false)

        btnMic = view.findViewById(R.id.btnMic)
        btnVoiceHelp = view.findViewById(R.id.btnVoiceHelp)
        txtVoiceStatus = view.findViewById(R.id.txtVoiceStatus)
        txtRecognizedQuery = view.findViewById(R.id.txtRecognizedQuery)
        txtExecutionResult = view.findViewById(R.id.txtExecutionResult)

        voiceController = VoiceController(requireContext(), this)

        setupListeners()

        return view
    }

    private fun setupListeners() {
        btnMic.setOnClickListener {
            if (ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.RECORD_AUDIO)
                == PackageManager.PERMISSION_GRANTED
            ) {
                startSpeech()
            } else {
                requestAudioPermission.launch(Manifest.permission.RECORD_AUDIO)
            }
        }

        btnVoiceHelp.setOnClickListener {
            InternalBrowserActivity.open(requireContext(), "voice_help.htm", "راهنمای کامل دستورات صوتی")
        }
    }

    private fun startSpeech() {
        if (voiceController?.isCurrentlyListening() == true) {
            voiceController?.stopListening()
            btnMic.text = "شروع گفتار"
            txtVoiceStatus.text = "شنیدن صدا متوقف شد"
            AccessibilityHelper.announce(txtVoiceStatus, "شنیدن صدا متوقف شد")
        } else {
            btnMic.text = "در حال گوش دادن…"
            txtVoiceStatus.text = getString(R.string.voice_listening)
            txtRecognizedQuery.visibility = View.GONE
            txtExecutionResult.visibility = View.GONE
            // Do not speak announcement here so mic doesn't record TalkBack
            if (appConfig.soundCuesEnabled) {
                AccessibilityHelper.playSoundCue()
            }
            voiceController?.startListening()
        }
    }

    override fun onReady() {
        txtVoiceStatus.text = "میکروفون فعال شد، اکنون صحبت کنید…"
    }

    override fun onListening() {
        txtVoiceStatus.text = "در حال دریافت صدا…"
    }

    override fun onResults(candidates: List<String>) {
        btnMic.text = "شروع گفتار"
        txtVoiceStatus.text = "صدا دریافت شد، در حال پردازش…"

        val channels = repository.channels.value

        // 1. Try matching RCU actions across all candidates
        for (text in candidates) {
            val rcuAction = ChannelMatcher.matchVoiceAction(text)
            if (rcuAction != null) {
                txtRecognizedQuery.visibility = View.VISIBLE
                txtRecognizedQuery.text = "عبارت شنیده شده: «$text»"
                AccessibilityHelper.announce(txtRecognizedQuery, "شنیده شد: $text")
                handleRcuAction(rcuAction)
                return
            }
        }

        // 2. Try matching Channels across all candidates with highest confidence
        val matchResult = ChannelMatcher.findBestMatchAcrossCandidates(candidates, channels)
        if (matchResult != null) {
            val (matchedChannel, text) = matchResult
            txtRecognizedQuery.visibility = View.VISIBLE
            txtRecognizedQuery.text = "عبارت شنیده شده: «$text»"
            AccessibilityHelper.announce(txtRecognizedQuery, "شنیده شد: $text")

            val msg = "شبکه ${matchedChannel.serviceName} پیدا شد. در حال تعویض کانال…"
            txtExecutionResult.visibility = View.VISIBLE
            txtExecutionResult.text = "شبکه پخش شد: ${matchedChannel.serviceName}"
            AccessibilityHelper.announce(txtExecutionResult, msg)

            if (appConfig.hapticFeedbackEnabled) {
                AccessibilityHelper.vibrateSuccess(requireContext())
            }

            viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
                val switched = repository.switchChannel(matchedChannel)
                withContext(Dispatchers.Main) {
                    if (switched && appConfig.soundCuesEnabled) {
                        AccessibilityHelper.playSoundCue()
                    }
                }
            }
            return
        }

        // 3. Not found
        val primary = candidates.firstOrNull() ?: ""
        txtRecognizedQuery.visibility = View.VISIBLE
        txtRecognizedQuery.text = "عبارت شنیده شده: «$primary»"
        AccessibilityHelper.announce(txtRecognizedQuery, "شنیده شد: $primary")

        val notFoundMsg = "کانال یا دستوری برای «$primary» پیدا نشد. لطفاً مجدداً امتحان کنید."
        txtExecutionResult.visibility = View.VISIBLE
        txtExecutionResult.text = notFoundMsg
        AccessibilityHelper.announce(txtExecutionResult, notFoundMsg)
        if (appConfig.hapticFeedbackEnabled) {
            AccessibilityHelper.vibrateError(requireContext())
        }
    }

    override fun onError(errorMessage: String) {
        btnMic.text = "شروع گفتار"
        txtVoiceStatus.text = errorMessage
        AccessibilityHelper.announce(txtVoiceStatus, errorMessage)
    }

    private fun processVoiceCommand(text: String) {
        // 1. Check for system RCU Actions
        val rcuAction = ChannelMatcher.matchVoiceAction(text)
        if (rcuAction != null) {
            handleRcuAction(rcuAction)
            return
        }

        // 2. Check for Channel Match
        val channels = repository.channels.value
        val matchedChannel = ChannelMatcher.findBestChannel(text, channels)
        if (matchedChannel != null) {
            if (!repository.isConnected.value) {
                val notConnMsg = "رسیور متصل نیست. لطفاً ابتدا به رسیور متصل شوید."
                txtExecutionResult.visibility = View.VISIBLE
                txtExecutionResult.text = notConnMsg
                AccessibilityHelper.announce(txtExecutionResult, notConnMsg)
                return
            }
            val msg = "شبکه ${matchedChannel.serviceName} پیدا شد. در حال تعویض کانال…"
            txtExecutionResult.visibility = View.VISIBLE
            txtExecutionResult.text = "شبکه پخش شد: ${matchedChannel.serviceName}"
            AccessibilityHelper.announce(txtExecutionResult, msg)

            if (appConfig.hapticFeedbackEnabled) {
                AccessibilityHelper.vibrateSuccess(requireContext())
            }

            viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
                val switched = repository.switchChannel(matchedChannel)
                withContext(Dispatchers.Main) {
                    if (switched && appConfig.soundCuesEnabled) {
                        AccessibilityHelper.playSoundCue()
                    }
                }
            }
            return
        }

        val notFoundMsg = "کانال یا دستوری برای «$text» پیدا نشد. لطفاً مجدداً امتحان کنید."
        txtExecutionResult.visibility = View.VISIBLE
        txtExecutionResult.text = notFoundMsg
        AccessibilityHelper.announce(txtExecutionResult, notFoundMsg)
    }

    private fun handleRcuAction(action: String) {
        val localActions = setOf(
            "status", "reset_counter", "open_manual", "open_voice_help",
            "minimize_app", "close_app", "stop_phone_rec", "open_rec", "stop_stream",
            "tab_connection", "tab_channels", "tab_remote", "tab_record", "tab_voice", "tab_settings", "tab_backup",
            "open_settings", "open_stb_files", "search_channels"
        )
        if (!localActions.contains(action) && !repository.isConnected.value) {
            val notConnMsg = "رسیور متصل نیست. لطفاً ابتدا به رسیور متصل شوید."
            txtExecutionResult.visibility = View.VISIBLE
            txtExecutionResult.text = notConnMsg
            AccessibilityHelper.announce(txtExecutionResult, notConnMsg)
            return
        }

        when (action) {
            "status" -> {
                com.gmscreen.accessible.util.StatusHelper.announceStatus(
                    requireContext(),
                    repository,
                    txtExecutionResult
                )
                txtExecutionResult.visibility = View.VISIBLE
                txtExecutionResult.text = "گزارش وضعیت رسیور و برنامه اعلام شد"
                return
            }
            "reset_counter" -> {
                appConfig.resetRecordingCounter()
                val msg = "شمارنده فایل‌های ضبط با موفقیت صفر شد"
                txtExecutionResult.visibility = View.VISIBLE
                txtExecutionResult.text = msg
                AccessibilityHelper.announce(txtExecutionResult, msg)
                return
            }
            "open_manual" -> {
                InternalBrowserActivity.open(requireContext(), "help.htm", "راهنمای کاربری نرم‌افزار")
                return
            }
            "open_voice_help" -> {
                InternalBrowserActivity.open(requireContext(), "voice_help.htm", "راهنمای کامل دستورات صوتی")
                return
            }
            "minimize_app" -> {
                com.gmscreen.accessible.GMScreenApplication.instance.isBackgroundModePinned = true
                com.gmscreen.accessible.service.GMScreenBackgroundService.startService(requireContext())
                val msg = "برنامه در پس‌زمینه فعال باقی ماند"
                AccessibilityHelper.announce(txtExecutionResult, msg)
                requireActivity().moveTaskToBack(true)
                return
            }
            "close_app" -> {
                com.gmscreen.accessible.service.GMScreenBackgroundService.markExiting()
                com.gmscreen.accessible.player.AudioStreamPlayer.stop()
                com.gmscreen.accessible.player.StreamRecorderManager.flushAndCloseRecordingSync()
                com.gmscreen.accessible.player.StreamRecorderManager.stopStream(false)
                com.gmscreen.accessible.util.TtsHelper.stop()
                repository.disconnect()
                com.gmscreen.accessible.service.GMScreenBackgroundService.cancelAllNotificationsAndStop(requireContext())
                requireActivity().finishAffinity()
                android.os.Process.killProcess(android.os.Process.myPid())
                return
            }
            "refresh_channels" -> {
                viewLifecycleOwner.lifecycleScope.launch {
                    repository.refreshData()
                    val msg = "لیست شبکه‌ها با موفقیت به‌روزرسانی شد"
                    txtExecutionResult.visibility = View.VISIBLE
                    txtExecutionResult.text = msg
                    AccessibilityHelper.announce(txtExecutionResult, msg)
                }
                return
            }
            "tab_connection" -> { (activity as? com.gmscreen.accessible.ui.MainActivity)?.switchToTab(0); return }
            "tab_channels" -> { (activity as? com.gmscreen.accessible.ui.MainActivity)?.switchToTab(1); return }
            "tab_remote" -> { (activity as? com.gmscreen.accessible.ui.MainActivity)?.switchToTab(2); return }
            "tab_record" -> { (activity as? com.gmscreen.accessible.ui.MainActivity)?.switchToTab(3); return }
            "tab_voice" -> { (activity as? com.gmscreen.accessible.ui.MainActivity)?.switchToTab(4); return }
            "tab_settings" -> { (activity as? com.gmscreen.accessible.ui.MainActivity)?.switchToTab(5); return }
            "tab_backup" -> { (activity as? com.gmscreen.accessible.ui.MainActivity)?.switchToTab(6); return }
            "open_settings" -> { (activity as? com.gmscreen.accessible.ui.MainActivity)?.switchToTab(5); return }
            "open_stb_files" -> { (activity as? com.gmscreen.accessible.ui.MainActivity)?.switchToTab(3); return }
            "jump_first_channel" -> {
                val first = repository.channels.value.firstOrNull()
                if (first != null) {
                    viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
                        repository.switchChannel(first)
                        withContext(Dispatchers.Main) {
                            val msg = "انتقال به کانال اول: ${first.serviceName}"
                            txtExecutionResult.visibility = View.VISIBLE
                            txtExecutionResult.text = msg
                            AccessibilityHelper.announce(txtExecutionResult, msg)
                        }
                    }
                }
                return
            }
            "jump_last_channel" -> {
                val last = repository.channels.value.lastOrNull()
                if (last != null) {
                    viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
                        repository.switchChannel(last)
                        withContext(Dispatchers.Main) {
                            val msg = "انتقال به کانال آخر: ${last.serviceName}"
                            txtExecutionResult.visibility = View.VISIBLE
                            txtExecutionResult.text = msg
                            AccessibilityHelper.announce(txtExecutionResult, msg)
                        }
                    }
                }
                return
            }
            "stop_stb_rec" -> {
                viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
                    repository.sendRcuKey(RcuKey.STOP)
                    kotlinx.coroutines.delay(800)
                    repository.sendRcuKey(RcuKey.OK)
                    kotlinx.coroutines.delay(500)
                    repository.sendRcuKey(RcuKey.EXIT)
                    withContext(Dispatchers.Main) {
                        val msg = "دستور توقف ضبط رسیور ارسال شد"
                        txtExecutionResult.visibility = View.VISIBLE
                        txtExecutionResult.text = msg
                        AccessibilityHelper.announce(txtExecutionResult, msg)
                    }
                }
                return
            }
            "stop_phone_rec" -> {
                viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
                    com.gmscreen.accessible.player.StreamRecorderManager.stopRecording()
                    withContext(Dispatchers.Main) {
                        val msg = "ضبط گوشی متوقف و ذخیره شد"
                        txtExecutionResult.visibility = View.VISIBLE
                        txtExecutionResult.text = msg
                        AccessibilityHelper.announce(txtExecutionResult, msg)
                    }
                }
                return
            }
            "sleep_timer" -> {
                viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
                    repository.sendRcuKey(RcuKey.SLEEP_TIMER)
                    withContext(Dispatchers.Main) {
                        val msg = "منوی تایمر خواب رسیور باز شد"
                        txtExecutionResult.visibility = View.VISIBLE
                        txtExecutionResult.text = msg
                        AccessibilityHelper.announce(txtExecutionResult, msg)
                    }
                }
                return
            }
            "filter_satellites" -> {
                (activity as? com.gmscreen.accessible.ui.MainActivity)?.switchToTab(1)
                val msg = "انتقال به لیست کانال‌ها جهت انتخاب ماهواره"
                txtExecutionResult.visibility = View.VISIBLE
                txtExecutionResult.text = msg
                AccessibilityHelper.announce(txtExecutionResult, msg)
                return
            }
            "open_rec" -> {
                com.gmscreen.accessible.util.RecordingsDialogHelper.showRecordingsDialog(requireContext(), txtExecutionResult)
                return
            }
            "search_channels" -> {
                (activity as? com.gmscreen.accessible.ui.MainActivity)?.switchToTab(1)
                return
            }
            "add_timer" -> {
                (activity as? com.gmscreen.accessible.ui.MainActivity)?.switchToTab(3)
                return
            }
            "rec_phone", "rec_phone_audio", "rec_phone_video" -> {
                val ch = repository.currentChannel.value
                val ip = repository.connectedIp.value
                if (ch == null || ip.isBlank()) {
                    val msg = "شبکه‌ای برای ضبط یافت نشد"
                    AccessibilityHelper.announce(txtExecutionResult, msg)
                    android.widget.Toast.makeText(requireContext(), msg, android.widget.Toast.LENGTH_SHORT).show()
                    return
                }
                if (com.gmscreen.accessible.player.StreamRecorderManager.isRecording) {
                    viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
                        val f = com.gmscreen.accessible.player.StreamRecorderManager.stopRecording()
                        withContext(Dispatchers.Main) {
                            val msg = "ضبط گوشی متوقف و ذخیره شد: ${f?.name ?: ""}"
                            txtExecutionResult.visibility = View.VISIBLE
                            txtExecutionResult.text = msg
                            AccessibilityHelper.announce(txtExecutionResult, msg)
                        }
                    }
                } else {
                    val isAudioOnly = (action == "rec_phone_audio") || (action == "rec_phone" && ch.isRadio) || ch.isRadio
                    com.gmscreen.accessible.util.StoragePermissionHelper.ensureStoragePermissionForRecording(requireActivity()) {
                        viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
                            val f = com.gmscreen.accessible.player.StreamRecorderManager.startRecording(
                                requireContext(), repository.client, ip, ch, isAudioOnly = isAudioOnly
                            )
                            withContext(Dispatchers.Main) {
                                val msg = if (f != null) {
                                    "ضبط ${if (isAudioOnly) "صوتی" else "تصویری"} شبکه ${ch.serviceName} روی گوشی آغاز شد"
                                } else "خطا در شروع ضبط گوشی"
                                txtExecutionResult.visibility = View.VISIBLE
                                txtExecutionResult.text = msg
                                AccessibilityHelper.announce(txtExecutionResult, msg)
                            }
                        }
                    }
                }
                return
            }
            "audio_stream" -> {
                val ch = repository.currentChannel.value
                val ip = repository.connectedIp.value
                if (ch == null || ip.isBlank()) {
                    AccessibilityHelper.announce(txtExecutionResult, "شبکه‌ای برای پخش صوتی یافت نشد")
                    return
                }
                viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
                    val url = com.gmscreen.accessible.player.StreamRecorderManager.startStream(requireContext(), repository.client, ip, ch)
                    withContext(Dispatchers.Main) {
                        if (url != null) {
                            com.gmscreen.accessible.player.AudioStreamPlayer.play(requireContext(), url, ch)
                            val msg = "پخش صوتی شبکه ${ch.serviceName} آغاز شد"
                            txtExecutionResult.visibility = View.VISIBLE
                            txtExecutionResult.text = msg
                            AccessibilityHelper.announce(txtExecutionResult, msg)
                        } else {
                            AccessibilityHelper.announce(txtExecutionResult, "خطا در شروع پخش صوتی")
                        }
                    }
                }
                return
            }
            "stream" -> {
                val ch = repository.currentChannel.value
                if (ch != null && repository.connectedIp.value.isNotBlank()) {
                    val intent = android.content.Intent(requireContext(), com.gmscreen.accessible.ui.VideoPlayerActivity::class.java).apply {
                        putExtra("EXTRA_CHANNEL_NAME", ch.serviceName)
                        putExtra("EXTRA_SERVICE_ID", ch.serviceId)
                    }
                    startActivity(intent)
                } else {
                    AccessibilityHelper.announce(txtExecutionResult, "شبکه‌ای برای پخش یافت نشد")
                }
                return
            }
            "stop_stream" -> {
                com.gmscreen.accessible.player.AudioStreamPlayer.stop()
                val msg = "پخش زنده متوقف شد"
                txtExecutionResult.visibility = View.VISIBLE
                txtExecutionResult.text = msg
                AccessibilityHelper.announce(txtExecutionResult, msg)
                return
            }
            "power" -> {
                viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
                    val isNowOn = repository.togglePowerWithState()
                    withContext(Dispatchers.Main) {
                        val msg = if (isNowOn) "رسیور روشن شد" else "رسیور خاموش شد (حالت استندبای)"
                        txtExecutionResult.visibility = View.VISIBLE
                        txtExecutionResult.text = msg
                        AccessibilityHelper.announce(txtExecutionResult, msg)
                    }
                }
                return
            }
            "mute" -> {
                if (!repository.isStbPowerOn.value) {
                    val msg = "رسیور در حالت آماده‌به‌کار (خاموش) است. ابتدا رسیور را روشن کنید."
                    txtExecutionResult.visibility = View.VISIBLE
                    txtExecutionResult.text = msg
                    AccessibilityHelper.announce(txtExecutionResult, msg)
                    return
                }
                viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
                    val isMuted = repository.toggleMuteWithState()
                    withContext(Dispatchers.Main) {
                        val msg = when (isMuted) {
                            true -> "صدا قطع شد (بی‌صدا)"
                            false -> "صدا وصل شد"
                            null -> "تغییر وضعیت صدا انجام شد"
                        }
                        txtExecutionResult.visibility = View.VISIBLE
                        txtExecutionResult.text = msg
                        AccessibilityHelper.announce(txtExecutionResult, msg)
                    }
                }
                return
            }
            "restart", "restart_stb" -> {
                if (!repository.isStbPowerOn.value) {
                    val msg = "رسیور در حالت آماده‌به‌کار (خاموش) است. ابتدا کلید پاور را بزنید تا روشن شود."
                    txtExecutionResult.visibility = View.VISIBLE
                    txtExecutionResult.text = msg
                    AccessibilityHelper.announce(txtExecutionResult, msg)
                    return
                }
                viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
                    val ok = repository.restartStb()
                    withContext(Dispatchers.Main) {
                        val msg = if (ok) "دستور راه‌اندازی مجدد (ری‌استارت) به رسیور ارسال شد" else "خطا در ارسال دستور ری‌استارت"
                        txtExecutionResult.visibility = View.VISIBLE
                        txtExecutionResult.text = msg
                        AccessibilityHelper.announce(txtExecutionResult, msg)
                    }
                }
                return
            }
        }

        val (keyCode, desc) = when (action) {
            "power" -> Pair(RcuKey.POWER_TOGGLE, "پاور رسیور ارسال شد")
            "ch_next" -> Pair(RcuKey.CH_NEXT, "کانال بعدی زده شد")
            "ch_prev" -> Pair(RcuKey.CH_PREV, "کانال قبلی زده شد")
            "recall" -> Pair(RcuKey.RECALL, "بازگشت به کانال قبلی زده شد")
            "tv_mode", "radio_mode" -> Pair(RcuKey.TV_RADIO, "تغییر حالت بین تلویزیون و رادیو ارسال شد")
            "vol_up" -> Pair(RcuKey.VOL_UP, "صدا افزایش یافت")
            "vol_down" -> Pair(RcuKey.VOL_DOWN, "صدا کاهش یافت")
            "mute" -> Pair(RcuKey.MUTE, "حالت بی‌صدا تغییر کرد")
            "audio_track" -> Pair(RcuKey.AUDIO, "تغییر باند صدا ارسال شد")
            "subtitle" -> Pair(RcuKey.SUBTITLE, "زیرنویس تغییر کرد")
            "menu" -> Pair(RcuKey.MENU, "منوی رسیور باز شد")
            "exit", "rcu_exit" -> Pair(RcuKey.EXIT, "خروج ارسال شد")
            "ok" -> Pair(RcuKey.OK, "تأیید زده شد")
            "epg" -> Pair(RcuKey.EPG, "جدول EPG باز شد")
            "info" -> Pair(RcuKey.INFO, "اطلاعات شبکه باز شد")
            "red_btn" -> Pair(RcuKey.RED, "دکمه قرمز ارسال شد")
            "green_btn" -> Pair(RcuKey.GREEN, "دکمه سبز ارسال شد")
            "yellow_btn" -> Pair(RcuKey.YELLOW, "دکمه زرد ارسال شد")
            "blue_btn" -> Pair(RcuKey.BLUE, "دکمه آبی ارسال شد")
            "rec_stb" -> Pair(RcuKey.RECORD, "دستور ضبط روی فلش رسیور ارسال شد")
            else -> Pair(null, "")
        }

        if (keyCode != null) {
            txtExecutionResult.visibility = View.VISIBLE
            txtExecutionResult.text = desc
            AccessibilityHelper.announce(txtExecutionResult, desc)

            if (appConfig.hapticFeedbackEnabled) {
                AccessibilityHelper.vibrateClick(requireContext())
            }

            viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
                repository.sendRcuKey(keyCode)
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        voiceController?.stopListening()
        voiceController = null
    }
}
