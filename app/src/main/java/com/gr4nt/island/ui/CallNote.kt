package com.gr4nt.island.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Reply
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gr4nt.island.R
import com.gr4nt.island.core.CallInfo
import com.gr4nt.island.core.NoteEvent
import kotlinx.coroutines.delay

// Colours of the original's call and notification cards (m5/l1, m5/ej, p5/x, p5/z3).
private val CallGreen = Color(0xFF34C759)
private val EndRed = Color(0xFFFF3B30)
private val Gray = Color(0xFF8E8E93)
private val Key = Color(0xFF2C2C2E)
private val KeyDisabled = Color(0xFF202022)
private val ReplyBg = Color(0xFF0A2E5C)        // x.f23622d
private val ReplyText = Color(0xFF2E96FF)      // x.f23623e
private val FieldBg = Color(0xFF1C1C1E)        // x.f23625g
private val SendOn = Color(0xFF0A84FF)         // x.f23619a

private fun callStatus(c: CallInfo, now: Long): String = when {
    c.ringing -> "mobile"
    c.answeredAt == null -> "Calling…"
    else -> formatDuration(now - c.answeredAt)
}

private fun initial(name: String) = name.firstOrNull { it.isLetterOrDigit() }?.uppercase() ?: "?"

// ================================================================= call

/** Compact call (m5/l1.f): green handset 13 dp + timer 15 sp on the left, live audio waveform (l1.U) on the right. */
@Composable
fun CallCompact(c: CallInfo) {
    val now = rememberNow(c.answeredAt != null)
    Compact(
        left = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                if (c.ringing) PulseBehind(CallGreen, 18.dp) { CallGlyph() } else CallGlyph()
                Text(
                    if (c.ringing) c.label else callStatus(c, now),
                    color = if (c.answeredAt != null || c.ringing) CallGreen else Gray,
                    fontSize = 15.sp, fontWeight = FontWeight.Normal, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    style = TextStyle(fontFeatureSettings = "tnum"), modifier = Modifier.width(if (c.ringing) 92.dp else 70.dp),
                )
            }
        },
        right = { CallWave(active = c.answeredAt != null || c.ringing) },
    )
}

@Composable
private fun CallGlyph() = Icon(painterResource(R.drawable.ic_call_apple_compact), null, Modifier.size(13.dp), tint = CallGreen)

/** Green audio bars that move while the call is live (l1.U → l1.g: 15 bars scaled to a 14 dp height). */
@Composable
private fun CallWave(active: Boolean, bars: Int = 5) {
    val t = rememberInfiniteTransition(label = "callWave")
    val phase by t.animateFloat(0f, 6.2832f, infiniteRepeatable(tween(1100), RepeatMode.Restart), label = "phase")
    Canvas(Modifier.size(24.dp, 14.dp)) {
        val w = 2.6.dp.toPx()
        val gap = (size.width - bars * w) / (bars - 1)
        for (i in 0 until bars) {
            val k = if (active) 0.35f + 0.65f * ((kotlin.math.sin(phase + i * 1.3f) + 1f) / 2f) else 0.25f
            val h = size.height * k
            drawRoundRect(
                CallGreen, Offset(i * (w + gap), (size.height - h) / 2), Size(w, h), CornerRadius(w / 2, w / 2),
            )
        }
    }
}

