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
    private val mainHandler = Handler(Looper.getMainLooper())
    private var audioManager: AudioManager? = null
    private var audioFocusRequest: AudioFocusRequest? = null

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
                audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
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
                audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            }
            val am = audioManager ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val req = audioFocusRequest ?: AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_EXCLUSIVE)
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ASSISTANCE_ACCESSIBILITY)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build()
                    )
                    .setAcceptsDelayedFocusGain(false)
                    .setOnAudioFocusChangeListener { /* no-op */ }
                    .build().also { audioFocusRequest = it }
                am.requestAudioFocus(req)
            } else {
                @Suppress("DEPRECATION")
                am.requestAudioFocus(
                    { /* no-op */ },
                    AudioManager.STREAM_MUSIC,
                    AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_EXCLUSIVE
                )
            }
        } catch (e: Exception) {
            Log.w(TAG, "Audio focus request notice: ${e.message}")
        }
    }

    private fun abandonVoiceAudioFocus() {
        try {
            val am = audioManager ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                audioFocusRequest?.let { am.abandonAudioFocusRequest(it) }
                audioFocusRequest = null
            } else {
                @Suppress("DEPRECATION")
                am.abandonAudioFocus { /* no-op */ }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Audio focus release notice: ${e.message}")
        }
    }

    fun startListening(delayBeforeStartMs: Long = 0L) {
        mainHandler.post {
            val sttLang = speechLocaleTag()
            if (!SpeechRecognizer.isRecognitionAvailable(appContext)) {
                listener.onFallbackSpeechDialog(sttLang)
                return@post
            }
            try {
                com.gmscreen.accessible.player.AudioStreamPlayer.pauseForVoice()
                ensureMicUnmuted()
                requestVoiceAudioFocus()

                if (speechRecognizer == null) {
                    speechRecognizer = SpeechRecognizer.createSpeechRecognizer(context)
                    speechRecognizer?.setRecognitionListener(this)
                }

                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, sttLang)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, sttLang)
                    putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 10)
                    putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
                    putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 3500L)
                    putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 2000L)
                    putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 1500L)
                    putExtra(RecognizerIntent.EXTRA_CONFIDENCE_SCORES, true)
                    putExtra("android.speech.extra.DICTATION_MODE", false)
                }

                speechRecognizer?.startListening(intent)
                isListening = true
            } catch (e: Exception) {
                Log.e(TAG, "Error starting voice recognition: ${e.message}")
                isListening = false
                abandonVoiceAudioFocus()
                com.gmscreen.accessible.player.AudioStreamPlayer.resumeAfterVoice()
                listener.onError(I18n.tr("خطا در راه‌اندازی ضبط صدا", "Error starting voice recognition", "خطأ في بدء التسجيل الصوتي"))
            }
        }
    }

    fun stopListening() {
        mainHandler.post {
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
        isListening = false
        abandonVoiceAudioFocus()
    }

    override fun onError(error: Int) {
        isListening = false
        abandonVoiceAudioFocus()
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
        isListening = false
        abandonVoiceAudioFocus()
        val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION) ?: arrayListOf()
        if (matches.isNotEmpty()) {
            listener.onResults(matches)
        } else {
            com.gmscreen.accessible.player.AudioStreamPlayer.resumeAfterVoice()
            listener.onError(I18n.tr("فرمانی شناسایی نشد", "No command recognized", "لم يتم التعرف على أي أمر"))
        }
    }

    override fun onPartialResults(partialResults: Bundle?) {}

    override fun onEvent(eventType: Int, params: Bundle?) {}
}
