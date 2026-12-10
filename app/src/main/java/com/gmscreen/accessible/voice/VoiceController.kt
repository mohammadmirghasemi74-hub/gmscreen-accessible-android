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

    private var speechRecognizer: SpeechRecognizer? = null
    private var isListening: Boolean = false
    private var hasReceivedReadyOrError: Boolean = false
    private val mainHandler = Handler(Looper.getMainLooper())
    private var audioManager: AudioManager? = null
    private var audioFocusRequest: AudioFocusRequest? = null
    private val readyWatchdog = Runnable {
        if (isListening && !hasReceivedReadyOrError) {
            Log.w(TAG, "SpeechRecognizer did not respond within timeout; falling back to system dialog")
            isListening = false
            abandonAudioFocus()
            listener.onFallbackSpeechDialog(speechLocaleTag())
        }
    }

    companion object {
        private const val TAG = "VoiceController"
    }

    fun isCurrentlyListening(): Boolean = isListening

    private fun speechLocaleTag(): String {
        return when (I18n.currentLang()) {
            I18n.LANG_EN -> "en-US"
            I18n.LANG_AR -> "ar-SA"
            else -> "fa-IR"
        }
    }

    private fun requestAudioFocus() {
        try {
            if (audioManager == null) {
                audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            }
            audioManager?.let { am ->
                if (am.isMicrophoneMute) {
                    am.isMicrophoneMute = false
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    val playbackAttributes = AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANCE_ACCESSIBILITY)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                    val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_EXCLUSIVE)
                        .setAudioAttributes(playbackAttributes)
                        .setAcceptsDelayedFocusGain(false)
                        .setOnAudioFocusChangeListener { /* no-op */ }
                        .build()
                    audioFocusRequest = request
                    am.requestAudioFocus(request)
                } else {
                    @Suppress("DEPRECATION")
                    am.requestAudioFocus(
                        { /* no-op */ },
                        AudioManager.STREAM_MUSIC,
                        AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_EXCLUSIVE
                    )
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Audio focus request notice: ${e.message}")
        }
    }

    private fun abandonAudioFocus() {
        try {
            audioManager?.let { am ->
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    audioFocusRequest?.let { am.abandonAudioFocusRequest(it) }
                    audioFocusRequest = null
                } else {
                    @Suppress("DEPRECATION")
                    am.abandonAudioFocus { /* no-op */ }
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Audio focus release notice: ${e.message}")
        }
    }

    fun startListening() {
        mainHandler.post {
            val sttLang = speechLocaleTag()
            if (!SpeechRecognizer.isRecognitionAvailable(context)) {
                Log.w(TAG, "SpeechRecognizer service unavailable; requesting dialog fallback")
                listener.onFallbackSpeechDialog(sttLang)
                return@post
            }
            try {
                mainHandler.removeCallbacks(readyWatchdog)
                try {
                    speechRecognizer?.destroy()
                } catch (_: Exception) {}
                speechRecognizer = null

                requestAudioFocus()

                speechRecognizer = SpeechRecognizer.createSpeechRecognizer(context)
                speechRecognizer?.setRecognitionListener(this)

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

                hasReceivedReadyOrError = false
                isListening = true
                speechRecognizer?.startListening(intent)
                mainHandler.postDelayed(readyWatchdog, 2500L)
            } catch (e: Exception) {
                Log.e(TAG, "Error starting voice recognition: ${e.message}")
                mainHandler.removeCallbacks(readyWatchdog)
                isListening = false
                abandonAudioFocus()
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
            abandonAudioFocus()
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
            abandonAudioFocus()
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
        abandonAudioFocus()
    }

    override fun onError(error: Int) {
        hasReceivedReadyOrError = true
        mainHandler.removeCallbacks(readyWatchdog)
        isListening = false
        abandonAudioFocus()
        if (error == SpeechRecognizer.ERROR_CLIENT) {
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
        abandonAudioFocus()
        val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION) ?: arrayListOf()
        if (matches.isNotEmpty()) {
            listener.onResults(matches)
        } else {
            listener.onError(I18n.tr("فرمانی شناسایی نشد", "No command recognized", "لم يتم التعرف على أي أمر"))
        }
    }

    override fun onPartialResults(partialResults: Bundle?) {}

    override fun onEvent(eventType: Int, params: Bundle?) {}
}
