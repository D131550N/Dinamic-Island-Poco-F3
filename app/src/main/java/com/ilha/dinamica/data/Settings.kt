package com.ilha.dinamica.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class PopupStyle { CARD, PILL }

/** Todas as opções do app. Valores 0 em tamanhos/posições significam "automático". */
data class IslandSettings(
    val enabled: Boolean = true,
    val showNotifications: Boolean = true,
    val showMedia: Boolean = true,
    val showCalls: Boolean = true,
    val showTimers: Boolean = true,
    val showNavigation: Boolean = true,
    val showProgress: Boolean = true,
    val showCharging: Boolean = true,
    val popupStyle: PopupStyle = PopupStyle.CARD,
    val popupDurationMs: Int = 4500,
    val heightDp: Float = 0f,
    val offsetYDp: Float = 0f,
    val offsetXDp: Float = 0f,
    val compactWidthDp: Float = 0f,
    val idlePill: Boolean = false,
    val haptics: Boolean = true,
    val coloredVisualizer: Boolean = true,
    val hideInFullscreen: Boolean = true,
    val hideInLandscape: Boolean = true,
    val showOnLockscreen: Boolean = false,
    val hideSensitiveOnLock: Boolean = true,
    val onlyAlerting: Boolean = true,
    val respectDnd: Boolean = true,
    val hideForegroundApp: Boolean = true,
    val dismissOriginal: Boolean = false,
    val excludedPackages: Set<String> = DEFAULT_EXCLUDED,
) {
    companion object {
        val DEFAULT_EXCLUDED: Set<String> = setOf("android", "com.android.systemui")
    }
}

object Keys {
    const val ENABLED = "enabled"
    const val SHOW_NOTIFICATIONS = "show_notifications"
    const val SHOW_MEDIA = "show_media"
    const val SHOW_CALLS = "show_calls"
    const val SHOW_TIMERS = "show_timers"
    const val SHOW_NAVIGATION = "show_navigation"
    const val SHOW_PROGRESS = "show_progress"
    const val SHOW_CHARGING = "show_charging"
    const val POPUP_STYLE = "popup_style"
    const val POPUP_DURATION = "popup_duration_ms"
    const val HEIGHT = "height_dp"
    const val OFFSET_Y = "offset_y_dp"
    const val OFFSET_X = "offset_x_dp"
    const val COMPACT_WIDTH = "compact_width_dp"
    const val IDLE_PILL = "idle_pill"
    const val HAPTICS = "haptics"
    const val COLORED_VISUALIZER = "colored_visualizer"
    const val HIDE_FULLSCREEN = "hide_fullscreen"
    const val HIDE_LANDSCAPE = "hide_landscape"
    const val SHOW_LOCKSCREEN = "show_lockscreen"
    const val HIDE_SENSITIVE_LOCK = "hide_sensitive_lock"
    const val ONLY_ALERTING = "only_alerting"
    const val RESPECT_DND = "respect_dnd"
    const val HIDE_FOREGROUND_APP = "hide_foreground_app"
    const val DISMISS_ORIGINAL = "dismiss_original"
    const val EXCLUDED = "excluded_packages"
}

class Prefs(context: Context) {
    private val sp: SharedPreferences =
        context.getSharedPreferences("island_settings", Context.MODE_PRIVATE)

    private val _state = MutableStateFlow(read())
    val state: StateFlow<IslandSettings> = _state.asStateFlow()
    val current: IslandSettings get() = _state.value

