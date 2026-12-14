package io.github.hyperisland.xposed.hook.SystemUI.animation

import io.github.hyperisland.xposed.diagnostics.profiledHook

import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.view.ViewTreeObserver
import io.github.hyperisland.data.ExpandedCollapsePreferences
import io.github.hyperisland.xposed.ConfigManager
import io.github.hyperisland.xposed.hook.BaseHook
import io.github.hyperisland.xposed.hook.SystemUI.BackGround.Blur.SystemUiReflection.findMethod
import io.github.hyperisland.xposed.utils.HookUtils
import io.github.libxposed.api.XposedModule
import io.github.libxposed.api.XposedModuleInterface.PackageLoadedParam
import java.lang.ref.WeakReference
import java.lang.reflect.Method
import java.util.Collections
import java.util.WeakHashMap

/** Aligns focus expansion with the computed island top, without changing persisted offsets. */
object ExpandedLayoutHook : BaseHook() {
    private const val BASE = "miui.systemui.dynamicisland.window.content.DynamicIslandBaseContentView"
    private const val WINDOW = "miui.systemui.dynamicisland.window.DynamicIslandWindowView"
    private val hooked = Collections.synchronizedSet(
        Collections.newSetFromMap(WeakHashMap<Class<*>, Boolean>()),
    )
    private data class Watch(
        val preDraw: ViewTreeObserver.OnPreDrawListener,
        val attach: View.OnAttachStateChangeListener,
        var observer: WeakReference<ViewTreeObserver>? = null,
    )
    private val watches = WeakHashMap<View, Watch>()
    private val lifted = WeakHashMap<View, Float>()
    private data class Padding(val left: Int, val top: Int, val right: Int, val bottom: Int)
    private val originalPadding = WeakHashMap<View, Padding>()
    private data class FixedHeight(var original: Int, var applied: Int)
    private val fixedHeights = WeakHashMap<View, FixedHeight>()
    private val excludedStates = setOf(
        "AppExpanded", "MiniWindowExpanded", "SubAppExpanded", "SubMiniWindowExpanded",
    )
    private data class Accessors(
        val state: Method?,
        val lastState: Method?,
        val animating: Method?,
        val expanded: Method?,
        val fakeExpanded: Method?,
    )
    private val accessors = WeakHashMap<Class<*>, Accessors>()
    private val mainHandler = Handler(Looper.getMainLooper())
    @Volatile private var enabled = false
    @Volatile private var contentTopGapDp = 0
    @Volatile private var topGapDp = -1
    @Volatile private var cameraWrap = false
    @Volatile private var cameraShade = true

    override fun getTag() = "HyperIsland[ExpandedLayout]"

    override fun onConfigChanged() {
        cameraWrap = ConfigManager.getBoolean(ExpandedCollapsePreferences.CAMERA_WRAP,
            ExpandedCollapsePreferences.DEFAULT_CAMERA_WRAP)
        cameraShade = ConfigManager.getBoolean(ExpandedCollapsePreferences.CAMERA_SHADE,
            ExpandedCollapsePreferences.DEFAULT_CAMERA_SHADE)
        val rawTopGap = ConfigManager.getInt(ExpandedCollapsePreferences.TOP_GAP,
            ExpandedCollapsePreferences.DEFAULT_TOP_GAP.toInt())
        // Camera wrap anchors the card at the island's own top edge unless the user chose a gap.
        topGapDp = if (cameraWrap && rawTopGap < 0) 0 else rawTopGap
        contentTopGapDp = ConfigManager.getInt(ExpandedCollapsePreferences.CONTENT_TOP_GAP,
            ExpandedCollapsePreferences.DEFAULT_CONTENT_TOP_GAP.toInt())
        enabled = cameraWrap || topGapDp >= 0 || contentTopGapDp > 0
        mainHandler.post {
            runCatching {
            if (!cameraWrap || !cameraShade) {
                shades.keys.toList().forEach(::removeShade)
            }
            if (!cameraWrap) {
                wrapShift.keys.toList().forEach { root -> wrapShift.remove(root)?.let { root.translationY = it } }
                hiddenSiblings.keys.toList().forEach { v -> hiddenSiblings.remove(v)?.let { v.alpha = it } }
            }
            if (!enabled) {
                lifted.keys.toList().forEach(::restore)
                originalPadding.keys.toList().forEach(::restorePadding)
            }
            watches.keys.toList().forEach { applyContentGap(it); it.requestLayout(); it.invalidate() }
            }
        }
    }

    override fun onInit(module: XposedModule, param: PackageLoadedParam) {
        if (param.packageName != "com.android.systemui") return
        onConfigChanged()
        install(module, param.defaultClassLoader)
        HookUtils.hookDynamicClassLoaders(module, ClassLoader.getSystemClassLoader()) {
            install(module, it)
        }
    }

