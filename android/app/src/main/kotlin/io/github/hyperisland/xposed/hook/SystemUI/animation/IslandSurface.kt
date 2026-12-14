package io.github.hyperisland.xposed.hook.SystemUI.animation

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import java.util.WeakHashMap
import kotlin.math.max

/**
 * The expanded island background used by Grant's Island app (islandSurface in IslandRoot.kt),
 * applied to coloured cards such as a green call notification:
 *  1. black base;
 *  2. the card's colour glowing up from the bottom corners;
 *  3. a full-width "night sky" fade from the top: solid black across the camera band, then easing
 *     out over a long multi-stop curve, so it blends into the colour with no visible edge;
 *  4. a 1 dp border with the same vertical fade: clear along the top, coloured towards the bottom.
 * The card's own flat colour is taken away so this surface shows through, and its grey/black
 * text is turned white so it reads on the dark top.
 */
internal object IslandSurface {

    private class State(
        val slotBackground: Drawable?,
        val slotForeground: Drawable?,
        var content: View,
        var contentBackground: Drawable?,
        val surface: SurfaceDrawable,
        val border: BorderDrawable,
    )

    private val states = WeakHashMap<View, State>()

    fun isActive(slot: View): Boolean = states.containsKey(slot)

    fun update(slot: View, bandPx: Float, cornerPx: Float) {
        val group = slot as? ViewGroup ?: return
        val first = group.takeIf { it.childCount > 0 }?.getChildAt(0) ?: return restore(slot)
        val state = states[slot]
        val found = findColoured(first, 0)
        if (found == null) {
            // Already applied and the card hasn't repainted its own colour: keep going.
            if (state != null && state.content.isAttachedToWindow &&
                isDescendant(state.content, slot) && state.content.background == null
            ) {
                state.surface.band = bandPx
                state.border.corner = cornerPx
                whiteText(slot, 0)
                return
            }
            restore(slot)
            return
        }
        val (view, color) = found
        if (state == null) {
            if (states.size >= 32) return
            val surface = SurfaceDrawable(color, bandPx, slot.resources.displayMetrics.density)
            val border = BorderDrawable(color, cornerPx, slot.resources.displayMetrics.density)
            states[slot] = State(slot.background, slot.foreground, view, view.background, surface, border)
            slot.background = surface
            slot.foreground = border
        } else {
            if (state.content !== view) {
                if (state.content.background == null) state.content.background = state.contentBackground
                state.content = view
            }
            state.contentBackground = view.background
            state.surface.accent = color
            state.surface.band = bandPx
            state.border.accent = color
            state.border.corner = cornerPx
            if (slot.background !== state.surface) slot.background = state.surface
            if (slot.foreground !== state.border) slot.foreground = state.border
        }
        view.background = null
        whiteText(slot, 0)
    }

    fun restore(slot: View) {
        val state = states.remove(slot) ?: return
        if (state.content.background == null) state.content.background = state.contentBackground
        if (slot.background === state.surface) slot.background = state.slotBackground
        if (slot.foreground === state.border) slot.foreground = state.slotForeground
    }

    private fun isDescendant(view: View, ancestor: View): Boolean {
        var v: View? = view
        while (v != null) {
            if (v === ancestor) return true
            v = v.parent as? View
        }
        return false
    }

    /** First opaque, non-black background colour near the top of [view]'s tree. */
    private fun findColoured(view: View, depth: Int): Pair<View, Int>? {
        if (view.visibility != View.VISIBLE || depth > 4) return null
        val color = when (val bg = view.background) {
            is ColorDrawable -> bg.color
            is GradientDrawable -> bg.color?.defaultColor
            else -> null
        }
        if (color != null && Color.alpha(color) == 0xFF) {
            val r = Color.red(color); val g = Color.green(color); val b = Color.blue(color)
            // Black or near-black cards already match the island.
            return if (maxOf(r, g, b) < 40) null else view to color
        }
        if (view is ViewGroup) {
            for (i in 0 until minOf(view.childCount, 3)) {
                val child = view.getChildAt(i)
                // Only views that start at the top and span the card can stand for its colour.
                if (child.top > 2 || child.width < view.width * 0.9f) continue
                findColoured(child, depth + 1)?.let { return it }
            }
        }
        return null
    }

