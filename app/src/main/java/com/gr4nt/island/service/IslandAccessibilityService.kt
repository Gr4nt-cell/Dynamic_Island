package com.gr4nt.island.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.app.ActivityOptions
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.media.session.MediaController
import android.os.Build
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.FrameLayout
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.gr4nt.island.core.Config
import com.gr4nt.island.core.Island
import com.gr4nt.island.core.NoteEvent
import com.gr4nt.island.core.IslandLayout
import com.gr4nt.island.core.AssistantInfo
import com.gr4nt.island.core.AssistantKind
import com.gr4nt.island.core.Kind
import com.gr4nt.island.core.Prefs
import com.gr4nt.island.core.Snapshot
import com.gr4nt.island.core.Spec
import com.gr4nt.island.core.computeLayout
import com.gr4nt.island.events.SystemEvents
import com.gr4nt.island.events.ConnectivityEvents
import com.gr4nt.island.root.PowerActions
import com.gr4nt.island.root.PopupBlocker
import com.gr4nt.island.root.RootShell
import com.gr4nt.island.ui.IslandActions
import com.gr4nt.island.ui.IslandRoot
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.roundToInt

class IslandAccessibilityService : AccessibilityService() {

    private val scope: CoroutineScope = MainScope()
    private lateinit var wm: WindowManager
    private var host: TouchHost? = null
    private var params: WindowManager.LayoutParams? = null
    private val owner = OverlayOwner()

    private lateinit var system: SystemEvents
    private lateinit var connectivity: ConnectivityEvents

    private val landscape = MutableStateFlow(false)
    private val geometry = MutableStateFlow(Geometry())
    private var shownLayout: IslandLayout? = null
    private var popupsBlocked = false

    // ---------------- lifecycle ----------------

    override fun onServiceConnected() {
        super.onServiceConnected()
        Prefs.init(this)
        wm = getSystemService(WindowManager::class.java)
        setEventWatch()

        system = SystemEvents(this).also { it.start() }
        connectivity = ConnectivityEvents(this).also { it.start() }

        landscape.value = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        geometry.value = measure()
        addOverlay()

        // Re-check root silently if it worked before (needed for the popup blocker).
        scope.launch(Dispatchers.IO) {
            if (Prefs.raw.getBoolean("root_ok", false)) RootShell.check()
        }

        // Window size follows the target layout; shrinking waits until the animation settles.
        scope.launch {
            combine(Island.state, Prefs.config, landscape, geometry) { s, cfg, land, geo -> Frame(s, cfg, land, geo) }
                .collect { applyFrame(it) }
        }
        // Popup blocker follows the setting while the island runs.
        scope.launch {
            Prefs.config.map { it.blockSystemPopups && it.enabled }.distinctUntilChanged().collect { block ->
                val ok = withContext(Dispatchers.IO) { PopupBlocker.apply(this@IslandAccessibilityService, block) }
                popupsBlocked = block && ok
            }
        }
        // Size/offset sliders move the island live.
        scope.launch {
            Prefs.config.map { listOf(it.widthDp, it.heightDp, it.offsetXDp, it.offsetYDp) }.distinctUntilChanged()
                .collect { geometry.value = measure() }
        }
        instance = this
        scope.launch {
            Prefs.config.map { Triple(it.hideSuperIslandMedia, it.music, it.enabled) }.distinctUntilChanged()
                .collect { com.gr4nt.island.bridge.SuperIslandBridge.notify(this@IslandAccessibilityService) }
        }
    }

    override fun onUnbind(intent: Intent?): Boolean {
        teardown()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        teardown()
        super.onDestroy()
    }

    private var tornDown = false
    private fun teardown() {
        if (tornDown) return
        tornDown = true
        instance = null
        // Give HyperOS its music island back while Island isn't running.
        com.gr4nt.island.bridge.SuperIslandBridge.notify(applicationContext)
        if (popupsBlocked) {
            // Give the system its popups back when the island stops.
            Thread { PopupBlocker.apply(applicationContext, false) }.start()
        }
        if (::system.isInitialized) system.stop()
        if (::connectivity.isInitialized) connectivity.stop()
        assistantPoll?.let { scopeJobCancel(it) }
        owner.destroy()
        host?.let { runCatching { wm.removeView(it) } }
        host = null
        scope.cancel()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        landscape.value = newConfig.orientation == Configuration.ORIENTATION_LANDSCAPE
        geometry.value = measure()
        if (landscape.value) Island.hiddenReset()
    }

    override fun onInterrupt() {}

    // ---------------- overlay window ----------------

    private data class Geometry(val centerXPx: Int = 0, val topPx: Int = 0, val screenWidthDp: Float = 400f, val density: Float = 3f)
    private data class Frame(val s: Snapshot, val cfg: Config, val landscape: Boolean, val geo: Geometry)

