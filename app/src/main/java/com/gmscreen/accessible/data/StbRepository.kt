package com.gmscreen.accessible.data

import com.gmscreen.accessible.util.I18n
import android.content.Context
import com.gmscreen.accessible.data.model.Channel
import com.gmscreen.accessible.data.model.Satellite
import com.gmscreen.accessible.data.model.StbDevice
import com.gmscreen.accessible.data.model.StbState
import com.gmscreen.accessible.protocol.RcuKey
import com.gmscreen.accessible.protocol.StbClient
import com.gmscreen.accessible.protocol.StbDiscovery
import com.gmscreen.accessible.util.AppConfig
import com.gmscreen.accessible.util.AppLogger
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

class StbRepository(private val context: Context) {

    private val appConfig = AppConfig(context)
    private val discovery = StbDiscovery(context)
    val client = StbClient()

    var currentStbMode: Int = 0 // 0 = TV, 1 = Radio

    private val _isConnected = MutableStateFlow(false)
    val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

    private val _isReconnecting = MutableStateFlow(false)
    val isReconnecting: StateFlow<Boolean> = _isReconnecting.asStateFlow()

    sealed class ReconnectEvent {
        object Attempting : ReconnectEvent()
        data class Reconnected(val ip: String) : ReconnectEvent()
        object Failed : ReconnectEvent()
    }

    private val _reconnectEvent = MutableSharedFlow<ReconnectEvent>(extraBufferCapacity = 16)
    val reconnectEvent: SharedFlow<ReconnectEvent> = _reconnectEvent.asSharedFlow()

    private var isUserInitiatedDisconnect = false
    private var reconnectJob: Job? = null

    private val _connectedIp = MutableStateFlow("")
    val connectedIp: StateFlow<String> = _connectedIp.asStateFlow()

    private val _deviceModel = MutableStateFlow("")
    val deviceModel: StateFlow<String> = _deviceModel.asStateFlow()

    private val _channels = MutableStateFlow<List<Channel>>(emptyList())
    val channels: StateFlow<List<Channel>> = _channels.asStateFlow()

    private val _satellites = MutableStateFlow<List<Satellite>>(emptyList())
    val satellites: StateFlow<List<Satellite>> = _satellites.asStateFlow()

    private val _currentState = MutableStateFlow<StbState?>(null)
    val currentState: StateFlow<StbState?> = _currentState.asStateFlow()

    private val _currentChannel = MutableStateFlow<Channel?>(null)
    val currentChannel: StateFlow<Channel?> = _currentChannel.asStateFlow()

    private val _stbTimers = MutableStateFlow<List<Map<String, Any>>>(emptyList())
    val stbTimers: StateFlow<List<Map<String, Any>>> = _stbTimers.asStateFlow()

    private val _pvrFiles = MutableStateFlow<List<Map<String, Any>>>(emptyList())
    val pvrFiles: StateFlow<List<Map<String, Any>>> = _pvrFiles.asStateFlow()

    private val _isStbRecording = MutableStateFlow(false)
    val isStbRecording: StateFlow<Boolean> = _isStbRecording.asStateFlow()

    private val _stbRecordingChannelName = MutableStateFlow("")
    val stbRecordingChannelName: StateFlow<String> = _stbRecordingChannelName.asStateFlow()

    private val _stbRecordingStartTime = MutableStateFlow(0L)
    val stbRecordingStartTime: StateFlow<Long> = _stbRecordingStartTime.asStateFlow()

    private val _isStbPowerOn = MutableStateFlow(false)
    val isStbPowerOn: StateFlow<Boolean> = _isStbPowerOn.asStateFlow()

    @Volatile
    private var lastKnownMuteState: Boolean? = null

    fun setStbRecording(recording: Boolean, channelName: String = "") {
        _isStbRecording.value = recording
        _stbRecordingChannelName.value = if (recording) channelName else ""
        if (recording) {
            if (_stbRecordingStartTime.value == 0L) {
                _stbRecordingStartTime.value = System.currentTimeMillis()
            }
        } else {
            _stbRecordingStartTime.value = 0L
        }
    }

    @Volatile
    var isRecordingOrTimerBusy: Boolean = false

