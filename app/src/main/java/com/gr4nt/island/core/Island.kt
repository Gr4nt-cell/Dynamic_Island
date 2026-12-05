package com.gr4nt.island.core

import android.os.Handler
import android.os.Looper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update

data class Snapshot(
    val ongoing: Map<Kind, OngoingEvent> = emptyMap(),
    val transient: TransientEvent? = null,
    /** User asked for the expanded view of the primary event. */
    val userExpanded: Boolean = false,
    /**
     * Stack order the user chose by swiping or tapping a circle. Kinds not listed fall back to
     * priority order after the listed ones.
     */
    val stackOrder: List<Kind> = emptyList(),
    /** Nothing to show for a while: the island has shrunk into the camera. */
    val idleHidden: Boolean = false,
) {
    val call get() = ongoing[Kind.CALL] as CallInfo?
    val music get() = ongoing[Kind.MUSIC] as MusicInfo?
    val torch get() = ongoing[Kind.TORCH] as TorchInfo?

    /** The activity stack, front first. A ringing call always wins. */
    fun ordered(): List<OngoingEvent> {
        val list = ongoing.values.sortedBy { e ->
            val i = stackOrder.indexOf(e.kind)
            if (i >= 0) i else 100 + e.kind.ordinal
        }.toMutableList()
        call?.takeIf { it.ringing }?.let { list.remove(it); list.add(0, it) }
        return list
    }

    fun primary(): IslandEvent? = transient ?: ordered().firstOrNull()

    /** Right detached circle. */
    fun secondary(): IslandEvent? {
        val o = ordered()
        return if (transient != null) o.getOrNull(0) else o.getOrNull(1)
    }

    /** Left detached circle (third activity, like iOS when supported). */
    fun tertiary(): IslandEvent? {
        val o = ordered()
        return if (transient != null) o.getOrNull(1) else o.getOrNull(2)
    }

    /** Activities beyond the three on screen (shown as a stack behind the right circle). */
    fun hiddenCount(): Int = (ordered().size - if (transient != null) 2 else 3).coerceAtLeast(0)

    fun isExpanded(): Boolean {
        val p = primary() ?: return false
        if (p.expandedSize() == null) return false
        return when {
            p is CallInfo && p.ringing -> true
            p is TransientEvent && p.autoExpand -> true
            else -> userExpanded
        }
    }
}

/** Single source of truth shared by the overlay service, the listener and the settings screen. */
object Island {
    private val _state = MutableStateFlow(Snapshot())
    val state: StateFlow<Snapshot> get() = _state
    private val main = Handler(Looper.getMainLooper())

    fun set(kind: Kind, event: OngoingEvent?) = _state.update {
        val map = it.ongoing.toMutableMap()
        if (event == null) map.remove(kind) else map[kind] = event
        val primaryGone = event == null && (it.primary() as? OngoingEvent)?.kind == kind
        val isNew = event != null && !it.ongoing.containsKey(kind)
        it.copy(
            ongoing = map,
            userExpanded = if (primaryGone) false else it.userExpanded,
            stackOrder = if (event == null) it.stackOrder - kind else it.stackOrder,
            idleHidden = if (isNew) false else it.idleHidden,
        )
    }

    fun get(kind: Kind): OngoingEvent? = _state.value.ongoing[kind]

    fun setCall(call: CallInfo?) = set(Kind.CALL, call)
    fun updateCall(f: (CallInfo) -> CallInfo) = _state.value.call?.let { set(Kind.CALL, f(it)) }
    fun setMusic(music: MusicInfo?) = set(Kind.MUSIC, music)
    fun setTorch(torch: TorchInfo?) = set(Kind.TORCH, torch)

    /** Transients whose timeout is paused (a notification being replied to). */
    private val held = mutableSetOf<Long>()

    fun hold(id: Long) { held += id }

    /** Resume the timeout of a held transient; it closes [afterMs] later. */
    fun release(id: Long, afterMs: Long = Spec.NOTE_TIMEOUT_MS) {
        held -= id
        main.postDelayed({ dismiss(id) }, afterMs)
    }

    fun isHeld(id: Long?) = id != null && id in held

    fun show(event: TransientEvent) {
        if (isHeld(_state.value.transient?.id)) return  // don't knock away a reply being typed
        _state.update { it.copy(transient = event, userExpanded = false, idleHidden = false) }
        main.postDelayed({ dismiss(event.id) }, event.durationMs)
    }

    /** Swap the current transient for a new state of the same event (e.g. Face ID scanning → unlocked). */
    fun replace(event: TransientEvent, restartTimeout: Boolean = true) {
        _state.update { it.copy(transient = event) }
        if (restartTimeout) main.postDelayed({ dismiss(event.id) }, event.durationMs)
    }

    fun dismiss(id: Long? = null) = _state.update {
        if (it.transient == null || (id != null && it.transient.id != id) || it.transient.id in held) it
        else it.copy(transient = null, userExpanded = false)
    }

    fun expand() = _state.update { it.copy(userExpanded = true) }

    fun collapse() = _state.update {
        val t = it.transient
        if (t != null && t.id in held) it
        else if (t != null && t.autoExpand) it.copy(transient = null, userExpanded = false)
        else it.copy(userExpanded = false)
    }

    /** Rotate the stack: +1 brings the next activity to the front, -1 the previous one. */
    fun cycle(direction: Int) = _state.update { s ->
        val kinds = s.ordered().map { it.kind }
        if (kinds.size < 2 || s.call?.ringing == true) return@update s
        val rotated = if (direction > 0) kinds.drop(1) + kinds.first() else listOf(kinds.last()) + kinds.dropLast(1)
        s.copy(stackOrder = rotated, userExpanded = false)
    }

    /** Bring one activity to the front (tap on a circle). */
    fun bringToFront(kind: Kind, expand: Boolean = false) = _state.update { s ->
        val kinds = s.ordered().map { it.kind }
        if (kind !in kinds) return@update s
        s.copy(stackOrder = listOf(kind) + (kinds - kind), userExpanded = expand, transient = null)
    }

    fun setIdleHidden(hidden: Boolean) = _state.update { if (it.idleHidden == hidden) it else it.copy(idleHidden = hidden) }

    fun hiddenReset() = _state.update { it.copy(userExpanded = false) }
}
