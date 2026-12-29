/*
 * Motion — Copyright (C) 2026 Octavian (https://github.com/contactwerte/Motion)
 * Copyright (C) 2025 AABrowser Contributors (https://github.com/kododake/AABrowser)
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://gnu.org>.
 */

package ro.octavian.motion.ui

import android.content.Context
import ro.octavian.motion.data.BrowserPreferences
import ro.octavian.motion.settings.SettingsCallbacks
import ro.octavian.motion.startpage.StartPageManager
import ro.octavian.motion.tabs.TabManager

object SettingsCallbacksFactory {

    fun create(
        context: Context,
        tabManager: TabManager,
        startPageManager: StartPageManager,
        uiManager: BrowserUIManager,
        callbacks: OverlayManager.OverlayCallbacks,
        onClose: () -> Unit,
        onDismiss: () -> Unit
    ): SettingsCallbacks {
        return SettingsCallbacks(
            onClose = onClose,
            onDismiss = onDismiss,
            onThemeChanged = { callbacks.onRecreateRequested() },
            onDrmL3EnforcerChanged = {
                val enabled = BrowserPreferences.isDrmL3EnforcerEnabled(context)
                tabManager.browserTabs.forEach { tab ->
                    tab.page.setDrmL3Enforcer(enabled)
                }
            },
            onYouTubeAdBlockChanged = {
                val enabled = BrowserPreferences.isYouTubeAdBlockEnabled(context)
                tabManager.browserTabs.forEach { tab ->
                    tab.page.setYouTubeAdBlock(enabled)
                }
            },
            onUserAgentChanged = {
                val profile = BrowserPreferences.getUserAgentProfile(context)
                val desktop = BrowserPreferences.shouldUseDesktopMode(context)
                tabManager.updateUserAgentProfile(profile, desktop)
            },
            onScaleChanged = { callbacks.onRecreateRequested() },
            onHomePageChanged = { callbacks.onHomePageChanged() },
            onInAppControlsChanged = {
                uiManager.applyQuickActionButtonPreferences()
            },
            onPickStartPageBackground = { callbacks.onPickBackgroundRequested() },
            onClearStartPageBackground = { startPageManager.clearStartPageBackground() }
        )
    }
}
