package com.fosskit.files.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "fosskit_files_prefs")

enum class AppThemeMode { OLED, DARK, LIGHT }

enum class AccentPalette(val label: String, val hex: Long) {
    MONOCHROME("Monochrome", 0xFFFFFFFF),
    OCEAN_BLUE("Ocean Blue", 0xFF3B82F6),
    EMERALD("Emerald", 0xFF10B981),
    VIOLET("Violet", 0xFF8B5CF6),
    AMBER("Amber", 0xFFF59E0B),
    CRIMSON("Crimson", 0xFFEF4444)
}

enum class SortBy { NAME, DATE, SIZE, TYPE }
enum class SortOrder { ASC, DESC }

data class UserPreferences(
    val themeMode: AppThemeMode = AppThemeMode.OLED,
    val accentPalette: AccentPalette = AccentPalette.MONOCHROME,
    val showHiddenFiles: Boolean = false,
    val isGridView: Boolean = false,
    val sortBy: SortBy = SortBy.NAME,
    val sortOrder: SortOrder = SortOrder.ASC,
    val pinnedFolders: Set<String> = emptySet()
)

class PreferencesManager(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ACCENT_PALETTE = stringPreferencesKey("accent_palette")
        val SHOW_HIDDEN = booleanPreferencesKey("show_hidden_files")
        val IS_GRID_VIEW = booleanPreferencesKey("is_grid_view")
        val SORT_BY = stringPreferencesKey("sort_by")
        val SORT_ORDER = stringPreferencesKey("sort_order")
        val PINNED_FOLDERS = stringSetPreferencesKey("pinned_folders")
    }

    val preferencesFlow: Flow<UserPreferences> = context.dataStore.data.map { prefs ->
        UserPreferences(
            themeMode = prefs[Keys.THEME_MODE]?.let { runCatching { AppThemeMode.valueOf(it) }.getOrNull() }
                ?: AppThemeMode.OLED,
            accentPalette = prefs[Keys.ACCENT_PALETTE]?.let { runCatching { AccentPalette.valueOf(it) }.getOrNull() }
                ?: AccentPalette.MONOCHROME,
            showHiddenFiles = prefs[Keys.SHOW_HIDDEN] ?: false,
            isGridView = prefs[Keys.IS_GRID_VIEW] ?: false,
            sortBy = prefs[Keys.SORT_BY]?.let { runCatching { SortBy.valueOf(it) }.getOrNull() }
                ?: SortBy.NAME,
            sortOrder = prefs[Keys.SORT_ORDER]?.let { runCatching { SortOrder.valueOf(it) }.getOrNull() }
                ?: SortOrder.ASC,
            pinnedFolders = prefs[Keys.PINNED_FOLDERS] ?: emptySet()
        )
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setAccentPalette(palette: AccentPalette) {
        context.dataStore.edit { it[Keys.ACCENT_PALETTE] = palette.name }
    }

    suspend fun setShowHiddenFiles(show: Boolean) {
        context.dataStore.edit { it[Keys.SHOW_HIDDEN] = show }
    }

    suspend fun setGridView(isGrid: Boolean) {
        context.dataStore.edit { it[Keys.IS_GRID_VIEW] = isGrid }
    }

    suspend fun setSort(sortBy: SortBy, sortOrder: SortOrder) {
        context.dataStore.edit {
            it[Keys.SORT_BY] = sortBy.name
            it[Keys.SORT_ORDER] = sortOrder.name
        }
    }

    suspend fun togglePinnedFolder(path: String) {
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.PINNED_FOLDERS] ?: emptySet()
            prefs[Keys.PINNED_FOLDERS] = if (path in current) current - path else current + path
        }
    }
}