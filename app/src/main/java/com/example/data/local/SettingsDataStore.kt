package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.UnitSystem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "spacemeasure_settings",
)

data class AppSettings(
    val unitSystem: UnitSystem = UnitSystem.IMPERIAL,
    val cameraHeightMeters: Double = 1.50,
    val defaultCeilingMeters: Double = 2.4384, // 8 ft
    val showGridOverlay: Boolean = true,
    val showLevelIndicator: Boolean = true,
    val annotateSnapshots: Boolean = true,
    val reportHeaderSubtitle: String = "",
)

class SettingsRepository(private val context: Context) {
    private object Keys {
        val UNIT_SYSTEM = stringPreferencesKey("unit_system")
        val CAMERA_HEIGHT_M = doublePreferencesKey("camera_height_meters")
        val DEFAULT_CEILING_M = doublePreferencesKey("default_ceiling_meters")
        val SHOW_GRID = booleanPreferencesKey("show_grid_overlay")
        val SHOW_LEVEL = booleanPreferencesKey("show_level_indicator")
        val ANNOTATE_SNAPSHOTS = booleanPreferencesKey("annotate_snapshots")
        val REPORT_SUBTITLE = stringPreferencesKey("report_header_subtitle")
    }

    val settingsFlow: Flow<AppSettings> = context.settingsDataStore.data.map { prefs ->
        val unitName = prefs[Keys.UNIT_SYSTEM] ?: UnitSystem.IMPERIAL.name
        val unit = runCatching { UnitSystem.valueOf(unitName) }.getOrDefault(UnitSystem.IMPERIAL)
        AppSettings(
            unitSystem = unit,
            cameraHeightMeters = prefs[Keys.CAMERA_HEIGHT_M] ?: 1.50,
            defaultCeilingMeters = prefs[Keys.DEFAULT_CEILING_M] ?: 2.4384,
            showGridOverlay = prefs[Keys.SHOW_GRID] ?: true,
            showLevelIndicator = prefs[Keys.SHOW_LEVEL] ?: true,
            annotateSnapshots = prefs[Keys.ANNOTATE_SNAPSHOTS] ?: true,
            reportHeaderSubtitle = prefs[Keys.REPORT_SUBTITLE] ?: "",
        )
    }

    suspend fun setUnitSystem(unitSystem: UnitSystem) {
        context.settingsDataStore.edit { it[Keys.UNIT_SYSTEM] = unitSystem.name }
    }

    suspend fun setCameraHeightMeters(meters: Double) {
        context.settingsDataStore.edit { it[Keys.CAMERA_HEIGHT_M] = meters.coerceIn(0.6, 2.5) }
    }

    suspend fun setDefaultCeilingMeters(meters: Double) {
        context.settingsDataStore.edit { it[Keys.DEFAULT_CEILING_M] = meters.coerceIn(1.8, 12.0) }
    }

    suspend fun setShowGridOverlay(show: Boolean) {
        context.settingsDataStore.edit { it[Keys.SHOW_GRID] = show }
    }

    suspend fun setShowLevelIndicator(show: Boolean) {
        context.settingsDataStore.edit { it[Keys.SHOW_LEVEL] = show }
    }

    suspend fun setAnnotateSnapshots(annotate: Boolean) {
        context.settingsDataStore.edit { it[Keys.ANNOTATE_SNAPSHOTS] = annotate }
    }

    suspend fun setReportHeaderSubtitle(subtitle: String) {
        context.settingsDataStore.edit { it[Keys.REPORT_SUBTITLE] = subtitle.take(80) }
    }
}