    private fun install(module: XposedModule, loader: ClassLoader) {
        val base = runCatching { Class.forName(BASE, false, loader) }.getOrNull() ?: return
        if (hooked.contains(base)) return
        hookModule = module
        // Camera wrap must not depend on the stricter hooks below: register every real and
        // fake content view as soon as it is built, then position it from the pre-draw pass.
        installWatchHooks(module, loader)
        try {
            val expandedY = base.getDeclaredMethod("getExpandedViewY")
            val islandTop = base.getDeclaredMethod("getIslandViewMarginTop")
            if (expandedY.returnType != Int::class.javaPrimitiveType ||
                islandTop.returnType != Int::class.javaPrimitiveType
            ) return
            // Resolve state/animation APIs before changing either positioning or ordering.
            base.getDeclaredMethod("getState")
            base.getDeclaredMethod("getLastState")
            if (findMethod(base, "isAnimating") == null) return
            val updateState = base.declaredMethods.firstOrNull {
                it.name == "updateDarkLightMode" && it.parameterCount == 4
            } ?: return
            if (!hooked.add(base)) return
            module.profiledHook("ExpandedLayoutHook", expandedY).intercept { chain ->
                val original = chain.proceed()
                val owner = chain.thisObject as? View ?: return@intercept original
                // Read the computed margin, not cutoutY, a resource constant or a stored dp
                // offset: island height, rotation and IslandTopOffsetHook already feed it.
                runCatching {
                    if (!supported(owner) || topGapDp < 0) original else {
                        val top = (islandTop.invoke(owner) as Number).toInt()
                        watch(owner)
                        top + (topGapDp * owner.resources.displayMetrics.density + .5f).toInt()
                    }
                }.getOrDefault(original)
            }
            module.profiledHook("ExpandedLayoutHook", updateState).intercept { chain ->
                val owner = chain.thisObject as? View
                runCatching { if (owner != null && supported(owner)) {
                    watch(owner)
                    // Raise before the system submits the first expanded animation frame.
                    if (topGapDp >= 0 && chain.args.firstOrNull()?.javaClass?.simpleName == "Expanded") lift(owner)
                } }
                val result = chain.proceed()
                runCatching { if (owner != null) updateLayer(owner) }
                result
            }
            // updateExpandedSize() writes the measured expanded_view height back into the
            // notification child/fake View. Our top gap lives in expanded_view's padding, so that
            // measured total already contains the gap. Without compensation the child's fixed
            // height grows by the gap on every update: the content stays put while the bottom
            // blank area accumulates exactly once per new message.
            val updateExpandedSize = base.declaredMethods.firstOrNull {
                it.name == "updateExpandedSize" &&
                    it.parameterCount == 3 &&
                    it.parameterTypes.getOrNull(0) == Int::class.javaPrimitiveType &&
                    it.parameterTypes.getOrNull(1) == Int::class.javaPrimitiveType
            }
            if (updateExpandedSize != null) {
                module.profiledHook("ExpandedLayoutHook", updateExpandedSize).intercept { chain ->
                    val owner = chain.thisObject as? View
                    val result = chain.proceed()
                    runCatching {
                        if (owner != null) compensateExpandedHeight(owner, chain.args.getOrNull(2))
                    }
                    result
                }
            }
            // updateExpandedView replaces the notification child before SystemUI measures
            // its height. Apply padding here rather than changing measured-height fields.
            listOf("DynamicIslandContentView", "DynamicIslandContentFakeView").forEach { name ->
                val clazz = runCatching {
                    Class.forName("miui.systemui.dynamicisland.window.content.$name", false, loader)
                }.getOrNull() ?: return@forEach
                clazz.declaredMethods.filter { it.name == "updateExpandedView" }.forEach { method ->
                    module.profiledHook("ExpandedLayoutHook", method).intercept { chain ->
                        val result = chain.proceed()
                        runCatching { (chain.thisObject as? View)?.let { owner ->
                            contentSlot(owner)?.let { naturalOffsets.remove(it) }
                            watch(owner)
                            applyContentGap(owner)
                        } }
                        result
                    }
                }
            }
            log(module) { "installed computed-top alignment for real/fake focus expansion" }
        } catch (e: Throwable) {
            logWarn(module, "installation failed: ${e.message}")
        }
    }

    @Volatile private var hookModule: XposedModule? = null
    private val watchHooked = Collections.synchronizedSet(
        Collections.newSetFromMap(WeakHashMap<Class<*>, Boolean>()),
    )

