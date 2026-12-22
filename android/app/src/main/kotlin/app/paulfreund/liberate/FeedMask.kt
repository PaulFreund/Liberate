package app.paulfreund.liberate

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Region
import android.hardware.display.DisplayManager
import android.os.Binder
import android.os.Build
import android.util.TypedValue
import android.view.MotionEvent
import android.view.SurfaceControl
import android.view.SurfaceControlViewHost
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager

internal class FeedMask(private val service: AccessibilityService) {
    var current: WindowMask? = null
        private set
    private var host: SurfaceControlViewHost? = null
    private var surface: SurfaceControlViewHost.SurfacePackage? = null
    private var view: CoverView? = null

    fun show(mask: WindowMask?) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE || current == mask) return
        if (mask == null) {
            hide()
            return
        }
        val previous = current
        if (previous?.windowId == mask.windowId && previous.displayId == mask.displayId && previous.box == mask.box) {
            current = mask
            view?.update(mask)
            return
        }
        hide()
        val display = service.getSystemService(DisplayManager::class.java)?.getDisplay(mask.displayId) ?: return
        val context = service.createDisplayContext(display)
        try {
            val cover = CoverView(context)
            val implanted = SurfaceControlViewHost(context, display, Binder())
            host = implanted
            cover.update(mask)
            implanted.setView(cover, mask.box.width, mask.box.height)
            val packageView = implanted.surfacePackage
            if (packageView == null) {
                hide()
                return
            }
            surface = packageView
            val control = packageView.surfaceControl
            service.attachAccessibilityOverlayToWindow(mask.windowId, control)
            SurfaceControl.Transaction().use { transaction ->
                transaction.setLayer(control, 1).setVisibility(control, true).apply()
            }
            view = cover
            current = mask
        } catch (_: RuntimeException) {
            hide()
        }
    }

    fun hide() {
        val packageView = surface
        surface = null
        if (packageView != null) {
            val control = packageView.surfaceControl
            if (control.isValid) SurfaceControl.Transaction().use { it.reparent(control, null).apply() }
            packageView.release()
        }
        host?.release()
        host = null
        view = null
        current = null
    }

    private class CoverView(context: Context) : View(context) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(27, 30, 34) }
        private val caption = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(211, 216, 221)
            textAlign = Paint.Align.CENTER
            textSize = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 14f, resources.displayMetrics)
        }
        private var mask: WindowMask? = null

        init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS }

        // SurfaceControlViewHost passes its window parameters to the root view before
        // attachment. A swipe must not move key focus (including Back) into this overlay.
        override fun setLayoutParams(params: ViewGroup.LayoutParams?) {
            if (params is WindowManager.LayoutParams) {
                params.flags = params.flags or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
            }
            super.setLayoutParams(params)
        }

        override fun onAttachedToWindow() {
            super.onAttachedToWindow()
            updateTouchRegion()
        }

        // Only the feed intercepts input. Leave search, Stories and navigation interactive.
        private fun updateTouchRegion() {
            val visible = mask ?: return
            val region = Region()
            visible.regions.blockedFeed?.let {
                // Android 16 marks a fully covered feed invisible to the next accessibility
                // lookup. Leave one physical edge pixel out of hit testing, not painting.
                region.set(
                    it.left - visible.box.left + 1, it.top - visible.box.top,
                    it.right - visible.box.left, it.bottom - visible.box.top,
                )
            }
            rootSurfaceControl?.setTouchableRegion(region)
        }

        override fun onTouchEvent(event: MotionEvent): Boolean = mask?.regions?.blockedFeed != null

        fun update(next: WindowMask) {
            mask = next
            if (isAttachedToWindow) updateTouchRegion()
            invalidate()
        }

        override fun onDraw(canvas: Canvas) {
            val visible = mask ?: return
            for (box in visible.regions.covered) {
                val left = (box.left - visible.box.left).toFloat()
                val top = (box.top - visible.box.top).toFloat()
                val right = (box.right - visible.box.left).toFloat()
                val bottom = (box.bottom - visible.box.top).toFloat()
                canvas.drawRect(left, top, right, bottom, paint)
                if (box.width > 12 * caption.textSize && box.height > 4 * caption.textSize) {
                    canvas.drawText("Feed ausgeblendet", (left + right) / 2, (top + bottom) / 2, caption)
                }
            }
        }
    }
}
