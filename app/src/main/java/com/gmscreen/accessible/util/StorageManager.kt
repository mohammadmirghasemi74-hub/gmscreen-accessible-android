package com.gmscreen.accessible.util

import com.gmscreen.accessible.util.I18n
import android.content.Context
import android.os.Build
import android.os.Environment
import com.gmscreen.accessible.data.model.Channel
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object StorageManager {

    private const val ROOT_DIR_NAME = "GMScreen"
    private const val DIR_RECORDINGS = "recordings"
    private const val DIR_BACKUPS = "backups"
    private const val DIR_PLAYLISTS = "playlists"

    fun getAppRootDir(context: Context): File {
        // 1. If permission is granted or older Android, use /sdcard/GMScreen
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R || Environment.isExternalStorageManager()) {
            try {
                val externalStorage = Environment.getExternalStorageDirectory()
                val rootDir = File(externalStorage, ROOT_DIR_NAME)
                if (rootDir.exists() || rootDir.mkdirs()) {
                    if (rootDir.canWrite()) return rootDir
                }
            } catch (_: Exception) {}
        }

        // 2. Fallback to app external storage (guaranteed 100% writeable without permissions)
        val extAppDir = context.getExternalFilesDir(null) ?: context.filesDir
        val fallbackRoot = File(extAppDir, ROOT_DIR_NAME)
        if (!fallbackRoot.exists()) fallbackRoot.mkdirs()
        return fallbackRoot
    }

    fun getRecordingsDir(context: Context): File {
        val appConfig = AppConfig(context)
        val custom = appConfig.customRecordingsDir
        if (custom.isNotBlank()) {
            val customDir = File(custom)
            if (customDir.exists() || customDir.mkdirs()) {
                if (customDir.canWrite()) return customDir
            }
        }
        val root = getAppRootDir(context)
        val dir = File(root, DIR_RECORDINGS)
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun getBackupsDir(context: Context): File {
        val root = getAppRootDir(context)
        val dir = File(root, DIR_BACKUPS)
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun getPlaylistsDir(context: Context): File {
        val root = getAppRootDir(context)
        val dir = File(root, DIR_PLAYLISTS)
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun getChannelRecordingsDir(context: Context, channelName: String): File {
        val safeCh = channelName.replace(Regex("[\\\\/*?:\"<>|]"), "_").trim().ifEmpty { "Channel" }
        val channelDir = File(getRecordingsDir(context), safeCh)
        if (!channelDir.exists()) channelDir.mkdirs()
        return channelDir
    }

    fun generateRecordingFile(
        context: Context,
        channelName: String,
        isAudioOnly: Boolean,
        customExtension: String? = null,
        customName: String = ""
    ): File {
        val appConfig = AppConfig(context)
        val ext = when {
            !customExtension.isNullOrBlank() -> if (customExtension.startsWith(".")) customExtension else ".$customExtension"
            isAudioOnly -> {
                val f = appConfig.audioRecFormat.lowercase()
                if (f.startsWith(".")) f else ".$f"
            }
            else -> {
                val f = appConfig.videoRecFormat.lowercase()
                if (f.startsWith(".")) f else ".$f"
            }
        }

        val primaryChannelDir = getChannelRecordingsDir(context, channelName)
        var recCounter = appConfig.getNextRecordingNumber()

        var fileName = JalaliCalendar.formatRecordingFilename(
            pattern = appConfig.recNamingPattern,
            recCounter = recCounter,
            channelName = channelName,
            ext = ext,
            customName = customName
        )

        var targetFile = File(primaryChannelDir, fileName)
        while (targetFile.exists()) {
            recCounter = appConfig.getNextRecordingNumber()
            fileName = JalaliCalendar.formatRecordingFilename(
                pattern = appConfig.recNamingPattern,
                recCounter = recCounter,
                channelName = channelName,
                ext = ext,
                customName = customName
            )
            targetFile = File(primaryChannelDir, fileName)
        }

        // Verify write access; if blocked by Scoped Storage, fallback safely to app storage
        try {
            if (!primaryChannelDir.exists()) primaryChannelDir.mkdirs()
            val testFos = FileOutputStream(targetFile, true)
            testFos.close()
        } catch (_: Exception) {
            val appStorageDir = File(
                File(context.getExternalFilesDir(null) ?: context.filesDir, DIR_RECORDINGS),
                primaryChannelDir.name
            )
            if (!appStorageDir.exists()) appStorageDir.mkdirs()
            targetFile = File(appStorageDir, fileName)
            try {
                val test2 = FileOutputStream(targetFile, true)
                test2.close()
            } catch (_: Exception) {}
        }

        return targetFile
    }

    fun saveBackupChannels(context: Context, channels: List<Channel>, modelName: String): File {
        val timeStamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
        val cleanModel = modelName.ifBlank { "STB" }.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        val file = File(getBackupsDir(context), "Backup_${cleanModel}_$timeStamp.json")
        val json = Gson().toJson(channels)
        file.writeText(json, Charsets.UTF_8)
        return file
    }

    fun loadBackupChannels(file: File): List<Channel>? {
        return try {
            val json = file.readText(Charsets.UTF_8)
            val type = object : TypeToken<List<Channel>>() {}.type
            Gson().fromJson(json, type)
        } catch (e: Exception) {
            null
        }
    }

    fun exportM3uPlaylist(
        context: Context,
        channels: List<Channel>,
        hostIp: String,
        channelUrls: Map<String, String>? = null
    ): File {
        val file = File(getPlaylistsDir(context), "gm_screen_channels.m3u")
        val sb = StringBuilder()
        sb.append("#EXTM3U\n")
        for (ch in channels) {
            val url = channelUrls?.get(ch.serviceId) ?: ch.toSatIpUrl(hostIp)
            sb.append("#EXTINF:-1 tvg-id=\"${ch.serviceId}\",${ch.serviceName}\n")
            sb.append("$url\n")
        }
        file.writeText(sb.toString(), Charsets.UTF_8)
        return file
    }

    fun exportPlaylists(
        context: Context,
        channels: List<Channel>,
        hostIp: String,
        doIndividual: Boolean,
        doCombined: Boolean,
        channelUrls: Map<String, String>? = null
    ): Int {
        var createdCount = 0
        val targetDir = getPlaylistsDir(context)
        val timeStamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())

        fun sanitizeFilename(name: String): String {
            return name.replace(Regex("[\\\\/*?:\"<>|]"), "_").trim().ifEmpty { "Channel" }
        }

        if (doIndividual) {
            channels.forEachIndexed { idx, ch ->
                val num = idx + 1
                val safeName = sanitizeFilename(ch.serviceName)
                val fileName = String.format(Locale.US, "%03d - %s.m3u", num, safeName)
                val file = File(targetDir, fileName)
                val url = channelUrls?.get(ch.serviceId) ?: ch.toSatIpUrl(hostIp)
                val radioAttr = if (ch.isRadio) " radio=\"true\"" else ""
                val lines = listOf(
                    "#EXTM3U",
                    "#EXTINF:-1 tvg-id=\"${ch.serviceId}\"$radioAttr,${ch.serviceName}",
                    url
                )
                file.writeText(lines.joinToString("\n") + "\n", Charsets.UTF_8)
                createdCount++
            }
        }

        if (doCombined) {
            val fileName = "All_Selected_Channels_$timeStamp.m3u"
            val file = File(targetDir, fileName)
            val sb = StringBuilder()
            sb.append("#EXTM3U\n")
            channels.forEach { ch ->
                val url = channelUrls?.get(ch.serviceId) ?: ch.toSatIpUrl(hostIp)
                val radioAttr = if (ch.isRadio) " radio=\"true\"" else ""
                sb.append("#EXTINF:-1 tvg-id=\"${ch.serviceId}\"$radioAttr,${ch.serviceName}\n")
                sb.append("$url\n")
            }
            file.writeText(sb.toString(), Charsets.UTF_8)
            createdCount++
        }

        return createdCount
    }

    fun exportChannelsToWordDocx(
        context: Context,
        channels: List<Channel>,
        stbModel: String
    ): File {
        val timeStamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
        val destFile = File(getBackupsDir(context), "Channels_List_$timeStamp.docx")

        val contentTypes = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/>
</Types>"""

        val rels = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/>
</Relationships>"""

        fun esc(text: String?): String {
            return (text ?: "")
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&apos;")
        }

        val headers = listOf(
            Pair(I18n.t("ردیف"), 1000),
            Pair(I18n.t("نام شبکه"), 3200),
            Pair(I18n.t("نوع"), 1300),
            Pair(I18n.t("ماهواره"), 2200),
            Pair(I18n.t("فرکانس"), 1400),
            Pair(I18n.t("پلاریته"), 1100),
            Pair(I18n.t("سیمبل‌ریت"), 1400)
        )

        val hdrSb = StringBuilder()
        hdrSb.append("<w:tr><w:trPr><w:tblHeader/><w:bidi/></w:trPr>")
        for ((hTitle, w) in headers) {
            hdrSb.append("<w:tc><w:tcPr><w:tcW w:w=\"$w\" w:type=\"dxa\"/><w:shd w:val=\"clear\" w:color=\"auto\" w:fill=\"2B6CB0\"/></w:tcPr>")
            hdrSb.append("<w:p><w:pPr><w:jc w:val=\"center\"/><w:bidi/></w:pPr>")
            hdrSb.append("<w:r><w:rPr><w:rFonts w:ascii=\"Tahoma\" w:cs=\"Tahoma\"/><w:b/><w:sz w:val=\"22\"/><w:szCs w:val=\"22\"/><w:color w:val=\"FFFFFF\"/><w:rtl/></w:rPr>")
            hdrSb.append("<w:t>${esc(hTitle)}</w:t></w:r></w:p></w:tc>")
        }
        hdrSb.append("</w:tr>")

        val rowsSb = StringBuilder()
        rowsSb.append(hdrSb)

        channels.forEachIndexed { idx, ch ->
            val rowIdx = idx + 1
            val name = ch.serviceName.ifBlank { I18n.f("شبکه {0}", rowIdx) }
            val chType = if (ch.isRadio) I18n.t("رادیویی") else I18n.t("تلویزیونی")
            val satName = ch.satelliteName.ifBlank { if (ch.satIndex > 0) I18n.f("ماهواره #{0}", ch.satIndex) else I18n.t("نامشخص") }
            val freq = if (ch.frequency > 0) ch.frequency.toString() else "-"
            val pol = "-"
            val sr = "-"

            val rowData = listOf(
                Pair(rowIdx.toString(), 1000),
                Pair(name, 3200),
                Pair(chType, 1300),
                Pair(satName, 2200),
                Pair(freq, 1400),
                Pair(pol, 1100),
                Pair(sr, 1400)
            )

            val bgColor = if (rowIdx % 2 == 0) "F7FAFC" else "FFFFFF"
            rowsSb.append("<w:tr><w:trPr><w:bidi/></w:trPr>")
            for ((valText, w) in rowData) {
                rowsSb.append("<w:tc><w:tcPr><w:tcW w:w=\"$w\" w:type=\"dxa\"/><w:shd w:val=\"clear\" w:color=\"auto\" w:fill=\"$bgColor\"/></w:tcPr>")
                rowsSb.append("<w:p><w:pPr><w:jc w:val=\"center\"/><w:bidi/></w:pPr>")
                rowsSb.append("<w:r><w:rPr><w:rFonts w:ascii=\"Tahoma\" w:cs=\"Tahoma\"/><w:sz w:val=\"20\"/><w:szCs w:val=\"20\"/><w:rtl/></w:rPr>")
                rowsSb.append("<w:t>${esc(valText)}</w:t></w:r></w:p></w:tc>")
            }
            rowsSb.append("</w:tr>")
        }

        val tblXml = """<w:tbl>
  <w:tblPr>
    <w:tblW w:w="0" w:type="auto"/>
    <w:jc w:val="center"/>
    <w:bidiVisual/>
    <w:tblBorders>
      <w:top w:val="single" w:sz="6" w:space="0" w:color="CBD5E0"/>
      <w:left w:val="single" w:sz="6" w:space="0" w:color="CBD5E0"/>
      <w:bottom w:val="single" w:sz="6" w:space="0" w:color="CBD5E0"/>
      <w:right w:val="single" w:sz="6" w:space="0" w:color="CBD5E0"/>
      <w:insideH w:val="single" w:sz="4" w:space="0" w:color="E2E8F0"/>
      <w:insideV w:val="single" w:sz="4" w:space="0" w:color="E2E8F0"/>
    </w:tblBorders>
  </w:tblPr>
  $rowsSb
</w:tbl>"""

        val titleText = esc(I18n.f("لیست شبکه‌ها و مشخصات فرکانس رسیور {0}", stbModel.ifBlank { I18n.t("متصل") }).trim())
        val summaryText = esc(I18n.f("تعداد کل شبکه‌ها: {0}", channels.size))

        val docXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
  <w:body>
    <w:p><w:pPr><w:jc w:val="center"/><w:bidi/></w:pPr>
      <w:r><w:rPr><w:rFonts w:ascii="Tahoma" w:cs="Tahoma"/><w:b/><w:sz w:val="34"/><w:szCs w:val="34"/><w:color w:val="1A365D"/><w:rtl/></w:rPr>
        <w:t>$titleText</w:t></w:r></w:p>
    <w:p><w:pPr><w:jc w:val="center"/><w:bidi/></w:pPr>
      <w:r><w:rPr><w:rFonts w:ascii="Tahoma" w:cs="Tahoma"/><w:sz w:val="22"/><w:szCs w:val="22"/><w:color w:val="4A5568"/><w:rtl/></w:rPr>
        <w:t>$summaryText</w:t></w:r></w:p>
    <w:p/>
    $tblXml
    <w:sectPr><w:bidi/></w:sectPr>
  </w:body>
</w:document>"""

        destFile.parentFile?.mkdirs()
        val zos = java.util.zip.ZipOutputStream(java.io.FileOutputStream(destFile))
        fun addZipEntry(name: String, content: String) {
            val entry = java.util.zip.ZipEntry(name)
            zos.putNextEntry(entry)
            val bytes = content.toByteArray(Charsets.UTF_8)
            zos.write(bytes, 0, bytes.size)
            zos.closeEntry()
        }
        addZipEntry("[Content_Types].xml", contentTypes)
        addZipEntry("_rels/.rels", rels)
        addZipEntry("word/document.xml", docXml)
        zos.finish()
        zos.close()

        return destFile
    }

    fun exportChannelsToTxt(
        context: Context,
        channels: List<Channel>,
        stbModel: String
    ): File {
        val timeStamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
        val dateDisplay = SimpleDateFormat("yyyy/MM/dd - HH:mm:ss", Locale.getDefault()).format(Date())
        val destFile = File(getBackupsDir(context), "Channels_List_$timeStamp.txt")

        val sb = StringBuilder()
        sb.append("========================================================================================\n")
        sb.append(I18n.f("           لیست جامع شبکه‌ها و مشخصات فرکانس رسیور {0}\n", stbModel.ifBlank { I18n.t("متصل") }))
        sb.append("========================================================================================\n")
        sb.append(I18n.f("تاریخ خروجی: {0}\n", dateDisplay))
        val tvCount = channels.count { !it.isRadio }
        val radioCount = channels.count { it.isRadio }
        sb.append(I18n.f("تعداد کل شبکه‌ها: {0}  (شبکه‌های تلویزیونی: {1} | شبکه‌های رادیویی: {2})\n", channels.size, tvCount, radioCount))
        sb.append("----------------------------------------------------------------------------------------\n")
        sb.append(String.format(Locale.US, "%-6s | %-30s | %-12s | %-10s | %-8s\n", I18n.t("ردیف"), I18n.t("نام شبکه"), I18n.t("نوع"), I18n.t("کیفیت"), I18n.t("وضعیت")))
        sb.append("----------------------------------------------------------------------------------------\n")

        channels.forEachIndexed { idx, ch ->
            val num = if (ch.realChannelNum > 0) ch.realChannelNum else (idx + 1)
            val typeStr = if (ch.isRadio) I18n.t("رادیو") else I18n.t("تلویزیون")
            val hdStr = if (ch.isHd) "HD" else "SD"
            val lockStr = if (ch.isLocked) I18n.t("قفل") else I18n.t("آزاد")
            val name = ch.serviceName.take(30)
            sb.append(String.format(Locale.US, "%-6d | %-30s | %-12s | %-10s | %-8s\n", num, name, typeStr, hdStr, lockStr))
        }

        sb.append("========================================================================================\n")
        sb.append(I18n.t("تولید شده توسط نرم‌افزار دسترس‌پذیر GMScreen\n"))

        destFile.parentFile?.mkdirs()
        destFile.writeText(sb.toString(), Charsets.UTF_8)
        return destFile
    }

    fun exportChannelsToHtml(
        context: Context,
        channels: List<Channel>,
        stbModel: String
    ): File {
        val timeStamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
        val dateDisplay = SimpleDateFormat("yyyy/MM/dd - HH:mm:ss", Locale.getDefault()).format(Date())
        val destFile = File(getBackupsDir(context), "Channels_List_$timeStamp.html")

        val tvCount = channels.count { !it.isRadio }
        val radioCount = channels.count { it.isRadio }

        val htmlLang = I18n.currentLang()
        val htmlDir = if (I18n.isRtl()) "rtl" else "ltr"
        val connectedLbl = stbModel.ifBlank { I18n.tr("متصل", "Connected", "المتصل") }
        val htmlDocTitle = I18n.tr(
            "لیست شبکه‌های رسیور $connectedLbl",
            "STB Channel List — $connectedLbl",
            "قائمة قنوات الرسيفر $connectedLbl"
        )
        val htmlH1 = I18n.tr(
            "لیست شبکه‌ها و فرکانس‌های رسیور $connectedLbl",
            "STB Channels & Frequencies — $connectedLbl",
            "قائمة القنوات والترددات للرسيفر $connectedLbl"
        )
        val htmlDateLbl = I18n.tr(
            "تاریخ و زمان تهیه گزارش: $dateDisplay",
            "Generated on: $dateDisplay",
            "تاريخ ووقت التقرير: $dateDisplay"
        )
        val badgeTotal = I18n.tr("مجموع: ${channels.size} شبکه", "Total: ${channels.size} Channels", "المجموع: ${channels.size} قناة")
        val badgeTv = I18n.tr("تلویزیون: $tvCount", "TV: $tvCount", "تلفاز: $tvCount")
        val badgeRadio = I18n.tr("رادیو: $radioCount", "Radio: $radioCount", "راديو: $radioCount")
        val searchPh = I18n.tr("جستجوی سریع شبکه یا شماره...", "Quick search channel or number...", "بحث سريع عن قناة أو رقم...")
        val colNum = I18n.tr("شماره", "No.", "الرقم")
        val colName = I18n.tr("نام شبکه", "Channel Name", "اسم القناة")
        val colMedia = I18n.tr("نوع رسانه", "Media", "النوع")
        val colQuality = I18n.tr("کیفیت", "Quality", "الجودة")
        val colStatus = I18n.tr("وضعیت", "Status", "الحالة")

        val sb = StringBuilder()
        sb.append("""<!DOCTYPE html>
<html lang="$htmlLang" dir="$htmlDir">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>$htmlDocTitle</title>
    <style>
        :root {
            --bg: #0B0F19;
            --card-bg: #151D2A;
            --text-primary: #F1F5F9;
            --text-secondary: #94A3B8;
            --accent-blue: #38BDF8;
            --accent-green: #34D399;
            --accent-amber: #FBBF24;
            --border: #334155;
            --row-even: #1E293B;
            --row-odd: #151D2A;
            --row-hover: #2E3E56;
        }
        body {
            font-family: system-ui, -apple-system, 'Segoe UI', Tahoma, Arial, sans-serif;
            background-color: var(--bg);
            color: var(--text-primary);
            margin: 0;
            padding: 20px;
            direction: rtl;
        }
        .container {
            max-width: 1100px;
            margin: 0 auto;
        }
        .header {
            background: linear-gradient(135deg, #1E293B 0%, #0F172A 100%);
            border: 1px solid var(--border);
            border-radius: 16px;
            padding: 24px;
            margin-bottom: 20px;
            text-align: center;
            box-shadow: 0 10px 25px rgba(0,0,0,0.5);
        }
        h1 {
            margin: 0 0 10px 0;
            font-size: 24px;
            color: var(--accent-blue);
        }
        .badges {
            display: flex;
            justify-content: center;
            gap: 12px;
            flex-wrap: wrap;
            margin-top: 15px;
        }
        .badge {
            background: rgba(56, 189, 248, 0.15);
            border: 1px solid var(--accent-blue);
            color: var(--accent-blue);
            padding: 6px 14px;
            border-radius: 20px;
            font-size: 14px;
            font-weight: bold;
        }
        .badge.green {
            background: rgba(52, 211, 153, 0.15);
            border-color: var(--accent-green);
            color: var(--accent-green);
        }
        .badge.amber {
            background: rgba(251, 191, 36, 0.15);
            border-color: var(--accent-amber);
            color: var(--accent-amber);
        }
        .search-box {
            width: 100%;
            box-sizing: border-box;
            background: #1E293B;
            border: 1px solid var(--border);
            border-radius: 12px;
            color: var(--text-primary);
            font-size: 16px;
            padding: 12px 16px;
            margin-bottom: 20px;
            outline: none;
        }
        .search-box:focus {
            border-color: var(--accent-blue);
        }
        table {
            width: 100%;
            border-collapse: collapse;
            background: var(--card-bg);
            border-radius: 14px;
            overflow: hidden;
            border: 1px solid var(--border);
        }
        th, td {
            padding: 12px 14px;
            text-align: center;
        }
        th {
            background: #1E293B;
            color: var(--accent-blue);
            font-size: 15px;
            border-bottom: 2px solid var(--border);
        }
        tr:nth-child(even) { background-color: var(--row-even); }
        tr:nth-child(odd) { background-color: var(--row-odd); }
        tr:hover { background-color: var(--row-hover); }
        .ch-name {
            font-weight: bold;
            text-align: start;
        }
        .tag {
            padding: 3px 8px;
            border-radius: 6px;
            font-size: 12px;
            font-weight: bold;
        }
        .tag-tv { background: #0369A1; color: #E0F2FE; }
        .tag-radio { background: #B45309; color: #FEF3C7; }
        .tag-hd { background: #047857; color: #D1FAE5; }
        .tag-free { color: var(--accent-green); }
        .tag-locked { color: #F87171; }
        @media print {
            body { background: white; color: black; }
            .header, table { border: 1px solid #ccc; box-shadow: none; background: white; }
            th { background: #f0f0f0; color: black; }
            tr:nth-child(even), tr:nth-child(odd) { background: white; }
            .search-box { display: none; }
        }
    </style>
</head>
<body>
    <div class="container">
        <div class="header">
            <h1>$htmlH1</h1>
            <p style="color: var(--text-secondary); margin: 0;">$htmlDateLbl</p>
            <div class="badges">
                <span class="badge">$badgeTotal</span>
                <span class="badge green">$badgeTv</span>
                <span class="badge amber">$badgeRadio</span>
            </div>
        </div>
        <input type="text" id="searchInput" class="search-box" placeholder="$searchPh" onkeyup="filterTable()">
        <table id="channelsTable">
            <thead>
                <tr>
                    <th style="width: 80px;">$colNum</th>
                    <th style="text-align: start;">$colName</th>
                    <th style="width: 120px;">$colMedia</th>
                    <th style="width: 100px;">$colQuality</th>
                    <th style="width: 100px;">$colStatus</th>
                </tr>
            </thead>
            <tbody>
""")

        channels.forEachIndexed { idx, ch ->
            val num = if (ch.realChannelNum > 0) ch.realChannelNum else (idx + 1)
            val typeClass = if (ch.isRadio) "tag-radio" else "tag-tv"
            val typeText = if (ch.isRadio) I18n.t("رادیو") else I18n.t("تلویزیون")
            val hdBadge = if (ch.isHd) "<span class='tag tag-hd'>HD</span>" else "<span style='color: var(--text-secondary);'>SD</span>"
            val lockClass = if (ch.isLocked) "tag-locked" else "tag-free"
            val lockText = if (ch.isLocked) I18n.t("قفل") else I18n.t("آزاد")
            sb.append("<tr>")
            sb.append("<td><strong>$num</strong></td>")
            sb.append("<td class='ch-name'>${ch.serviceName}</td>")
            sb.append("<td><span class='tag $typeClass'>$typeText</span></td>")
            sb.append("<td>$hdBadge</td>")
            sb.append("<td><span class='$lockClass'>$lockText</span></td>")
            sb.append("</tr>\n")
        }

        sb.append("""
            </tbody>
        </table>
    </div>
    <script>
        function filterTable() {
            var input = document.getElementById("searchInput");
            var filter = input.value.toLowerCase();
            var trs = document.getElementById("channelsTable").getElementsByTagName("tr");
            for (var i = 1; i < trs.length; i++) {
                var text = trs[i].textContent || trs[i].innerText;
                trs[i].style.display = text.toLowerCase().indexOf(filter) > -1 ? "" : "none";
            }
        }
    </script>
</body>
</html>
""")

        destFile.parentFile?.mkdirs()
        destFile.writeText(sb.toString(), Charsets.UTF_8)
        return destFile
    }

    fun exportChannelsToJson(
        context: Context,
        channels: List<Channel>,
        stbModel: String
    ): File {
        val timeStamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
        val destFile = File(getBackupsDir(context), "Channels_Backup_$timeStamp.json")
        val gson = com.google.gson.GsonBuilder().setPrettyPrinting().create()
        val json = gson.toJson(channels)
        destFile.parentFile?.mkdirs()
        destFile.writeText(json, Charsets.UTF_8)
        return destFile
    }

    private val RECORDED_EXTENSIONS = listOf(".ts", ".mp4", ".mkv", ".mp3", ".m4a", ".wav", ".aac", ".ogg")

    private fun collectFilesRecursively(dir: File, result: MutableList<File>) {
        val list = dir.listFiles() ?: return
        for (item in list) {
            if (item.isDirectory) {
                collectFilesRecursively(item, result)
            } else if (item.isFile) {
                val nameLower = item.name.lowercase()
                if (RECORDED_EXTENSIONS.any { nameLower.endsWith(it) }) {
                    if (result.none { it.absolutePath == item.absolutePath }) {
                        result.add(item)
                    }
                }
            }
        }
    }

    fun listRecordedFiles(context: Context): List<File> {
        val files = mutableListOf<File>()

        // 1. Files from primary root (/sdcard/GMScreen/recordings)
        try {
            val primaryDir = File(File(Environment.getExternalStorageDirectory(), ROOT_DIR_NAME), DIR_RECORDINGS)
            if (primaryDir.exists()) {
                collectFilesRecursively(primaryDir, files)
            }
        } catch (_: Exception) {}

        // 2. Files from app external files dir
        try {
            val appDir = File(context.getExternalFilesDir(null) ?: context.filesDir, DIR_RECORDINGS)
            if (appDir.exists()) {
                collectFilesRecursively(appDir, files)
            }
        } catch (_: Exception) {}

        return files.sortedByDescending { it.lastModified() }
    }

    fun deleteAllRecordings(context: Context): Int {
        val files = listRecordedFiles(context)
        var count = 0
        for (f in files) {
            try {
                if (f.delete()) count++
            } catch (_: Exception) {}
        }

        // Clean up empty channel folders
        val cleanupDirs = listOf(
            File(File(Environment.getExternalStorageDirectory(), ROOT_DIR_NAME), DIR_RECORDINGS),
            File(context.getExternalFilesDir(null) ?: context.filesDir, DIR_RECORDINGS)
        )
        for (baseDir in cleanupDirs) {
            try {
                val subDirs = baseDir.listFiles { d -> d.isDirectory } ?: emptyArray()
                for (sd in subDirs) {
                    val remaining = sd.listFiles()
                    if (remaining.isNullOrEmpty()) {
                        sd.delete()
                    }
                }
            } catch (_: Exception) {}
        }

        return count
    }

    val NATURAL_FILE_COMPARATOR = Comparator<File> { f1, f2 ->
        val name1 = f1.name
        val name2 = f2.name
        val regex = Regex("\\d+")
        val match1 = regex.find(name1)
        val match2 = regex.find(name2)
        if (match1 != null && match2 != null) {
            val num1 = match1.value.toLongOrNull() ?: 0L
            val num2 = match2.value.toLongOrNull() ?: 0L
            val cmp = num1.compareTo(num2)
            if (cmp != 0) cmp else name1.compareTo(name2, ignoreCase = true)
        } else {
            name1.compareTo(name2, ignoreCase = true)
        }
    }

    fun listBackupFiles(context: Context): List<File> {
        val dir = getBackupsDir(context)
        return dir.listFiles { f ->
            f.isFile && (f.name.endsWith(".json", ignoreCase = true) ||
                         f.name.endsWith(".sdx", ignoreCase = true) ||
                         f.name.endsWith(".docx", ignoreCase = true) ||
                         f.name.endsWith(".txt", ignoreCase = true) ||
                         f.name.endsWith(".html", ignoreCase = true) ||
                         f.name.endsWith(".htm", ignoreCase = true))
        }?.sortedWith(NATURAL_FILE_COMPARATOR) ?: emptyList()
    }

    fun listPlaylistFiles(context: Context): List<File> {
        val dir = getPlaylistsDir(context)
        return dir.listFiles { f -> f.isFile && f.name.endsWith(".m3u", ignoreCase = true) }
            ?.sortedWith(NATURAL_FILE_COMPARATOR) ?: emptyList()
    }
}