@Composable
private fun CallAvatar(label: String, size: androidx.compose.ui.unit.Dp = 44.dp) {
    Box(Modifier.size(size).clip(CircleShape).background(Key), contentAlignment = Alignment.Center) {
        Text(initial(label), color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
    }
}

/** Name block (m5/l1.I): "mobile" 13 sp #8E8E93 over the name, 19 sp bold. */
@Composable
private fun CallName(c: CallInfo, now: Long, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.Center) {
        Text(
            callStatus(c, now), color = if (c.answeredAt != null) CallGreen else Gray, fontSize = 13.sp,
            fontWeight = FontWeight.Normal, maxLines = 1, style = TextStyle(fontFeatureSettings = "tnum"),
        )
        Text(c.label, color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun CallExpanded(c: CallInfo, actions: IslandActions) {
    val now = rememberNow(c.answeredAt != null)
    if (c.answeredAt == null || c.ringing) {
        // Ringing / dialling (m5/l1.J + l1.H): padding 16×10, decline and accept as 48 dp circles, 12 dp apart.
        Row(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            CallAvatar(c.label)
            Spacer(Modifier.width(10.dp))
            CallName(c, now, Modifier.weight(1f))
            Spacer(Modifier.width(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                RoundButton(painterResource(R.drawable.ic_apple_call_end), EndRed, 48.dp, 22.dp, desc = "Decline") { actions.hangUp() }
                if (c.ringing) PulseBehind(CallGreen, 48.dp) {
                    RoundButton(painterResource(R.drawable.ic_phone_ios), CallGreen, 48.dp, 22.dp, desc = "Accept") { actions.answer() }
                }
            }
        }
        return
    }
    // Answered (m5/l1.Z): name and timer, then Speaker · Video Off · Microphone · End Call as 46 dp circles.
    Column(Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 14.dp), verticalArrangement = Arrangement.SpaceBetween) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CallAvatar(c.label, 40.dp)
            Spacer(Modifier.width(10.dp))
            CallName(c, now, Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            val speakerBg by animateColorAsState(if (c.speaker) Color.White else Key, label = "speaker")
            RoundButton(painterResource(R.drawable.ic_apple_speaker), speakerBg, 46.dp, 22.dp, if (c.speaker) Color.Black else Color.White, "Speaker") {
                actions.speaker(!c.speaker)
            }
            Box(Modifier.size(46.dp).clip(CircleShape).background(KeyDisabled), contentAlignment = Alignment.Center) {
                Icon(painterResource(R.drawable.ic_apple_video_off), "Video Off", Modifier.size(21.dp), tint = Color.White.copy(alpha = 0.36f))
            }
            val micBg by animateColorAsState(if (c.muted) Color.White else Key, label = "mic")
            RoundButton(
                painterResource(if (c.muted) R.drawable.ic_apple_mic_off else R.drawable.ic_apple_mic),
                micBg, 46.dp, 22.dp, if (c.muted) Color.Black else Color.White, "Microphone",
            ) { actions.mute(!c.muted) }
            RoundButton(painterResource(R.drawable.ic_apple_call_end), EndRed, 46.dp, 20.dp, desc = "End Call") { actions.hangUp() }
        }
    }
}

// ================================================================= notification

/** App icon (rounded square) or sender avatar (circle) with the app as a 17 dp badge — m5/ej.c. */
@Composable
private fun NoteIcon(n: NoteEvent) {
    val img = remember(n.icon) { n.icon?.asImageBitmap() }
    val badge = remember(n.badge) { n.badge?.asImageBitmap() }
    Box(Modifier.size(46.dp)) {
        val shape = if (badge != null) CircleShape else RoundedCornerShape(10.dp)
        if (img != null) {
            Image(
                img, if (badge != null) "Avatar" else "App Icon",
                Modifier.size(44.dp).clip(shape).border(0.5.dp, Color.White.copy(alpha = if (badge != null) 0.2f else 0.15f), shape),
                contentScale = ContentScale.Crop,
            )
        } else {
            Box(Modifier.size(44.dp).clip(shape).background(Key), contentAlignment = Alignment.Center) {
                Text(initial(n.app), color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            }
        }
        if (badge != null) {
            Image(
                badge, "App Badge",
                Modifier.align(Alignment.BottomEnd).size(17.dp).clip(CircleShape).background(Color.Black)
                    .border(1.5.dp, Color.Black, CircleShape).padding(0.5.dp).clip(CircleShape),
                contentScale = ContentScale.Crop,
            )
        }
    }
}

@Composable
fun NoteExpanded(n: NoteEvent, actions: IslandActions) {
    // noteScale 0.92 → 1 (damping 0.65, stiffness 200) as the card opens.
    var shown by remember(n.id) { mutableStateOf(false) }
    LaunchedEffect(n.id) { shown = true }
    val scale by animateFloatAsState(if (shown) 1f else 0.92f, spring(0.65f, 200f), label = "noteScale")
    Column(
        Modifier.fillMaxSize().graphicsLayer { scaleX = scale; scaleY = scale }.padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            NoteIcon(n)
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        n.app, Modifier.weight(1f, fill = false), color = Color.White.copy(alpha = 0.6f), fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                    Text(" • ", color = Color.White.copy(alpha = 0.6f), fontSize = 11.sp)
                    Text("now", color = Color.White.copy(alpha = 0.6f), fontSize = 11.sp)
                }
                Spacer(Modifier.height(2.dp))
                Text(n.title, color = Color.White, fontSize = 14.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (n.text.isNotBlank()) {
                    Spacer(Modifier.height(1.dp))
                    Text(
                        n.text, color = Color.White.copy(alpha = 0.82f), fontSize = 13.sp, lineHeight = 17.sp,
                        maxLines = if (n.replying) 1 else 2, overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        if (n.reply != null) {
            Spacer(Modifier.height(10.dp))
            AnimatedContent(
                n.replying,
                transitionSpec = { (fadeIn(tween(180)) + scaleIn(spring(0.82f, 360f), 0.94f)) togetherWith fadeOut(tween(120)) },
                label = "reply",
            ) { open ->
                if (open) ReplyField(n, actions) else ReplyTrigger { actions.reply(n, true) }
            }
        }
    }
}

/** "Reply" pill (p5/z3.d): 28 dp tall, #0A2E5C, 12.5 sp semibold #2E96FF, press scale 0.93. */
@Composable
private fun ReplyTrigger(onClick: () -> Unit) {
    var down by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (down) 0.93f else 1f, spring(0.65f, 420f), label = "replyTriggerScale")
    Row(Modifier.fillMaxWidth().padding(start = 54.dp)) {
        Row(
            Modifier.height(28.dp).graphicsLayer { scaleX = scale; scaleY = scale }.clip(CircleShape).background(ReplyBg)
                .pointerInput(Unit) { detectTapGestures(onPress = { down = true; tryAwaitRelease(); down = false }, onTap = { onClick() }) }
                .padding(horizontal = 11.dp),
            horizontalArrangement = Arrangement.spacedBy(4.5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Rounded.Reply, null, Modifier.size(12.dp), tint = ReplyText)
            Text("Reply", color = ReplyText, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
    }
}

/** Reply field (p5/z3.a): Cancel 34 dp · text field 38 dp "Message..." · Send 30 dp arrow. */
@Composable
private fun ReplyField(n: NoteEvent, actions: IslandActions) {
    var draft by rememberSaveable(n.id) { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(Unit) {
        delay(120)  // the window becomes focusable first
        runCatching { focus.requestFocus() }
        keyboard?.show()
    }
    val canSend = draft.isNotBlank()
    val sendBg by animateColorAsState(if (canSend) SendOn else ReplyBg, tween(180), label = "replySendBg")
    val sendTint by animateColorAsState(if (canSend) Color.White else ReplyText.copy(alpha = 0.72f), tween(180), label = "replySendTint")
    val send = { if (canSend) { keyboard?.hide(); actions.sendReply(n, draft.trim()) } }

    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        RoundButton(Icons.Rounded.Close, Key, 34.dp, 16.dp, Color.White.copy(alpha = 0.84f)) {
            keyboard?.hide(); actions.reply(n, false)
        }
        Row(
            Modifier.weight(1f).height(38.dp).clip(CircleShape).background(FieldBg).padding(start = 14.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.weight(1f).padding(end = 8.dp), contentAlignment = Alignment.CenterStart) {
                if (draft.isEmpty()) Text("Message...", color = Gray, fontSize = 14.sp, maxLines = 1)
                BasicTextField(
                    draft, { draft = it },
                    Modifier.fillMaxWidth().focusRequester(focus),
                    textStyle = TextStyle(color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium),
                    singleLine = true,
                    cursorBrush = SolidColor(SendOn),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { send() }),
                )
            }
            RoundButton(Icons.Rounded.ArrowUpward, sendBg, 30.dp, 17.dp, sendTint) { send() }
        }
    }
}
