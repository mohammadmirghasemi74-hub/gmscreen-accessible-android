package com.gmscreen.accessible.util

import android.app.Activity
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.view.View
import android.view.ViewGroup
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.ContextCompat
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.gmscreen.accessible.GMScreenApplication
import com.gmscreen.accessible.R

object ThemeHelper {

    const val THEME_DARK = "dark"
    const val THEME_LIGHT = "light"
    const val THEME_OLED = "oled"

    private val NEUTRAL_DARK_HEX = setOf(
        0xFF0B0E17.toInt(), 0xFF0B0F19.toInt(), 0xFF0F1420.toInt(), 0xFF0F1624.toInt(),
        0xFF111420.toInt(), 0xFF121824.toInt(), 0xFF131B2C.toInt(), 0xFF131D2D.toInt(),
        0xFF132338.toInt(), 0xFF151926.toInt(), 0xFF162234.toInt(), 0xFF172635.toInt(),
        0xFF192438.toInt(), 0xFF1A2333.toInt(), 0xFF1D273B.toInt(), 0xFF1E2436.toInt(),
        0xFF1E293B.toInt(), 0xFF1F2937.toInt(), 0xFF1F2A3C.toInt(), 0xFF1F2A3E.toInt(),
        0xFF243044.toInt(), 0xFF243447.toInt(), 0xFF262118.toInt(), 0xFF2C374D.toInt(),
        0xFF374151.toInt()
    )

    fun currentTheme(): String {
        return try {
            GMScreenApplication.instance.appConfig.appTheme
        } catch (_: Exception) {
            THEME_DARK
        }
    }

    fun applyNightMode(theme: String = currentTheme()) {
        val target = when (theme.lowercase()) {
            THEME_LIGHT -> AppCompatDelegate.MODE_NIGHT_NO
            else -> AppCompatDelegate.MODE_NIGHT_YES
        }
        if (AppCompatDelegate.getDefaultNightMode() != target) {
            AppCompatDelegate.setDefaultNightMode(target)
        }
    }

    fun cycleTheme(): String {
        val cfg = GMScreenApplication.instance.appConfig
        val nxt = when (cfg.appTheme.lowercase()) {
            THEME_DARK -> THEME_LIGHT
            THEME_LIGHT -> THEME_OLED
            else -> THEME_DARK
        }
        cfg.appTheme = nxt
        applyNightMode(nxt)
        return nxt
    }

    fun applyToActivity(activity: Activity) {
        val th = currentTheme().lowercase()
        applyNightMode(th)
        if (th == THEME_OLED) {
            activity.window.statusBarColor = Color.BLACK
            activity.window.navigationBarColor = Color.BLACK
            activity.window.decorView.setBackgroundColor(Color.BLACK)
        } else if (th == THEME_LIGHT) {
            val headerCol = ContextCompat.getColor(activity, R.color.header_bg)
            val navCol = ContextCompat.getColor(activity, R.color.dark_bg)
            activity.window.statusBarColor = headerCol
            activity.window.navigationBarColor = navCol
        } else {
            val headerCol = ContextCompat.getColor(activity, R.color.header_bg)
            val navCol = ContextCompat.getColor(activity, R.color.dark_bg)
            activity.window.statusBarColor = headerCol
            activity.window.navigationBarColor = navCol
        }
        val content = activity.findViewById<View>(android.R.id.content)
        if (content != null) {
            applyToViewTree(content)
        }
    }

    fun applyToViewTree(root: View?) {
        if (root == null) return
        val th = currentTheme().lowercase()
        if (th == THEME_DARK) return
        val ctx = root.context
        val bgLight = ContextCompat.getColor(ctx, R.color.dark_bg)
        val cardLight = ContextCompat.getColor(ctx, R.color.card_bg)
        val elevLight = ContextCompat.getColor(ctx, R.color.card_bg_elevated)
        val borderLight = ContextCompat.getColor(ctx, R.color.card_border)
        val textPrim = ContextCompat.getColor(ctx, R.color.text_primary)
        val oledCard = Color.parseColor("#06090F")
        val oledBorder = Color.parseColor("#22324A")

        fun visit(v: View) {
            if (th == THEME_OLED) {
                val bg = v.background
                if (bg is ColorDrawable && bg.color in NEUTRAL_DARK_HEX) {
                    v.setBackgroundColor(Color.BLACK)
                }
                if (v is MaterialCardView) {
                    val c = v.cardBackgroundColor.defaultColor
                    if (c in NEUTRAL_DARK_HEX) {
                        v.setCardBackgroundColor(oledCard)
                        v.strokeColor = oledBorder
                    }
                }
            } else if (th == THEME_LIGHT) {
                val bg = v.background
                if (bg is ColorDrawable && bg.color in NEUTRAL_DARK_HEX) {
                    val col = if (bg.color == 0xFF0B0E17.toInt() || bg.color == 0xFF0B0F19.toInt()) bgLight else cardLight
                    v.setBackgroundColor(col)
                }
                if (v is MaterialCardView) {
                    val c = v.cardBackgroundColor.defaultColor
                    if (c in NEUTRAL_DARK_HEX) {
                        v.setCardBackgroundColor(cardLight)
                        v.strokeColor = borderLight
                    }
                }
                if (v is MaterialButton) {
                    val tint = v.backgroundTintList?.defaultColor
                    if (tint != null && tint in NEUTRAL_DARK_HEX) {
                        v.backgroundTintList = ColorStateList.valueOf(elevLight)
                        v.strokeColor = ColorStateList.valueOf(borderLight)
                        if (v.strokeWidth == 0) v.strokeWidth = (1 * ctx.resources.displayMetrics.density).toInt()
                        if (v.currentTextColor == Color.WHITE || v.currentTextColor == 0xFFF8FAFC.toInt()) {
                            v.setTextColor(textPrim)
                            v.iconTint = ColorStateList.valueOf(textPrim)
                        }
                    }
                }
            }
            if (v is ViewGroup) {
                for (i in 0 until v.childCount) {
                    visit(v.getChildAt(i))
                }
            }
        }
        visit(root)
    }
}
