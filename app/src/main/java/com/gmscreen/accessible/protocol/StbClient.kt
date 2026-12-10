package com.gmscreen.accessible.protocol

import com.gmscreen.accessible.util.I18n
import com.gmscreen.accessible.data.model.Channel
import com.gmscreen.accessible.data.model.Satellite
import com.gmscreen.accessible.data.model.StbState
import com.gmscreen.accessible.util.AppLogger
import com.google.gson.Gson
import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import java.io.InputStream
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.Socket
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale
import java.util.zip.Inflater

class StbClient {

    private var socket: Socket? = null
    private var inputStream: InputStream? = null
    private var outputStream: OutputStream? = null
    private val clientLock = Any()

    var isConnected: Boolean = false
        private set

    var currentIp: String = ""
        private set

    var rawModel: String = ""
        private set

    var formattedModel: String = ""
        private set

    var lastUserCmdTime: Long = 0

    val transponders = mutableMapOf<Int, Map<String, Any>>()
    private var keepaliveJob: Job? = null
    private val clientScope = CoroutineScope(Dispatchers.IO)

    private val _notifications = MutableSharedFlow<String>(extraBufferCapacity = 64)
    val notifications = _notifications.asSharedFlow()

    suspend fun connect(ip: String, port: Int = ProtocolConstants.DEFAULT_PORT, timeoutMs: Int = 5000): Boolean = withContext(Dispatchers.IO) {
        synchronized(clientLock) {
            currentIp = ip
            val ok = connectLocked(ip, port, timeoutMs)
            if (ok) {
                startKeepalive()
            }
            ok
        }
    }

    private fun connectLocked(ip: String, port: Int = ProtocolConstants.DEFAULT_PORT, timeoutMs: Int = 5000): Boolean {
        disconnectLocked()
        try {
            val sock = Socket().apply {
                tcpNoDelay = true
                soTimeout = timeoutMs
                connect(InetSocketAddress(ip, port), timeoutMs)
            }
            socket = sock
            inputStream = sock.getInputStream()
            outputStream = sock.getOutputStream()

            // XML Handshake 998 with exact Windows payload
            val login = "<?xml version='1.0' encoding='UTF-8' standalone='yes' ?>" +
                    "<Command request=\"998\"><data>G-MScreen-Win</data><uuid>gm-screen-pc</uuid></Command>"
            val loginBytes = login.toByteArray(Charsets.UTF_8)
            val lenStr = String.format(Locale.US, "%07d", loginBytes.size)
            val pkt = "Start${lenStr}End".toByteArray(Charsets.US_ASCII) + loginBytes

            outputStream?.write(pkt)
            outputStream?.flush()

            // Read 108-byte Login Response
            val loginResp = ByteArray(108)
            var readTotal = 0
            val readStartTime = System.currentTimeMillis()
            while (readTotal < 108 && System.currentTimeMillis() - readStartTime < timeoutMs) {
                val r = inputStream?.read(loginResp, readTotal, 108 - readTotal) ?: -1
                if (r == -1) break
                readTotal += r
            }

            if (readTotal == 108) {
                val dec = ByteArray(108) { i ->
                    (loginResp[107 - i].toInt() xor 0x5B).toByte()
                }
                val magic = String(dec, 0, 12, Charsets.US_ASCII)
                if (magic.startsWith("39WwijOog")) {
                    val modelBytes = dec.copyOfRange(20, 52)
                    val endIdx = modelBytes.indexOf(0).let { if (it >= 0) it else modelBytes.size }
                    rawModel = String(modelBytes, 0, endIdx, Charsets.US_ASCII).trim()
                    formattedModel = ProtocolConstants.formatStbProductName(rawModel)
                    if (formattedModel.isBlank()) {
                        formattedModel = I18n.f("رسیور مدیااستار ({0})", ip)
                    }
                    isConnected = true
                    AppLogger.i("StbClient", "Connected successfully to $ip (model=$formattedModel)")
                    return true
                }
            }

            disconnectLocked()
            AppLogger.w("StbClient", "Login handshake failed with $ip: invalid magic response")
            return false
        } catch (e: Exception) {
            disconnectLocked()
            AppLogger.e("StbClient", "Connect error to $ip: ${e.message}", e)
            return false
        }
    }

    private fun startKeepalive() {
        keepaliveJob?.cancel()
        // No periodic sendCmd(26) - ALi receiver maintains connection on port 20000 without polling,
        // matching Windows implementation. Background sendCmd causes lock contention on the socket.
    }

    fun disconnect() {
        synchronized(clientLock) {
            keepaliveJob?.cancel()
            keepaliveJob = null
            disconnectLocked()
        }
    }

    private fun disconnectLocked() {
        try {
            socket?.close()
        } catch (_: Exception) {}
        socket = null
        inputStream = null
        outputStream = null
        isConnected = false
    }

