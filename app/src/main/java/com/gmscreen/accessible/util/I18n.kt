package com.gmscreen.accessible.util

import android.app.Activity
import android.content.Context
import android.content.res.Configuration
import android.view.View
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import com.gmscreen.accessible.GMScreenApplication
import java.util.Locale

object I18n {

    const val LANG_EN = "en"
    const val LANG_AR = "ar"
    const val LANG_FA = "fa"

    fun currentLang(): String {
        return try {
            val v = GMScreenApplication.instance.appConfig.appLanguage.lowercase().trim()
            if (v in setOf(LANG_EN, LANG_AR, LANG_FA)) v else LANG_EN
        } catch (_: Exception) {
            LANG_EN
        }
    }

    fun isEn(): Boolean = currentLang() == LANG_EN
    fun isAr(): Boolean = currentLang() == LANG_AR
    fun isFa(): Boolean = currentLang() == LANG_FA
    fun isRtl(): Boolean = isAr() || isFa()

    fun tr(fa: String, en: String, ar: String): String {
        return when (currentLang()) {
            LANG_EN -> en
            LANG_AR -> ar
            else -> fa
        }
    }

    fun t(faKey: String): String {
        return when (currentLang()) {
            LANG_EN -> I18nEn.MAP[faKey] ?: faKey
            LANG_AR -> I18nAr.MAP[faKey] ?: faKey
            else -> faKey
        }
    }

    /**
     * Positional-argument safe formatter using {0}, {1}, ... placeholders.
     * Avoids String.format '%' exceptions inside localized percentage messages.
     */
    fun f(faTemplate: String, vararg args: Any?): String {
        var out = t(faTemplate)
        for (i in args.indices) {
            out = out.replace("{$i}", args[i]?.toString() ?: "")
        }
        return out
    }

    fun helpAsset(baseName: String): String {
        return when (currentLang()) {
            LANG_EN -> "${baseName}_en.htm"
            LANG_AR -> "${baseName}_ar.htm"
            else -> "${baseName}.htm"
        }
    }

    fun localeFor(lang: String = currentLang()): Locale {
        return when (lang) {
            LANG_AR -> Locale("ar")
            LANG_FA -> Locale("fa")
            else -> Locale.US
        }
    }

    fun wrapContext(base: Context): Context {
        val lang = currentLang()
        val loc = localeFor(lang)
        Locale.setDefault(loc)
        val cfg = Configuration(base.resources.configuration)
        cfg.setLocale(loc)
        cfg.setLayoutDirection(loc)
        return base.createConfigurationContext(cfg)
    }

    fun applyAppLocales(lang: String = currentLang()) {
        val loc = localeFor(lang)
        Locale.setDefault(loc)
        try {
            // Let wrapContext exclusively manage localized resources across API 24-36 without AppCompat per-app locale cache race
            AppCompatDelegate.setApplicationLocales(LocaleListCompat.getEmptyLocaleList())
        } catch (_: Exception) {}
        try {
            val app = GMScreenApplication.instance
            val cfg = Configuration(app.resources.configuration)
            cfg.setLocale(loc)
            cfg.setLayoutDirection(loc)
            @Suppress("DEPRECATION")
            app.resources.updateConfiguration(cfg, app.resources.displayMetrics)
        } catch (_: Exception) {}
    }

    fun applyDirection(activity: Activity) {
        val dir = if (isRtl()) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
        activity.window.decorView.layoutDirection = dir
    }

    fun applyDirection(dialog: android.app.Dialog?) {
        val dir = if (isRtl()) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
        dialog?.window?.decorView?.layoutDirection = dir
    }

    fun applyDirection(view: View?) {
        val dir = if (isRtl()) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
        view?.layoutDirection = dir
    }

    fun setLanguageAndApply(activity: Activity?, newLang: String, targetTabIndex: Int = -1) {
        val clean = if (newLang in setOf(LANG_EN, LANG_AR, LANG_FA)) newLang else LANG_EN
        val app = GMScreenApplication.instance
        app.appConfig.appLanguage = clean
        app.isUiRecreating = true
        if (targetTabIndex >= 0) {
            app.pendingTabAfterRecreate = targetTabIndex
        }
        TtsHelper.updateLanguage(clean)
        applyAppLocales(clean)
        activity?.let {
            applyDirection(it)
            it.recreate()
        }
    }
}
