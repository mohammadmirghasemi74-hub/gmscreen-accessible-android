package com.gmscreen.accessible.ui

import com.gmscreen.accessible.util.I18n
import android.content.Context
import android.content.pm.ActivityInfo
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.net.Uri
import android.content.res.ColorStateList
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.annotation.OptIn
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.google.android.material.button.MaterialButton
import com.gmscreen.accessible.GMScreenApplication
import com.gmscreen.accessible.R
import com.gmscreen.accessible.player.StreamRecorderManager
import com.gmscreen.accessible.util.AccessibilityHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(UnstableApi::class)
class VideoPlayerActivity : AppCompatActivity(), Player.Listener, StreamRecorderManager.StreamStateListener {

    private lateinit var playerView: PlayerView
    private lateinit var topControlsOverlay: android.view.View
    private lateinit var btnClosePlayer: MaterialButton
    private lateinit var btnToggleRecordInPlayer: MaterialButton

    private val overlayHandler = android.os.Handler(android.os.Looper.getMainLooper())
    private val hideOverlayRunnable = Runnable {
        if (!isFinishing && !isDestroyed && ::topControlsOverlay.isInitialized && appConfig.videoLandscapeOrientation) {
            topControlsOverlay.animate().alpha(0f).setDuration(250L).withEndAction {
                if (!isFinishing && !isDestroyed) {
                    topControlsOverlay.visibility = android.view.View.GONE
                }
            }.start()
            hideSystemUi()
        }
    }

    private var exoPlayer: ExoPlayer? = null
    private var channelName: String = I18n.t("شبکه")
    private var serviceId: String = ""

