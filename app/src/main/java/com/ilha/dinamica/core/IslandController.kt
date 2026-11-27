package com.ilha.dinamica.core

import android.os.SystemClock
import com.ilha.dinamica.data.ChargingItem
import com.ilha.dinamica.data.IslandContent
import com.ilha.dinamica.data.IslandHub
import com.ilha.dinamica.data.IslandNotification
import com.ilha.dinamica.data.IslandSettings
import com.ilha.dinamica.data.LiveItem
import com.ilha.dinamica.data.LiveKind
import com.ilha.dinamica.data.MediaItem
import com.ilha.dinamica.data.OngoingItem
import com.ilha.dinamica.data.Prefs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.min

/**
 * Máquina de estados da ilha: junta música, atividades ao vivo, fila de
 * notificações e gestos do usuário e decide o que a ilha mostra.
 */
class IslandController(private val scope: CoroutineScope, private val prefs: Prefs) {

    data class Blockers(
        val screenOff: Boolean = false,
        val locked: Boolean = false,
        val landscape: Boolean = false,
        val fullscreen: Boolean = false,
    )

    private data class PopupState(
        val n: IslandNotification,
        val expanded: Boolean = false,
        val bump: Int = 0,
    )

    private val _content = MutableStateFlow<IslandContent>(IslandContent.Hidden)
    val content: StateFlow<IslandContent> = _content.asStateFlow()

    private val _blockers = MutableStateFlow(Blockers())
    val blockers: StateFlow<Blockers> = _blockers.asStateFlow()

    private val popup = MutableStateFlow<PopupState?>(null)
    private val queue = ArrayDeque<IslandNotification>()
    private val expandedId = MutableStateFlow<String?>(null)
    private val charging = MutableStateFlow<ChargingItem?>(null)
    private val demo = MutableStateFlow<LiveItem?>(null)
    private val minimized = MutableStateFlow<Map<String, String>>(emptyMap())

    private var popupJob: Job? = null
    private var collapseJob: Job? = null
    private var chargingJob: Job? = null
    private var demoJob: Job? = null
    private var mediaExpiryJob: Job? = null
    private var gapPending = false

    init {
        scope.launch {
            merge(
                prefs.state, IslandHub.mediaInfo, IslandHub.liveNotifications, popup,
                expandedId, charging, demo, minimized, _blockers, IslandHub.calibrating,
                IslandHub.foregroundPackage,
            ).collect { recompute() }
        }
    }

    // ---------------------------------------------------------------- estado

    private fun recompute() {
        _content.value = compute()
    }

    private fun compute(): IslandContent {
        val s = prefs.current
        val calibrating = IslandHub.calibrating.value
        if (!s.enabled && !calibrating) return IslandContent.Hidden
        val b = _blockers.value
        if (b.screenOff) return IslandContent.Hidden
        if (b.locked && !s.showOnLockscreen && !calibrating) return IslandContent.Hidden
        if (b.landscape && s.hideInLandscape) return IslandContent.Hidden

        popup.value?.let { p ->
            return IslandContent.Popup(
                notification = p.n,
                expanded = p.expanded,
                hideContent = b.locked && s.hideSensitiveOnLock && !p.n.isDemo,
                bump = p.bump,
            )
        }

        val items = buildItems(s)
        val hasCall = items.any { it is OngoingItem && it.n.liveKind == LiveKind.CALL }
        if (b.fullscreen && s.hideInFullscreen && !hasCall && !calibrating) {
            return IslandContent.Hidden
        }

        expandedId.value?.let { id ->
            val item = items.firstOrNull { it.id == id }
            if (item != null) return IslandContent.Expanded(item)
            scope.launch { if (expandedId.value == id) expandedId.value = null }
        }

        if (items.isNotEmpty()) return IslandContent.Compact(items[0], items.getOrNull(1))
        return if (s.idlePill) IslandContent.Idle else IslandContent.Hidden
    }