    private fun drainSocket() {
        val s = socket ?: return
        try {
            val oldTimeout = s.soTimeout
            s.soTimeout = 20
            val tmp = ByteArray(2048)
            while ((inputStream?.available() ?: 0) > 0) {
                val r = inputStream?.read(tmp) ?: -1
                if (r <= 0) break
            }
            s.soTimeout = oldTimeout
        } catch (_: Exception) {}
    }

    private fun readExact(n: Int, timeoutMs: Int = 6000): ByteArray? {
        val stream = inputStream ?: return null
        val sock = socket ?: return null
        val buf = ByteArray(n)
        var total = 0
        val start = System.currentTimeMillis()
        return try {
            sock.soTimeout = timeoutMs
            while (total < n) {
                if (System.currentTimeMillis() - start > timeoutMs) return null
                val r = stream.read(buf, total, n - total)
                if (r == -1) {
                    disconnectLocked()
                    return null
                }
                total += r
            }
            buf
        } catch (_: java.net.SocketTimeoutException) {
            null
        } catch (_: Exception) {
            disconnectLocked()
            null
        }
    }

    private fun decompressZlib(raw: ByteArray): String {
        return try {
            val bais = java.io.ByteArrayInputStream(raw)
            val iis = java.util.zip.InflaterInputStream(bais)
            val bos = java.io.ByteArrayOutputStream(maxOf(raw.size * 6, 8192))
            val buf = ByteArray(4096)
            var n: Int
            while (iis.read(buf).also { n = it } != -1) {
                bos.write(buf, 0, n)
            }
            iis.close()
            bos.toString("UTF-8")
        } catch (e: Exception) {
            try {
                val bais = java.io.ByteArrayInputStream(raw)
                val iis = java.util.zip.InflaterInputStream(bais, java.util.zip.Inflater(true))
                val bos = java.io.ByteArrayOutputStream(maxOf(raw.size * 6, 8192))
                val buf = ByteArray(4096)
                var n: Int
                while (iis.read(buf).also { n = it } != -1) {
                    bos.write(buf, 0, n)
                }
                iis.close()
                bos.toString("UTF-8")
            } catch (e2: Exception) {
                android.util.Log.e("StbClient", "decompressZlib failed: ${e2.message}")
                ""
            }
        }
    }

    fun sendCmd(
        req: Int,
        fields: Map<String, Any>? = null,
        expectReply: Boolean = true,
        timeoutMs: Int = 6000
    ): List<Map<String, Any>>? {
        synchronized(clientLock) {
            for (attempt in 0..1) {
                if (!isConnected || socket == null || outputStream == null || inputStream == null) {
                    if (currentIp.isNotBlank()) {
                        val reconnected = connectLocked(currentIp, timeoutMs = 3000)
                        if (!reconnected) continue
                    } else {
                        return null
                    }
                }

                try {
                    drainSocket()

                    val body = mutableMapOf<String, Any>("request" to req.toString())
                    if (fields != null) {
                        body.putAll(fields)
                    }

                    val payload = Gson().toJson(body)
                    val payloadBytes = payload.toByteArray(Charsets.UTF_8)
                    val lenStr = String.format(Locale.US, "%07d", payloadBytes.size)
                    val pkt = "Start${lenStr}End".toByteArray(Charsets.US_ASCII) + payloadBytes

                    outputStream?.write(pkt)
                    outputStream?.flush()

                    if (!expectReply) {
                        return emptyList()
                    }

                    val startTime = System.currentTimeMillis()
                    while (System.currentTimeMillis() - startTime < timeoutMs) {
                        val remTime = (timeoutMs - (System.currentTimeMillis() - startTime)).toInt().coerceAtLeast(500)
                        val hdr = readExact(16, remTime) ?: break

                        val magic = String(hdr, 0, 4, Charsets.US_ASCII)
                        if (magic != "GCDH") {
                            disconnectLocked()
                            break
                        }

                        val bb = ByteBuffer.wrap(hdr).order(ByteOrder.LITTLE_ENDIAN)
                        bb.position(4)
                        val plen = bb.int
                        val mtype = bb.int
                        val status = bb.int

                        var resultList = mutableListOf<Map<String, Any>>()
                        if (plen > 0) {
                            val raw = readExact(plen, remTime) ?: break
                            try {
                                val jsonStr = decompressZlib(raw)
                                val parsed = JsonParser.parseString(jsonStr)
                                if (parsed.isJsonArray) {
                                    for (elem in parsed.asJsonArray) {
                                        if (elem.isJsonObject) {
                                            resultList.add(jsonObjectToMap(elem.asJsonObject))
                                        }
                                    }
                                } else if (parsed.isJsonObject) {
                                    val obj = parsed.asJsonObject
                                    if (obj.has("array") && obj.get("array").isJsonArray) {
                                        for (elem in obj.getAsJsonArray("array")) {
                                            if (elem.isJsonObject) {
                                                resultList.add(jsonObjectToMap(elem.asJsonObject))
                                            }
                                        }
                                    } else {
                                        resultList.add(jsonObjectToMap(obj))
                                    }
                                }
                            } catch (e: Exception) {
                                e.printStackTrace()
                            }
                        }

                        // Matches Windows Python stb_api.py:
                        if (mtype == req || (req == 3 && (mtype == 3 || mtype == 2001)) || (req == 1020 && (mtype == 1020 || mtype == 2005)) || (req == 1053 && (mtype == 1053 || mtype == 2014 || mtype == 2027))) {
                            return resultList
                        } else if (mtype >= 2000) {
                            // Asynchronous broadcast notification (e.g. 2001, 2002), continue waiting for command reply
                            continue
                        } else {
                            // Generic ACK from receiver (plen == 0 or mtype == 0 or status == 0)
                            return resultList
                        }
                    }
                } catch (e: Exception) {
                    if (e is java.net.SocketTimeoutException) {
                        return null
                    }
                    disconnectLocked()
                    if (attempt == 0 && currentIp.isNotBlank()) {
                        continue
                    }
                }
            }
            return null
        }
    }

