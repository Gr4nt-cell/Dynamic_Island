package com.gr4nt.island

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Accessibility
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BatteryAlert
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Face
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Straighten
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VpnLock
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import com.gr4nt.island.core.Config
import com.gr4nt.island.core.Prefs
import com.gr4nt.island.core.Spec
import com.gr4nt.island.root.PopupBlocker
import com.gr4nt.island.root.RootShell
import com.gr4nt.island.service.IslandAccessibilityService
import com.gr4nt.island.settings.Capsule
import com.gr4nt.island.settings.Demos
import com.gr4nt.island.settings.IosTheme
import com.gr4nt.island.settings.LargeTitle
import com.gr4nt.island.settings.ListRow
import com.gr4nt.island.settings.LocalIos
import com.gr4nt.island.settings.NavBar
import com.gr4nt.island.settings.Section
import com.gr4nt.island.settings.SliderRow
import com.gr4nt.island.settings.ToggleRow
import com.gr4nt.island.ui.IOS
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    private var resumeTick by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
        )
        setContent {
            IosTheme(isSystemInDarkTheme()) {
                Box(Modifier.fillMaxSize().background(LocalIos.current.background)) { App(resumeTick) }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        resumeTick++
    }
}

private enum class Page(val title: String) { HOME("Island"), APPEARANCE("Appearance"), ACTIVITIES("Live Activities"), ROOT("Root"), TRY("Try It") }

private val PHONE_PERMS = arrayOf(
    Manifest.permission.READ_PHONE_STATE,
    Manifest.permission.READ_CALL_LOG,
    Manifest.permission.READ_CONTACTS,
    Manifest.permission.ANSWER_PHONE_CALLS,
    Manifest.permission.PROCESS_OUTGOING_CALLS,
)

@Composable
private fun App(tick: Int) {
    val stack = remember { mutableStateListOf(Page.HOME) }
    val page = stack.last()
    BackHandler(stack.size > 1) { stack.removeAt(stack.lastIndex) }

    // iOS push: the new page slides in from the right, the old one drifts left by a third.
    AnimatedContent(
        targetState = page,
        transitionSpec = {
            val forward = targetState.ordinal > initialState.ordinal || initialState == Page.HOME
            if (forward && targetState != Page.HOME) {
                slideInHorizontally(tween(350)) { it } togetherWith slideOutHorizontally(tween(350)) { -it / 3 }
            } else {
                slideInHorizontally(tween(350)) { -it / 3 } togetherWith slideOutHorizontally(tween(350)) { it }
            }
        },
        label = "nav",
    ) { p ->
        val back = if (p == Page.HOME) null else "Island"
        Scaffold(p.title, back, onBack = { if (stack.size > 1) stack.removeAt(stack.lastIndex) }) {
            when (p) {
                Page.HOME -> home(tick) { stack.add(it) }
                Page.APPEARANCE -> appearance()
                Page.ACTIVITIES -> activities()
                Page.ROOT -> root()
                Page.TRY -> tryIt()
            }
        }
    }
}

@Composable
private fun Scaffold(title: String, back: String?, onBack: () -> Unit, content: LazyListScope.() -> Unit) {
    val state: LazyListState = rememberLazyListState()
    val collapsed by remember {
        derivedStateOf {
            if (state.firstVisibleItemIndex > 0) 1f else (state.firstVisibleItemScrollOffset / 120f).coerceIn(0f, 1f)
        }
    }
    Box(Modifier.fillMaxSize().background(LocalIos.current.background)) {
        LazyColumn(Modifier.fillMaxSize(), state = state) {
            item { Spacer(Modifier.statusBarsPadding().height(50.dp)) }
            item { LargeTitle(title) }
            content()
            item { Spacer(Modifier.height(60.dp)) }
        }
        Box(Modifier.statusBarsPadding()) { NavBar(title, back, collapsed, onBack) }
    }
}

// ================================================================= pages

private fun LazyListScope.home(tick: Int, open: (Page) -> Unit) {
    item { Hero() }
    item { Setup(tick) }
    item {
        Section {
            ListRow("Appearance", Icons.Rounded.Palette, IOS.Indigo, chevron = true, onClick = { open(Page.APPEARANCE) })
            ListRow("Live Activities", Icons.Rounded.Widgets, IOS.Orange, chevron = true, onClick = { open(Page.ACTIVITIES) })
            ListRow("Root", Icons.Rounded.Security, IOS.Red, chevron = true, onClick = { open(Page.ROOT) })
            ListRow("Try It", Icons.Rounded.PlayCircle, IOS.Green, chevron = true, last = true, onClick = { open(Page.TRY) })
        }
    }
    item {
        Section(footer = "Island ${BuildConfigLite.VERSION} · Sizes, springs and events from Dynamic Island 2.6.0. Nothing forces a refresh rate.") {
            ListRow("About", Icons.Rounded.Info, IOS.Gray, value = BuildConfigLite.VERSION, last = true)
        }
    }
}

