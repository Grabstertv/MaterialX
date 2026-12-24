package com.grabsterstudios.materialx.designsystem

import android.content.Context
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext

/**
 * Android's "Remove animations" is on (D79). Compose already finishes its animations at once then;
 * this is for what isn't one: card morphs, motion blur and GIFs that play by themselves.
 */
val LocalReducedMotion = staticCompositionLocalOf { false }

/**
 * A screen reader explores the screen by touch (TalkBack). Posts are then one stop with actions
 * (D79). Switch and voice access don't count: they need the real buttons.
 */
val LocalScreenReader = staticCompositionLocalOf { false }

@Composable
internal fun rememberReducedMotion(): State<Boolean> {
    val resolver = LocalContext.current.contentResolver
    fun read() = Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    val state = remember { mutableStateOf(read()) }
    DisposableEffect(resolver) {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) { state.value = read() }
        }
        resolver.registerContentObserver(Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE), false, observer)
        state.value = read()
        onDispose { resolver.unregisterContentObserver(observer) }
    }
    return state
}

@Composable
internal fun rememberScreenReader(): State<Boolean> {
    val context = LocalContext.current
    val manager = remember(context) { context.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager }
    val state = remember { mutableStateOf(manager?.isTouchExplorationEnabled == true) }
    DisposableEffect(manager) {
        val listener = AccessibilityManager.TouchExplorationStateChangeListener { state.value = it }
        manager?.addTouchExplorationStateChangeListener(listener)
        onDispose { manager?.removeTouchExplorationStateChangeListener(listener) }
    }
    return state
}