    private fun jsonObjectToMap(obj: JsonObject): Map<String, Any> {
        val map = mutableMapOf<String, Any>()
        for ((k, v) in obj.entrySet()) {
            when {
                v.isJsonPrimitive -> {
                    val prim = v.asJsonPrimitive
                    when {
                        prim.isNumber -> map[k] = prim.asNumber
                        prim.isBoolean -> map[k] = prim.asBoolean
                        else -> map[k] = prim.asString
                    }
                }
                v.isJsonArray -> map[k] = jsonArrayToList(v.asJsonArray)
                v.isJsonObject -> map[k] = jsonObjectToMap(v.asJsonObject)
                else -> map[k] = ""
            }
        }
        return map
    }

    private fun jsonArrayToList(arr: JsonArray): List<Any> {
        val list = mutableListOf<Any>()
        for (item in arr) {
            when {
                item.isJsonPrimitive -> list.add(item.asString)
                item.isJsonObject -> list.add(jsonObjectToMap(item.asJsonObject))
                item.isJsonArray -> list.add(jsonArrayToList(item.asJsonArray))
            }
        }
        return list
    }

    suspend fun getPlayingChannel(): String? = withContext(Dispatchers.IO) {
        val res = sendCmd(3, timeoutMs = 1500)
        if (!res.isNullOrEmpty()) {
            val d = res[0]
            val dataVal = d["Data"]?.toString()
                ?: d["ServiceID"]?.toString()
                ?: d["ProgramId"]?.toString()
                ?: d["program_id"]?.toString()
            if (!dataVal.isNullOrBlank()) {
                return@withContext dataVal
            }
        }
        null
    }

    suspend fun fetchStbState(): StbState = withContext(Dispatchers.IO) {
        var res = sendCmd(14, timeoutMs = 5000)
        if (res.isNullOrEmpty()) {
            res = sendCmd(15, timeoutMs = 5000)
        }
        val playingPid = getPlayingChannel() ?: ""
        if (!res.isNullOrEmpty()) {
            val d = res[0]
            val chNum = d["ChannelNum"]?.toString()?.toIntOrNull() ?: 0
            val curProg = d["CurProgNumber"]?.toString() ?: ""
            val playing = if (playingPid.isNotBlank()) playingPid else if (curProg.isNotBlank()) curProg else (d["playingServiceId"]?.toString() ?: "")
            val power = d["PowerMode"]?.toString()?.toIntOrNull() ?: 1
            return@withContext StbState(
                channelNum = chNum,
                playingServiceId = playing,
                powerMode = power
            )
        }
        StbState(playingServiceId = playingPid)
    }

    suspend fun getStbTime(): Map<String, Any>? = withContext(Dispatchers.IO) {
        val res = sendCmd(11, timeoutMs = 3000)
        res?.firstOrNull()
    }

    suspend fun fetchBoxInfo(): Map<String, Any>? = withContext(Dispatchers.IO) {
        var res = sendCmd(14, timeoutMs = 5000)
        if (res.isNullOrEmpty()) {
            res = sendCmd(15, timeoutMs = 5000)
        }
        val merged = (res?.firstOrNull() ?: emptyMap()).toMutableMap()
        try {
            val timeRes = getStbTime()
            if (timeRes != null) {
                merged.putAll(timeRes)
            }
        } catch (_: Exception) {}
        merged
    }

    suspend fun fetchSatellites(): List<Satellite> = withContext(Dispatchers.IO) {
        val sats = mutableListOf<Satellite>()
        val res = sendCmd(22, timeoutMs = 5000) ?: return@withContext sats
        for (item in res) {
            val idx = item["SatIndex"]?.toString()?.toIntOrNull() ?: continue
            val name = item["SatName"]?.toString() ?: I18n.f("ماهواره {0}", idx)
            val longi = item["SatLongitude"]?.toString()?.toIntOrNull() ?: 0
            sats.add(Satellite(idx, name, longi))
        }
        sats
    }