    private fun whiteText(view: View, depth: Int) {
        if (view is TextView) {
            val c = view.currentTextColor
            val r = Color.red(c); val g = Color.green(c); val b = Color.blue(c)
            if (maxOf(r, g, b) - minOf(r, g, b) <= 40 && c != Color.WHITE) view.setTextColor(Color.WHITE)
        }
        if (view is ViewGroup && depth < 20) {
            for (i in 0 until view.childCount) whiteText(view.getChildAt(i), depth + 1)
        }
    }

    private fun withAlpha(color: Int, alpha: Float): Int =
        (((Color.alpha(color) * alpha).toInt().coerceIn(0, 255)) shl 24) or (color and 0xFFFFFF)

    /** Layers 1–3: black base, bottom-corner colour glow, top "night sky" fade. */
    class SurfaceDrawable(accent: Int, band: Float, private val density: Float) : Drawable() {
        var accent = accent
            set(value) { if (field != value) { field = value; dirty = true; invalidateSelf() } }
        var band = band
            set(value) { if (field != value) { field = value; dirty = true; invalidateSelf() } }

        private val glow1 = Paint(Paint.ANTI_ALIAS_FLAG)
        private val glow2 = Paint(Paint.ANTI_ALIAS_FLAG)
        private val fade = Paint(Paint.ANTI_ALIAS_FLAG)
        private var dirty = true
        private var lastW = -1
        private var lastH = -1

        private fun rebuild(w: Float, h: Float) {
            val r = max(w, h)
            glow1.shader = RadialGradient(
                w * 0.15f, h * 1.05f, r * 0.85f,
                withAlpha(accent, 1f), Color.TRANSPARENT, Shader.TileMode.CLAMP,
            )
            glow2.shader = RadialGradient(
                w * 0.9f, h * 1.05f, r * 0.7f,
                withAlpha(accent, 0.85f), Color.TRANSPARENT, Shader.TileMode.CLAMP,
            )
            // Solid black across the camera band, then a smoothstep-like ease over at least
            // 36 dp or 70 % of what's left.
            val f = max(36f * density, (h - band) * 0.7f)
            fun at(px: Float) = (px / h).coerceIn(0f, 1f)
            val black = Color.BLACK
            fade.shader = LinearGradient(
                0f, 0f, 0f, h,
                intArrayOf(
                    black, black,
                    withAlpha(black, 0.9f), withAlpha(black, 0.68f), withAlpha(black, 0.4f),
                    withAlpha(black, 0.15f), Color.TRANSPARENT, Color.TRANSPARENT,
                ),
                floatArrayOf(
                    0f, at(band),
                    at(band + f * 0.2f), at(band + f * 0.4f), at(band + f * 0.6f),
                    at(band + f * 0.8f), at(band + f), 1f,
                ).also { stops -> for (i in 1 until stops.size) stops[i] = max(stops[i], stops[i - 1]) },
                Shader.TileMode.CLAMP,
            )
        }

        override fun draw(canvas: Canvas) {
            val b = bounds
            val w = b.width().toFloat()
            val h = b.height().toFloat()
            if (w <= 0f || h <= 0f) return
            if (dirty || lastW != b.width() || lastH != b.height()) {
                rebuild(w, h); dirty = false; lastW = b.width(); lastH = b.height()
            }
            canvas.save()
            canvas.translate(b.left.toFloat(), b.top.toFloat())
            canvas.drawColor(Color.BLACK)
            canvas.drawRect(0f, 0f, w, h, glow1)
            canvas.drawRect(0f, 0f, w, h, glow2)
            canvas.drawRect(0f, 0f, w, h, fade)
            canvas.restore()
        }