    private fun installWatchHooks(module: XposedModule, loader: ClassLoader) {
        listOf("DynamicIslandContentView", "DynamicIslandContentFakeView").forEach { name ->
            val clazz = runCatching {
                Class.forName("miui.systemui.dynamicisland.window.content.$name", false, loader)
            }.getOrNull() ?: return@forEach
            if (!watchHooked.add(clazz)) return@forEach
            clazz.declaredConstructors.forEach { ctor ->
                runCatching {
                    module.profiledHook("ExpandedLayoutHook", ctor).intercept { chain ->
                        val result = chain.proceed()
                        (chain.thisObject as? View)?.let { owner ->
                            mainHandler.post { runCatching { watch(owner) } }
                        }
                        result
                    }
                }
            }
            log(module) { "camera-wrap watch installed on $name (${clazz.declaredConstructors.size} ctors)" }
        }
    }

    private fun stateName(owner: View, getter: String): String? = runCatching {
        accessor(owner, getter)?.invoke(owner)?.javaClass?.simpleName
    }.getOrNull()

    private fun accessor(owner: View, getter: String): Method? {
        val clazz = owner.javaClass
        val cached = accessors[clazz]
        if (cached != null) {
            return when (getter) {
                "getState" -> cached.state
                "getLastState" -> cached.lastState
                "isAnimating" -> cached.animating
                "getExpandedView" -> cached.expanded
                "getFakeExpandedView" -> cached.fakeExpanded
                else -> findMethod(clazz, getter)
            }
        }
        if (accessors.size >= 64) return findMethod(clazz, getter)
        val resolved = Accessors(
            state = runCatching { findMethod(clazz, "getState") }.getOrNull(),
            lastState = runCatching { findMethod(clazz, "getLastState") }.getOrNull(),
            animating = runCatching { findMethod(clazz, "isAnimating") }.getOrNull(),
            expanded = runCatching { findMethod(clazz, "getExpandedView") }.getOrNull(),
            fakeExpanded = runCatching { findMethod(clazz, "getFakeExpandedView") }.getOrNull(),
        )
        accessors[clazz] = resolved
        return when (getter) {
            "getState" -> resolved.state
            "getLastState" -> resolved.lastState
            "isAnimating" -> resolved.animating
            "getExpandedView" -> resolved.expanded
            "getFakeExpandedView" -> resolved.fakeExpanded
            else -> findMethod(clazz, getter)
        }
    }

    private fun supported(owner: View): Boolean {
        if (!enabled || owner.resources.configuration.smallestScreenWidthDp >= 600) return false
        // App and miniwindow coordinates belong to the system's window-animation pipeline.
        return isSupportedState(stateName(owner, "getState"))
    }

    private fun isSupportedState(state: String?): Boolean = state !in excludedStates

