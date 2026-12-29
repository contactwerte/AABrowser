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

package ro.octavian.motion.gecko

import android.content.Context
import android.content.Intent
import ro.octavian.motion.web.BrowserPage

/** Standard flavor: no GeckoView, so Google sign-in stays in the WebView and these are never reached. */
internal object GeckoSupport {
    const val AVAILABLE = false

    fun signInIntent(context: Context, url: String): Intent =
        error("GeckoView is only bundled in the automotive flavor")

    fun clearAllData(context: Context) = Unit

    /** Tabs use the system WebView here. */
    fun createPage(context: Context): BrowserPage? = null
}