    /** Centre the island on the front camera hole when there is one. */
    private fun measure(): Geometry {
        val metrics = wm.currentWindowMetrics
        val bounds = metrics.bounds
        val density = resources.displayMetrics.density
        val cutout = metrics.windowInsets.displayCutout?.boundingRectTop?.takeIf { !it.isEmpty }
        val cfg = Prefs.config.value
        val h = cfg.heightDp * density
        val centerX = (cutout?.exactCenterX() ?: (bounds.width() / 2f)) + cfg.offsetXDp * density
        val centerY = cutout?.exactCenterY() ?: (6 * density + h / 2)
        val top = centerY - h / 2 + cfg.offsetYDp * density
        return Geometry(centerX.roundToInt(), top.roundToInt(), bounds.width() / density, density)
    }

    private fun addOverlay() {
        val view = TouchHost(this) { if (Island.state.value.isExpanded()) Island.collapse() }
        val compose = ComposeView(this).apply {
            setContent {
                IslandRoot(
                    screenOn = system.screenOn,
                    maxWidthDp = { geometry.value.screenWidthDp - 16f },
                    onSettled = ::onSettled,
                    actions = actions,
                )
            }
        }
        view.addView(compose, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        owner.attach(view)

        val lp = WindowManager.LayoutParams(
            1, 1,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            // No preferredRefreshRate / preferredDisplayModeId: the system picks the rate,
            // so the screen can drop to its idle refresh rate when the island isn't moving.
            title = "Island"
        }
        params = lp
        host = view
        wm.addView(view, lp)
    }

    private fun applyFrame(f: Frame) {
        val hidden = !f.cfg.enabled || (f.landscape && f.cfg.hideInLandscape)
        val view = host ?: return
        if (hidden) {
            view.visibility = View.GONE
            return
        }
        view.visibility = View.VISIBLE
        val target = computeLayout(f.s, f.cfg, f.geo.screenWidthDp - 16f)
        val current = shownLayout
        // Grow immediately to fit both the old and new shape; shrink later in onSettled().
        val w = max(target.windowWidth(), current?.windowWidth() ?: 0f)
        val h = max(target.windowHeight(), current?.windowHeight() ?: 0f)
        resizeWindow(w, h, f.geo)
        shownLayout = if (current == null) target else target.copy(
            w = max(target.w, current.w), h = max(target.h, current.h),
            bubble = target.bubble || current.bubble, leftBubble = target.leftBubble || current.leftBubble,
            hidden = target.hidden && current.hidden,
        )
    }

    private fun onSettled(layout: IslandLayout) {
        shownLayout = layout
        resizeWindow(layout.windowWidth(), layout.windowHeight(), geometry.value)
    }

    /** The overlay takes key input (the keyboard) only while a reply is being typed. */
    private fun setFocusable(on: Boolean) {
        val lp = params ?: return
        val view = host ?: return
        val f = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
        lp.flags = if (on) lp.flags and f.inv() else lp.flags or f
        lp.softInputMode = WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE or WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING
        runCatching { wm.updateViewLayout(view, lp) }
        if (!on) {
            val imm = getSystemService(android.view.inputmethod.InputMethodManager::class.java)
            imm.hideSoftInputFromWindow(view.windowToken, 0)
        }
    }

    private fun resizeWindow(wDp: Float, hDp: Float, geo: Geometry) {
        val lp = params ?: return
        val view = host ?: return
        val w = (wDp * geo.density).roundToInt()
        val h = (hDp * geo.density).roundToInt()
        val x = geo.centerXPx - w / 2
        val y = geo.topPx - (Spec.WINDOW_PAD * geo.density).roundToInt()
        if (lp.width == w && lp.height == h && lp.x == x && lp.y == y) return
        lp.width = w; lp.height = h; lp.x = x; lp.y = y
        runCatching { wm.updateViewLayout(view, lp) }
    }

    // ---------------- actions from the UI ----------------

    private val actions = object : IslandActions {
        override fun media(token: android.media.session.MediaSession.Token, action: String) {
            val c = runCatching { MediaController(this@IslandAccessibilityService, token) }.getOrNull() ?: return
            val t = c.transportControls
            when (action) {
                "toggle" -> if (c.playbackState?.state == android.media.session.PlaybackState.STATE_PLAYING) t.pause() else t.play()
                "next" -> t.skipToNext()
                "prev" -> t.skipToPrevious()
                else -> if (action.startsWith("seek:")) action.removePrefix("seek:").toLongOrNull()?.let { t.seekTo(it) }
            }
        }
        override fun open(intent: android.app.PendingIntent?) {
            val pi = intent ?: return
            runCatching {
                if (Build.VERSION.SDK_INT >= 34) {
                    val opts = ActivityOptions.makeBasic()
                        .setPendingIntentBackgroundActivityStartMode(ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED)
                    pi.send(this@IslandAccessibilityService, 0, null, null, null, null, opts.toBundle())
                } else pi.send()
            }
        }
        override fun openApp(pkg: String?) {
            pkg ?: return
            packageManager.getLaunchIntentForPackage(pkg)?.let {
                runCatching { startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            }
        }
        override fun reply(note: NoteEvent, open: Boolean) {
            if (open) {
                Island.hold(note.id)
                Island.replace(note.copy(replying = true), restartTimeout = false)
                setFocusable(true)
            } else {
                setFocusable(false)
                Island.replace(note.copy(replying = false), restartTimeout = false)
                Island.release(note.id, 3_000)
            }
        }
        override fun sendReply(note: NoteEvent, text: String) {
            val r = note.reply ?: return
            val fill = Intent().addFlags(Intent.FLAG_RECEIVER_FOREGROUND)
            val results = android.os.Bundle().apply { putCharSequence(r.input.resultKey, text) }
            android.app.RemoteInput.addResultsToIntent(arrayOf(r.input), fill, results)
            runCatching { r.intent.send(this@IslandAccessibilityService, 0, fill) }
            setFocusable(false)
            Island.release(note.id, 0)
        }
        override fun openSettings(action: String) {
            runCatching { startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            Island.collapse()
        }
        override fun lowPower(on: Boolean) {
            scope.launch(Dispatchers.IO) { PowerActions.setLowPower(this@IslandAccessibilityService, on) }
        }
        override fun canToggleLowPower() = PowerActions.canToggle(this@IslandAccessibilityService)
        override fun isLowPower() = PowerActions.isLowPower(this@IslandAccessibilityService)
    }

    /** Event filter: only window-state events from assistant apps (cheap: nothing else is delivered). */
    private fun setEventWatch() {
        val info = serviceInfo ?: return
        info.eventTypes = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
        info.packageNames = (ASSISTANTS.keys + packageName).toTypedArray()
        info.notificationTimeout = 300
        info.flags = info.flags or AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS
        serviceInfo = info
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        val pkg = event.packageName?.toString() ?: return
        ASSISTANTS[pkg]?.let { type ->
            if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) onAssistantWindow(pkg, type)
        }
    }

    // ---------------- Siri / Gemini card ----------------

    private var assistantPoll: kotlinx.coroutines.Job? = null
    private fun scopeJobCancel(j: kotlinx.coroutines.Job) = j.cancel()

    /** An assistant window appeared: show its card, then check once a second until it's gone. */
    private fun onAssistantWindow(pkg: String, type: AssistantKind) {
        if (!Prefs.config.value.assistant) return
        // The Google app also hosts the Discover feed and search: only treat it as the assistant
        // while it's listening (microphone in use).
        val listening = runCatching {
            getSystemService(android.media.AudioManager::class.java).activeRecordingConfigurations.isNotEmpty()
        }.getOrDefault(false)
        if (!listening && Island.get(Kind.ASSISTANT) == null) return
        if (Island.get(Kind.ASSISTANT) == null) Island.set(Kind.ASSISTANT, AssistantInfo(type, pkg, System.currentTimeMillis()))
        if (assistantPoll?.isActive == true) return
        assistantPoll = scope.launch {
            kotlinx.coroutines.delay(1_200)
            while (true) {
                val visible = runCatching { windows.any { it.root?.packageName?.toString() in ASSISTANTS.keys } }.getOrDefault(false)
                if (!visible) { Island.set(Kind.ASSISTANT, null); break }
                kotlinx.coroutines.delay(1_000)
            }
        }
    }

    companion object {
        private val ASSISTANTS = mapOf(
            "com.google.android.googlequicksearchbox" to AssistantKind.GEMINI,
            "com.google.android.apps.bard" to AssistantKind.GEMINI,
            "com.miui.voiceassist" to AssistantKind.SIRI,
            "com.samsung.android.bixby.agent" to AssistantKind.SIRI,
            "com.amazon.dee.app" to AssistantKind.SIRI,
        )
        @Volatile var instance: IslandAccessibilityService? = null
            private set

        fun isRunning() = instance != null
    }

    // ---------------- helpers ----------------

    /** Root view that turns taps outside the window into "collapse". */
    private class TouchHost(ctx: Context, private val onOutside: () -> Unit) : FrameLayout(ctx) {
        override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
            if (ev.actionMasked == MotionEvent.ACTION_OUTSIDE) { onOutside(); return false }
            return super.dispatchTouchEvent(ev)
        }
    }

    /** Minimal lifecycle so Compose can run outside an Activity. */
    private class OverlayOwner : SavedStateRegistryOwner {
        private val registry = LifecycleRegistry(this)
        private val saved = SavedStateRegistryController.create(this)
        override val lifecycle: Lifecycle get() = registry
        override val savedStateRegistry: SavedStateRegistry get() = saved.savedStateRegistry

        fun attach(view: View) {
            saved.performRestore(null)
            registry.currentState = Lifecycle.State.RESUMED
            view.setViewTreeLifecycleOwner(this as LifecycleOwner)
            view.setViewTreeSavedStateRegistryOwner(this)
        }

        fun destroy() {
            if (registry.currentState.isAtLeast(Lifecycle.State.CREATED)) registry.currentState = Lifecycle.State.DESTROYED
        }
    }
}
