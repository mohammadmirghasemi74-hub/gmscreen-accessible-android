package com.gmscreen.accessible.util

import com.gmscreen.accessible.util.I18n
import android.content.Context
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import com.gmscreen.accessible.R
import com.gmscreen.accessible.data.StbRepository
import com.gmscreen.accessible.data.model.Channel
import com.gmscreen.accessible.voice.VoiceAction
import com.gmscreen.accessible.voice.VoiceCustomizationManager
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder

object VoiceCustomizationDialogHelper {

    fun syncChannels(context: Context, repository: StbRepository, anchorView: View? = null, onDismiss: (() -> Unit)? = null) {
        val channels = repository.channels.value
        if (channels.isEmpty()) {
            val msg = I18n.t("هنوز کانالی از رسیور دریافت نشده است. لطفاً ابتدا به رسیور متصل شده و لیست شبکه‌ها را دریافت کنید.")
            Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
            anchorView?.let { AccessibilityHelper.announce(it, msg) }
            onDismiss?.invoke()
            return
        }

        val (addedCount, totalCount) = VoiceCustomizationManager.syncChannelsWithVoice(context, channels)
        val msg = if (addedCount > 0) {
            I18n.f("همگام‌سازی با موفقیت انجام شد: تعداد {0} کانال جدید در رسیور شناسایی و به عنوان فرامین صوتی ثبت شد (مجموعاً {1} شبکه رسیور).", addedCount, totalCount)
        } else {
            I18n.f("تعداد کل {0} شبکه رسیور بررسی شد. ۰ کانال جدید یافت شد (هیچ شبکه جدیدی به رسیور اضافه نشده است). تمامی شبکه‌ها قبلاً همگام شده‌اند.", totalCount)
        }

        MaterialAlertDialogBuilder(context)
            .setTitle(I18n.t("همگام‌سازی کانال‌ها با فرامین صوتی"))
            .setMessage(msg)
            .setPositiveButton(I18n.t("متوجه شدم")) { _, _ ->
                onDismiss?.invoke()
            }
            .setOnDismissListener {
                onDismiss?.invoke()
            }
            .show()

        anchorView?.let { AccessibilityHelper.announce(it, msg) }
    }

    fun showVoiceCustomizationMenu(context: Context, repository: StbRepository) {
        val items = arrayOf(
            I18n.t("۱. همگام‌سازی و افزودن خودکار کانال‌های رسیور به فرامین صوتی"),
            I18n.t("۲. مشاهده و شخصی‌سازی فرامین صوتی بر اساس دسته‌بندی"),
            I18n.t("۳. جستجو و ویرایش مستقیم میان کلیه فرامین صوتی"),
            I18n.t("۴. مدیریت نام‌های مستعار صوتی برای هر شبکه به صورت اختصاصی"),
            I18n.t("۵. بازنشانی کلیه فرامین صوتی به حالت پیش‌فرض اولیه")
        )

        MaterialAlertDialogBuilder(context)
            .setTitle(I18n.t("مدیریت و شخصی‌سازی فرامین صوتی"))
            .setItems(items) { _, which ->
                when (which) {
                    0 -> syncChannels(context, repository) {
                        showVoiceCustomizationMenu(context, repository)
                    }
                    1 -> showCategorySelectorDialog(context)
                    2 -> showAllActionsSearchDialog(context)
                    3 -> showChannelPickerForAliasesDialog(context, repository)
                    4 -> confirmResetAllVoiceCommands(context)
                }
            }
            .setNegativeButton(I18n.t("بازگشت"), null)
            .show()
    }

    private fun showCategorySelectorDialog(context: Context) {
        val categories = VoiceCustomizationManager.DEFAULT_ACTIONS
            .map { it.category }
            .distinct()

        val items = categories.map { cat ->
            val count = VoiceCustomizationManager.DEFAULT_ACTIONS.count { it.category == cat }
            I18n.f("{0} ({1} قابلیت صوتی)", cat, count)
        }.toTypedArray()

        MaterialAlertDialogBuilder(context)
            .setTitle(I18n.t("انتخاب گروه فرامین صوتی"))
            .setItems(items) { _, which ->
                val selectedCat = categories.getOrNull(which)
                if (selectedCat != null) {
                    showActionsInCategoryDialog(context, selectedCat)
                }
            }
            .setNegativeButton(I18n.t("بازگشت"), null)
            .show()
    }

