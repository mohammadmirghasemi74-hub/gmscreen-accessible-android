package com.gmscreen.accessible.service

import com.gmscreen.accessible.util.I18n
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import com.gmscreen.accessible.GMScreenApplication
import com.gmscreen.accessible.R
import com.gmscreen.accessible.data.StbRepository
import com.gmscreen.accessible.data.model.Channel
import com.gmscreen.accessible.player.AudioStreamPlayer
import com.gmscreen.accessible.player.StreamRecorderManager
import com.gmscreen.accessible.protocol.RcuKey
import com.gmscreen.accessible.ui.MainActivity
import com.gmscreen.accessible.util.AccessibilityHelper
import com.gmscreen.accessible.util.AppLogger
import com.gmscreen.accessible.util.TtsHelper

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class GMScreenBackgroundService : Service(), StreamRecorderManager.StreamStateListener {

    private val serviceScope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private var lastObservedPid: String? = null
    private var phoneRecTickerJob: Job? = null
    private var stbRecTickerJob: Job? = null
    private var stbRecStartTimeMs: Long = 0L
    private var stbRecChannelName: String = ""

    companion object {
        const val CHANNEL_ID = "gmscreen_bg_channel"
        const val REC_CHANNEL_ID = "gmscreen_rec_channel"
        const val NOTIFICATION_ID = 1001
        const val REC_NOTIFICATION_ID = 2001
        const val STB_REC_NOTIFICATION_ID = 2002
        const val REC_DONE_NOTIFICATION_ID = 2003
        const val STB_REC_DONE_NOTIFICATION_ID = 2004

        const val ACTION_START = "com.gmscreen.accessible.action.START_BG_SERVICE"
        const val ACTION_STOP = "com.gmscreen.accessible.action.STOP_BG_SERVICE"
        const val ACTION_AUDIO_TOGGLE = "com.gmscreen.accessible.action.AUDIO_TOGGLE"
        const val ACTION_AUDIO_STOP = "com.gmscreen.accessible.action.AUDIO_STOP"
        const val ACTION_STOP_PHONE_REC = "com.gmscreen.accessible.action.STOP_PHONE_REC"
        const val ACTION_STOP_STB_REC = "com.gmscreen.accessible.action.STOP_STB_REC"

        @Volatile
        var isServiceRunning = false
            private set

        @Volatile
        private var isAudioStreaming = false
        @Volatile
        private var audioPlayingChannel: Channel? = null
        @Volatile
        private var isAudioPlaying = false

        private var activeServiceInstance: GMScreenBackgroundService? = null

        fun updateServiceNotificationIfRunning() {
            if (isServiceRunning) {
                activeServiceInstance?.updateServiceNotification()
            }
        }

        fun startService(context: Context) {
            val intent = Intent(context, GMScreenBackgroundService::class.java).apply {
                action = ACTION_START
            }
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            } catch (e: Exception) {
                AppLogger.e("GMScreenBackgroundService", "Failed to start service: ${e.message}")
            }
        }

        fun stopService(context: Context) {
            val intent = Intent(context, GMScreenBackgroundService::class.java).apply {
                action = ACTION_STOP
            }
            try {
                context.stopService(intent)
            } catch (_: Exception) {}
        }

        fun stopBackgroundOnly(context: Context) {
            try {
                activeServiceInstance?.let { svc ->
                    svc.stopForeground(STOP_FOREGROUND_REMOVE)
                    svc.stopSelf()
                }
            } catch (_: Exception) {}
        }

        fun updateAudioPlaybackState(isPlaying: Boolean, channel: Channel?) {
            isAudioPlaying = isPlaying
            isAudioStreaming = (channel != null)
            audioPlayingChannel = channel
            activeServiceInstance?.updateServiceNotification()
        }

        @Volatile
        private var pendingStbRecording: Boolean = false
        @Volatile
        private var pendingStbChannelName: String = ""
        @Volatile
        private var isAppExiting: Boolean = false

        fun markExiting() {
            isAppExiting = true
        }

        fun cancelAllNotificationsAndStop(context: Context) {
            isAppExiting = true
            try {
                activeServiceInstance?.let { svc ->
                    svc.phoneRecTickerJob?.cancel()
                    svc.stbRecTickerJob?.cancel()
                    svc.stopForeground(STOP_FOREGROUND_REMOVE)
                    svc.stopSelf()
                }
            } catch (_: Exception) {}
            try {
                val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                nm?.cancel(NOTIFICATION_ID)
                nm?.cancel(REC_NOTIFICATION_ID)
                nm?.cancel(STB_REC_NOTIFICATION_ID)
                nm?.cancel(REC_DONE_NOTIFICATION_ID)
                nm?.cancel(STB_REC_DONE_NOTIFICATION_ID)
                nm?.cancelAll()
            } catch (_: Exception) {}
        }

        fun notifyStbRecordingState(isRecording: Boolean, channelName: String) {
            pendingStbRecording = isRecording
            pendingStbChannelName = channelName
            val svc = activeServiceInstance
            if (svc != null) {
                svc.handleStbRecordingState(isRecording, channelName)
            } else if (isRecording) {
                startService(GMScreenApplication.instance)
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        isAppExiting = false
        isServiceRunning = true
        activeServiceInstance = this

        TtsHelper.init(applicationContext)
        createNotificationChannels()
        startForegroundWithNotification()

        StreamRecorderManager.addListener(this)
        if (StreamRecorderManager.isRecording && StreamRecorderManager.currentRecordingFile != null) {
            onRecordingStarted(StreamRecorderManager.currentRecordingFile!!)
        }
        if (pendingStbRecording) {
            handleStbRecordingState(true, pendingStbChannelName)
        }
        observeChannelChanges()
        observeReconnectEvents()

        AppLogger.i("GMScreenBackgroundService", "Background foreground service created and active")
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                markExiting()
                AudioStreamPlayer.stop()
                StreamRecorderManager.flushAndCloseRecordingSync()
                StreamRecorderManager.stopStream(false)
                TtsHelper.stop()
                try {
                    GMScreenApplication.instance.repository.disconnect()
                } catch (_: Exception) {}
                cancelAllNotificationsAndStop(this)
                MainActivity.activeInstance?.finishAffinity()
                android.os.Process.killProcess(android.os.Process.myPid())
                return START_NOT_STICKY
            }
            ACTION_AUDIO_TOGGLE -> {
                AudioStreamPlayer.togglePlayPause()
                updateServiceNotification()
            }
            ACTION_AUDIO_STOP -> {
                AudioStreamPlayer.stop()
                updateServiceNotification()
            }
            ACTION_STOP_PHONE_REC -> {
                serviceScope.launch(Dispatchers.IO) {
                    StreamRecorderManager.stopRecording()
                }
            }
            ACTION_STOP_STB_REC -> {
                serviceScope.launch(Dispatchers.IO) {
                    val repo = GMScreenApplication.instance.repository
                    repo.sendRcuKey(RcuKey.STOP)
                    delay(800)
                    repo.sendRcuKey(RcuKey.OK)
                    delay(500)
                    repo.sendRcuKey(RcuKey.EXIT)
                    withContext(Dispatchers.Main) {
                        handleStbRecordingState(false, stbRecChannelName)
                    }
                }
            }
            ACTION_START -> {
                updateServiceNotification()
            }
        }
        return START_STICKY
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java) ?: return

            // 1. Ongoing background service channel (Low importance, silent)
            val bgChannel = NotificationChannel(
                CHANNEL_ID,
                I18n.t("سرویس پس‌زمینه GMScreen"),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = I18n.t("پایش ارتباط با رسیور، اجرای زمان‌بندی‌ها و اعلام صوتی کانال‌ها")
                setShowBadge(false)
            }
            manager.createNotificationChannel(bgChannel)

            // 2. High priority notification channel for recording alerts (Heads-up)
            val recChannel = NotificationChannel(
                REC_CHANNEL_ID,
                I18n.t("اعلان‌های مهم ضبط GMScreen"),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = I18n.t("نمایش شروع و پایان ضبط‌های زنده در بالای گوشی")
                setShowBadge(true)
                enableVibration(true)
            }
            manager.createNotificationChannel(recChannel)
        }
    }

    private fun buildServiceNotification(): Notification {
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pOpenIntent = PendingIntent.getActivity(
            this,
            0,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0)
        )

        val stopAppIntent = Intent(this, GMScreenBackgroundService::class.java).apply {
            action = ACTION_STOP
        }
        val pStopAppIntent = PendingIntent.getService(
            this,
            1,
            stopAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0)
        )

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentIntent(pOpenIntent)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)

        // Show audio media controls ONLY when app is in background AND notification settings allow it
        val cfg = GMScreenApplication.instance.appConfig
        if (isAudioStreaming && audioPlayingChannel != null && !GMScreenApplication.instance.isAppInForeground &&
            cfg.notificationsMasterEnabled && cfg.notifBackgroundAudioControlsEnabled
        ) {
            val ch = audioPlayingChannel!!
            builder.setContentTitle(I18n.f("در حال پخش صوتی: {0}", ch.serviceName))
            builder.setContentText(if (isAudioPlaying) I18n.t("در حال پخش زنده صوتی") else I18n.t("پخش متوقف موقت (Pause)"))

            val toggleIntent = Intent(this, GMScreenBackgroundService::class.java).apply {
                action = ACTION_AUDIO_TOGGLE
            }
            val pToggleIntent = PendingIntent.getService(
                this,
                2,
                toggleIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0)
            )

            val stopAudioIntent = Intent(this, GMScreenBackgroundService::class.java).apply {
                action = ACTION_AUDIO_STOP
            }
            val pStopAudioIntent = PendingIntent.getService(
                this,
                3,
                stopAudioIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0)
            )

            val playPauseTitle = if (isAudioPlaying) I18n.t("توقف موقت") else I18n.t("ادامه پخش")
            val playPauseIcon = if (isAudioPlaying) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play

            builder.addAction(playPauseIcon, playPauseTitle, pToggleIntent)
            builder.addAction(android.R.drawable.ic_menu_close_clear_cancel, I18n.t("بستن پخش صوتی"), pStopAudioIntent)
            builder.setStyle(
                androidx.media.app.NotificationCompat.MediaStyle()
                    .setShowActionsInCompactView(0, 1)
            )
        } else if (GMScreenApplication.instance.isAppInForeground) {
            builder.setContentTitle(I18n.t("GMScreen فعال است"))
            builder.setContentText(I18n.t("در حال ضبط زنده — برای توقف از اعلان ضبط استفاده کنید"))
        } else {
            val currCh = GMScreenApplication.instance.repository.currentChannel.value
            val statusText = if (currCh != null) {
                val type = if (currCh.isRadio) I18n.t("رادیو") else I18n.t("شبکه")
                I18n.f("کانال فعلی: {0} {1}", type, currCh.serviceName)
            } else {
                I18n.t("پایش کانال‌ها و زمان‌بندی‌های ضبط در پس‌زمینه فعال است")
            }
            builder.setContentTitle(I18n.t("GMScreen در پس‌زمینه فعال است"))
            builder.setContentText(statusText)
            builder.addAction(android.R.drawable.ic_menu_close_clear_cancel, I18n.t("خروج کامل"), pStopAppIntent)
        }

        return builder.build()
    }

    private fun startForegroundWithNotification() {
        val notification = buildServiceNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            var types = ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val hasMic = androidx.core.content.ContextCompat.checkSelfPermission(
                    this,
                    android.Manifest.permission.RECORD_AUDIO
                ) == android.content.pm.PackageManager.PERMISSION_GRANTED
                if (hasMic) {
                    types = types or ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
                }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                types = types or ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            }
            try {
                startForeground(NOTIFICATION_ID, notification, types)
            } catch (e: SecurityException) {
                AppLogger.w("GMScreenBackgroundService", "Fallback FGS without microphone: ${e.message}")
                val fallbackTypes = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE or ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
                } else {
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE
                }
                startForeground(NOTIFICATION_ID, notification, fallbackTypes)
            }
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    fun updateServiceNotification() {
        val notification = buildServiceNotification()
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        manager?.notify(NOTIFICATION_ID, notification)
    }

    private fun observeChannelChanges() {
        val repository = GMScreenApplication.instance.repository
        serviceScope.launch {
            repository.currentChannel.collectLatest { ch ->
                if (ch != null && ch.serviceId.isNotBlank()) {
                    if (ch.serviceId != lastObservedPid) {
                        val isInitial = (lastObservedPid == null)
                        lastObservedPid = ch.serviceId

                        val type = if (ch.isRadio) I18n.t("رادیو") else I18n.t("شبکه")
                        val numStr = if (ch.realChannelNum > 0) I18n.f("شماره {0}", ch.realChannelNum) else ""
                        val channelStr = "$type ${ch.serviceName} $numStr".trim()
                        updateServiceNotification()

                        // Only announce via TTS if the app is in the background.
                        // When in foreground, ChannelsFragment handles the TalkBack screen reader announcement!
                        if (!isInitial && !GMScreenApplication.instance.isAppInForeground) {
                            AppLogger.i("GMScreenBackgroundService", "Announcing channel in background: $channelStr")
                            TtsHelper.speak(channelStr, interrupt = true)

                            if (GMScreenApplication.instance.appConfig.backgroundAnnounceEpg) {
                                serviceScope.launch(Dispatchers.IO) {
                                    try {
                                        // Wait 1200ms for STB tuner transponder lock & EIT table parsing
                                        delay(1200)
                                        var epgData = repository.getEpg(ch.serviceId)
                                        var (cur, nxt) = com.gmscreen.accessible.util.EpgHelper.extractCurrentAndNextEvent(epgData)
                                        if (cur == null && nxt == null) {
                                            // Retry once after 1000ms if STB hadn't populated EPG yet
                                            delay(1000)
                                            epgData = repository.getEpg(ch.serviceId)
                                            val pair = com.gmscreen.accessible.util.EpgHelper.extractCurrentAndNextEvent(epgData)
                                            cur = pair.first
                                            nxt = pair.second
                                        }
                                        val epgMsg = com.gmscreen.accessible.util.EpgHelper.buildEpgAnnouncement(
                                            cur,
                                            nxt,
                                            GMScreenApplication.instance.appConfig.epgAnnounceDetail
                                        )
                                        if (!epgMsg.isNullOrBlank() && !GMScreenApplication.instance.isAppInForeground) {
                                            TtsHelper.speak(epgMsg, interrupt = false)
                                        }
                                    } catch (_: Exception) {}
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private fun observeReconnectEvents() {
        val repository = GMScreenApplication.instance.repository
        serviceScope.launch {
            repository.reconnectEvent.collect { event ->
                val inBg = !GMScreenApplication.instance.isAppInForeground
                when (event) {
                    is StbRepository.ReconnectEvent.Attempting -> {
                        if (inBg) {
                            TtsHelper.speak(I18n.t("ارتباط با رسیور قطع شد. در حال تلاش برای اتصال هوشمند مجدد..."), interrupt = true)
                            if (GMScreenApplication.instance.appConfig.soundCuesEnabled) {
                                AccessibilityHelper.playDisconnectSoundCue()
                            }
                        }
                    }
                    is StbRepository.ReconnectEvent.Reconnected -> {
                        if (inBg) {
                            TtsHelper.speak(I18n.t("اتصال به رسیور مجدداً برقرار شد"), interrupt = true)
                            if (GMScreenApplication.instance.appConfig.soundCuesEnabled) {
                                AccessibilityHelper.playSoundCue()
                            }
                        }
                        updateServiceNotification()
                    }
                    is StbRepository.ReconnectEvent.Failed -> {
                        if (inBg) {
                            TtsHelper.speak(I18n.t("برنامه نتوانست مجدداً به رسیور متصل شود"), interrupt = true)
                            if (GMScreenApplication.instance.appConfig.soundCuesEnabled) {
                                AccessibilityHelper.playDisconnectSoundCue()
                            }
                        }
                    }
                }
            }
        }
    }

    // --- High Priority Recording Notifications & Announcements ---

    override fun onRecordingStarted(file: File) {
        if (isAppExiting) return
        val cfg = GMScreenApplication.instance.appConfig
        val chName = StreamRecorderManager.currentChannel?.serviceName ?: I18n.t("شبکه")
        val isAudio = StreamRecorderManager.isRecordingAudioOnly
        val typeLabel = if (isAudio) I18n.t("صوتی") else I18n.t("تصویری")
        val msg = I18n.f("ضبط {0} شبکه {1} روی گوشی آغاز شد", typeLabel, chName)
        if (!GMScreenApplication.instance.isAppInForeground) {
            TtsHelper.speak(msg, interrupt = true)
        }

        val showNotif = cfg.notificationsMasterEnabled &&
            (if (isAudio) cfg.notifPhoneAudioStartEnabled else cfg.notifPhoneVideoStartEnabled)

        phoneRecTickerJob?.cancel()
        if (!showNotif) return
        phoneRecTickerJob = serviceScope.launch {
            while (StreamRecorderManager.isRecording && !isAppExiting) {
                val elapsed = StreamRecorderManager.recordingElapsedSeconds
                val timeStr = String.format(java.util.Locale.US, "%02d:%02d", elapsed / 60, elapsed % 60)
                val durStr = StreamRecorderManager.formatDurationPersian(elapsed)
                showRecordingTopNotification(
                    notifId = REC_NOTIFICATION_ID,
                    title = I18n.f("در حال ضبط {0} روی گوشی — {1}", typeLabel, timeStr),
                    content = I18n.f("شبکه {0} (زمان سپری‌شده: {1})", chName, durStr),
                    stopAction = ACTION_STOP_PHONE_REC,
                    stopReqCode = 21
                )
                delay(1000L)
            }
        }
    }

    override fun onRecordingStopped(file: File, totalBytes: Long) {
        phoneRecTickerJob?.cancel()
        phoneRecTickerJob = null
        cancelNotification(REC_NOTIFICATION_ID)
        if (isAppExiting) return

        val cfg = GMScreenApplication.instance.appConfig
        val chName = StreamRecorderManager.currentChannel?.serviceName ?: I18n.t("شبکه")
        val isAudio = StreamRecorderManager.isRecordingAudioOnly
        val typeLabel = if (isAudio) I18n.t("صوتی") else I18n.t("تصویری")
        val durStr = StreamRecorderManager.formatDurationPersian(StreamRecorderManager.lastRecordingDurationSeconds)
        val mb = String.format(java.util.Locale.US, "%.1f", totalBytes / (1024.0 * 1024.0))
        val msg = I18n.f("ضبط {0} شبکه {1} روی گوشی پایان یافت و با مدت {2} و حجم {3} مگابایت ذخیره شد", typeLabel, chName, durStr, mb)
        if (!GMScreenApplication.instance.isAppInForeground) {
            TtsHelper.speak(msg, interrupt = true)
        }

        val showEndNotif = cfg.notificationsMasterEnabled &&
            (if (isAudio) cfg.notifPhoneAudioEndEnabled else cfg.notifPhoneVideoEndEnabled)
        if (showEndNotif) {
            showRecordingCompletedNotification(
                notifId = REC_DONE_NOTIFICATION_ID,
                title = I18n.f("ضبط {0} روی گوشی به پایان رسید", typeLabel),
                content = I18n.f("شبکه {0} — مدت: {1}، حجم: {2} مگابایت", chName, durStr, mb)
            )
        }
        stopIfIdleInForeground()
    }

    override fun onStreamingStarted(httpUrl: String) {}
    override fun onStreamingStopped() {}
    override fun onRecordingProgress(bytesWritten: Long) {}
    override fun onError(error: String) {}

    fun handleStbRecordingState(isRecording: Boolean, channelName: String) {
        pendingStbRecording = isRecording
        pendingStbChannelName = channelName
        GMScreenApplication.instance.repository.setStbRecording(isRecording, channelName)
        if (isAppExiting) {
            stbRecTickerJob?.cancel()
            cancelNotification(STB_REC_NOTIFICATION_ID)
            return
        }
        val cfg = GMScreenApplication.instance.appConfig
        if (isRecording) {
            stbRecStartTimeMs = System.currentTimeMillis()
            stbRecChannelName = channelName
            val msg = I18n.f("ضبط شبکه {0} روی فلش رسیور آغاز شد", channelName)
            if (!GMScreenApplication.instance.isAppInForeground) {
                TtsHelper.speak(msg, interrupt = true)
            }

            stbRecTickerJob?.cancel()
            if (!cfg.notificationsMasterEnabled || !cfg.notifStbStartEnabled) return
            stbRecTickerJob = serviceScope.launch {
                while (stbRecStartTimeMs > 0L && !isAppExiting) {
                    val elapsed = ((System.currentTimeMillis() - stbRecStartTimeMs) / 1000L).toInt().coerceAtLeast(0)
                    val timeStr = String.format(java.util.Locale.US, "%02d:%02d", elapsed / 60, elapsed % 60)
                    val durStr = StreamRecorderManager.formatDurationPersian(elapsed)
                    showRecordingTopNotification(
                        notifId = STB_REC_NOTIFICATION_ID,
                        title = I18n.f("در حال ضبط روی فلش رسیور — {0}", timeStr),
                        content = I18n.f("شبکه {0} (زمان سپری‌شده: {1})", channelName, durStr),
                        stopAction = ACTION_STOP_STB_REC,
                        stopReqCode = 22
                    )
                    delay(1000L)
                }
            }
        } else {
            stbRecTickerJob?.cancel()
            stbRecTickerJob = null
            cancelNotification(STB_REC_NOTIFICATION_ID)

            val elapsed = if (stbRecStartTimeMs > 0L) {
                ((System.currentTimeMillis() - stbRecStartTimeMs) / 1000L).toInt().coerceAtLeast(0)
            } else 0
            stbRecStartTimeMs = 0L
            val effectiveName = channelName.ifBlank { stbRecChannelName }.ifBlank { I18n.t("شبکه") }
            val durStr = StreamRecorderManager.formatDurationPersian(elapsed)

            val msg = I18n.t("ضبط روی فلش رسیور متوقف شد")
            if (!GMScreenApplication.instance.isAppInForeground) {
                TtsHelper.speak(msg, interrupt = true)
            }

            if (cfg.notificationsMasterEnabled && cfg.notifStbEndEnabled) {
                val content = if (elapsed > 0) I18n.f("شبکه {0} — مدت: {1}", effectiveName, durStr) else I18n.f("شبکه {0}", effectiveName)
                showRecordingCompletedNotification(
                    notifId = STB_REC_DONE_NOTIFICATION_ID,
                    title = I18n.t("ضبط روی فلش رسیور به پایان رسید"),
                    content = content
                )
            }
            stopIfIdleInForeground()
        }
    }

    private fun stopIfIdleInForeground() {
        val app = GMScreenApplication.instance
        if (app.isAppInForeground && !app.isBackgroundModePinned &&
            !StreamRecorderManager.isRecording && !app.repository.isStbRecording.value
        ) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    private fun showRecordingTopNotification(
        notifId: Int,
        title: String,
        content: String,
        stopAction: String,
        stopReqCode: Int
    ) {
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pOpenIntent = PendingIntent.getActivity(
            this,
            notifId,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0)
        )

        val stopIntent = Intent(this, GMScreenBackgroundService::class.java).apply {
            action = stopAction
        }
        val pStopIntent = PendingIntent.getService(
            this,
            stopReqCode,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0)
        )

        val notif = NotificationCompat.Builder(this, REC_CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(content)
            .setContentIntent(pOpenIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .addAction(android.R.drawable.ic_media_pause, I18n.t("توقف ضبط"), pStopIntent)
            .setStyle(
                androidx.media.app.NotificationCompat.MediaStyle()
                    .setShowActionsInCompactView(0)
            )
            .build()

        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        manager?.notify(notifId, notif)
    }

    private fun showRecordingCompletedNotification(notifId: Int, title: String, content: String) {
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pOpenIntent = PendingIntent.getActivity(
            this,
            notifId,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0)
        )

        val notif = NotificationCompat.Builder(this, REC_CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(content)
            .setContentIntent(pOpenIntent)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()

        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        manager?.notify(notifId, notif)
    }

    private fun cancelNotification(notifId: Int) {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        manager?.cancel(notifId)
    }

    override fun onDestroy() {
        super.onDestroy()
        isServiceRunning = false
        activeServiceInstance = null

        phoneRecTickerJob?.cancel()
        stbRecTickerJob?.cancel()
        StreamRecorderManager.removeListener(this)
        serviceScope.cancel()
        AppLogger.i("GMScreenBackgroundService", "Background foreground service destroyed")
    }
}