    private var monitorJob: Job? = null
    private val repoScope = CoroutineScope(Dispatchers.IO)

    suspend fun discoverDevices(): List<StbDevice> {
        return discovery.discover(timeoutMs = 3500)
    }

    suspend fun connect(ip: String): Result<Boolean> {
        isUserInitiatedDisconnect = false
        reconnectJob?.cancel()
        reconnectJob = null
        _isReconnecting.value = false
        return try {
            val success = client.connect(ip)
            if (success) {
                _isConnected.value = true
                _connectedIp.value = ip
                appConfig.lastConnectedIp = ip
                _deviceModel.value = client.formattedModel

                // Launch initial data fetch in background cleanly without monitor thread interference
                repoScope.launch {
                    _isStbPowerOn.value = client.isStbPowerOn()
                    refreshData()
                }
                Result.success(true)
            } else {
                Result.failure(Exception(I18n.t("اتصال به رسیور برقرار نشد")))
            }
        } catch (e: Exception) {
            _isConnected.value = false
            Result.failure(e)
        }
    }

    private fun startChannelMonitor() {
        monitorJob?.cancel()
        monitorJob = repoScope.launch {
            var consecutiveErrors = 0
            var standbyPollTicks = 0
            while (isActive && client.isConnected) {
                val isBusy = isRecordingOrTimerBusy ||
                    com.gmscreen.accessible.player.StreamRecorderManager.isRecording ||
                    com.gmscreen.accessible.player.StreamRecorderManager.isStreaming ||
                    _isStbRecording.value
                delay(if (isBusy) 4000L else 800L)
                if (!client.isConnected) break
                // Avoid socket conflicts during recent user/timer commands or active wake/switch transitions
                if (isRecordingOrTimerBusy || (System.currentTimeMillis() - client.lastUserCmdTime < 3000L)) {
                    continue
                }
                // If STB was marked off/standby, probe gently every ~8s without triggering false reconnects
                if (!_isStbPowerOn.value) {
                    standbyPollTicks++
                    if (standbyPollTicks >= 10) {
                        standbyPollTicks = 0
                        try {
                            if (client.isStbPowerOn()) {
                                _isStbPowerOn.value = true
                            }
                        } catch (_: Exception) {}
                    }
                    continue
                }
                standbyPollTicks = 0
                try {
                    val pid = client.getPlayingChannel()
                    if (pid != null) {
                        consecutiveErrors = 0
                        val cleanPid = pid.trim()
                        if (cleanPid.isNotBlank() && cleanPid != _currentChannel.value?.serviceId) {
                            val ch = _channels.value.find { c ->
                                c.serviceId == cleanPid ||
                                c.serviceId.endsWith(cleanPid) ||
                                cleanPid.endsWith(c.serviceId) ||
                                c.serviceId.trimStart('0') == cleanPid.trimStart('0')
                            }
                            if (ch != null) {
                                AppLogger.i("StbRepository", "Channel monitor: playing channel changed to ${ch.serviceName} (${ch.serviceId})")
                                _currentChannel.value = ch
                            }
                        }
                    } else if (!isBusy) {
                        consecutiveErrors++
                    }
                } catch (e: Exception) {
                    if (!isBusy) consecutiveErrors++
                    if (e is java.net.SocketTimeoutException || e is java.io.IOException) {
                        delay(1200)
                    }
                }

                // Only disconnect/reconnect on true socket loss, never blindly flip _isStbPowerOn = false on busy/missed reply
                if (!client.isConnected) {
                    break
                }
                if (!isBusy && consecutiveErrors >= 6) {
                    val stillOn = try { client.isStbPowerOn() } catch (_: Exception) { false }
                    _isStbPowerOn.value = stillOn
                    consecutiveErrors = 0
                    delay(1500)
                    continue
                }
            }

            if (!isUserInitiatedDisconnect && _isConnected.value) {
                AppLogger.w("StbRepository", "Connection lost unexpectedly. Triggering smart reconnect...")
                triggerSmartReconnect(silent = false)
            }
        }
    }