    suspend fun fetchTransponders(): Map<Int, Map<String, Any>> = withContext(Dispatchers.IO) {
        val res = sendCmd(24, timeoutMs = 8000)
        if (!res.isNullOrEmpty()) {
            transponders.clear()
            for (tp in res) {
                val tpIdx = tp["TPIndex"]?.toString()?.toIntOrNull()
                if (tpIdx != null) {
                    transponders[tpIdx] = tp
                }
            }
        }
        transponders
    }

    suspend fun buildSatIpQuery(channel: Channel): String? = withContext(Dispatchers.IO) {
        val sid = channel.serviceId
        if (sid.length < 9) return@withContext null
        val tpIdx = sid.substring(4, 9).toIntOrNull() ?: return@withContext null
        var tp = transponders[tpIdx]
        if (tp == null) {
            fetchTransponders()
            tp = transponders[tpIdx]
        }
        if (tp == null) return@withContext null

        val isRadio = channel.isRadio
        val vpid = if (isRadio) 0 else channel.videoPid
        val apid = channel.audioPid
        val pmt = channel.pmtPid
        val prognumber = sid.takeLast(4)
        val pidsStr = if (isRadio) "0,$pmt,$apid" else "$vpid,$apid,8191,0,$pmt"

        val satIdx = tp["SatIndex"] ?: 0
        val freq = tp["Freq"] ?: 0
        val pol = if (tp["POL"]?.toString() == "1") "v" else "h"
        val sr = tp["SR"] ?: 0
        val fec = tp["FEC"] ?: 0

        "?alisatid=$satIdx&freq=$freq&pol=$pol&msys=dvbs2&mtype=8psk&ro=0.35&plts=on&sr=$sr&fec=$fec&camode=0&vpid=$vpid&apid=$apid&ttxpid=8191&subtpid=0&pmt=$pmt&prognumber=$prognumber&pids=$pidsStr"
    }

    suspend fun fetchChannels(toIndex: Int? = null): List<Channel> = withContext(Dispatchers.IO) {
        val channels = mutableListOf<Channel>()
        val maxIndex = toIndex ?: 4999
        val step = 100
        var cur = 0
        while (cur <= maxIndex) {
            val stop = minOf(cur + step - 1, maxIndex)
            val fields = mapOf(
                "array" to listOf(
                    mapOf(
                        "FromIndex" to cur.toString(),
                        "ToIndex" to stop.toString()
                    )
                )
            )
            var res = sendCmd(0, fields, expectReply = true, timeoutMs = 8000)
            if (res.isNullOrEmpty()) {
                kotlinx.coroutines.delay(200)
                res = sendCmd(0, fields, expectReply = true, timeoutMs = 8000)
            }
            if (res.isNullOrEmpty()) break

            val validBatch = res.filter { it["ServiceID"] != null }
            if (validBatch.isEmpty()) break

            for (c in validBatch) {
                val sid = c["ServiceID"]?.toString() ?: continue
                val sName = c["ServiceName"]?.toString() ?: I18n.t("کانال")
                val isRadio = (c["Radio"]?.toString() == "1")
                val isHd = (c["HD"]?.toString() == "1")
                val isLocked = (c["Lock"]?.toString() == "1")
                val vPid = c["VideoPID"]?.toString()?.toIntOrNull() ?: 0
                val aPid = when (val audioArr = c["AudioArray"]) {
                    is List<*> -> {
                        val first = audioArr.firstOrNull()
                        if (first is Map<*, *>) {
                            first["PID"]?.toString()?.toIntOrNull() ?: 0
                        } else 0
                    }
                    is Map<*, *> -> audioArr["PID"]?.toString()?.toIntOrNull() ?: 0
                    else -> c["AudioPID"]?.toString()?.toIntOrNull() ?: 0
                }
                val pmt = c["PMTPID"]?.toString()?.toIntOrNull() ?: 0
                val satIdx = if (sid.length >= 4) sid.substring(0, 4).toIntOrNull() ?: 0 else 0
                val tpIdx = if (sid.length >= 9) sid.substring(4, 9).toIntOrNull() ?: 0 else 0

                val tp = transponders[tpIdx]
                val freq = tp?.get("Freq")?.toString()?.toIntOrNull() ?: 0

                channels.add(
                    Channel(
                        serviceId = sid,
                        serviceName = sName,
                        isRadio = isRadio,
                        isHd = isHd,
                        isLocked = isLocked,
                        satIndex = satIdx,
                        tpIndex = tpIdx,
                        videoPid = vPid,
                        audioPid = aPid,
                        pmtPid = pmt,
                        frequency = freq
                    )
                )
            }
            if (validBatch.size < (stop - cur + 1)) break
            cur = stop + 1
            kotlinx.coroutines.delay(50)
        }
        channels
    }

