package com.gmscreen.accessible.voice

import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import com.gmscreen.accessible.util.I18n

class VoiceController(
    private val context: Context,
    private val listener: VoiceListener
) : RecognitionListener {

    interface VoiceListener {
        fun onReady()
        fun onListening()
        fun onResults(candidates: List<String>)
        fun onError(errorMessage: String)
        fun onRmsChanged(rmsdB: Float) {}
        fun onFallbackSpeechDialog(localeTag: String) {}
    }

    private val appContext = context.applicationContext
    private var speechRecognizer: SpeechRecognizer? = null
    private var isListening: Boolean = false
    private var hasReceivedReadyOrError: Boolean = false
    private val mainHandler = Handler(Looper.getMainLooper())
    private var audioManager: AudioManager? = null
    private var audioFocusRequest: AudioFocusRequest? = null
    private var pendingStartRunnable: Runnable? = null
    private val readyWatchdog = Runnable {
        if (isListening && !hasReceivedReadyOrError) {
            Log.w(TAG, "SpeechRecognizer did not respond within timeout; falling back to system dialog")
            com.gmscreen.accessible.util.AppLogger.w(TAG, "SpeechRecognizer watchdog timeout -> opening dialog fallback")
            isListening = false
            abandonVoiceAudioFocus()
            com.gmscreen.accessible.player.AudioStreamPlayer.resumeAfterVoice()
            try { speechRecognizer?.destroy() } catch (_: Exception) {}
            speechRecognizer = null
            listener.onFallbackSpeechDialog(speechLocaleTag())
        }
    }

    companion object {
        private const val TAG = "VoiceController"

        @Volatile
        var hasDeclinedArabicInstallPrompt: Boolean = false

        @Volatile
        var hasPromptedArabicInstallThisSession: Boolean = false

        fun isArabicPackMissingAsync(context: Context, onResult: (isMissing: Boolean) -> Unit) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                onResult(false)
                return
            }
            var tempRecognizer: SpeechRecognizer? = null
            try {
                val appCtx = context.applicationContext
                tempRecognizer = SpeechRecognizer.createSpeechRecognizer(appCtx)
                val checkIntent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ar-SA")
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                }
                var finished = false
                val handler = Handler(Looper.getMainLooper())
                handler.postDelayed({
                    if (!finished) {
                        finished = true
                        try { tempRecognizer?.destroy() } catch (_: Exception) {}
                        onResult(false)
                    }
                }, 1200L)

                tempRecognizer.checkRecognitionSupport(
                    checkIntent,
                    androidx.core.content.ContextCompat.getMainExecutor(appCtx),
                    object : android.speech.RecognitionSupportCallback {
                        override fun onSupportResult(recognitionSupport: android.speech.RecognitionSupport) {
                            if (finished) return
                            finished = true
                            try { tempRecognizer?.destroy() } catch (_: Exception) {}
                            val installed = recognitionSupport.installedOnDeviceLanguages
                            val pending = recognitionSupport.pendingOnDeviceLanguages
                            val hasArabic = (installed + pending).any { it.lowercase().startsWith("ar") }
                            onResult(!hasArabic)
                        }

                        override fun onError(error: Int) {
                            if (finished) return
                            finished = true
                            try { tempRecognizer?.destroy() } catch (_: Exception) {}
                            onResult(error == SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED || error == SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE)
                        }
                    }
                )
            } catch (_: Exception) {
                try { tempRecognizer?.destroy() } catch (_: Exception) {}
                onResult(false)
            }
        }

        fun promptInstallArabicSpeechPack(
            context: Context,
            onContinueWithoutInstall: () -> Unit
        ) {
            hasPromptedArabicInstallThisSession = true
            val dlg = com.google.android.material.dialog.MaterialAlertDialogBuilder(context)
                .setTitle(
                    I18n.tr(
                        "نصب بسته زبان عربی گفتار",
                        "Install Arabic Speech Pack",
                        "تثبيت حزمة اللغة العربية للصوت"
                    )
                )
                .setMessage(
                    I18n.tr(
                        "بسته زبان عربی روی سرویس گفتار گوگل (Google Speech) گوشی شما نصب نیست یا کامل نشده است. برای عملکرد دقیق و سریع دستورات صوتی عربی، آیا مایلید صفحه دانلود و نصب زبان عربی باز شود؟",
                        "The Arabic speech recognition pack is not installed in Google Speech Services on this device. Would you like to open Google Speech language download to install Arabic now?",
                        "حزمة التعرف الصوتي للغة العربية غير مثبتة في خدمة Google Speech على هذا الجهاز. هل ترغب في فتح صفحة تنزيل اللغات لتثبيت اللغة العربية الآن؟"
                    )
                )
                .setPositiveButton(
                    I18n.tr(
                        "بله، نصب زبان عربی",
                        "Yes, Install Arabic",
                        "نعم، تثبيت العربية"
                    )
                ) { _, _ ->
                    openGoogleSpeechLanguageInstaller(context)
                }
                .setNegativeButton(
                    I18n.tr(
                        "ادامه بدون نصب",
                        "Continue Anyway",
                        "المتابعة بدون تثبيت"
                    )
                ) { _, _ ->
                    hasDeclinedArabicInstallPrompt = true
                    onContinueWithoutInstall()
                }
                .setOnCancelListener {
                    hasDeclinedArabicInstallPrompt = true
                    onContinueWithoutInstall()
                }
                .show()
            I18n.applyDirection(dlg)
        }

        fun openGoogleSpeechLanguageInstaller(context: Context) {
            val candidates = listOf(
                Intent("com.google.recognition.action.DOWNLOAD_LANGUAGE").apply {
                    setPackage("com.google.android.tts")
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ar-SA")
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                },
                Intent().apply {
                    setClassName(
                        "com.google.android.tts",
                        "com.google.android.libraries.speech.modelmanager.languagepack.settings.AddLanguagesActivity"
                    )
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                },
                Intent().apply {
                    setClassName(
                        "com.google.android.tts",
                        "com.google.android.libraries.speech.modelmanager.languagepack.settings.SettingsActivity"
                    )
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                },
                Intent(android.provider.Settings.ACTION_VOICE_INPUT_SETTINGS).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            )
            for (intent in candidates) {
                try {
                    context.startActivity(intent)
                    return
                } catch (_: Exception) {}
            }
            android.widget.Toast.makeText(
                context,
                I18n.tr(
                    "لطفاً از تنظیمات گوشی بخش Google Speech زبان عربی را دانلود کنید",
                    "Please download Arabic in device Google Speech settings",
                    "يرجى تنزيل اللغة العربية من إعدادات Google Speech في الجهاز"
                ),
                android.widget.Toast.LENGTH_LONG
            ).show()
        }
    }

    private var latestPartialMatch: String? = null
    private var listenStartElapsedMs: Long = 0L

    fun isCurrentlyListening(): Boolean = isListening

    private fun speechLocaleTag(): String {
        return when (I18n.currentLang()) {
            I18n.LANG_EN -> "en-US"
            I18n.LANG_AR -> "ar-SA"
            else -> "fa-IR"
        }
    }

    private fun ensureMicUnmuted() {
        try {
            if (audioManager == null) {
                audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            }
            audioManager?.let { am ->
                if (am.isMicrophoneMute) {
                    am.isMicrophoneMute = false
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Mic unmute notice: ${e.message}")
        }
    }

    private fun requestVoiceAudioFocus() {
        try {
            if (audioManager == null) {
                audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            }
            val am = audioManager ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val req = audioFocusRequest ?: AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build()
                    )
                    .setAcceptsDelayedFocusGain(false)
                    .build().also { audioFocusRequest = it }
                am.requestAudioFocus(req)
            } else {
                @Suppress("DEPRECATION")
                am.requestAudioFocus(null, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
            }
        } catch (_: Exception) {}
    }

    private fun abandonVoiceAudioFocus() {
        try {
            val am = audioManager ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                audioFocusRequest?.let { am.abandonAudioFocusRequest(it) }
            } else {
                @Suppress("DEPRECATION")
                am.abandonAudioFocus(null)
            }
        } catch (_: Exception) {}
    }

    private fun buildChannelBiasStrings(): ArrayList<String> {
        val list = linkedSetOf<String>().apply {
            addAll(ChannelMatcher.sttBiasHints())
        }
        try {
            val channels = com.gmscreen.accessible.GMScreenApplication.instance.repository.channels.value
            for (ch in channels) {
                val name = ch.serviceName.trim()
                if (name.isNotBlank()) list.add(name)
                if (list.size >= 85) break
            }
        } catch (_: Exception) {}
        return ArrayList(list)
    }

    fun startListening(delayBeforeStartMs: Long = 260L) {
        mainHandler.post {
            val sttLang = speechLocaleTag()
            val avail = SpeechRecognizer.isRecognitionAvailable(appContext)
            com.gmscreen.accessible.util.AppLogger.i(TAG, "startListening(lang=$sttLang, delay=$delayBeforeStartMs, avail=$avail)")
            if (!avail) {
                listener.onFallbackSpeechDialog(sttLang)
                return@post
            }

            pendingStartRunnable?.let { mainHandler.removeCallbacks(it) }
            mainHandler.removeCallbacks(readyWatchdog)
            com.gmscreen.accessible.util.TtsHelper.stop()
            com.gmscreen.accessible.player.AudioStreamPlayer.pauseForVoice()
            ensureMicUnmuted()
            requestVoiceAudioFocus()

            latestPartialMatch = null
            listenStartElapsedMs = android.os.SystemClock.elapsedRealtime()
            hasReceivedReadyOrError = false
            isListening = true

            val startAction = Runnable {
                pendingStartRunnable = null
                if (!isListening) return@Runnable
                try {
                    if (speechRecognizer == null) {
                        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(appContext).also { sr ->
                            sr.setRecognitionListener(this)
                        }
                    } else {
                        try { speechRecognizer?.cancel() } catch (_: Exception) {}
                    }

                    val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                        putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, appContext.packageName)
                        putExtra(RecognizerIntent.EXTRA_LANGUAGE, sttLang)
                        putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, sttLang)
                        putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, false)
                        putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 10)
                        putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                        putExtra(RecognizerIntent.EXTRA_CONFIDENCE_SCORES, true)
                        putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 800L)
                        putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1200L)
                        putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 1000L)
                    }

                    speechRecognizer?.startListening(intent)
                    mainHandler.postDelayed(readyWatchdog, 4000L)
                } catch (e: Exception) {
                    Log.e(TAG, "Error starting voice recognition: ${e.message}")
                    com.gmscreen.accessible.util.AppLogger.e(TAG, "startListening exception -> fallback", e)
                    mainHandler.removeCallbacks(readyWatchdog)
                    isListening = false
                    abandonVoiceAudioFocus()
                    com.gmscreen.accessible.player.AudioStreamPlayer.resumeAfterVoice()
                    listener.onFallbackSpeechDialog(sttLang)
                }
            }

            if (delayBeforeStartMs > 0L) {
                pendingStartRunnable = startAction
                mainHandler.postDelayed(startAction, delayBeforeStartMs)
            } else {
                startAction.run()
            }
        }
    }

    fun stopListening() {
        mainHandler.post {
            pendingStartRunnable?.let { mainHandler.removeCallbacks(it) }
            pendingStartRunnable = null
            mainHandler.removeCallbacks(readyWatchdog)
            try {
                speechRecognizer?.stopListening()
            } catch (e: Exception) {
                Log.e(TAG, "Error stopping voice recognition: ${e.message}")
            }
            isListening = false
            abandonVoiceAudioFocus()
            com.gmscreen.accessible.player.AudioStreamPlayer.resumeAfterVoice()
        }
    }

    fun destroy() {
        mainHandler.post {
            pendingStartRunnable?.let { mainHandler.removeCallbacks(it) }
            pendingStartRunnable = null
            mainHandler.removeCallbacks(readyWatchdog)
            try {
                speechRecognizer?.destroy()
                speechRecognizer = null
            } catch (e: Exception) {
                Log.e(TAG, "Error destroying speech recognizer: ${e.message}")
            }
            isListening = false
            abandonVoiceAudioFocus()
        }
    }

    override fun onReadyForSpeech(params: Bundle?) {
        hasReceivedReadyOrError = true
        mainHandler.removeCallbacks(readyWatchdog)
        listener.onReady()
    }

    override fun onBeginningOfSpeech() {
        listener.onListening()
    }

    override fun onRmsChanged(rmsdB: Float) {
        listener.onRmsChanged(rmsdB)
    }

    override fun onBufferReceived(buffer: ByteArray?) {}

    override fun onEndOfSpeech() {
        hasReceivedReadyOrError = true
        mainHandler.removeCallbacks(readyWatchdog)
    }

    override fun onError(error: Int) {
        hasReceivedReadyOrError = true
        mainHandler.removeCallbacks(readyWatchdog)
        isListening = false
        abandonVoiceAudioFocus()
        if (error == SpeechRecognizer.ERROR_CLIENT || error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY) {
            try { speechRecognizer?.destroy() } catch (_: Exception) {}
            speechRecognizer = null
        }
        com.gmscreen.accessible.util.AppLogger.w(TAG, "SpeechRecognizer onError code=$error")
        val partial = latestPartialMatch?.trim()
        if ((error == SpeechRecognizer.ERROR_NO_MATCH || error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT) && !partial.isNullOrBlank()) {
            listener.onResults(listOf(partial))
            return
        }
        // Only fall back to system dialog when the recognizer service/network itself is broken —
        // NEVER on normal NO_MATCH / SPEECH_TIMEOUT / BUSY, which would flash Google's system-locale popup ("امتحان مجدد")!
        val shouldUseDialogFallback =
            error == SpeechRecognizer.ERROR_CLIENT ||
            error == SpeechRecognizer.ERROR_SERVER ||
            error == SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED ||
            error == SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE
        if (shouldUseDialogFallback) {
            com.gmscreen.accessible.player.AudioStreamPlayer.resumeAfterVoice()
            listener.onFallbackSpeechDialog(speechLocaleTag())
            return
        }
        com.gmscreen.accessible.player.AudioStreamPlayer.resumeAfterVoice()
        val message = when (error) {
            SpeechRecognizer.ERROR_AUDIO -> I18n.tr("خطای ضبط صدا", "Audio recording error", "خطأ في تسجيل الصوت")
            SpeechRecognizer.ERROR_CLIENT -> I18n.tr("خطای داخلی سرویس گفتار", "Speech service client error", "خطأ داخلي في خدمة التعرف الصوتي")
            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> I18n.tr("عدم دسترسی به میکروفون", "Microphone permission not granted", "لا توجد صلاحية للوصول إلى الميكروفون")
            SpeechRecognizer.ERROR_NETWORK -> I18n.tr("خطای شبکه اینترنت", "Network connection error", "خطأ في اتصال الشبكة")
            SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> I18n.tr("پایان زمان برقراری ارتباط با شبکه", "Speech network timeout", "انتهت مهلة الاتصال بالشبكة")
            SpeechRecognizer.ERROR_NO_MATCH -> I18n.tr("صدایی شناسایی نشد", "No speech recognized", "لم يتم التعرف على أي صوت")
            SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> I18n.tr("سرویس تشخیص صدا مشغول است", "Speech recognizer is busy", "خدمة التعرف الصوتي مشغولة حالياً")
            SpeechRecognizer.ERROR_SERVER -> I18n.tr("خطای سرور تشخیص صدا", "Speech server error", "خطأ في خادم التعرف الصوتي")
            SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> I18n.tr("صدایی شنیده نشد", "No speech heard (timeout)", "لم يُسمع أي صوت")
            else -> I18n.tr("خطای نامشخص تشخیص صدا", "Unknown speech recognition error", "خطأ غير معروف في التعرف الصوتي")
        }
        listener.onError(message)
    }

    override fun onResults(results: Bundle?) {
        hasReceivedReadyOrError = true
        mainHandler.removeCallbacks(readyWatchdog)
        isListening = false
        abandonVoiceAudioFocus()
        val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION) ?: arrayListOf()
        val partial = latestPartialMatch?.trim()
        if (matches.isNotEmpty()) {
            listener.onResults(matches)
        } else if (!partial.isNullOrBlank()) {
            listener.onResults(listOf(partial))
        } else {
            com.gmscreen.accessible.player.AudioStreamPlayer.resumeAfterVoice()
            listener.onError(I18n.tr("فرمانی شناسایی نشد", "No command recognized", "لم يتم التعرف على أي أمر"))
        }
    }

    override fun onPartialResults(partialResults: Bundle?) {
        val partials = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
        val first = partials?.firstOrNull()?.trim()
        if (!first.isNullOrBlank()) {
            latestPartialMatch = first
        }
    }

    override fun onEvent(eventType: Int, params: Bundle?) {}
}
