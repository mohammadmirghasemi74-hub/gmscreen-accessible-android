package com.gmscreen.accessible.data.model

import com.gmscreen.accessible.util.I18n
data class Satellite(
    val satIndex: Int,
    val satName: String,
    val channelCount: Int = 0
) {
    val satelliteId: Int get() = satIndex
    val satelliteName: String get() = satName

    override fun toString(): String {
        return if (satIndex == -1) {
            satName
        } else {
            I18n.f("{0} ({1} شبکه)", satName, channelCount)
        }
    }
}