    private fun showActionsInCategoryDialog(context: Context, category: String) {
        val actions = VoiceCustomizationManager.DEFAULT_ACTIONS.filter { it.category == category }
        val items = actions.map { action ->
            val isEnabled = VoiceCustomizationManager.isActionEnabled(action.id)
            val statusTag = if (isEnabled) I18n.t("[فعال]") else I18n.t("[خاموش]")
            val phrases = VoiceCustomizationManager.getEffectivePhrases(action.id)
            val phraseText = if (phrases.isNotEmpty()) phrases.joinToString(I18n.t("، ")) else I18n.t("بدون عبارت")
            I18n.f("{0} {1}\nفرامین: {2}", statusTag, action.title, phraseText)
        }.toTypedArray()

        MaterialAlertDialogBuilder(context)
            .setTitle(I18n.f("قابلیت‌های گروه: {0}", category))
            .setItems(items) { _, which ->
                val selectedAction = actions.getOrNull(which)
                if (selectedAction != null) {
                    showActionDetailDialog(context, selectedAction) {
                        showActionsInCategoryDialog(context, category)
                    }
                }
            }
            .setNegativeButton(I18n.t("بازگشت")) { _, _ ->
                showCategorySelectorDialog(context)
            }
            .show()
    }

    private fun showAllActionsSearchDialog(context: Context) {
        val actions = VoiceCustomizationManager.DEFAULT_ACTIONS
        val items = actions.map { action ->
            val isEnabled = VoiceCustomizationManager.isActionEnabled(action.id)
            val statusTag = if (isEnabled) I18n.t("[فعال]") else I18n.t("[خاموش]")
            val phrases = VoiceCustomizationManager.getEffectivePhrases(action.id)
            val phraseText = if (phrases.isNotEmpty()) phrases.joinToString(I18n.t("، ")) else I18n.t("بدون عبارت")
            I18n.f("{0} [{1}] {2}\nفرامین: {3}", statusTag, action.category, action.title, phraseText)
        }.toTypedArray()

        MaterialAlertDialogBuilder(context)
            .setTitle(I18n.f("کلیه قابلیت‌های صوتی ({0} قابلیت)", actions.size))
            .setItems(items) { _, which ->
                val selected = actions.getOrNull(which)
                if (selected != null) {
                    showActionDetailDialog(context, selected) {
                        showAllActionsSearchDialog(context)
                    }
                }
            }
            .setNegativeButton(I18n.t("بازگشت"), null)
            .show()
    }

