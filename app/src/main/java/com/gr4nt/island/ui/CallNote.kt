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
import com.gr4nt.island.core.NoteEvent
import kotlinx.coroutines.delay

// Colours of the original's notification card (m5/ej, p5/x, p5/z3).
private val Gray = Color(0xFF8E8E93)
private val Key = Color(0xFF2C2C2E)
private val ReplyBg = Color(0xFF0A2E5C)        // x.f23622d
private val ReplyText = Color(0xFF2E96FF)      // x.f23623e
private val FieldBg = Color(0xFF1C1C1E)        // x.f23625g
private val SendOn = Color(0xFF0A84FF)         // x.f23619a

private fun initial(name: String) = name.firstOrNull { it.isLetterOrDigit() }?.uppercase() ?: "?"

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
