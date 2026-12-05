package com.gr4nt.island.ui

import android.app.PendingIntent
import android.media.session.MediaSession
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.input.pointer.PointerEventPass
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlin.math.abs
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import com.gr4nt.island.core.CallInfo
import com.gr4nt.island.core.FaceIdEvent
import com.gr4nt.island.core.FaceIdStatus
import com.gr4nt.island.core.Island
import com.gr4nt.island.core.IslandEvent
import com.gr4nt.island.core.IslandLayout
import com.gr4nt.island.core.MusicInfo
import com.gr4nt.island.core.NoteEvent
import com.gr4nt.island.core.OngoingEvent
import com.gr4nt.island.core.Prefs
import com.gr4nt.island.core.Spec
import com.gr4nt.island.core.TransientEvent
import com.gr4nt.island.core.computeLayout
import com.gr4nt.island.core.expandedSize
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.sin

interface IslandActions {
    fun answer()
    fun hangUp()
    fun media(token: MediaSession.Token, action: String)
    fun open(intent: PendingIntent?)
    fun openApp(pkg: String?)
    fun openSettings(action: String)
    fun showCall()
    fun mute(on: Boolean) {}
    fun speaker(on: Boolean) {}
    /** Open (true) or close the reply field of a notification. */
    fun reply(note: NoteEvent, open: Boolean) {}
    fun sendReply(note: NoteEvent, text: String) {}
    fun lowPower(on: Boolean)
    fun canToggleLowPower(): Boolean
    fun isLowPower(): Boolean
}

/** Identifies which content is on screen; a change crossfades over CONTENT_FADE_MS. */
private data class ContentKey(val kind: String, val expanded: Boolean)

private fun IslandEvent?.contentKind(): String = when (this) {
    null -> "idle"
    is TransientEvent -> "t$id"
    is OngoingEvent -> kind.name
}

/** A detached circle (Apple's "minimal" presentation) that ejects from / is absorbed into the island. */
private class Satellite {
    /** How far the circle has been pulled back towards the island (dp). 0 = resting position. */
    val pull = Animatable(Spec.BUBBLE_GAP + Spec.BUBBLE_W / 2f)
    val scale = Animatable(0f)
    var last by mutableStateOf<IslandEvent?>(null)

    /** Bouncy eject out of the island's edge (swapEjectBubbleSpring 0.42 / 180; slower and softer for swaps). */
    suspend fun eject(swap: Boolean = false) = coroutineScope {
        pull.snapTo(Spec.BUBBLE_GAP + Spec.BUBBLE_W / 2f)
        scale.snapTo(0.55f)
        val spec = if (swap) spring<Float>(Spec.SWAP_SMOOTH_EJECT_DAMPING, Spec.SWAP_EJECT_STIFFNESS / Spec.SWAP_STIFFNESS_DIV)
        else spring<Float>(Spec.SWAP_EJECT_DAMPING, Spec.SWAP_EJECT_STIFFNESS)
        launch { pull.animateTo(0f, spec) }
        launch { scale.animateTo(1f, spec) }
    }

    /** Absorbed back into the island (swapAbsorbSpring 1.0 / 500). */
    suspend fun absorb() = coroutineScope {
        val spec = spring<Float>(Spec.SWAP_ABSORB_DAMPING, Spec.SWAP_ABSORB_STIFFNESS)
        launch { pull.animateTo(Spec.BUBBLE_GAP + Spec.BUBBLE_W / 2f, spec) }
        launch { scale.animateTo(0f, spec) }
    }
}

