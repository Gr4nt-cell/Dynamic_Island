package com.gr4nt.island

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import com.gr4nt.island.core.CallInfo
import com.gr4nt.island.core.Island
import com.gr4nt.island.core.Kind
import com.gr4nt.island.core.Prefs
import com.gr4nt.island.ui.IslandActions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config as RConfig
import org.robolectric.annotation.GraphicsMode

/** Buttons in the expanded island must fire on a quick tap and on a slow press, without the island reacting underneath. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@RConfig(sdk = [34], qualifiers = "w420dp-h2400dp-xhdpi")
class ButtonTouchTest {
    @get:Rule val rule = createComposeRule()

    private val log = mutableListOf<String>()
    private val actions = object : IslandActions {
        override fun answer() { log += "answer" }
        override fun hangUp() { log += "hangUp" }
        override fun mute(on: Boolean) { log += "mute:$on" }
        override fun speaker(on: Boolean) { log += "speaker:$on" }
        override fun media(token: android.media.session.MediaSession.Token, action: String) { log += action }
        override fun open(intent: android.app.PendingIntent?) { log += "open" }
        override fun openApp(pkg: String?) { log += "openApp" }
        override fun openSettings(action: String) { log += "settings" }
        override fun showCall() { log += "showCall" }
        override fun lowPower(on: Boolean) {}
        override fun canToggleLowPower() = false
        override fun isLowPower() = false
    }

    private fun showActiveCall() {
        Prefs.init(androidx.test.core.app.ApplicationProvider.getApplicationContext())
        Kind.entries.forEach { Island.set(it, null) }
        Island.dismiss()
        rule.setContent {
            Box(Modifier.size(420.dp, 260.dp).background(Color.Gray)) {
                com.gr4nt.island.ui.IslandRoot(
                    screenOn = kotlinx.coroutines.flow.MutableStateFlow(true),
                    maxWidthDp = { 392f }, onSettled = {}, actions = actions,
                )
            }
        }
        Island.set(Kind.CALL, CallInfo(true, false, null, "Kwame", System.currentTimeMillis() - 60_000))
        Island.expand()
        rule.mainClock.advanceTimeBy(1_500)
        rule.waitForIdle()
    }

    @Test fun quickTapFires() {
        showActiveCall()
        rule.onNodeWithContentDescription("Microphone").performTouchInput { down(center); advanceEventTime(60); up() }
        rule.waitForIdle()
        assertEquals(listOf("mute:true"), log)
    }

    @Test fun slowPressStillFiresAndKeepsIslandOpen() {
        showActiveCall()
        // Held past the long-press timeout: used to collapse the island instead of pressing the button.
        rule.onNodeWithContentDescription("Speaker").performTouchInput { longClick(center, 900) }
        rule.waitForIdle()
        assertEquals(listOf("speaker:true"), log)
        assertTrue("island collapsed under a held button", Island.state.value.isExpanded())
    }

    @Test fun tapNearEdgeFires() {
        showActiveCall()
        // Pressing shrinks the button; a touch near its edge must still count.
        rule.onNodeWithContentDescription("End Call").performTouchInput {
            val p = androidx.compose.ui.geometry.Offset(width * 0.95f, height * 0.5f)
            down(p); advanceEventTime(250); up()
        }
        rule.waitForIdle()
        assertEquals(listOf("hangUp"), log)
    }
}
