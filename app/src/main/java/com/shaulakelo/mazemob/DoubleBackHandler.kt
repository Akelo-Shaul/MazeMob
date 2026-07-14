package com.shaulakelo.mazemob

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay

/**
 * Requires two back presses to leave: the first press silently "arms" a short
 * window, and only a second press within [windowMillis] invokes [onExit]. If the
 * window lapses the gate re-arms. Renders nothing — no toast, dialog or scaffold.
 */
@Composable
fun DoubleBackHandler(windowMillis: Long = 2_000L, onExit: () -> Unit) {
    var armed by remember { mutableStateOf(false) }

    LaunchedEffect(armed) {
        if (armed) {
            delay(windowMillis)
            armed = false
        }
    }

    BackHandler(enabled = true) {
        if (armed) onExit() else armed = true
    }
}