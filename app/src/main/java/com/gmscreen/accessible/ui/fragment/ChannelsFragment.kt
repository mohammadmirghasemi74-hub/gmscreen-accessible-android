package com.gmscreen.accessible.ui.fragment

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.HorizontalScrollView
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton
import com.gmscreen.accessible.GMScreenApplication
import com.gmscreen.accessible.R
import com.gmscreen.accessible.data.model.Channel
import com.gmscreen.accessible.player.SatIpStreamPlayer
import com.gmscreen.accessible.protocol.RcuKey
import com.gmscreen.accessible.ui.adapter.ChannelsAdapter
import com.gmscreen.accessible.util.AccessibilityHelper
import com.gmscreen.accessible.util.I18n
import com.gmscreen.accessible.util.StorageManager
import com.gmscreen.accessible.util.ThemeHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class ChannelsFragment : Fragment() {

    private lateinit var layoutAudioPlayingBar: LinearLayout
    private lateinit var txtAudioPlayingChannel: TextView
    private lateinit var btnStopAudioPlayback: MaterialButton
    private lateinit var btnToggleRecordAudioInBar: MaterialButton
    private lateinit var btnTvRadioToggle: MaterialButton
    private lateinit var btnSatelliteFilter: MaterialButton
    private lateinit var edtSearch: EditText
    private lateinit var btnClearSearch: ImageButton
    private lateinit var txtChannelCount: TextView
    private lateinit var recyclerViewChannels: RecyclerView
    private lateinit var layoutBottomChannelActions: LinearLayout
    private lateinit var btnBottomRecordings: MaterialButton
    private lateinit var btnBottomMic: MaterialButton
    private lateinit var btnBottomRefresh: MaterialButton
    private lateinit var layoutJumpButtons: LinearLayout
    private lateinit var btnJumpToFirstChannel: MaterialButton
    private lateinit var btnJumpToLastChannel: MaterialButton
    private lateinit var cardNowPlayingSpotlight: LinearLayout
    private lateinit var txtNowPlayingSpotlight: TextView
    private lateinit var scrollChannelDock: HorizontalScrollView
    private lateinit var btnDockPlayVideo: MaterialButton
    private lateinit var btnDockPlayAudio: MaterialButton
    private lateinit var btnDockRecVideo: MaterialButton
    private lateinit var btnDockRecAudio: MaterialButton
    private lateinit var btnDockEpg: MaterialButton
    private lateinit var btnDockInfo: MaterialButton

    private var isAudioStreaming = false
    private var currentAudioChannel: Channel? = null

    private val audioPlayerListener = object : com.gmscreen.accessible.player.AudioStreamPlayer.AudioPlayerListener {
        override fun onPlaybackStateChanged(isPlaying: Boolean, channel: Channel?) {
            if (!isAdded) return
            activity?.runOnUiThread {
                if (channel != null) {
                    currentAudioChannel = channel
                    isAudioStreaming = isPlaying
                    layoutAudioPlayingBar.visibility = View.VISIBLE
                    txtAudioPlayingChannel.text = if (isPlaying) I18n.f("در حال پخش صوتی: {0}", channel.serviceName) else I18n.f("پخش متوقف موقت: {0}", channel.serviceName)
                    updateAudioBarRecordBtn(com.gmscreen.accessible.player.StreamRecorderManager.isRecording)
                } else {
                    currentAudioChannel = null
                    isAudioStreaming = false
                    layoutAudioPlayingBar.visibility = View.GONE
                }
            }
        }
    }
    private var channelsAdapter: ChannelsAdapter? = null

    private var isRadioMode = false
    private var selectedSatelliteId: Int = -1 // -1 means all satellites
    private var searchQuery: String = ""
    private var announceJob: Job? = null
    private var activeStandbyDialog: androidx.appcompat.app.AlertDialog? = null
    private var isCheckingStandby = false

    private val repository get() = GMScreenApplication.instance.repository
    private val appConfig get() = GMScreenApplication.instance.appConfig

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        val view = inflater.inflate(R.layout.fragment_channels, container, false)

        layoutAudioPlayingBar = view.findViewById(R.id.layoutAudioPlayingBar)
        txtAudioPlayingChannel = view.findViewById(R.id.txtAudioPlayingChannel)
        btnStopAudioPlayback = view.findViewById(R.id.btnStopAudioPlayback)
        btnToggleRecordAudioInBar = view.findViewById(R.id.btnToggleRecordAudioInBar)
        btnTvRadioToggle = view.findViewById(R.id.btnTvRadioToggle)
        btnSatelliteFilter = view.findViewById(R.id.btnSatelliteFilter)
        edtSearch = view.findViewById(R.id.edtSearch)
        btnClearSearch = view.findViewById(R.id.btnClearSearch)
        txtChannelCount = view.findViewById(R.id.txtChannelCount)
        recyclerViewChannels = view.findViewById(R.id.recyclerViewChannels)
        layoutBottomChannelActions = view.findViewById(R.id.layoutBottomChannelActions)
        btnBottomRecordings = view.findViewById(R.id.btnBottomRecordings)
        btnBottomMic = view.findViewById(R.id.btnBottomMic)
        btnBottomRefresh = view.findViewById(R.id.btnBottomRefresh)
        layoutJumpButtons = view.findViewById(R.id.layoutJumpButtons)
        btnJumpToFirstChannel = view.findViewById(R.id.btnJumpToFirstChannel)
        btnJumpToLastChannel = view.findViewById(R.id.btnJumpToLastChannel)
        cardNowPlayingSpotlight = view.findViewById(R.id.cardNowPlayingSpotlight)
        txtNowPlayingSpotlight = view.findViewById(R.id.txtNowPlayingSpotlight)
        scrollChannelDock = view.findViewById(R.id.scrollChannelDock)
        btnDockPlayVideo = view.findViewById(R.id.btnDockPlayVideo)
        btnDockPlayAudio = view.findViewById(R.id.btnDockPlayAudio)
        btnDockRecVideo = view.findViewById(R.id.btnDockRecVideo)
        btnDockRecAudio = view.findViewById(R.id.btnDockRecAudio)
        btnDockEpg = view.findViewById(R.id.btnDockEpg)
        btnDockInfo = view.findViewById(R.id.btnDockInfo)

        ThemeHelper.applyToViewTree(view)

        recyclerViewChannels.layoutManager = LinearLayoutManager(requireContext())
        recyclerViewChannels.setHasFixedSize(true)
        recyclerViewChannels.setItemViewCacheSize(20)

        setupAudioPlayerBar()
        setupControls()
        updateStudioDockUI()
        updateJumpButtonsUI()
        observeData()

        return view
    }

    private val audioBarRecorderListener = object : com.gmscreen.accessible.player.StreamRecorderManager.StreamStateListener {
        override fun onStreamingStarted(httpUrl: String) {}
        override fun onStreamingStopped() {}
        override fun onRecordingProgress(bytesWritten: Long) {}
        override fun onError(error: String) {}
        override fun onRecordingStarted(file: java.io.File) {
            activity?.runOnUiThread { if (isAdded) updateAudioBarRecordBtn(true) }
        }
        override fun onRecordingStopped(file: java.io.File, totalBytes: Long) {
            activity?.runOnUiThread { if (isAdded) updateAudioBarRecordBtn(false) }
        }
    }

    private fun setupAudioPlayerBar() {
        updateAudioBarRecordBtn(com.gmscreen.accessible.player.StreamRecorderManager.isRecording)
        com.gmscreen.accessible.player.StreamRecorderManager.addListener(audioBarRecorderListener)
        com.gmscreen.accessible.player.AudioStreamPlayer.addListener(audioPlayerListener)
        val activeAudioCh = com.gmscreen.accessible.player.AudioStreamPlayer.currentChannel
        if (activeAudioCh != null) {
            currentAudioChannel = activeAudioCh
            isAudioStreaming = com.gmscreen.accessible.player.AudioStreamPlayer.isPlaying
            layoutAudioPlayingBar.visibility = View.VISIBLE
            txtAudioPlayingChannel.text = if (isAudioStreaming) I18n.f("در حال پخش صوتی: {0}", activeAudioCh.serviceName) else I18n.f("پخش متوقف موقت: {0}", activeAudioCh.serviceName)
        }

        btnToggleRecordAudioInBar.setOnClickListener {
            val ch = currentAudioChannel ?: repository.currentChannel.value
            val ip = repository.connectedIp.value
            if (ch == null || ip.isBlank()) {
                Toast.makeText(requireContext(), I18n.t("مشخصات کانال یافت نشد"), Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            if (com.gmscreen.accessible.player.StreamRecorderManager.isRecording) {
                viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
                    val file = com.gmscreen.accessible.player.StreamRecorderManager.stopRecording()
                    withContext(Dispatchers.Main) {
                        updateAudioBarRecordBtn(false)
                        val msg = I18n.f("ضبط صوتی متوقف و ذخیره شد: {0}", file?.name ?: "")
                        AccessibilityHelper.announce(btnToggleRecordAudioInBar, msg)
                        Toast.makeText(requireContext(), msg, Toast.LENGTH_LONG).show()
                    }
                }
            } else {
                com.gmscreen.accessible.util.StoragePermissionHelper.ensureStoragePermissionForRecording(requireActivity()) {
                    viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
                        val file = com.gmscreen.accessible.player.StreamRecorderManager.startRecording(
                            requireContext(),
                            repository.client,
                            ip,
                            ch,
                            isAudioOnly = true
                        )
                        withContext(Dispatchers.Main) {
                            if (file != null) {
                                updateAudioBarRecordBtn(true)
                                val msg = I18n.f("ضبط صوتی شبکه {0} روی گوشی آغاز شد", ch.serviceName)
                                AccessibilityHelper.announce(btnToggleRecordAudioInBar, msg)
                                Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()
                            } else {
                                Toast.makeText(requireContext(), I18n.t("خطا در شروع ضبط صوتی"), Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                }
            }
        }

        btnStopAudioPlayback.setOnClickListener {
            stopAudioPlayback()
            val msg = I18n.t("پخش صوتی شبکه متوقف شد")
            AccessibilityHelper.announce(txtChannelCount, msg)
            Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()
        }
    }

    private fun updateAudioBarRecordBtn(isRecording: Boolean) {
        if (::btnToggleRecordAudioInBar.isInitialized) {
            if (isRecording) {
                btnToggleRecordAudioInBar.text = I18n.t("■ توقف ضبط")
                btnToggleRecordAudioInBar.contentDescription = I18n.t("توقف ضبط صوتی گوشی")
                btnToggleRecordAudioInBar.setBackgroundColor(ContextCompat.getColor(requireContext(), R.color.primary))
            } else {
                val audFmt = appConfig.audioRecFormat.uppercase()
                btnToggleRecordAudioInBar.text = I18n.f("● ضبط ({0})", audFmt)
                btnToggleRecordAudioInBar.contentDescription = I18n.f("شروع ضبط صوتی با فرمت {0} روی حافظه گوشی", audFmt)
                btnToggleRecordAudioInBar.setBackgroundColor(ContextCompat.getColor(requireContext(), R.color.accent_red))
            }
        }
        if (::btnDockRecVideo.isInitialized && ::btnDockRecAudio.isInitialized) {
            if (isRecording) {
                val stopText = I18n.tr("توقف ضبط", "Stop Rec", "إيقاف التسجيل")
                btnDockRecVideo.text = stopText
                btnDockRecVideo.contentDescription = stopText
                btnDockRecVideo.setBackgroundColor(ContextCompat.getColor(requireContext(), R.color.accent_yellow))
                btnDockRecVideo.setTextColor(ContextCompat.getColor(requireContext(), R.color.black))
                btnDockRecAudio.text = stopText
                btnDockRecAudio.contentDescription = stopText
                btnDockRecAudio.setBackgroundColor(ContextCompat.getColor(requireContext(), R.color.accent_yellow))
                btnDockRecAudio.setTextColor(ContextCompat.getColor(requireContext(), R.color.black))
            } else {
                btnDockRecVideo.setText(R.string.dock_rec_video)
                btnDockRecVideo.contentDescription = getString(R.string.dock_rec_video)
                btnDockRecVideo.setBackgroundColor(ContextCompat.getColor(requireContext(), R.color.accent_red))
                btnDockRecVideo.setTextColor(ContextCompat.getColor(requireContext(), R.color.white))
                btnDockRecAudio.setText(R.string.dock_rec_audio)
                btnDockRecAudio.contentDescription = getString(R.string.dock_rec_audio)
                btnDockRecAudio.setBackgroundColor(ContextCompat.getColor(requireContext(), R.color.accent_purple))
                btnDockRecAudio.setTextColor(ContextCompat.getColor(requireContext(), R.color.white))
            }
        }
    }

    private fun setupControls() {
        updateTvRadioToggleUI()

        btnTvRadioToggle.setOnClickListener {
            isRadioMode = !isRadioMode
            updateTvRadioToggleUI()
            filterChannels()
            val modeText = if (isRadioMode) I18n.t("رادیویی") else I18n.t("تلویزیونی")
            val count = (recyclerViewChannels.adapter as? ChannelsAdapter)?.itemCount ?: 0
            AccessibilityHelper.announce(recyclerViewChannels, I18n.f("حالت به کانال‌های {0} تغییر کرد. {1} کانال پیدا شد", modeText, count))
            recyclerViewChannels.scrollToPosition(0)

            if (repository.isConnected.value) {
                val targetMode = if (isRadioMode) 1 else 0
                if (repository.currentStbMode != targetMode) {
                    viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
                        repository.sendRcuKey(com.gmscreen.accessible.protocol.RcuKey.TV_RADIO)
                        repository.currentStbMode = targetMode
                    }
                }
            }
        }

        btnSatelliteFilter.text = I18n.t("فیلتر ماهواره: همه ماهواره‌ها")
        btnSatelliteFilter.contentDescription = I18n.t("فیلتر ماهواره: همه ماهواره‌ها")
        btnSatelliteFilter.setOnClickListener {
            showSatelliteSelectionDialog()
        }

        btnClearSearch.setOnClickListener {
            edtSearch.text.clear()
            btnClearSearch.visibility = View.GONE
            edtSearch.clearFocus()
            val imm = requireContext().getSystemService(android.content.Context.INPUT_METHOD_SERVICE) as? android.view.inputmethod.InputMethodManager
            imm?.hideSoftInputFromWindow(edtSearch.windowToken, 0)
            recyclerViewChannels.requestFocus()
            AccessibilityHelper.announce(recyclerViewChannels, I18n.t("جستجو پاک شد. تمام کانال‌ها نمایش داده شدند"))
        }

        btnJumpToFirstChannel.setOnClickListener {
            val adapter = channelsAdapter ?: return@setOnClickListener
            if (adapter.itemCount > 0) {
                val lm = recyclerViewChannels.layoutManager as? LinearLayoutManager
                lm?.scrollToPositionWithOffset(0, 0)
                recyclerViewChannels.postDelayed({
                    val vh = recyclerViewChannels.findViewHolderForAdapterPosition(0)
                    vh?.itemView?.requestFocus()
                    vh?.itemView?.sendAccessibilityEvent(android.view.accessibility.AccessibilityEvent.TYPE_VIEW_FOCUSED)
                    val firstCh = adapter.getChannels().firstOrNull()
                    val name = firstCh?.serviceName ?: I18n.t("کانال اول")
                    AccessibilityHelper.announce(recyclerViewChannels, I18n.f("پرش به ابتدای لیست: کانال ۱، {0}", name))
                }, 150)
            }
        }

        btnJumpToLastChannel.setOnClickListener {
            val adapter = channelsAdapter ?: return@setOnClickListener
            val count = adapter.itemCount
            if (count > 0) {
                val lastIdx = count - 1
                val lm = recyclerViewChannels.layoutManager as? LinearLayoutManager
                lm?.scrollToPositionWithOffset(lastIdx, 0)
                recyclerViewChannels.postDelayed({
                    val vh = recyclerViewChannels.findViewHolderForAdapterPosition(lastIdx)
                    vh?.itemView?.requestFocus()
                    vh?.itemView?.sendAccessibilityEvent(android.view.accessibility.AccessibilityEvent.TYPE_VIEW_FOCUSED)
                    val lastCh = adapter.getChannels().lastOrNull()
                    val name = lastCh?.serviceName ?: I18n.t("کانال آخر")
                    AccessibilityHelper.announce(recyclerViewChannels, I18n.f("پرش به انتهای لیست: کانال {0}، {1}", count, name))
                }, 150)
            }
        }

        btnBottomRefresh.setOnClickListener {
            refreshChannelsFromStb()
        }

        btnBottomRecordings.setOnClickListener {
            com.gmscreen.accessible.util.RecordingsDialogHelper.showRecordingsDialog(requireContext(), btnBottomRecordings)
        }

        val withActiveChannel: ((Channel) -> Unit) -> Unit = { action ->
            val target = repository.currentChannel.value
                ?: (recyclerViewChannels.adapter as? ChannelsAdapter)?.getChannels()?.firstOrNull()
                ?: repository.channels.value.firstOrNull()
            if (target == null) {
                Toast.makeText(
                    requireContext(),
                    I18n.tr("هیچ کانالی انتخاب یا دریافت نشده است", "No channel selected or loaded", "لم يتم تحديد أو تحميل أي قناة"),
                    Toast.LENGTH_SHORT
                ).show()
            } else {
                action(target)
            }
        }
        val toggleDockPhoneRec: (Boolean) -> Unit = { isAudioOnly ->
            if (com.gmscreen.accessible.player.StreamRecorderManager.isRecording) {
                viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
                    val file = com.gmscreen.accessible.player.StreamRecorderManager.stopRecording()
                    val durStr = com.gmscreen.accessible.player.StreamRecorderManager.formatDurationPersian(
                        com.gmscreen.accessible.player.StreamRecorderManager.lastRecordingDurationSeconds
                    )
                    val mb = String.format(java.util.Locale.US, "%.2f", (file?.length() ?: 0L) / (1024.0 * 1024.0))
                    withContext(Dispatchers.Main) {
                        updateAudioBarRecordBtn(false)
                        val msg = I18n.tr(
                            "ضبط گوشی متوقف و با مدت $durStr و حجم $mb مگابایت ذخیره شد",
                            "Recording stopped ($durStr, $mb MB saved)",
                            "تم إيقاف التسجيل وحفظه ($durStr، $mb ميجابايت)"
                        )
                        AccessibilityHelper.announce(recyclerViewChannels, msg)
                        Toast.makeText(requireContext(), msg, Toast.LENGTH_LONG).show()
                    }
                }
            } else {
                withActiveChannel { ch -> startPhoneRecordingFromChannel(ch, forceAudioOnly = isAudioOnly) }
            }
        }
        btnDockPlayVideo.setOnClickListener { withActiveChannel { playVideoOnPhone(it) } }
        btnDockPlayAudio.setOnClickListener { withActiveChannel { playAudioOnPhone(it) } }
        btnDockRecVideo.setOnClickListener { toggleDockPhoneRec(false) }
        btnDockRecAudio.setOnClickListener { toggleDockPhoneRec(true) }
        btnDockEpg.setOnClickListener { withActiveChannel { showChannelEpgDialog(it) } }
        btnDockInfo.setOnClickListener { withActiveChannel { showChannelInfoDialog(it) } }

        setupVoiceAssistantButton()

        updateBottomActionsUI()

        edtSearch.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                searchQuery = s?.toString()?.trim() ?: ""
                btnClearSearch.visibility = if (searchQuery.isNotEmpty()) View.VISIBLE else View.GONE
                filterChannels()

                announceJob?.cancel()
                if (edtSearch.hasFocus()) {
                    announceJob = viewLifecycleOwner.lifecycleScope.launch {
                        delay(400)
                        val count = (recyclerViewChannels.adapter as? ChannelsAdapter)?.itemCount ?: 0
                        AccessibilityHelper.announce(recyclerViewChannels, I18n.f("{0} کانال پیدا شد", count))
                    }
                }
            }
            override fun afterTextChanged(s: Editable?) {}
        })
    }

    private fun updateTvRadioToggleUI() {
        if (isRadioMode) {
            btnTvRadioToggle.text = I18n.t("رادیو (فعال)")
            btnTvRadioToggle.contentDescription = I18n.t("در حال حاضر در حالت رادیو هستید. ضربه بزنید تا به شبکه‌های تلویزیونی تغییر کند")
            btnTvRadioToggle.setBackgroundColor(ContextCompat.getColor(requireContext(), R.color.secondary))
        } else {
            btnTvRadioToggle.text = I18n.t("تلویزیون (فعال)")
            btnTvRadioToggle.contentDescription = I18n.t("در حال حاضر در حالت تلویزیون هستید. ضربه بزنید تا به شبکه‌های رادیویی تغییر کند")
            btnTvRadioToggle.setBackgroundColor(ContextCompat.getColor(requireContext(), R.color.primary))
        }
    }

    private fun refreshChannelsFromStb() {
        val ip = repository.connectedIp.value
        if (ip.isBlank() || !repository.isConnected.value) {
            AccessibilityHelper.announce(txtChannelCount, I18n.t("رسیور متصل نیست"))
            Toast.makeText(requireContext(), I18n.t("رسیور متصل نیست"), Toast.LENGTH_SHORT).show()
            return
        }

        btnBottomRefresh.isEnabled = false
        AccessibilityHelper.announce(txtChannelCount, I18n.t("در حال دریافت شبکه‌ها از رسیور..."))
        txtChannelCount.text = I18n.t("در حال دریافت اطلاعات از رسیور...")

        viewLifecycleOwner.lifecycleScope.launch {
            try {
                repository.refreshData()
                val allCh = repository.channels.value
                val count = allCh.size
                if (count > 0) {
                    val radioCount = allCh.count { it.isRadio }
                    val tvCount = count - radioCount
                    AccessibilityHelper.announce(txtChannelCount, I18n.f("به‌روزرسانی انجام شد. {0} کانال شامل {1} تلویزیونی و {2} رادیویی دریافت شد.", count, tvCount, radioCount))
                } else {
                    AccessibilityHelper.announce(txtChannelCount, I18n.t("شبکه‌ای از رسیور دریافت نشد."))
                }
            } catch (e: Exception) {
                AccessibilityHelper.announce(txtChannelCount, I18n.t("خطا در دریافت شبکه‌ها از رسیور."))
            } finally {
                btnBottomRefresh.isEnabled = true
            }
        }
    }

    private fun showSatelliteSelectionDialog() {
        val allChannels = repository.channels.value
        if (allChannels.isEmpty()) {
            Toast.makeText(requireContext(), I18n.t("هنوز شبکه‌ای دریافت نشده است"), Toast.LENGTH_SHORT).show()
            return
        }

        val satChannelCounts = mutableMapOf<Int, Int>()
        for (c in allChannels) {
            satChannelCounts[c.satIndex] = (satChannelCounts[c.satIndex] ?: 0) + 1
        }

        val allSats = repository.satellites.value
        val satNameMap = allSats.associate { it.satelliteId to it.satelliteName }

        val activeSats = satChannelCounts.keys.sorted().map { satId ->
            val name = satNameMap[satId] ?: I18n.f("ماهواره #{0}", satId)
            Triple(satId, name, satChannelCounts[satId] ?: 0)
        }

        val items = mutableListOf<String>()
        items.add(I18n.f("همه ماهواره‌ها ({0} شبکه)", allChannels.size))
        for (sat in activeSats) {
            items.add(I18n.f("{0} ({1} شبکه)", sat.second, sat.third))
        }

        var selectedIndex = 0
        if (selectedSatelliteId != -1) {
            val idx = activeSats.indexOfFirst { it.first == selectedSatelliteId }
            if (idx >= 0) {
                selectedIndex = idx + 1
            } else {
                selectedSatelliteId = -1
            }
        }

        MaterialAlertDialogBuilder(requireContext())
            .setTitle(I18n.t("انتخاب و فیلتر ماهواره‌های فعال"))
            .setSingleChoiceItems(items.toTypedArray(), selectedIndex) { dialog, which ->
                if (which == 0) {
                    selectedSatelliteId = -1
                    btnSatelliteFilter.text = I18n.t("فیلتر ماهواره: همه ماهواره‌ها")
                    btnSatelliteFilter.contentDescription = I18n.t("فیلتر ماهواره: همه ماهواره‌ها")
                    AccessibilityHelper.announce(btnSatelliteFilter, I18n.t("فیلتر ماهواره: همه ماهواره‌ها"))
                } else {
                    val sat = activeSats.getOrNull(which - 1)
                    if (sat != null) {
                        selectedSatelliteId = sat.first
                        btnSatelliteFilter.text = I18n.f("فیلتر ماهواره: {0}", sat.second)
                        btnSatelliteFilter.contentDescription = I18n.f("فیلتر ماهواره: {0}", sat.second)
                        AccessibilityHelper.announce(btnSatelliteFilter, I18n.f("فیلتر ماهواره: {0}، شامل {1} شبکه", sat.second, sat.third))
                    }
                }
                filterChannels()
                dialog.dismiss()
            }
            .setNegativeButton(I18n.t("انصراف"), null)
            .show()
    }

    private var hasAnnouncedChannelsIntro = false
    private var hasAutoSelectedSatOnConnect = false
    private var lastObservedPlayingPid: String? = null
    private var suppressChannelAnnounceUntil = 0L

    private fun observeData() {
        hasAnnouncedChannelsIntro = GMScreenApplication.instance.hasAnnouncedChannelsIntroInSession
        hasAutoSelectedSatOnConnect = GMScreenApplication.instance.hasAutoSelectedSatInSession
        viewLifecycleOwner.lifecycleScope.launch {
            repository.channels.collect { allCh ->
                if (allCh.isEmpty()) {
                    hasAnnouncedChannelsIntro = false
                    hasAutoSelectedSatOnConnect = false
                    GMScreenApplication.instance.hasAnnouncedChannelsIntroInSession = false
                    GMScreenApplication.instance.hasAutoSelectedSatInSession = false
                    filterChannels()
                    return@collect
                }
                if (appConfig.autoSelectCurrentSatellite && !hasAutoSelectedSatOnConnect) {
                    val playingCh = repository.currentChannel.value
                    if (playingCh != null && playingCh.satIndex >= 0) {
                        hasAutoSelectedSatOnConnect = true
                        GMScreenApplication.instance.hasAutoSelectedSatInSession = true
                        selectedSatelliteId = playingCh.satIndex
                        val satTitle = playingCh.satelliteName.ifBlank { I18n.f("ماهواره #{0}", playingCh.satIndex) }
                        btnSatelliteFilter.text = I18n.f("فیلتر ماهواره: {0}", satTitle)
                        btnSatelliteFilter.contentDescription = I18n.f("فیلتر ماهواره: {0}", satTitle)
                    }
                }
                filterChannels()
                if (!hasAnnouncedChannelsIntro) {
                    hasAnnouncedChannelsIntro = true
                    GMScreenApplication.instance.hasAnnouncedChannelsIntroInSession = true
                    val radioCount = allCh.count { it.isRadio }
                    val tvCount = allCh.size - radioCount
                    val playingCh = repository.currentChannel.value

                    val introMsg = I18n.f("تعداد کل {0} کانال با موفقیت دریافت شد: شامل {1} شبکه تلویزیونی و {2} شبکه رادیویی.", allCh.size, tvCount, radioCount)
                    AccessibilityHelper.announce(txtChannelCount, introMsg)

                    // Cooldown: prevent external channel monitor from cutting off the announcement
                    suppressChannelAnnounceUntil = System.currentTimeMillis() + 8000L
                    lastObservedPlayingPid = playingCh?.serviceId

                    if (playingCh != null) {
                        // Delay initial jump and focus by 4.5 seconds so TalkBack finishes reading the full intro first
                        recyclerViewChannels.postDelayed({
                            if (isAdded) {
                                focusAndScrollToChannel(playingCh, isInitial = true, announce = true)
                            }
                        }, 4500L)
                    }
                }
            }
        }

        viewLifecycleOwner.lifecycleScope.launch {
            repository.currentChannel.collect { currCh ->
                if (::cardNowPlayingSpotlight.isInitialized) {
                    if (currCh != null) {
                        cardNowPlayingSpotlight.visibility = View.VISIBLE
                        val numLabel = currCh.realChannelNum.takeIf { it > 0 } ?: 1
                        val satLabel = currCh.satelliteName.takeIf { it.isNotBlank() }?.let { " • $it" } ?: ""
                        val hdTag = if (currCh.isHd) " • HD" else ""
                        txtNowPlayingSpotlight.text = I18n.tr(
                            "در حال پخش (#$numLabel): ${currCh.serviceName}$hdTag$satLabel",
                            "Now Playing (#$numLabel): ${currCh.serviceName}$hdTag$satLabel",
                            "قيد التشغيل (#$numLabel): ${currCh.serviceName}$hdTag$satLabel"
                        )
                    } else {
                        cardNowPlayingSpotlight.visibility = View.GONE
                    }
                }
                if (currCh != null) {
                    if (currCh.serviceId != lastObservedPlayingPid) {
                        val wasFirstTime = (lastObservedPlayingPid == null)
                        lastObservedPlayingPid = currCh.serviceId
                        if (!wasFirstTime && hasAnnouncedChannelsIntro && System.currentTimeMillis() > suppressChannelAnnounceUntil) {
                            focusAndScrollToChannel(currCh, isInitial = false, announce = true)
                        } else {
                            recyclerViewChannels.post {
                                channelsAdapter?.setCurrentPlayingChannel(currCh.serviceId)
                            }
                        }
                    }
                }
            }
        }
    }

    private fun focusAndScrollToChannel(channel: Channel, isInitial: Boolean, announce: Boolean = true) {
        val typePrefix = if (channel.isRadio) I18n.t("رادیو") else I18n.t("شبکه")
        val channelNum = if (channel.realChannelNum > 0) I18n.f("شماره {0}", channel.realChannelNum) else ""
        val announceMsg = if (isInitial) {
            I18n.f("کانال در حال پخش در رسیور: {0} {1} {2}", typePrefix, channel.serviceName, channelNum)
        } else {
            I18n.f("در حال پخش: {0} {1} {2}", typePrefix, channel.serviceName, channelNum)
        }

        if (isRadioMode != channel.isRadio) {
            isRadioMode = channel.isRadio
            updateTvRadioToggleUI()
            filterChannels()
        }

        recyclerViewChannels.post {
            channelsAdapter?.setCurrentPlayingChannel(channel.serviceId)
            val currentList = channelsAdapter?.getChannels() ?: emptyList()
            val targetIdx = currentList.indexOfFirst { it.serviceId == channel.serviceId }
            if (targetIdx >= 0) {
                val lm = recyclerViewChannels.layoutManager as? LinearLayoutManager
                val h = recyclerViewChannels.height
                val offset = if (h > 0) (h / 2) - 100 else 150
                lm?.scrollToPositionWithOffset(targetIdx, offset)

                recyclerViewChannels.postDelayed({
                    if (!isAdded) return@postDelayed
                    try {
                        val vh = recyclerViewChannels.findViewHolderForAdapterPosition(targetIdx)
                        vh?.itemView?.requestFocus()
                        vh?.itemView?.sendAccessibilityEvent(android.view.accessibility.AccessibilityEvent.TYPE_VIEW_FOCUSED)
                    } catch (_: Exception) {}
                }, 250)
            }
            if (announce) {
                AccessibilityHelper.announce(recyclerViewChannels, announceMsg)
                if (appConfig.autoAnnounceEpg) {
                    viewLifecycleOwner.lifecycleScope.launch {
                        delay(1600)
                        val epgData = repository.getEpg(channel.serviceId)
                        val (cur, nxt) = com.gmscreen.accessible.util.EpgHelper.extractCurrentAndNextEvent(epgData)
                        val epgMsg = com.gmscreen.accessible.util.EpgHelper.buildEpgAnnouncement(cur, nxt, appConfig.epgAnnounceDetail)
                        if (!epgMsg.isNullOrBlank()) {
                            AccessibilityHelper.announce(recyclerViewChannels, epgMsg)
                        }
                    }
                }
            }
        }
    }

    private fun filterChannels() {
        val allChannels = repository.channels.value
        val keepGlobal = appConfig.keepGlobalChannelNum || appConfig.autoSelectCurrentSatellite

        val filtered = allChannels.filter { ch ->
            val matchesType = if (isRadioMode) ch.isRadio else !ch.isRadio
            val matchesSat = if (selectedSatelliteId == -1) true else ch.satIndex == selectedSatelliteId
            val matchesSearch = if (searchQuery.isBlank()) {
                true
            } else {
                ch.serviceName.contains(searchQuery, ignoreCase = true) ||
                        ch.channelNumber.toString().contains(searchQuery)
            }
            matchesType && matchesSat && matchesSearch
        }

        val typeName = if (isRadioMode) I18n.t("رادیویی") else I18n.t("تلویزیونی")
        val countMsg = I18n.f("{0} کانال {1}", filtered.size, typeName)
        txtChannelCount.text = countMsg

        if (channelsAdapter == null) {
            channelsAdapter = ChannelsAdapter(
                filtered,
                keepGlobal,
                onChannelClick = { channel -> tuneChannelOnTv(channel) },
                onPlayClick = { channel ->
                    if (channel.isRadio) playAudioOnPhone(channel) else playVideoOnPhone(channel)
                },
                onChannelLongClick = { channel -> showChannelContextMenu(channel) }
            ).apply {
                setCurrentPlayingChannel(repository.currentChannel.value?.serviceId)
            }
            recyclerViewChannels.adapter = channelsAdapter
        } else {
            channelsAdapter?.setKeepGlobalNumber(keepGlobal)
            channelsAdapter?.updateChannels(filtered)
            channelsAdapter?.setCurrentPlayingChannel(repository.currentChannel.value?.serviceId)
        }
    }

    // Safe centralized power check preventing dialog spam & immediate standby detection
    private fun checkPowerAndExecute(channel: Channel, promptType: String, onPowerReady: suspend () -> Unit) {
        if (!repository.isConnected.value) {
            val msg = I18n.t("رسیور متصل نیست. لطفاً ابتدا از سربرگ اتصال، به رسیور متصل شوید.")
            AccessibilityHelper.announce(txtChannelCount, msg)
            Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()
            return
        }

        // If standby dialog is currently showing, do not stack another dialog
        if (activeStandbyDialog?.isShowing == true) {
            AccessibilityHelper.announce(txtChannelCount, I18n.t("رسیور خاموش است. لطفاً به پیام روشن کردن رسیور پاسخ دهید."))
            return
        }

        if (isCheckingStandby) return
        isCheckingStandby = true

        val promptMessage = when (promptType) {
            "tune" -> I18n.f("رسیور در حالت آماده‌به‌کار (خاموش) است. آیا می‌خواهید رسیور روشن شود و به شبکه {0} تغییر یابد؟", channel.serviceName)
            "video" -> I18n.f("رسیور در حالت آماده‌به‌کار (خاموش) است. برای پخش شبکه «{0}»، رسیور باید روشن باشد. آیا مایلید رسیور روشن شود؟", channel.serviceName)
            else -> I18n.f("رسیور در حالت آماده‌به‌کار (خاموش) است. برای شنیدن صدای «{0}»، رسیور باید روشن باشد. آیا مایلید رسیور روشن شود؟", channel.serviceName)
        }

        val showStandbyDialog: (String) -> Unit = { prompt ->
            isCheckingStandby = false
            activeStandbyDialog?.dismiss()
            AccessibilityHelper.announce(txtChannelCount, prompt)
            val dlg = MaterialAlertDialogBuilder(requireContext())
                .setTitle(I18n.t("روشن کردن رسیور"))
                .setMessage(prompt)
                .setPositiveButton(I18n.t("بله، روشن کن")) { _, _ ->
                    viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
                        repository.sendRcuKey(RcuKey.POWER_TOGGLE)
                        withContext(Dispatchers.Main) {
                            val onMsg = I18n.t("رسیور روشن شد. در حال انجام دستور...")
                            AccessibilityHelper.announce(txtChannelCount, onMsg)
                            Toast.makeText(requireContext(), onMsg, Toast.LENGTH_SHORT).show()
                        }
                        delay(1200)
                        onPowerReady()
                    }
                }
                .setNegativeButton(I18n.t("انصراف"), null)
                .setOnDismissListener {
                    activeStandbyDialog = null
                    isCheckingStandby = false
                }
                .create()
            activeStandbyDialog = dlg
            dlg.show()
        }

        // Fast path: if repository already flagged STB as off, show dialog immediately without waiting 2s!
        if (!repository.isStbPowerOn.value) {
            showStandbyDialog(promptMessage)
            return
        }

        viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
            val isPowerOn = repository.isStbPowerOn()
            withContext(Dispatchers.Main) {
                isCheckingStandby = false
                if (!isPowerOn) {
                    showStandbyDialog(promptMessage)
                } else {
                    viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
                        onPowerReady()
                    }
                }
            }
        }
    }

    // Tuning TV on the receiver: DOES NOT stream to phone!
    private fun tuneChannelOnTv(channel: Channel) {
        checkPowerAndExecute(channel, "tune") {
            executeTuneChannel(channel)
        }
    }

    private suspend fun executeTuneChannel(channel: Channel) {
        val isAlreadyPlaying = (repository.currentChannel.value?.serviceId == channel.serviceId)

        if (isAlreadyPlaying) {
            withContext(Dispatchers.Main) {
                val typePrefix = if (channel.isRadio) I18n.t("رادیو") else I18n.t("شبکه")
                val msg = I18n.f("همین {0} ({1}) در حال پخش است", typePrefix, channel.serviceName)
                AccessibilityHelper.announce(txtChannelCount, msg)
                Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()
            }
            return
        }

        val prefix = if (channel.isRadio) I18n.t("رادیو") else I18n.t("شبکه")
        withContext(Dispatchers.Main) {
            AccessibilityHelper.announce(txtChannelCount, "$prefix ${channel.serviceName}")
        }

        if (isAudioStreaming || com.gmscreen.accessible.player.StreamRecorderManager.isStreaming) {
            withContext(Dispatchers.Main) {
                stopAudioPlayback()
            }
            delay(250)
        }

        val switched = repository.switchChannel(channel)
        withContext(Dispatchers.Main) {
            if (switched) {
                if (appConfig.hapticFeedbackEnabled) {
                    AccessibilityHelper.vibrateSuccess(requireContext())
                }
                channelsAdapter?.setCurrentPlayingChannel(channel.serviceId)
                if (appConfig.autoAnnounceEpg) {
                    viewLifecycleOwner.lifecycleScope.launch {
                        delay(2000)
                        val epgData = repository.getEpg(channel.serviceId)
                        val (cur, nxt) = com.gmscreen.accessible.util.EpgHelper.extractCurrentAndNextEvent(epgData)
                        val epgMsg = com.gmscreen.accessible.util.EpgHelper.buildEpgAnnouncement(cur, nxt, appConfig.epgAnnounceDetail)
                        if (!epgMsg.isNullOrBlank()) {
                            AccessibilityHelper.announce(recyclerViewChannels, epgMsg)
                        }
                    }
                }
            } else {
                AccessibilityHelper.announce(txtChannelCount, I18n.t("خطا در تعویض کانال روی رسیور"))
                Toast.makeText(requireContext(), I18n.t("خطا در تعویض کانال روی رسیور"), Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun playVideoOnPhone(channel: Channel) {
        checkPowerAndExecute(channel, "video") {
            withContext(Dispatchers.Main) {
                startVideoPlayer(channel)
            }
        }
    }

    private fun startVideoPlayer(channel: Channel) {
        stopAudioPlayback()

        val intent = Intent(requireContext(), com.gmscreen.accessible.ui.VideoPlayerActivity::class.java).apply {
            putExtra("EXTRA_CHANNEL_NAME", channel.serviceName)
            putExtra("EXTRA_SERVICE_ID", channel.serviceId)
        }
        startActivity(intent)
    }

    private fun playAudioOnPhone(channel: Channel) {
        val ip = repository.connectedIp.value
        checkPowerAndExecute(channel, "audio") {
            withContext(Dispatchers.Main) {
                executePlayAudio(channel, ip)
            }
        }
    }

    private fun executePlayAudio(channel: Channel, ip: String) {
        val isAlreadyStreamingSameChannel = com.gmscreen.accessible.player.StreamRecorderManager.isStreaming &&
                com.gmscreen.accessible.player.StreamRecorderManager.currentChannel?.serviceId == channel.serviceId

        if (!isAlreadyStreamingSameChannel) {
            stopAudioPlayback()
        }

        currentAudioChannel = channel
        layoutAudioPlayingBar.visibility = View.VISIBLE
        txtAudioPlayingChannel.text = I18n.f("در حال اتصال به پخش صوتی {0}...", channel.serviceName)
        AccessibilityHelper.announce(layoutAudioPlayingBar, I18n.f("در حال اتصال به پخش صوتی {0}...", channel.serviceName))
        updateAudioBarRecordBtn(com.gmscreen.accessible.player.StreamRecorderManager.isRecording)

        viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
            if (!isAlreadyStreamingSameChannel) {
                com.gmscreen.accessible.player.StreamRecorderManager.stopStream(keepRecording = false)
                delay(250)

                repository.switchChannel(channel)
                delay(300)
            }

            val httpUrl = com.gmscreen.accessible.player.StreamRecorderManager.startStream(
                requireContext(),
                repository.client,
                ip,
                channel
            )

            withContext(Dispatchers.Main) {
                if (httpUrl != null) {
                    com.gmscreen.accessible.player.AudioStreamPlayer.play(requireContext(), httpUrl, channel)
                    isAudioStreaming = true
                    updateAudioBarRecordBtn(com.gmscreen.accessible.player.StreamRecorderManager.isRecording)
                    txtAudioPlayingChannel.text = I18n.f("در حال پخش صوتی: {0}", channel.serviceName)
                    val msg = I18n.f("پخش صوتی شبکه {0} با کیفیت عالی آغاز شد. دکمه توقف پخش در بالای صفحه فعال است.", channel.serviceName)
                    AccessibilityHelper.announce(layoutAudioPlayingBar, msg)
                } else {
                    layoutAudioPlayingBar.visibility = View.GONE
                    val msg = I18n.t("خطا در اتصال به استریم صوتی رسیور")
                    AccessibilityHelper.announce(txtChannelCount, msg)
                    Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun stopAudioPlayback() {
        com.gmscreen.accessible.player.AudioStreamPlayer.stop()
        isAudioStreaming = false
        currentAudioChannel = null
        layoutAudioPlayingBar.visibility = View.GONE
    }

    private fun openStreamInExternalPlayer(channel: Channel) {
        val ip = repository.connectedIp.value
        if (ip.isBlank()) {
            Toast.makeText(requireContext(), I18n.t("رسیور متصل نیست"), Toast.LENGTH_SHORT).show()
            return
        }

        viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
            try {
                val httpUrl = com.gmscreen.accessible.player.StreamRecorderManager.startStream(
                    requireContext(),
                    repository.client,
                    ip,
                    channel
                )
                if (httpUrl.isNullOrBlank()) {
                    withContext(Dispatchers.Main) {
                        Toast.makeText(requireContext(), I18n.t("خطا در برقراری اتصال استریم زنده"), Toast.LENGTH_SHORT).show()
                    }
                    return@launch
                }
                withContext(Dispatchers.Main) {
                    try {
                        val intent = Intent(Intent.ACTION_VIEW).apply {
                            setDataAndType(Uri.parse(httpUrl), "video/*")
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        startActivity(Intent.createChooser(intent, I18n.t("پخش استریم در پلیر خارجی (VLC / MX Player)")))
                    } catch (e: Exception) {
                        Toast.makeText(requireContext(), I18n.t("پلیر ویدیویی خارجی در گوشی یافت نشد"), Toast.LENGTH_SHORT).show()
                    }
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(requireContext(), I18n.f("خطا در آماده‌سازی استریم: {0}", e.message), Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        updateBottomActionsUI()
        updateStudioDockUI()
        updateJumpButtonsUI()
        updateAudioBarRecordBtn(com.gmscreen.accessible.player.StreamRecorderManager.isRecording)
    }

    private fun updateStudioDockUI() {
        if (!::scrollChannelDock.isInitialized) return
        val sVid = appConfig.showPlayVideoInChannels
        val sAud = appConfig.showPlayAudioInChannels
        val sRecV = appConfig.showRecordVideoInChannels
        val sRecA = appConfig.showRecordAudioInChannels
        val sEpg = appConfig.showEpgInChannels
        val sInfo = appConfig.showChannelInfoInChannels
        btnDockPlayVideo.visibility = if (sVid) View.VISIBLE else View.GONE
        btnDockPlayAudio.visibility = if (sAud) View.VISIBLE else View.GONE
        btnDockRecVideo.visibility = if (sRecV) View.VISIBLE else View.GONE
        btnDockRecAudio.visibility = if (sRecA) View.VISIBLE else View.GONE
        btnDockEpg.visibility = if (sEpg) View.VISIBLE else View.GONE
        btnDockInfo.visibility = if (sInfo) View.VISIBLE else View.GONE
        scrollChannelDock.visibility = if (sVid || sAud || sRecV || sRecA || sEpg || sInfo) View.VISIBLE else View.GONE
    }

    private fun updateBottomActionsUI() {
        if (!::layoutBottomChannelActions.isInitialized) return
        val showRec = appConfig.showRecordingsInChannels
        val showMic = appConfig.showMicInChannels
        val showRefresh = appConfig.showRefreshInChannels
        btnBottomRecordings.visibility = if (showRec) View.VISIBLE else View.GONE
        btnBottomMic.visibility = if (showMic) View.VISIBLE else View.GONE
        btnBottomRefresh.visibility = if (showRefresh) View.VISIBLE else View.GONE
        layoutBottomChannelActions.visibility = if (showRec || showMic || showRefresh) View.VISIBLE else View.GONE
        updateStudioDockUI()
    }

    private fun updateJumpButtonsUI() {
        if (!::layoutJumpButtons.isInitialized) return
        val showFirst = appConfig.showJumpToFirstChannel
        val showLast = appConfig.showJumpToLastChannel
        btnJumpToFirstChannel.visibility = if (showFirst) View.VISIBLE else View.GONE
        btnJumpToLastChannel.visibility = if (showLast) View.VISIBLE else View.GONE
        layoutJumpButtons.visibility = if (showFirst || showLast) View.VISIBLE else View.GONE
    }

    private fun showChannelContextMenu(channel: Channel) {
        val isLocked = channel.isScrambled
        val lockTitle = if (isLocked) I18n.t("بازگشایی موقت کانال کارتی (با پین رسیور)") else I18n.t("قفل کانال (Parental Lock)")

        val isPhoneRecActive = com.gmscreen.accessible.player.StreamRecorderManager.isRecording
        val recOptionTitle = if (isPhoneRecActive) {
            I18n.t("۸. ⏹ توقف و ذخیره ضبط زنده گوشی")
        } else {
            I18n.t("۸. شروع ضبط زنده روی گوشی (MP4/MP3)")
        }

        val options = arrayOf(
            I18n.t("۱. پخش تصویری زنده در گوشی"),
            I18n.t("۲. پخش صوتی زنده در گوشی (Audio Only)"),
            I18n.t("۳. حذف این کانال از حافظه رسیور (Delete Channel)"),
            I18n.t("۴. حرکت دادن کانال به شماره دلخواه (Move Channel)"),
            I18n.t("۵. مشخصات و اطلاعات فنی کانال"),
            I18n.t("۶. جدول پخش برنامه‌های این شبکه (لیست EPG)"),
            I18n.t("۷. اعلام صوتی برنامه در حال پخش فعلی (EPG)"),
            recOptionTitle,
            I18n.t("۹. افزودن به زمان‌بندی ضبط روی فلش رسیور"),
            I18n.t("۱۰. افزودن به زمان‌بندی ضبط روی حافظه گوشی"),
            I18n.t("۱۱. پخش در برنامه خارجی (مانند VLC یا MX Player)"),
            I18n.t("۱۲. کپی آدرس استریم زنده (RTSP URL)"),
            I18n.f("۱۳. {0}", lockTitle)
        )

        MaterialAlertDialogBuilder(requireContext())
            .setTitle(getString(R.string.channel_menu_title, channel.serviceName))
            .setItems(options) { _, which ->
                when (which) {
                    0 -> playVideoOnPhone(channel)
                    1 -> playAudioOnPhone(channel)
                    2 -> promptDeleteChannel(channel)
                    3 -> promptMoveChannel(channel)
                    4 -> showChannelInfoDialog(channel)
                    5 -> showChannelEpgDialog(channel)
                    6 -> announceCurrentEpg(channel)
                    7 -> {
                        if (com.gmscreen.accessible.player.StreamRecorderManager.isRecording) {
                            viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
                                val file = com.gmscreen.accessible.player.StreamRecorderManager.stopRecording()
                                val durStr = com.gmscreen.accessible.player.StreamRecorderManager.formatDurationPersian(
                                    com.gmscreen.accessible.player.StreamRecorderManager.lastRecordingDurationSeconds
                                )
                                val mb = String.format(java.util.Locale.US, "%.2f", (file?.length() ?: 0L) / (1024.0 * 1024.0))
                                withContext(Dispatchers.Main) {
                                    updateAudioBarRecordBtn(false)
                                    val msg = I18n.f("ضبط گوشی متوقف و با مدت {0} و حجم {1} مگابایت ذخیره شد", durStr, mb)
                                    AccessibilityHelper.announce(recyclerViewChannels, msg)
                                    Toast.makeText(requireContext(), msg, Toast.LENGTH_LONG).show()
                                }
                            }
                        } else {
                            startPhoneRecordingFromChannel(channel)
                        }
                    }
                    8 -> {
                        viewLifecycleOwner.lifecycleScope.launch {
                            repository.switchChannel(channel)
                        }
                        (activity as? com.gmscreen.accessible.ui.MainActivity)?.switchToTab(3)
                        Toast.makeText(requireContext(), I18n.f("شبکه {0} انتخاب شد؛ در سربرگ ضبط دکمه افزودن زمان‌بندی را بزنید", channel.serviceName), Toast.LENGTH_LONG).show()
                    }
                    9 -> {
                        viewLifecycleOwner.lifecycleScope.launch {
                            repository.switchChannel(channel)
                        }
                        (activity as? com.gmscreen.accessible.ui.MainActivity)?.switchToTab(3)
                        Toast.makeText(requireContext(), I18n.f("شبکه {0} انتخاب شد؛ در سربرگ ضبط دکمه افزودن زمان‌بندی گوشی را بزنید", channel.serviceName), Toast.LENGTH_LONG).show()
                    }
                    10 -> openStreamInExternalPlayer(channel)
                    11 -> {
                        val ip = repository.connectedIp.value
                        viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
                            val q = if (repository.isConnected.value) repository.client.buildSatIpQuery(channel) else null
                            val url = channel.toSatIpUrl(ip, q)
                            withContext(Dispatchers.Main) {
                                val clip = ClipData.newPlainText("Stream URL", url)
                                val cm = requireContext().getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(clip)
                                val msg = I18n.f("آدرس استریم زنده کپی شد: {0}", url)
                                Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()
                                AccessibilityHelper.announce(txtChannelCount, msg)
                            }
                        }
                    }
                    12 -> {
                        Toast.makeText(requireContext(), I18n.t("دستور قفل/بازگشایی با پین 0000 ارسال شد"), Toast.LENGTH_SHORT).show()
                    }
                }
            }
            .setNegativeButton(I18n.t("بستن"), null)
            .show()
    }

    private fun promptDeleteChannel(channel: Channel) {
        val ip = repository.connectedIp.value
        if (ip.isBlank() || !repository.isConnected.value) {
            Toast.makeText(requireContext(), I18n.t("رسیور متصل نیست"), Toast.LENGTH_SHORT).show()
            return
        }

        val chName = channel.serviceName
        val typeStr = if (channel.isRadio) I18n.t("رادیویی") else I18n.t("تلویزیونی")

        MaterialAlertDialogBuilder(requireContext())
            .setTitle(I18n.f("حذف کانال {0}", chName))
            .setMessage(I18n.f("آیا از حذف کامل کانال {0} «{1}» از حافظه رسیور اطمینان دارید؟\nاین عملیات این کانال را به‌طور کامل از لیست رسیور پاک می‌کند.", typeStr, chName))
            .setPositiveButton(I18n.t("بله، حذف کن")) { _, _ ->
                if (currentAudioChannel?.serviceId == channel.serviceId) {
                    stopAudioPlayback()
                }

                val startMsg = I18n.f("در حال حذف کانال {0} از رسیور...", chName)
                AccessibilityHelper.announce(txtChannelCount, startMsg)
                Toast.makeText(requireContext(), startMsg, Toast.LENGTH_SHORT).show()

                viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
                    val ok = repository.deleteChannel(channel)
                    withContext(Dispatchers.Main) {
                        if (ok) {
                            filterChannels()
                            val successMsg = I18n.f("کانال {0} با موفقیت از رسیور حذف شد", chName)
                            AccessibilityHelper.announce(recyclerViewChannels, successMsg)
                            AccessibilityHelper.vibrateSuccess(requireContext())
                            Toast.makeText(requireContext(), successMsg, Toast.LENGTH_LONG).show()
                        } else {
                            val errMsg = I18n.t("خطا در ارسال دستور حذف کانال به رسیور")
                            AccessibilityHelper.announce(txtChannelCount, errMsg)
                            AccessibilityHelper.vibrateWarning(requireContext())
                            Toast.makeText(requireContext(), errMsg, Toast.LENGTH_LONG).show()
                        }
                    }
                }
            }
            .setNegativeButton(I18n.t("انصراف"), null)
            .show()
    }

    private fun promptMoveChannel(channel: Channel) {
        val allChannels = repository.channels.value
        val sameTypeChannels = allChannels.filter { it.isRadio == channel.isRadio }
        val total = sameTypeChannels.size
        if (total < 2) {
            val msg = I18n.t("شبکه‌های کافی برای جابه‌جایی وجود ندارد")
            Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()
            AccessibilityHelper.announce(txtChannelCount, msg)
            return
        }

        val currentNum = channel.realChannelNum.takeIf { it > 0 } ?: (sameTypeChannels.indexOfFirst { it.serviceId == channel.serviceId } + 1)

        val input = EditText(requireContext()).apply {
            inputType = android.text.InputType.TYPE_CLASS_NUMBER
            hint = I18n.f("شماره بین ۱ تا {0}", total)
        }

        MaterialAlertDialogBuilder(requireContext())
            .setTitle(I18n.f("جابه‌جایی کانال {0}", channel.serviceName))
            .setMessage(I18n.f("شماره موقعیت فعلی: {0}\nلطفاً شماره موقعیت مقصد مورد نظر را وارد کنید (۱ تا {1}):", currentNum, total))
            .setView(input)
            .setPositiveButton(I18n.t("انتقال")) { _, _ ->
                val targetNum = input.text.toString().trim().toIntOrNull()
                if (targetNum == null || targetNum < 1 || targetNum > total) {
                    val msg = I18n.f("شماره نامعتبر است. باید عددی بین ۱ تا {0} باشد.", total)
                    Toast.makeText(requireContext(), msg, Toast.LENGTH_LONG).show()
                    AccessibilityHelper.announce(txtChannelCount, msg)
                    return@setPositiveButton
                }

                if (targetNum == currentNum) {
                    val msg = I18n.t("شماره مبدا و مقصد یکسان است")
                    Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()
                    AccessibilityHelper.announce(txtChannelCount, msg)
                    return@setPositiveButton
                }

                val targetChannel = sameTypeChannels.getOrNull(targetNum - 1)
                if (targetChannel == null) {
                    val msg = I18n.t("کانال مقصد پیدا نشد")
                    Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()
                    AccessibilityHelper.announce(txtChannelCount, msg)
                    return@setPositiveButton
                }

                val progMsg = I18n.f("در حال انتقال کانال {0} به شماره {1}...", channel.serviceName, targetNum)
                AccessibilityHelper.announce(txtChannelCount, progMsg)
                Toast.makeText(requireContext(), progMsg, Toast.LENGTH_SHORT).show()

                viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
                    val ok = repository.moveChannel(channel, targetChannel)
                    withContext(Dispatchers.Main) {
                        if (ok) {
                            filterChannels()
                            val successMsg = I18n.f("کانال {0} با موفقیت به شماره {1} منتقل شد", channel.serviceName, targetNum)
                            AccessibilityHelper.announce(recyclerViewChannels, successMsg)
                            Toast.makeText(requireContext(), successMsg, Toast.LENGTH_LONG).show()
                            focusAndScrollToChannel(channel, isInitial = false, announce = false)
                        } else {
                            val errMsg = I18n.t("خطا در ارسال دستور جابه‌جایی کانال به رسیور")
                            AccessibilityHelper.announce(txtChannelCount, errMsg)
                            Toast.makeText(requireContext(), errMsg, Toast.LENGTH_LONG).show()
                        }
                    }
                }
            }
            .setNegativeButton(I18n.t("انصراف"), null)
            .show()
    }

    private fun showChannelEpgDialog(channel: Channel) {
        val progName = channel.serviceName
        Toast.makeText(requireContext(), I18n.f("در حال دریافت جدول برنامه‌های {0}...", progName), Toast.LENGTH_SHORT).show()

        viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
            val epgData = repository.getEpg(channel.serviceId)
            val programs = com.gmscreen.accessible.util.EpgHelper.extractAllPrograms(epgData)
            withContext(Dispatchers.Main) {
                if (programs.isEmpty()) {
                    val msg = I18n.f("جدول برنامه‌ای برای {0} در حافظه رسیور یافت نشد. برای دریافت EPG، لطفاً چند ثانیه روی کانال بمانید تا رسیور اطلاعات را از فرکانس ماهواره دریافت کند.", progName)
                    AccessibilityHelper.announce(recyclerViewChannels, msg)
                    Toast.makeText(requireContext(), msg, Toast.LENGTH_LONG).show()
                } else {
                    val items = programs.map { p ->
                        val timeStr = if (p.startRaw.isNotBlank() && p.endRaw.isNotBlank()) {
                            I18n.f("{0} تا {1}", com.gmscreen.accessible.util.EpgHelper.formatFriendlyTime(p.startRaw), com.gmscreen.accessible.util.EpgHelper.formatFriendlyTime(p.endRaw))
                        } else if (p.startRaw.isNotBlank()) {
                            com.gmscreen.accessible.util.EpgHelper.formatFriendlyTime(p.startRaw)
                        } else {
                            ""
                        }
                        val descStr = if (p.desc.isNotBlank()) " - ${p.desc}" else ""
                        "${p.title} ($timeStr)$descStr"
                    }.toTypedArray()

                    val headerView = LinearLayout(requireContext()).apply {
                        orientation = LinearLayout.VERTICAL
                        setPadding(32, 24, 32, 12)
                    }

                    val txtHeaderTitle = TextView(requireContext()).apply {
                        text = I18n.f("جدول برنامه‌های {0} ({1} برنامه)", progName, programs.size)
                        setTextColor(resources.getColor(R.color.text_primary, null))
                        textSize = 17f
                        paint.isFakeBoldText = true
                        setPadding(0, 0, 0, 12)
                    }

                    val btnCopyAll = com.google.android.material.button.MaterialButton(requireContext()).apply {
                        text = I18n.t("📋 کپی کامل جدول برنامه‌ها")
                        contentDescription = I18n.f("کپی کردن کل جدول پخش برنامه‌های {0} در حافظه کلیپ‌بورد", progName)
                        setBackgroundColor(resources.getColor(R.color.primary, null))
                        setTextColor(resources.getColor(R.color.white, null))
                        setOnClickListener {
                            val sb = java.lang.StringBuilder()
                            sb.append(I18n.f("=== جدول پخش برنامه‌های {0} ===\n\n", progName))
                            for (p in programs) {
                                val sFmt = com.gmscreen.accessible.util.EpgHelper.formatFriendlyTime(p.startRaw)
                                val eFmt = com.gmscreen.accessible.util.EpgHelper.formatFriendlyTime(p.endRaw)
                                val dText = p.desc.ifBlank { "" }
                                sb.append(I18n.f("• {0} ({1} تا {2})\n", p.title, sFmt, eFmt))
                                if (dText.isNotBlank()) sb.append(I18n.f("  توضیحات: {0}\n", dText))
                            }
                            val clipboard = requireContext().getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                            val clip = android.content.ClipData.newPlainText("EPG $progName", sb.toString())
                            clipboard.setPrimaryClip(clip)
                            Toast.makeText(requireContext(), I18n.f("جدول کامل برنامه‌های {0} در کلیپ‌بورد کپی شد", progName), Toast.LENGTH_SHORT).show()
                        }
                    }
                    headerView.addView(txtHeaderTitle)
                    headerView.addView(btnCopyAll)

                    MaterialAlertDialogBuilder(requireContext())
                        .setCustomTitle(headerView)
                        .setItems(items) { _, which ->
                            val p = programs.getOrNull(which)
                            if (p != null) {
                                val sFmt = com.gmscreen.accessible.util.EpgHelper.formatFriendlyTime(p.startRaw)
                                val eFmt = com.gmscreen.accessible.util.EpgHelper.formatFriendlyTime(p.endRaw)
                                val dText = p.desc.ifBlank { I18n.t("توضیحی ثبت نشده است") }
                                MaterialAlertDialogBuilder(requireContext())
                                    .setTitle(p.title)
                                    .setMessage(I18n.f("زمان پخش: {0} تا {1}\n\nتوضیحات:\n{2}", sFmt, eFmt, dText))
                                    .setPositiveButton(I18n.t("بازگشت به جدول")) { _, _ ->
                                        showChannelEpgDialog(channel)
                                    }
                                    .setOnCancelListener {
                                        showChannelEpgDialog(channel)
                                    }
                                    .show()
                            }
                        }
                        .setPositiveButton(I18n.t("بستن"), null)
                        .show()
                }
            }
        }
    }

    private fun announceCurrentEpg(channel: Channel) {
        val progName = channel.serviceName
        viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
            val epgData = repository.getEpg(channel.serviceId)
            val (cur, nxt) = com.gmscreen.accessible.util.EpgHelper.extractCurrentAndNextEvent(epgData)
            val msg = com.gmscreen.accessible.util.EpgHelper.buildEpgAnnouncement(cur, nxt, appConfig.epgAnnounceDetail)
            withContext(Dispatchers.Main) {
                if (msg != null) {
                    val fullMsg = "$progName: $msg"
                    Toast.makeText(requireContext(), fullMsg, Toast.LENGTH_LONG).show()
                } else {
                    val fallback = I18n.f("اطلاعات برنامه در حال پخش برای {0} در جدول رسیور یافت نشد", progName)
                    Toast.makeText(requireContext(), fallback, Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun showChannelInfoDialog(channel: Channel) {
        val progName = channel.serviceName
        val chNum = if (channel.realChannelNum > 0) channel.realChannelNum else channel.channelNumber
        val satName = channel.satelliteName.ifBlank { I18n.t("نامشخص") }

        // Resolve frequency and transponder details
        var freq = channel.frequency
        var polarStr = ""
        var symbStr = ""
        val tp = repository.client.transponders[channel.tpIndex]
        if (tp != null) {
            val f = tp["Freq"]?.toString()?.toIntOrNull() ?: 0
            if (f > 0) freq = f
            val pol = tp["Polar"]?.toString()?.toIntOrNull()
            polarStr = when (pol) {
                0 -> I18n.t("افقی (H)")
                1 -> I18n.t("عمودی (V)")
                else -> ""
            }
            val symb = tp["Symb"]?.toString()?.toIntOrNull()
            if (symb != null && symb > 0) {
                symbStr = "$symb"
            }
        }

        val freqText = if (freq > 0) {
            val extra = listOfNotNull(polarStr.takeIf { it.isNotBlank() }, symbStr.takeIf { it.isNotBlank() }).joinToString(" - ")
            if (extra.isNotBlank()) I18n.f("{0} مگاهرتز ({1})", freq, extra) else I18n.f("{0} مگاهرتز", freq)
        } else {
            I18n.t("در دسترس نیست")
        }

        val typeText = if (channel.isRadio) I18n.t("رادیویی") else I18n.t("تلویزیونی")
        val qualityText = if (channel.isHd) I18n.t("کیفیت بالا (HD)") else I18n.t("کیفیت استاندارد (SD)")
        val lockText = if (channel.isLocked) I18n.t("دارای قفل کودک") else I18n.t("بدون قفل")
        val cryptText = if (channel.isScrambled) I18n.t("شبکه کارتی (رمزگذاری‌شده)") else I18n.t("رایگان (FTA)")

        val lines = listOf(
            I18n.f("نام شبکه: {0}", progName),
            I18n.f("شماره شبکه: {0}", chNum),
            I18n.f("ماهواره: {0}", satName),
            I18n.f("فرکانس: {0}", freqText),
            I18n.f("نوع شبکه: {0}", typeText),
            I18n.f("کیفیت تصویر: {0}", qualityText),
            I18n.f("وضعیت پخش: {0}", cryptText),
            I18n.f("وضعیت قفل: {0}", lockText)
        )
        val infoText = lines.joinToString("\n\n")

        MaterialAlertDialogBuilder(requireContext())
            .setTitle(I18n.f("مشخصات شبکه {0}", progName))
            .setMessage(infoText)
            .setPositiveButton(I18n.t("بستن"), null)
            .show()

        val announceSummary = I18n.f("مشخصات {0}: شماره {1}، ماهواره {2}، فرکانس {3}، {4}", progName, chNum, satName, freqText, qualityText)
        AccessibilityHelper.announce(recyclerViewChannels, announceSummary)
    }

    private fun startPhoneRecordingFromChannel(channel: Channel, forceAudioOnly: Boolean? = null) {
        val ip = repository.connectedIp.value
        if (ip.isBlank()) {
            Toast.makeText(requireContext(), I18n.t("رسیور متصل نیست"), Toast.LENGTH_SHORT).show()
            return
        }

        val audioOnly = forceAudioOnly ?: channel.isRadio
        com.gmscreen.accessible.util.StoragePermissionHelper.ensureStoragePermissionForRecording(requireActivity()) {
            viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
                val file = com.gmscreen.accessible.player.StreamRecorderManager.startRecording(
                    requireContext(),
                    repository.client,
                    ip,
                    channel,
                    isAudioOnly = audioOnly
                )
                withContext(Dispatchers.Main) {
                    if (file != null) {
                        updateAudioBarRecordBtn(true)
                        val msg = I18n.f("ضبط زنده شبکه {0} در گوشی آغاز شد: {1}", channel.serviceName, file.name)
                        Toast.makeText(requireContext(), msg, Toast.LENGTH_LONG).show()
                    } else {
                        val msg = I18n.t("خطا در شروع ضبط زنده روی گوشی")
                        Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
    }

    private var channelVoiceController: com.gmscreen.accessible.voice.VoiceController? = null
    private var lastChannelMicListener: com.gmscreen.accessible.voice.VoiceController.VoiceListener? = null

    private val channelSpeechDialogLauncher = registerForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (::btnBottomMic.isInitialized) {
            btnBottomMic.text = I18n.t("🎙 دستیار صوتی")
            btnBottomMic.contentDescription = I18n.t("دستیار صوتی: برای شنیدن و گفتن دستور صوتی ضربه بزنید")
        }
        if (result.resultCode == android.app.Activity.RESULT_OK) {
            val matches = result.data?.getStringArrayListExtra(android.speech.RecognizerIntent.EXTRA_RESULTS)
            if (!matches.isNullOrEmpty()) {
                lastChannelMicListener?.onResults(matches)
            }
        }
    }

    private fun setupVoiceAssistantButton() {
        btnBottomMic.setOnClickListener {
            if (channelVoiceController?.isCurrentlyListening() == true) {
                channelVoiceController?.stopListening()
                btnBottomMic.text = I18n.t("🎙 دستیار صوتی")
                btnBottomMic.contentDescription = I18n.t("دستیار صوتی: برای شنیدن و گفتن دستور صوتی ضربه بزنید")
                AccessibilityHelper.announce(btnBottomMic, I18n.t("شنیدن صدا متوقف شد"))
                return@setOnClickListener
            }

            if (androidx.core.content.ContextCompat.checkSelfPermission(
                    requireContext(),
                    android.Manifest.permission.RECORD_AUDIO
                ) != android.content.pm.PackageManager.PERMISSION_GRANTED
            ) {
                requestPermissions(arrayOf(android.Manifest.permission.RECORD_AUDIO), 101)
                return@setOnClickListener
            }

            if (channelVoiceController == null) {
                channelVoiceController = com.gmscreen.accessible.voice.VoiceController(
                    requireContext(),
                    object : com.gmscreen.accessible.voice.VoiceController.VoiceListener {
                        override fun onReady() {
                            btnBottomMic.text = I18n.t("🎙 در حال گوش دادن...")
                        }

                        override fun onListening() {
                            btnBottomMic.text = I18n.t("🎙 در حال گوش دادن...")
                        }

                        override fun onResults(candidates: List<String>) {
                            if (!isAdded) return
                            btnBottomMic.text = I18n.t("🎙 دستیار صوتی")
                            btnBottomMic.contentDescription = I18n.t("دستیار صوتی: برای شنیدن و گفتن دستور صوتی ضربه بزنید")

                            val channelsSnapshot = repository.channels.value.toList()
                            viewLifecycleOwner.lifecycleScope.launch(Dispatchers.Default) {
                                var matchedRcu: Pair<String, String>? = null
                                for (text in candidates) {
                                    val rcuAction = com.gmscreen.accessible.voice.ChannelMatcher.matchVoiceAction(text)
                                    if (rcuAction != null) {
                                        matchedRcu = Pair(rcuAction, text)
                                        break
                                    }
                                }
                                val matchResult = if (matchedRcu == null) {
                                    com.gmscreen.accessible.voice.ChannelMatcher.findBestMatchAcrossCandidates(candidates, channelsSnapshot)
                                } else {
                                    null
                                }

                                withContext(Dispatchers.Main) {
                                    if (!isAdded) return@withContext
                                    if (matchedRcu != null) {
                                        handleChannelVoiceAction(matchedRcu.first, matchedRcu.second)
                                        return@withContext
                                    }
                                    if (matchResult != null) {
                                        val (matchedChannel, _) = matchResult
                                        val msg = I18n.f("شبکه {0} پیدا شد. در حال تعویض کانال...", matchedChannel.serviceName)
                                        AccessibilityHelper.announce(btnBottomMic, msg)
                                        Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()
                                        if (appConfig.hapticFeedbackEnabled) {
                                            AccessibilityHelper.vibrateSuccess(requireContext())
                                        }
                                        tuneChannelOnTv(matchedChannel)
                                        return@withContext
                                    }

                                    com.gmscreen.accessible.player.AudioStreamPlayer.resumeAfterVoice()
                                    val heard = candidates.firstOrNull() ?: ""
                                    val notFound = if (heard.isNotBlank()) I18n.f("کانال یا دستوری برای «{0}» پیدا نشد", heard) else I18n.t("دستوری تشخیص داده نشد")
                                    AccessibilityHelper.announce(btnBottomMic, notFound)
                                    Toast.makeText(requireContext(), notFound, Toast.LENGTH_SHORT).show()
                                    if (appConfig.hapticFeedbackEnabled) {
                                        AccessibilityHelper.vibrateError(requireContext())
                                    }
                                }
                            }
                        }

                        override fun onError(errorMessage: String) {
                            btnBottomMic.text = I18n.t("🎙 دستیار صوتی")
                            btnBottomMic.contentDescription = I18n.t("دستیار صوتی: برای شنیدن و گفتن دستور صوتی ضربه بزنید")
                            AccessibilityHelper.announce(btnBottomMic, errorMessage)
                            Toast.makeText(requireContext(), errorMessage, Toast.LENGTH_SHORT).show()
                        }

                        override fun onFallbackSpeechDialog(localeTag: String) {
                            if (!isAdded) return
                            try {
                                val intent = Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                    putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL, android.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                    putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE, localeTag)
                                    putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, localeTag)
                                    putExtra(android.speech.RecognizerIntent.EXTRA_MAX_RESULTS, 10)
                                }
                                channelSpeechDialogLauncher.launch(intent)
                            } catch (_: Exception) {}
                        }
                    }.also { lastChannelMicListener = it }
                )
            }

            val startChannelListening = {
                if (isAdded) {
                    btnBottomMic.accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_NONE
                    if (appConfig.soundCuesEnabled) {
                        AccessibilityHelper.playSoundCue()
                    }
                    btnBottomMic.text = I18n.t("🎙 در حال گوش دادن...")
                    channelVoiceController?.startListening()
                }
            }
            if (I18n.isAr() &&
                !com.gmscreen.accessible.voice.VoiceController.hasDeclinedArabicInstallPrompt &&
                !com.gmscreen.accessible.voice.VoiceController.hasPromptedArabicInstallThisSession
            ) {
                com.gmscreen.accessible.voice.VoiceController.isArabicPackMissingAsync(requireContext()) { isMissing ->
                    if (!isAdded) return@isArabicPackMissingAsync
                    if (isMissing) {
                        com.gmscreen.accessible.voice.VoiceController.promptInstallArabicSpeechPack(requireContext()) {
                            startChannelListening()
                        }
                    } else {
                        startChannelListening()
                    }
                }
            } else {
                startChannelListening()
            }
        }
    }

    private fun handleChannelVoiceAction(action: String, heardText: String) {
        when (action) {
            "power" -> {
                viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
                    val isNowOn = repository.togglePowerWithState()
                    withContext(Dispatchers.Main) {
                        val msg = if (isNowOn) I18n.t("رسیور روشن شد") else I18n.t("رسیور خاموش شد (حالت استندبای)")
                        AccessibilityHelper.announce(btnBottomMic, msg)
                        Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()
                    }
                }
                return
            }
            "mute" -> {
                if (!repository.isStbPowerOn.value) {
                    val msg = I18n.t("رسیور در حالت آماده‌به‌کار (خاموش) است. ابتدا کلید پاور را بزنید.")
                    AccessibilityHelper.announce(btnBottomMic, msg)
                    Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()
                    return
                }
                viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
                    val isMuted = repository.toggleMuteWithState()
                    withContext(Dispatchers.Main) {
                        val msg = when (isMuted) {
                            true -> I18n.t("صدا قطع شد (بی‌صدا)")
                            false -> I18n.t("صدا وصل شد")
                            null -> I18n.t("تغییر وضعیت صدا انجام شد")
                        }
                        AccessibilityHelper.announce(btnBottomMic, msg)
                        Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()
                    }
                }
                return
            }
            "restart", "restart_stb" -> {
                if (!repository.isStbPowerOn.value) {
                    val msg = I18n.t("رسیور در حالت آماده‌به‌کار (خاموش) است. ابتدا کلید پاور را بزنید.")
                    AccessibilityHelper.announce(btnBottomMic, msg)
                    Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()
                    return
                }
                val fullMsg = I18n.t("در حال راه‌اندازی مجدد (ری‌استارت) رسیور...")
                AccessibilityHelper.announce(btnBottomMic, fullMsg)
                Toast.makeText(requireContext(), fullMsg, Toast.LENGTH_SHORT).show()
                if (appConfig.hapticFeedbackEnabled) AccessibilityHelper.vibrateClick(requireContext())
                viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
                    repository.restartStb()
                }
                return
            }
            "audio_stream" -> {
                val ch = repository.currentChannel.value
                if (ch != null) playAudioOnPhone(ch) else Toast.makeText(requireContext(), I18n.t("شبکه‌ای انتخاب نشده است"), Toast.LENGTH_SHORT).show()
                return
            }
            "stream" -> {
                val ch = repository.currentChannel.value
                if (ch != null) playVideoOnPhone(ch) else Toast.makeText(requireContext(), I18n.t("شبکه‌ای انتخاب نشده است"), Toast.LENGTH_SHORT).show()
                return
            }
            "stop_stream" -> {
                stopAudioPlayback()
                val msg = I18n.t("پخش زنده متوقف شد")
                AccessibilityHelper.announce(btnBottomMic, msg)
                Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()
                return
            }
            "rec_phone", "rec_phone_audio", "rec_phone_video" -> {
                val ch = repository.currentChannel.value
                val ip = repository.connectedIp.value
                if (ch == null || ip.isBlank()) {
                    Toast.makeText(requireContext(), I18n.t("شبکه‌ای برای ضبط یافت نشد"), Toast.LENGTH_SHORT).show()
                    return
                }
                if (com.gmscreen.accessible.player.StreamRecorderManager.isRecording) {
                    viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
                        val f = com.gmscreen.accessible.player.StreamRecorderManager.stopRecording()
                        withContext(Dispatchers.Main) {
                            updateAudioBarRecordBtn(false)
                            val msg = I18n.f("ضبط گوشی متوقف و ذخیره شد: {0}", f?.name ?: "")
                            AccessibilityHelper.announce(btnBottomMic, msg)
                            Toast.makeText(requireContext(), msg, Toast.LENGTH_LONG).show()
                        }
                    }
                } else {
                    val isAudioOnly = (action == "rec_phone_audio") || (action == "rec_phone" && ch.isRadio) || ch.isRadio
                    com.gmscreen.accessible.util.StoragePermissionHelper.ensureStoragePermissionForRecording(requireActivity()) {
                        viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
                            val f = com.gmscreen.accessible.player.StreamRecorderManager.startRecording(
                                requireContext(), repository.client, ip, ch, isAudioOnly = isAudioOnly
                            )
                            withContext(Dispatchers.Main) {
                                if (f != null) {
                                    updateAudioBarRecordBtn(true)
                                    val msg = I18n.f("ضبط {0} شبکه {1} آغاز شد", if (isAudioOnly) I18n.t("صوتی") else I18n.t("تصویری"), ch.serviceName)
                                    AccessibilityHelper.announce(btnBottomMic, msg)
                                    Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                    }
                }
                return
            }
            "stop_phone_rec" -> {
                viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
                    val f = com.gmscreen.accessible.player.StreamRecorderManager.stopRecording()
                    withContext(Dispatchers.Main) {
                        updateAudioBarRecordBtn(false)
                        val msg = I18n.f("ضبط گوشی متوقف و ذخیره شد: {0}", f?.name ?: "")
                        AccessibilityHelper.announce(btnBottomMic, msg)
                        Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()
                    }
                }
                return
            }
            "stop_stb_rec" -> {
                viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
                    repository.sendRcuKey(RcuKey.STOP)
                    kotlinx.coroutines.delay(800)
                    repository.sendRcuKey(RcuKey.OK)
                    kotlinx.coroutines.delay(500)
                    repository.sendRcuKey(RcuKey.EXIT)
                    com.gmscreen.accessible.service.GMScreenBackgroundService.notifyStbRecordingState(false, "")
                    withContext(Dispatchers.Main) {
                        val msg = I18n.t("دستور توقف ضبط فلش رسیور ارسال شد")
                        AccessibilityHelper.announce(btnBottomMic, msg)
                        Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()
                    }
                }
                return
            }
            "jump_first_channel" -> { btnJumpToFirstChannel.performClick(); return }
            "jump_last_channel" -> { btnJumpToLastChannel.performClick(); return }
            "filter_satellites" -> { showSatelliteSelectionDialog(); return }
            "open_rec" -> { com.gmscreen.accessible.util.RecordingsDialogHelper.showRecordingsDialog(requireContext(), btnBottomMic); return }
            "lang_fa", "lang_en", "lang_ar" -> {
                val targetLang = when (action) {
                    "lang_en" -> I18n.LANG_EN
                    "lang_ar" -> I18n.LANG_AR
                    else -> I18n.LANG_FA
                }
                val msg = when (targetLang) {
                    I18n.LANG_EN -> "App language switched to English"
                    I18n.LANG_AR -> "تم تغيير لغة التطبيق إلى العربية"
                    else -> "زبان برنامه به فارسی تغییر یافت"
                }
                AccessibilityHelper.announce(btnBottomMic, msg)
                Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()
                appConfig.appLanguage = targetLang
                com.gmscreen.accessible.voice.VoiceCustomizationManager.reloadForLanguage(requireContext())
                I18n.setLanguageAndApply(activity, targetLang, 1)
                return
            }
        }

        val (keyCode, desc) = when (action) {
            "ch_next" -> Pair(RcuKey.CH_NEXT, I18n.t("کانال بعدی زده شد"))
            "ch_prev" -> Pair(RcuKey.CH_PREV, I18n.t("کانال قبلی زده شد"))
            "recall" -> Pair(RcuKey.RECALL, I18n.t("بازگشت به کانال قبلی زده شد"))
            "tv_mode", "radio_mode" -> Pair(RcuKey.TV_RADIO, I18n.t("تغییر حالت بین تلویزیون و رادیو ارسال شد"))
            "vol_up" -> Pair(RcuKey.VOL_UP, I18n.t("صدا افزایش یافت"))
            "vol_down" -> Pair(RcuKey.VOL_DOWN, I18n.t("صدا کاهش یافت"))
            "audio_track" -> Pair(RcuKey.AUDIO, I18n.t("تغییر باند صدا ارسال شد"))
            "subtitle" -> Pair(RcuKey.SUBTITLE, I18n.t("زیرنویس تغییر کرد"))
            "menu" -> Pair(RcuKey.MENU, I18n.t("منوی رسیور باز شد"))
            "exit", "rcu_exit" -> Pair(RcuKey.EXIT, I18n.t("خروج ارسال شد"))
            "ok" -> Pair(RcuKey.OK, I18n.t("تأیید زده شد"))
            "epg" -> Pair(RcuKey.EPG, I18n.t("جدول EPG باز شد"))
            "info" -> Pair(RcuKey.INFO, I18n.t("اطلاعات شبکه باز شد"))
            "red_btn" -> Pair(RcuKey.RED, I18n.t("دکمه قرمز ارسال شد"))
            "green_btn" -> Pair(RcuKey.GREEN, I18n.t("دکمه سبز ارسال شد"))
            "yellow_btn" -> Pair(RcuKey.YELLOW, I18n.t("دکمه زرد ارسال شد"))
            "blue_btn" -> Pair(RcuKey.BLUE, I18n.t("دکمه آبی ارسال شد"))
            "rec_stb" -> {
                com.gmscreen.accessible.service.GMScreenBackgroundService.notifyStbRecordingState(true, repository.currentChannel.value?.serviceName ?: I18n.t("شبکه"))
                Pair(RcuKey.RECORD, I18n.t("دستور ضبط روی فلش رسیور ارسال شد"))
            }
            "refresh_channels" -> {
                viewLifecycleOwner.lifecycleScope.launch {
                    repository.refreshData()
                    val msg = I18n.t("لیست شبکه‌ها با موفقیت به‌روزرسانی شد")
                    AccessibilityHelper.announce(btnBottomMic, msg)
                    Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()
                }
                return
            }
            "status" -> {
                com.gmscreen.accessible.util.StatusHelper.announceStatus(requireContext(), repository, btnBottomMic)
                return
            }
            else -> Pair(null, "")
        }

        if (keyCode != null) {
            val fullMsg = I18n.f("دستور شنیده شد: {0}", desc)
            AccessibilityHelper.announce(btnBottomMic, fullMsg)
            Toast.makeText(requireContext(), fullMsg, Toast.LENGTH_SHORT).show()
            if (appConfig.hapticFeedbackEnabled) {
                AccessibilityHelper.vibrateClick(requireContext())
            }
            viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
                repository.sendRcuKey(keyCode)
            }
        } else {
            val msg = I18n.f("دستور «{0}» اجرا شد", heardText)
            AccessibilityHelper.announce(btnBottomMic, msg)
            Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        channelVoiceController?.destroy()
        channelVoiceController = null
        announceJob?.cancel()
        com.gmscreen.accessible.player.AudioStreamPlayer.removeListener(audioPlayerListener)
        com.gmscreen.accessible.player.StreamRecorderManager.removeListener(audioBarRecorderListener)
    }
}
