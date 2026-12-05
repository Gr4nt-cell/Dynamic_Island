package com.gr4nt.island.service

import android.app.KeyguardManager
import android.app.Notification
import android.app.NotificationManager
import android.content.ComponentName
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.graphics.drawable.toBitmap
import androidx.core.graphics.scale
import com.gr4nt.island.core.DownloadInfo
import com.gr4nt.island.core.Island
import com.gr4nt.island.core.Kind
import com.gr4nt.island.core.MusicInfo
import com.gr4nt.island.core.NoteEvent
import com.gr4nt.island.core.NoteReply
import com.gr4nt.island.core.Prefs
import com.gr4nt.island.core.Spec

/** Music from media sessions, plus notifications that would normally pop up. */
class IslandNotificationService : NotificationListenerService() {

    private val main = Handler(Looper.getMainLooper())
    private var sessions: MediaSessionManager? = null
    private val callbacks = mutableMapOf<MediaController, MediaController.Callback>()
    private var shownPkg: String? = null
    private var pausedSince = 0L
    private var lastArtKey: Any? = null
    private var lastArt: Bitmap? = null
    private var lastNote: Triple<String, String, Long>? = null

    private val sessionsChanged = MediaSessionManager.OnActiveSessionsChangedListener { list -> attach(list.orEmpty()) }
    private val hideMusic = Runnable { Island.setMusic(null); shownPkg = null }

    override fun onListenerConnected() {
        Prefs.init(this)
        instance = this
        val msm = getSystemService(MediaSessionManager::class.java)
        sessions = msm
        val cn = ComponentName(this, IslandNotificationService::class.java)
        runCatching {
            msm.addOnActiveSessionsChangedListener(sessionsChanged, cn, main)
            attach(msm.getActiveSessions(cn))
        }
        // Pick up activities that were already running (timer, navigation, download…).
        runCatching { activeNotifications?.forEach { track(it) } }
    }

    // ---------------- Activities from ongoing notifications ----------------

    /** notification key → card it drives */
    private val tracked = mutableMapOf<String, Kind>()

    /** Returns true if the notification became (or still is) an activity card. */
    private fun track(sbn: StatusBarNotification): Boolean {
        if (sbn.packageName == packageName) return false
        val parsed = NotificationParsers.parse(this, sbn, Prefs.config.value)
        val prev = tracked[sbn.key]
        if (parsed != null) {
            tracked[sbn.key] = parsed.kind
            Island.set(parsed.kind, parsed.event)
            return true
        }
        if (prev != null) untrack(sbn.key, prev, finished = true)
        return false
    }

    private fun untrack(key: String, kind: Kind, finished: Boolean) {
        tracked.remove(key)
        if (tracked.containsValue(kind)) return // another notification still drives this card
        val current = Island.get(kind)
        if (finished && current is DownloadInfo && !current.completed) {
            // Download done: show the green check briefly, like the original's "Completed" state.
            Island.set(kind, current.copy(completed = true, progress = 1f))
            main.postDelayed({ if ((Island.get(kind) as? DownloadInfo)?.completed == true) Island.set(kind, null) }, 2_500)
        } else {
            Island.set(kind, null)
        }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        if (sbn.key == CallScreen.key) CallScreen.clear()
        tracked[sbn.key]?.let { untrack(sbn.key, it, finished = it == Kind.DOWNLOAD) }
    }

    override fun onListenerDisconnected() {
        instance = null
        runCatching { sessions?.removeOnActiveSessionsChangedListener(sessionsChanged) }
        callbacks.forEach { (c, cb) -> c.unregisterCallback(cb) }
        callbacks.clear()
        main.removeCallbacks(hideMusic)
        Island.setMusic(null)
        tracked.values.toSet().forEach { Island.set(it, null) }
        tracked.clear()
    }

    // ---------------- Music ----------------

    private fun attach(list: List<MediaController>) {
        callbacks.forEach { (c, cb) -> c.unregisterCallback(cb) }
        callbacks.clear()
        list.forEach { c ->
            val cb = object : MediaController.Callback() {
                override fun onPlaybackStateChanged(state: PlaybackState?) = publish()
                override fun onMetadataChanged(metadata: MediaMetadata?) = publish()
                override fun onSessionDestroyed() = publish()
            }
            c.registerCallback(cb, main)
            callbacks[c] = cb
        }
        publish()
    }

    private fun publish() {
        if (!Prefs.config.value.music) { Island.setMusic(null); return }
        val controllers = callbacks.keys
        val playing = controllers.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING }
        val c = playing ?: controllers.firstOrNull { it.packageName == shownPkg }
        val meta = c?.metadata
        if (c == null || meta == null) { Island.setMusic(null); shownPkg = null; return }

        val title = meta.getString(MediaMetadata.METADATA_KEY_TITLE).orEmpty()
        if (title.isBlank()) { Island.setMusic(null); return }
        val state = c.playbackState
        val isPlaying = state?.state == PlaybackState.STATE_PLAYING

        main.removeCallbacks(hideMusic)
        if (isPlaying) pausedSince = 0L else {
            if (pausedSince == 0L) pausedSince = SystemClock.elapsedRealtime()
            val left = Spec.MUSIC_TIMEOUT_MS - (SystemClock.elapsedRealtime() - pausedSince)
            if (left <= 0) { hideMusic.run(); return }
            main.postDelayed(hideMusic, left)
        }

