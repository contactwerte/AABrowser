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

package ro.octavian.motion.ui.controllers

import android.view.KeyEvent
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import ro.octavian.motion.model.BrowserMediaState
import ro.octavian.motion.model.YouTubeMix
import ro.octavian.motion.ui.compose.screens.menu.BrowserHideUiButton
import ro.octavian.motion.ui.compose.screens.menu.BrowserMenuFab
import ro.octavian.motion.ui.compose.screens.menu.BrowserMediaControls
import ro.octavian.motion.ui.compose.screens.menu.BrowserMixesPanel
import ro.octavian.motion.ui.compose.screens.menu.BrowserMixesTab
import ro.octavian.motion.ui.compose.screens.menu.BrowserVoiceSearchButton
import ro.octavian.motion.ui.compose.screens.menu.BrowserFullscreenControl
import ro.octavian.motion.ui.compose.screens.menu.MediaRestoreCue
import ro.octavian.motion.ui.compose.screens.menu.BrowserMenuSheet
import ro.octavian.motion.ui.compose.screens.menu.MenuActions
import ro.octavian.motion.ui.compose.screens.menu.MenuStateHolder

/**
 * Helper to manage Compose browser menu lifecycle and reactive state bridge.
 */
class MenuSetupHelper {
    val stateHolder = MenuStateHolder()

    fun setup(composeView: ComposeView, actions: MenuActions) {
        composeView.apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                BrowserMenuSheet(
                    stateHolder = stateHolder,
                    actions = actions
                )
            }
        }
    }

    fun setupFab(
        composeView: ComposeView,
        onClick: () -> Unit,
    ) {
        composeView.apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                BrowserMenuFab(
                    stateHolder = stateHolder,
                    onClick = onClick
                )
            }
        }
    }

    fun setupHideUiButton(composeView: ComposeView, onClick: () -> Unit) {
        composeView.apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                BrowserHideUiButton(stateHolder = stateHolder, onClick = onClick)
            }
        }
    }

    fun setupVoiceSearchButton(composeView: ComposeView, onClick: () -> Unit) {
        composeView.apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                BrowserVoiceSearchButton(stateHolder = stateHolder, onClick = onClick)
            }
        }
    }

    fun setupMixes(
        tabComposeView: ComposeView,
        panelComposeView: ComposeView,
        onOpen: () -> Unit,
        onMixSelected: (YouTubeMix) -> Unit
    ) {
        tabComposeView.apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                BrowserMixesTab(stateHolder = stateHolder, onClick = onOpen)
            }
        }
        panelComposeView.apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                BrowserMixesPanel(
                    stateHolder = stateHolder,
                    onMixSelected = onMixSelected,
                    onDismiss = { stateHolder.isMixesPanelVisible = false }
                )
            }
        }
    }

    fun setupMediaControls(
        composeView: ComposeView,
        onMediaKey: (KeyEvent) -> Unit,
        onPlayPause: () -> Unit
    ) {
        composeView.apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                BrowserMediaControls(
                    stateHolder = stateHolder,
                    onMediaKey = onMediaKey,
                    onPlayPause = onPlayPause
                )
            }
        }
    }

    fun setupFullscreenControl(
        composeView: ComposeView,
        onClick: () -> Unit
    ) {
        composeView.apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                BrowserFullscreenControl(
                    stateHolder = stateHolder,
                    onClick = onClick
                )
            }
        }
    }

    fun setupMediaRestoreCue(composeView: ComposeView) {
        composeView.apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                MediaRestoreCue(visible = stateHolder.isMediaRestoreCueVisible)
            }
        }
    }

    fun showFab() { stateHolder.isFabVisible = true }
    fun hideFab() { stateHolder.isFabVisible = false }
    fun showFullscreenMediaControls() { stateHolder.isFullscreenMediaControlsVisible = true }
    fun hideFullscreenMediaControls() { stateHolder.isFullscreenMediaControlsVisible = false }
    fun showMediaRestoreCue() { stateHolder.isMediaRestoreCueVisible = true }
    fun hideMediaRestoreCue() { stateHolder.isMediaRestoreCueVisible = false }
    fun setFabMode(addressBarMode: Boolean) { stateHolder.fabIsAddressBarMode = addressBarMode }
    fun updateMediaState(state: BrowserMediaState) { stateHolder.mediaState = state }

    fun updateNavigation(
        canBack: Boolean,
        canForward: Boolean,
        canRel: Boolean,
        desktop: Boolean,
        canQr: Boolean = false
    ) {
        stateHolder.updateNavigationState(canBack, canForward, canRel, desktop, canQr)
    }

    fun updatePage(url: String, title: String? = null) {
        stateHolder.updatePageInfo(url, title)
    }

    fun updateVersion(version: String) {
        stateHolder.versionName = version
    }

    fun showMenu() {
        stateHolder.isMenuVisible = true
    }

    fun hideMenu() {
        stateHolder.isMenuVisible = false
    }
}
