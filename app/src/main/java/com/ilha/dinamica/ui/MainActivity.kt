package com.ilha.dinamica.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ilha.dinamica.data.IslandHub
import com.ilha.dinamica.overlay.OverlayCoordinator
import com.ilha.dinamica.ui.screens.AppearanceScreen
import com.ilha.dinamica.ui.screens.AppsScreen
import com.ilha.dinamica.ui.screens.BehaviorScreen
import com.ilha.dinamica.ui.screens.HomeScreen
import com.ilha.dinamica.ui.screens.PermissionsScreen
import com.ilha.dinamica.ui.screens.TipsScreen
import com.ilha.dinamica.ui.theme.IslandTheme
import com.ilha.dinamica.util.SystemIntents

enum class Screen { HOME, PERMISSIONS, APPEARANCE, BEHAVIOR, APPS, TIPS }

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            IslandTheme {
                SettingsApp()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        OverlayCoordinator.refresh()
    }
}

@Composable
private fun SettingsApp() {
    val ctx = LocalContext.current
    var screen by rememberSaveable { mutableStateOf(Screen.HOME) }
    var perms by remember { mutableStateOf(SystemIntents.read(ctx)) }
    val a11y by IslandHub.accessibilityConnected.collectAsStateWithLifecycle()
    val listener by IslandHub.listenerConnected.collectAsStateWithLifecycle()

    LifecycleResumeEffect(Unit) {
        perms = SystemIntents.read(ctx)
        onPauseOrDispose { }
    }
    LaunchedEffect(a11y, listener) { perms = SystemIntents.read(ctx) }

    BackHandler(enabled = screen != Screen.HOME) { screen = Screen.HOME }

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        AnimatedContent(
            targetState = screen,
            transitionSpec = {
                if (targetState != Screen.HOME) {
                    (slideInHorizontally(tween(260)) { it / 4 } + fadeIn(tween(220)))
                        .togetherWith(fadeOut(tween(120)))
                } else {
                    (slideInHorizontally(tween(260)) { -it / 4 } + fadeIn(tween(220)))
                        .togetherWith(slideOutHorizontally(tween(200)) { it / 4 } + fadeOut(tween(160)))
                }
            },
            label = "screens",
        ) { current ->
            val back = { screen = Screen.HOME }
            when (current) {
                Screen.HOME -> HomeScreen(perms) { screen = it }
                Screen.PERMISSIONS -> PermissionsScreen(perms, onBack = back)
                Screen.APPEARANCE -> AppearanceScreen(onBack = back)
                Screen.BEHAVIOR -> BehaviorScreen(onBack = back)
                Screen.APPS -> AppsScreen(onBack = back)
                Screen.TIPS -> TipsScreen(onBack = back, onOpenApps = { screen = Screen.APPS })
            }
        }
    }
}
