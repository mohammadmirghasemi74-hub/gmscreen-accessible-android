package com.gmscreen.accessible.ui.fragment

import com.gmscreen.accessible.util.I18n
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.gmscreen.accessible.GMScreenApplication
import com.gmscreen.accessible.R
import com.gmscreen.accessible.protocol.RcuKey
import com.gmscreen.accessible.util.AccessibilityHelper
import com.gmscreen.accessible.util.AppLogger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class RemoteFragment : Fragment() {

    private val repository get() = GMScreenApplication.instance.repository
    private val appConfig get() = GMScreenApplication.instance.appConfig

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        val view = inflater.inflate(R.layout.fragment_remote, container, false)
        setupButtons(view)
        com.gmscreen.accessible.util.ThemeHelper.applyToViewTree(view)
        return view
    }

    private fun setupButtons(rootView: View) {
        // 1. Restart STB Button with Standby Check & Confirmation
        rootView.findViewById<MaterialButton?>(R.id.btnRestart)?.setOnClickListener { btn ->
            if (!repository.isConnected.value) {
                val msg = I18n.t("رسیور متصل نیست. لطفاً ابتدا به رسیور متصل شوید.")
                AccessibilityHelper.announce(btn, msg)
                Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            if (!repository.isStbPowerOn.value) {
                val msg = I18n.t("رسیور در حالت آماده‌به‌کار (خاموش) است. ابتدا کلید پاور را بزنید تا روشن شود.")
                AccessibilityHelper.announce(btn, msg)
                Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            if (appConfig.hapticFeedbackEnabled) {
                AccessibilityHelper.vibrateClick(requireContext())
            }
            MaterialAlertDialogBuilder(requireContext())
                .setTitle(I18n.t("راه‌اندازی مجدد رسیور"))
                .setMessage(I18n.t("آیا می‌خواهید رسیور را راه‌اندازی مجدد (ری‌استارت) کنید؟"))
                .setPositiveButton(I18n.t("بله، ری‌استارت شود")) { _, _ ->
                    viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
                        AppLogger.i("Remote", "Sending STB restart command (request 1043)")
                        val ok = repository.restartStb()
                        withContext(Dispatchers.Main) {
                            val msg = if (ok) I18n.t("دستور ری‌استارت ارسال شد. رسیور در حال راه‌اندازی مجدد است.") else I18n.t("خطا در ارسال دستور ری‌استارت")
                            AccessibilityHelper.announce(btn, msg)
                        }
                    }
                }
                .setNegativeButton(I18n.t("انصراف"), null)
                .show()
        }

        // 2. Power Button with Smart State Detection
        rootView.findViewById<MaterialButton?>(R.id.btnPower)?.setOnClickListener { btn ->
            if (!repository.isConnected.value) {
                val msg = I18n.t("رسیور متصل نیست. لطفاً ابتدا به رسیور متصل شوید.")
                AccessibilityHelper.announce(btn, msg)
                Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            try {
                if (appConfig.hapticFeedbackEnabled) {
                    AccessibilityHelper.vibrateClick(requireContext())
                }
                viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
                    try {
                        val isNowOn = repository.togglePowerWithState()
                        val msg = if (isNowOn) I18n.t("رسیور روشن شد") else I18n.t("رسیور خاموش شد (حالت استندبای)")
                        AppLogger.i("Remote", "Power toggle executed: isNowOn=$isNowOn, message=$msg")
                        withContext(Dispatchers.Main) {
                            AccessibilityHelper.announce(btn, msg)
                            Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()
                        }
                    } catch (e: Exception) {
                        AppLogger.e("Remote", "Error toggling power: ${e.message}", e)
                        withContext(Dispatchers.Main) {
                            AccessibilityHelper.announce(btn, I18n.t("پاور رسیور"))
                        }
                    }
                }
            } catch (e: Exception) {
                AppLogger.e("Remote", "Error on power click: ${e.message}", e)
            }
        }

        // 3. Mute Button with Smart State Query
        rootView.findViewById<MaterialButton?>(R.id.btnMute)?.setOnClickListener { btn ->
            if (!repository.isConnected.value) {
                val msg = I18n.t("رسیور متصل نیست. لطفاً ابتدا به رسیور متصل شوید.")
                AccessibilityHelper.announce(btn, msg)
                Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            if (!repository.isStbPowerOn.value) {
                val msg = I18n.t("رسیور خاموش (آماده‌به‌کار) است. ابتدا کلید پاور را بزنید.")
                AccessibilityHelper.announce(btn, msg)
                Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            try {
                if (appConfig.hapticFeedbackEnabled) {
                    AccessibilityHelper.vibrateClick(requireContext())
                }
                viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
                    try {
                        val isMuted = repository.toggleMuteWithState()
                        val msg = when (isMuted) {
                            true -> I18n.t("صدا قطع شد (بی‌صدا)")
                            false -> I18n.t("صدا وصل شد")
                            null -> I18n.t("تغییر وضعیت صدا انجام شد")
                        }
                        AppLogger.i("Remote", "Mute toggle: isMuted=$isMuted, message=$msg")
                        withContext(Dispatchers.Main) {
                            AccessibilityHelper.announce(btn, msg)
                            Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()
                        }
                    } catch (e: Exception) {
                        AppLogger.e("Remote", "Error toggling mute: ${e.message}", e)
                        withContext(Dispatchers.Main) {
                            AccessibilityHelper.announce(btn, I18n.t("بی‌صدا"))
                        }
                    }
                }
            } catch (e: Exception) {
                AppLogger.e("Remote", "Error on mute click: ${e.message}", e)
            }
        }

        // 4. Standard Remote Keypad Mapping (Power, Mute, Restart handled separately above)
        val keyMap = mapOf(
            R.id.btnTvRadio to Pair(RcuKey.TV_RADIO, I18n.t("تلویزیون و رادیو")),
            R.id.btnSat to Pair(RcuKey.SATELLITE, I18n.t("ماهواره")),
            R.id.btnFav to Pair(RcuKey.FAVORITE, I18n.t("کانال‌های دلخواه")),
            R.id.btnDigit1 to Pair(RcuKey.KEY_1, I18n.t("۱")),
            R.id.btnDigit2 to Pair(RcuKey.KEY_2, I18n.t("۲")),
            R.id.btnDigit3 to Pair(RcuKey.KEY_3, I18n.t("۳")),
            R.id.btnDigit4 to Pair(RcuKey.KEY_4, I18n.t("۴")),
            R.id.btnDigit5 to Pair(RcuKey.KEY_5, I18n.t("۵")),
            R.id.btnDigit6 to Pair(RcuKey.KEY_6, I18n.t("۶")),
            R.id.btnDigit7 to Pair(RcuKey.KEY_7, I18n.t("۷")),
            R.id.btnDigit8 to Pair(RcuKey.KEY_8, I18n.t("۸")),
            R.id.btnDigit9 to Pair(RcuKey.KEY_9, I18n.t("۹")),
            R.id.btnDigit0 to Pair(RcuKey.KEY_0, I18n.t("۰")),
            R.id.btnRecall to Pair(RcuKey.RECALL, I18n.t("بازگشت")),
            R.id.btnSleep to Pair(RcuKey.SLEEP_TIMER, I18n.t("تایمر خواب")),
            R.id.btnMenu to Pair(RcuKey.MENU, I18n.t("منو")),
            R.id.btnEpg to Pair(RcuKey.EPG, I18n.t("جدول برنامه‌ها")),
            R.id.btnInfo to Pair(RcuKey.INFO, I18n.t("مشخصات کانال")),
            R.id.btnExit to Pair(RcuKey.EXIT, I18n.t("خروج")),
            R.id.btnUp to Pair(RcuKey.UP, I18n.t("جهت بالا")),
            R.id.btnDown to Pair(RcuKey.DOWN, I18n.t("جهت پایین")),
            R.id.btnLeft to Pair(RcuKey.LEFT, I18n.t("جهت چپ")),
            R.id.btnRight to Pair(RcuKey.RIGHT, I18n.t("جهت راست")),
            R.id.btnOk to Pair(RcuKey.OK, I18n.t("تأیید")),
            R.id.btnVolUp to Pair(RcuKey.VOL_UP, I18n.t("افزایش صدا")),
            R.id.btnVolDown to Pair(RcuKey.VOL_DOWN, I18n.t("کاهش صدا")),
            R.id.btnChNext to Pair(RcuKey.CH_NEXT, I18n.t("کانال بعدی")),
            R.id.btnChPrev to Pair(RcuKey.CH_PREV, I18n.t("کانال قبلی")),
            R.id.btnRed to Pair(RcuKey.RED, I18n.t("قرمز")),
            R.id.btnGreen to Pair(RcuKey.GREEN, I18n.t("سبز")),
            R.id.btnYellow to Pair(RcuKey.YELLOW, I18n.t("زرد")),
            R.id.btnBlue to Pair(RcuKey.BLUE, I18n.t("آبی")),
            R.id.btnStop to Pair(RcuKey.STOP, I18n.t("توقف")),
            R.id.btnPlay to Pair(RcuKey.PLAY, I18n.t("پخش")),
            R.id.btnPause to Pair(RcuKey.PAUSE, I18n.t("مکث")),
            R.id.btnRew to Pair(RcuKey.REWIND, I18n.t("عقب")),
            R.id.btnFf to Pair(RcuKey.FAST_FORWARD, I18n.t("جلو"))
        )

        val btnRec = rootView.findViewById<MaterialButton?>(R.id.btnRec)
        fun updateRemoteRecUi(isRec: Boolean) {
            btnRec?.let { b ->
                if (isRec) {
                    b.text = I18n.t("■ توقف ضبط")
                    b.contentDescription = I18n.t("توقف ضبط روی فلش رسیور")
                    b.backgroundTintList = android.content.res.ColorStateList.valueOf(
                        androidx.core.content.ContextCompat.getColor(requireContext(), R.color.accent_red)
                    )
                } else {
                    b.text = getString(R.string.rcu_rec)
                    b.contentDescription = I18n.t("شروع ضبط روی فلش رسیور")
                    b.backgroundTintList = android.content.res.ColorStateList.valueOf(
                        androidx.core.content.ContextCompat.getColor(requireContext(), R.color.card_bg_elevated)
                    )
                }
            }
        }
        updateRemoteRecUi(repository.isStbRecording.value)
        viewLifecycleOwner.lifecycleScope.launch {
            repository.isStbRecording.collect { isRec ->
                if (isAdded) updateRemoteRecUi(isRec)
            }
        }
        btnRec?.setOnClickListener { btn ->
            if (!repository.isConnected.value) {
                val msg = I18n.t("رسیور متصل نیست. لطفاً ابتدا به رسیور متصل شوید.")
                AccessibilityHelper.announce(btn, msg)
                Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            if (!repository.isStbPowerOn.value) {
                val msg = I18n.t("رسیور خاموش (آماده‌به‌کار) است. ابتدا کلید پاور را بزنید.")
                AccessibilityHelper.announce(btn, msg)
                Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            if (appConfig.hapticFeedbackEnabled) AccessibilityHelper.vibrateClick(requireContext())
            val currentlyRec = repository.isStbRecording.value
            viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
                if (!currentlyRec) {
                    val chName = repository.currentChannel.value?.serviceName ?: I18n.t("شبکه")
                    repository.sendRcuKey(RcuKey.RECORD)
                    withContext(Dispatchers.Main) {
                        com.gmscreen.accessible.service.GMScreenBackgroundService.notifyStbRecordingState(true, chName)
                        updateRemoteRecUi(true)
                        val msg = I18n.t("ضبط روی فلش رسیور آغاز شد")
                        AccessibilityHelper.announce(btn, msg)
                        Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()
                    }
                } else {
                    repository.sendRcuKey(RcuKey.STOP)
                    delay(800)
                    repository.sendRcuKey(RcuKey.OK)
                    delay(500)
                    repository.sendRcuKey(RcuKey.EXIT)
                    withContext(Dispatchers.Main) {
                        com.gmscreen.accessible.service.GMScreenBackgroundService.notifyStbRecordingState(false, "")
                        updateRemoteRecUi(false)
                        val msg = I18n.t("ضبط روی فلش رسیور متوقف شد")
                        AccessibilityHelper.announce(btn, msg)
                        Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }

        for ((viewId, info) in keyMap) {
            val (keyCode, desc) = info
            rootView.findViewById<MaterialButton?>(viewId)?.setOnClickListener { btn ->
                if (!repository.isConnected.value) {
                    val msg = I18n.t("رسیور متصل نیست. لطفاً ابتدا به رسیور متصل شوید.")
                    AccessibilityHelper.announce(btn, msg)
                    Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                if (!repository.isStbPowerOn.value) {
                    val msg = I18n.t("رسیور خاموش (آماده‌به‌کار) است. ابتدا کلید پاور را بزنید.")
                    AccessibilityHelper.announce(btn, msg)
                    Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                try {
                    AppLogger.i("Remote", "Key pressed: $desc (code=$keyCode)")
                    if (appConfig.hapticFeedbackEnabled) {
                        AccessibilityHelper.vibrateClick(requireContext())
                    }
                    viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
                        try {
                            repository.sendRcuKey(keyCode)
                        } catch (e: Exception) {
                            AppLogger.e("Remote", "Error sending key $keyCode: ${e.message}", e)
                        }
                    }
                    AccessibilityHelper.announce(btn, desc)
                } catch (e: Exception) {
                    AppLogger.e("Remote", "Error on button click $desc: ${e.message}", e)
                }
            }
        }
    }
}