    private fun buildItems(s: IslandSettings): List<LiveItem> {
        val list = ArrayList<LiveItem>(4)
        val fg = if (s.hideForegroundApp) IslandHub.foregroundPackage.value else null
        if (IslandHub.calibrating.value) list += MediaItem(DemoData.media(IslandHub.app))
        demo.value?.let { list += it }
        if (s.showCharging) charging.value?.let { list += it }

        val lives = IslandHub.liveNotifications.value.values.filter {
            it.packageName !in s.excludedPackages && it.packageName != fg
        }

        fun ofKind(k: LiveKind) = lives.filter { it.liveKind == k }
            .sortedByDescending { it.postTime }
            .map { OngoingItem(it) }

        if (s.showCalls) list += ofKind(LiveKind.CALL)
        if (s.showNavigation) list += ofKind(LiveKind.NAVIGATION)
        if (s.showTimers) list += ofKind(LiveKind.TIMER)

        val media = IslandHub.mediaInfo.value
        val mediaAllowed = media != null && s.showMedia &&
            media.packageName !in s.excludedPackages && media.packageName != fg
        var pausedMedia: MediaItem? = null
        if (mediaAllowed && media != null) {
            if (media.isPlaying) {
                list += MediaItem(media)
            } else {
                val remaining = PAUSED_KEEP_MS - (SystemClock.elapsedRealtime() - media.lastPlayingAt)
                if (media.lastPlayingAt > 0 && remaining > 0) {
                    pausedMedia = MediaItem(media)
                    mediaExpiryJob?.cancel()
                    mediaExpiryJob = scope.launch { delay(remaining + 100); recompute() }
                }
            }
        }
        if (s.showProgress) list += ofKind(LiveKind.PROGRESS)
        pausedMedia?.let { list += it }

        val mins = minimized.value
        return list.filter { mins[it.id] != it.version }
    }

    // ---------------------------------------------------------------- fila de pop-ups

    fun enqueue(n: IslandNotification) {
        val cur = popup.value
        if (cur != null && cur.n.key == n.key) {
            popup.value = cur.copy(n = n, bump = cur.bump + 1)
            restartPopupTimer()
            return
        }
        val idx = queue.indexOfFirst { it.key == n.key }
        if (idx >= 0) queue[idx] = n else queue.addLast(n)
        while (queue.size > MAX_QUEUE) queue.removeFirst()
        if (cur == null && !gapPending) showNext()
    }

    /** Atualização silenciosa (FLAG_ONLY_ALERT_ONCE): só troca o conteúdo se estiver visível. */
    fun updateIfShowing(n: IslandNotification) {
        val cur = popup.value
        if (cur != null && cur.n.key == n.key) popup.value = cur.copy(n = n)
        val idx = queue.indexOfFirst { it.key == n.key }
        if (idx >= 0) queue[idx] = n
    }

    fun onNotificationRemoved(key: String) {
        queue.removeAll { it.key == key }
        if (popup.value?.n?.key == key) dismissPopup()
    }

    private fun showNext() {
        val next = queue.removeFirstOrNull()
        popup.value = next?.let { PopupState(it) }
        if (next != null) {
            collapseJob?.cancel()
            expandedId.value = null
            restartPopupTimer()
        }
    }

    private fun restartPopupTimer() {
        popupJob?.cancel()
        val p = popup.value ?: return
        val base = prefs.current.popupDurationMs.toLong().coerceIn(1500L, 15000L)
        val duration = when {
            p.expanded -> EXPANDED_POPUP_MS
            queue.size >= 2 -> min(base, 2500L)
            else -> base
        }
        popupJob = scope.launch {
            delay(duration)
            dismissPopup()
        }
    }

    fun dismissPopup() {
        popupJob?.cancel()
        if (popup.value == null) return
        popup.value = null
        if (queue.isNotEmpty()) {
            gapPending = true
            scope.launch {
                delay(POPUP_GAP_MS)
                gapPending = false
                if (popup.value == null) showNext()
            }
        }
    }

    private fun expandPopup() {
        val p = popup.value ?: return
        if (!p.expanded) {
            popup.value = p.copy(expanded = true)
            restartPopupTimer()
        }
    }

    // ---------------------------------------------------------------- gestos

    fun onTap(content: IslandContent) {
        when (content) {
            is IslandContent.Popup -> {
                if (content.hideContent) IslandActions.launchApp(content.notification.packageName)
                else IslandActions.openNotification(content.notification)
                dismissPopup()
            }
            is IslandContent.Compact -> expand(content.primary)
            is IslandContent.Expanded -> {
                IslandActions.openItem(content.item)
                collapse()
            }
            IslandContent.Idle, IslandContent.Hidden -> Unit
        }
    }

