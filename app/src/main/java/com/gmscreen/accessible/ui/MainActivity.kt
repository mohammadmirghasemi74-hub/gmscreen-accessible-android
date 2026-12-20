package com.gmscreen.accessible.ui

import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import com.gmscreen.accessible.util.AppLogger
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.Fragment
import androidx.viewpager2.adapter.FragmentStateAdapter
import androidx.viewpager2.widget.ViewPager2
import androidx.lifecycle.lifecycleScope
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.gmscreen.accessible.GMScreenApplication
import com.gmscreen.accessible.R
import com.gmscreen.accessible.data.StbRepository
import com.gmscreen.accessible.ui.fragment.BackupFragment
import com.gmscreen.accessible.ui.fragment.ChannelsFragment
import com.gmscreen.accessible.ui.fragment.ConnectionFragment
import com.gmscreen.accessible.ui.fragment.RecordFragment
import com.gmscreen.accessible.ui.fragment.RemoteFragment
import com.gmscreen.accessible.ui.fragment.SettingsFragment
import com.gmscreen.accessible.ui.fragment.VoiceFragment
import com.gmscreen.accessible.util.AccessibilityHelper
import com.gmscreen.accessible.util.I18n
import com.gmscreen.accessible.util.ThemeHelper
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    private lateinit var btnActiveTab: MaterialButton
    private lateinit var btnQuickAccess: MaterialButton
    private lateinit var viewPager: ViewPager2
    private var pillConnStatus: LinearLayout? = null
    private var dotConnPulse: View? = null
    private var txtConnPill: TextView? = null
    private var pillMediaStatus: LinearLayout? = null
    private var txtMediaPill: TextView? = null
    private var btnThemeCyclePill: TextView? = null
    private var pulseAnimator: ObjectAnimator? = null

    private val tabTitles: List<String>
        get() = listOf(
            getString(R.string.tab_connection),
            getString(R.string.tab_channels),
            getString(R.string.tab_remote),
            getString(R.string.tab_record),
            getString(R.string.tab_voice),
            getString(R.string.tab_settings),
            getString(R.string.tab_backup)
        )

    companion object {
        var activeInstance: MainActivity? = null
            private set
    }

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(I18n.wrapContext(newBase))
    }

    private var autoRotateObserver: android.database.ContentObserver? = null

    private fun applyRotationPolicy() {
        val sysAutoRotate = try {
            Settings.System.getInt(contentResolver, Settings.System.ACCELEROMETER_ROTATION, 0) == 1
        } catch (_: Exception) {
            false
        }
        val targetOrientation = if (sysAutoRotate) {
            android.content.pm.ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        } else {
            android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        }
        if (requestedOrientation != targetOrientation) {
            requestedOrientation = targetOrientation
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        ThemeHelper.applyNightMode()
        super.onCreate(savedInstanceState)
        applyRotationPolicy()
        try {
            val obs = object : android.database.ContentObserver(android.os.Handler(android.os.Looper.getMainLooper())) {
                override fun onChange(selfChange: Boolean) {
                    applyRotationPolicy()
                }
            }
            contentResolver.registerContentObserver(
                Settings.System.getUriFor(Settings.System.ACCELEROMETER_ROTATION),
                false,
                obs
            )
            autoRotateObserver = obs
        } catch (_: Exception) {}
        activeInstance = this
        I18n.applyAppLocales()
        I18n.applyDirection(this)
        setTitle(getString(R.string.app_name))
        setContentView(R.layout.activity_main)
        ThemeHelper.applyToActivity(this)

        com.gmscreen.accessible.util.TtsHelper.init(this)
        com.gmscreen.accessible.voice.VoiceCustomizationManager.init(this)

        btnActiveTab = findViewById(R.id.btnActiveTab)
        btnQuickAccess = findViewById(R.id.btnQuickAccess)
        viewPager = findViewById(R.id.viewPager)
        pillConnStatus = findViewById(R.id.pillConnStatus)
        dotConnPulse = findViewById(R.id.dotConnPulse)
        txtConnPill = findViewById(R.id.txtConnPill)
        pillMediaStatus = findViewById(R.id.pillMediaStatus)
        txtMediaPill = findViewById(R.id.txtMediaPill)
        btnThemeCyclePill = findViewById(R.id.btnThemeCyclePill)

        setupStudioHeaderTelemetry()
        setupViewPager()
        setupTabSelectorDialog()
        setupStatusAnnouncer()
        setupQuickAccess()
        setupBackPressedHandler()
        observeReconnectEvents()

        checkAndRequestNotificationPermission()
    }

    private fun setupStudioHeaderTelemetry() {
        btnThemeCyclePill?.let { btn ->
            val updateThemeLabel = {
                btn.text = when (ThemeHelper.currentTheme()) {
                    ThemeHelper.THEME_LIGHT -> I18n.tr("☀ روشن", "☀ Light", "☀ نهاري")
                    ThemeHelper.THEME_OLED -> "◐ OLED"
                    else -> I18n.tr("🌙 تیره", "🌙 Dark", "🌙 ليلي")
                }
            }
            updateThemeLabel()
            btn.setOnClickListener {
                GMScreenApplication.instance.isUiRecreating = true
                GMScreenApplication.instance.pendingTabAfterRecreate = viewPager.currentItem
                ThemeHelper.cycleTheme()
                recreate()
            }
        }

        dotConnPulse?.let { dot ->
            pulseAnimator = ObjectAnimator.ofFloat(dot, "alpha", 1f, 0.35f).apply {
                duration = 950L
                repeatCount = ValueAnimator.INFINITE
                repeatMode = ValueAnimator.REVERSE
                start()
            }
        }

        val repo = GMScreenApplication.instance.repository
        lifecycleScope.launch {
            repo.isConnected.collect { refreshHeaderPills() }
        }
        lifecycleScope.launch {
            repo.isStbRecording.collect { refreshHeaderPills() }
        }
        lifecycleScope.launch {
            repo.deviceModel.collect { refreshHeaderPills() }
        }
    }

    fun refreshHeaderPills() {
        val repo = GMScreenApplication.instance.repository
        val isConn = repo.isConnected.value
        val model = repo.deviceModel.value
        val isRec = com.gmscreen.accessible.player.StreamRecorderManager.isRecording || repo.isStbRecording.value
        val isPlay = com.gmscreen.accessible.player.AudioStreamPlayer.isPlaying

        if (isConn) {
            pillConnStatus?.setBackgroundResource(R.drawable.pill_status_live)
            txtConnPill?.text = if (model.isNotBlank()) model.take(14) else I18n.tr("متصل", "Connected", "متصل")
            txtConnPill?.setTextColor(resources.getColor(R.color.accent_green, null))
        } else {
            pillConnStatus?.setBackgroundResource(R.drawable.pill_status_idle)
            txtConnPill?.text = I18n.tr("آفلاین", "Offline", "غير متصل")
            txtConnPill?.setTextColor(resources.getColor(R.color.text_secondary, null))
        }

        if (isRec) {
            pillMediaStatus?.visibility = View.VISIBLE
            pillMediaStatus?.setBackgroundResource(R.drawable.pill_status_rec)
            txtMediaPill?.text = "● REC"
            txtMediaPill?.setTextColor(resources.getColor(R.color.accent_red, null))
        } else if (isPlay) {
            pillMediaStatus?.visibility = View.VISIBLE
            pillMediaStatus?.setBackgroundResource(R.drawable.pill_status_live)
            txtMediaPill?.text = "● LIVE"
            txtMediaPill?.setTextColor(resources.getColor(R.color.accent_green, null))
        } else {
            pillMediaStatus?.visibility = View.GONE
        }
    }

    private val requestNotificationPermission = registerForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        AppLogger.i("MainActivity", "POST_NOTIFICATIONS granted: $isGranted")
    }

    private fun checkAndRequestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (androidx.core.content.ContextCompat.checkSelfPermission(
                    this,
                    android.Manifest.permission.POST_NOTIFICATIONS
                ) != android.content.pm.PackageManager.PERMISSION_GRANTED
            ) {
                requestNotificationPermission.launch(android.Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    private fun setupBackPressedHandler() {
        onBackPressedDispatcher.addCallback(this, object : androidx.activity.OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                showExitConfirmationDialog()
            }
        })
    }

    private fun showExitConfirmationDialog() {
        MaterialAlertDialogBuilder(this)
            .setTitle(I18n.t("خروج از برنامه یا اجرا در پس‌زمینه"))
            .setMessage(I18n.t("آیا می‌خواهید برنامه برای اجرای زمان‌بندی‌های ضبط و اعلام صوتی تغییر کانال‌ها در پس‌زمینه فعال بماند، یا به طور کامل بسته شود؟"))
            .setPositiveButton(I18n.t("اجرا در پس‌زمینه (فعال ماندن)")) { _, _ ->
                GMScreenApplication.instance.isBackgroundModePinned = true
                com.gmscreen.accessible.service.GMScreenBackgroundService.startService(this)
                val msg = I18n.t("برنامه در پس‌زمینه فعال باقی ماند")
                AccessibilityHelper.announce(btnActiveTab, msg)
                android.widget.Toast.makeText(this, msg, android.widget.Toast.LENGTH_SHORT).show()
                moveTaskToBack(true)
            }
            .setNegativeButton(I18n.t("خروج کامل از برنامه")) { _, _ ->
                com.gmscreen.accessible.service.GMScreenBackgroundService.markExiting()
                com.gmscreen.accessible.player.AudioStreamPlayer.stop()
                com.gmscreen.accessible.player.StreamRecorderManager.flushAndCloseRecordingSync()
                com.gmscreen.accessible.player.StreamRecorderManager.stopStream(false)
                com.gmscreen.accessible.util.TtsHelper.stop()
                GMScreenApplication.instance.repository.forceDisconnectFast()
                com.gmscreen.accessible.service.GMScreenBackgroundService.cancelAllNotificationsAndStop(this)
                finishAffinity()
                android.os.Process.killProcess(android.os.Process.myPid())
            }
            .setNeutralButton(I18n.t("انصراف"), null)
            .show()
    }

    override fun onDestroy() {
        autoRotateObserver?.let {
            try { contentResolver.unregisterContentObserver(it) } catch (_: Exception) {}
        }
        autoRotateObserver = null
        pulseAnimator?.cancel()
        super.onDestroy()
        if (activeInstance == this) {
            activeInstance = null
        }
    }

    private fun observeReconnectEvents() {
        val repository = GMScreenApplication.instance.repository
        lifecycleScope.launch {
            repository.reconnectEvent.collect { event ->
                when (event) {
                    is StbRepository.ReconnectEvent.Attempting -> {
                        if (GMScreenApplication.instance.appConfig.soundCuesEnabled) {
                            AccessibilityHelper.playDisconnectSoundCue()
                        }
                        val msg = I18n.t("ارتباط با رسیور قطع شد. در حال تلاش برای اتصال هوشمند مجدد...")
                        AccessibilityHelper.announce(btnActiveTab, msg)
                        AccessibilityHelper.vibrateWarning(this@MainActivity)
                    }
                    is StbRepository.ReconnectEvent.Reconnected -> {
                        val msg = I18n.t("اتصال به رسیور مجدداً برقرار شد")
                        AccessibilityHelper.announce(btnActiveTab, msg)
                        AccessibilityHelper.vibrateSuccess(this@MainActivity)
                        if (GMScreenApplication.instance.appConfig.soundCuesEnabled) {
                            AccessibilityHelper.playSoundCue()
                        }
                    }
                    is StbRepository.ReconnectEvent.Failed -> {
                        if (GMScreenApplication.instance.appConfig.soundCuesEnabled) {
                            AccessibilityHelper.playDisconnectSoundCue()
                        }
                        val msg = I18n.t("برنامه نتوانست مجدداً به رسیور متصل شود؛ بازگشت به صفحه اتصال")
                        AccessibilityHelper.announce(btnActiveTab, msg)
                        AccessibilityHelper.vibrateWarning(this@MainActivity)
                        switchToTab(0)
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        applyRotationPolicy()
        I18n.applyAppLocales()
        I18n.applyDirection(this)
        updateQuickAccessVisibility()
        if (com.gmscreen.accessible.util.RecordingsDialogHelper.shouldReopenOnResume) {
            com.gmscreen.accessible.util.RecordingsDialogHelper.shouldReopenOnResume = false
            com.gmscreen.accessible.util.RecordingsDialogHelper.reopenLastPlayedFolder(this)
        }
    }

    private fun setupQuickAccess() {
        updateQuickAccessVisibility()
        btnQuickAccess.setOnClickListener {
            com.gmscreen.accessible.ui.dialog.QuickAccessDialog.show(this)
        }
    }

    fun updateQuickAccessVisibility() {
        val enabled = GMScreenApplication.instance.appConfig.quickAccessEnabled
        btnQuickAccess.visibility = if (enabled) android.view.View.VISIBLE else android.view.View.GONE
    }

    private fun setupViewPager() {
        val fragments: List<Fragment> = listOf(
            ConnectionFragment(),
            ChannelsFragment(),
            RemoteFragment(),
            RecordFragment(),
            VoiceFragment(),
            SettingsFragment(),
            BackupFragment()
        )

        val pagerAdapter = object : FragmentStateAdapter(this) {
            override fun getItemCount(): Int = fragments.size
            override fun createFragment(position: Int): Fragment = fragments[position]
        }

        viewPager.adapter = pagerAdapter
        viewPager.offscreenPageLimit = 6 // Keep all tabs alive to maintain state and zero lag

        viewPager.registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
            override fun onPageSelected(position: Int) {
                super.onPageSelected(position)
                updateActiveTabUi(position)
            }
        })

        val restoreTab = GMScreenApplication.instance.pendingTabAfterRecreate
        GMScreenApplication.instance.pendingTabAfterRecreate = -1
        if (restoreTab in fragments.indices) {
            viewPager.setCurrentItem(restoreTab, false)
            updateActiveTabUi(restoreTab)
        } else {
            updateActiveTabUi(0)
        }
    }

    private fun setupTabSelectorDialog() {
        btnActiveTab.setOnClickListener {
            val currentIndex = viewPager.currentItem
            MaterialAlertDialogBuilder(this)
                .setTitle(getString(R.string.dialog_select_tab_title))
                .setSingleChoiceItems(tabTitles.toTypedArray(), currentIndex) { dialog, which ->
                    switchToTab(which)
                    dialog.dismiss()
                }
                .setNegativeButton(I18n.t("انصراف"), null)
                .show()
        }
    }

    fun switchToTab(position: Int) {
        if (position in tabTitles.indices) {
            viewPager.setCurrentItem(position, true)
            updateActiveTabUi(position)
            val title = tabTitles[position]
            AccessibilityHelper.announce(btnActiveTab, I18n.f("انتقال به سربرگ {0}", title))
        }
    }

    private fun setupStatusAnnouncer() {
        btnActiveTab.setOnLongClickListener {
            com.gmscreen.accessible.util.StatusHelper.announceStatus(
                this,
                GMScreenApplication.instance.repository,
                btnActiveTab
            )
            true
        }

        androidx.core.view.ViewCompat.addAccessibilityAction(
            btnActiveTab,
            I18n.t("خواندن گزارش وضعیت رسیور و برنامه")
        ) { _, _ ->
            com.gmscreen.accessible.util.StatusHelper.announceStatus(
                this,
                GMScreenApplication.instance.repository,
                btnActiveTab
            )
            true
        }
    }

    private fun updateActiveTabUi(position: Int) {
        val title = tabTitles.getOrElse(position) { I18n.t("سربرگ") }
        val buttonText = I18n.f("سربرگ فعال: {0} (برای تغییر کلیک کنید)", title)
        btnActiveTab.text = buttonText
        btnActiveTab.contentDescription = I18n.f("سربرگ فعال: {0}. برای تغییر سربرگ دو بار ضربه بزنید. برای شنیدن گزارش وضعیت رسیور و ضبط، لمس طولانی کنید.", title)
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        com.gmscreen.accessible.util.StoragePermissionHelper.handlePermissionResult(this, requestCode, grantResults)
    }
}