@Composable
fun IslandRoot(
    screenOn: StateFlow<Boolean>,
    maxWidthDp: () -> Float,
    onSettled: (IslandLayout) -> Unit,
    actions: IslandActions,
) {
    val s by Island.state.collectAsState()
    val cfg by Prefs.config.collectAsState()
    val on by screenOn.collectAsState()
    val haptic = LocalHapticFeedback.current

    val primary = s.primary()
    val secondary = s.secondary()
    val tertiary = s.tertiary()
    val stacked = s.hiddenCount()
    val target = computeLayout(s, cfg, maxWidthDp())

    // ---- Shape animation (springs from the original app) ----
    val w = remember { Animatable(target.w) }
    val h = remember { Animatable(target.h) }
    val corner = remember { Animatable(target.corner) }
    val shift = remember { Animatable(target.shift) }
    val dy = remember { Animatable(target.dy) }
    val alpha = remember { Animatable(if (target.hidden) 0f else 1f) }
    val boost = remember { Animatable(1f) }
    val squashProgress = remember { Animatable(1f) }
    var squashPeak by remember { mutableFloatStateOf(1f) }
    var lastExpanded by remember { mutableStateOf(target.expanded) }
    val settled by rememberUpdatedState(onSettled)
    val right = remember { Satellite() }
    val left = remember { Satellite() }
    if (secondary != null && !target.expanded) right.last = secondary
    if (tertiary != null && !target.expanded) left.last = tertiary

    val pKey = primary.contentKind()
    val sKey = secondary?.takeIf { target.bubble }.contentKind()
    val tKey = tertiary?.takeIf { target.leftBubble }.contentKind()
    var prevKeys by remember { mutableStateOf(Triple(pKey, sKey, tKey)) }
    var swapping by remember { mutableStateOf(false) }
    // Known during this composition (before the effect runs), so the crossfade picks the slow timing.
    val swapStarting = pKey != prevKeys.first && (pKey == prevKeys.second || pKey == prevKeys.third) && prevKeys.first != "idle"
    val slowFade = swapStarting || swapping

    LaunchedEffect(target, pKey, sKey, tKey) {
        // ---- Stack swap (original p5/q1): circle absorbed, island "boosts", old activity ejected ----
        val (pp, ps, pt) = prevKeys
        val swapped = pKey != pp && (pKey == ps || pKey == pt) && pp != "idle"
        prevKeys = Triple(pKey, sKey, tKey)
        swapping = swapped
        val slow = if (swapped) Spec.SWAP_STIFFNESS_DIV else 1f

        val growing = target.w * target.h >= w.value * h.value
        val sizeSpec = if (growing) spring<Float>(dampingRatio = Spec.EXPAND_DAMPING, stiffness = Spec.EXPAND_STIFFNESS / slow)
        else spring<Float>(dampingRatio = Spec.COLLAPSE_DAMPING, stiffness = Spec.COLLAPSE_STIFFNESS / slow)
        val jobs = mutableListOf<Job>()
        jobs += launch { w.animateTo(target.w, sizeSpec) }
        jobs += launch { h.animateTo(target.h, sizeSpec) }
        jobs += launch { dy.animateTo(target.dy, sizeSpec) }
        jobs += launch { corner.animateTo(target.corner, spring(stiffness = Spec.CORNER_STIFFNESS)) }
        jobs += launch { shift.animateTo(target.shift, spring(stiffness = Spec.BUBBLE_STIFFNESS / slow)) }
        // Hide into the camera: shrink first, then fade. Reappear: visible at once, grow out.
        jobs += launch {
            if (target.hidden) alpha.animateTo(0f, tween(220, delayMillis = 200))
            else alpha.animateTo(1f, tween(120))
        }
        if (target.expanded != lastExpanded) {
            // Squash: swells to 1.04 on expand / dips to 0.97 on collapse, settling over 450 ms.
            squashPeak = if (target.expanded) Spec.SQUASH_EXPAND else Spec.SQUASH_COLLAPSE
            lastExpanded = target.expanded
            jobs += launch {
                squashProgress.snapTo(0f)
                squashProgress.animateTo(1f, tween(Spec.SQUASH_MS, easing = LinearEasing))
            }
        }

        if (swapped) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            jobs += launch {
                // Ease into the squeeze, then spring back (boostShrinkSpring, slowed for swaps).
                boost.animateTo(Spec.SWAP_BOOST_SCALE, tween((140 * Spec.SWAP_SLOWDOWN).toInt(), easing = FastOutSlowInEasing))
                boost.animateTo(1f, spring(Spec.SWAP_BOOST_DAMPING, Spec.SWAP_BOOST_STIFFNESS / slow))
            }
        }
        jobs += launch {
            when {
                target.bubble && (sKey != ps || swapped || right.scale.value < 0.01f) -> right.eject(swapped)
                !target.bubble && right.scale.value > 0f -> right.absorb()
            }
        }
        jobs += launch {
            when {
                target.leftBubble && (tKey != pt || swapped || left.scale.value < 0.01f) -> left.eject(swapped)
                !target.leftBubble && left.scale.value > 0f -> left.absorb()
            }
        }
        jobs.joinAll()
        swapping = false
        settled(target)
    }

    // ---- Face ID failure: islandShakeX + islandWidthStretch keyframes (m5/a4) ----
    val shakeX = remember { Animatable(0f) }
    val stretch = remember { Animatable(1f) }
    val failedId = (primary as? FaceIdEvent)?.takeIf { it.status == FaceIdStatus.FAILED }?.id
    LaunchedEffect(failedId) {
        if (failedId == null) return@LaunchedEffect
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        launch {
            shakeX.animateTo(0f, keyframes {
                durationMillis = Spec.FACEID_SHAKE_MS
                Spec.FACEID_SHAKE_AT.forEachIndexed { i, t -> Spec.FACEID_SHAKE_X[i] at t }
            })
        }
        launch {
            stretch.animateTo(1f, keyframes {
                durationMillis = Spec.FACEID_SHAKE_MS
                Spec.FACEID_SHAKE_AT.forEachIndexed { i, t -> Spec.FACEID_SHAKE_STRETCH[i] at t }
            })
        }
    }

    // ---- Inactivity: collapse the expanded view, then hide the idle island into the camera ----
    var lastTouch by remember { mutableLongStateOf(0L) }
    LaunchedEffect(target.expanded, pKey, lastTouch, cfg.autoCollapse) {
        if (!cfg.autoCollapse || !target.expanded) return@LaunchedEffect
        val p = primary
        // Ringing calls, notifications, low battery and Face ID run on their own timers.
        if ((p is CallInfo && p.ringing) || (p is TransientEvent && p.autoExpand)) return@LaunchedEffect
        delay(Spec.AUTO_COLLAPSE_MS)
        Island.collapse()
    }
    LaunchedEffect(primary == null, lastTouch, cfg.hideWhenIdle) {
        if (primary != null || !cfg.hideWhenIdle) { Island.setIdleHidden(false); return@LaunchedEffect }
        delay(Spec.IDLE_HIDE_MS)
        Island.setIdleHidden(true)
    }

    var pressed by remember { mutableStateOf(false) }
    val pressScale by animateFloatAsState(
        if (pressed) Spec.PRESS_SCALE else 1f,
        spring(dampingRatio = 0.6f, stiffness = 400f), label = "press",
    )
    val squash = 1f + (squashPeak - 1f) * sin(PI * squashProgress.value).toFloat()

    // ---- iOS-style colour ----
    val accentTarget = if (cfg.colorful) primary?.let { accentFor(it) } ?: Color.Transparent else Color.Transparent
    val accent2Target = if (cfg.colorful) primary?.let { secondAccentFor(it) } ?: Color.Transparent else Color.Transparent
    val accent by animateColorAsState(accentTarget, tween(600), label = "accent")
    val accent2 by animateColorAsState(accent2Target, tween(600), label = "accent2")
    val glowTarget = when {
        !target.expanded -> 0f
        primary is MusicInfo -> 0.6f
        else -> 0.42f
    }
    val glow by animateFloatAsState(glowTarget, tween(350), label = "glow")

    val lastByKind = remember { HashMap<String, IslandEvent?>() }
    lastByKind[pKey] = primary
    val key = ContentKey(pKey, target.expanded)
    val currentPrimary by rememberUpdatedState(primary)
    val expandedNow by rememberUpdatedState(target.expanded)

    val islandX = shift.value + shakeX.value
    val rightX = shift.value + w.value / 2f + Spec.BUBBLE_GAP + Spec.BUBBLE_W / 2f - right.pull.value
    val leftX = shift.value - w.value / 2f - Spec.BUBBLE_GAP - Spec.BUBBLE_W / 2f + left.pull.value

    Box(
        Modifier.fillMaxSize().graphicsLayer { this.alpha = alpha.value }
            // Any touch counts as activity (resets the 7 s timers) without consuming it.
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        awaitPointerEvent(PointerEventPass.Initial)
                        lastTouch = System.currentTimeMillis()
                    }
                }
            },
    ) {
        // ---- Liquid bridges: the circles stretch out of / back into the island like droplets ----
        Canvas(Modifier.fillMaxSize()) {
            val cx = size.width / 2f
            val top = Spec.WINDOW_PAD.dp.toPx() + dy.value.dp.toPx()
            val hh = h.value.dp.toPx()
            val cy = top + hh / 2f
            /**
             * The neck only exists while a circle is splitting off or merging in ([pull] > 0) and
             * thins out as the circle reaches its resting spot, so it snaps apart like a droplet.
             * [dir] = +1 for the right circle, -1 for the left one.
             */
            fun bridge(islandEdge: Float, circleEdge: Float, circleScale: Float, dir: Float, pull: Float) {
                if (circleScale <= 0.01f) return
                val travel = pull / (Spec.BUBBLE_GAP + Spec.BUBBLE_W / 2f)
                // Smoothstep from "just separated" (travel ≈ 0.12) to "still merged" (travel ≈ 0.55).
                val t = ((travel - 0.12f) / 0.43f).coerceIn(0f, 1f)
                val k = t * t * (3 - 2 * t)
                if (k <= 0.01f) return
                val neck = hh * 0.5f * k
                if (neck < 0.5f) return
                val a = hh / 2f * 0.82f
                val b = hh * circleScale / 2f * 0.82f
                // Anchor inside both shapes (centre of the island's rounded end and of the circle),
                // so the neck grows out of their curves instead of a hard edge.
                val x0 = islandEdge - dir * hh / 2f
                val x1 = circleEdge + dir * Spec.BUBBLE_W.dp.toPx() * circleScale / 2f
                val mx = (x0 + x1) / 2f
                val path = Path().apply {
                    moveTo(x0, cy - a)
                    quadraticTo(mx, cy - neck / 2f, x1, cy - b)
                    lineTo(x1, cy + b)
                    quadraticTo(mx, cy + neck / 2f, x0, cy + a)
                    close()
                }
                drawPath(path, Color.Black)
            }
            if (!target.expanded) {
                val islandRight = cx + (islandX + w.value / 2f).dp.toPx()
                val islandLeft = cx + (islandX - w.value / 2f).dp.toPx()
                bridge(islandRight, cx + (rightX - Spec.BUBBLE_W * right.scale.value / 2f).dp.toPx(), right.scale.value, 1f, right.pull.value)
                bridge(islandLeft, cx + (leftX + Spec.BUBBLE_W * left.scale.value / 2f).dp.toPx(), left.scale.value, -1f, left.pull.value)
            }
        }

        // ---- Stack hint: a layer peeking out behind the right circle when more activities wait ----
        if (stacked > 0 && right.scale.value > 0.5f) {
            repeat(minOf(stacked, 2)) { i ->
                val layer = i + 1
                Box(
                    Modifier.align(Alignment.TopCenter)
                        .padding(top = Spec.WINDOW_PAD.dp + dy.value.dp)
                        .offset(x = (rightX + 5f * layer).dp)
                        .size(Spec.BUBBLE_W.dp, h.value.dp)
                        .graphicsLayer { val sc = right.scale.value * (1f - 0.12f * layer); scaleX = sc; scaleY = sc; this.alpha = 0.75f - 0.25f * layer }
                        .clip(RoundedCornerShape(Spec.BUBBLE_CORNER.dp))
                        .background(Color(0xFF1A1A1C)),
                )
            }
        }

        // ---- Detached circles ----
        @Composable
        fun Circle(sat: Satellite, x: Float, ev: IslandEvent?) {
            if (sat.scale.value <= 0.01f || ev == null) return
            val bAccent = if (cfg.colorful) accentFor(ev) else Color.Transparent
            Box(
                Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = Spec.WINDOW_PAD.dp + dy.value.dp)
                    .offset(x = x.dp)
                    .size(Spec.BUBBLE_W.dp, h.value.dp)
                    .graphicsLayer { scaleX = sat.scale.value; scaleY = sat.scale.value }
                    .clip(RoundedCornerShape(Spec.BUBBLE_CORNER.dp))
                    .background(Color.Black)
                    .border(1.dp, Brush.verticalGradient(listOf(Color.Transparent, bAccent.copy(alpha = bAccent.alpha * 0.5f))), RoundedCornerShape(Spec.BUBBLE_CORNER.dp))
                    .pointerInput(ev.contentKind()) {
                        detectTapGestures(
                            onTap = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                if (ev is CallInfo) actions.showCall()
                                else (ev as? OngoingEvent)?.let { Island.bringToFront(it.kind) }
                            },
                            onLongPress = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                (ev as? OngoingEvent)?.let { Island.bringToFront(it.kind, expand = true) }
                            },
                        )
                    },
                contentAlignment = Alignment.Center,
            ) {
                Box(Modifier.graphicsLayer { this.alpha = sat.scale.value.coerceIn(0f, 1f) }) { BubbleContent(ev, cfg.animatedEqualizer && on) }
            }
        }
        Circle(left, leftX, tertiary?.takeIf { target.leftBubble } ?: left.last)
        Circle(right, rightX, secondary?.takeIf { target.bubble } ?: right.last)

        // ---- Main island ----
        Box(
            Modifier
                .align(Alignment.TopCenter)
                .padding(top = Spec.WINDOW_PAD.dp + dy.value.dp)
                .offset(x = islandX.dp)
                .size(w.value.dp, h.value.dp)
                .graphicsLayer {
                    val sc = squash * pressScale * boost.value
                    scaleX = sc * stretch.value; scaleY = sc
                    transformOrigin = TransformOrigin(0.5f, 0f)
                }
                .clip(RoundedCornerShape(corner.value.dp))
                .islandSurface(accent, glow, target.expanded, corner.value, -islandX, cfg.heightDp, accent2)
                .pointerInput(Unit) {
                    // Only touches that no button inside took: pressing a button no longer squeezes
                    // the whole island, and holding one no longer long-presses the island shut.
                    detectSurfaceTaps(
                        onPress = { pressed = it },
                        onTap = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            val p = currentPrimary
                            when {
                                p is NoteEvent -> if (!p.replying) { actions.open(p.intent); Island.dismiss(p.id) }
                                // Compact call: tap opens the big call card. Big call card: tap opens the call screen.
                                p is CallInfo -> if (expandedNow) actions.showCall() else Island.expand()
                                // Tap on empty space in the expanded island opens the activity's app.
                                expandedNow && p != null -> { openTarget(p, actions); Island.collapse() }
                                p.expandedSize() != null -> Island.expand()
                            }
                        },
                        onLongPress = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            val p = currentPrimary
                            when {
                                expandedNow -> Island.collapse()
                                p.expandedSize() != null -> Island.expand()
                            }
                        },
                    )
                }
                .pointerInput(Unit) {
                    var dyDrag = 0f
                    detectVerticalDragGestures(
                        onDragStart = { dyDrag = 0f },
                        onVerticalDrag = { _, d -> dyDrag += d },
                        onDragEnd = {
                            val p = currentPrimary
                            if (dyDrag < -40f) {
                                if (p is TransientEvent) Island.dismiss(p.id) else Island.collapse()
                            } else if (dyDrag > 40f && !expandedNow && p.expandedSize() != null) Island.expand()
                        },
                    )
                }
                .then(
                    // Swipe sideways on the compact island to move through the activity stack.
                    // Not attached while expanded, where it would only steal touches from buttons and the seek bar.
                    if (target.expanded) Modifier else Modifier.pointerInput(Unit) {
                        var dx = 0f
                        detectHorizontalDragGestures(
                            onDragStart = { dx = 0f },
                            onHorizontalDrag = { _, d -> dx += d },
                            onDragEnd = { if (abs(dx) > 50f) Island.cycle(if (dx < 0) 1 else -1) },
                        )
                    }
                ),
        ) {
            AnimatedContent(
                targetState = key,
                transitionSpec = {
                    val ms = if (slowFade) Spec.SWAP_CONTENT_FADE_MS else Spec.CONTENT_FADE_MS
                    fadeIn(tween(ms, easing = FastOutSlowInEasing)) togetherWith fadeOut(tween(ms, easing = FastOutSlowInEasing)) using
                        SizeTransform(clip = false)
                },
                contentAlignment = Alignment.Center,
                label = "content",
            ) { k ->
                val ev = if (k.kind == pKey) primary else lastByKind[k.kind]
                IslandContent(ev, k.expanded, cfg.animatedEqualizer && on, on, actions)
            }
        }
    }
}

