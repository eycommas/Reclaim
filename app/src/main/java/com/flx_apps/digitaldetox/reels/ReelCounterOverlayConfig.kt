// Ported from Curbox (https://github.com/curbox-app/curbox-android), GPL-3.0-or-later.
// Copyright the Curbox contributors. Modified for Reclaim: stored as JSON in the data store.
package com.flx_apps.digitaldetox.reels

import org.json.JSONObject

/**
 * How the reel counter on screen looks. Colors are RGB without alpha, opacities in percent, the
 * position is the counter's centre as a share of the screen's width and height.
 */
data class ReelCounterOverlayConfig(
    val textSize: Float = 56f,
    val textColor: Int = 0xFFFFFF,
    val textOpacity: Int = 80,
    val bgColor: Int = 0x000000,
    val bgOpacity: Int = 0,
    val checkpointsEnabled: Boolean = false,
    val checkpointInterval: Int = 10,
    val positionX: Float = 0.5f,
    val positionY: Float = 0.15f
) {
    /** With checkpoints, the counter only shows on every [checkpointInterval]th reel. */
    fun shouldShowAtCount(reelCount: Int): Boolean {
        if (!checkpointsEnabled) return true
        val interval = checkpointInterval.coerceIn(2, 100)
        return reelCount > 0 && reelCount % interval == 0
    }

    fun encode(): String = JSONObject().apply {
        put("textSize", textSize.toDouble()); put("textColor", textColor); put("textOpacity", textOpacity)
        put("bgColor", bgColor); put("bgOpacity", bgOpacity)
        put("checkpointsEnabled", checkpointsEnabled); put("checkpointInterval", checkpointInterval)
        put("positionX", positionX.toDouble()); put("positionY", positionY.toDouble())
    }.toString()

    companion object {
        fun decode(s: String): ReelCounterOverlayConfig {
            if (s.isBlank()) return ReelCounterOverlayConfig()
            return runCatching {
                val o = JSONObject(s)
                val d = ReelCounterOverlayConfig()
                ReelCounterOverlayConfig(
                    textSize = o.optDouble("textSize", d.textSize.toDouble()).toFloat(),
                    textColor = o.optInt("textColor", d.textColor),
                    textOpacity = o.optInt("textOpacity", d.textOpacity),
                    bgColor = o.optInt("bgColor", d.bgColor),
                    bgOpacity = o.optInt("bgOpacity", d.bgOpacity),
                    checkpointsEnabled = o.optBoolean("checkpointsEnabled", d.checkpointsEnabled),
                    checkpointInterval = o.optInt("checkpointInterval", d.checkpointInterval),
                    positionX = o.optDouble("positionX", d.positionX.toDouble()).toFloat(),
                    positionY = o.optDouble("positionY", d.positionY.toDouble()).toFloat(),
                )
            }.getOrDefault(ReelCounterOverlayConfig())
        }
    }
}