    suspend fun switchChannel(serviceId: String, isRadio: Boolean): Boolean = withContext(Dispatchers.IO) {
        lastUserCmdTime = System.currentTimeMillis()
        val radioStr = if (isRadio) "1" else "0"
        val payload = mapOf(
            "TotalNum" to "1",
            "TvState" to radioStr,
            "array" to listOf(
                mapOf(
                    "ProgramId" to serviceId,
                    "TvState" to radioStr,
                    "channelType" to if (isRadio) 1 else 0
                )
            )
        )
        var res = sendCmd(1000, payload, expectReply = true, timeoutMs = 5000)
        if (res == null) {
            kotlinx.coroutines.delay(200)
            res = sendCmd(1000, payload, expectReply = true, timeoutMs = 5000)
        }
        val ok = res != null
        AppLogger.i("StbClient", "switchChannel: serviceId=$serviceId, isRadio=$isRadio, result=$ok")
        ok
    }

    suspend fun moveChannel(programId: String, targetProgramId: String, isRadio: Boolean): Boolean = withContext(Dispatchers.IO) {
        lastUserCmdTime = System.currentTimeMillis()
        val radioStr = if (isRadio) "1" else "0"
        val payload = mapOf(
            "TotalNum" to "1",
            "array" to listOf(
                mapOf(
                    "TvState" to radioStr,
                    "ProgramId" to programId,
                    "MoveToPosition" to targetProgramId
                )
            )
        )
        val res = sendCmd(1005, payload, expectReply = true, timeoutMs = 6000)
        val ok = res != null
        AppLogger.i("StbClient", "moveChannel: $programId -> $targetProgramId, result=$ok")
        ok
    }

    suspend fun deleteChannel(programId: String, isRadio: Boolean): Boolean = withContext(Dispatchers.IO) {
        lastUserCmdTime = System.currentTimeMillis()
        val radioStr = if (isRadio) "1" else "0"
        val payload = mapOf(
            "TotalNum" to "1",
            "array" to listOf(
                mapOf(
                    "TvState" to radioStr,
                    "ProgramId" to programId
                )
            )
        )
        val res = sendCmd(1002, payload, expectReply = true, timeoutMs = 5000)
        val ok = res != null
        AppLogger.i("StbClient", "deleteChannel: programId=$programId, isRadio=$isRadio, result=$ok")
        ok
    }

    private fun parseIntFlag(v: Any?): Int {
        if (v == null) return 0
        if (v is Boolean) return if (v) 1 else 0
        if (v is Number) return if (v.toInt() != 0) 1 else 0
        val s = v.toString().trim()
        return if (s == "true" || (s.toIntOrNull() ?: 0) != 0) 1 else 0
    }

    suspend fun getControlSettings(timeoutMs: Int = 2500): Map<String, Any>? = withContext(Dispatchers.IO) {
        if (!isConnected) return@withContext null
        val merged = mutableMapOf<String, Any>()
        var gotAny = false

        val res13 = sendCmd(13, timeoutMs = timeoutMs)
        if (!res13.isNullOrEmpty()) {
            merged.putAll(res13[0])
            gotAny = true
        }

        val res20 = sendCmd(20, timeoutMs = timeoutMs)
        if (!res20.isNullOrEmpty()) {
            merged.putAll(res20[0])
            gotAny = true
        }

        if (!gotAny) return@withContext null

        if (merged.containsKey("InstallationLock") && !merged.containsKey("InstallLock")) {
            merged["InstallLock"] = merged["InstallationLock"]!!
        } else if (merged.containsKey("InstallLock") && !merged.containsKey("InstallationLock")) {
            merged["InstallationLock"] = merged["InstallLock"]!!
        }

        if (merged.containsKey("EditChannelLock") && !merged.containsKey("EditLock")) {
            merged["EditLock"] = merged["EditChannelLock"]!!
        } else if (merged.containsKey("EditLock") && !merged.containsKey("EditChannelLock")) {
            merged["EditChannelLock"] = merged["EditLock"]!!
        }

        if (merged.containsKey("ScreenLock") && !merged.containsKey("IsLockScreen")) {
            merged["IsLockScreen"] = merged["ScreenLock"]!!
        } else if (merged.containsKey("IsLockScreen") && !merged.containsKey("ScreenLock")) {
            merged["ScreenLock"] = merged["IsLockScreen"]!!
        }

        if (!merged.containsKey("PasswordLock") && merged.containsKey("ScreenLock")) {
            merged["PasswordLock"] = merged["ScreenLock"]!!
        }

        merged
    }

    suspend fun setSleepTimer(sleepSwitch: Int, sleepTime: Int): Boolean = withContext(Dispatchers.IO) {
        val sw = if (sleepSwitch != 0) 1 else 0
        val payload = mutableMapOf<String, Any>("SleepSwitch" to sw.toString())
        payload["SleepTime"] = if (sw == 1) maxOf(1, sleepTime).toString() else "0"
        val res = sendCmd(1050, payload, expectReply = true, timeoutMs = 4000)
        res != null
    }