/** Header card with a little island, like an iOS settings hero. */
@Composable
private fun Hero() {
    Column(
        Modifier.padding(horizontal = 16.dp, vertical = 6.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF5E5CE6), Color(0xFFBF5AF2), Color(0xFFFF375F))))
            .padding(vertical = 26.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            Modifier.clip(RoundedCornerShape(50)).background(Color.Black).padding(horizontal = 14.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(20.dp).clip(RoundedCornerShape(6.dp)).background(Brush.linearGradient(listOf(IOS.Pink, IOS.Orange))))
            Spacer(Modifier.width(54.dp))
            Text("2:41", color = IOS.Green, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.height(14.dp))
        Text("Dynamic Island", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Text("Live Activities for Android", color = Color.White.copy(alpha = 0.85f), fontSize = 15.sp)
    }
}

@Composable
private fun Setup(tick: Int) {
    val ctx = LocalContext.current
    @Suppress("UNUSED_EXPRESSION") tick
    var permTick by remember { mutableIntStateOf(0) }
    val a11y = IslandAccessibilityService.isRunning()
    val listener = NotificationManagerCompat.getEnabledListenerPackages(ctx).contains(ctx.packageName)
    val phone = remember(tick, permTick) { PHONE_PERMS.all { granted(ctx, it) } }
    val bt = remember(tick, permTick) { granted(ctx, Manifest.permission.BLUETOOTH_CONNECT) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        permTick++
        IslandAccessibilityService.onPermissionsChanged()
    }
    val c = LocalIos.current
    fun status(on: Boolean) = if (on) "On" else "Off"
    Section(
        "Setup",
        "On Android 13 and later, if a switch is greyed out in Settings, open App Info → ⋮ → Allow restricted settings first.",
    ) {
        ListRow("Island Overlay", Icons.Rounded.Accessibility, IOS.Blue, value = status(a11y), valueColor = if (a11y) c.green else null, chevron = true,
            onClick = { ctx.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) })
        ListRow("Music & Notifications", Icons.Rounded.Notifications, IOS.Red, value = status(listener), valueColor = if (listener) c.green else null, chevron = true,
            onClick = { ctx.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) })
        ListRow("Calls", Icons.Rounded.Call, IOS.CallGreen, value = status(phone), valueColor = if (phone) c.green else null, chevron = true,
            onClick = { launcher.launch(PHONE_PERMS) })
        ListRow("Bluetooth", Icons.Rounded.Bluetooth, IOS.BtBlue, subtitle = "Headphones battery, Bluetooth on/off", value = status(bt), valueColor = if (bt) c.green else null, chevron = true,
            onClick = { launcher.launch(arrayOf(Manifest.permission.BLUETOOTH_CONNECT)) })
        ListRow("App Info", Icons.Rounded.Info, IOS.Gray, chevron = true, last = true,
            onClick = { ctx.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${ctx.packageName}"))) })
    }
}

private fun LazyListScope.appearance() {
    item {
        val cfg by Prefs.config.collectAsState()
        Section(footer = "Colour gives every activity its own tint, glow and border, like iOS Live Activities.") {
            ToggleRow("Show Island", cfg.enabled, Icons.Rounded.Visibility, IOS.Blue) { Prefs.putBoolean("enabled", it) }
            ToggleRow("Colourful Activities", cfg.colorful, Icons.Rounded.Palette, IOS.Pink) { Prefs.putBoolean("colorful", it) }
            ToggleRow("Animated Equalizer", cfg.animatedEqualizer, Icons.Rounded.GraphicEq, IOS.Orange) { Prefs.putBoolean("animated_eq", it) }
            ToggleRow("Hide in Landscape", cfg.hideInLandscape, Icons.Rounded.ScreenRotation, IOS.Teal) { Prefs.putBoolean("hide_landscape", it) }
            ToggleRow("Hide When Idle", cfg.hideWhenIdle, Icons.Rounded.Visibility, IOS.Gray, subtitle = "Shrinks into the camera after 7 s with nothing to show") { Prefs.putBoolean("hide_idle", it) }
            ToggleRow("Auto-Collapse", cfg.autoCollapse, Icons.Rounded.Timer, IOS.Indigo, subtitle = "Expanded island closes after 7 s untouched", last = true) { Prefs.putBoolean("auto_collapse", it) }
        }
    }
    item {
        val cfg by Prefs.config.collectAsState()
        Section("Size & Position", "The island centres on your front camera. Changes apply live.") {
            SliderRow("Width", cfg.widthDp, 80f..140f) { Prefs.putFloat("width", it) }
            SliderRow("Height", cfg.heightDp, 28f..44f) { Prefs.putFloat("height", it) }
            SliderRow("Vertical Offset", cfg.offsetYDp, -20f..20f) { Prefs.putFloat("offset_y", it) }
            SliderRow("Horizontal Offset", cfg.offsetXDp, -40f..40f) { Prefs.putFloat("offset_x", it) }
            ListRow("Reset to Defaults", titleColor = LocalIos.current.red, last = true, onClick = {
                Prefs.putFloat("width", Spec.ISLAND_W); Prefs.putFloat("height", Spec.ISLAND_H)
                Prefs.putFloat("offset_y", 0f); Prefs.putFloat("offset_x", 0f)
            })
        }
    }
}