    fun triggerSmartReconnect(silent: Boolean = false) {
        if (_isReconnecting.value || isUserInitiatedDisconnect) return
        _isReconnecting.value = true
        if (!silent) {
            _reconnectEvent.tryEmit(ReconnectEvent.Attempting)
        }

        reconnectJob?.cancel()
        reconnectJob = repoScope.launch {
            val targetIp = appConfig.lastConnectedIp.ifBlank { _connectedIp.value }
            AppLogger.i("StbRepository", "Starting fast smart auto-reconnect loop to $targetIp...")

            var reconnected = false
            var activeIp = targetIp

            // Progressive smart retry:
            // Attempt 1: Immediate retry (delay 200ms, timeout 1500ms) - catches transient Wi-Fi handoffs
            // Attempt 2: Quick retry (delay 500ms, timeout 1800ms) + fast UDP scan
            // Attempts 3-25: Interleaved socket connect (1800ms) + UDP discovery every 2 attempts
            for (attempt in 1..25) {
                if (!isActive || isUserInitiatedDisconnect) break

                val delayMs = when (attempt) {
                    1 -> 200L
                    2 -> 500L
                    3 -> 800L
                    else -> 1000L
                }
                delay(delayMs)

                // 1. Direct connect to last known IP
                if (activeIp.isNotBlank()) {
                    val ok = client.connect(activeIp, timeoutMs = 1800)
                    if (ok) {
                        reconnected = true
                        break
                    }
                }

                // 2. Early UDP broadcast discovery starting on attempt 2, and every 2 attempts thereafter
                // in case the STB got a new DHCP IP or phone switched Wi-Fi AP
                if (attempt >= 2 && attempt % 2 == 0) {
                    try {
                        val devices = discovery.discover(timeoutMs = 1500)
                        if (devices.isNotEmpty()) {
                            val foundDevice = devices.first()
                            activeIp = foundDevice.ip
                            val ok = client.connect(activeIp, timeoutMs = 1800)
                            if (ok) {
                                reconnected = true
                                break
                            }
                        }
                    } catch (_: Exception) {}
                }
            }

            _isReconnecting.value = false

            if (reconnected) {
                _isConnected.value = true
                _connectedIp.value = activeIp
                appConfig.lastConnectedIp = activeIp
                _deviceModel.value = client.formattedModel
                _isStbPowerOn.value = client.isStbPowerOn()
                AppLogger.i("StbRepository", "Smart reconnect SUCCEEDED to $activeIp")
                if (!silent) {
                    _reconnectEvent.tryEmit(ReconnectEvent.Reconnected(activeIp))
                }
                if (_channels.value.isNotEmpty()) {
                    // Preserve existing 5,000-channel cache on quick reconnect so active recording/timers are never choked
                    try {
                        _currentState.value = client.fetchStbState()
                    } catch (_: Exception) {}
                    startChannelMonitor()
                } else {
                    refreshData()
                }
            } else {
                _isConnected.value = false
                _currentState.value = null
                AppLogger.w("StbRepository", "Smart reconnect FAILED after timeout.")
                if (!silent) {
                    _reconnectEvent.tryEmit(ReconnectEvent.Failed)
                }
            }
        }
    }

    fun forceDisconnectFast() {
        isUserInitiatedDisconnect = true
        reconnectJob?.cancel()
        reconnectJob = null
        _isReconnecting.value = false
        monitorJob?.cancel()
        monitorJob = null
        client.forceDisconnectNoBlock()
        _isConnected.value = false
        _isStbPowerOn.value = false
        _currentChannel.value = null
        _currentState.value = null
    }

    fun disconnect() {
        isUserInitiatedDisconnect = true
        reconnectJob?.cancel()
        reconnectJob = null
        _isReconnecting.value = false
        monitorJob?.cancel()
        monitorJob = null
        client.disconnect()
        _isConnected.value = false
        _isStbPowerOn.value = false
        _currentChannel.value = null
        _currentState.value = null
        _stbTimers.value = emptyList()
        _pvrFiles.value = emptyList()
    }