    suspend fun saveParentalLocks(locks: Map<String, Any>, curLive: Map<String, Any>? = null): Boolean = withContext(Dispatchers.IO) {
        val pwLock = parseIntFlag(locks["PasswordLock"] ?: curLive?.get("PasswordLock") ?: 0)
        val svcLock = parseIntFlag(locks["ServiceLock"] ?: curLive?.get("ServiceLock") ?: 0)
        val instLock = parseIntFlag(locks["InstallLock"] ?: locks["InstallationLock"] ?: curLive?.get("InstallationLock") ?: 0)
        val editLock = parseIntFlag(locks["EditLock"] ?: locks["EditChannelLock"] ?: curLive?.get("EditChannelLock") ?: 0)
        val setLock = parseIntFlag(locks["SettingsLock"] ?: curLive?.get("SettingsLock") ?: 0)
        val netLock = parseIntFlag(locks["NetworkLock"] ?: curLive?.get("NetworkLock") ?: 0)
        val ageRating = locks["AgeRating"]?.toString()?.toIntOrNull()
            ?: curLive?.get("AgeRating")?.toString()?.toIntOrNull()
            ?: 0

        val payload = mapOf(
            "array" to listOf(
                mapOf(
                    "PasswordLock" to pwLock.toString(),
                    "ServiceLock" to svcLock.toString(),
                    "InstallLock" to instLock.toString(),
                    "EditLock" to editLock.toString(),
                    "SettingsLock" to setLock.toString(),
                    "NetworkLock" to netLock.toString(),
                    "AgeRating" to ageRating.toString()
                )
            )
        )
        val res = sendCmd(1051, payload, expectReply = true, timeoutMs = 4000)
        res != null
    }

    suspend fun togglePowerMode(): Int? = withContext(Dispatchers.IO) {
        val beforePm = sendCmd(13, timeoutMs = 2000)?.firstOrNull()?.get("PowerMode")?.toString()?.toIntOrNull()
        // Official GM Screen (GsParentControlActivity.b0 & GsChannelListFragment$a) uses Request 1041 for Standby/PowerMode
        var res = sendCmd(1041, expectReply = true, timeoutMs = 2500)
        if (res == null) {
            sendCmd(1041, expectReply = false, timeoutMs = 1500)
        }
        kotlinx.coroutines.delay(if (beforePm == 0 || beforePm == null) 1400L else 900L)
        val res13 = sendCmd(13, timeoutMs = 2500)
        val pm = res13?.firstOrNull()?.get("PowerMode")?.toString()?.toIntOrNull()
        if (pm != null) {
            if (beforePm != null && pm == beforePm) {
                AppLogger.w("StbClient", "togglePowerMode (1041): PowerMode remained $pm")
                return@withContext null
            }
            return@withContext pm
        }
        // When entering Standby (1 -> 0), ALi firmware may stop answering Request 13 over TCP
        if (beforePm == 1 && !isStbPowerOn()) {
            return@withContext 0
        }
        if (res != null) (if (beforePm == 1) 0 else 1) else null
    }

    suspend fun toggleScreenLock(): Int? = withContext(Dispatchers.IO) {
        val beforeSl = sendCmd(13, timeoutMs = 2000)?.firstOrNull()?.get("ScreenLock")?.toString()?.toIntOrNull()
        val res = sendCmd(1053, expectReply = true, timeoutMs = 2500)
        kotlinx.coroutines.delay(500)
        val afterSl = sendCmd(13, timeoutMs = 2000)?.firstOrNull()?.get("ScreenLock")?.toString()?.toIntOrNull()
        if (afterSl != null) {
            if (beforeSl != null && afterSl == beforeSl) {
                AppLogger.w("StbClient", "toggleScreenLock (1053): ScreenLock remained $afterSl")
                return@withContext afterSl
            }
            return@withContext afterSl
        }
        if (res != null && beforeSl != null) (if (beforeSl == 1) 0 else 1) else null
    }

    suspend fun verifyStbPassword(password: String): Boolean? = withContext(Dispatchers.IO) {
        val res = sendCmd(1056, mapOf("data" to password), expectReply = true, timeoutMs = 3000)
        if (!res.isNullOrEmpty()) {
            val v = res[0]["Data"] ?: res[0]["data"]
            if (v != null) {
                return@withContext (v.toString().trim() == "1")
            }
        }
        val res20 = sendCmd(20, timeoutMs = 3000)
        if (!res20.isNullOrEmpty()) {
            val hwPwd = res20[0]["Password"]?.toString()?.trim()
            if (!hwPwd.isNullOrEmpty()) {
                return@withContext (hwPwd == password)
            }
        }
        null
    }