private data class Act(val title: String, val key: String, val icon: androidx.compose.ui.graphics.vector.ImageVector, val color: Color, val get: (Config) -> Boolean)

private val ACTIVITY_GROUPS = listOf(
    "Media & Calls" to listOf(
        Act("Music", "music", Icons.Rounded.MusicNote, IOS.Pink) { it.music },
        Act("Calls", "calls", Icons.Rounded.Call, IOS.CallGreen) { it.calls },
        Act("Notifications", "notifications", Icons.Rounded.NotificationsActive, IOS.Red) { it.notifications },
    ),
    "Clock" to listOf(
        Act("Timer", "timer", Icons.Rounded.HourglassTop, IOS.Orange) { it.timer },
        Act("Stopwatch", "stopwatch", Icons.Rounded.Timer, IOS.StopwatchOrange) { it.stopwatch },
    ),
    "Recording" to listOf(
        Act("Voice Recorder", "voice_recorder", Icons.Rounded.Mic, IOS.Red) { it.voiceRecorder },
        Act("Screen Recorder", "screen_recorder", Icons.Rounded.Videocam, IOS.Red) { it.screenRecorder },
    ),
    "Live" to listOf(
        Act("Maps Navigation", "maps", Icons.Rounded.Navigation, IOS.Blue) { it.maps },
        Act("Ride & Delivery", "ride_delivery", Icons.Rounded.DirectionsCar, IOS.Green) { it.rideDelivery },
        Act("Downloads", "downloads", Icons.Rounded.Download, IOS.Blue) { it.downloads },
        Act("Quick Share", "airdrop", Icons.Rounded.Share, IOS.Cyan) { it.airdrop },
        Act("Siri & Gemini", "assistant", Icons.Rounded.AutoAwesome, IOS.Purple) { it.assistant },
        Act("HyperOS Super Island", "super_island_activities", Icons.Rounded.Widgets, IOS.Orange) { it.superIslandActivities },
    ),
    "Connectivity" to listOf(
        Act("Headphones", "headphones", Icons.Rounded.Headphones, IOS.Cyan) { it.headphones },
        Act("Wi-Fi", "wifi", Icons.Rounded.Wifi, IOS.WifiBlue) { it.wifi },
        Act("Bluetooth", "bluetooth", Icons.Rounded.Bluetooth, IOS.BtBlue) { it.bluetooth },
        Act("Personal Hotspot", "hotspot", Icons.Rounded.WifiTethering, IOS.Green) { it.hotspot },
        Act("VPN", "vpn", Icons.Rounded.VpnLock, IOS.Blue) { it.vpn },
        Act("Wireless Debugging", "adb", Icons.Rounded.Code, IOS.Mint) { it.adb },
    ),
    "Battery" to listOf(
        Act("Charging", "charging", Icons.Rounded.Bolt, IOS.CallGreen) { it.charging },
        Act("Low Battery", "low_battery", Icons.Rounded.BatteryAlert, IOS.BatteryRed) { it.lowBattery },
    ),
    "Sound & Focus" to listOf(
        Act("Ring / Silent", "ringer", Icons.Rounded.NotificationsOff, IOS.Orange) { it.ringer },
        Act("Do Not Disturb", "dnd", Icons.Rounded.DarkMode, IOS.DndPurple) { it.dnd },
        Act("Flashlight", "flashlight", Icons.Rounded.FlashlightOn, IOS.Yellow) { it.flashlight },
    ),
    "Lock Screen" to listOf(
        Act("Lock & Unlock", "lock", Icons.Rounded.Lock, IOS.Gray) { it.lock },
        Act("Face ID Animation", "face_id", Icons.Rounded.Face, IOS.FaceGreen) { it.faceId },
    ),
)

