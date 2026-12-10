package com.gmscreen.accessible.ui.fragment

import com.gmscreen.accessible.util.I18n
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.core.content.FileProvider
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.button.MaterialButton
import com.google.android.material.checkbox.MaterialCheckBox
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.gmscreen.accessible.GMScreenApplication
import com.gmscreen.accessible.R
import com.gmscreen.accessible.data.model.Channel
import com.gmscreen.accessible.protocol.RcuKey
import com.gmscreen.accessible.util.AccessibilityHelper
import com.gmscreen.accessible.util.AppConfig
import com.gmscreen.accessible.util.StorageManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class BackupFragment : Fragment() {

    private lateinit var txtBackupDeviceInfo: TextView
    private lateinit var btnSelectBackupMethod: MaterialButton
    private lateinit var btnBackupStbUsb: MaterialButton
    private lateinit var txtStatus: TextView
    private lateinit var btnExportChannels: MaterialButton
    private lateinit var btnManageBackups: MaterialButton
    private lateinit var btnOpenPlaylistCreator: MaterialButton
    private lateinit var btnManagePlaylists: MaterialButton

    private val repository get() = GMScreenApplication.instance.repository
    private val appConfig by lazy { AppConfig(requireContext()) }

    private val methodKeys = listOf("auto", "ali_standard", "starsat_classic", "ali_yellow", "gx_mini", "universal_menu")

    private fun getMethodLabels(): Array<String> = arrayOf(
        I18n.tr(
            "۱. تشخیص خودکار هوشمند (توصیه‌شده)",
            "1. Smart Auto-Detection (Recommended)",
            "1. الكشف التلقائي الذكي (موصى به)"
        ),
        I18n.tr(
            "۲. رسیورهای مدیواستار و استارست سری جدید (USB + SAT + 1114)",
            "2. MediaStar & New StarSat ALi Forever (USB + SAT + 1114)",
            "2. رسيفرات MediaStar وStarSat الحديثة (USB + SAT + 1114)"
        ),
        I18n.tr(
            "۳. رسیورهای استارست هایپر و ژئانت کلاسیک (USB + دکمه SAT)",
            "3. StarSat Hyper & Geant Classic (USB + SAT + OK)",
            "3. رسيفرات StarSat Hyper وGeant الكلاسيكية (USB + SAT + OK)"
        ),
        I18n.tr(
            "۴. رسیورهای تایگر، مدیااستار و منوی آپلود زرد (USB + کلید زرد + OK)",
            "4. Tiger / MediaStar / StarSat Yellow Upload Menu (USB + Yellow + OK)",
            "4. رسيفرات Tiger وMediaStar وStarSat قائمة الرفع الصفراء (USB + الأصفر + OK)"
        ),
        I18n.tr(
            "۵. رسیورهای چیپست GX و مدل‌های مینی (USB + کلید قرمز)",
            "5. GX Chipset & Mini Receivers (USB + Red + OK)",
            "5. رسيفرات معالج GX والميني (USB + الأحمر + OK)"
        ),
        I18n.tr(
            "۶. منوی همگانی رسیورها / Sunplus (Menu -> Right -> Down -> OK)",
            "6. Universal / Sunplus Receiver Menu (Menu -> Right -> Down -> OK)",
            "6. القائمة العامة للرسيفرات / Sunplus (Menu -> Right -> Down -> OK)"
        )
    )

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        val view = inflater.inflate(R.layout.fragment_backup, container, false)

        txtBackupDeviceInfo = view.findViewById(R.id.txtBackupDeviceInfo)
        btnSelectBackupMethod = view.findViewById(R.id.btnSelectBackupMethod)
        btnBackupStbUsb = view.findViewById(R.id.btnBackupStbUsb)
        txtStatus = view.findViewById(R.id.txtStatus)
        btnExportChannels = view.findViewById(R.id.btnExportChannels)
        btnManageBackups = view.findViewById(R.id.btnManageBackups)
        btnOpenPlaylistCreator = view.findViewById(R.id.btnOpenPlaylistCreator)
        btnManagePlaylists = view.findViewById(R.id.btnManagePlaylists)

        val btnHeader1 = view.findViewById<MaterialButton>(R.id.btnHeaderSection1)
        val layoutContent1 = view.findViewById<View>(R.id.layoutSection1Content)
        val btnHeader2 = view.findViewById<MaterialButton>(R.id.btnHeaderSection2)
        val layoutContent2 = view.findViewById<View>(R.id.layoutSection2Content)
        val btnHeader3 = view.findViewById<MaterialButton>(R.id.btnHeaderSection3)
        val layoutContent3 = view.findViewById<View>(R.id.layoutSection3Content)

        val collapsedArrow = if (I18n.isRtl()) "◀" else "▶"
        btnHeader1.setOnClickListener {
            val isExpanded = layoutContent1.visibility == View.VISIBLE
            layoutContent1.visibility = if (isExpanded) View.GONE else View.VISIBLE
            btnHeader1.text = I18n.t("۱. پشتیبان‌گیری روی فلش رسیور (USB)  ") + if (isExpanded) collapsedArrow else "▼"
            AccessibilityHelper.announce(btnHeader1, if (isExpanded) I18n.t("بخش ۱ بسته شد") else I18n.t("بخش ۱ باز شد"))
        }

        btnHeader2.setOnClickListener {
            val isExpanded = layoutContent2.visibility == View.VISIBLE
            layoutContent2.visibility = if (isExpanded) View.GONE else View.VISIBLE
            btnHeader2.text = I18n.t("۲. ساخت و مشاهده پلی‌لیست‌های M3U  ") + if (isExpanded) collapsedArrow else "▼"
            AccessibilityHelper.announce(btnHeader2, if (isExpanded) I18n.t("بخش ۲ بسته شد") else I18n.t("بخش ۲ باز شد"))
        }

        btnHeader3.setOnClickListener {
            val isExpanded = layoutContent3.visibility == View.VISIBLE
            layoutContent3.visibility = if (isExpanded) View.GONE else View.VISIBLE
            btnHeader3.text = I18n.t("۳. ذخیره‌سازی کانال‌ها در گوشی (Word, TXT, ...)  ") + if (isExpanded) collapsedArrow else "▼"
            AccessibilityHelper.announce(btnHeader3, if (isExpanded) I18n.t("بخش ۳ بسته شد") else I18n.t("بخش ۳ باز شد"))
        }

        setupUI()
        observeData()
        com.gmscreen.accessible.util.ThemeHelper.applyToViewTree(view)

        return view
    }

    private fun detectStbFamily(modelName: String): String {
        val model = modelName.lowercase()
        return when {
            listOf("gx", "mini", "6605", "6621", "6628", "6705", "pinacle", "icone").any { it in model } -> "gx_mini"
            listOf("tiger", "t800", "t3000", "t8", "one million").any { it in model } -> "ali_yellow"
            listOf("hyper", "2000hd", "8800", "geant").any { it in model } -> "starsat_classic"
            listOf("sunplus", "sp1506", "1506", "sp2507").any { it in model } -> "universal_menu"
            else -> "ali_standard"
        }
    }

    private suspend fun exitToLiveChannels(presses: Int = 3) {
        delay(4500)
        repeat(presses) { idx ->
            repository.sendRcuKey(RcuKey.EXIT)
            if (idx < presses - 1) delay(800)
        }
    }

    private fun updateDeviceInfo() {
        val ip = repository.connectedIp.value
        val model = repository.deviceModel.value.ifBlank { I18n.t("رسیور متصل") }
        if (ip.isNotBlank()) {
            val fam = detectStbFamily(model)
            val famNames = mapOf(
                "ali_standard" to I18n.t("مدیواستار و استارست سری جدید (ALi)"),
                "starsat_classic" to I18n.t("استارست هایپر و ژئانت کلاسیک"),
                "ali_yellow" to I18n.tr("تایگر / منوی آپلود زرد", "Tiger / Yellow Upload Menu", "Tiger / قائمة الرفع الصفراء"),
                "gx_mini" to I18n.t("پردازنده‌های GX / سری مینی"),
                "universal_menu" to I18n.t("منوی همگانی")
            )
            val famStr = famNames[fam] ?: "ALi Standard"
            txtBackupDeviceInfo.text = I18n.f("مدل دستگاه متصل: {0} ({1}) - ساختار شناسایی‌شده: {2}", model, ip, famStr)
        } else {
            txtBackupDeviceInfo.text = I18n.t("مدل رسیور متصل: نامشخص (اتصال برقرار نیست)")
        }
    }

    private fun updateMethodButtonText() {
        val labels = getMethodLabels()
        val curKey = appConfig.backupMethod
        val idx = methodKeys.indexOf(curKey).takeIf { it >= 0 } ?: 0
        btnSelectBackupMethod.text = labels[idx]
        btnSelectBackupMethod.contentDescription = I18n.f("روش بکاپ‌گیری سخت‌افزاری: {0}", labels[idx])
    }

    private fun setupUI() {
        updateDeviceInfo()
        updateMethodButtonText()

        // 1. Select hardware backup method
        btnSelectBackupMethod.setOnClickListener {
            val labels = getMethodLabels()
            val curKey = appConfig.backupMethod
            val curIdx = methodKeys.indexOf(curKey).takeIf { it >= 0 } ?: 0
            MaterialAlertDialogBuilder(requireContext())
                .setTitle(I18n.t("انتخاب دستور سخت‌افزاری پشتیبان‌گیری"))
                .setSingleChoiceItems(labels, curIdx) { dialog, which ->
                    appConfig.backupMethod = methodKeys[which]
                    updateMethodButtonText()
                    AccessibilityHelper.announce(btnSelectBackupMethod, I18n.f("روش بکاپ‌گیری تنظیم شد: {0}", labels[which]))
                    dialog.dismiss()
                }
                .setNegativeButton(I18n.t("انصراف"), null)
                .show()
        }

        // 2. Hardware channel backup to STB USB
        btnBackupStbUsb.setOnClickListener {
            val ip = repository.connectedIp.value
            if (ip.isBlank()) {
                val err = I18n.t("ابتدا به رسیور متصل شوید.")
                AccessibilityHelper.announce(btnBackupStbUsb, err)
                Toast.makeText(requireContext(), err, Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val curMethod = appConfig.backupMethod
            val family = if (curMethod == "auto") {
                detectStbFamily(repository.deviceModel.value)
            } else {
                curMethod
            }

            val startingMsg = I18n.t("در حال ارسال دستور هوشمند تهیه فایل پشتیبان بر روی فلش مموری رسیور...")
            txtStatus.visibility = View.VISIBLE
            txtStatus.text = startingMsg
            AccessibilityHelper.announce(btnBackupStbUsb, startingMsg)
            Toast.makeText(requireContext(), startingMsg, Toast.LENGTH_SHORT).show()

            viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
                try {
                    when (family) {
                        "ali_standard" -> {
                            // ALi M2661 / MediaStar 4030 / StarSat Extreme (USB + SAT + 1114)
                            repository.sendRcuKey(RcuKey.USB)
                            delay(1500)
                            repository.sendRcuKey(RcuKey.SATELLITE)
                            delay(400)
                            repository.sendRcuKey(RcuKey.KEY_1)
                            delay(300)
                            repository.sendRcuKey(RcuKey.KEY_1)
                            delay(300)
                            repository.sendRcuKey(RcuKey.KEY_1)
                            delay(300)
                            repository.sendRcuKey(RcuKey.KEY_4)
                            exitToLiveChannels(3)
                            withContext(Dispatchers.Main) {
                                val doneMsg = I18n.tr(
                                    "دستور بکاپ‌گیری با فرمت ALi به رسیور ارسال شد. فایل پشتیبان با پسوند sdx روی فلش مموری ایجاد شد و پخش کانال‌ها بازگشت.",
                                    "ALi SDX USB backup completed and returned to live TV.",
                                    "تم إنشاء نسخة SDX على الفلاشة والعودة إلى البث المباشر."
                                )
                                txtStatus.text = doneMsg
                                AccessibilityHelper.announce(btnBackupStbUsb, doneMsg)
                                Toast.makeText(requireContext(), doneMsg, Toast.LENGTH_LONG).show()
                            }
                        }
                        "starsat_classic" -> {
                            // StarSat 2000 Hyper / Geant (USB + SAT -> OK)
                            repository.sendRcuKey(RcuKey.USB)
                            delay(1500)
                            repository.sendRcuKey(RcuKey.SATELLITE)
                            delay(500)
                            repository.sendRcuKey(RcuKey.OK)
                            exitToLiveChannels(3)
                            withContext(Dispatchers.Main) {
                                val doneMsg = I18n.tr(
                                    "دستور بکاپ‌گیری هایپر و کلاسیک به رسیور ارسال شد و پخش کانال‌ها بازگشت.",
                                    "Hyper/Classic USB backup sent and returned to live TV.",
                                    "تم إرسال أمر النسخ الاحتياطي والعودة للبث المباشر."
                                )
                                txtStatus.text = doneMsg
                                AccessibilityHelper.announce(btnBackupStbUsb, doneMsg)
                                Toast.makeText(requireContext(), doneMsg, Toast.LENGTH_LONG).show()
                            }
                        }
                        "ali_yellow" -> {
                            // MediaStar / StarSat / Tiger Yellow Upload Menu (USB + YELLOW -> OK)
                            repository.sendRcuKey(RcuKey.USB)
                            delay(1500)
                            repository.sendRcuKey(RcuKey.YELLOW)
                            delay(700)
                            repository.sendRcuKey(RcuKey.OK)
                            exitToLiveChannels(3)
                            withContext(Dispatchers.Main) {
                                val doneMsg = I18n.tr(
                                    "دستور بکاپ‌گیری با دکمه زرد آپلود ارسال شد و پخش کانال‌ها بازگشت.",
                                    "Yellow-key USB upload backup sent and returned to live TV.",
                                    "تم إرسال أمر النسخ بالزر الأصفر والعودة للبث المباشر."
                                )
                                txtStatus.text = doneMsg
                                AccessibilityHelper.announce(btnBackupStbUsb, doneMsg)
                                Toast.makeText(requireContext(), doneMsg, Toast.LENGTH_LONG).show()
                            }
                        }
                        "gx_mini" -> {
                            // GX Chipsets (USB + RED -> OK)
                            repository.sendRcuKey(RcuKey.USB)
                            delay(1500)
                            repository.sendRcuKey(RcuKey.RED)
                            delay(500)
                            repository.sendRcuKey(RcuKey.OK)
                            exitToLiveChannels(3)
                            withContext(Dispatchers.Main) {
                                val doneMsg = I18n.tr(
                                    "دستور بکاپ‌گیری چیپست GX به رسیور ارسال شد و پخش کانال‌ها بازگشت.",
                                    "GX chipset USB backup sent and returned to live TV.",
                                    "تم إرسال أمر النسخ لمعالج GX والعودة للبث المباشر."
                                )
                                txtStatus.text = doneMsg
                                AccessibilityHelper.announce(btnBackupStbUsb, doneMsg)
                                Toast.makeText(requireContext(), doneMsg, Toast.LENGTH_LONG).show()
                            }
                        }
                        else -> {
                            // Universal / Sunplus Menu (Menu -> Right -> Down -> OK)
                            repository.sendRcuKey(RcuKey.MENU)
                            delay(1000)
                            repository.sendRcuKey(RcuKey.RIGHT)
                            delay(400)
                            repository.sendRcuKey(RcuKey.DOWN)
                            delay(400)
                            repository.sendRcuKey(RcuKey.OK)
                            exitToLiveChannels(3)
                            withContext(Dispatchers.Main) {
                                val doneMsg = I18n.tr(
                                    "دستور بکاپ‌گیری همگانی منو ارسال شد و پخش کانال‌ها بازگشت.",
                                    "Universal menu USB backup sent and returned to live TV.",
                                    "تم إرسال أمر النسخ العام والعودة للبث المباشر."
                                )
                                txtStatus.text = doneMsg
                                AccessibilityHelper.announce(btnBackupStbUsb, doneMsg)
                                Toast.makeText(requireContext(), doneMsg, Toast.LENGTH_LONG).show()
                            }
                        }
                    }
                } catch (e: Exception) {
                    withContext(Dispatchers.Main) {
                        val err = I18n.f("خطا در ارسال فرامین پشتیبان‌گیری به رسیور: {0}", e.message)
                        txtStatus.text = err
                        AccessibilityHelper.announce(btnBackupStbUsb, err)
                        Toast.makeText(requireContext(), err, Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }

        // 3. Export channel data with format chooser (Word, TXT, HTML, JSON)
        btnExportChannels.setOnClickListener {
            openFormatSelectionDialog()
        }

        // 4. View and manage saved backup files
        btnManageBackups.setOnClickListener {
            showCustomFileManagerDialog(isPlaylist = false)
        }

        // 5. Open M3U playlist creator dialog
        btnOpenPlaylistCreator.setOnClickListener {
            val channels = repository.channels.value
            val ip = repository.connectedIp.value
            if (channels.isEmpty() || ip.isBlank()) {
                val msg = I18n.t("لیست شبکه‌ها خالی است. ابتدا به رسیور متصل شوید.")
                AccessibilityHelper.announce(btnOpenPlaylistCreator, msg)
                Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            openPlaylistCreatorDialog(channels, ip)
        }

        // 6. View and manage M3U playlists
        btnManagePlaylists.setOnClickListener {
            showCustomFileManagerDialog(isPlaylist = true)
        }
    }

    private fun observeData() {
        viewLifecycleOwner.lifecycleScope.launch {
            repository.connectedIp.collect {
                updateDeviceInfo()
            }
        }
        viewLifecycleOwner.lifecycleScope.launch {
            repository.deviceModel.collect {
                updateDeviceInfo()
            }
        }
    }

    // --- Dialog to choose export format: Word, TXT, HTML, JSON ---
    private fun openFormatSelectionDialog() {
        val channels = repository.channels.value
        if (channels.isEmpty()) {
            val msg = I18n.t("لیست کانال‌ها خالی است. ابتدا به رسیور متصل شده و لیست شبکه‌ها را دریافت کنید.")
            AccessibilityHelper.announce(btnExportChannels, msg)
            Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()
            return
        }

        val formatOptions = arrayOf(
            I18n.t("۱. سند مایکروسافت ورد (.docx) - جدول زیبا و رسمی فرکانس‌ها و مشخصات"),
            I18n.t("۲. فایل متنی ساده (.txt) - جدول ستون‌بندی شده مناسب خواندن با صفحه‌خوان"),
            I18n.t("۳. فایل وب شیک و واکنش‌گرا (.html) - قالب مشکی اولد با فیلتر جستجوی لحظه‌ای"),
            I18n.t("۴. فایل داده ساختاریافته (.json) - مناسب برای بازگردانی و توسعه‌دهندگان")
        )

        MaterialAlertDialogBuilder(requireContext())
            .setTitle(I18n.t("انتخاب فرمت ذخیره‌سازی اطلاعات شبکه‌ها"))
            .setItems(formatOptions) { _, which ->
                val (formatLabel, extName) = when (which) {
                    0 -> Pair(I18n.t("سند مایکروسافت ورد"), "docx")
                    1 -> Pair(I18n.t("فایل متنی ساده"), "txt")
                    2 -> Pair(I18n.t("فایل وب HTML"), "html")
                    else -> Pair(I18n.t("فایل داده JSON"), "json")
                }

                val waitMsg = I18n.f("در حال ذخیره‌سازی {0} از {1} شبکه...", formatLabel, channels.size)
                txtStatus.visibility = View.VISIBLE
                txtStatus.text = waitMsg
                AccessibilityHelper.announce(btnExportChannels, waitMsg)

                viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
                    try {
                        val model = repository.deviceModel.value
                        val createdFile = when (which) {
                            0 -> StorageManager.exportChannelsToWordDocx(requireContext(), channels, model)
                            1 -> StorageManager.exportChannelsToTxt(requireContext(), channels, model)
                            2 -> StorageManager.exportChannelsToHtml(requireContext(), channels, model)
                            else -> StorageManager.exportChannelsToJson(requireContext(), channels, model)
                        }

                        withContext(Dispatchers.Main) {
                            val successMsg = I18n.f("{0} با موفقیت ایجاد شد: {1}", formatLabel, createdFile.name)
                            txtStatus.text = successMsg
                            AccessibilityHelper.announce(btnExportChannels, successMsg)
                            Toast.makeText(requireContext(), successMsg, Toast.LENGTH_LONG).show()
                        }
                    } catch (e: Exception) {
                        withContext(Dispatchers.Main) {
                            val err = I18n.f("خطا در ایجاد {0}: {1}", formatLabel, e.message)
                            txtStatus.text = err
                            AccessibilityHelper.announce(btnExportChannels, err)
                            Toast.makeText(requireContext(), err, Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            }
            .setNegativeButton(I18n.t("انصراف"), null)
            .show()
    }

    // --- Unified Accessible File Manager Dialog (Playlists or Saved Data Files) ---
    private fun showCustomFileManagerDialog(isPlaylist: Boolean) {
        val dialogView = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_file_manager, null)
        com.gmscreen.accessible.util.ThemeHelper.applyToViewTree(dialogView)

        val txtTitle = dialogView.findViewById<TextView>(R.id.txtDialogTitle)
        val txtCount = dialogView.findViewById<TextView>(R.id.txtFilesCount)
        val btnDeleteAll = dialogView.findViewById<MaterialButton>(R.id.btnDeleteAllFiles)
        val txtEmpty = dialogView.findViewById<TextView>(R.id.txtEmptyFiles)
        val recycler = dialogView.findViewById<RecyclerView>(R.id.recyclerFiles)
        val btnSortOrder = dialogView.findViewById<MaterialButton>(R.id.btnToggleSortOrder)
        val btnClose = dialogView.findViewById<MaterialButton>(R.id.btnCloseDialog)

        val title = if (isPlaylist) I18n.t("مدیریت فایل‌های پلی‌لیست M3U") else I18n.t("مدیریت فایل‌های ذخیره‌شده (Word, TXT, HTML, JSON)")
        txtTitle.text = title

        var isAscending = true
        val fileList = mutableListOf<File>()
        val refreshFilesList: () -> Unit = {
            fileList.clear()
            if (isPlaylist) {
                fileList.addAll(StorageManager.listPlaylistFiles(requireContext()))
            } else {
                fileList.addAll(StorageManager.listBackupFiles(requireContext()))
            }
            if (!isAscending) {
                fileList.reverse()
            }
        }
        lateinit var adapter: SavedFilesAdapter
        lateinit var dialog: AlertDialog

        refreshFilesList()

        btnSortOrder?.setOnClickListener {
            isAscending = !isAscending
            if (isAscending) {
                fileList.sortWith(StorageManager.NATURAL_FILE_COMPARATOR)
                btnSortOrder.text = I18n.t("ترتیب: صعودی (۱ به آخر)")
                btnSortOrder.contentDescription = I18n.t("ترتیب فایل‌ها: صعودی از ۱ به آخر. برای تغییر به نزولی ضربه بزنید.")
                AccessibilityHelper.announce(btnSortOrder, I18n.t("ترتیب فایل‌ها به صورت صعودی از شماره ۱ مرتب شد."))
            } else {
                fileList.sortWith(StorageManager.NATURAL_FILE_COMPARATOR.reversed())
                btnSortOrder.text = I18n.t("ترتیب: نزولی (آخر به ۱)")
                btnSortOrder.contentDescription = I18n.t("ترتیب فایل‌ها: نزولی از آخر به ۱. برای تغییر به صعودی ضربه بزنید.")
                AccessibilityHelper.announce(btnSortOrder, I18n.t("ترتیب فایل‌ها به صورت نزولی مرتب شد."))
            }
            adapter.notifyDataSetChanged()
            recycler.scrollToPosition(0)
        }

        fun updateUiState() {
            txtCount.text = I18n.f("تعداد: {0} فایل", fileList.size)
            txtCount.contentDescription = I18n.f("تعداد فایل‌های موجود: {0} فایل", fileList.size)
            if (fileList.isEmpty()) {
                txtEmpty.visibility = View.VISIBLE
                recycler.visibility = View.GONE
                btnDeleteAll.isEnabled = false
            } else {
                txtEmpty.visibility = View.GONE
                recycler.visibility = View.VISIBLE
                btnDeleteAll.isEnabled = true
            }
        }

        adapter = SavedFilesAdapter(fileList) { selectedFile, position ->
            showSingleFileActionsDialog(selectedFile, isPlaylist) { wasDeleted ->
                if (wasDeleted) {
                    fileList.removeAt(position)
                    adapter.notifyItemRemoved(position)
                    adapter.notifyItemRangeChanged(position, fileList.size - position)
                    updateUiState()
                    if (fileList.isNotEmpty()) {
                        recycler.post {
                            recycler.scrollToPosition(0)
                            val firstVh = recycler.findViewHolderForAdapterPosition(0)
                            firstVh?.itemView?.sendAccessibilityEvent(android.view.accessibility.AccessibilityEvent.TYPE_VIEW_FOCUSED)
                        }
                    }
                }
            }
        }

        recycler.layoutManager = LinearLayoutManager(requireContext())
        recycler.adapter = adapter
        updateUiState()

        btnDeleteAll.setOnClickListener {
            if (fileList.isEmpty()) return@setOnClickListener
            val count = fileList.size
            MaterialAlertDialogBuilder(requireContext())
                .setTitle(I18n.t("حذف تمام فایل‌ها"))
                .setMessage(I18n.f("آیا مطمئن هستید که می‌خواهید تمام {0} فایل موجود در این لیست را حذف کنید؟ این عمل غیرقابل بازگشت است.", count))
                .setPositiveButton(I18n.t("حذف همه")) { _, _ ->
                    var deletedCount = 0
                    for (f in fileList) {
                        if (f.delete()) deletedCount++
                    }
                    fileList.clear()
                    adapter.notifyDataSetChanged()
                    updateUiState()
                    val delMsg = I18n.f("تعداد {0} فایل با موفقیت حذف شدند.", deletedCount)
                    AccessibilityHelper.announce(dialogView, delMsg)
                    Toast.makeText(requireContext(), delMsg, Toast.LENGTH_SHORT).show()
                }
                .setNegativeButton(I18n.t("انصراف"), null)
                .show()
        }

        dialog = MaterialAlertDialogBuilder(requireContext())
            .setView(dialogView)
            .setCancelable(true)
            .create()

        btnClose.setOnClickListener {
            dialog.dismiss()
        }

        dialog.show()
        val openMsg = I18n.f("{0} باز شد. {1} فایل موجود است.", title, fileList.size)
        AccessibilityHelper.announce(dialogView, openMsg)
    }

    private fun showSingleFileActionsDialog(file: File, isPlaylist: Boolean, onResult: (Boolean) -> Unit) {
        val ext = file.extension.lowercase()
        val mimeType = when (ext) {
            "m3u", "m3u8" -> "video/x-mpegurl"
            "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
            "txt" -> "text/plain"
            "html", "htm" -> "text/html"
            "json" -> "application/json"
            else -> "*/*"
        }

        val openLabel = when {
            isPlaylist -> I18n.t("۱. پخش در پلیرهای گوشی (VLC، MX Player و...)")
            ext == "docx" -> I18n.t("۱. باز کردن سند در مایکروسافت ورد")
            ext == "txt" -> I18n.t("۱. باز کردن فایل متنی در ویرایشگر")
            ext in listOf("html", "htm") -> I18n.t("۱. باز کردن و مشاهده در مرورگر گوشی")
            ext == "json" -> I18n.t("۱. مشاهده مشخصات فایل داده ساختاریافته")
            else -> I18n.t("۱. باز کردن فایل")
        }

        val options = arrayOf(
            openLabel,
            I18n.t("۲. اشتراک‌گذاری فایل (شبکه‌های اجتماعی، ایمیل یا بلوتوث)"),
            I18n.t("۳. حذف این فایل")
        )

        MaterialAlertDialogBuilder(requireContext())
            .setTitle(file.name)
            .setItems(options) { _, which ->
                when (which) {
                    0 -> {
                        if (ext == "json") {
                            showBackupFileInfo(file)
                        } else {
                            openFileWithExternalApp(file, mimeType)
                        }
                        onResult(false)
                    }
                    1 -> {
                        shareFile(file, mimeType)
                        onResult(false)
                    }
                    2 -> {
                        MaterialAlertDialogBuilder(requireContext())
                            .setTitle(I18n.t("تأیید حذف فایل"))
                            .setMessage(I18n.f("آیا از حذف دائمی فایل \"{0}\" اطمینان دارید؟", file.name))
                            .setPositiveButton(I18n.t("بله، حذف شود")) { _, _ ->
                                val deleted = file.delete()
                                if (deleted) {
                                    val delMsg = I18n.f("فایل {0} حذف شد.", file.name)
                                    AccessibilityHelper.announce(requireView(), delMsg)
                                    Toast.makeText(requireContext(), delMsg, Toast.LENGTH_SHORT).show()
                                    onResult(true)
                                } else {
                                    Toast.makeText(requireContext(), I18n.t("خطا در حذف فایل"), Toast.LENGTH_SHORT).show()
                                    onResult(false)
                                }
                            }
                            .setNegativeButton(I18n.t("انصراف")) { _, _ ->
                                onResult(false)
                            }
                            .show()
                    }
                }
            }
            .setNegativeButton(I18n.t("انصراف")) { _, _ ->
                onResult(false)
            }
            .show()
    }

    private fun showBackupFileInfo(file: File) {
        val channels = StorageManager.loadBackupChannels(file)
        val count = channels?.size ?: 0
        val sizeKb = (file.length() + 1023) / 1024
        val msg = I18n.f("این فایل پشتیبان شامل اطلاعات {0} شبکه است (حجم: {1} کیلوبایت).", count, sizeKb)
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(I18n.t("اطلاعات فایل پشتیبان JSON"))
            .setMessage(msg)
            .setPositiveButton(I18n.t("متوجه شدم"), null)
            .show()
        AccessibilityHelper.announce(requireView(), msg)
    }

    private fun openFileWithExternalApp(file: File, mimeType: String) {
        try {
            val uri = FileProvider.getUriForFile(requireContext(), "${requireContext().packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, mimeType)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
            startActivity(intent)
        } catch (e: Exception) {
            val err = I18n.f("برنامه‌ای برای باز کردن این فایل یافت نشد: {0}", e.message)
            Toast.makeText(requireContext(), err, Toast.LENGTH_SHORT).show()
        }
    }

    private fun shareFile(file: File, mimeType: String) {
        try {
            val uri = FileProvider.getUriForFile(requireContext(), "${requireContext().packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            startActivity(Intent.createChooser(intent, I18n.t("اشتراک‌گذاری فایل")))
        } catch (e: Exception) {
            Toast.makeText(requireContext(), I18n.t("خطا در اشتراک‌گذاری"), Toast.LENGTH_SHORT).show()
        }
    }

    // --- M3U Playlist Creator Dialog ---
    private fun openPlaylistCreatorDialog(allChannels: List<Channel>, hostIp: String) {
        val dialogView = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_playlist_creator, null)
        com.gmscreen.accessible.util.ThemeHelper.applyToViewTree(dialogView)

        val txtCount = dialogView.findViewById<TextView>(R.id.txtSelectedCount)
        val btnPlaylistMode = dialogView.findViewById<MaterialButton>(R.id.btnPlaylistMode)
        val btnChannelTypeFilter = dialogView.findViewById<MaterialButton>(R.id.btnChannelTypeFilter)
        val btnSelectAll = dialogView.findViewById<MaterialButton>(R.id.btnSelectAll)
        val btnDeselectAll = dialogView.findViewById<MaterialButton>(R.id.btnDeselectAll)
        val edtSearch = dialogView.findViewById<EditText>(R.id.edtSearchChannel)
        val recycler = dialogView.findViewById<RecyclerView>(R.id.recyclerChannels)
        val btnGenerate = dialogView.findViewById<MaterialButton>(R.id.btnGeneratePlaylists)
        val btnClose = dialogView.findViewById<MaterialButton>(R.id.btnCloseDialog)

        var playlistModeIndex = 0 // 0: تک‌تک (پیش‌فرض), 1: جامع, 2: هر دو
        val modeOptions = arrayOf(
            I18n.t("فایل‌های مجزا برای هر شبکه (تک‌تک)"),
            I18n.t("یک فایل جامع برای تمام شبکه‌ها"),
            I18n.t("هر دو حالت (مجزا و فایل جامع)")
        )

        btnPlaylistMode.text = modeOptions[playlistModeIndex]
        btnPlaylistMode.contentDescription = I18n.f("حالت ساخت: {0}", modeOptions[playlistModeIndex])

        btnPlaylistMode.setOnClickListener {
            MaterialAlertDialogBuilder(requireContext())
                .setTitle(I18n.t("حالت ساخت پلی‌لیست"))
                .setSingleChoiceItems(modeOptions, playlistModeIndex) { dlg, which ->
                    playlistModeIndex = which
                    val selectedText = modeOptions[which]
                    btnPlaylistMode.text = selectedText
                    btnPlaylistMode.contentDescription = I18n.f("حالت ساخت: {0}", selectedText)
                    AccessibilityHelper.announce(btnPlaylistMode, selectedText)
                    dlg.dismiss()
                }
                .setNegativeButton(I18n.t("انصراف"), null)
                .show()
        }

        var channelTypeFilterIndex = 0 // 0: همه, 1: تلویزیون, 2: رادیو
        val filterOptions = arrayOf(
            I18n.t("همه شبکه‌ها (تلویزیون و رادیو)"),
            I18n.t("فقط شبکه‌های تلویزیونی"),
            I18n.t("فقط شبکه‌های رادیویی")
        )
        btnChannelTypeFilter.text = filterOptions[channelTypeFilterIndex]
        btnChannelTypeFilter.contentDescription = I18n.f("نوع شبکه: {0}", filterOptions[channelTypeFilterIndex])

        val selectedSet = HashSet<Channel>(allChannels)
        var filteredList = allChannels.toList()

        lateinit var dialog: AlertDialog
        lateinit var adapter: PlaylistChannelAdapter

        fun getActiveList(): List<Channel> {
            val byType = when (channelTypeFilterIndex) {
                1 -> allChannels.filter { !it.isRadio }
                2 -> allChannels.filter { it.isRadio }
                else -> allChannels
            }
            val query = edtSearch.text?.toString()?.trim() ?: ""
            return if (query.isEmpty()) byType else byType.filter {
                it.serviceName.contains(query, ignoreCase = true) ||
                it.channelNumber.toString().contains(query)
            }
        }

        fun updateCountText() {
            val countText = I18n.f("انتخاب شده: {0} از {1}", selectedSet.size, allChannels.size)
            txtCount.text = countText
            txtCount.contentDescription = countText
        }

        btnChannelTypeFilter.setOnClickListener {
            MaterialAlertDialogBuilder(requireContext())
                .setTitle(I18n.t("انتخاب نوع شبکه‌ها"))
                .setSingleChoiceItems(filterOptions, channelTypeFilterIndex) { dlg, which ->
                    channelTypeFilterIndex = which
                    val opt = filterOptions[which]
                    btnChannelTypeFilter.text = opt
                    btnChannelTypeFilter.contentDescription = I18n.f("نوع شبکه: {0}", opt)
                    AccessibilityHelper.announce(btnChannelTypeFilter, opt)
                    filteredList = getActiveList()
                    adapter.updateList(filteredList)
                    updateCountText()
                    dlg.dismiss()
                }
                .setNegativeButton(I18n.t("انصراف"), null)
                .show()
        }

        adapter = PlaylistChannelAdapter(filteredList, selectedSet) {
            updateCountText()
        }

        recycler.layoutManager = LinearLayoutManager(requireContext())
        recycler.adapter = adapter
        updateCountText()

        btnSelectAll.setOnClickListener {
            val curActive = getActiveList()
            selectedSet.addAll(curActive)
            adapter.notifyDataSetChanged()
            updateCountText()
            val msg = I18n.f("{0} شبکه انتخاب شد", curActive.size)
            AccessibilityHelper.announce(btnSelectAll, msg)
        }

        btnDeselectAll.contentDescription = I18n.t("لغو انتخاب همه شبکه‌ها")
        btnDeselectAll.setOnClickListener {
            selectedSet.clear()
            adapter.notifyDataSetChanged()
            updateCountText()
            val msg = I18n.t("لغو انتخاب همه انجام شد")
            AccessibilityHelper.announce(btnDeselectAll, msg)
        }

        edtSearch.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                filteredList = getActiveList()
                adapter.updateList(filteredList)
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        btnGenerate.setOnClickListener {
            if (selectedSet.isEmpty()) {
                val err = I18n.t("هیچ شبکه‌ای انتخاب نشده است.")
                AccessibilityHelper.announce(btnGenerate, err)
                Toast.makeText(requireContext(), err, Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val doIndiv = (playlistModeIndex == 0 || playlistModeIndex == 2)
            val doComb = (playlistModeIndex == 1 || playlistModeIndex == 2)

            val selectedChannelsOrdered = allChannels.filter { selectedSet.contains(it) }

            btnGenerate.isEnabled = false
            btnGenerate.text = I18n.t("در حال ساخت پلی‌لیست...")
            val progressMsg = I18n.t("در حال تولید فایل‌های پلی‌لیست M3U و استعلام فرکانس‌ها...")
            AccessibilityHelper.announce(btnGenerate, progressMsg)

            viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
                try {
                    // 1. Wake STB RTSP daemon if receiver is connected
                    if (repository.isConnected.value && hostIp.isNotBlank()) {
                        repository.client.sendCmd(1009, expectReply = false)
                        if (repository.client.transponders.isEmpty()) {
                            repository.client.fetchTransponders()
                        }
                    }

                    // 2. Pre-generate proper SAT>IP URL for each selected channel
                    val urlMap = mutableMapOf<String, String>()
                    for (ch in selectedChannelsOrdered) {
                        var satipQuery: String? = null
                        if (repository.isConnected.value) {
                            satipQuery = repository.client.buildSatIpQuery(ch)
                        }
                        val streamUrl = if (!satipQuery.isNullOrBlank()) {
                            val cleanQ = if (satipQuery.startsWith("?")) satipQuery else "?$satipQuery"
                            "rtsp://$hostIp:554/$cleanQ"
                        } else {
                            val prog = if (ch.serviceId.length >= 4) ch.serviceId.takeLast(4) else "0001"
                            "rtsp://$hostIp:554/?pids=0&prognumber=$prog"
                        }
                        urlMap[ch.serviceId] = streamUrl
                    }

                    val created = StorageManager.exportPlaylists(
                        context = requireContext(),
                        channels = selectedChannelsOrdered,
                        hostIp = hostIp,
                        doIndividual = doIndiv,
                        doCombined = doComb,
                        channelUrls = urlMap
                    )

                    withContext(Dispatchers.Main) {
                        val successMsg = I18n.f("تعداد {0} فایل لیست پخش ام تری یو با موفقیت ساخته شد.", created)
                        txtStatus.text = successMsg
                        AccessibilityHelper.announce(txtStatus, successMsg)
                        Toast.makeText(requireContext(), successMsg, Toast.LENGTH_LONG).show()
                        dialog.dismiss()
                    }
                } catch (e: Exception) {
                    withContext(Dispatchers.Main) {
                        btnGenerate.isEnabled = true
                        btnGenerate.text = I18n.t("ساخت پلی‌لیست")
                        val errMsg = I18n.f("خطا در ساخت پلی‌لیست: {0}", e.message)
                        Toast.makeText(requireContext(), errMsg, Toast.LENGTH_SHORT).show()
                        AccessibilityHelper.announce(btnGenerate, errMsg)
                    }
                }
            }
        }

        dialog = MaterialAlertDialogBuilder(requireContext())
            .setView(dialogView)
            .setCancelable(true)
            .create()

        btnClose.setOnClickListener {
            dialog.dismiss()
        }

        dialog.show()
        val openMsg = I18n.f("پنجره ساخت لیست پخش باز شد. {0} شبکه آماده انتخاب است.", allChannels.size)
        AccessibilityHelper.announce(dialogView, openMsg)
    }

    // --- Saved Files RecyclerView Adapter ---
    private class SavedFilesAdapter(
        private val files: List<File>,
        private val onItemClick: (File, Int) -> Unit
    ) : RecyclerView.Adapter<SavedFilesAdapter.ViewHolder>() {

        class ViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
            val imgIcon: ImageView = itemView.findViewById(R.id.imgFileIcon)
            val txtName: TextView = itemView.findViewById(R.id.txtFileName)
            val txtInfo: TextView = itemView.findViewById(R.id.txtFileInfo)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
            val v = LayoutInflater.from(parent.context).inflate(R.layout.item_saved_file, parent, false)
            com.gmscreen.accessible.util.ThemeHelper.applyToViewTree(v)
            return ViewHolder(v)
        }

        override fun getItemCount(): Int = files.size

        override fun onBindViewHolder(holder: ViewHolder, position: Int) {
            val file = files[position]
            holder.txtName.text = file.name

            val ext = file.extension.uppercase()
            val sizeKb = (file.length() + 1023) / 1024
            val dateStr = SimpleDateFormat("yyyy/MM/dd HH:mm", Locale.getDefault()).format(Date(file.lastModified()))
            holder.txtInfo.text = "$ext • $sizeKb KB • $dateStr"

            // Set appropriate icon
            when (ext) {
                "M3U", "M3U8" -> holder.imgIcon.setImageResource(android.R.drawable.ic_media_play)
                "DOCX" -> holder.imgIcon.setImageResource(android.R.drawable.ic_menu_agenda)
                "TXT" -> holder.imgIcon.setImageResource(android.R.drawable.ic_menu_edit)
                "HTML", "HTM" -> holder.imgIcon.setImageResource(android.R.drawable.ic_menu_view)
                "JSON" -> holder.imgIcon.setImageResource(android.R.drawable.ic_menu_save)
                else -> holder.imgIcon.setImageResource(android.R.drawable.ic_menu_agenda)
            }

            val desc = I18n.f("{0}، فرمت {1}، حجم {2} کیلوبایت. برای گزینه‌های باز کردن، اشتراک‌گذاری یا حذف دو بار ضربه بزنید.", file.name, ext, sizeKb)
            holder.itemView.contentDescription = desc

            holder.itemView.setOnClickListener {
                onItemClick(file, holder.adapterPosition)
            }
        }
    }

    // --- RecyclerView Adapter for channel selection in playlist dialog ---
    private class PlaylistChannelAdapter(
        private var list: List<Channel>,
        private val selectedSet: HashSet<Channel>,
        private val onSelectionChanged: () -> Unit
    ) : RecyclerView.Adapter<PlaylistChannelAdapter.ViewHolder>() {

        fun updateList(newList: List<Channel>) {
            list = newList
            notifyDataSetChanged()
        }

        class ViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
            val chk: MaterialCheckBox = itemView.findViewById(R.id.chkChannel)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
            val v = LayoutInflater.from(parent.context).inflate(R.layout.item_playlist_channel, parent, false)
            com.gmscreen.accessible.util.ThemeHelper.applyToViewTree(v)
            return ViewHolder(v)
        }

        override fun getItemCount(): Int = list.size

        override fun onBindViewHolder(holder: ViewHolder, position: Int) {
            val ch = list[position]
            val typeTag = if (ch.isRadio) I18n.t("[رادیو]") else I18n.t("[تلویزیون]")
            val label = String.format(Locale.US, "%03d - %s %s", position + 1, ch.serviceName, typeTag)

            holder.chk.text = label
            val isChecked = selectedSet.contains(ch)
            holder.chk.isChecked = isChecked
            holder.chk.contentDescription = "$label: ${if (isChecked) I18n.t("انتخاب شده") else I18n.t("انتخاب نشده")}"

            holder.chk.setOnClickListener {
                if (holder.chk.isChecked) {
                    selectedSet.add(ch)
                    AccessibilityHelper.announce(holder.chk, I18n.f("انتخاب شد: {0}", label))
                } else {
                    selectedSet.remove(ch)
                    AccessibilityHelper.announce(holder.chk, I18n.f("لغو شد: {0}", label))
                }
                onSelectionChanged()
            }
        }
    }
}