    suspend fun saveStbSettings(settings: Map<String, Any>): Boolean = withContext(Dispatchers.IO) {
        if (!isConnected) return@withContext false
        lastUserCmdTime = System.currentTimeMillis()

        var curLive = getControlSettings(timeoutMs = 2500)
        val desiredPm = settings["PowerMode"]?.toString()?.toIntOrNull()
        val initialPm = curLive?.get("PowerMode")?.toString()?.toIntOrNull()

        // If waking from Standby (0 -> 1), send 1041 first so the STB becomes responsive for 1050/1051/1053
        if (desiredPm == 1 && (curLive == null || initialPm == 0)) {
            val wokenPm = togglePowerMode()
            if (wokenPm == null) {
                AppLogger.w("StbClient", "saveStbSettings: Request 1041 (wake PowerMode) failed")
                return@withContext false
            }
            curLive = getControlSettings(timeoutMs = 2500) ?: curLive
        }

        val sleepSw = parseIntFlag(settings["SleepSwitch"])
        val sleepTm = settings["SleepTime"]?.toString()?.toIntOrNull() ?: 0
        val sleepChanged = curLive == null ||
            parseIntFlag(curLive["SleepSwitch"]) != sleepSw ||
            (curLive["SleepTime"]?.toString()?.toIntOrNull() ?: 0) != sleepTm
        if (sleepChanged && !setSleepTimer(sleepSw, sleepTm)) {
            AppLogger.w("StbClient", "saveStbSettings: Request 1050 (Sleep Timer) failed")
            return@withContext false
        }

        val locksChanged = curLive == null ||
            parseIntFlag(settings["PasswordLock"]) != parseIntFlag(curLive["PasswordLock"]) ||
            parseIntFlag(settings["ServiceLock"] ?: curLive["ServiceLock"]) != parseIntFlag(curLive["ServiceLock"]) ||
            parseIntFlag(settings["InstallLock"] ?: settings["InstallationLock"]) != parseIntFlag(curLive["InstallationLock"]) ||
            parseIntFlag(settings["EditLock"] ?: settings["EditChannelLock"]) != parseIntFlag(curLive["EditChannelLock"]) ||
            parseIntFlag(settings["SettingsLock"]) != parseIntFlag(curLive["SettingsLock"]) ||
            parseIntFlag(settings["NetworkLock"] ?: curLive["NetworkLock"]) != parseIntFlag(curLive["NetworkLock"]) ||
            (settings["AgeRating"]?.toString()?.toIntOrNull() ?: 0) != (curLive["AgeRating"]?.toString()?.toIntOrNull() ?: 0)
        if (locksChanged && !saveParentalLocks(settings, curLive)) {
            AppLogger.w("StbClient", "saveStbSettings: Request 1051 (Parental Locks) failed")
            return@withContext false
        }

        val desiredSl = settings["ScreenLock"]?.toString()?.toIntOrNull()
        val currentSl = curLive?.get("ScreenLock")?.toString()?.toIntOrNull()
        if (desiredSl != null && currentSl != null && desiredSl != currentSl) {
            toggleScreenLock()
        }

        val currentPmAfter = curLive?.get("PowerMode")?.toString()?.toIntOrNull()
        if (desiredPm == 0 && (currentPmAfter == null || currentPmAfter != 0)) {
            val newPm = togglePowerMode()
            if (newPm == null) {
                AppLogger.w("StbClient", "saveStbSettings: Request 1041 (enter Standby) failed")
                return@withContext false
            }
        }

        AppLogger.i("StbClient", "saveStbSettings: 1050/1051/1053/1041 applied successfully")
        true
    }

    suspend fun restartStb(): Boolean = withContext(Dispatchers.IO) {
        lastUserCmdTime = System.currentTimeMillis()
        val res = sendCmd(1043, expectReply = false, timeoutMs = 2000)
        AppLogger.i("StbClient", "restartStb (Request 1043) sent")
        true
    }

    suspend fun getMuteState(): Boolean? = withContext(Dispatchers.IO) {
        val res = sendCmd(19, timeoutMs = 2500)
        if (!res.isNullOrEmpty()) {
            val raw = res[0]["Data"] ?: res[0]["data"]
            if (raw != null) {
                val s = raw.toString().trim().lowercase()
                if (s == "true") return@withContext true
                if (s == "false") return@withContext false
                val n = s.toIntOrNull()
                if (n != null) return@withContext (n != 0)
            }
        }
        null
    }

    suspend fun checkTcpReachable(timeoutMs: Int = 800): Boolean = withContext(Dispatchers.IO) {
        val ip = currentIp
        if (ip.isBlank()) return@withContext false
        var testSock: java.net.Socket? = null
        try {
            testSock = java.net.Socket()
            testSock.connect(java.net.InetSocketAddress(ip, ProtocolConstants.DEFAULT_PORT), timeoutMs)
            true
        } catch (_: Exception) {
            false
        } finally {
            try { testSock?.close() } catch (_: Exception) {}
        }
    }

    suspend fun isStbPowerOn(): Boolean = withContext(Dispatchers.IO) {
        if (!isConnected) return@withContext false
        try {
            var res = sendCmd(14, timeoutMs = 2000)
            if (res.isNullOrEmpty()) res = sendCmd(15, timeoutMs = 2000)
            if (!res.isNullOrEmpty()) {
                val d = res[0]
                val mode = d["PowerMode"]?.toString()?.toIntOrNull()
                val standby = d["Standby"]?.toString()?.toIntOrNull()
                if (standby != null && standby == 1) return@withContext false
                if (mode != null && mode != 1) return@withContext false
                val curProg = d["CurProgNumber"]?.toString()?.trim()
                if (curProg == "0") return@withContext false
                val playing = getPlayingChannel()
                if (playing.isNullOrBlank() || playing.trim() == "0") return@withContext false
                return@withContext true
            }
        } catch (_: Exception) {}
        // When in standby, ALi STBs keep port 20000 socket open but do not reply to high-level commands
        false
    }