    fun onLongPress(content: IslandContent) {
        when (content) {
            is IslandContent.Compact -> IslandActions.openItem(content.primary)
            is IslandContent.Popup -> if (!content.hideContent) expandPopup()
            else -> Unit
        }
    }

    fun onSwipe(content: IslandContent, up: Boolean) {
        when (content) {
            is IslandContent.Popup -> if (up) dismissPopup() else if (!content.hideContent) expandPopup()
            is IslandContent.Expanded -> if (up) collapse() else IslandActions.openNotificationShade()
            is IslandContent.Compact -> if (up) minimize(content.primary) else expand(content.primary)
            IslandContent.Idle, IslandContent.Hidden -> if (!up) IslandActions.openNotificationShade()
        }
    }

    fun onSecondaryTap(item: LiveItem) = expand(item)

    fun onOutsideTouch() {
        if (expandedId.value != null) {
            collapse()
            return
        }
        val p = popup.value
        if (p != null && p.expanded) dismissPopup()
    }

    fun onInteraction() {
        if (popup.value != null) restartPopupTimer()
        if (expandedId.value != null) restartCollapseTimer()
    }

    private fun expand(item: LiveItem) {
        if (item is ChargingItem) {
            charging.value = null
            return
        }
        expandedId.value = item.id
        restartCollapseTimer()
    }

    /** Usado quando chega uma chamada: abre a ilha com Atender/Recusar. */
    fun autoExpand(itemId: String) {
        if (popup.value != null) return
        expandedId.value = itemId
        restartCollapseTimer(INCOMING_CALL_EXPAND_MS)
    }

    fun collapse() {
        collapseJob?.cancel()
        expandedId.value = null
    }

    private fun restartCollapseTimer(timeout: Long = EXPANDED_TIMEOUT_MS) {
        collapseJob?.cancel()
        collapseJob = scope.launch {
            delay(timeout)
            expandedId.value = null
        }
    }

    private fun minimize(item: LiveItem) {
        if (item is ChargingItem) {
            charging.value = null
            return
        }
        minimized.update { it + (item.id to item.version) }
    }

    // ---------------------------------------------------------------- sistema

    fun setScreen(on: Boolean, locked: Boolean) {
        _blockers.update { it.copy(screenOff = !on, locked = locked) }
        if (!on) {
            popupJob?.cancel()
            queue.clear()
            popup.value = null
            collapse()
        }
    }

    fun setLandscape(landscape: Boolean) = _blockers.update { it.copy(landscape = landscape) }

    fun setFullscreen(fullscreen: Boolean) {
        if (_blockers.value.fullscreen != fullscreen) _blockers.update { it.copy(fullscreen = fullscreen) }
    }

    fun onPowerConnected(level: Int) {
        if (!prefs.current.showCharging) return
        charging.value = ChargingItem(level)
        chargingJob?.cancel()
        chargingJob = scope.launch {
            delay(CHARGING_SHOW_MS)
            charging.value = null
        }
    }

    // ---------------------------------------------------------------- demonstrações

    fun showDemoNotification() = enqueue(DemoData.notification(IslandHub.app))

    fun showDemoItem(item: LiveItem, durationMs: Long = DEMO_ITEM_MS) {
        demo.value = item
        demoJob?.cancel()
        demoJob = scope.launch {
            delay(durationMs)
            demo.value = null
        }
    }

    fun toggleDemoPlayback() {
        val d = demo.value as? MediaItem ?: return
        demo.value = MediaItem(d.media.copy(isPlaying = !d.media.isPlaying, lastPlayingAt = SystemClock.elapsedRealtime()))
    }

    fun isDemoMedia(item: LiveItem): Boolean = item is MediaItem && item.media.isDemo

    companion object {
        private const val MAX_QUEUE = 6
        private const val POPUP_GAP_MS = 380L
        private const val EXPANDED_POPUP_MS = 12_000L
        private const val EXPANDED_TIMEOUT_MS = 10_000L
        private const val INCOMING_CALL_EXPAND_MS = 25_000L
        private const val CHARGING_SHOW_MS = 4_000L
        private const val DEMO_ITEM_MS = 12_000L
        const val PAUSED_KEEP_MS = 60_000L
    }
}