        override fun setAlpha(alpha: Int) {}
        override fun setColorFilter(colorFilter: ColorFilter?) {}
        @Deprecated("Deprecated in Java")
        override fun getOpacity(): Int = PixelFormat.OPAQUE
    }

    /** Layer 4: 1 dp border, clear along the top, the card colour towards the bottom. */
    class BorderDrawable(accent: Int, corner: Float, private val density: Float) : Drawable() {
        var accent = accent
            set(value) { if (field != value) { field = value; lastH = -1; invalidateSelf() } }
        var corner = corner
            set(value) { if (field != value) { field = value; invalidateSelf() } }

        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
        private val rect = RectF()
        private var lastH = -1

        override fun draw(canvas: Canvas) {
            val b = bounds
            val h = b.height().toFloat()
            if (b.width() <= 0 || h <= 0f) return
            val sw = 1f * density
            paint.strokeWidth = sw
            if (lastH != b.height()) {
                val a = withAlpha(accent, 0.6f)
                // The band here is the top half of the idle pill (about 18 dp).
                val band = (18f * density / h).coerceIn(0f, 1f)
                paint.shader = LinearGradient(
                    0f, b.top.toFloat(), 0f, b.bottom.toFloat(),
                    intArrayOf(Color.TRANSPARENT, Color.TRANSPARENT, withAlpha(a, 0.5f), a),
                    floatArrayOf(0f, band, band + (1f - band) * 0.5f, 1f),
                    Shader.TileMode.CLAMP,
                )
                lastH = b.height()
            }
            rect.set(b.left + sw / 2, b.top + sw / 2, b.right - sw / 2, b.bottom - sw / 2)
            val cr = corner.coerceAtMost(minOf(rect.width(), rect.height()) / 2)
            canvas.drawRoundRect(rect, cr, cr, paint)
        }

        override fun setAlpha(alpha: Int) {}
        override fun setColorFilter(colorFilter: ColorFilter?) {}
        @Deprecated("Deprecated in Java")
        override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
    }

    /**
     * The same top fade on its own, drawn over cards that aren't coloured (glass or blurred
     * backgrounds), so the camera still sits on black there.
     */
    class TopFadeDrawable(band: Float, private val density: Float) : Drawable() {
        var band = band
            set(value) { if (field != value) { field = value; lastH = -1; invalidateSelf() } }
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private var lastH = -1

        override fun draw(canvas: Canvas) {
            val b = bounds
            val h = b.height().toFloat()
            if (b.width() <= 0 || h <= 0f) return
            if (lastH != b.height()) {
                // Only the camera band and a short ease, so content below isn't darkened.
                val f = 22f * density
                fun at(px: Float) = (px / h).coerceIn(0f, 1f)
                val black = Color.BLACK
                paint.shader = LinearGradient(
                    0f, 0f, 0f, h,
                    intArrayOf(
                        black, black, withAlpha(black, 0.9f), withAlpha(black, 0.68f),
                        withAlpha(black, 0.4f), withAlpha(black, 0.15f), Color.TRANSPARENT, Color.TRANSPARENT,
                    ),
                    floatArrayOf(
                        0f, at(band), at(band + f * 0.2f), at(band + f * 0.4f),
                        at(band + f * 0.6f), at(band + f * 0.8f), at(band + f), 1f,
                    ).also { stops -> for (i in 1 until stops.size) stops[i] = max(stops[i], stops[i - 1]) },
                    Shader.TileMode.CLAMP,
                )
                lastH = b.height()
            }
            canvas.save()
            canvas.translate(b.left.toFloat(), b.top.toFloat())
            canvas.drawRect(0f, 0f, b.width().toFloat(), h, paint)
            canvas.restore()
        }

        override fun setAlpha(alpha: Int) {}
        override fun setColorFilter(colorFilter: ColorFilter?) {}
        @Deprecated("Deprecated in Java")
        override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
    }
}
