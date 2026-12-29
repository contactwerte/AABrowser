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

package ro.octavian.motion.main

import ro.octavian.motion.bookmarks.BookmarkManager
import ro.octavian.motion.navigation.NavigationManager
import ro.octavian.motion.permissions.PermissionManager
import ro.octavian.motion.startpage.StartPageManager
import ro.octavian.motion.tabs.TabManager
import ro.octavian.motion.ui.BrowserUIManager
import ro.octavian.motion.ui.OverlayManager
import ro.octavian.motion.ui.ThemeManager

/**
 * Provider interface to resolve managers lazily on demand, breaking circular dependency cycles during initialization.
 */
interface BrowserManagersProvider {
    val themeManager: ThemeManager
    val permissionManager: PermissionManager
    val bookmarkManager: BookmarkManager
    val startPageManager: StartPageManager
    val tabManager: TabManager
    val uiManager: BrowserUIManager
    val navigationManager: NavigationManager
    val overlayManager: OverlayManager
    val overlayCoordinator: ro.octavian.motion.ui.OverlayNavigationCoordinator
    val webBrowserCallbackFactory: WebBrowserCallbackFactory
}
