package com.ilha.dinamica.overlay

import androidx.compose.ui.unit.IntSize
import com.ilha.dinamica.data.IslandAction
import com.ilha.dinamica.data.IslandContent
import com.ilha.dinamica.data.IslandNotification
import com.ilha.dinamica.data.LiveItem

sealed interface MediaCommand {
    data object PlayPause : MediaCommand
    data object Next : MediaCommand
    data object Previous : MediaCommand
    data class Seek(val positionMs: Long) : MediaCommand
}

/** Eventos que a interface da ilha envia para quem a hospeda. */
interface IslandHost {
    fun onTap(content: IslandContent) = Unit
    fun onLongPress(content: IslandContent) = Unit
    fun onSwipe(content: IslandContent, up: Boolean) = Unit
    fun onSecondaryTap(item: LiveItem) = Unit
    fun onOutsideTap() = Unit
    fun onInteraction() = Unit
    fun onAction(notification: IslandNotification, action: IslandAction) = Unit
    fun onMedia(item: LiveItem, command: MediaCommand) = Unit
    fun onIslandSize(size: IntSize) = Unit
    fun onAnimating(running: Boolean) = Unit
}

/** Usado na pré-visualização dentro do app. */
object NoOpIslandHost : IslandHost