    private fun showActionDetailDialog(
        context: Context,
        action: VoiceAction,
        onBack: () -> Unit
    ) {
        val currentPhrases = VoiceCustomizationManager.getEffectivePhrases(action.id)
        val isEnabled = VoiceCustomizationManager.isActionEnabled(action.id)

        val scrollView = ScrollView(context)
        val container = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 24, 32, 24)
        }
        scrollView.addView(container)

        // Description header
        val txtHeader = TextView(context).apply {
            text = I18n.f("گروه: {0}\nعنوان: {1}\n\nبرای خاموش/روشن کردن، حذف یا ویرایش از گزینه‌های زیر استفاده کنید:", action.category, action.title)
            setTextColor(context.resources.getColor(R.color.text_primary, null))
            textSize = 14f
            setPadding(0, 0, 0, 12)
        }
        container.addView(txtHeader)

        // 1. Toggle Enable / Disable Button
        val btnToggle = MaterialButton(context).apply {
            val statusLabel = if (isEnabled) I18n.t("روشن (فعال)") else I18n.t("خاموش (غیرفعال)")
            text = I18n.f("وضعیت قابلیت: {0} (کلیک برای تغییر)", statusLabel)
            contentDescription = I18n.f("وضعیت قابلیت صوتی {0}: {1}. برای تغییر وضعیت دو بار ضربه بزنید", action.title, statusLabel)
            setBackgroundColor(if (isEnabled) context.resources.getColor(R.color.primary, null) else context.resources.getColor(R.color.card_bg, null))
            setTextColor(context.resources.getColor(android.R.color.white, null))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, 4, 0, 16) }

            setOnClickListener {
                val newState = VoiceCustomizationManager.toggleAction(context, action.id)
                val announceMsg = if (newState) I18n.t("فعال شد") else I18n.t("غیرفعال شد")
                Toast.makeText(context, announceMsg, Toast.LENGTH_SHORT).show()
                AccessibilityHelper.announce(this, announceMsg)
                showActionDetailDialog(context, action, onBack)
            }
        }
        container.addView(btnToggle)

        if (currentPhrases.isEmpty()) {
            val txtEmpty = TextView(context).apply {
                text = I18n.t("در حال حاضر هیچ عبارت صوتی برای این قابلیت ثبت نشده است.")
                setTextColor(context.resources.getColor(R.color.text_secondary, null))
                textSize = 13f
                setPadding(0, 8, 0, 16)
            }
            container.addView(txtEmpty)
        } else {
            for (phrase in currentPhrases) {
                val btnPhrase = MaterialButton(context).apply {
                    text = "«$phrase»"
                    contentDescription = if (isEnabled) {
                        I18n.f("عبارت صوتی: {0}. برای ویرایش یا حذف ضربه بزنید", phrase)
                    } else {
                        I18n.f("عبارت صوتی: {0} (غیرفعال، زیرا این قابلیت خاموش است)", phrase)
                    }
                    textSize = 14f
                    this.isEnabled = isEnabled
                    alpha = if (isEnabled) 1.0f else 0.45f
                    setBackgroundColor(context.resources.getColor(R.color.card_bg, null))
                    setTextColor(context.resources.getColor(R.color.text_primary, null))
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { setMargins(0, 4, 0, 6) }

                    setOnClickListener {
                        if (!isEnabled) return@setOnClickListener
                        showPhraseOptionsDialog(context, action, phrase) {
                            showActionDetailDialog(context, action, onBack)
                        }
                    }
                }
                container.addView(btnPhrase)
            }
        }

        // Add New Phrase Button
        val btnAdd = MaterialButton(context).apply {
            text = I18n.t("+ افزودن عبارت صوتی جدید")
            contentDescription = if (isEnabled) {
                I18n.f("افزودن عبارت صوتی جدید برای {0}", action.title)
            } else {
                I18n.t("افزودن عبارت صوتی جدید (غیرفعال، زیرا این قابلیت خاموش است)")
            }
            this.isEnabled = isEnabled
            alpha = if (isEnabled) 1.0f else 0.45f
            setBackgroundColor(context.resources.getColor(R.color.primary, null))
            setTextColor(context.resources.getColor(android.R.color.white, null))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, 16, 0, 6) }

            setOnClickListener {
                if (!isEnabled) return@setOnClickListener
                showAddPhraseDialog(context, action) {
                    showActionDetailDialog(context, action, onBack)
                }
            }
        }
        container.addView(btnAdd)

        // Clear All Phrases Button
        if (currentPhrases.isNotEmpty()) {
            val btnClear = MaterialButton(context).apply {
                text = I18n.t("خالی کردن کلیه عبارات این قابلیت")
                contentDescription = if (isEnabled) {
                    I18n.f("پاک کردن تمام فرامین صوتی ثبت شده برای {0}", action.title)
                } else {
                    I18n.t("خالی کردن کلیه عبارات (غیرفعال، زیرا این قابلیت خاموش است)")
                }
                this.isEnabled = isEnabled
                alpha = if (isEnabled) 1.0f else 0.45f
                setBackgroundColor(context.resources.getColor(R.color.card_bg, null))
                setTextColor(context.resources.getColor(R.color.text_primary, null))
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { setMargins(0, 6, 0, 6) }

                setOnClickListener {
                    if (!isEnabled) return@setOnClickListener
                    MaterialAlertDialogBuilder(context)
                        .setTitle(I18n.t("خالی کردن فرامین"))
                        .setMessage(I18n.f("آیا می‌خواهید تمام عبارات صوتی «{0}» پاک شوند؟", action.title))
                        .setPositiveButton(I18n.t("بله، پاک شود")) { _, _ ->
                            VoiceCustomizationManager.setPhrases(context, action.id, emptyList())
                            Toast.makeText(context, I18n.t("عبارات صوتی این قابلیت خالی شد"), Toast.LENGTH_SHORT).show()
                            showActionDetailDialog(context, action, onBack)
                        }
                        .setNegativeButton(I18n.t("انصراف"), null)
                        .show()
                }
            }
            container.addView(btnClear)
        }

        // Reset to Default Button
        val btnReset = MaterialButton(context).apply {
            text = I18n.t("بازنشانی این قابلیت به پیش‌فرض")
            contentDescription = I18n.f("بازنشانی فرامین {0} به حالت پیش‌فرض", action.title)
            setBackgroundColor(context.resources.getColor(R.color.card_bg, null))
            setTextColor(context.resources.getColor(R.color.secondary, null))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, 6, 0, 6) }

            setOnClickListener {
                VoiceCustomizationManager.resetAction(context, action.id)
                Toast.makeText(context, I18n.t("فرامین این قابلیت به حالت پیش‌فرض بازگشت"), Toast.LENGTH_SHORT).show()
                showActionDetailDialog(context, action, onBack)
            }
        }
        container.addView(btnReset)

        MaterialAlertDialogBuilder(context)
            .setTitle(action.title)
            .setView(scrollView)
            .setPositiveButton(I18n.t("بستن")) { _, _ -> onBack() }
            .show()
    }

    private fun showPhraseOptionsDialog(
        context: Context,
        action: VoiceAction,
        phrase: String,
        onUpdated: () -> Unit
    ) {
        val items = arrayOf(I18n.t("ویرایش این عبارت"), I18n.t("حذف این عبارت"))
        MaterialAlertDialogBuilder(context)
            .setTitle(I18n.f("عبارت: «{0}»", phrase))
            .setItems(items) { _, which ->
                when (which) {
                    0 -> {
                        val input = EditText(context).apply {
                            setText(phrase)
                            hint = I18n.t("عبارت جدید")
                        }
                        MaterialAlertDialogBuilder(context)
                            .setTitle(I18n.t("ویرایش عبارت صوتی"))
                            .setView(input)
                            .setPositiveButton(I18n.t("ذخیره")) { _, _ ->
                                val newText = input.text.toString().trim()
                                if (newText.isNotBlank()) {
                                    VoiceCustomizationManager.removePhrase(context, action.id, phrase)
                                    VoiceCustomizationManager.addPhrase(context, action.id, newText)
                                    Toast.makeText(context, I18n.t("عبارت با موفقیت ویرایش شد"), Toast.LENGTH_SHORT).show()
                                    onUpdated()
                                }
                            }
                            .setNegativeButton(I18n.t("انصراف"), null)
                            .show()
                    }
                    1 -> {
                        VoiceCustomizationManager.removePhrase(context, action.id, phrase)
                        Toast.makeText(context, I18n.t("عبارت صوتی حذف شد"), Toast.LENGTH_SHORT).show()
                        onUpdated()
                    }
                }
            }
            .setNegativeButton(I18n.t("انصراف"), null)
            .show()
    }

    private fun showAddPhraseDialog(
        context: Context,
        action: VoiceAction,
        onUpdated: () -> Unit
    ) {
        val input = EditText(context).apply {
            hint = I18n.t("عبارت صوتی را بنویسید (مثلاً: صدا رو ببر بالا)")
        }
        MaterialAlertDialogBuilder(context)
            .setTitle(I18n.f("افزودن عبارت صوتی به {0}", action.title))
            .setView(input)
            .setPositiveButton(I18n.t("افزودن")) { _, _ ->
                val text = input.text.toString().trim()
                if (text.isNotBlank()) {
                    VoiceCustomizationManager.addPhrase(context, action.id, text)
                    Toast.makeText(context, I18n.t("عبارت صوتی اضافه شد"), Toast.LENGTH_SHORT).show()
                    onUpdated()
                }
            }
            .setNegativeButton(I18n.t("انصراف"), null)
            .show()
    }

    private fun showChannelPickerForAliasesDialog(context: Context, repository: StbRepository) {
        val channels = repository.channels.value
        if (channels.isEmpty()) {
            Toast.makeText(context, I18n.t("هنوز کانالی از رسیور دریافت نشده است"), Toast.LENGTH_SHORT).show()
            return
        }

        val aliasesMap = VoiceCustomizationManager.getChannelAliasesMap()
        val items = channels.map { ch ->
            val aliases = aliasesMap[ch.serviceId] ?: emptyList()
            val aliasSummary = if (aliases.isNotEmpty()) I18n.f("{0} عبارت صوتی", aliases.size) else I18n.t("بدون نام مستعار")
            "${ch.serviceName} ($aliasSummary)"
        }.toTypedArray()

        MaterialAlertDialogBuilder(context)
            .setTitle(I18n.t("انتخاب شبکه جهت مشاهده یا ثبت عبارت صوتی"))
            .setItems(items) { _, which ->
                val ch = channels.getOrNull(which)
                if (ch != null) {
                    showChannelAliasDetailDialog(context, ch) {
                        showChannelPickerForAliasesDialog(context, repository)
                    }
                }
            }
            .setNegativeButton(I18n.t("بازگشت"), null)
            .show()
    }

    private fun showChannelAliasDetailDialog(
        context: Context,
        channel: Channel,
        onBack: () -> Unit
    ) {
        val currentAliases = VoiceCustomizationManager.getChannelAliasesMap()[channel.serviceId] ?: emptyList()

        val scrollView = ScrollView(context)
        val container = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 24, 32, 24)
        }
        scrollView.addView(container)

        val txtHeader = TextView(context).apply {
            text = I18n.f("شبکه: {0}\nفرامین صوتی متصل به این شبکه:", channel.serviceName)
            setTextColor(context.resources.getColor(R.color.text_primary, null))
            textSize = 14f
            setPadding(0, 0, 0, 16)
        }
        container.addView(txtHeader)

        if (currentAliases.isEmpty()) {
            val txtEmpty = TextView(context).apply {
                text = I18n.t("هنوز نام مستعار صوتی اختصاصی برای این شبکه ثبت نشده است.")
                setTextColor(context.resources.getColor(R.color.text_secondary, null))
                textSize = 13f
                setPadding(0, 8, 0, 16)
            }
            container.addView(txtEmpty)
        } else {
            for (alias in currentAliases) {
                val btnAlias = MaterialButton(context).apply {
                    text = "«$alias»"
                    contentDescription = I18n.f("فرمان صوتی: {0}. برای حذف ضربه بزنید", alias)
                    setBackgroundColor(context.resources.getColor(R.color.card_bg, null))
                    setTextColor(context.resources.getColor(R.color.text_primary, null))
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { setMargins(0, 4, 0, 6) }

                    setOnClickListener {
                        VoiceCustomizationManager.removeChannelAlias(context, channel.serviceId, alias)
                        Toast.makeText(context, I18n.t("عبارت صوتی حذف شد"), Toast.LENGTH_SHORT).show()
                        showChannelAliasDetailDialog(context, channel, onBack)
                    }
                }
                container.addView(btnAlias)
            }
        }

        val btnAdd = MaterialButton(context).apply {
            text = I18n.t("+ افزودن فرمان صوتی جدید برای این شبکه")
            setBackgroundColor(context.resources.getColor(R.color.primary, null))
            setTextColor(context.resources.getColor(android.R.color.white, null))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, 16, 0, 6) }

            setOnClickListener {
                val input = EditText(context).apply {
                    hint = I18n.t("مثلاً: ورزش اچ دی، یا کانال سه")
                }
                MaterialAlertDialogBuilder(context)
                    .setTitle(I18n.f("ثبت فرمان صوتی برای {0}", channel.serviceName))
                    .setView(input)
                    .setPositiveButton(I18n.t("افزودن")) { _, _ ->
                        val text = input.text.toString().trim()
                        if (text.isNotBlank()) {
                            VoiceCustomizationManager.addChannelAlias(context, channel.serviceId, text)
                            Toast.makeText(context, I18n.t("فرمان صوتی با موفقیت اضافه شد"), Toast.LENGTH_SHORT).show()
                            showChannelAliasDetailDialog(context, channel, onBack)
                        }
                    }
                    .setNegativeButton(I18n.t("انصراف"), null)
                    .show()
            }
        }
        container.addView(btnAdd)

        MaterialAlertDialogBuilder(context)
            .setTitle(channel.serviceName)
            .setView(scrollView)
            .setPositiveButton(I18n.t("بازگشت")) { _, _ -> onBack() }
            .show()
    }

    private fun confirmResetAllVoiceCommands(context: Context) {
        MaterialAlertDialogBuilder(context)
            .setTitle(I18n.t("بازنشانی کلیه فرامین صوتی"))
            .setMessage(I18n.t("آیا مطمئن هستید که می‌خواهید تمام فرامین صوتی سفارشی را حذف کرده و همه قابلیت‌ها را به حالت پیش‌فرض بازگردانید؟"))
            .setPositiveButton(I18n.t("بله، بازنشانی همه")) { _, _ ->
                VoiceCustomizationManager.resetAllActions(context)
                VoiceCustomizationManager.resetAllChannelAliases(context)
                val msg = I18n.t("کلیه فرامین صوتی به حالت پیش‌فرض اولیه بازگردانده شدند")
                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
            }
            .setNegativeButton(I18n.t("انصراف"), null)
            .show()
    }
}
