package com.gmscreen.accessible

import android.app.Activity
import android.app.Application
import android.os.Bundle
import com.gmscreen.accessible.data.StbRepository
import com.gmscreen.accessible.util.AppConfig
import com.gmscreen.accessible.util.AppLogger

class GMScreenApplication : Application() {

    lateinit var appConfig: AppConfig
        private set

    lateinit var repository: StbRepository
        private set

    var isAppInForeground: Boolean = false
        private set

    var isBackgroundModePinned: Boolean = false
    var isUiRecreating: Boolean = false
    var hasAnnouncedChannelsIntroInSession: Boolean = false
    var hasAutoSelectedSatInSession: Boolean = false
    var hasAnnouncedConnectionInSession: Boolean = false
    var pendingTabAfterRecreate: Int = -1

    override fun onCreate() {
        super.onCreate()
        instance = this

        registerActivityLifecycleCallbacks(object : ActivityLifecycleCallbacks {
            private var resumedActivities = 0
            override fun onActivityResumed(activity: Activity) {
                resumedActivities++
                val wasForeground = isAppInForeground
                isAppInForeground = true
                if (isUiRecreating) {
                    isUiRecreating = false
                    return
                }
                if (!wasForeground) {
                    isBackgroundModePinned = false
                    val isRec = com.gmscreen.accessible.player.StreamRecorderManager.isRecording ||
                        repository.isStbRecording.value
                    if (!isRec && com.gmscreen.accessible.service.GMScreenBackgroundService.isServiceRunning) {
                        com.gmscreen.accessible.service.GMScreenBackgroundService.stopBackgroundOnly(this@GMScreenApplication)
                    } else {
                        com.gmscreen.accessible.service.GMScreenBackgroundService.updateServiceNotificationIfRunning()
                    }
                }
            }
            override fun onActivityPaused(activity: Activity) {
                resumedActivities--
                if (resumedActivities <= 0) {
                    resumedActivities = 0
                    if (isUiRecreating) {
                        return
                    }
                    if (isAppInForeground) {
                        isAppInForeground = false
                        val needBgService = isBackgroundModePinned ||
                            com.gmscreen.accessible.player.AudioStreamPlayer.isStreaming ||
                            com.gmscreen.accessible.player.StreamRecorderManager.isRecording ||
                            repository.isStbRecording.value
                        if (needBgService) {
                            if (!com.gmscreen.accessible.service.GMScreenBackgroundService.isServiceRunning) {
                                com.gmscreen.accessible.service.GMScreenBackgroundService.startService(this@GMScreenApplication)
                            } else {
                                com.gmscreen.accessible.service.GMScreenBackgroundService.updateServiceNotificationIfRunning()
                            }
                        }
                    }
                }
            }
            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {}
            override fun onActivityStarted(activity: Activity) {}
            override fun onActivityStopped(activity: Activity) {}
            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) {}
            override fun onActivityDestroyed(activity: Activity) {}
        })

        val defaultHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                AppLogger.e("FATAL_CRASH", "Unhandled crash on thread ${thread.name}: ${throwable.message}", throwable)
            } catch (_: Exception) {}
            defaultHandler?.uncaughtException(thread, throwable)
        }

        appConfig = AppConfig(this)
        com.gmscreen.accessible.util.ThemeHelper.applyNightMode(appConfig.appTheme)
        com.gmscreen.accessible.util.I18n.applyAppLocales(appConfig.appLanguage)
        repository = StbRepository(this)
        com.gmscreen.accessible.util.TtsHelper.init(this)
        AppLogger.i("App", "GMScreen Studio Application started (v2.4.0)")
    }

    companion object {
        lateinit var instance: GMScreenApplication
            private set
    }
}