        shownPkg = c.packageName
        Island.setMusic(
            MusicInfo(
                pkg = c.packageName,
                title = title,
                artist = meta.getString(MediaMetadata.METADATA_KEY_ARTIST)
                    ?: meta.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST).orEmpty(),
                art = art(meta),
                playing = isPlaying,
                durationMs = meta.getLong(MediaMetadata.METADATA_KEY_DURATION),
                positionMs = state?.position ?: 0L,
                positionAt = state?.lastPositionUpdateTime?.takeIf { it > 0 }
                    ?.let { System.currentTimeMillis() - (SystemClock.elapsedRealtime() - it) }
                    ?: System.currentTimeMillis(),
                speed = state?.playbackSpeed?.takeIf { it > 0f } ?: 1f,
                token = c.sessionToken,
            )
        )
    }

    /** Album art downscaled once per track so we don't hold full-size bitmaps. */
    private fun art(meta: MediaMetadata): Bitmap? {
        val src = meta.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: meta.getBitmap(MediaMetadata.METADATA_KEY_ART)
            ?: meta.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
            ?: return null
        if (src === lastArtKey) return lastArt
        lastArtKey = src
        lastArt = runCatching {
            if (src.width > 256) src.scale(256, (256f * src.height / src.width).toInt().coerceAtLeast(1)) else src
        }.getOrNull()
        return lastArt
    }

    fun controllerFor(pkg: String): MediaController? = callbacks.keys.firstOrNull { it.packageName == pkg }

    // ---------------- Notifications ----------------

    override fun onNotificationPosted(sbn: StatusBarNotification, rankingMap: RankingMap) {
        CallScreen.capture(sbn)
        if (track(sbn)) return
        if (!Prefs.config.value.notifications || sbn.packageName == packageName) return
        val n = sbn.notification
        if (sbn.isOngoing) return
        if (n.flags and (Notification.FLAG_GROUP_SUMMARY or Notification.FLAG_FOREGROUND_SERVICE) != 0) return
        if (n.category in SKIP_CATEGORIES) return
        if (n.extras.containsKey(Notification.EXTRA_MEDIA_SESSION)) return
        // Shown by HyperOS Super Island already (focus / live-update notifications).
        if (NotificationParsers.isSuperIslandContent(sbn)) return

        // Only what would have popped up: high importance and allowed through Do Not Disturb.
        val r = Ranking()
        if (rankingMap.getRanking(sbn.key, r)) {
            if (r.importance < NotificationManager.IMPORTANCE_HIGH) return
            if (!r.matchesInterruptionFilter()) return
        }

        val ex = n.extras
        var title = ex.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        var text = (ex.getCharSequence(Notification.EXTRA_BIG_TEXT) ?: ex.getCharSequence(Notification.EXTRA_TEXT))
            ?.toString().orEmpty()
        if (title.isBlank() && text.isBlank()) return

        // Same notification updated with the same text (or "alert once" updates): don't pop again.
        val now = SystemClock.elapsedRealtime()
        val prev = lastNote
        if (prev != null && prev.first == sbn.key && (prev.second == title + text || n.flags and Notification.FLAG_ONLY_ALERT_ONCE != 0)) return
        lastNote = Triple(sbn.key, title + text, now)

        val app = runCatching {
            packageManager.getApplicationLabel(packageManager.getApplicationInfo(sbn.packageName, 0)).toString()
        }.getOrDefault(sbn.packageName)

        val locked = getSystemService(KeyguardManager::class.java).isKeyguardLocked
        if (locked && n.visibility != Notification.VISIBILITY_PUBLIC) {
            title = app; text = "New notification"
        }

        val appIcon = runCatching { packageManager.getApplicationIcon(sbn.packageName) }.getOrNull()?.toBitmap(96, 96)
        // A sender picture shows as a round avatar with the app icon as a badge (original m5/ej.c).
        val avatar = if (locked) null else runCatching { n.getLargeIcon()?.loadDrawable(this) }.getOrNull()?.toBitmap(96, 96)
        val reply = if (locked) null else replyOf(n)

        Island.show(
            NoteEvent(
                System.nanoTime(), sbn.key, app, title.ifBlank { app }, text,
                icon = avatar ?: appIcon, intent = n.contentIntent,
                badge = if (avatar != null) appIcon else null, reply = reply,
            )
        )
    }

    /** The action that takes typed text (messaging apps' "Reply"), if the notification has one. */
    private fun replyOf(n: Notification): NoteReply? {
        val actions = n.actions ?: return null
        for (a in actions) {
            val input = a.remoteInputs?.firstOrNull { it.allowFreeFormInput } ?: continue
            if (a.actionIntent == null) continue
            return NoteReply(a.actionIntent, input)
        }
        return null
    }

    companion object {
        @Volatile var instance: IslandNotificationService? = null
            private set

        private val SKIP_CATEGORIES = setOf(
            Notification.CATEGORY_CALL,
            Notification.CATEGORY_TRANSPORT,
            Notification.CATEGORY_PROGRESS,
            Notification.CATEGORY_SERVICE,
            Notification.CATEGORY_SYSTEM,
            Notification.CATEGORY_NAVIGATION,
            Notification.CATEGORY_STOPWATCH,
        )
    }
}
