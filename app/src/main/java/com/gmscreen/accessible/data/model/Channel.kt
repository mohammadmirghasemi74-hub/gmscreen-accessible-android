package com.gmscreen.accessible.data.model

import com.gmscreen.accessible.util.I18n
data class Channel(
    val serviceId: String,
    val serviceName: String,
    val isRadio: Boolean = false,
    val isHd: Boolean = false,
    val isLocked: Boolean = false,
    val satIndex: Int = 0,
    val tpIndex: Int = 0,
    val videoPid: Int = 0,
    val audioPid: Int = 0,
    val pmtPid: Int = 0,
    var realChannelNum: Int = 0,
    var satelliteName: String = "",
    var frequency: Int = 0
) {
    val channelNumber: Int get() = realChannelNum
    val satelliteId: Int get() = satIndex
    val isScrambled: Boolean get() = isLocked
    val serviceType: Int get() = if (isRadio) 2 else 1

    fun toSatIpUrl(stbIp: String, customQuery: String? = null): String {
        if (!customQuery.isNullOrBlank()) {
            val q = if (customQuery.startsWith("?")) customQuery else "?$customQuery"
            return "rtsp://$stbIp:554/$q"
        }
        val prog = if (serviceId.length >= 4) serviceId.takeLast(4) else "0001"
        return "rtsp://$stbIp:554/?pids=0&prognumber=$prog"
    }

    fun getDisplayName(indexInFiltered: Int, keepGlobalNum: Boolean): String {
        val num = if (keepGlobalNum && realChannelNum > 0) realChannelNum else indexInFiltered
        val typeLabel = if (isRadio) I18n._("رادیو") else I18n._("کانال")
        val hdLabel = if (isHd) I18n._("اچ‌دی") else I18n._("معمولی")
        val lockLabel = if (isLocked) I18n._("قفل") else I18n._("آزاد")
        return "$typeLabel $num: $serviceName - $hdLabel - $lockLabel"
    }
}
