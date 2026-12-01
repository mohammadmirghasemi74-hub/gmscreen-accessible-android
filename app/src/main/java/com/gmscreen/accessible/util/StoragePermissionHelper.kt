package com.gmscreen.accessible.util

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import android.widget.Toast
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import java.lang.ref.WeakReference

/**
 * Runtime storage permission helper for phone audio/video recording.
 * Ensures the user is prompted for storage access on first recording attempt
 * on Android 6-10 (WRITE_EXTERNAL_STORAGE) and Android 11+ (MANAGE_EXTERNAL_STORAGE).
 */
object StoragePermissionHelper {

    const val REQ_CODE_STORAGE = 9042
    private var pendingCallback: WeakReference<(() -> Unit)>? = null

    fun hasStoragePermission(context: Context): Boolean {
        return when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> {
                val hasMediaAudio = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.READ_MEDIA_AUDIO
                ) == PackageManager.PERMISSION_GRANTED
                val hasMediaVideo = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.READ_MEDIA_VIDEO
                ) == PackageManager.PERMISSION_GRANTED
                Environment.isExternalStorageManager() && hasMediaAudio && hasMediaVideo
            }
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.R -> {
                Environment.isExternalStorageManager()
            }
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.M -> {
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.WRITE_EXTERNAL_STORAGE
                ) == PackageManager.PERMISSION_GRANTED
            }
            else -> true
        }
    }

    /**
     * Checks storage permission; if granted, invokes [onGranted] immediately.
     * Otherwise prompts the user with an accessible explanation and opens the system permission flow.
     */
    fun ensureStoragePermissionForRecording(context: Context, onGranted: () -> Unit) {
        if (hasStoragePermission(context)) {
            onGranted()
            return
        }

        val appConfig = com.gmscreen.accessible.GMScreenApplication.instance.appConfig
        if (appConfig.hasAskedStoragePermission) {
            onGranted()
            return
        }
        appConfig.hasAskedStoragePermission = true

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && context is Activity) {
            val needMedia = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.READ_MEDIA_AUDIO
            ) != PackageManager.PERMISSION_GRANTED || ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.READ_MEDIA_VIDEO
            ) != PackageManager.PERMISSION_GRANTED
            if (needMedia) {
                pendingCallback = WeakReference(onGranted)
                ActivityCompat.requestPermissions(
                    context,
                    arrayOf(
                        Manifest.permission.READ_MEDIA_AUDIO,
                        Manifest.permission.READ_MEDIA_VIDEO
                    ),
                    REQ_CODE_STORAGE
                )
                return
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            MaterialAlertDialogBuilder(context)
                .setTitle("دسترسی به حافظه گوشی")
                .setMessage(
                    "برای ذخیره فایل‌های ضبط‌شده صوتی و تصویری در حافظه گوشی (پوشه GMScreen)، " +
                        "دسترسی مدیریت فایل‌ها لازم است.\n\n" +
                        "لطفاً در صفحه بعد گزینه «اجازه دسترسی برای مدیریت همه فایل‌ها» را فعال کنید و سپس به برنامه برگردید."
                )
                .setPositiveButton("اعطای دسترسی") { _, _ ->
                    try {
                        val intent = Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION).apply {
                            data = Uri.parse("package:${context.packageName}")
                        }
                        context.startActivity(intent)
                    } catch (_: Exception) {
                        try {
                            context.startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
                        } catch (_: Exception) {
                            Toast.makeText(
                                context,
                                "امکان باز کردن تنظیمات دسترسی حافظه وجود ندارد",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    }
                }
                .setNeutralButton("ذخیره در پوشه داخلی برنامه") { _, _ ->
                    onGranted()
                }
                .setNegativeButton("انصراف", null)
                .show()
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && context is Activity) {
            MaterialAlertDialogBuilder(context)
                .setTitle("دسترسی به حافظه گوشی")
                .setMessage("برای ضبط و ذخیره فایل‌ها روی حافظه گوشی، لطفاً دسترسی به حافظه دستگاه را تایید کنید.")
                .setPositiveButton("تایید و اعطای دسترسی") { _, _ ->
                    pendingCallback = WeakReference(onGranted)
                    ActivityCompat.requestPermissions(
                        context,
                        arrayOf(
                            Manifest.permission.WRITE_EXTERNAL_STORAGE,
                            Manifest.permission.READ_EXTERNAL_STORAGE
                        ),
                        REQ_CODE_STORAGE
                    )
                }
                .setNegativeButton("انصراف", null)
                .show()
        } else {
            onGranted()
        }
    }

    fun handlePermissionResult(context: Context, requestCode: Int, grantResults: IntArray) {
        if (requestCode != REQ_CODE_STORAGE) return
        val granted = grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED
        val cb = pendingCallback?.get()
        pendingCallback = null
        if (granted) {
            cb?.invoke()
        } else {
            Toast.makeText(
                context,
                "بدون دسترسی حافظه، امکان ذخیره در پوشه GMScreen وجود ندارد",
                Toast.LENGTH_LONG
            ).show()
        }
    }
}