    private fun watch(owner: View) {
        if (watches.containsKey(owner)) return
        // A bounded weak registry; listeners never capture their owning View.
        if (watches.size >= 64) return
        val ref = WeakReference(owner)
        val preDraw = ViewTreeObserver.OnPreDrawListener {
            runCatching { ref.get()?.let(::updateLayer) }
            true
        }
        val attach = object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) {
                runCatching { register(v) }
            }
            override fun onViewDetachedFromWindow(v: View) {
                runCatching {
                restoreOwner(v)
                unwrapCamera(v)
                contentSlot(v)?.let(::restorePadding)
                val watch = watches.remove(v) ?: return@runCatching
                watch.observer?.get()?.takeIf { it.isAlive }?.removeOnPreDrawListener(watch.preDraw)
                v.removeOnAttachStateChangeListener(this)
                }
            }
        }
        watches[owner] = Watch(preDraw, attach)
        owner.addOnAttachStateChangeListener(attach)
        if (owner.isAttachedToWindow) register(owner)
    }

    private fun register(owner: View) {
        val watch = watches[owner] ?: return
        val observer = owner.viewTreeObserver
        if (!observer.isAlive || watch.observer?.get() === observer) return
        watch.observer?.get()?.takeIf { it.isAlive }?.removeOnPreDrawListener(watch.preDraw)
        observer.addOnPreDrawListener(watch.preDraw)
        watch.observer = WeakReference(observer)
    }

    private fun updateLayer(owner: View) {
        val state = stateName(owner, "getState")
        if (!enabled || owner.resources.configuration.smallestScreenWidthDp >= 600 ||
            !isSupportedState(state)
        ) {
            applyContentGap(owner)
            restoreOwner(owner)
            return
        }
        applyContentGap(owner, supportedOverride = true)
        val expanding = state == "Expanded"
        val animating = runCatching {
            accessor(owner, "isAnimating")?.invoke(owner) == true
        }.getOrDefault(false)
        val leaving = stateName(owner, "getLastState") == "Expanded" && animating
        if (topGapDp >= 0 && (expanding || leaving)) lift(owner) else restoreOwner(owner)
        if (cameraWrap && !expanding && !animating) recordPillTop(owner, state)
        if (cameraWrap && expanding) {
            // Fade the other pills only while the real card is open and settled; the fake layer
            // carries every transition and must stay visible.
            wrapCamera(owner, hideOthers = !animating &&
                owner.javaClass.simpleName == "DynamicIslandContentView")
        } else {
            // Collapsing: glide the shift back while SystemUI shrinks the card to the pill,
            // instead of keeping it and sending the card past the top of the screen.
            unwrapCamera(owner, animate = leaving)
        }
    }

    // ── Camera wrap: measured on screen, independent of how SystemUI computed the Y ──

    private val wrapShift = WeakHashMap<View, Float>()
    private val hiddenSiblings = WeakHashMap<View, Float>()

    private fun cutoutTopRect(view: View): android.graphics.Rect? = runCatching {
        val cutout = view.rootWindowInsets?.displayCutout ?: view.display?.cutout
        cutout?.boundingRectTop?.takeUnless { it.isEmpty }
    }.getOrNull()

    /**
     * Moves the expanded card so its top edge sits just above the front camera, as on iOS,
     * whatever SystemUI decided (with two islands it parks the card below the other pill).
     * The other islands in the window are faded out while the card is open.
     */
    private fun wrapCamera(owner: View, hideOthers: Boolean) {
        val slot = contentSlot(owner) ?: return
        if (!slot.isShown || slot.height <= 0) return
        val cutout = cutoutTopRect(owner) ?: return
        val density = owner.resources.displayMetrics.density
        val desiredTop = cardTopOnScreen(owner, cutout, density)
        val roots = layerRoots(owner)
        val root = roots.firstOrNull() ?: return
        val loc = IntArray(2)
        slot.getLocationOnScreen(loc)
        val delta = loc[1] - desiredTop
        if (kotlin.math.abs(delta) >= 1f) {
            root.animate().cancel()
            if (!wrapShift.containsKey(root)) {
                if (wrapShift.size >= 32) return
                wrapShift[root] = root.translationY
            }
            root.translationY -= delta
            hookModule?.let { m ->
                log(m) { "camera-wrap shift ${owner.javaClass.simpleName} slotTop=${loc[1]} target=$desiredTop" }
            }
        }
        if (cameraShade) applyShade(slot, cutout, desiredTop, density) else removeShade(slot)
        // With two islands the other pill can live in the same content view (small_island_view)
        // above the card; the shift would push it under the status bar, so fade it too.
        val small = runCatching {
            findMethod(owner.javaClass, "getSmallIslandView")?.invoke(owner) as? View
        }.getOrNull()
        if (small != null && small !== slot) {
            if (hideOthers && small.isShown) {
                if (!hiddenSiblings.containsKey(small) && hiddenSiblings.size < 32) {
                    hiddenSiblings[small] = small.alpha
                }
                if (hiddenSiblings.containsKey(small) && small.alpha != 0f) small.alpha = 0f
            } else if (!hideOthers) {
                restoreView(small)
            }
        }
        val parent = root.parent as? ViewGroup ?: return
        if (!hideOthers) {
            restoreSiblings(parent)
            return
        }
        for (i in 0 until parent.childCount) {
            val sibling = parent.getChildAt(i)
            if (sibling === root || wrapShift.containsKey(sibling) || containsFake(sibling)) continue
            if (!sibling.isShown && !hiddenSiblings.containsKey(sibling)) continue
            if (!hiddenSiblings.containsKey(sibling)) {
                if (hiddenSiblings.size >= 32) continue
                hiddenSiblings[sibling] = sibling.alpha
            }
            if (sibling.alpha != 0f) sibling.alpha = 0f
        }
    }

    /** Last on-screen top of a collapsed (small/big) pill: the card's top edge matches it. */
    @Volatile private var observedPillTop = -1

    private fun recordPillTop(owner: View, state: String?) {
        if (state == null || state.contains("Expand") || owner.javaClass.simpleName.contains("Fake")) return
        val density = owner.resources.displayMetrics.density
        for (getter in arrayOf("getSmallIslandView", "getBigIslandView")) {
            val pill = runCatching { findMethod(owner.javaClass, getter)?.invoke(owner) as? View }
                .getOrNull() ?: continue
            if (!pill.isShown || pill.height <= 0 || pill.alpha < 0.5f) continue
            val loc = IntArray(2)
            pill.getLocationOnScreen(loc)
            if (loc[1] in 0 until (density * 48).toInt()) {
                observedPillTop = loc[1]
                return
            }
        }
    }

    /**
     * Where the expanded card's top edge goes: the same gap above the camera as the small island.
     * Prefers the pill position seen on screen, then SystemUI's island margin, then the cutout.
     */
    private fun cardTopOnScreen(owner: View, cutout: android.graphics.Rect, density: Float): Float {
        // The cutout's bounding rect usually starts at the screen edge (top = 0), so bound the
        // candidates by the camera's bottom, not its top.
        val limit = cutout.bottom
        observedPillTop.takeIf { it in 1 until limit }?.let { return it.toFloat() }
        val margin = runCatching {
            (findMethod(owner.javaClass, "getIslandViewMarginTop")?.invoke(owner) as? Number)?.toInt()
        }.getOrNull()
        if (margin != null) {
            val rootLoc = IntArray(2)
            runCatching { owner.rootView.getLocationOnScreen(rootLoc) }
            val top = margin + rootLoc[1]
            if (top in 1 until limit) return top.toFloat()
        }
        return FALLBACK_CARD_TOP_DP * density
    }

    private const val FALLBACK_CARD_TOP_DP = 10f

    // ── Black gradient over the camera area ──

    private class Shade(val original: android.graphics.drawable.Drawable?, val drawable: CameraCoverDrawable)
    private val shades = WeakHashMap<View, Shade>()

    /**
     * Black oval centred on the front camera: solid over the lens, then fading gradually into
     * the card's colour on every side, so it never runs edge to edge across the card.
     */
    private fun applyShade(slot: View, cutout: android.graphics.Rect, cardTop: Float, density: Float) {
        val loc = IntArray(2).also { slot.getLocationOnScreen(it) }
        val lensRadius = (cutout.width() / 2f).coerceIn(6f * density, 20f * density)
        val cx = cutout.exactCenterX() - loc[0]
        val cy = (cutout.bottom - lensRadius) - cardTop
        val solid = lensRadius + SHADE_SOLID_MARGIN_DP * density
        val rx = solid + SHADE_FADE_X_DP * density
        val ry = maxOf(solid + SHADE_FADE_Y_DP * density, cy + solid)
        val existing = shades[slot]
        if (existing != null) {
            existing.drawable.set(cx, cy, solid, rx, ry)
            if (slot.foreground !== existing.drawable) slot.foreground = existing.drawable
            return
        }
        if (shades.size >= 32) return
        val cover = CameraCoverDrawable().apply { set(cx, cy, solid, rx, ry) }
        shades[slot] = Shade(slot.foreground, cover)
        slot.foreground = cover
    }

    private const val SHADE_SOLID_MARGIN_DP = 8f
    private const val SHADE_FADE_X_DP = 56f
    private const val SHADE_FADE_Y_DP = 22f

    internal class CameraCoverDrawable : android.graphics.drawable.Drawable() {
        private val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
        private val matrix = android.graphics.Matrix()
        private var cx = 0f
        private var cy = 0f
        private var solid = 0f
        private var rx = 1f
        private var ry = 1f

        fun set(cx: Float, cy: Float, solid: Float, rx: Float, ry: Float) {
            if (cx == this.cx && cy == this.cy && solid == this.solid && rx == this.rx && ry == this.ry) return
            this.cx = cx; this.cy = cy; this.solid = solid; this.rx = rx; this.ry = ry
            // Unit circle gradient, stretched into an ellipse. The solid core is kept round by
            // using the smaller axis for the solid stop.
            val f = (solid / minOf(rx, ry)).coerceIn(0f, .95f)
            val rest = 1f - f
            val shader = android.graphics.RadialGradient(
                0f, 0f, 1f,
                intArrayOf(
                    0xFF000000.toInt(), 0xFF000000.toInt(), 0xD9000000.toInt(), 0x99000000.toInt(),
                    0x55000000, 0x22000000, 0x08000000, 0x00000000,
                ),
                floatArrayOf(0f, f, f + rest * .15f, f + rest * .32f, f + rest * .5f, f + rest * .68f, f + rest * .85f, 1f),
                android.graphics.Shader.TileMode.CLAMP,
            )
            matrix.reset()
            matrix.setScale(rx, ry)
            matrix.postTranslate(cx, cy)
            shader.setLocalMatrix(matrix)
            paint.shader = shader
            invalidateSelf()
        }

        override fun draw(canvas: android.graphics.Canvas) {
            canvas.drawOval(cx - rx, cy - ry, cx + rx, cy + ry, paint)
        }

        override fun setAlpha(alpha: Int) { paint.alpha = alpha; invalidateSelf() }
        override fun setColorFilter(filter: android.graphics.ColorFilter?) { paint.colorFilter = filter; invalidateSelf() }
        @Deprecated("Deprecated in Java")
        override fun getOpacity(): Int = android.graphics.PixelFormat.TRANSLUCENT
    }

    /** The expanded card's corner radius, read from the nearest outline above [slot]. */
    private fun cardCornerRadius(slot: View, density: Float): Float {
        val outline = android.graphics.Outline()
        var view: View? = slot
        var depth = 0
        while (view != null && depth++ < 6) {
            val current: View = view
            val r = runCatching {
                outline.setEmpty()
                current.outlineProvider?.getOutline(current, outline)
                outline.radius
            }.getOrDefault(0f)
            if (r > 0f) return r
            view = current.parent as? View
        }
        return SHADE_FALLBACK_RADIUS_DP * density
    }

    private const val SHADE_FALLBACK_RADIUS_DP = 30f

    private fun removeShade(slot: View) {
        val shade = shades.remove(slot) ?: return
        if (slot.foreground === shade.drawable) slot.foreground = shade.original
    }

    private fun restoreView(view: View) {
        val original = hiddenSiblings.remove(view) ?: return
        if (view.alpha == 0f) view.alpha = original
    }

    private fun unwrapCamera(owner: View, animate: Boolean = false) {
        if (shades.isNotEmpty()) contentSlot(owner)?.let(::removeShade)
        if (wrapShift.isEmpty() && hiddenSiblings.isEmpty()) return
        runCatching {
            (findMethod(owner.javaClass, "getSmallIslandView")?.invoke(owner) as? View)?.let(::restoreView)
        }
        val root = layerRoots(owner).firstOrNull() ?: return
        wrapShift.remove(root)?.let { original ->
            if (animate) {
                root.animate().translationY(original).setDuration(COLLAPSE_SETTLE_MS)
                    .setInterpolator(android.view.animation.DecelerateInterpolator(1.6f)).start()
            } else {
                root.animate().cancel()
                root.translationY = original
            }
        }
        (root.parent as? ViewGroup)?.let(::restoreSiblings)
    }

    private fun restoreSiblings(parent: ViewGroup) {
        hiddenSiblings.keys.toList().forEach { sibling ->
            if (sibling.parent === parent) {
                val original = hiddenSiblings.remove(sibling) ?: return@forEach
                // Leave it alone if SystemUI changed the alpha meanwhile.
                if (sibling.alpha == 0f) sibling.alpha = original
            }
        }
    }

    private fun containsFake(view: View, depth: Int = 0): Boolean {
        if (view.javaClass.simpleName.contains("Fake")) return true
        if (depth >= 3 || view !is ViewGroup) return false
        for (i in 0 until view.childCount) if (containsFake(view.getChildAt(i), depth + 1)) return true
        return false
    }

    private const val CAMERA_TOP_PAD_DP = 7f
    private const val COLLAPSE_SETTLE_MS = 320L

    private fun contentSlot(owner: View): View? = runCatching {
        val getter = if (owner.javaClass.simpleName == "DynamicIslandContentFakeView") {
            "getFakeExpandedView"
        } else "getExpandedView"
        val slot = accessor(owner, getter)?.invoke(owner) as? View
        slot
    }.getOrNull()

    private fun applyContentGap(owner: View, supportedOverride: Boolean? = null) {
        val slot = contentSlot(owner) ?: return
        val extra = if (supportedOverride != true && !supported(owner)) 0 else contentGapPx(owner, slot)
        if (extra <= 0) {
            restorePadding(slot)
            if (supportedOverride == true || supported(owner)) {
                liftFixedHeightContent(slot, (slot.layoutParams?.height ?: 0) > 0 || isMediaCard(owner))
            }
            return
        }
        val saved = originalPadding[slot] ?: run {
            if (originalPadding.size >= 64) return
            Padding(slot.paddingLeft, slot.paddingTop, slot.paddingRight, slot.paddingBottom)
                .also { originalPadding[slot] = it }
        }
        val top = saved.top + extra
        // Fixed-height hosts do not grow when padding changes (common for media cards).
        // Expand only their outer slot; keep notification child dimensions untouched.
        val params = slot.layoutParams
        if (params != null && params.height > 0) {
            val height = fixedHeights[slot] ?: FixedHeight(params.height, params.height)
                .also { fixedHeights[slot] = it }
            if (params.height != height.applied) height.original = params.height
            val desired = height.original + extra
            if (params.height != desired) {
                params.height = desired
                slot.layoutParams = params
            }
            height.applied = desired
        } else {
            fixedHeights.remove(slot)
        }
        if (slot.paddingTop != top) {
            slot.setPadding(saved.left, top, saved.right, saved.bottom)
        }
        fillGapWithContentColor(slot)
        liftFixedHeightContent(slot, (params != null && params.height > 0) || isMediaCard(owner))
    }

    /** Extra top padding for the expanded content: cutout clearance (camera wrap) + user gap. */
    private fun contentGapPx(owner: View, slot: View): Int {
        val density = slot.resources.displayMetrics.density
        val userGap = (contentTopGapDp * density + .5f).toInt()
        if (!cameraWrap) return userGap
        // Cards already have their own top inset (the media card a large one); only add what's
        // missing to clear the camera, so content isn't pushed down twice and the bottom row of
        // fixed-height cards (media controls) isn't clipped.
        val natural = naturalContentOffset(slot) ?: 0
        // Notification cards sit a little higher so more of the message fits.
        val lift = if (isMediaCard(owner)) 0 else (NOTIFICATION_LIFT_DP * density + .5f).toInt()
        return (cameraClearancePx(owner, density) - natural - lift).coerceAtLeast(0) + userGap
    }

    private const val NOTIFICATION_LIFT_DP = 6f

    private val naturalOffsets = WeakHashMap<View, Int>()

    /** Top of the first visible content inside [slot], without the padding this hook added. */
    private fun naturalContentOffset(slot: View): Int? {
        naturalOffsets[slot]?.let { return it }
        if (!slot.isShown || slot.height <= 0 || slot !is ViewGroup) return null
        val slotLoc = IntArray(2).also { slot.getLocationOnScreen(it) }
        var best = Int.MAX_VALUE
        var visited = 0
        val loc = IntArray(2)
        fun visit(v: View, depth: Int) {
            if (visited++ > 200 || v.visibility != View.VISIBLE || v.alpha <= 0.01f) return
            if (v is ViewGroup && v.childCount > 0 && depth < 10) {
                for (i in 0 until v.childCount) visit(v.getChildAt(i), depth + 1)
                return
            }
            if (v.width <= 0 || v.height <= 0) return
            v.getLocationOnScreen(loc)
            best = minOf(best, loc[1] - slotLoc[1])
        }
        for (i in 0 until slot.childCount) visit(slot.getChildAt(i), 1)
        if (best == Int.MAX_VALUE) return null
        val applied = slot.paddingTop - (originalPadding[slot]?.top ?: slot.paddingTop)
        val natural = (best - applied).coerceAtLeast(0)
        if (naturalOffsets.size >= 64) naturalOffsets.clear()
        naturalOffsets[slot] = natural
        return natural
    }

    /**
     * Distance from the expanded card's top edge to just below the front camera. The card's top is
     * the island top (getIslandViewMarginTop, in window coordinates; the island window starts at the
     * top of the screen), so the clearance is the cutout's bottom minus that top, plus a small margin
     * so text never touches the lens ring. Falls back to the stock small-island height.
     */
    private fun cameraClearancePx(owner: View, density: Float): Int {
        val margin = (CAMERA_MARGIN_DP * density + .5f).toInt()
        val cutout = cutoutTopRect(owner)
        val clearance = if (cutout != null) {
            cutout.bottom - cardTopOnScreen(owner, cutout, density).toInt()
        } else {
            (FALLBACK_CAMERA_HEIGHT_DP * density + .5f).toInt()
        }
        return (clearance + margin).coerceIn(0, (MAX_CAMERA_CLEARANCE_DP * density).toInt())
    }

    private const val CAMERA_MARGIN_DP = 6f
    private const val FALLBACK_CAMERA_HEIGHT_DP = 28f
    private const val MAX_CAMERA_CLEARANCE_DP = 64f

    private val liftedChildren = WeakHashMap<View, Float>()

    /**
     * Fixed-height cards (the media card) keep their bottom row at the card's bottom edge; lift
     * their content a little so the playback controls sit higher.
     */
    private fun liftFixedHeightContent(slot: View, fixedHeight: Boolean) {
        val child = (slot as? ViewGroup)?.takeIf { it.childCount > 0 }?.getChildAt(0) ?: return
        if (!fixedHeight || !cameraWrap) {
            liftedChildren.remove(child)?.let { child.translationY = it }
            return
        }
        if (!liftedChildren.containsKey(child)) {
            if (liftedChildren.size >= 32) return
            liftedChildren[child] = child.translationY
        }
        val lift = MEDIA_CONTROLS_LIFT_DP * slot.resources.displayMetrics.density
        val target = liftedChildren.getValue(child) - lift
        if (child.translationY != target) child.translationY = target
    }

    private const val MEDIA_CONTROLS_LIFT_DP = 18f

    private fun isMediaCard(owner: View): Boolean = runCatching {
        io.github.hyperisland.xposed.hook.SystemUI.BackGround.MediaCardBackgroundPolicy.isMediaCard(owner)
    }.getOrDefault(false)

    private fun restorePadding(slot: View) {
        (slot as? ViewGroup)?.takeIf { it.childCount > 0 }?.getChildAt(0)?.let { child ->
            liftedChildren.remove(child)?.let { child.translationY = it }
        }
        naturalOffsets.remove(slot)
        fixedHeights.remove(slot)?.let { saved ->
            slot.layoutParams?.let { params ->
                if (params.height == saved.applied) {
                    params.height = saved.original
                    slot.layoutParams = params
                }
            }
        }
        originalPadding.remove(slot)?.let {
            slot.setPadding(it.left, it.top, it.right, it.bottom)
        }
        filledBackgrounds.remove(slot)?.let { original ->
            if (slot.background is FilledGap) slot.background = original.drawable
        }
    }

    private class SavedBackground(val drawable: android.graphics.drawable.Drawable?)
    private class FilledGap(color: Int) : android.graphics.drawable.ColorDrawable(color)
    private val filledBackgrounds = WeakHashMap<View, SavedBackground>()

    /**
     * Coloured cards (a green call notification, for example) paint their own background, so the
     * gap added above them for the camera showed as a hard black band. Fill the gap with the
     * card's colour; the camera cover's gradient then fades softly into it.
     */
    private fun fillGapWithContentColor(slot: View) {
        val color = (slot as? ViewGroup)?.takeIf { it.childCount > 0 }
            ?.let { contentBackgroundColor(it.getChildAt(0), 0) }
        val current = slot.background
        if (color == null) {
            if (current is FilledGap) {
                slot.background = filledBackgrounds.remove(slot)?.drawable
            }
            return
        }
        if (current is FilledGap && current.color == color) return
        if (current !is FilledGap) {
            if (filledBackgrounds.size >= 32 && slot !in filledBackgrounds) return
            filledBackgrounds[slot] = SavedBackground(current)
        }
        slot.background = FilledGap(color)
    }

    /** First opaque, non-black background colour near the top of [view]'s tree. */
    private fun contentBackgroundColor(view: View, depth: Int): Int? {
        if (view.visibility != View.VISIBLE || depth > 4) return null
        val bg = view.background
        val color = when (bg) {
            is android.graphics.drawable.ColorDrawable -> bg.color
            is android.graphics.drawable.GradientDrawable -> bg.color?.defaultColor
            else -> null
        }
        if (color != null && android.graphics.Color.alpha(color) == 0xFF) {
            val r = android.graphics.Color.red(color)
            val g = android.graphics.Color.green(color)
            val b = android.graphics.Color.blue(color)
            // Black/near-black cards already match the island; leave them alone.
            return if (maxOf(r, g, b) < 40) null else color
        }
        if (view is ViewGroup) {
            for (i in 0 until minOf(view.childCount, 3)) {
                val child = view.getChildAt(i)
                // Only views that start at the top and span the card can stand for its colour.
                if (child.top > 2 || child.width < view.width * 0.9f) continue
                contentBackgroundColor(child, depth + 1)?.let { return it }
            }
        }
        return null
    }

    /**
     * updateExpandedSize() writes expanded_view's measured height back into the notification
     * child and fake View. That measured height already includes the gap padding applied to the
     * slot, so without compensation the child's fixed height grows by the gap on every content
     * update. Strip the gap from the child/fake View heights so the slot stays
     * wrap_content = child + padding and the bottom blank area stops accumulating.
     */
    private fun compensateExpandedHeight(owner: View, data: Any?) {
        if (!enabled || !supported(owner)) return
        val slot = contentSlot(owner) ?: return
        val saved = originalPadding[slot] ?: return
        val extra = slot.paddingTop - saved.top
        if (extra <= 0) return
        val dataClass = data?.javaClass ?: return
        sequenceOf("getView", "getFakeView").forEach { getterName ->
            val child = findMethod(dataClass, getterName)
                ?.let { runCatching { it.invoke(data) as? View }.getOrNull() }
                ?: return@forEach
            val params = child.layoutParams ?: return@forEach
            if (params.height > 0) {
                val corrected = params.height - extra
                if (corrected > 0 && params.height != corrected) {
                    params.height = corrected
                    child.layoutParams = params
                }
            }
        }
    }

    private fun layerRoots(owner: View): List<View> {
        // Lift the sibling root at the window level, including its outer background, not
        // merely expanded_view inside a lower-Z island. Treat fake root independently.
        val roots = mutableListOf<View>()
        var current = owner
        repeat(8) {
            val parent = current.parent as? View ?: return roots
            if (parent.javaClass.name == WINDOW) {
                roots.add(current)
                return roots
            }
            current = parent
        }
        return roots
    }

    private fun lift(owner: View) {
        layerRoots(owner).forEach { root ->
            val parent = root.parent as? ViewGroup ?: return@forEach
            if (!lifted.containsKey(root)) {
                if (lifted.size >= 64) return@forEach
                lifted[root] = root.translationZ
            }
            var otherZ = 0f
            for (i in 0 until parent.childCount) {
                val sibling = parent.getChildAt(i)
                if (sibling !== root && !lifted.containsKey(sibling)) otherZ = maxOf(otherZ, sibling.z)
            }
            // translationZ changes ordering without adding elevation/shadows.
            root.translationZ = maxOf(lifted.getValue(root),
                otherZ + owner.resources.displayMetrics.density - root.elevation)
        }
    }

    private fun restoreOwner(owner: View) = layerRoots(owner).forEach(::restore)
    private fun restore(root: View) {
        lifted.remove(root)?.let { root.translationZ = it }
    }
}
