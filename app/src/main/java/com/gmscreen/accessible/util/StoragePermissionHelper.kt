package com.gmscreen.accessible.util

import com.gmscreen.accessible.util.I18n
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
import com.gmscreen.accessible.GMScreenApplication
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import java.lang.ref.WeakReference

/**
 * Runtime storage & media permission helper across Android 8 (API 26) through Android 17+ (API 37+).
 * - Android 8-10 (API 26-29): WRITE_EXTERNAL_STORAGE + READ_EXTERNAL_STORAGE
 * - Android 11-12 (API 30-32): READ_EXTERNAL_STORAGE + MANAGE_EXTERNAL_STORAGE
 * - Android 13-17+ (API 33-37+): READ_MEDIA_AUDIO + READ_MEDIA_VIDEO + MANAGE_EXTERNAL_STORAGE
 * Prompts cleanly once per missing permission stage without breaking or skipping All Files access.
 */
object StoragePermissionHelper {

    const val REQ_CODE_STORAGE = 9042
    private var pendingCallback: WeakReference<(() -> Unit)>? = null

    fun hasMediaRuntimePermission(context: Context): Boolean {
        return when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> {
                val hasAudio = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.READ_MEDIA_AUDIO
                ) == PackageManager.PERMISSION_GRANTED
                val hasVideo = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.READ_MEDIA_VIDEO
                ) == PackageManager.PERMISSION_GRANTED
                hasAudio && hasVideo
            }
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.R -> {
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.READ_EXTERNAL_STORAGE
                ) == PackageManager.PERMISSION_GRANTED
            }
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.M -> {
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.WRITE_EXTERNAL_STORAGE
                ) == PackageManager.PERMISSION_GRANTED &&
                    ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.READ_EXTERNAL_STORAGE
                    ) == PackageManager.PERMISSION_GRANTED
            }
            else -> true
        }
    }

    fun hasAllFilesAccess(): Boolean {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.R || Environment.isExternalStorageManager()
    }

    fun hasStoragePermission(context: Context): Boolean {
        return hasMediaRuntimePermission(context) && hasAllFilesAccess()
    }

    fun ensureStoragePermissionForRecording(context: Context, onGranted: () -> Unit) {
        if (hasStoragePermission(context)) {
            onGranted()
            return
        }

        val appConfig = GMScreenApplication.instance.appConfig

        // Step 1: Request runtime media/storage permission (Android 6-17+)
        if (!hasMediaRuntimePermission(context) && !appConfig.hasAskedStoragePermission && context is Activity) {
            appConfig.hasAskedStoragePermission = true
            pendingCallback = WeakReference(onGranted)

            val perms = when {
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> arrayOf(
                    Manifest.permission.READ_MEDIA_AUDIO,
                    Manifest.permission.READ_MEDIA_VIDEO
                )
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.R -> arrayOf(
                    Manifest.permission.READ_EXTERNAL_STORAGE
                )
                else -> arrayOf(
                    Manifest.permission.WRITE_EXTERNAL_STORAGE,
                    Manifest.permission.READ_EXTERNAL_STORAGE
                )
            }

            MaterialAlertDialogBuilder(context)
                .setTitle(I18n._("مجوز دسترسی به فایل‌ها و رسانه"))
                .setMessage(I18n._("برای ضبط، ذخیره و نمایش فایل‌های صوتی و تصویری روی حافظه گوشی، لطفاً دسترسی به فایل‌ها و رسانه را تایید کنید."))
                .setPositiveButton(I18n._("تایید و اعطای دسترسی")) { _, _ ->
                    ActivityCompat.requestPermissions(context, perms, REQ_CODE_STORAGE)
                }
                .setNegativeButton(I18n._("انصراف")) { _, _ ->
                    pendingCallback = null
                }
                .show()
            return
        }

        // Step 2: Request MANAGE_EXTERNAL_STORAGE on Android 11-17+ for /sdcard/GMScreen access
        if (!hasAllFilesAccess() && !appConfig.hasAskedAllFilesPermission) {
            appConfig.hasAskedAllFilesPermission = true
            MaterialAlertDialogBuilder(context)
                .setTitle(I18n._("دسترسی مدیریت فایل‌های گوشی (پوشه GMScreen)"))
                .setMessage(
                    I18n._("برای ذخیره و دسترسی مستقیم به فایل‌ها در پوشه عمومی GMScreen در حافظه گوشی، ") +
                        I18n._("لطفاً در صفحه بعد گزینه «اجازه دسترسی برای مدیریت همه فایل‌ها» را روشن کنید و سپس برگردید.")
                )
                .setPositiveButton(I18n._("باز کردن تنظیمات دسترسی")) { _, _ ->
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
                                I18n._("امکان باز کردن تنظیمات دسترسی حافظه وجود ندارد"),
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    }
                }
                .setNeutralButton(I18n._("ادامه در پوشه داخلی برنامه")) { _, _ ->
                    onGranted()
                }
                .setNegativeButton(I18n._("انصراف"), null)
                .show()
            return
        }

        // Already prompted once previously: proceed cleanly (uses /sdcard/GMScreen if granted, else internal app dir)
        onGranted()
    }

    fun handlePermissionResult(context: Context, requestCode: Int, grantResults: IntArray) {
        if (requestCode != REQ_CODE_STORAGE) return
        val cb = pendingCallback?.get()
        pendingCallback = null

        val allGranted = grantResults.isNotEmpty() && grantResults.all { it == PackageManager.PERMISSION_GRANTED }
        if (allGranted) {
            if (cb != null) {
                if (!hasAllFilesAccess() && !GMScreenApplication.instance.appConfig.hasAskedAllFilesPermission) {
                    ensureStoragePermissionForRecording(context, cb)
                } else {
                    cb.invoke()
                }
            }
        } else {
            Toast.makeText(
                context,
                I18n._("بدون مجوز رسانه، دسترسی به پوشه عمومی GMScreen محدود است؛ از پوشه داخلی برنامه استفاده می‌شود"),
                Toast.LENGTH_LONG
            ).show()
            cb?.let {
                if (!hasAllFilesAccess() && !GMScreenApplication.instance.appConfig.hasAskedAllFilesPermission) {
                    ensureStoragePermissionForRecording(context, it)
                } else {
                    it.invoke()
                }
            }
        }
    }
}
