package com.flx_apps.digitaldetox.reels

import android.accessibilityservice.AccessibilityService
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.view.Gravity
import android.view.WindowManager
import android.widget.TextView
import timber.log.Timber

/**
 * Today's reel count, drawn over the reel screen while one is in front, like Curbox's counter:
 * large, half see-through, never in the way of a touch. Only touched on the main thread.
 */
class ReelsCounterOverlay(private val service: AccessibilityService) {
    private val windowManager = service.getSystemService(WindowManager::class.java)
    private var view: TextView? = null

    fun show(count: Int) {
        val existing = view
        if (existing != null) {
            existing.text = count.toString()
            return
        }
        val text = TextView(service).apply {
            this.text = count.toString()
            textSize = 56f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            alpha = 0.75f
            setShadowLayer(8f, 0f, 2f, Color.argb(160, 0, 0, 0))
        }
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = (service.resources.displayMetrics.heightPixels * 0.12f).toInt()
        }
        runCatching { windowManager.addView(text, params) }
            .onSuccess { view = text }
            .onFailure { Timber.w(it, "Reels: could not show the counter") }
    }

    fun hide() {
        val v = view ?: return
        view = null
        runCatching { windowManager.removeView(v) }
    }
}
