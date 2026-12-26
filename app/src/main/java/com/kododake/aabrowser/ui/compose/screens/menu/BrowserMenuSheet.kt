/*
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

package com.kododake.aabrowser.ui.compose.screens.menu

import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.material3.Switch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.kododake.aabrowser.R
import com.kododake.aabrowser.web.WidescreenBridge
import com.kododake.aabrowser.ui.compose.components.ExpressiveBottomSheetContainer

@Composable
fun BrowserMenuSheet(
    stateHolder: MenuStateHolder,
    actions: MenuActions,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val dockPrefs = remember(context) { context.getSharedPreferences("aabrowser_wide_dock", android.content.Context.MODE_PRIVATE) }
    var showDock by remember { mutableStateOf(dockPrefs.getBoolean("enabled", false)) }
    val isReturning = stateHolder.isReturningFromSubscreen
    if (isReturning) {
        stateHolder.isReturningFromSubscreen = false
    }
    fun dismissKeyboardBefore(action: () -> Unit) {
        actions.onAddressInputFocusChanged(false)
        action()
    }

    ExpressiveBottomSheetContainer(
        isVisible = stateHolder.isMenuVisible,
        onDismissRequest = actions.onClose,
        onDismissFinished = actions.onDismissFinished,
        onProgress = actions.onProgress,
        isReturning = isReturning,
        modifier = modifier
    ) {
        val maxHeight = dimensionResource(R.dimen.menu_max_height)

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = maxHeight)
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            MenuHeaderComponent(
                pageTitle = stateHolder.pageTitle,
                onClose = { dismissKeyboardBefore(actions.onClose) }
            )

            Spacer(Modifier.height(12.dp))

            MenuAddressBar(
                url = stateHolder.url,
                onNavigate = { url ->
                    dismissKeyboardBefore { actions.onNavigate(url) }
                },
                onInputFocusChanged = actions.onAddressInputFocusChanged
            )

            Spacer(Modifier.height(12.dp))

            // Optional quick-action row in the Motion menu (not a system overlay).
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Quick navigation", modifier = Modifier.weight(1f))
                Switch(checked = showDock, onCheckedChange = {
                    showDock = it
                    dockPrefs.edit().putBoolean("enabled", it).apply()
                })
            }
            if (showDock) {
                Row(Modifier.fillMaxWidth()) {
                    TextButton(onClick = { dismissKeyboardBefore(actions.onBack) }, modifier = Modifier.weight(1f)) { Text("Back") }
                    TextButton(onClick = { dismissKeyboardBefore(actions.onForward) }, modifier = Modifier.weight(1f)) { Text("Next") }
                    TextButton(onClick = { dismissKeyboardBefore(actions.onReload) }, modifier = Modifier.weight(1f)) { Text("Reload") }
                    TextButton(onClick = { dismissKeyboardBefore(actions.onHome) }, modifier = Modifier.weight(1f)) { Text("Home") }
                }
            }

            MenuNavigationRow(
                canGoBack = stateHolder.canGoBack,
                canGoForward = stateHolder.canGoForward,
                canReload = stateHolder.canReload,
                onBack = { dismissKeyboardBefore(actions.onBack) },
                onForward = { dismissKeyboardBefore(actions.onForward) },
                onReload = { dismissKeyboardBefore(actions.onReload) }
            )

            Spacer(Modifier.height(10.dp))

            // Optional virtual page cursor. Controls operate on the active WebView page.
            Row(Modifier.fillMaxWidth()) {
                TextButton(onClick = { WidescreenBridge.cursorToggle() }, modifier = Modifier.weight(1f)) { Text("Cursor") }
                TextButton(onClick = { WidescreenBridge.cursorLeft() }, modifier = Modifier.weight(1f)) { Text("←") }
                TextButton(onClick = { WidescreenBridge.cursorUp() }, modifier = Modifier.weight(1f)) { Text("↑") }
                TextButton(onClick = { WidescreenBridge.cursorDown() }, modifier = Modifier.weight(1f)) { Text("↓") }
                TextButton(onClick = { WidescreenBridge.cursorRight() }, modifier = Modifier.weight(1f)) { Text("→") }
                TextButton(onClick = { WidescreenBridge.cursorClick() }, modifier = Modifier.weight(1f)) { Text("Tap") }
            }

            MenuQuickActionsGrid(
                onBookmarks = { dismissKeyboardBefore(actions.onBookmarks) },
                onQrCode = { dismissKeyboardBefore(actions.onQrCode) },
                canQrCode = stateHolder.canQrCode,
                onSettings = { dismissKeyboardBefore(actions.onSettings) },
                onHome = { dismissKeyboardBefore(actions.onHome) },
                onTabs = { dismissKeyboardBefore(actions.onTabs) },
                onNewTab = { dismissKeyboardBefore(actions.onNewTab) }
            )

            Spacer(Modifier.height(10.dp))

            MenuDesktopSwitchCard(
                isDesktopMode = stateHolder.isDesktopMode,
                onDesktopToggle = { checked ->
                    dismissKeyboardBefore { actions.onDesktopToggle(checked) }
                }
            )

            Spacer(Modifier.height(8.dp))

            MenuFullscreenSwitchCard(
                isFullscreenMode = stateHolder.isFullscreenMode,
                onFullscreenToggle = { checked ->
                    dismissKeyboardBefore { actions.onFullscreenToggle(checked) }
                }
            )
              Spacer(Modifier.height(8.dp))
              Row(Modifier.fillMaxWidth()) {
                  TextButton(onClick = { dismissKeyboardBefore { WidescreenBridge.crop() } }, modifier = Modifier.weight(1f)) { Text("Fill") }
                  TextButton(onClick = { dismissKeyboardBefore { WidescreenBridge.reset() } }, modifier = Modifier.weight(1f)) { Text("Reset") }
                  TextButton(onClick = { dismissKeyboardBefore { WidescreenBridge.zoomOut() } }, modifier = Modifier.weight(1f)) { Text("Zoom -") }
                  TextButton(onClick = { dismissKeyboardBefore { WidescreenBridge.zoomIn() } }, modifier = Modifier.weight(1f)) { Text("Zoom +") }
              }

            if (stateHolder.isClusterAvailable) {
                Spacer(Modifier.height(8.dp))
                MenuSwitchCard(
                    title = stringResource(R.string.menu_cluster_mode),
                    icon = Icons.Rounded.Speed,
                    isChecked = stateHolder.isClusterMode,
                    onCheckedChange = { checked ->
                        dismissKeyboardBefore { actions.onClusterToggle(checked) }
                    }
                )
            }

            Spacer(Modifier.height(4.dp))

            MenuFooter(
                versionName = stateHolder.versionName,
                onGitHub = { dismissKeyboardBefore(actions.onGitHub) }
            )

            Spacer(Modifier.height(16.dp))
        }
    }
}