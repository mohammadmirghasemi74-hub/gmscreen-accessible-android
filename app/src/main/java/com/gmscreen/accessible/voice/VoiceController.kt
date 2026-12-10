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
    private val readyWatchdog = Runnable {
        if (isListening && !hasReceivedReadyOrError) {
            Log.w(TAG, "SpeechRecognizer did not respond within timeout; falling back to system dialog")
            com.gmscreen.accessible.util.AppLogger.w(TAG, "SpeechRecognizer watchdog timeout -> opening dialog fallback")
            isListening = false
            try { speechRecognizer?.destroy() } catch (_: Exception) {}
            speechRecognizer = null
            listener.onFallbackSpeechDialog(speechLocaleTag())
        }
    }

    companion object {
        private const val TAG = "VoiceController"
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

    fun startListening() {
        mainHandler.post {
            val sttLang = speechLocaleTag()
            val avail = SpeechRecognizer.isRecognitionAvailable(appContext)
            com.gmscreen.accessible.util.AppLogger.i(TAG, "startListening(lang=$sttLang, recognitionAvailable=$avail)")
            if (!avail) {
                listener.onFallbackSpeechDialog(sttLang)
                return@post
            }
            try {
                mainHandler.removeCallbacks(readyWatchdog)
                try {
                    speechRecognizer?.destroy()
                } catch (_: Exception) {}
                speechRecognizer = null

                ensureMicUnmuted()

                latestPartialMatch = null
                listenStartElapsedMs = android.os.SystemClock.elapsedRealtime()

                speechRecognizer = SpeechRecognizer.createSpeechRecognizer(appContext)
                speechRecognizer?.setRecognitionListener(this)

                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, appContext.packageName)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, sttLang)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, sttLang)
                    putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, false)
                    putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 10)
                    putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                    putExtra(RecognizerIntent.EXTRA_CONFIDENCE_SCORES, true)
                }

                hasReceivedReadyOrError = false
                isListening = true
                speechRecognizer?.startListening(intent)
                mainHandler.postDelayed(readyWatchdog, 1600L)
            } catch (e: Exception) {
                Log.e(TAG, "Error starting voice recognition: ${e.message}")
                com.gmscreen.accessible.util.AppLogger.e(TAG, "startListening exception -> fallback", e)
                mainHandler.removeCallbacks(readyWatchdog)
                isListening = false
                listener.onFallbackSpeechDialog(sttLang)
            }
        }
    }

    fun stopListening() {
        mainHandler.post {
            mainHandler.removeCallbacks(readyWatchdog)
            try {
                speechRecognizer?.stopListening()
            } catch (e: Exception) {
                Log.e(TAG, "Error stopping voice recognition: ${e.message}")
            }
            isListening = false
        }
    }

    fun destroy() {
        mainHandler.post {
            mainHandler.removeCallbacks(readyWatchdog)
            try {
                speechRecognizer?.destroy()
                speechRecognizer = null
            } catch (e: Exception) {
                Log.e(TAG, "Error destroying speech recognizer: ${e.message}")
            }
            isListening = false
        }
    }

    override fun onReadyForSpeech(params: Bundle?) {
        hasReceivedReadyOrError = true
        mainHandler.removeCallbacks(readyWatchdog)
        listener.onReady()
    }

    override fun onBeginningOfSpeech() {
        hasReceivedReadyOrError = true
        mainHandler.removeCallbacks(readyWatchdog)
        listener.onListening()
    }

    override fun onRmsChanged(rmsdB: Float) {
        listener.onRmsChanged(rmsdB)
    }

    override fun onBufferReceived(buffer: ByteArray?) {}

    override fun onEndOfSpeech() {
        hasReceivedReadyOrError = true
        mainHandler.removeCallbacks(readyWatchdog)
        isListening = false
    }

    override fun onError(error: Int) {
        hasReceivedReadyOrError = true
        mainHandler.removeCallbacks(readyWatchdog)
        isListening = false
        com.gmscreen.accessible.util.AppLogger.w(TAG, "SpeechRecognizer onError code=$error")
        val partial = latestPartialMatch?.trim()
        if ((error == SpeechRecognizer.ERROR_NO_MATCH || error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT) && !partial.isNullOrBlank()) {
            listener.onResults(listOf(partial))
            return
        }
        val elapsedMs = android.os.SystemClock.elapsedRealtime() - listenStartElapsedMs
        val fastFailureInForeignLocale =
            (error == SpeechRecognizer.ERROR_NO_MATCH || error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT) &&
                I18n.currentLang() != I18n.LANG_FA &&
                elapsedMs < 1500L
        // For service/client/network/unsupported language errors (or rapid EN/AR failure), fall back to Google speech dialog
        if (fastFailureInForeignLocale ||
            (error != SpeechRecognizer.ERROR_NO_MATCH &&
                error != SpeechRecognizer.ERROR_SPEECH_TIMEOUT &&
                error != SpeechRecognizer.ERROR_AUDIO &&
                error != SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS)
        ) {
            listener.onFallbackSpeechDialog(speechLocaleTag())
            return
        }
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
        val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION) ?: arrayListOf()
        val partial = latestPartialMatch?.trim()
        if (matches.isNotEmpty()) {
            listener.onResults(matches)
        } else if (!partial.isNullOrBlank()) {
            listener.onResults(listOf(partial))
        } else {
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