/**
 * Island background, built in layers so the camera never sits on colour:
 *  1. black base;
 *  2. the activity colour glowing up from the bottom corners;
 *  3. a full-width "night sky" fade from the top: solid black across the camera band, then easing
 *     out over a long, multi-stop curve so it blends into the colour with no visible edge;
 *  4. a border with the same vertical fade: clear along the top, coloured towards the bottom.
 *
 * [cameraOffsetXDp] is kept for callers; the fade is full-width so it doesn't depend on it.
 */
@Suppress("UNUSED_PARAMETER")
fun Modifier.islandSurface(
    accent: Color,
    glow: Float,
    expanded: Boolean,
    cornerDp: Float,
    cameraOffsetXDp: Float,
    islandHeightDp: Float,
    accent2: Color = accent,
): Modifier = this
    .background(Color.Black)
    .drawBehind {
        if (glow <= 0.01f || accent.alpha <= 0f) return@drawBehind
        val r = max(size.width, size.height)
        drawRect(Brush.radialGradient(listOf(accent.copy(alpha = glow * accent.alpha), Color.Transparent), Offset(size.width * 0.15f, size.height * 1.05f), r * 0.85f))
        drawRect(Brush.radialGradient(listOf(accent2.copy(alpha = glow * 0.85f * accent2.alpha), Color.Transparent), Offset(size.width * 0.9f, size.height * 1.05f), r * 0.7f))

        // Top fade. The band covers the camera (bottom of the idle pill's camera zone), then the
        // black eases out (smoothstep-like) over at least 36 dp or 70 % of what's left.
        val band = (islandHeightDp * 0.72f).dp.toPx()
        val fade = max(36.dp.toPx(), (size.height - band) * 0.7f)
        val h = size.height
        fun at(px: Float) = (px / h).coerceIn(0f, 1f)
        drawRect(
            Brush.verticalGradient(
                0f to Color.Black,
                at(band) to Color.Black,
                at(band + fade * 0.2f) to Color.Black.copy(alpha = 0.9f),
                at(band + fade * 0.4f) to Color.Black.copy(alpha = 0.68f),
                at(band + fade * 0.6f) to Color.Black.copy(alpha = 0.4f),
                at(band + fade * 0.8f) to Color.Black.copy(alpha = 0.15f),
                at(band + fade) to Color.Transparent,
                1f to Color.Transparent,
                startY = 0f, endY = h,
            )
        )
    }
    .drawWithContent {
        drawContent()
        if (accent.alpha <= 0f) return@drawWithContent
        val a = accent.copy(alpha = accent.alpha * if (expanded) 0.6f else 0.45f)
        val h = size.height
        val band = (islandHeightDp * 0.5f).dp.toPx()
        val brush = Brush.verticalGradient(
            0f to Color.Transparent,
            (band / h).coerceIn(0f, 1f) to Color.Transparent,
            ((band + (h - band) * 0.5f) / h).coerceIn(0f, 1f) to a.copy(alpha = a.alpha * 0.5f),
            1f to a,
            startY = 0f, endY = h,
        )
        val sw = 1.dp.toPx()
        val cr = cornerDp.dp.toPx().coerceAtMost(size.minDimension / 2)
        drawRoundRect(
            brush, Offset(sw / 2, sw / 2), androidx.compose.ui.geometry.Size(size.width - sw, size.height - sw),
            androidx.compose.ui.geometry.CornerRadius(cr), style = androidx.compose.ui.graphics.drawscope.Stroke(sw),
        )
    }


/**
 * Tap / long-press for the island surface itself. Unlike detectTapGestures it ignores a touch
 * whose down a child (a button, the seek bar, the reply field) already took, so those keep working
 * without the island reacting to the same touch underneath them.
 */
private suspend fun androidx.compose.ui.input.pointer.PointerInputScope.detectSurfaceTaps(
    onPress: (Boolean) -> Unit,
    onTap: () -> Unit,
    onLongPress: () -> Unit,
) = awaitEachGesture {
    val down = awaitFirstDown(requireUnconsumed = true)
    down.consume()
    onPress(true)
    try {
        var up: androidx.compose.ui.input.pointer.PointerInputChange? = null
        val done = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
            up = waitForUpOrCancellation()
            true
        }
        if (done == null) {
            onLongPress()
            // Swallow the rest of this touch so lifting the finger doesn't also count as a tap.
            waitForUpOrCancellation()?.consume()
        } else {
            up?.let { it.consume(); onTap() }
        }
    } finally {
        onPress(false)
    }
}
