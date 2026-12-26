package com.auramusic.music.desktop.ui

import com.auramusic.music.desktop.audio.DesktopAudioPlayer
import java.awt.Color
import java.awt.MenuItem
import java.awt.PopupMenu
import java.awt.RenderingHints
import java.awt.SystemTray
import java.awt.TrayIcon
import java.awt.image.BufferedImage

/**
 * Native OS System Tray mini-controller for Windows, macOS, and supported Linux desktops.
 * Gracefully no-ops in headless or unsupported tray environments.
 */
object DesktopSystemTray {
    private var trayIcon: TrayIcon? = null

    fun install(
        onShowWindow: () -> Unit,
        onQuit: () -> Unit,
    ) {
        if (trayIcon != null || !SystemTray.isSupported()) return
        runCatching {
            val popup = PopupMenu().apply {
                add(MenuItem("Play / Pause").apply {
                    addActionListener { DesktopAudioPlayer.togglePlayPause() }
                })
                add(MenuItem("Next Track").apply {
                    addActionListener { DesktopAudioPlayer.next() }
                })
                add(MenuItem("Previous Track").apply {
                    addActionListener { DesktopAudioPlayer.previous() }
                })
                addSeparator()
                add(MenuItem("Show AuraMusic").apply {
                    addActionListener { onShowWindow() }
                })
                add(MenuItem("Quit").apply {
                    addActionListener { onQuit() }
                })
            }

            val icon = TrayIcon(createTrayGlyph(), "AuraMusic Desktop", popup).apply {
                isImageAutoSize = true
                addActionListener { onShowWindow() }
            }
            SystemTray.getSystemTray().add(icon)
            trayIcon = icon
        }
    }

    fun uninstall() {
        trayIcon?.let { icon ->
            runCatching { SystemTray.getSystemTray().remove(icon) }
        }
        trayIcon = null
    }

    private fun createTrayGlyph(): BufferedImage {
        val img = BufferedImage(32, 32, BufferedImage.TYPE_INT_ARGB)
        val g = img.createGraphics()
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        g.color = Color(0x63, 0x66, 0xF1)
        g.fillOval(2, 2, 28, 28)
        g.color = Color.WHITE
        g.fillOval(10, 10, 12, 12)
        g.dispose()
        return img
    }
}