private fun LazyListScope.activities() {
    ACTIVITY_GROUPS.forEach { (header, acts) ->
        item(header) {
            val cfg by Prefs.config.collectAsState()
            val footer = when (header) {
                "Clock" -> "From your clock app's notification, or Liquid Clock through the island API."
                "Live" -> "Read from ongoing notifications. HyperOS Super Island activities (taxi, delivery, pickup codes…) are shown in Island's style. Siri & Gemini appear while an assistant is on screen."
                "Lock Screen" -> "Face ID plays the scan when the screen wakes on a secure lock screen, then unlocks or shakes."
                else -> null
            }
            Section(header, footer) {
                acts.forEachIndexed { i, a ->
                    ToggleRow(a.title, a.get(cfg), a.icon, a.color, last = i == acts.lastIndex) { Prefs.putBoolean(a.key, it) }
                }
            }
        }
    }
}

private fun LazyListScope.root() {
    item {
        val ctx = LocalContext.current
        val cfg by Prefs.config.collectAsState()
        val scope = rememberCoroutineScope()
        var state by remember { mutableStateOf(if (Prefs.raw.getBoolean("root_ok", false)) "granted" else "unknown") }
        val c = LocalIos.current
        val canBlock = state == "granted" || PopupBlocker.canWriteDirectly(ctx)
        Section(
            footer = "Root lets the island block system popups, toggle Low Power Mode from the low-battery card, and start the outgoing-call timer exactly when the other person answers.",
        ) {
            ListRow(
                "Root Access", Icons.Rounded.Security, IOS.Red,
                subtitle = when (state) {
                    "granted" -> "Granted"; "denied" -> "Not available"; "checking" -> "Waiting for your root manager…"; else -> "Not checked"
                },
                last = true,
            ) {
                if (state == "checking") CircularProgressIndicator(Modifier.size(22.dp), color = c.tint, strokeWidth = 2.dp)
                else Capsule(if (state == "granted") "Recheck" else "Check") {
                    state = "checking"
                    scope.launch {
                        val ok = withContext(Dispatchers.IO) { RootShell.check().also { if (it) PopupBlocker.grantWithRoot(ctx) } }
                        Prefs.raw.edit().putBoolean("root_ok", ok).apply()
                        state = if (ok) "granted" else "denied"
                    }
                }
            }
        }
        Section(
            "Notifications",
            "Turns off Android's heads-up popups while the island runs, so notifications only appear in the island. Your setting comes back when you turn this off or stop the island.",
        ) {
            ToggleRow("Block System Popups", cfg.blockSystemPopups, Icons.Rounded.NotificationsOff, IOS.Orange, enabled = canBlock, last = true) {
                Prefs.putBoolean("block_popups", it)
            }
        }
        val moduleActive = com.gr4nt.island.xposed.XposedStatus.active
        var restarting by remember { mutableStateOf(false) }
        Section(
            "HyperOS Super Island",
            if (moduleActive) "Super Island stays running but invisible, and its activities show in Island instead, so the two never overlap. " +
                "It comes back by itself whenever Island isn't running. Restart System UI once after enabling the module in LSPosed."
            else "Enable Island in LSPosed, tick System UI and Island in its scope, then restart System UI (or reboot) and come back here.",
        ) {
            ListRow(
                "LSPosed Module", Icons.Rounded.Extension, IOS.Indigo,
                value = if (moduleActive) "Active" else "Not active",
                valueColor = if (moduleActive) c.green else null,
            )
            ToggleRow("Replace Super Island", cfg.replaceSuperIsland, Icons.Rounded.Widgets, IOS.Orange, enabled = moduleActive) {
                Prefs.putBoolean("replace_super_island", it)
                com.gr4nt.island.bridge.SuperIslandBridge.notify(ctx)
            }
            ListRow(
                if (restarting) "Restarting System UI…" else "Restart System UI", Icons.Rounded.RestartAlt, IOS.Red,
                titleColor = c.red, enabled = state == "granted" && !restarting, last = true,
                onClick = {
                    restarting = true
                    scope.launch {
                        withContext(Dispatchers.IO) { RootShell.run("pkill -f com.android.systemui || killall com.android.systemui") }
                        kotlinx.coroutines.delay(3_000)
                        restarting = false
                    }
                },
            )
        }
    }
}

private fun LazyListScope.tryIt() {
    item {
        Section(footer = "Shows each activity on the island. Ongoing ones clear after 12 seconds.") {
            Demos.all.forEachIndexed { i, (name, run) ->
                ListRow(name, last = i == Demos.all.lastIndex, value = "Show", valueColor = LocalIos.current.tint, onClick = run)
            }
        }
    }
}

/** Home page followed by Live Activities, for screenshot tests. */
@Composable
fun SettingsPreview() {
    androidx.compose.foundation.lazy.LazyColumn(Modifier.fillMaxSize()) {
        item { Spacer(Modifier.height(20.dp)) }
        item { LargeTitle("Island") }
        home(0) {}
        item { LargeTitle("Live Activities") }
        activities()
    }
}

private fun granted(ctx: Context, p: String) = ctx.checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED

private object BuildConfigLite { const val VERSION = "1.4.0" }