    // Referência forte: o SharedPreferences guarda listeners de forma fraca.
    private val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
        _state.value = read()
    }

    init {
        sp.registerOnSharedPreferenceChangeListener(listener)
    }

    fun set(key: String, value: Boolean) = sp.edit().putBoolean(key, value).apply()
    fun set(key: String, value: Float) = sp.edit().putFloat(key, value).apply()
    fun set(key: String, value: Int) = sp.edit().putInt(key, value).apply()
    fun set(key: String, value: String) = sp.edit().putString(key, value).apply()

    fun setExcluded(pkg: String, excluded: Boolean) {
        val set = current.excludedPackages.toMutableSet()
        if (excluded) set.add(pkg) else set.remove(pkg)
        sp.edit().putStringSet(Keys.EXCLUDED, set).apply()
    }

    fun setAllExcluded(packages: Collection<String>, excluded: Boolean) {
        val set = current.excludedPackages.toMutableSet()
        if (excluded) set.addAll(packages) else set.removeAll(packages.toSet())
        sp.edit().putStringSet(Keys.EXCLUDED, set).apply()
    }

    fun resetGeometry() {
        sp.edit()
            .remove(Keys.HEIGHT)
            .remove(Keys.OFFSET_Y)
            .remove(Keys.OFFSET_X)
            .remove(Keys.COMPACT_WIDTH)
            .apply()
    }

    private fun read(): IslandSettings {
        val d = IslandSettings()
        return IslandSettings(
            enabled = sp.getBoolean(Keys.ENABLED, d.enabled),
            showNotifications = sp.getBoolean(Keys.SHOW_NOTIFICATIONS, d.showNotifications),
            showMedia = sp.getBoolean(Keys.SHOW_MEDIA, d.showMedia),
            showCalls = sp.getBoolean(Keys.SHOW_CALLS, d.showCalls),
            showTimers = sp.getBoolean(Keys.SHOW_TIMERS, d.showTimers),
            showNavigation = sp.getBoolean(Keys.SHOW_NAVIGATION, d.showNavigation),
            showProgress = sp.getBoolean(Keys.SHOW_PROGRESS, d.showProgress),
            showCharging = sp.getBoolean(Keys.SHOW_CHARGING, d.showCharging),
            popupStyle = runCatching {
                PopupStyle.valueOf(sp.getString(Keys.POPUP_STYLE, d.popupStyle.name)!!)
            }.getOrDefault(d.popupStyle),
            popupDurationMs = sp.getInt(Keys.POPUP_DURATION, d.popupDurationMs),
            heightDp = sp.getFloat(Keys.HEIGHT, d.heightDp),
            offsetYDp = sp.getFloat(Keys.OFFSET_Y, d.offsetYDp),
            offsetXDp = sp.getFloat(Keys.OFFSET_X, d.offsetXDp),
            compactWidthDp = sp.getFloat(Keys.COMPACT_WIDTH, d.compactWidthDp),
            idlePill = sp.getBoolean(Keys.IDLE_PILL, d.idlePill),
            haptics = sp.getBoolean(Keys.HAPTICS, d.haptics),
            coloredVisualizer = sp.getBoolean(Keys.COLORED_VISUALIZER, d.coloredVisualizer),
            hideInFullscreen = sp.getBoolean(Keys.HIDE_FULLSCREEN, d.hideInFullscreen),
            hideInLandscape = sp.getBoolean(Keys.HIDE_LANDSCAPE, d.hideInLandscape),
            showOnLockscreen = sp.getBoolean(Keys.SHOW_LOCKSCREEN, d.showOnLockscreen),
            hideSensitiveOnLock = sp.getBoolean(Keys.HIDE_SENSITIVE_LOCK, d.hideSensitiveOnLock),
            onlyAlerting = sp.getBoolean(Keys.ONLY_ALERTING, d.onlyAlerting),
            respectDnd = sp.getBoolean(Keys.RESPECT_DND, d.respectDnd),
            hideForegroundApp = sp.getBoolean(Keys.HIDE_FOREGROUND_APP, d.hideForegroundApp),
            dismissOriginal = sp.getBoolean(Keys.DISMISS_ORIGINAL, d.dismissOriginal),
            excludedPackages = sp.getStringSet(Keys.EXCLUDED, null)?.toSet() ?: d.excludedPackages,
        )
    }
}