    suspend fun sendRcuKey(keyCode: Int): Boolean = withContext(Dispatchers.IO) {
        lastUserCmdTime = System.currentTimeMillis()
        if (keyCode == 1041 || keyCode == RcuKey.POWER_TOGGLE) {
            val res = sendCmd(1041, expectReply = true, timeoutMs = 2000)
            AppLogger.i("StbClient", "sendRcuKey POWER_TOGGLE (1041): reply=${res != null}")
            return@withContext isConnected
        }
        val payload = mapOf(
            "array" to listOf(
                mapOf("KeyValue" to keyCode.toString())
            )
        )
        val res = sendCmd(1040, payload, expectReply = true, timeoutMs = 2000)
        val ok = res != null
        AppLogger.i("StbClient", "sendRcuKey: keyCode=$keyCode, result=$ok")
        ok
    }

    suspend fun fetchTimers(): List<Map<String, Any>> = withContext(Dispatchers.IO) {
        sendCmd(1020, timeoutMs = 5000) ?: emptyList()
    }

    suspend fun addStbTimer(timer: Map<String, Any>): Boolean = withContext(Dispatchers.IO) {
        val payload = mapOf("array" to listOf(timer))
        val res = sendCmd(1021, payload, expectReply = true, timeoutMs = 5000)
        res != null
    }

    suspend fun editStbTimer(timer: Map<String, Any>): Boolean = withContext(Dispatchers.IO) {
        val payload = mapOf("array" to listOf(timer))
        val res = sendCmd(1022, payload, expectReply = true, timeoutMs = 5000)
        res != null
    }

    suspend fun deleteStbTimer(timer: Map<String, Any>): Boolean = withContext(Dispatchers.IO) {
        val payload = mapOf("array" to listOf(timer))
        val res = sendCmd(1023, payload, expectReply = true, timeoutMs = 5000)
        res != null
    }

    suspend fun fetchPvrFiles(): List<Map<String, Any>> = withContext(Dispatchers.IO) {
        sendCmd(27, timeoutMs = 5000) ?: emptyList()
    }

    suspend fun powerToggle(): Boolean = withContext(Dispatchers.IO) {
        sendRcuKey(RcuKey.POWER_TOGGLE)
    }

    suspend fun getEpg(programId: String): Map<String, Any>? = withContext(Dispatchers.IO) {
        try {
            val payload = mapOf("array" to listOf(mapOf("ProgramId" to programId)))
            var res = sendCmd(5, payload, expectReply = true, timeoutMs = 6000)
            var map = if (res is List<*> && res.isNotEmpty() && res[0] is Map<*, *>) {
                @Suppress("UNCHECKED_CAST")
                res[0] as Map<String, Any>
            } else if (res is Map<*, *>) {
                @Suppress("UNCHECKED_CAST")
                res as Map<String, Any>
            } else {
                null
            }

            // Fallback: If STB expects 4-digit program ID or ServiceID
            if (map == null || (map["daily_epg_list"] as? List<*>)?.isEmpty() == true) {
                val shortId = if (programId.length >= 4) programId.takeLast(4) else programId
                val fallbackPayload = mapOf("array" to listOf(mapOf("ProgramId" to shortId, "ServiceID" to programId)))
                val resFallback = sendCmd(5, fallbackPayload, expectReply = true, timeoutMs = 4000)
                if (resFallback is List<*> && resFallback.isNotEmpty() && resFallback[0] is Map<*, *>) {
                    @Suppress("UNCHECKED_CAST")
                    map = resFallback[0] as Map<String, Any>
                }
            }
            AppLogger.i("StbClient", "getEpg for $programId: found=${map != null}")
            map
        } catch (e: Exception) {
            AppLogger.e("StbClient", "getEpg error: ${e.message}")
            null
        }
    }

    suspend fun sendOsdMessage(msg: String): Boolean = withContext(Dispatchers.IO) {
        val payload = mapOf("array" to listOf(mapOf("Message" to msg, "Time" to "5")))
        sendCmd(1042, payload, timeoutMs = 3000) != null
    }

    suspend fun changePassword(oldPwd: String, newPwd: String): Boolean = withContext(Dispatchers.IO) {
        val payload = mapOf(
            "OldPassword" to oldPwd,
            "NewPassword" to newPwd
        )
        val res = sendCmd(1052, payload, expectReply = true, timeoutMs = 4000) ?: return@withContext false
        if (res.isNotEmpty()) {
            val v = res[0]["Data"] ?: res[0]["data"] ?: res[0]["Result"] ?: res[0]["result"]
            if (v != null) {
                return@withContext (v.toString().trim() == "1")
            }
        }
        verifyStbPassword(newPwd) ?: true
    }
}
