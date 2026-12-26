package com.auramusic.music.desktop

import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowState
import androidx.compose.ui.window.application
import com.auramusic.music.desktop.connect.AuraConnectServer
import com.auramusic.music.desktop.ui.AuraMusicDesktopApp
import com.auramusic.music.desktop.ui.DesktopSystemTray
import java.awt.Dimension

fun main() = application {
    var isVisible by remember { mutableStateOf(true) }

    DisposableEffect(Unit) {
        AuraConnectServer.start()
        DesktopSystemTray.install(
            onShowWindow = { isVisible = true },
            onQuit = {
                AuraConnectServer.stop()
                DesktopSystemTray.uninstall()
                exitApplication()
            },
        )
        onDispose {
            AuraConnectServer.stop()
            DesktopSystemTray.uninstall()
        }
    }

    Window(
        onCloseRequest = {
            AuraConnectServer.stop()
            DesktopSystemTray.uninstall()
            exitApplication()
        },
        visible = isVisible,
        title = "AuraMusic Desktop",
        state = WindowState(width = 1280.dp, height = 820.dp),
    ) {
        window.minimumSize = Dimension(960, 600)
        AuraMusicDesktopApp()
    }
}