    suspend fun refreshData() {
        if (!client.isConnected) return
        monitorJob?.cancel()
        try {
            // 1. Fetch STB State first to get channel count
            val state = client.fetchStbState()
            _currentState.value = state
            currentStbMode = if (state.curChannelType == 1) 1 else 0

            // 2. Fetch Satellites and Transponders for names and frequencies
            val sats = client.fetchSatellites()
            _satellites.value = sats
            if (client.transponders.isEmpty()) {
                client.fetchTransponders()
            }

            // 3. Fetch Channels in 100-channel pages (supports 5,000+ channels)
            val toIdx = if (state.channelNum > 0) maxOf(state.channelNum - 1, 0) else 4999
            val chList = client.fetchChannels(toIndex = toIdx)

            if (chList.isNotEmpty()) {
                val satMap = sats.associate { it.satelliteId to it.satelliteName }
                var tvCounter = 1
                var radioCounter = 1
                for (ch in chList) {
                    ch.satelliteName = satMap[ch.satIndex] ?: I18n.f("ماهواره #{0}", ch.satIndex)
                    if (ch.frequency <= 0) {
                        val tp = client.transponders[ch.tpIndex]
                        ch.frequency = tp?.get("Freq")?.toString()?.toIntOrNull() ?: 0
                    }
                    if (ch.isRadio) {
                        ch.realChannelNum = radioCounter++
                    } else {
                        ch.realChannelNum = tvCounter++
                    }
                }

                // 4. Update currently playing channel BEFORE setting channels to avoid race conditions
                val playingPid = if (state.playingServiceId.isNotBlank()) state.playingServiceId else client.getPlayingChannel()
                val matched = if (!playingPid.isNullOrBlank()) {
                    chList.find { it.serviceId == playingPid || it.serviceId.endsWith(playingPid) }
                } else null

                _currentChannel.value = matched
                _channels.value = chList
                com.gmscreen.accessible.voice.VoiceCustomizationManager.autoIndexChannels(context, chList)
            }
        } catch (e: Exception) {
            e.printStackTrace()
        } finally {
            startChannelMonitor()
        }
    }

    suspend fun moveChannel(sourceChannel: Channel, targetChannel: Channel): Boolean {
        if (!client.isConnected) return false
        val ok = client.moveChannel(sourceChannel.serviceId, targetChannel.serviceId, sourceChannel.isRadio)
        if (ok) {
            val currentList = _channels.value.toMutableList()
            val srcIdx = currentList.indexOfFirst { it.serviceId == sourceChannel.serviceId }
            val tgtIdx = currentList.indexOfFirst { it.serviceId == targetChannel.serviceId }
            if (srcIdx != -1 && tgtIdx != -1) {
                val item = currentList.removeAt(srcIdx)
                currentList.add(tgtIdx, item)
                var tvCounter = 1
                var radioCounter = 1
                for (ch in currentList) {
                    if (ch.isRadio) {
                        ch.realChannelNum = radioCounter++
                    } else {
                        ch.realChannelNum = tvCounter++
                    }
                }
                _channels.value = currentList
            }
        }
        return ok
    }

    suspend fun deleteChannel(channel: Channel): Boolean {
        if (!client.isConnected) return false
        val ok = client.deleteChannel(channel.serviceId, channel.isRadio)
        if (ok) {
            val currentList = _channels.value.toMutableList()
            currentList.removeAll { it.serviceId == channel.serviceId }
            var tvCounter = 1
            var radioCounter = 1
            for (ch in currentList) {
                if (ch.isRadio) {
                    ch.realChannelNum = radioCounter++
                } else {
                    ch.realChannelNum = tvCounter++
                }
            }
            _channels.value = currentList
            if (_currentChannel.value?.serviceId == channel.serviceId) {
                _currentChannel.value = currentList.firstOrNull { it.isRadio == channel.isRadio }
            }
        }
        return ok
    }

    suspend fun refreshTimers() {
        if (!client.isConnected) return
        val timers = client.fetchTimers()
        _stbTimers.value = timers
    }

    suspend fun refreshPvrFiles() {
        if (!client.isConnected) return
        val files = client.fetchPvrFiles()
        _pvrFiles.value = files
    }

    suspend fun switchChannel(channel: Channel): Boolean {
        if (!client.isConnected) return false
        val success = client.switchChannel(channel.serviceId, channel.isRadio)
        if (success) {
            currentStbMode = if (channel.isRadio) 1 else 0
            _currentChannel.value = channel
        }
        return success
    }

