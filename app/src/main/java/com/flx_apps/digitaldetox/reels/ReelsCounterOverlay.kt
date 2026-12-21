package com.flx_apps.digitaldetox.reels

import android.accessibilityservice.AccessibilityService
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.TextView
import timber.log.Timber

/**
 * Today's reel count, drawn over the reel screen while one is in front, like Curbox's counter:
 * never in the way of a touch, and looking and sitting as [ReelCounterOverlayConfig] says.
 * Only touched on the main thread.
 */
class ReelsCounterOverlay(private val service: AccessibilityService) {
    private val windowManager = service.getSystemService(WindowManager::class.java)
    private var view: TextView? = null
    private var params: WindowManager.LayoutParams? = null
    private var shownConfig: ReelCounterOverlayConfig? = null

    fun show(count: Int, config: ReelCounterOverlayConfig) {
        val existing = view
        if (existing != null && shownConfig == config) {
            existing.text = count.toString()
            return
        }
        hide()
        val density = service.resources.displayMetrics.density
        val text = TextView(service).apply {
            this.text = count.toString()
            styleCounter(this, config, density)
        }
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
        }
        runCatching { windowManager.addView(text, params) }
            .onSuccess {
                view = text
                this.params = params
                shownConfig = config
                // the position is the counter's centre, known once it is measured
                text.addOnLayoutChangeListener(object : View.OnLayoutChangeListener {
                    override fun onLayoutChange(
                        v: View, l: Int, t: Int, r: Int, b: Int, ol: Int, ot: Int, or: Int, ob: Int
                    ) {
                        place(v, config)
                    }
                })
            }
            .onFailure { Timber.w(it, "Reels: could not show the counter") }
    }

    private fun place(v: View, config: ReelCounterOverlayConfig) {
        val p = params ?: return
        val metrics = service.resources.displayMetrics
        val x = (metrics.widthPixels * config.positionX - v.width / 2f).toInt()
            .coerceIn(0, (metrics.widthPixels - v.width).coerceAtLeast(0))
        val y = (metrics.heightPixels * config.positionY - v.height / 2f).toInt()
            .coerceIn(0, (metrics.heightPixels - v.height).coerceAtLeast(0))
        if (p.x == x && p.y == y) return
        p.x = x
        p.y = y
        runCatching { windowManager.updateViewLayout(v, p) }
    }

    fun hide() {
        val v = view ?: return
        view = null
        params = null
        shownConfig = null
        runCatching { windowManager.removeView(v) }
    }

    companion object {
        /** Curbox's look: size, color and opacity of the number, and a background behind it. */
        fun styleCounter(text: TextView, config: ReelCounterOverlayConfig, density: Float) {
            text.textSize = config.textSize
            text.typeface = Typeface.DEFAULT_BOLD
            val textAlpha = config.textOpacity.coerceIn(0, 100) * 255 / 100
            text.setTextColor(
                Color.argb(
                    textAlpha,
                    (config.textColor shr 16) and 0xFF,
                    (config.textColor shr 8) and 0xFF,
                    config.textColor and 0xFF
                )
            )
            if (config.bgOpacity > 0) {
                val pad = (12 * density).toInt()
                text.setPadding(pad * 2, pad / 2, pad * 2, pad / 2)
                text.background = GradientDrawable().apply {
                    cornerRadius = 16 * density
                    setColor(
                        Color.argb(
                            config.bgOpacity.coerceIn(0, 100) * 255 / 100,
                            (config.bgColor shr 16) and 0xFF,
                            (config.bgColor shr 8) and 0xFF,
                            config.bgColor and 0xFF
                        )
                    )
                }
                text.setShadowLayer(0f, 0f, 0f, Color.TRANSPARENT)
            } else {
                text.setShadowLayer(8f, 0f, 2f, Color.argb(textAlpha * 160 / 255, 0, 0, 0))
            }
        }
    }
}
