package com.pulse.desktop

import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.pulse.app.PulseApp

fun main() = application {
    Window(
        onCloseRequest = ::exitApplication,
        title = "Pulse",
        state = rememberWindowState(width = 430.dp, height = 840.dp)
    ) {
        PulseApp()
    }
}
