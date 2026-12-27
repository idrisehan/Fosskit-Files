package com.fosskit.files.ui.navigation

import android.net.Uri

object Routes {
    const val HOME = "home"
    const val BROWSER = "browser?path={path}&category={category}"
    const val TEXT_VIEWER = "text_viewer?path={path}"
    const val SETTINGS = "settings"
    const val SETTINGS_APPEARANCE = "settings/appearance"
    const val SETTINGS_DISPLAY = "settings/display"
    const val SETTINGS_STORAGE = "settings/storage"
    const val SETTINGS_ABOUT = "settings/about"

    fun browser(path: String? = null, category: String? = null): String {
        val encodedPath = path?.let { Uri.encode(it) } ?: ""
        val encodedCategory = category?.let { Uri.encode(it) } ?: ""
        return "browser?path=$encodedPath&category=$encodedCategory"
    }

    fun textViewer(path: String): String {
        return "text_viewer?path=${Uri.encode(path)}"
    }
}