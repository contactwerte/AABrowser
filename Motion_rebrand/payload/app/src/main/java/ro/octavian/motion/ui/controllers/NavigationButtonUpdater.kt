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

import ro.octavian.motion.databinding.ActivityMainBinding

/**
 * Controller to update back/forward/reload/external/desktop buttons state.
 */
object NavigationButtonUpdater {

    fun update(
        binding: ActivityMainBinding,
        isShowingStartPage: Boolean,
        currentUrl: String,
        page: ro.octavian.motion.web.BrowserPage?,
        menuHelper: MenuSetupHelper? = null
    ) {
        val notStart = !isShowingStartPage
        val canNavigate = notStart && currentUrl.isNotBlank()
        val canGoBack = notStart && page?.canGoBack() == true
        val canGoForward = notStart && page?.canGoForward() == true
        val canReload = canNavigate
        val canQrCode = canNavigate

        val isDesktop = ro.octavian.motion.data.BrowserPreferences.shouldUseDesktopMode(binding.root.context)
        menuHelper?.updateNavigation(canGoBack, canGoForward, canReload, isDesktop, canQrCode)
    }
}