    suspend fun getControlSettings(): Map<String, Any>? {
        if (!client.isConnected) return null
        return client.getControlSettings()
    }

    suspend fun verifyStbPassword(password: String): Boolean? {
        if (!client.isConnected) return null
        return client.verifyStbPassword(password)
    }

    suspend fun saveStbSettings(settings: Map<String, Any>): Boolean {
        if (!client.isConnected) return false
        return client.saveStbSettings(settings)
    }

    suspend fun sendRcuKey(keyCode: Int, trackVolume: Boolean = true): Boolean {
        if (!client.isConnected) return false
        val ok = client.sendRcuKey(keyCode)
        if (ok) {
            if (keyCode == 1041 || keyCode == RcuKey.POWER_TOGGLE) {
                _isStbPowerOn.value = !_isStbPowerOn.value
            } else if (trackVolume) {
                when (keyCode) {
                    RcuKey.VOL_UP -> appConfig.stepTrackedHardwareVolume(1)
                    RcuKey.VOL_DOWN -> appConfig.stepTrackedHardwareVolume(-1)
                }
            }
        }
        return ok
    }

    suspend fun restartStb(): Boolean {
        if (!client.isConnected) return false
        val ok = client.restartStb()
        if (ok) {
            isUserInitiatedDisconnect = false
            client.disconnect()
            // Wait briefly so the STB actually begins rebooting, then silently reconnect without false disconnect alarm
            repoScope.launch {
                delay(4000)
                triggerSmartReconnect(silent = true)
            }
        }
        return ok
    }

    suspend fun getMuteState(): Boolean? {
        if (!client.isConnected) return null
        val muted = client.getMuteState()
        if (muted != null) lastKnownMuteState = muted
        return muted
    }

    /**
     * Toggles Mute and queries live hardware Request 19 so the announcement
     * always reflects true ON/OFF alternating state without stale firmware issues.
     */
    suspend fun toggleMuteWithState(): Boolean? {
        if (!client.isConnected) return null
        val prevMuted = client.getMuteState() ?: lastKnownMuteState
        client.sendRcuKey(RcuKey.MUTE)
        delay(320)
        var afterMuted = client.getMuteState()
        if (afterMuted != null && prevMuted != null && afterMuted == prevMuted) {
            delay(250)
            afterMuted = client.getMuteState()
        }
        val resolved = if (afterMuted != null && (prevMuted == null || afterMuted != prevMuted)) {
            afterMuted
        } else {
            !(prevMuted ?: false)
        }
        lastKnownMuteState = resolved
        return resolved
    }

    suspend fun togglePowerWithState(): Boolean {
        if (!client.isConnected) return false
        val wasOn = client.isStbPowerOn()
        _isStbPowerOn.value = wasOn
        if (wasOn) {
            try {
                com.gmscreen.accessible.player.AudioStreamPlayer.stop()
            } catch (_: Exception) {}
        }
        client.sendRcuKey(RcuKey.POWER_TOGGLE)
        val newState = !wasOn
        _isStbPowerOn.value = newState
        if (newState) {
            lastKnownMuteState = null
        }
        AppLogger.i("StbRepository", "togglePowerWithState: wasOn=$wasOn -> newState=$newState")
        return newState
    }

    suspend fun isStbPowerOn(): Boolean {
        if (!client.isConnected) {
            _isStbPowerOn.value = false
            return false
        }
        val on = client.isStbPowerOn()
        _isStbPowerOn.value = on
        return on
    }

    suspend fun addStbTimer(timer: Map<String, Any>): Boolean {
        if (!client.isConnected) return false
        val ok = client.addStbTimer(timer)
        if (ok) refreshTimers()
        return ok
    }

    suspend fun getEpg(programId: String): Map<String, Any>? {
        if (!client.isConnected) return null
        return client.getEpg(programId)
    }

    suspend fun deleteStbTimer(timer: Map<String, Any>): Boolean {
        if (!client.isConnected) return false
        val ok = client.deleteStbTimer(timer)
        if (ok) refreshTimers()
        return ok
    }

    suspend fun changePassword(oldPwd: String, newPwd: String): Boolean {
        if (!client.isConnected) return false
        return client.changePassword(oldPwd, newPwd)
    }
}