    private val repository get() = GMScreenApplication.instance.repository
    private val appConfig get() = GMScreenApplication.instance.appConfig

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(com.gmscreen.accessible.util.I18n.wrapContext(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        com.gmscreen.accessible.util.ThemeHelper.applyNightMode()
        super.onCreate(savedInstanceState)
        com.gmscreen.accessible.util.I18n.applyDirection(this)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        // Make true immersive edge-to-edge fullscreen
        androidx.core.view.WindowCompat.setDecorFitsSystemWindows(window, false)
        hideSystemUi()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }

        // Set orientation based on user configuration
        requestedOrientation = if (appConfig.videoLandscapeOrientation) {
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        } else {
            ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        }

        setContentView(R.layout.activity_video_player)

        playerView = findViewById(R.id.playerViewFullscreen)
        topControlsOverlay = findViewById(R.id.topControlsOverlay)
        playerView.resizeMode = if (appConfig.videoLandscapeOrientation) {
            AspectRatioFrameLayout.RESIZE_MODE_FILL
        } else {
            AspectRatioFrameLayout.RESIZE_MODE_FIT
        }
        btnClosePlayer = findViewById(R.id.btnClosePlayer)
        btnToggleRecordInPlayer = findViewById(R.id.btnToggleRecordInPlayer)

        if (appConfig.videoLandscapeOrientation) {
            scheduleHideControlsOverlay(3000L)
            playerView.isClickable = true
            playerView.setOnClickListener {
                if (topControlsOverlay.visibility == android.view.View.VISIBLE) {
                    overlayHandler.removeCallbacks(hideOverlayRunnable)
                    topControlsOverlay.visibility = android.view.View.GONE
                } else {
                    topControlsOverlay.alpha = 1f
                    topControlsOverlay.visibility = android.view.View.VISIBLE
                    scheduleHideControlsOverlay(4000L)
                }
                hideSystemUi()
            }
        }

        channelName = intent.getStringExtra("EXTRA_CHANNEL_NAME") ?: I18n.t("شبکه")
        serviceId = intent.getStringExtra("EXTRA_SERVICE_ID") ?: ""

        btnClosePlayer.setOnClickListener {
            AccessibilityHelper.announce(playerView, I18n.t("بستن پخش‌کننده"))
            finish()
        }

        val welcomeMsg = I18n.f("پخش ویدیویی تمام‌صفحه شبکه {0} فعال شد", channelName)
        AccessibilityHelper.announce(btnClosePlayer, welcomeMsg)

        setupRecordButton()
        StreamRecorderManager.addListener(this)

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                finish()
            }
        })

        initExoPlayer()
        startPlayback()
    }

    private fun hideSystemUi() {
        val windowInsetsController = androidx.core.view.WindowCompat.getInsetsController(window, window.decorView)
        windowInsetsController.systemBarsBehavior = androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        windowInsetsController.hide(androidx.core.view.WindowInsetsCompat.Type.systemBars())
    }

    private fun scheduleHideControlsOverlay(delayMs: Long) {
        overlayHandler.removeCallbacks(hideOverlayRunnable)
        overlayHandler.postDelayed(hideOverlayRunnable, delayMs)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            hideSystemUi()
        }
    }

    private fun setupRecordButton() {
        val isCurrentlyRec = StreamRecorderManager.isRecording && StreamRecorderManager.currentChannel?.serviceId == serviceId
        updateRecordButtonUi(isCurrentlyRec)

        btnToggleRecordInPlayer.setOnClickListener {
            toggleRecording()
        }
    }

    private fun toggleRecording() {
        val channel = repository.channels.value.find { it.serviceId == serviceId }
        val ip = repository.connectedIp.value
        if (channel == null || ip.isBlank()) {
            Toast.makeText(this, I18n.t("مشخصات شبکه جهت ضبط یافت نشد"), Toast.LENGTH_SHORT).show()
            return
        }

        if (StreamRecorderManager.isRecording) {
            lifecycleScope.launch(Dispatchers.IO) {
                val file = StreamRecorderManager.stopRecording()
                withContext(Dispatchers.Main) {
                    updateRecordButtonUi(false)
                    val msg = I18n.f("ضبط ویدیو متوقف و با موفقیت ذخیره شد: {0}", file?.name ?: "")
                    AccessibilityHelper.announce(playerView, msg)
                    Toast.makeText(this@VideoPlayerActivity, msg, Toast.LENGTH_LONG).show()
                }
            }
        } else {
            com.gmscreen.accessible.util.StoragePermissionHelper.ensureStoragePermissionForRecording(this) {
                lifecycleScope.launch(Dispatchers.IO) {
                    val file = StreamRecorderManager.startRecording(
                        this@VideoPlayerActivity,
                        repository.client,
                        ip,
                        channel,
                        isAudioOnly = false
                    )
                    withContext(Dispatchers.Main) {
                        if (file != null) {
                            updateRecordButtonUi(true)
                            val msg = I18n.f("ضبط همزمان ویدیویی شبکه {0} روی گوشی آغاز شد", channel.serviceName)
                            AccessibilityHelper.announce(playerView, msg)
                            Toast.makeText(this@VideoPlayerActivity, msg, Toast.LENGTH_SHORT).show()
                        } else {
                            Toast.makeText(this@VideoPlayerActivity, I18n.t("خطا در شروع ضبط همزمان"), Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            }
        }
    }

    private fun updateRecordButtonUi(isRecording: Boolean) {
        if (isRecording) {
            btnToggleRecordInPlayer.text = I18n.t("■ توقف ضبط")
            btnToggleRecordInPlayer.contentDescription = I18n.t("توقف ضبط تصویری گوشی")
            btnToggleRecordInPlayer.backgroundTintList = ColorStateList.valueOf(Color.parseColor("#CCB71C1C"))
            btnToggleRecordInPlayer.alpha = 0.9f
        } else {
            val vidFmt = appConfig.videoRecFormat.uppercase()
            btnToggleRecordInPlayer.text = I18n.f("● ضبط ({0})", vidFmt)
            btnToggleRecordInPlayer.contentDescription = I18n.f("شروع ضبط ویدیویی با فرمت {0} بر روی حافظه گوشی", vidFmt)
            btnToggleRecordInPlayer.backgroundTintList = ColorStateList.valueOf(Color.parseColor("#66000000"))
            btnToggleRecordInPlayer.alpha = 0.65f
        }
    }

    private fun initExoPlayer() {
        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
            .build()

        exoPlayer = ExoPlayer.Builder(this)
            .setAudioAttributes(audioAttributes, true)
            .build()
            .apply {
                addListener(this@VideoPlayerActivity)
                playWhenReady = true
            }
        playerView.player = exoPlayer
    }

    private fun startPlayback() {
        val ip = repository.connectedIp.value
        val channel = repository.channels.value.find { it.serviceId == serviceId }
        if (ip.isBlank() || channel == null) {
            AccessibilityHelper.announce(playerView, I18n.t("خطا در یافتن مشخصات شبکه"))
            return
        }

        lifecycleScope.launch(Dispatchers.IO) {
            val isAlreadyStreamingSameChannel = StreamRecorderManager.isStreaming && StreamRecorderManager.currentChannel?.serviceId == channel.serviceId
            if (!isAlreadyStreamingSameChannel) {
                StreamRecorderManager.stopStream(keepRecording = false)
                kotlinx.coroutines.delay(250)
                repository.switchChannel(channel)
                kotlinx.coroutines.delay(300)
            }

            val httpUrl = StreamRecorderManager.startStream(
                this@VideoPlayerActivity,
                repository.client,
                ip,
                channel
            )

            withContext(Dispatchers.Main) {
                if (!isFinishing && httpUrl != null) {
                    val mediaItem = MediaItem.fromUri(Uri.parse(httpUrl))
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && appConfig.separateAudioToBluetooth) {
                        try {
                            val audioManager = getSystemService(Context.AUDIO_SERVICE) as? AudioManager
                            val devices = audioManager?.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
                            val btDevice = devices?.firstOrNull {
                                it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP || it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO
                            }
                            if (btDevice != null) {
                                exoPlayer?.setPreferredAudioDevice(btDevice)
                            }
                        } catch (_: Exception) {}
                    }
                    exoPlayer?.apply {
                        setMediaItem(mediaItem)
                        prepare()
                        play()
                    }
                } else if (!isFinishing) {
                    AccessibilityHelper.announce(playerView, I18n.t("خطا در برقراری ارتباط استریم با رسیور"))
                }
            }
        }
    }

    override fun onPlaybackStateChanged(playbackState: Int) {
        when (playbackState) {
            Player.STATE_BUFFERING -> {}
            Player.STATE_READY -> {
                AccessibilityHelper.announce(playerView, I18n.f("پخش زنده {0} فعال است", channelName))
            }
            Player.STATE_ENDED -> {
                finish()
            }
            Player.STATE_IDLE -> {}
        }
    }

    override fun onPlayerError(error: PlaybackException) {
        AccessibilityHelper.announce(playerView, I18n.t("خطا در پخش تصویر یا صدای شبکه"))
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        com.gmscreen.accessible.util.StoragePermissionHelper.handlePermissionResult(this, requestCode, grantResults)
    }

    override fun onStreamingStarted(httpUrl: String) {}
    override fun onStreamingStopped() {}
    override fun onRecordingProgress(bytesWritten: Long) {}
    override fun onError(error: String) {}
    override fun onRecordingStarted(file: java.io.File) {
        runOnUiThread {
            if (!isFinishing && !isDestroyed) {
                val isCurrentlyRec = StreamRecorderManager.isRecording && StreamRecorderManager.currentChannel?.serviceId == serviceId
                updateRecordButtonUi(isCurrentlyRec)
            }
        }
    }
    override fun onRecordingStopped(file: java.io.File, totalBytes: Long) {
        runOnUiThread {
            if (!isFinishing && !isDestroyed) {
                updateRecordButtonUi(false)
            }
        }
    }

    override fun onDestroy() {
        overlayHandler.removeCallbacks(hideOverlayRunnable)
        super.onDestroy()
        StreamRecorderManager.removeListener(this)
        exoPlayer?.removeListener(this)
        exoPlayer?.stop()
        exoPlayer?.release()
        exoPlayer = null
        playerView.player = null
        StreamRecorderManager.stopPlayback()
    }
}
