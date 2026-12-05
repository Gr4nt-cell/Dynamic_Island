package com.gr4nt.island

import android.app.Notification
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Icon
import android.os.Bundle
import android.os.Process
import android.service.notification.StatusBarNotification
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import com.gr4nt.island.core.Config
import com.gr4nt.island.core.FocusInfo
import com.gr4nt.island.core.Kind
import com.gr4nt.island.service.NotificationParsers
import com.gr4nt.island.ui.FocusCompact
import com.gr4nt.island.ui.FocusExpanded
import com.gr4nt.island.ui.accentFor
import com.gr4nt.island.ui.islandSurface
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config as RConfig
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@RConfig(sdk = [34], qualifiers = "w420dp-h900dp-xhdpi")
class FocusParserTest {
    @get:Rule val rule = createComposeRule()

    private fun icon(color: Int): Icon {
        val bm = Bitmap.createBitmap(48, 48, Bitmap.Config.ARGB_8888)
        Canvas(bm).drawColor(color)
        return Icon.createWithBitmap(bm)
    }

    /** Xiaomi's documented taxi payload (param_v2 / param_island), with a timer added. */
    private fun taxi(now: Long): StatusBarNotification {
        val json = """
        {"param_v2":{"protocol":1,"business":"taxi","enableFloat":true,"updatable":true,
          "ticker":"Driver arriving","tickerPic":"miui.focus.pic_ticker",
          "param_island":{"islandProperty":1,
            "bigIslandArea":{
              "imageTextInfoLeft":{"type":1,"picInfo":{"type":1,"pic":"miui.focus.pic_car"},
                "textInfo":{"frontTitle":"Driver arriving","title":"Toyota Corolla","content":"GR 1234-24","useHighLight":false}},
              "sameWidthDigitInfo":{"digit":"3","content":"min","timerInfo":{"timerType":-1,"timerWhen":${now + 179_000},"timerTotal":180000,"timerSystemCurrent":$now}},
              "progressTextInfo":{"progressInfo":{"progress":60,"colorReach":"#34C759","colorUnReach":"#333333"}}},
            "smallIslandArea":{"picInfo":{"type":1,"pic":"miui.focus.pic_car"}}}}}
        """.trimIndent()
        val pics = Bundle().apply {
            putParcelable("miui.focus.pic_car", icon(0xFFFFC107.toInt()))
            putParcelable("miui.focus.pic_ticker", icon(0xFF2196F3.toInt()))
        }
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val n = Notification.Builder(ctx, "c").setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("Your ride").setContentText("Driver on the way").setOngoing(true).build()
        n.extras.putString("miui.focus.param", json)
        n.extras.putBundle("miui.focus.pics", pics)
        @Suppress("DEPRECATION")
        return StatusBarNotification("com.example.taxi", "com.example.taxi", 1, null, 0, 0, 0, n, Process.myUserHandle(), now)
    }

    @Test fun parsesSuperIslandPayload() {
        val now = System.currentTimeMillis()
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val parsed = NotificationParsers.parse(ctx, taxi(now), Config())
        assertNotNull(parsed)
        assertEquals(Kind.FOCUS, parsed!!.kind)
        val f = parsed.event as FocusInfo
        assertEquals("Driver arriving", f.frontTitle)
        assertEquals("Toyota Corolla", f.title)
        assertEquals("GR 1234-24", f.content)
        assertEquals("3", f.digit)
        assertNotNull(f.timer); assertTrue(f.timer!!.countDown); assertTrue(f.timer.running)
        assertTrue(f.timer.valueAt(now) in 178_000..179_000)
        assertEquals(0.6f, f.progress!!, 0.001f)
        assertEquals(0xFF34C759.toInt(), f.progressColor)
        assertNotNull(f.leftPic); assertNotNull(f.smallPic)

        rule.setContent {
            Column(Modifier.background(Color(0xFF8E8E93)).padding(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.size(160.dp, 36.dp).clip(RoundedCornerShape(18.dp)).islandSurface(accentFor(f), 0f, false, 18f, 0f, 36f)) {
                    FocusCompact(f, screenOn = false)
                }
                Box(Modifier.size(360.dp, 110.dp).clip(RoundedCornerShape(44.dp)).islandSurface(accentFor(f), 0.42f, true, 44f, 0f, 36f)) {
                    FocusExpanded(f, screenOn = false)
                }
            }
        }
        rule.onRoot().captureRoboImage("build/shots/focus.png")
    }

    @Test fun ignoresNotificationsWithoutFocusParam() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val n = Notification.Builder(ctx, "c").setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle("Hi").build()
        @Suppress("DEPRECATION")
        val sbn = StatusBarNotification("com.example.chat", "com.example.chat", 2, null, 0, 0, 0, n, Process.myUserHandle(), 0L)
        assertEquals(null, NotificationParsers.parse(ctx, sbn, Config()))
    }
}
